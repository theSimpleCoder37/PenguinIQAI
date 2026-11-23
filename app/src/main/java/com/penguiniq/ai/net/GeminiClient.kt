package com.penguiniq.ai.net

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlin.coroutines.coroutineContext

/*
 * Phase 4 — Gemini operations over the shared transport (UI-free).
 *
 * Official Generative Language semantics: header auth (x-goog-api-key),
 * :embedContent / :generateContent / :streamGenerateContent?alt=sse.
 * No endpoint or header is invented here.
 *
 * Policy enforced in one place:
 * - missing/blank key -> MissingApiKey with ZERO requests issued;
 * - 400/401/403 stop immediately (invalid/access configuration);
 * - 429 surfaces RateLimited with provider retry guidance (no auto-retry);
 * - 5xx/timeout/connection failure retry at most ONCE, and only before the
 *   first delta — never after output began, never on cancel or malformed;
 * - streaming emits NEW deltas only; exactly one terminal event;
 * - blank final output is EmptyGeneration, never success;
 * - cancellation propagates immediately with the call aborted.
 */

const val EMBED_TASK_TYPE = "RETRIEVAL_QUERY"
const val EMBED_DIMENSIONS = 768
const val MAX_GENERATION_CHARS = 200_000

/**
 * Batch 2 (#8): longest retry-after (seconds) we auto-retry. 429s with
 * retry-after ≤ this value are transient bursts (auto-retry after the
 * provider's requested delay). Larger values indicate a daily-quota
 * situation — surface immediately with a friendly message, never retry.
 */
const val RATE_LIMIT_MAX_AUTO_RETRY_SECS = 5L

/**
 * Batch 4C: backoff before the single pre-delta retry when the provider
 * reports a transient 5xx (e.g. 503 UNAVAILABLE). An immediate retry during
 * an overload almost always fails again; 1.5 s gives the backend a chance
 * to recover without adding a visible stall on a healthy request.
 */
const val TRANSIENT_5XX_RETRY_DELAY_MS = 1_500L

/** Resolves the user key for one operation, or null when nothing may be sent. */
fun interface KeyProvider {
    suspend fun keyOrNull(): String?
}

fun CredentialStore.geminiKeyProvider(providerId: String = DEFAULT_PROVIDER_ID): KeyProvider =
    KeyProvider { keyForRequest(providerId) }

@Serializable
private data class Part(
    val text: String? = null,
    @SerialName("inline_data")
    val inlineData: InlineData? = null,
)

@Serializable
private data class InlineData(
    @SerialName("mime_type")
    val mimeType: String,
    val data: String,
)

@Serializable
private data class Content(val parts: List<Part>)

@Serializable
private data class EmbedRequest(
    val content: Content,
    val taskType: String = EMBED_TASK_TYPE,
    val outputDimensionality: Int = EMBED_DIMENSIONS,
)

@Serializable
private data class EmbeddingBody(val values: List<Float> = emptyList())

@Serializable
private data class EmbedResponse(val embedding: EmbeddingBody? = null)

@Serializable
private data class GenerateRequest(
    val contents: List<Content>,
    val generationConfig: GenerationParams,
    @SerialName("system_instruction")
    val systemInstruction: Content? = null,
)

/**
 * Batch 5A: Gemma 4 thinking control. Gemma 4 runs an internal reasoning
 * phase by default ("high"); "minimal" suppresses it, which is required for
 * short background jobs like title generation — otherwise a 3-5 word title
 * can take 5-10 s and burn extra tokens on hidden chain-of-thought.
 *
 * Nullable on [GenerationParams] so existing Gemini call sites are untouched
 * (wireRequestJson uses explicitNulls=false, so a null config is not sent).
 */
@Serializable
data class ThinkingConfig(
    /** "minimal" disables thinking; "high" enables it. */
    val thinkingLevel: String = "minimal",
)

@Serializable
data class GenerationParams(
    val temperature: Double = 0.20,
    val maxOutputTokens: Int = 2048,
    val thinkingConfig: ThinkingConfig? = null,
)

@Serializable
private data class Candidate(val content: Content? = null, val finishReason: String? = null)

@Serializable
private data class GenerateResponse(val candidates: List<Candidate> = emptyList())

@Serializable
private data class ApiErrorBody(val code: Int = 0, val message: String = "", val status: String = "")

@Serializable
private data class ApiError(val error: ApiErrorBody? = null)

private val wireJson = Json {
    ignoreUnknownKeys = true
    isLenient = false
    // Defaults MUST be encoded: EmbedRequest carries taskType and
    // outputDimensionality as defaulted properties, and omitting them makes
    // the server fall back to 3072-dim untyped vectors (found live).
    encodeDefaults = true
}

/** Request encoder: explicit nulls are dropped (the API rejects null fields). */
private val wireRequestJson = Json(wireJson) {
    explicitNulls = false
}
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

class GeminiClient(
    private val calls: Call.Factory = PenguinHttp.client,
    private val keyProvider: KeyProvider,
    private val baseUrl: String,
    private val model: String,
    private val providerId: String = DEFAULT_PROVIDER_ID,
    // Batch 5A: optional daily usage tracker. Incremented once per real HTTP
    // call, INSIDE the retry loops (so retries count accurately — every
    // retry attempt is a real Google API request that consumes quota).
    // Null by default so existing test fakes construct without changes.
    private val usageTracker: UsageTracker? = null,
) {
    private fun embedUrl(): String = "$baseUrl/v1beta/models/gemini-embedding-2:embedContent"
    private fun generateUrl(): String = "$baseUrl/v1beta/models/$model:generateContent"
    private fun streamUrl(): String = "$baseUrl/v1beta/models/$model:streamGenerateContent?alt=sse"

    private suspend fun requireKey(requestId: String?): String =
        keyProvider.keyOrNull() ?: throw BridgedFailure(NetworkFailure.MissingApiKey(requestId, providerId = providerId))

    /**
     * Query embedding: gemini-embedding-2, 768 dims, RETRIEVAL_QUERY.
     * Validates shape (length + non-zero) before returning.
     */
    suspend fun embedQuery(text: String, requestId: String? = null): List<Float> {
        val key = requireKey(requestId)
        // wireRequestJson: defaults still encoded (inherited), explicit nulls
        // dropped — Part.inlineData must never serialize as null (the API
        // rejects null fields).
        val body = wireRequestJson.encodeToString(EmbedRequest(Content(listOf(Part(text)))))
        var attempt = 0
        while (true) {
            try {
                usageTracker?.incrementEmbedding()
                val result = postJsonOnce(calls, embedUrl(), key, body, requestId, providerId)
                return parseEmbedding(result.body, requestId)
            } catch (e: BridgedFailure) {
                if (e.failure.isRetryablePreDelta() && attempt < 1) {
                    // Batch 2 (#8): respect provider's retry-after on 429.
                    delay(e.failure.retryDelayMs())
                    attempt++
                    continue
                }
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failure = failureForTransport(e, requestId, providerId)
                if (failure.isRetryablePreDelta() && attempt < 1) {
                    delay(failure.retryDelayMs())
                    attempt++
                    continue
                }
                // TEMP DIAGNOSTIC: embedding failed after its retry budget.
                DiagnosticLog.log { "[GenFail] embed gave up code=${failure.code} attempt=$attempt" }
                throw BridgedFailure(failure)
            }
        }
    }

    private fun parseEmbedding(bytes: ByteArray, requestId: String?): List<Float> {
        val values = try {
            wireJson.decodeFromString<EmbedResponse>(bytes.decodeToString()).embedding?.values
        } catch (e: Exception) {
            null
        } ?: throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
        if (values.size != EMBED_DIMENSIONS || values.none { it != 0f }) {
            throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
        }
        return values
    }

    /** Short text generation. Returns redacted-size result; throws typed failures. */
    suspend fun generateText(
        userText: String,
        requestId: String? = null,
        systemInstruction: String? = null,
        params: GenerationParams = GenerationParams(),
    ): GenerationResult {
        val key = requireKey(requestId)
        val body = wireRequestJson.encodeToString(
            GenerateRequest(
                listOf(Content(listOf(Part(userText)))),
                params,
                systemInstruction?.let { Content(listOf(Part(it))) },
            ),
        )
        var attempt = 0
        while (true) {
            try {
                usageTracker?.incrementGeneration()
                val result = postJsonOnce(calls, generateUrl(), key, body, requestId, providerId)
                val text = parseGenerateText(result.body, requestId)
                val finalResult = GenerationResult(requestId ?: newRequestId(), text, emptyList(), providerId, text.length.toLong())
                requireNonEmpty(finalResult)?.let { throw BridgedFailure(it) }
                return finalResult
            } catch (e: BridgedFailure) {
                // TEMP DIAGNOSTIC: typed failure (HTTP status path) before retry.
                DiagnosticLog.log { "[GenFail] generateText bridged code=${e.failure.code} stage=${e.failure.stage} attempt=$attempt" }
                if (e.failure.isRetryablePreDelta() && attempt < 1) {
                    delay(e.failure.retryDelayMs())
                    attempt++
                    continue
                }
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failure = failureForTransport(e, requestId, providerId)
                if (failure.isRetryablePreDelta() && attempt < 1) {
                    delay(failure.retryDelayMs())
                    attempt++
                    continue
                }
                // TEMP DIAGNOSTIC: non-streaming generation (title job) failed.
                DiagnosticLog.log { "[GenFail] generateText gave up code=${failure.code} attempt=$attempt" }
                throw BridgedFailure(failure)
            }
        }
    }

    /**
     * Phase 9 — Vision analysis: one `:generateContent` call on the SAME
     * generation model carrying `{inline_data, text}` parts. Returns a short
     * OCR/visual description (capped, trimmed). Raw bytes are never logged
     * or persisted; only this in-flight request carries them. Blank output
     * is an image failure (never a silent empty description).
     */
    suspend fun analyzeImage(
        jpegBytes: ByteArray,
        mimeType: String = "image/jpeg",
        requestId: String? = null,
        params: GenerationParams = GenerationParams(temperature = 0.0, maxOutputTokens = 1024),
    ): String {
        if (jpegBytes.isEmpty()) throw BridgedFailure(NetworkFailure.Validation(requestId, "empty image"))
        if (jpegBytes.size > MAX_IMAGE_BYTES) throw BridgedFailure(NetworkFailure.Validation(requestId, "image too large"))
        val key = requireKey(requestId)
        val body = wireRequestJson.encodeToString(
            GenerateRequest(
                listOf(
                    Content(
                        listOf(
                            Part(inlineData = InlineData(mimeType, kotlin.io.encoding.Base64.Default.encode(jpegBytes))),
                            Part(VISION_ANALYSIS_INSTRUCTION),
                        ),
                    ),
                ),
                params,
                null,
            ),
        )
        var attempt = 0
        while (true) {
            try {
                // Batch 5A: vision also uses the generation model + endpoint,
                // so it counts against the generation RPD (Google's accounting).
                usageTracker?.incrementGeneration()
                val result = postJsonOnce(calls, generateUrl(), key, body, requestId, providerId)
                val text = parseGenerateText(result.body, requestId).trim()
                if (text.isEmpty()) {
                    throw BridgedFailure(
                        NetworkFailure.UnsupportedImage(requestId, "empty description", providerId = providerId),
                    )
                }
                return text.take(MAX_DESCRIPTION_CHARS)
            } catch (e: BridgedFailure) {
                if (e.failure.isRetryablePreDelta() && attempt < 1) {
                    attempt++
                    continue
                }
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failure = failureForTransport(e, requestId, providerId)
                if (failure.isRetryablePreDelta() && attempt < 1) {
                    attempt++
                    continue
                }
                throw BridgedFailure(failure)
            }
        }
    }

    private fun parseGenerateText(bytes: ByteArray, requestId: String?): String {
        val decoded = try {
            wireJson.decodeFromString<GenerateResponse>(bytes.decodeToString())
        } catch (e: Exception) {
            throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
        }
        // Decodable but textless (e.g. empty candidates) is empty output, not
        // a malformed body: the EmptyGeneration guard decides, never success.
        val text = decoded.candidates.firstOrNull()?.content?.parts
            ?.mapNotNull { it.text }?.joinToString("").orEmpty()
        if (text.length > MAX_GENERATION_CHARS) {
            throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = providerId))
        }
        return text
    }

    /**
     * Streaming generation as [GenerationEvent]s: Started, then NEW deltas
     * only, then exactly one terminal. Mid-stream transport failure ends the
     * stream as Failed (the collector already holds the partial text); no
     * retry is allowed once a delta has been emitted.
     */
    fun streamText(
        userText: String,
        requestId: String? = null,
        systemInstruction: String? = null,
        params: GenerationParams = GenerationParams(),
    ): Flow<GenerationEvent> = channelFlow {
        val id = requestId ?: newRequestId()
        send(GenerationEvent.Started(id))
        val key = try {
            requireKey(id)
        } catch (e: BridgedFailure) {
            send(GenerationEvent.Failed(id, e.failure))
            return@channelFlow
        }
        val body = wireRequestJson.encodeToString(
            GenerateRequest(
                listOf(Content(listOf(Part(userText)))),
                params,
                systemInstruction?.let { Content(listOf(Part(it))) },
            ),
        )
        var attempt = 0
        while (true) {
            // Deltas stream to the collector as they arrive; a retried
            // attempt only ever happens pre-token, so nothing can duplicate.
            var sentAny = false
            usageTracker?.incrementGeneration()
            val outcome = collectStream(id, key, body) { delta ->
                sentAny = true
                send(GenerationEvent.Delta(id, delta))
            }
            if (outcome is StreamOutcome.Retryable && attempt < 1 && !sentAny) {
                // Batch 2 (#8): honor the retry-after hint on short 429s.
                delay(outcome.failure.retryDelayMs())
                attempt++
                continue
            }
            when (outcome) {
                is StreamOutcome.Completed -> {
                    val result = GenerationResult(id, outcome.text, emptyList(), providerId, outcome.text.length.toLong())
                    val empty = requireNonEmpty(result)
                    if (empty != null) {
                        DiagnosticLog.log { "[GenFail] streamText empty sentAny=$sentAny" }
                        send(GenerationEvent.Failed(id, empty))
                    } else send(GenerationEvent.Completed(id, result))
                }
                is StreamOutcome.Failed -> {
                    // TEMP DIAGNOSTIC: every terminal failure, including the
                    // previously silent HTTP/SSE BridgedFailure path.
                    DiagnosticLog.log { "[GenFail] streamText failed code=${outcome.failure.code} sentAny=$sentAny attempt=$attempt" }
                    send(GenerationEvent.Failed(id, outcome.failure))
                }
                is StreamOutcome.Retryable -> {
                    DiagnosticLog.log { "[GenFail] streamText exhausted code=${outcome.failure.code} sentAny=$sentAny attempt=$attempt" }
                    send(GenerationEvent.Failed(id, outcome.failure))
                }
                is StreamOutcome.Cancelled -> {
                    trySend(GenerationEvent.Cancelled(id))
                    throw CancellationException("cancelled: $id")
                }
            }
            return@channelFlow
        }
    }

    private sealed interface StreamOutcome {
        data class Completed(val text: String) : StreamOutcome
        data class Failed(val failure: NetworkFailure) : StreamOutcome
        data class Retryable(val failure: NetworkFailure) : StreamOutcome
        data object Cancelled : StreamOutcome
    }

    /** Total result of the IO read: values, never thrown failures. */
    private sealed interface ReadResult {
        data class Done(val full: StringBuilder, val sawDelta: Boolean) : ReadResult
        data class Threw(val error: Throwable) : ReadResult
    }

    private suspend fun collectStream(
        id: String,
        key: String,
        bodyJson: String,
        emitDelta: suspend (String) -> Unit,
    ): StreamOutcome {
        val request = Request.Builder()
            .url(streamUrl())
            .header(GEMINI_API_HEADER, key)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val call = calls.newCall(request)
        // Abort on cancellation ANNOUNCEMENT, not completion: the blocking
        // read below cannot observe coroutine cancellation by itself, and
        // Job.invokeOnCompletion fires only after the subtree finishes — the
        // exact deadlock that hung join() and leaked cancelled streams until
        // provider timeout. The read runs as an IO child awaited
        // cancellably: on cancel, await() throws immediately and the call is
        // aborted synchronously here; the orphaned read then ends on that
        // abort instead of hanging.
        //
        // The child is TOTAL (it returns a result object and never throws),
        // so a fast failure can never escape as an uncaught worker-thread
        // error before await() attaches: every outcome flows through the
        // catch chain below deterministically.
        val reader = CoroutineScope(coroutineContext).async(Dispatchers.IO) {
            try {
                val full = StringBuilder()
                var sawDelta = false
                executeStreaming(call) { line ->
                    coroutineContext.ensureActive()
                    parseSseLine(line, id)?.let { delta ->
                        sawDelta = true
                        full.append(delta)
                        emitDelta(delta)
                    } ?: run {
                        // Keep-alive, [DONE], blank, and unparseable lines are
                        // skipped by parseSseLine; the stream continues.
                    }
                }
                ReadResult.Done(full, sawDelta)
            } catch (e: Throwable) {
                ReadResult.Threw(e)
            }
        }
        try {
            when (val read = reader.await()) {
                is ReadResult.Done -> {
                    val (full, sawDelta) = read
                    // Clean finish with no usable text is never success.
                    if (!sawDelta || full.isEmpty()) {
                        return StreamOutcome.Failed(
                            NetworkFailure.EmptyGeneration(id, providerId = providerId),
                        )
                    }
                    if (full.length > MAX_GENERATION_CHARS) {
                        return StreamOutcome.Failed(
                            NetworkFailure.MalformedResponse(id, providerId = providerId),
                        )
                    }
                    return StreamOutcome.Completed(full.toString())
                }
                is ReadResult.Threw -> throw read.error
            }
        } catch (e: CancellationException) {
            try {
                call.cancel()
            } catch (cancelError: Exception) {
                // Best-effort; the orphaned read ends on the abort above.
            }
            reader.cancel()
            return StreamOutcome.Cancelled
        } catch (e: BridgedFailure) {
            // TEMP DIAGNOSTIC: HTTP status / mid-SSE provider error path.
            // Previously silent — this is why the failure had no log.
            DiagnosticLog.log { "[GenFail] stream bridged code=${e.failure.code} stage=${e.failure.stage} retryable=${e.failure.isRetryablePreDelta()}" }
            // HTTP errors surface before any delta within an attempt, so a
            // retryable code may still retry once; anything already streamed
            // can never reach here as retryable.
            if (e.failure.isRetryablePreDelta()) return StreamOutcome.Retryable(e.failure)
            return StreamOutcome.Failed(e.failure)
        } catch (e: Exception) {
            val failure = failureForTransport(e, id, providerId)
            // TEMP DIAGNOSTIC: which failure the stream ended with, and whether
            // it will be retried or surfaced. Code only, no content.
            DiagnosticLog.log { "[GenFail] stream outcome=${failure.code} req=$id" }
            // Caller decides retry; disconnects before any token are retryable.
            return StreamOutcome.Retryable(failure)
        } finally {
            // Response bodies are closed inside executeStreaming.
        }
    }

    /**
     * Returns the text delta for one SSE line, or null for keep-alive,
     * [DONE], blank, or unparseable lines (counted as garbage by the caller).
     * A provider error object becomes a thrown [BridgedFailure].
     */
    internal fun parseSseLine(line: String, requestId: String?): String? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith(":")) return null // keep-alive/comment
        if (!trimmed.startsWith("data:")) return null
        val data = trimmed.removePrefix("data:").trim()
        if (data.isEmpty() || data == "[DONE]") return null
        // Provider error objects decode as empty candidate responses, so they
        // must be checked FIRST — otherwise a 401 mid-stream reads as silence.
        try {
            val apiError = wireJson.decodeFromString<ApiError>(data)
            if (apiError.error != null) {
                // TEMP DIAGNOSTIC: upstream code/status only (never message/body).
                DiagnosticLog.log { "[GenFail] sse error code=${apiError.error.code} status=${apiError.error.status}" }
                throw BridgedFailure(mapApiError(apiError.error, requestId))
            }
        } catch (e: BridgedFailure) {
            throw e
        } catch (e: Exception) {
            // Not an error object; fall through to candidate parsing.
        }
        val parsed = try {
            wireJson.decodeFromString<GenerateResponse>(data)
        } catch (e: Exception) {
            null
        }
        if (parsed != null) {
            val candidate = parsed.candidates.firstOrNull()
            // TEMP DIAGNOSTIC: non-STOP finish reasons (e.g. SAFETY, MAX_TOKENS).
            candidate?.finishReason?.takeIf { it != "STOP" }?.let {
                DiagnosticLog.log { "[GenFail] sse finishReason=$it" }
            }
            val delta = candidate?.content?.parts
                ?.mapNotNull { it.text }?.joinToString("").orEmpty()
            // Empty candidate events (e.g. finish-only) carry no text.
            return delta.ifEmpty { null }
        }
        // Unparseable line: counted as garbage by the caller, stream continues.
        return null
    }

    private fun mapApiError(error: ApiErrorBody, requestId: String?): NetworkFailure = when (error.code) {
        400, 401 -> NetworkFailure.Unauthorized(requestId, providerId = providerId)
        403 -> NetworkFailure.Forbidden(requestId, providerId = providerId)
        404 -> NetworkFailure.MalformedResponse(requestId, providerId = providerId)
        408 -> NetworkFailure.Timeout(requestId, providerId = providerId)
        429 -> NetworkFailure.RateLimited(requestId, providerId = providerId)
        in 500..599 -> NetworkFailure.Unknown(requestId, providerId = providerId, httpStatus = error.code)
        else -> NetworkFailure.MalformedResponse(requestId, providerId = providerId)
    }

    private suspend fun executeStreaming(call: Call, onLine: suspend (String) -> Unit) {
        val response = suspendCancellableCall(call)
        try {
            val status = response.code
            if (status !in 200..299) {
                response.close()
                val headers = mapOf("retry-after" to (response.header("Retry-After") ?: ""))
                throw BridgedFailure(failureForStatus(status, headers, null, providerId))
            }
            val source = (response.body
                ?: throw BridgedFailure(NetworkFailure.MalformedResponse(null, providerId = providerId))).source()
            val buffer = okio.Buffer()
            while (true) {
                coroutineContext.ensureActive()
                val line = try {
                    source.readUtf8Line()
                } catch (e: IOException) {
                    // A cancelled call surfaces here as "Canceled": report
                    // cancellation, not transport failure.
                    coroutineContext.ensureActive()
                    throw e
                } ?: break
                onLine(line)
                if (buffer.size > MAX_RESPONSE_BYTES) {
                    throw BridgedFailure(NetworkFailure.MalformedResponse(null, providerId = providerId))
                }
                buffer.writeUtf8(line)
            }
        } finally {
            response.close()
        }
    }

    private suspend fun suspendCancellableCall(call: Call): okhttp3.Response =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isCancelled) {
                        cont.cancel(CancellationException("cancelled", e))
                    } else {
                        cont.resumeWith(Result.failure(e))
                    }
                }

                override fun onResponse(call: Call, response: okhttp3.Response) {
                    cont.resumeWith(Result.success(response))
                }
            })
        }

    private fun NetworkFailure.isRetryablePreDelta(): Boolean = when (this) {
        is NetworkFailure.Timeout -> true
        is NetworkFailure.Unknown -> true
        is NetworkFailure.Offline -> true
        is NetworkFailure.Dns -> true
        // Batch 2 (#8): short transient 429s retry once; long 429s (daily
        // limit) surface immediately. retryAfterSecs == null is treated as
        // a short burst (server omitted the hint).
        is NetworkFailure.RateLimited -> (retryAfterSecs ?: 0L) <= RATE_LIMIT_MAX_AUTO_RETRY_SECS
        else -> false
    }

    /**
     * Batch 2 (#8): wait time before retrying this failure. 0 ms for
     * non-rate failures (existing behavior preserved). RateLimited waits
     * for the provider's requested delay (default 2s when the header is
     * absent) so we never hammer a rate-limited endpoint.
     */
    private fun NetworkFailure.retryDelayMs(): Long = when (this) {
        is NetworkFailure.RateLimited -> (retryAfterSecs ?: 2L) * 1000L
        is NetworkFailure.Unknown ->
            if (httpStatus != null && httpStatus in 500..599) TRANSIENT_5XX_RETRY_DELAY_MS else 0L
        else -> 0L
    }
}
