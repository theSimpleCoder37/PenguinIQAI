package com.penguiniq.ai.net

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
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
    in 500..599 -> NetworkFailure.Unknown(requestId, providerId = providerId)
    else -> NetworkFailure.MalformedResponse(requestId, providerId = providerId)
}

/** Transport-exception mapping. Cancellation is never swallowed. */
fun failureForTransport(
    thrown: Throwable,
    requestId: String?,
    providerId: String?,
): NetworkFailure {
    if (thrown is CancellationException) throw thrown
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
        val request = Request.Builder()
            .url(currentUrl)
            .header(GEMINI_API_HEADER, apiKey)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val response = executeCall(calls, request)
        try {
            val status = response.code
            if (status in 300..399) {
                if (redirects >= MAX_REDIRECTS) {
                    throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
                }
                val location = response.header("Location")
                val next = try {
                    request.url.resolve(location ?: "")
                } catch (e: Exception) {
                    null
                }
                val sameHost = next != null &&
                    next.scheme.equals("https", ignoreCase = true) &&
                    next.host == request.url.host
                if (!sameHost) {
                    throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
                }
                currentUrl = next.toString()
                redirects++
                continue
            }
            if (status !in 200..299) {
                val headers = mapOf("retry-after" to (response.header("Retry-After") ?: ""))
                throw BridgedFailure(failureForStatus(status, headers, requestId, providerId))
            }
            val bytes = readCapped(response, requestId, providerId)
            return HttpResult(status, emptyMap(), bytes)
        } finally {
            response.close()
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

private suspend fun executeCall(calls: Call.Factory, request: Request): Response =
    suspendCancellableCoroutine { cont ->
        val call = calls.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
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
