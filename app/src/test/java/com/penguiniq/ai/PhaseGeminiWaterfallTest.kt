package com.penguiniq.ai

import com.penguiniq.ai.net.AssetTextReader
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.InMemoryModelHealthStore
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.ModelHealthCalculator
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.UsageCalculator
import com.penguiniq.ai.net.apiKeyScopeId
import com.penguiniq.ai.net.bundledPayload
import com.penguiniq.ai.net.validateProvider
import java.io.IOException
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.Source
import okio.Timeout
import okio.buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Gemini waterfall tests (test-branch) — pure JVM over a fake OkHttp
 * [Call.Factory]. Pins: pre-first-token failover only, no switch after a
 * delta, health skips with ZERO network, burst-vs-RPD 429 handling,
 * per-model thinking-OFF wire formats, first-token deadline, and the
 * Indian-time (IST) reset label for the PT-day quota.
 */
class PhaseGeminiWaterfallTest {

    private val jsonMedia = "application/json".toMediaType()
    private val sseMedia = "text/event-stream".toMediaType()

    private class FakeCall(
        private val req: Request,
        private val handler: (Request) -> Response,
    ) : Call {
        private val executed = AtomicBoolean(false)
        @Volatile var canceledFlag = false
        override fun request(): Request = req
        override fun execute(): Response {
            check(executed.compareAndSet(false, true)) { "already executed" }
            if (canceledFlag) throw IOException("Canceled")
            return handler(req)
        }
        override fun enqueue(responseCallback: Callback) {
            executed.set(true)
            Thread {
                if (canceledFlag) {
                    responseCallback.onFailure(this, IOException("Canceled"))
                    return@Thread
                }
                try {
                    responseCallback.onResponse(this, handler(req))
                } catch (e: IOException) {
                    responseCallback.onFailure(this, e)
                }
            }.start()
        }
        override fun cancel() { canceledFlag = true }
        override fun isExecuted(): Boolean = executed.get()
        override fun isCanceled(): Boolean = canceledFlag
        override fun clone(): Call = FakeCall(req, handler)
        override fun timeout(): Timeout = Timeout.NONE
    }

    private class FakeCalls(
        val handler: (Request) -> Response,
        val seen: MutableList<Request> = mutableListOf(),
        val bodies: MutableList<String> = mutableListOf(),
        val made: MutableList<FakeCall> = mutableListOf(),
    ) : Call.Factory {
        override fun newCall(request: Request): Call {
            seen.add(request)
            request.body?.let { body ->
                val buffer = Buffer()
                body.writeTo(buffer)
                bodies.add(buffer.readUtf8())
            }
            return FakeCall(request, handler).also { made.add(it) }
        }
    }

    private class GatedSource(private val call: FakeCall) : Source {
        override fun read(sink: Buffer, byteCount: Long): Long {
            while (true) {
                if (call.canceledFlag) throw IOException("Canceled")
                Thread.sleep(10)
            }
        }
        override fun timeout(): Timeout = Timeout.NONE
        override fun close() = Unit
    }

    private fun jsonResponse(req: Request, code: Int, body: String, retryAfter: String? = null): Response {
        val builder = Response.Builder()
            .request(req).protocol(Protocol.HTTP_1_1).code(code).message("m")
            .body(body.toResponseBody(jsonMedia))
        if (retryAfter != null) builder.header("Retry-After", retryAfter)
        return builder.build()
    }

    private fun sseResponse(req: Request, body: String): Response = Response.Builder()
        .request(req).protocol(Protocol.HTTP_1_1).code(200).message("m")
        .body(body.toResponseBody(sseMedia)).build()

    private fun genJson(text: String): String =
        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$text\"}]},\"finishReason\":\"STOP\"}]}"

    private fun sseData(text: String): String =
        "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$text\"}]}}]}"

    private fun modelOf(req: Request): String =
        req.url.encodedPath.substringAfter("/models/").substringBefore(":")

    private fun client(
        calls: Call.Factory,
        health: InMemoryModelHealthStore = InMemoryModelHealthStore(),
        deadlineMs: Long = 15_000L,
        onSelected: ((String) -> Unit)? = null,
    ) = GeminiClient(
        calls = calls,
        keyProvider = KeyProvider { "test-key" },
        baseUrl = "https://generativelanguage.googleapis.com",
        model = "gemini-helium",
        providerId = "gemini",
        fallbackModels = listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite"),
        modelHealthStore = health,
        onModelSelected = onSelected,
        firstTokenDeadlineMs = deadlineMs,
    )

    // 1) Non-streaming: long 429 on primary exhausts it, fallback answers.
    @Test
    fun generate_rpd429_fails_over_and_marks_exhausted() = runBlocking {
        val health = InMemoryModelHealthStore()
        val selected = mutableListOf<String>()
        val calls = FakeCalls({ req ->
            when (modelOf(req)) {
                "gemini-helium" -> jsonResponse(req, 429, "{\"error\":{\"code\":429,\"message\":\"quota\",\"status\":\"RESOURCE_EXHAUSTED\"}}")
                else -> jsonResponse(req, 200, genJson("fallback answer"))
            }
        })
        val result = client(calls, health, onSelected = { selected.add(it) })
            .generateText("hi", "r1", null, com.penguiniq.ai.net.GenerationParams())
        assertEquals("fallback answer", result.text)
        assertEquals(listOf("gemini-4-hydrogen"), selected)
        val scope = apiKeyScopeId("test-key")
        assertTrue(health.healthFor(scope, "gemini-helium").exhaustedUntilMs > System.currentTimeMillis())
        // Thinking OFF wire formats per model family.
        val primaryBody = calls.bodies.first()
        assertTrue(primaryBody.contains("\"thinkingLevel\":\"MINIMAL\""))
        val fallbackBody = calls.bodies[1]
        assertTrue(fallbackBody.contains("\"thinkingBudget\":0"))
    }

    // 2) Short 429 burst retries the SAME model once, then succeeds there.
    @Test
    fun generate_short_burst_retries_same_model_once() = runBlocking {
        val primaryAttempts = AtomicInteger(0)
        val calls = FakeCalls({ req ->
            if (modelOf(req) == "gemini-helium") {
                if (primaryAttempts.incrementAndGet() == 1) {
                    jsonResponse(req, 429, "{}", retryAfter = "0")
                } else {
                    jsonResponse(req, 200, genJson("same model"))
                }
            } else {
                jsonResponse(req, 200, genJson("wrong model"))
            }
        })
        val result = client(calls).generateText("hi", "r1", null, com.penguiniq.ai.net.GenerationParams())
        assertEquals("same model", result.text)
        assertEquals(2, primaryAttempts.get())
        assertEquals(2, calls.seen.size)
    }

    // 3) Auth failure never switches models.
    @Test
    fun generate_401_never_switches() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 401, "{\"error\":{\"code\":401,\"message\":\"bad key\",\"status\":\"UNAUTHENTICATED\"}}") })
        try {
            client(calls).generateText("hi", "r1", null, com.penguiniq.ai.net.GenerationParams())
            org.junit.Assert.fail("expected Unauthorized")
        } catch (e: com.penguiniq.ai.net.BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.Unauthorized)
        }
        assertEquals(1, calls.seen.size)
    }

    // 4) Streaming 503 on primary fails over fast (no deadline stall), one terminal.
    @Test
    fun stream_503_fails_over_fast_single_terminal() = runBlocking {
        val calls = FakeCalls({ req ->
            when {
                req.url.encodedPath.contains("streamGenerateContent") && modelOf(req) == "gemini-helium" ->
                    jsonResponse(req, 503, "{\"error\":{\"code\":503,\"message\":\"busy\",\"status\":\"UNAVAILABLE\"}}")
                req.url.encodedPath.contains("streamGenerateContent") ->
                    sseResponse(req, "${sseData("from fallback")}\ndata: [DONE]\n")
                else -> jsonResponse(req, 200, genJson("x"))
            }
        })
        val started = System.currentTimeMillis()
        val events = client(calls).streamText("hi", "r1", null, com.penguiniq.ai.net.GenerationParams()).toList()
        val elapsed = System.currentTimeMillis() - started
        assertTrue("503 failover stalled ${elapsed}ms (deadline race?)", elapsed < 10_000L)
        val done = events.filterIsInstance<GenerationEvent.Completed>().single()
        assertEquals("from fallback", done.result.text)
        assertEquals(1, events.count { it.isTerminal })
        assertEquals(listOf("from fallback"), events.filterIsInstance<GenerationEvent.Delta>().map { it.delta })
    }

    // 5) Exhausted model is skipped with ZERO network calls to it.
    @Test
    fun exhausted_model_skipped_zero_network() = runBlocking {
        val health = InMemoryModelHealthStore()
        val scope = apiKeyScopeId("test-key")
        health.markExhausted(scope, "gemini-helium", System.currentTimeMillis())
        val calls = FakeCalls({ req -> jsonResponse(req, 200, genJson("hydrogen answer")) })
        val result = client(calls, health).generateText("hi", "r1", null, com.penguiniq.ai.net.GenerationParams())
        assertEquals("hydrogen answer", result.text)
        assertTrue(calls.seen.none { modelOf(it) == "gemini-helium" })
        assertEquals(1, calls.seen.size)
    }

    // 6) Mid-stream failure never switches: delta already emitted.
    @Test
    fun stream_mid_failure_never_switches_after_delta() = runBlocking {
        val sse = "${sseData("partial text")}\ndata: {\"error\":{\"code\":503,\"message\":\"boom\",\"status\":\"UNAVAILABLE\"}}\n"
        val calls = FakeCalls({ req ->
            if (req.url.encodedPath.contains("streamGenerateContent")) sseResponse(req, sse)
            else jsonResponse(req, 200, genJson("x"))
        })
        val events = client(calls).streamText("hi", "r1", null, com.penguiniq.ai.net.GenerationParams()).toList()
        assertEquals(listOf("partial text"), events.filterIsInstance<GenerationEvent.Delta>().map { it.delta })
        assertEquals(1, events.count { it.isTerminal })
        assertTrue(events.filterIsInstance<GenerationEvent.Failed>().isNotEmpty())
        // Only the primary was called; no fallback attempt after a delta.
        assertEquals(1, calls.seen.count { it.url.encodedPath.contains("streamGenerateContent") })
    }

    // 7) First-token deadline: hanging primary aborted, fallback answers.
    @Test
    fun stream_first_token_deadline_fails_over() = runBlocking {
        var ref: FakeCalls? = null
        val calls = FakeCalls({ req ->
            if (req.url.encodedPath.contains("streamGenerateContent") && modelOf(req) == "gemini-helium") {
                val call = ref!!.made.last()
                val body = ResponseBody.create(sseMedia, -1L, GatedSource(call).buffer())
                Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("m").body(body).build()
            } else if (req.url.encodedPath.contains("streamGenerateContent")) {
                sseResponse(req, "${sseData("after deadline")}\ndata: [DONE]\n")
            } else {
                jsonResponse(req, 200, genJson("x"))
            }
        })
        ref = calls
        val started = System.currentTimeMillis()
        val events = client(calls, deadlineMs = 400L)
            .streamText("hi", "r1", null, com.penguiniq.ai.net.GenerationParams()).toList()
        val elapsed = System.currentTimeMillis() - started
        val done = events.filterIsInstance<GenerationEvent.Completed>().single()
        assertEquals("after deadline", done.result.text)
        assertTrue("deadline failover took ${elapsed}ms", elapsed < 10_000L)
        assertEquals(1, events.count { it.isTerminal })
    }

    // 8) Vision: busy primary fails over, description still returned.
    @Test
    fun vision_503_fails_over() = runBlocking {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) + ByteArray(32) { 1 }
        val calls = FakeCalls({ req ->
            when (modelOf(req)) {
                "gemini-helium" -> jsonResponse(req, 503, "{\"error\":{\"code\":503,\"message\":\"busy\",\"status\":\"UNAVAILABLE\"}}")
                else -> jsonResponse(req, 200, genJson("Q1. What is drift velocity?"))
            }
        })
        val desc = client(calls).analyzeImage(jpeg, "image/jpeg", "r1")
        assertEquals("Q1. What is drift velocity?", desc)
        assertEquals(2, calls.seen.size)
    }

    // 9) Bundled config: schema 3 chain + validation rules.
    @Test
    fun bundled_waterfall_chain_and_validation() {
        val bundled = bundledPayload(AssetTextReader { "ASSET-TEXT" })
        assertEquals(3, bundled.schemaVersion)
        val gemini = bundled.providers.first { it.providerId == "gemini" }
        assertEquals("gemini-helium", gemini.generationModelId)
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite"),
            gemini.fallbackModels,
        )
        assertEquals(null, validateProvider(gemini))
        assertTrue(validateProvider(gemini.copy(fallbackModels = listOf("gemini-helium"))) != null)
        assertTrue(validateProvider(gemini.copy(fallbackModels = listOf("a", "a"))) != null)
        assertTrue(validateProvider(gemini.copy(fallbackModels = List(6) { "m$it" })) != null)
        assertTrue(validateProvider(gemini.copy(fallbackModels = listOf(""))) != null)
        assertEquals(20, bundled.quota.perModelRpdLimits["gemini-helium"])
    }

    // 10) IST reset label: PT midnight rendered in Indian time, incl. DST.
    @Test
    fun ist_reset_label_indian_time() {
        // Winter (PST, UTC-8): 2026-12-21 10:00 UTC -> next PT midnight
        // 2026-12-22 08:00 UTC -> 1:30 PM IST on 22 Dec.
        assertEquals(
            "22 Dec, 1:30 PM IST",
            UsageCalculator.formatResetIstLabel(Instant.parse("2026-12-21T10:00:00Z")),
        )
        // Summer (PDT, UTC-7): 2026-07-01 10:00 UTC -> midnight
        // 2026-07-02 07:00 UTC -> 12:30 PM IST on 2 Jul.
        assertEquals(
            "2 Jul, 12:30 PM IST",
            UsageCalculator.formatResetIstLabel(Instant.parse("2026-07-01T10:00:00Z")),
        )
        assertTrue(
            ModelHealthCalculator.exhaustedUntil(Instant.parse("2026-12-21T10:00:00Z").toEpochMilli()) >
                Instant.parse("2026-12-21T10:00:00Z").toEpochMilli(),
        )
    }
}
