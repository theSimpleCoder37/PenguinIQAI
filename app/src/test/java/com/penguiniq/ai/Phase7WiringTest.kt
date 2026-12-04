package com.penguiniq.ai

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.AnswerMaker
import com.penguiniq.ai.net.AssetTextReader
import com.penguiniq.ai.net.ConfigDisk
import com.penguiniq.ai.net.ConfigSource
import com.penguiniq.ai.net.bundledPayload
import com.penguiniq.ai.net.ConnectionTestGate
import com.penguiniq.ai.net.CredentialStore
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.RealStreamingFacade
import com.penguiniq.ai.net.RefreshOutcome
import com.penguiniq.ai.net.RemoteConfigManager
import com.penguiniq.ai.net.RemoteFetcher
import com.penguiniq.ai.net.RequestSnapshot
import com.penguiniq.ai.net.RetrievalEngine
import com.penguiniq.ai.net.SupabaseClient
import com.penguiniq.ai.net.SupabaseConfig
import com.penguiniq.ai.net.WirePayload
import com.penguiniq.ai.net.answerVariables
import com.penguiniq.ai.net.buddyVariables
import com.penguiniq.ai.net.chapterNumberOf
import com.penguiniq.ai.net.classNumberOf
import com.penguiniq.ai.net.connectionTestMessage
import com.penguiniq.ai.net.friendlyMessage
import com.penguiniq.ai.net.newRequestId
import com.penguiniq.ai.net.remoteJson
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Phase 7 wiring tests — real facade over fakes (JVM, no network).
 * Pins: chapter/class mapping, friendly copy, flags gate, language
 * variable integrity, missing-key zero-call, empty-retrieval passthrough,
 * request-id freshness, refresh-failure safety, connection-test policy.
 */
class Phase7WiringTest {

    private val jsonMedia = "application/json".toMediaType()
    private val sseMedia = "text/event-stream".toMediaType()

    private class FakeCall(private val req: Request, private val handler: (Request) -> Response) : Call {
        private var executed = false
        override fun request(): Request = req
        override fun execute(): Response {
            check(!executed)
            executed = true
            return handler(req)
        }
        override fun enqueue(responseCallback: Callback) {
            executed = true
            Thread {
                try {
                    responseCallback.onResponse(this, handler(req))
                } catch (e: IOException) {
                    responseCallback.onFailure(this, e)
                }
            }.start()
        }
        override fun cancel() = Unit
        override fun isExecuted(): Boolean = executed
        override fun isCanceled(): Boolean = false
        override fun clone(): Call = FakeCall(req, handler)
        override fun timeout(): okio.Timeout = okio.Timeout.NONE
    }

    private class FakeCalls(
        val handler: (Request) -> Response,
        val seen: MutableList<Request> = mutableListOf(),
        val bodies: MutableList<String> = mutableListOf(),
    ) : Call.Factory {
        override fun newCall(request: Request): Call {
            seen.add(request)
            request.body?.let { body ->
                val buffer = Buffer()
                body.writeTo(buffer)
                bodies.add(buffer.readUtf8())
            }
            return FakeCall(request, handler)
        }
    }

    private class FakeStore(var key: String? = "test-key") : CredentialStore {
        override suspend fun saveKey(providerId: String, key: String) { this.key = key }
        override suspend fun loadKey(providerId: String): String? = key
        override suspend fun clearKey(providerId: String) { key = null }
        override suspend fun hasKey(providerId: String): Boolean = key != null
    }

    private class MemDisk : ConfigDisk {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(json: String) { raw = json }
        override fun clear() { raw = null }
    }

    private fun jsonResponse(req: Request, code: Int, body: String): Response = Response.Builder()
        .request(req).protocol(Protocol.HTTP_1_1).code(code).message("m")
        .body(body.toResponseBody(jsonMedia)).build()

    private fun vectorJson(n: Int): String =
        "{\"embedding\":{\"values\":[" + (1..n).joinToString(",") { (it * 0.001f).toString() } + "]}}"

    private fun rpcRow(id: String, similarity: Double, title: String = "T $id", text: String = "drift speed current"): String =
        "{\"id\":\"$id\",\"display_text\":\"$text\",\"unit_title\":\"$title\"," +
            "\"section_path\":\"Physics > Ch7 X\",\"page_start\":114,\"page_end\":114," +
            "\"unit_type\":\"concept\",\"similarity\":$similarity}"

    private fun sseData(text: String): String =
        "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$text\"}]}}]}"

    /** Standard fake net: embed ok, one RPC row, SSE streaming, JSON generation. */
    private fun standardCalls(rpcBody: String? = "[${rpcRow("CLS11_PHY_CH07_S01_U001", 0.8)}]"): FakeCalls =
        FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") && req.url.encodedPath.contains("embedContent") ->
                    jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    jsonResponse(req, 200, rpcBody ?: "[]")
                req.url.encodedPath.contains("streamGenerateContent") -> {
                    val sse = "${sseData("Hello. ")}\n${sseData("Sources: [S1]")}\ndata: [DONE]\n"
                    Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("m")
                        .body(sse.toResponseBody(sseMedia)).build()
                }
                req.url.encodedPath.endsWith("/units") ->
                    jsonResponse(req, 200, "[]")
                else -> jsonResponse(req, 200, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Buddy hi\"}]}}]}")
            }
        })

    private fun configManager(payload: WirePayload? = null): RemoteConfigManager {
        val disk = MemDisk().apply {
            raw = payload?.let { remoteJson.encodeToString(it) }
        }
        return RemoteConfigManager(
            disk = disk,
            assets = AssetTextReader { "ASSET-TEXT" },
            appVersionCode = 1,
        )
    }

    /** F-01: bundled shape with one gate flipped, so cache activation is deterministic. */
    private fun payload(
        providerEnabled: Boolean = true,
        retrievalEnabled: Boolean = true,
    ): WirePayload {
        val base = bundledPayload(AssetTextReader { "ASSET-TEXT" })
        return base.copy(
            configVersion = "rc-test",
            minAppVersionCode = 1,
            providers = base.providers.map { it.copy(enabled = providerEnabled) },
            flags = base.flags.copy(retrievalEnabled = retrievalEnabled),
            fetchedAtMs = 1L,
        )
    }

    private fun facade(calls: FakeCalls, store: FakeStore = FakeStore(), manager: RemoteConfigManager = configManager()): RealStreamingFacade =
        RealStreamingFacade(
            credentialStore = store,
            remoteConfig = manager,
            supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")),
            calls = calls,
        )

    private fun answerSnapshot(query: String = "What is Newton's second law?", chapter: String? = "Laws of Motion"): RequestSnapshot =
        RequestSnapshot(
            requestId = newRequestId(),
            tool = Tool.ANSWER,
            query = query,
            subject = "Physics",
            chapter = chapter,
            buddyMode = BuddyMode.SIMPLE,
            attachment = null,
            conversation = emptyList(),
            providerId = "",
            configVersion = "",
            createdAtMs = 0L,
        )

    // 1. chapter mapping: known / All / unknown / Maths2 edge
    @Test
    fun chapterNumber_mapping() {
        assertEquals(4, chapterNumberOf("Physics", "Laws of Motion"))
        assertNull(chapterNumberOf("Physics", null)) // All chapters → boost off
        assertNull(chapterNumberOf("Physics", "No Such Chapter"))
        assertNull(chapterNumberOf("No Subject", "Laws of Motion"))
        assertEquals(9, chapterNumberOf("Maths 2", "Differentiation"))
    }

    // 2. class guard: only Class 11 passes
    @Test
    fun classNumber_guard() {
        assertEquals(11, classNumberOf("Class 11"))
        assertNull(classNumberOf("Class 12th"))
        assertNull(classNumberOf(null))
        assertNull(classNumberOf("Class 11th "))
    }

    // 3. friendly copy for every failure family
    @Test
    fun friendlyMessage_copy() {
        assertEquals(
            "Add your Gemini API key first — open Settings and paste your key.",
            friendlyMessage(NetworkFailure.MissingApiKey("r")),
        )
        assertEquals(
            "That API key isn't working. Check the key in Settings, or create a new one at aistudio.google.com.",
            friendlyMessage(NetworkFailure.Unauthorized("r")),
        )
        assertEquals(
            "That API key isn't working. Check the key in Settings, or create a new one at aistudio.google.com.",
            friendlyMessage(NetworkFailure.Forbidden("r")),
        )
        assertEquals(
            "The request limit for this key has been reached. Wait for it to reset, or try a different key in Settings.",
            friendlyMessage(NetworkFailure.QuotaExceeded("r")),
        )
        assertEquals(
            "No internet connection. Check your network and try again.",
            friendlyMessage(NetworkFailure.Offline("r")),
        )
        assertEquals(
            "No internet connection. Check your network and try again.",
            friendlyMessage(NetworkFailure.Dns("r")),
        )
        assertEquals(
            "The request took too long. Check your connection and try again.",
            friendlyMessage(NetworkFailure.Timeout("r")),
        )
        assertEquals(
            "Secure connection failed. Check your internet and try again.",
            friendlyMessage(NetworkFailure.Tls("r")),
        )
        assertEquals(
            "Textbook data couldn't be accessed right now. Please try again in a bit.",
            friendlyMessage(NetworkFailure.SupabaseRlsDenied("r")),
        )
        assertEquals(
            "Couldn't load app settings. Your last saved settings will be used.",
            friendlyMessage(NetworkFailure.RemoteConfigUnavailable("r")),
        )
        assertEquals(
            "App settings update was invalid. Your saved settings will be used.",
            friendlyMessage(NetworkFailure.RemoteConfigInvalid("r", "x")),
        )
        assertEquals(
            "I couldn't find this in your textbook. Try rephrasing, or pick a different chapter.",
            friendlyMessage(NetworkFailure.EmptyContext("r")),
        )
        assertEquals("No answer came back. Please try again.", friendlyMessage(NetworkFailure.EmptyGeneration("r")))
        assertEquals(
            "Something unexpected came back from the server. Please try again.",
            friendlyMessage(NetworkFailure.MalformedResponse("r")),
        )
        assertEquals(
            "That image couldn't be used. Try a clearer photo or a different image.",
            friendlyMessage(NetworkFailure.UnsupportedImage("r", "bad")),
        )
        assertEquals(
            "This feature isn't available with your current setup.",
            friendlyMessage(NetworkFailure.UnsupportedProviderCapability("r", "vision")),
        )
        assertEquals("Something went wrong. Please try again.", friendlyMessage(NetworkFailure.Unknown("r")))
        // 5xx keeps its status: transient provider outage gets an accurate message.
        assertEquals(
            "Google's servers are temporarily busy. Please try again in a moment.",
            friendlyMessage(NetworkFailure.Unknown("r", httpStatus = 503)),
        )
        assertNull(friendlyMessage(NetworkFailure.Cancelled("r"))) // silent reset
        // validation reasons
        assertEquals("Pick a subject first", friendlyMessage(NetworkFailure.Validation("r", "subject is required")))
        assertEquals("Type a question or attach an image", friendlyMessage(NetworkFailure.Validation("r", "empty question with no image")))
        assertEquals("Pick a chapter first", friendlyMessage(NetworkFailure.Validation("r", "exercise requires a chapter")))
        assertEquals(
            "Class 12 is coming soon — Class 11 works today.",
            friendlyMessage(NetworkFailure.Validation("r", "class not available")),
        )
        assertEquals(
            "This tool is temporarily unavailable.",
            friendlyMessage(NetworkFailure.Validation("r", "tool disabled")),
        )
        assertEquals(
            "Textbook data isn't set up yet.",
            friendlyMessage(NetworkFailure.Validation("r", "supabase not configured")),
        )
        // retry-after appends rounded-up minutes
        assertEquals(
            "The request limit for this key has been reached. Wait for it to reset, or try a different key in Settings. Try again in about 3 minutes.",
            friendlyMessage(NetworkFailure.RateLimited("r", retryAfterSecs = 125)),
        )
    }

    // 4. flags gate: disabled tool → typed failure, ZERO network
    @Test
    fun facade_flags_gate_zero_network() = runBlocking {
        val calls = standardCalls()
        val manager = configManager()
        val base = remoteJson.decodeFromString<WirePayload>(manager.encodeCurrent())
        val disabled = base.copy(flags = base.flags.copy(answerMakerEnabled = false))
        manager.refresh(RemoteFetcher { remoteJson.encodeToString(disabled) })
        val events = facade(calls, manager = manager).streamAnswer(answerSnapshot()).toList()
        val failed = events.filterIsInstance<GenerationEvent.Failed>().single()
        assertTrue(failed.failure is NetworkFailure.Validation)
        assertTrue(calls.seen.isEmpty())
    }

    // 5a. buddy variable block carries exact Hinglish; answer block has NO language line
    @Test
    fun variable_language_integrity() = runBlocking {
        val calls = standardCalls()
        val f = facade(calls)
        val buddy = RequestSnapshot(
            requestId = newRequestId(), tool = Tool.BUDDY, query = "friction samjhao",
            subject = "Physics", chapter = "Laws of Motion", buddyMode = BuddyMode.HINGLISH,
            attachment = null, conversation = emptyList(), providerId = "", configVersion = "", createdAtMs = 0L,
        )
        val events = f.streamAnswer(buddy).toList()
        assertTrue(events.last() is GenerationEvent.Completed)
        val genBody = calls.bodies.first { it.contains("user_query:") }
        assertTrue(genBody.contains("language: Simple Hinglish"))
        assertTrue(genBody.contains("chapter: 4"))
        assertTrue(genBody.contains("subject: Physics"))
        assertFalse(genBody.contains("subject: PHY\n"))

        val calls2 = standardCalls()
        val f2 = facade(calls2)
        val answerEvents = f2.streamAnswer(answerSnapshot(chapter = null)).toList()
        assertTrue(answerEvents.last() is GenerationEvent.Completed)
        val answerBody = calls2.bodies.first { it.contains("user_query:") }
        assertFalse(answerBody.contains("language:"))
        assertTrue(answerBody.contains("chapter: not specified"))
    }

    // 5b. empty units → [NO_SOURCE_CONTEXT] token, generation still called
    @Test
    fun empty_retrieval_still_generates() = runBlocking {
        val calls = standardCalls(rpcBody = "[]")
        val events = facade(calls).streamAnswer(answerSnapshot()).toList()
        assertTrue(events.last() is GenerationEvent.Completed)
        val answerBody = calls.bodies.first { it.contains("user_query:") }
        assertTrue(answerBody.contains("[NO_SOURCE_CONTEXT]"))
        // generation still ran: embed body + variables body both sent
        assertTrue(calls.bodies.any { it.contains("outputDimensionality") })
        assertTrue(calls.bodies.any { it.contains("user_query:") })
    }

    // 6. missing key → MissingApiKey with zero HTTP calls (answer path)
    @Test
    fun missing_key_zero_calls() = runBlocking {
        val calls = standardCalls()
        val events = facade(calls, store = FakeStore(null)).streamAnswer(answerSnapshot()).toList()
        val failed = events.filterIsInstance<GenerationEvent.Failed>().single()
        assertTrue(failed.failure is NetworkFailure.MissingApiKey)
        assertTrue(calls.seen.isEmpty())
    }

    // F-01: a provider marked disabled must fail before any HTTP attempt.
    @Test
    fun disabled_provider_zero_network() = runBlocking {
        val calls = standardCalls()
        val events = facade(calls, manager = configManager(payload(providerEnabled = false)))
            .streamAnswer(answerSnapshot())
            .toList()
        val failed = events.filterIsInstance<GenerationEvent.Failed>().single()
        val failure = failed.failure as NetworkFailure.UnsupportedProviderCapability
        assertEquals("generation", failure.capability)
        assertTrue(calls.seen.isEmpty())
    }

    // F-01: retrievalEnabled=false must not embed or call match_units.
    @Test
    fun retrieval_disabled_zero_network() = runBlocking {
        val calls = standardCalls()
        val events = facade(calls, manager = configManager(payload(retrievalEnabled = false)))
            .streamAnswer(answerSnapshot())
            .toList()
        val failed = events.filterIsInstance<GenerationEvent.Failed>().single()
        val failure = failed.failure as NetworkFailure.UnsupportedProviderCapability
        assertEquals("retrieval", failure.capability)
        assertTrue(calls.seen.isEmpty())
    }

    // 8. retry freshness: every snapshot/request id is unique
    @Test
    fun request_ids_unique() {
        assertNotEquals(newRequestId(), newRequestId())
    }

    // 9. refresh failure keeps bundled state intact
    @Test
    fun refresh_failure_keeps_bundled() = runBlocking {
        val manager = configManager()
        assertEquals(ConfigSource.BUNDLED, manager.current.source)
        val outcome = manager.refresh(RemoteFetcher { throw IOException("offline") })
        assertTrue(outcome is RefreshOutcome.FetchUnavailable)
        assertEquals(ConfigSource.BUNDLED, manager.current.source)
    }

    // 10. connection-test gate: single flight + 3 s cooldown; outcome copy
    @Test
    fun connection_gate_and_copy() {
        val gate = ConnectionTestGate()
        assertTrue(gate.tryAcquire(1_000L, running = false))
        assertFalse(gate.tryAcquire(2_000L, running = false)) // cooldown
        assertTrue(gate.tryAcquire(4_001L, running = false)) // elapsed
        assertFalse(gate.tryAcquire(9_999L, running = true)) // single flight
        assertEquals(
            "This key isn't valid. Check it or make a new one at aistudio.google.com.",
            connectionTestMessage(NetworkFailure.Unauthorized("r")),
        )
        assertEquals(
            "No internet — connect and try again.",
            connectionTestMessage(NetworkFailure.Dns("r")),
        )
        assertEquals(
            "Key works, but its request limit is over. Wait for it to reset or try a different key.",
            connectionTestMessage(NetworkFailure.RateLimited("r")),
        )
        assertEquals(
            "Google's server didn't respond. Try again in a bit.",
            connectionTestMessage(NetworkFailure.Timeout("r")),
        )
    }

    // Batch 2 (#8): SendCooldown blocks rapid-fire, allows after cooldown.
    @Test
    fun send_cooldown_blocks_rapid_fire() {
        val cd = com.penguiniq.ai.net.SendCooldown()
        assertTrue(cd.tryAcquire(1_000L))
        assertFalse(cd.tryAcquire(1_500L)) // 500 ms after — within 1 s window
        assertFalse(cd.tryAcquire(1_999L)) // 999 ms after — still within
        assertTrue(cd.tryAcquire(2_001L))  // 1001 ms — cooldown elapsed
    }

    // Batch 2 (#8): first attempt is always accepted (no prior send).
    @Test
    fun send_cooldown_first_attempt_always_allowed() {
        val cd = com.penguiniq.ai.net.SendCooldown()
        assertTrue(cd.tryAcquire(0L))
        // After a long gap, still allowed (cooldown measured from last send).
        assertTrue(cd.tryAcquire(60_000L))
    }

    // Batch 2 (#8): custom cooldown duration honored.
    @Test
    fun send_cooldown_custom_duration() {
        val cd = com.penguiniq.ai.net.SendCooldown(cooldownMs = 500L)
        assertTrue(cd.tryAcquire(1_000L))
        assertFalse(cd.tryAcquire(1_300L))  // 300 ms — blocked
        assertTrue(cd.tryAcquire(1_501L))   // 501 ms — allowed
    }

    // §10 variable trace: canonical subject, [NO_SOURCE_CONTEXT], buddy history budget
    @Test
    fun variable_trace_table() {
        // subject canonical ("Physics", never "PHY"); chapter number; empty units token
        val block = answerVariables("Physics", 4, null, "q?", null, emptyList())
        assertTrue(block.contains("subject: Physics"))
        assertTrue(block.contains("chapter: 4"))
        assertTrue(block.contains("marks: not specified"))
        assertTrue(block.contains("user_query: q?"))
        assertTrue(block.contains("units:"))
        assertTrue(block.contains("[NO_SOURCE_CONTEXT]"))
        // buddy: history capped at 6 turns (last 6 win)
        val history = (1..8).map { com.penguiniq.ai.net.BuddyTurn("q$it", "a$it") }
        val buddy = buddyVariables("Physics", 11, null, "Simple Hinglish", "latest?", null, history, emptyList())
        assertTrue(buddy.contains("class: 11"))
        assertTrue(buddy.contains("language: Simple Hinglish"))
        assertTrue(buddy.contains("chapter: not specified"))
        assertTrue(buddy.contains("[NO_SOURCE_CONTEXT]"))
        assertFalse(buddy.contains("Turn 1 user: q1"))
        assertTrue(buddy.contains("q8"))
    }

    // AnswerMaker no longer takes a language (asset has no language input)
    @Test
    fun answer_stream_without_language() = runBlocking {
        val calls = standardCalls()
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon"))
        val maker = AnswerMaker(RetrievalEngine(gemini, supabase), gemini, { "STUB" })
        val events = maker.streamAnswers(
            "Physics", 11, listOf(maker.normalizeQuestion("drift speed now", 0)), requestId = "r1",
        ).toList()
        assertTrue(events.last() is AnswerMaker.QuestionEvent.Completed)
        assertFalse(calls.bodies.first { it.contains("user_query:") }.contains("language:"))
    }
}
