package com.penguiniq.ai

import com.penguiniq.ai.data.MockAiService
import com.penguiniq.ai.net.AiServiceGraph
import com.penguiniq.ai.net.BridgedFailure
import com.penguiniq.ai.net.GEMINI_API_HEADER
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.failureForStatus
import com.penguiniq.ai.net.terminalOutcome
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 4 transport tests — pure JVM over a fake OkHttp [Call.Factory].
 * No network, no keys. Every policy branch is pinned: header-only auth,
 * delta-only streaming, bounded retry, typed errors, cancellation.
 */
class Phase4TransportTest {

    private val jsonMedia = "application/json".toMediaType()
    private val sseMedia = "text/event-stream".toMediaType()

    private class FakeCall(
        private val req: Request,
        private val handler: (Request) -> Response,
    ) : Call {
        private val executed = AtomicBoolean(false)
        @Volatile var cancelCalls = 0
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
        override fun cancel() {
            cancelCalls++
            canceledFlag = true
        }
        override fun isExecuted(): Boolean = executed.get()
        override fun isCanceled(): Boolean = canceledFlag
        override fun clone(): Call = FakeCall(req, handler)
        override fun timeout(): Timeout = Timeout.NONE
    }

    private class FakeCalls(
        val handler: (Request) -> Response,
        val seen: MutableList<Request> = mutableListOf(),
        val calls: MutableList<FakeCall> = mutableListOf(),
    ) : Call.Factory {
        override fun newCall(request: Request): Call {
            seen.add(request)
            return FakeCall(request, handler).also { calls.add(it) }
        }
    }

    private fun jsonResponse(req: Request, code: Int, body: String, retryAfter: String? = null): Response {
        val builder = Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("m")
            .body(body.toResponseBody(jsonMedia))
        if (retryAfter != null) builder.header("Retry-After", retryAfter)
        return builder.build()
    }

    private fun sseResponse(req: Request, body: String): Response = Response.Builder()
        .request(req)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("m")
        .body(body.toResponseBody(sseMedia))
        .build()

    private val key = KeyProvider { "test-key" }
    private val noKey = KeyProvider { null }

    private fun client(
        calls: Call.Factory,
        provider: KeyProvider = key,
    ) = GeminiClient(
        calls = calls,
        keyProvider = provider,
        baseUrl = "https://generativelanguage.googleapis.com",
        model = "gemini-3.5-flash-lite",
        providerId = "gemini",
    )

    private fun vectorJson(n: Int, zero: Boolean = false): String {
        val values = (1..n).joinToString(",") { if (zero) "0.0" else (it * 0.001f).toString() }
        return "{\"embedding\":{\"values\":[$values]}}"
    }

    private fun sseData(text: String): String =
        "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$text\"}]}}]}"

    // key travels in the header only, never in the URL
    @Test
    fun embed_uses_header_auth_without_url_key() = runBlocking {        val calls = FakeCalls({ req -> jsonResponse(req, 200, vectorJson(768)) })
        val values = client(calls).embedQuery("hello", requestId = "r1")
        assertEquals(768, values.size)
        val sent = calls.seen.single()
        assertEquals("test-key", sent.header(GEMINI_API_HEADER))
        assertTrue(sent.url.queryParameterNames.isEmpty())
        assertTrue(!sent.url.toString().contains("key="))
    }

    // Regression pin: defaulted encoding fields must reach the wire. kotlinx
    // Json drops defaulted properties unless encodeDefaults=true; losing
    // taskType/outputDimensionality silently yields 3072-dim untyped vectors.
    @Test
    fun embed_request_carries_task_and_dimensions() = runBlocking {
        var sentBody = ""
        val calls = FakeCalls({ req ->
            val buffer = Buffer()
            req.body?.writeTo(buffer)
            sentBody = buffer.readUtf8()
            jsonResponse(req, 200, vectorJson(768))
        })
        client(calls).embedQuery("hello", requestId = "r1")
        assertTrue(sentBody.contains("RETRIEVAL_QUERY"))
        assertTrue(sentBody.contains("768"))
    }

    // embedding shape enforced
    @Test
    fun embed_rejects_wrong_dimensions() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 200, vectorJson(4)) })
        try {
            client(calls).embedQuery("hello", requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.MalformedResponse)
        }
    }

    @Test
    fun embed_rejects_zero_vector() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 200, vectorJson(768, zero = true)) })
        try {
            client(calls).embedQuery("hello", requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.MalformedResponse)
        }
    }

    // 400 stops immediately (Gemini reports bad keys as 400)
    @Test
    fun embed_400_is_unauthorized_without_retry() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 400, "{}") })
        try {
            client(calls).embedQuery("hello", requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.Unauthorized)
        }
        assertEquals(1, calls.seen.size)
    }

    // 429 with a long retry-after (daily-limit shape) surfaces immediately
    @Test
    fun embed_429_surfaces_retry_guidance() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 429, "{}", retryAfter = "20") })
        try {
            client(calls).embedQuery("hello", requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: BridgedFailure) {
            val failure = e.failure as NetworkFailure.RateLimited
            assertEquals(20L, failure.retryAfterSecs)
        }
        assertEquals(1, calls.seen.size)
    }

    // Batch 2 (#8): 429 with a short retry-after auto-retries once, honoring the delay
    @Test
    fun embed_429_short_retry_after_retries_once() = runBlocking {
        val attempts = AtomicInteger(0)
        val calls = FakeCalls({ req ->
            if (attempts.incrementAndGet() == 1) jsonResponse(req, 429, "{}", retryAfter = "1")
            else jsonResponse(req, 200, vectorJson(768))
        })
        val start = System.currentTimeMillis()
        val values = client(calls).embedQuery("hello", requestId = "r1")
        val elapsed = System.currentTimeMillis() - start
        assertEquals(768, values.size)
        assertEquals(2, attempts.get())
        assertTrue(
            "retry must honor retry-after ≈1s, elapsed=${elapsed}ms",
            elapsed >= 700L,
        )
    }

    // Batch 2 (#8): long retry-after stays a surface-only failure
    @Test
    fun embed_429_long_retry_after_no_retry() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 429, "{}", retryAfter = "60") })
        try {
            client(calls).embedQuery("hello", requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.RateLimited)
        }
        assertEquals(1, calls.seen.size)
    }

    // Batch 2 (#8): streaming also auto-retries a short 429 pre-delta
    @Test
    fun stream_429_short_retry_after_retries_once() = runBlocking {
        val attempts = AtomicInteger(0)
        val calls = FakeCalls({ req ->
            if (attempts.incrementAndGet() == 1) jsonResponse(req, 429, "{}", retryAfter = "1")
            else sseResponse(req, "${sseData("hello")}\ndata: [DONE]\n")
        })
        val events = client(calls).streamText("hello", requestId = "r1").toList()
        assertEquals(2, attempts.get())
        val terminal = terminalOutcome(events)
        assertTrue(terminal is GenerationEvent.Completed)
    }

    // 5xx retries exactly once pre-delta, then succeeds
    @Test
    fun embed_500_retries_once_then_succeeds() = runBlocking {
        val attempts = AtomicInteger(0)
        val calls = FakeCalls({ req ->
            if (attempts.incrementAndGet() == 1) jsonResponse(req, 500, "{}")
            else jsonResponse(req, 200, vectorJson(768))
        })
        assertEquals(768, client(calls).embedQuery("hello", requestId = "r1").size)
        assertEquals(2, attempts.get())
    }

    // 503 keeps its upstream status so the UI can show a specific message
    @Test
    fun failure_for_503_keeps_http_status() {
        val failure = failureForStatus(503, emptyMap(), "r1", "gemini")
        assertTrue(failure is NetworkFailure.Unknown)
        assertEquals(503, (failure as NetworkFailure.Unknown).httpStatus)
    }

    // persistent 5xx fails after the bound
    @Test
    fun embed_500_twice_fails() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 500, "{}") })
        try {
            client(calls).embedQuery("hello", requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.Unknown)
        }
        assertEquals(2, calls.seen.size)
    }

    // missing key issues zero requests
    @Test
    fun missing_key_sends_nothing_embed() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 200, vectorJson(768)) })
        try {
            client(calls, noKey).embedQuery("hello", requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.MissingApiKey)
        }
        assertTrue(calls.seen.isEmpty())
    }

    @Test
    fun missing_key_sends_nothing_stream() = runBlocking {
        val calls = FakeCalls({ req -> sseResponse(req, sseData("hi")) })
        val events = client(calls, noKey).streamText("hello", requestId = "r1").toList()
        assertTrue(events.first() is GenerationEvent.Started)
        val terminal = terminalOutcome(events)
        assertTrue(terminal is GenerationEvent.Failed)
        assertTrue((terminal as GenerationEvent.Failed).failure is NetworkFailure.MissingApiKey)
        assertTrue(calls.seen.isEmpty())
    }

    // generate returns text; empty candidates are EmptyGeneration
    @Test
    fun generate_returns_text() = runBlocking {
        val calls = FakeCalls({ req ->
            jsonResponse(req, 200, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Hi there\"}]}}]}")
        })
        val result = client(calls).generateText("hello", requestId = "r1")
        assertEquals("Hi there", result.text)
    }

    @Test
    fun generate_empty_is_not_success() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 200, "{\"candidates\":[]}") })
        try {
            client(calls).generateText("hello", requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.EmptyGeneration)
        }
    }

    // streaming emits new deltas only with exactly one terminal
    @Test
    fun stream_deltas_only_single_terminal() = runBlocking {
        val body = "${sseData("Hello ")}\n\n${sseData("world")}\ndata: [DONE]\n"
        val calls = FakeCalls({ req -> sseResponse(req, body) })
        val events = client(calls).streamText("hello", requestId = "r1").toList()
        assertTrue(events.first() is GenerationEvent.Started)
        assertEquals(listOf("Hello ", "world"), events.filterIsInstance<GenerationEvent.Delta>().map { it.delta })
        val terminals = events.filter { it.isTerminal }
        assertEquals(1, terminals.size)
        assertEquals("Hello world", (terminals.single() as GenerationEvent.Completed).result.text)
    }

    // keep-alive, blanks, and malformed lines are skipped
    @Test
    fun stream_skips_noise_lines() = runBlocking {
        val body = ": keep-alive\n\n${sseData("a")}\ndata: {oops\n${sseData("b")}\nnoise\n"
        val calls = FakeCalls({ req -> sseResponse(req, body) })
        val events = client(calls).streamText("hello", requestId = "r1").toList()
        assertEquals(listOf("a", "b"), events.filterIsInstance<GenerationEvent.Delta>().map { it.delta })
        assertTrue(terminalOutcome(events) is GenerationEvent.Completed)
    }

    // mid-stream disconnect fails without retry (output already began)
    @Test
    fun stream_mid_disconnect_fails_without_retry() = runBlocking {
        lateinit var calls: FakeCalls
        calls = FakeCalls({ req ->
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("m")
                .body(gatedBody(calls, listOf(sseData("partial")), failAfterLines = 1))
                .build()
        })
        val events = client(calls).streamText("hello", requestId = "r1").toList()
        assertEquals(listOf("partial"), events.filterIsInstance<GenerationEvent.Delta>().map { it.delta })
        val terminal = terminalOutcome(events)
        assertTrue(terminal is GenerationEvent.Failed)
        assertEquals(1, calls.seen.size)
    }

    // pre-token disconnect retries once, totaled two attempts
    @Test
    fun stream_pre_token_disconnect_retries_once() = runBlocking {
        val attempts = AtomicInteger(0)
        val calls = FakeCalls({ req ->
            if (attempts.incrementAndGet() == 1) throw IOException("reset by peer")
            else sseResponse(req, sseData("recovered"))
        })
        val events = client(calls).streamText("hello", requestId = "r1").toList()
        assertTrue(terminalOutcome(events) is GenerationEvent.Completed)
        assertEquals(2, attempts.get())
    }

    // empty final output is failure, never success
    @Test
    fun stream_empty_final_is_failure() = runBlocking {
        val calls = FakeCalls({ req -> sseResponse(req, "data: [DONE]\n") })
        val terminal = terminalOutcome(client(calls).streamText("hello", requestId = "r1").toList())
        assertTrue(terminal is GenerationEvent.Failed)
        assertTrue((terminal as GenerationEvent.Failed).failure is NetworkFailure.EmptyGeneration)
    }

    // HTTP error mid-setup fails typed without retry
    @Test
    fun stream_403_fails_typed() = runBlocking {
        val calls = FakeCalls({ req -> jsonResponse(req, 403, "{}") })
        val terminal = terminalOutcome(client(calls).streamText("hello", requestId = "r1").toList())
        assertTrue(terminal is GenerationEvent.Failed)
        assertTrue((terminal as GenerationEvent.Failed).failure is NetworkFailure.Forbidden)
        assertEquals(1, calls.seen.size)
    }

    // in-stream provider error object maps to typed failure
    @Test
    fun stream_error_object_maps_typed() = runBlocking {
        val body = "${sseData("partial")}\ndata: {\"error\":{\"code\":401,\"message\":\"x\",\"status\":\"UNAUTHENTICATED\"}}\n"
        val calls = FakeCalls({ req -> sseResponse(req, body) })
        val events = client(calls).streamText("hello", requestId = "r1").toList()
        assertEquals(listOf("partial"), events.filterIsInstance<GenerationEvent.Delta>().map { it.delta })
        val terminal = terminalOutcome(events)
        assertTrue(terminal is GenerationEvent.Failed)
        assertTrue((terminal as GenerationEvent.Failed).failure is NetworkFailure.Unauthorized)
    }

    // cancellation aborts the call, propagates, and emits no terminal.
    // (A cancelled collector cannot receive a Cancelled event — delivery to
    // a dead collector would hang or fabricate — so cancellation is observed
    // as abort + CancellationException + absence of any terminal.)
    @Test
    fun stream_cancel_aborts_propagates_without_terminal() = runBlocking {
        val firstLine = sseData("first")
        lateinit var calls: FakeCalls
        calls = FakeCalls({ req ->
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("m")
                .body(gatedBody(calls, listOf(firstLine)))
                .build()
        })
        val seen = mutableListOf<GenerationEvent>()
        val job = launch {
            client(calls).streamText("hello", requestId = "r1").onEach { seen.add(it) }.toList()
        }
        // Wait for the first delta, then cancel mid-stream.
        var waited = 0
        while (seen.filterIsInstance<GenerationEvent.Delta>().isEmpty() && waited < 100) {
            delay(50)
            waited++
        }
        assertEquals(listOf("first"), seen.filterIsInstance<GenerationEvent.Delta>().map { it.delta })
        job.cancel()
        val joined = kotlinx.coroutines.withTimeoutOrNull(10_000L) { job.join() }
        assertTrue("cancelled collection must terminate, seen=$seen", joined != null)
        assertTrue("cancelled job must complete cancelled", job.isCancelled)
        assertTrue("call must have been aborted", calls.calls.all { it.cancelCalls > 0 })
        assertTrue("no terminal may follow cancellation", seen.none { it.isTerminal })
    }

    private class GatedSource(
        private val call: FakeCall,
        lines: List<String>,
        private val failAfterLines: Int = Int.MAX_VALUE,
    ) : Source {
        private val queue = ArrayDeque(lines)
        private var emitted = 0
        override fun read(sink: Buffer, byteCount: Long): Long {
            while (true) {
                if (call.canceledFlag) throw IOException("Canceled")
                if (emitted >= failAfterLines) throw IOException("connection reset")
                val next = queue.removeFirstOrNull()
                if (next != null) {
                    emitted++
                    sink.writeUtf8(next + "\n")
                    return (next.length + 1).toLong()
                }
                Thread.sleep(10)
            }
        }
        override fun timeout(): Timeout = Timeout.NONE
        override fun close() = Unit
    }

    private fun gatedBody(calls: FakeCalls, lines: List<String>, failAfterLines: Int = Int.MAX_VALUE): ResponseBody {
        val source = GatedSource(calls.calls.last(), lines, failAfterLines)
        return object : ResponseBody() {
            override fun contentType(): okhttp3.MediaType? = sseMedia
            override fun contentLength(): Long = -1L
            override fun source(): okio.BufferedSource = source.buffer()
        }
    }

    // service graph: explicit selection, no silent mock
    @Test
    fun graph_rejects_mock_when_disabled_without_real() {
        try {
            AiServiceGraph.create(real = null, enableMock = false)
            assertTrue("expected failure", false)
        } catch (e: IllegalArgumentException) {
            // Explicit, greppable refusal.
        }
    }

    @Test
    fun graph_mock_is_explicit_opt_in() {
        assertTrue(AiServiceGraph.create(real = null, enableMock = true) is MockAiService)
    }
}
