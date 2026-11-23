package com.penguiniq.ai.net

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.coroutineContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.IOException as OkioIOException

/*
 * Phase 4 — Shared HTTP transport (UI-free, provider-neutral plumbing).
 *
 * One application-scope OkHttp lifetime ([PenguinHttp.client]). Key material
 * travels ONLY in the x-goog-api-key header — never in URLs, logs, or error
 * objects. Redirects are NOT followed blindly: same-https-host only, bounded,
 * otherwise a clear failure (a cross-host redirect would otherwise carry the
 * key header to an unexpected host).
 */

const val GEMINI_API_HEADER = "x-goog-api-key"
const val CONNECT_TIMEOUT_MS = 10_000L
const val READ_TIMEOUT_MS = 30_000L
const val WRITE_TIMEOUT_MS = 15_000L
const val CALL_TIMEOUT_MS = 120_000L

/** Upper bound for one response body; larger bodies fail instead of OOMing. */
const val MAX_RESPONSE_BYTES = 2L * 1024L * 1024L

private const val MAX_REDIRECTS = 3
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

object PenguinHttp {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
            .readTimeout(READ_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
            .writeTimeout(WRITE_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
            .callTimeout(CALL_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}

/** Capped, closed response. Bodies are bytes; callers decode without logging. */
data class HttpResult(
    val status: Int,
    val headers: Map<String, String>,
    val body: ByteArray,
)

/** Parses a Retry-After value (delta-seconds) with a hard cap. */
fun parseRetryAfterSecs(raw: String?): Long? {
    val secs = raw?.trim()?.toLongOrNull() ?: return null
    if (secs < 0) return null
    return minOf(secs, 300L)
}

/** Status-code mapping. Gemini reports an invalid key as 400, hence its mapping. */
fun failureForStatus(
    status: Int,
    headers: Map<String, String>,
    requestId: String?,
    providerId: String?,
): NetworkFailure = when (status) {
    400 -> NetworkFailure.Unauthorized(requestId, providerId = providerId)
    401 -> NetworkFailure.Unauthorized(requestId, providerId = providerId)
    403 -> NetworkFailure.Forbidden(requestId, providerId = providerId)
    404 -> NetworkFailure.MalformedResponse(requestId, providerId = providerId)
    408, 425 -> NetworkFailure.Timeout(requestId, providerId = providerId)
    429 -> NetworkFailure.RateLimited(
        requestId,
        retryAfterSecs = parseRetryAfterSecs(headers["retry-after"]),
        providerId = providerId,
    )
    in 500..599 -> NetworkFailure.Unknown(requestId, providerId = providerId, httpStatus = status)
    else -> NetworkFailure.MalformedResponse(requestId, providerId = providerId)
}

/** Transport-exception mapping. Cancellation is never swallowed. */
fun failureForTransport(
    thrown: Throwable,
    requestId: String?,
    providerId: String?,
): NetworkFailure {
    if (thrown is CancellationException) throw thrown
    // TEMP DIAGNOSTIC (mid-stream stop investigation): exception class + message
    // only. No URL, headers, body, or key material. Remove once root-caused.
    DiagnosticLog.log { "[GenFail] transport ${thrown::class.simpleName}: ${thrown.message}" }
    return when (thrown) {
        is UnknownHostException -> NetworkFailure.Dns(requestId, providerId = providerId)
        is SSLException -> NetworkFailure.Tls(requestId, providerId = providerId)
        is SocketTimeoutException -> NetworkFailure.Timeout(requestId, providerId = providerId)
        is java.net.ConnectException -> NetworkFailure.Offline(requestId, providerId = providerId)
        is IOException, is OkioIOException -> {
            // Interrupted IO on a cancelled coroutine is cancellation, not failure.
            NetworkFailure.Unknown(requestId, providerId = providerId)
        }
        else -> NetworkFailure.Unknown(requestId, providerId = providerId)
    }
}

/**
 * Executes one POST with header auth and manual same-host redirect handling.
 * Throws [BridgedFailure] for HTTP errors and [CancellationException] on
 * cancel (call aborted). Never logs URL, headers, or body.
 *
 * Blocking network IO always runs on an IO child awaited cancellably (never
 * bare withContext around a blocking read): on cancel, await() throws
 * immediately and the in-flight call is aborted synchronously, so no join
 * can hang and no socket leaks. The child is total, so fast failures flow
 * through the catch chain instead of escaping as uncaught worker errors.
 */
suspend fun postJsonOnce(
    calls: Call.Factory,
    url: String,
    apiKey: String,
    bodyJson: String,
    requestId: String?,
    providerId: String?,
): HttpResult {
    var currentUrl = url
    var redirects = 0
    while (true) {
        val call = calls.newCall(
            Request.Builder()
                .url(currentUrl)
                .header(GEMINI_API_HEADER, apiKey)
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                .build(),
        )
        val reader = CoroutineScope(coroutineContext).async(Dispatchers.IO) {
            try {
                PostHop.fromCall(call, requestId, providerId)
            } catch (e: Throwable) {
                PostHop.Threw(e)
            }
        }
        try {
            when (val hop = reader.await()) {
                is PostHop.Done -> return hop.result
                is PostHop.Redirect -> {
                    if (redirects >= MAX_REDIRECTS) {
                        throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
                    }
                    currentUrl = hop.nextUrl
                    redirects++
                }
                is PostHop.Threw -> throw hop.error
            }
        } catch (e: CancellationException) {
            try {
                call.cancel()
            } catch (cancelError: Exception) {
                // Best-effort; the orphaned read ends on the abort.
            }
            reader.cancel()
            throw e
        }
    }
}

private sealed interface PostHop {
    data class Done(val result: HttpResult) : PostHop
    data class Redirect(val nextUrl: String) : PostHop
    data class Threw(val error: Throwable) : PostHop

    companion object {
        suspend fun fromCall(
            call: Call,
            requestId: String?,
            providerId: String?,
        ): PostHop {
            val response = executeCall(call)
            try {
                val status = response.code
                // TEMP DIAGNOSTIC: HTTP status only (never body/headers/URL).
                if (status !in 200..299) {
                    DiagnosticLog.log { "[GenFail] http status=$status provider=$providerId" }
                }
                if (status in 300..399) {
                    val location = response.header("Location")
                    val next = try {
                        call.request().url.resolve(location ?: "")
                    } catch (e: Exception) {
                        null
                    }
                    val sameHost = next != null &&
                        next.scheme.equals("https", ignoreCase = true) &&
                        next.host == call.request().url.host
                    if (!sameHost) {
                        throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
                    }
                    return Redirect(next.toString())
                }
                if (status !in 200..299) {
                    val headers = mapOf("retry-after" to (response.header("Retry-After") ?: ""))
                    throw BridgedFailure(failureForStatus(status, headers, requestId, providerId))
                }
                val bytes = readCapped(response, requestId, providerId)
                return Done(HttpResult(status, emptyMap(), bytes))
            } finally {
                response.close()
            }
        }
    }
}

/** Reads the body up to [MAX_RESPONSE_BYTES]; larger bodies fail closed. */
fun readCapped(response: Response, requestId: String?, providerId: String?): ByteArray {
    val body = response.body
        ?: throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
    val source = body.source()
    val sink = okio.Buffer()
    var remaining = MAX_RESPONSE_BYTES + 1
    while (!source.exhausted()) {
        val read = source.read(sink, minOf(8192L, remaining))
        if (read == -1L) break
        remaining -= read
        if (remaining <= 0) {
            throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
        }
    }
    return sink.readByteArray()
}

private suspend fun executeCall(call: Call): Response =
    suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation {
            try {
                call.cancel()
            } catch (e: Exception) {
                // Best-effort abort while suspended for headers.
            }
        }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isCancelled) {
                    cont.cancel(CancellationException("cancelled", e))
                } else {
                    cont.resumeWith(Result.failure(e))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                cont.resumeWith(Result.success(response))
            }
        })
    }
