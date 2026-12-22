package com.penguiniq.ai

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.AssetTextReader
import com.penguiniq.ai.net.BUDDY_ANCHOR_THRESHOLD
import com.penguiniq.ai.net.BUDDY_MAX_HISTORY_CHARS_PER_TURN
import com.penguiniq.ai.net.BUDDY_MAX_HISTORY_TURNS
import com.penguiniq.ai.net.BuddyState
import com.penguiniq.ai.net.BuddyTurn
import com.penguiniq.ai.net.ChapterArg
import com.penguiniq.ai.net.ConfigDisk
import com.penguiniq.ai.net.CredentialStore
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.LearnerBuddy
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.PhaseKey
import com.penguiniq.ai.net.RealStreamingFacade
import com.penguiniq.ai.net.RemoteConfigManager
import com.penguiniq.ai.net.RequestSnapshot
import com.penguiniq.ai.net.RetrievalEngine
import com.penguiniq.ai.net.SupabaseClient
import com.penguiniq.ai.net.SupabaseConfig
import com.penguiniq.ai.net.buddyStateFromJson
import com.penguiniq.ai.net.buddyVariables
import com.penguiniq.ai.net.newRequestId
import com.penguiniq.ai.net.rebuildBuddyHistory
import com.penguiniq.ai.net.restoreBuddyState
import com.penguiniq.ai.net.toSnapshotJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.IOException

/**
 * Phase 10 — Buddy continuity: anchor invariants, streamTurn semantics
 * (commit-on-success only), history budget lock, snapshot round-trip,
 * resumed-history parity, facade streaming + no-commit-on-failure.
 */
class Phase10BuddyTest {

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

    private fun genJson(text: String): String =
        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$text\"}]}}]}"

    private fun buddyParts(
        gemini: GeminiClient,
        engine: RetrievalEngine,
    ): LearnerBuddy = LearnerBuddy(engine, gemini, { "STUB" })

    private fun standardPair(): Pair<GeminiClient, RetrievalEngine> {
        val calls = FakeCalls({ req ->
            when {
                req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    jsonResponse(req, 200, "[${rpcRow("U1", 0.8, title = "Drift Speed")}]")
                else -> jsonResponse(req, 200, genJson("Buddy says hi"))
            }
        })
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon"))
        return gemini to RetrievalEngine(gemini, supabase)
    }

    // ---- §4 anchor invariants ----

    @Test
    fun anchor_threshold_locked() {
        assertEquals(0.60, BUDDY_ANCHOR_THRESHOLD, 0.0)
        assertEquals(6, BUDDY_MAX_HISTORY_TURNS)
        assertEquals(1200, BUDDY_MAX_HISTORY_CHARS_PER_TURN)
    }

    @Test
    fun query_only_always_first_low_score_triggers_assisted() = runBlocking {
        var rpcCount = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCount++
                    if (rpcCount == 1) {
                        jsonResponse(req, 200, "[${rpcRow("LOW", 0.10, title = "Other", text = "zzz qqq unrelated")}]")
                    } else {
                        jsonResponse(req, 200, "[${rpcRow("HIGH", 0.90, title = "Drift Speed", text = "drift speed electrons")}]")
                    }
                }
                else -> jsonResponse(req, 200, genJson("ok"))
            }
        })
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val engine = RetrievalEngine(gemini, SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")))
        val buddy = buddyParts(gemini, engine)
        val state = BuddyState(subject = "Physics", classNumber = 11, language = "Simple Hinglish", anchor = "Drift Speed")
        val result = buddy.turn("ye samajh nahi aaya", "Physics", state, requestId = "r1")
        assertEquals(2, rpcCount) // query-only first, assisted second
        assertTrue(result.anchorUsed)
        assertEquals(listOf("HIGH"), result.citations.map { it.unitId })
    }

    @Test
    fun assisted_tie_stays_query_only() = runBlocking {
        var rpcCount = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCount++
                    jsonResponse(req, 200, "[${rpcRow("SAME", 0.10, title = "Same", text = "zzz qqq")}]")
                }
                else -> jsonResponse(req, 200, genJson("ok"))
            }
        })
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val engine = RetrievalEngine(gemini, SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")))
        val buddy = buddyParts(gemini, engine)
        val state = BuddyState(subject = "Physics", classNumber = 11, language = "Simple Hinglish", anchor = "Drift Speed")
        val result = buddy.turn("ye samajh nahi aaya", "Physics", state, requestId = "r1")
        assertEquals(2, rpcCount)
        assertFalse(result.anchorUsed) // tie → query-only wins
    }

    @Test
    fun high_score_no_assisted_call() = runBlocking {
        var rpcCount = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCount++
                    jsonResponse(req, 200, "[${rpcRow("U1", 0.95, title = "Drift Speed", text = "drift speed")}]")
                }
                else -> jsonResponse(req, 200, genJson("ok"))
            }
        })
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val engine = RetrievalEngine(gemini, SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")))
        val buddy = buddyParts(gemini, engine)
        val state = BuddyState(subject = "Physics", classNumber = 11, language = "Simple Hinglish", anchor = "Drift Speed")
        val result = buddy.turn("drift speed?", "Physics", state, requestId = "r1")
        assertEquals(1, rpcCount)
        assertFalse(result.anchorUsed)
    }

    @Test
    fun no_anchor_single_call() = runBlocking {
        var rpcCount = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCount++
                    jsonResponse(req, 200, "[${rpcRow("U1", 0.10, title = "X", text = "zzz")}]")
                }
                else -> jsonResponse(req, 200, genJson("ok"))
            }
        })
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val engine = RetrievalEngine(gemini, SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")))
        buddyParts(gemini, engine).turn("ye samajh nahi aaya", "Physics", BuddyState(), requestId = "r1")
        assertEquals(1, rpcCount) // no anchor → never assisted
    }

    @Test
    fun turn_failure_throws_typed() = runBlocking {
        val calls = FakeCalls({ req ->
            when {
                req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    jsonResponse(req, 200, "[${rpcRow("U1", 0.8, title = "Drift Speed")}]")
                else -> jsonResponse(req, 403, "{}")
            }
        })
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val engine = RetrievalEngine(gemini, SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")))
        try {
            buddyParts(gemini, engine).turn(
                "drift speed now", "Physics",
                BuddyState(subject = "Physics", classNumber = 11, language = "Simple English", anchor = "Old"),
                requestId = "r1",
            )
            fail("expected BridgedFailure")
        } catch (e: com.penguiniq.ai.net.BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.Forbidden)
        }
    }

    @Test
    fun chapter_change_wipes_anchor_keeps_history() = runBlocking {
        val (gemini, engine) = standardPair()
        val buddy = buddyParts(gemini, engine)
        val before = BuddyState(
            subject = "Physics", classNumber = 11, chapter = 7, language = "Simple Hinglish",
            anchor = "Old", history = listOf(BuddyTurn("q0", "a0")),
        )
        val result = buddy.turn("next question here", "Physics", before, chapter = ChapterArg.Value(4), requestId = "r1")
        assertEquals(4, result.state.chapter)
        assertEquals("Drift Speed", result.anchorAfter) // fresh anchor from this turn
        assertEquals(2, result.state.history.size) // history retained
        assertEquals("Simple Hinglish", result.state.language)
    }

    @Test
    fun topic_falls_back_to_section_path() = runBlocking {
        val (gemini, engine) = standardPair()
        val buddy = buddyParts(gemini, engine)
        val blankTitle = com.penguiniq.ai.net.RankedUnit(
            unit = com.penguiniq.ai.net.RetrievedUnit(
                unitId = "U9", citationId = "u1", title = "",
                unitType = com.penguiniq.ai.net.UnitType.CONCEPT, subject = "Physics",
                chapter = null, sectionNo = null, sectionTitle = null,
                source = "Physics > Ch7 path", pageStart = null, pageEnd = null,
                text = "t", score = 0.9, rankMetadata = null,
            ),
            score = 0.9, vectorSimilarity = 0.9, keyword = 0.0, typeSignal = 0.0, chapterSignal = 0.0,
        )
        assertEquals("Physics > Ch7 path", buddy.topicFromUnit(blankTitle))
    }

    @Test
    fun no_keyword_classifier_in_engine() {
        val src = File("src/main/java/com/penguiniq/ai/net/ToolsEngine.kt").readText()
        for (banned in listOf("TopicSwitch", "topicSwitch", "isTopicChange", "KeywordClassifier", "keywordClassifier", "detectTopic", "classifyTopic")) {
            assertFalse("banned classifier: $banned", src.contains(banned))
        }
    }

    // ---- streamTurn semantics ----

    private fun streamingPair(genCode: Int = 200, genBody: String? = null): Triple<FakeCalls, GeminiClient, RetrievalEngine> {
        val calls = FakeCalls({ req ->
            when {
                req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    jsonResponse(req, 200, "[${rpcRow("U1", 0.8, title = "Drift Speed")}]")
                req.url.encodedPath.contains("streamGenerateContent") -> {
                    if (genCode != 200) jsonResponse(req, genCode, "{}")
                    else {
                        val sse = "${sseData("Hello. ")}\n${sseData("world Sources: [B1]")}\ndata: [DONE]\n"
                        Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("m")
                            .body(sse.toResponseBody(sseMedia)).build()
                    }
                }
                else -> jsonResponse(req, genCode, genBody ?: genJson("Buddy says hi"))
            }
        })
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val engine = RetrievalEngine(gemini, SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")))
        return Triple(calls, gemini, engine)
    }

    @Test
    fun streamTurn_deltas_then_commit() = runBlocking {
        val (_, gemini, engine) = streamingPair()
        val events = buddyParts(gemini, engine).streamTurn(
            "drift speed?", "Physics", BuddyState(), language = BuddyMode.SIMPLE, requestId = "r1",
        ).toList()
        assertTrue(events.first() is LearnerBuddy.BuddyStreamEvent.Started)
        val deltas = events.filterIsInstance<LearnerBuddy.BuddyStreamEvent.Delta>()
        assertEquals("Hello. world Sources: [B1]", deltas.joinToString("") { it.delta })
        val completed = events.filterIsInstance<LearnerBuddy.BuddyStreamEvent.Completed>().single()
        assertEquals("Hello. world Sources: [B1]", completed.result.rawAnswer)
        assertEquals(1, completed.result.state.history.size)
        assertEquals("Drift Speed", completed.result.anchorAfter)
        assertEquals("Simple English", completed.result.state.language)
    }

    @Test
    fun streamTurn_failure_no_commit() = runBlocking {
        val (_, gemini, engine) = streamingPair(genCode = 500)
        val events = buddyParts(gemini, engine).streamTurn(
            "drift speed?", "Physics",
            BuddyState(subject = "Physics", classNumber = 11, language = "Simple English", anchor = "Old"),
            requestId = "r1",
        ).toList()
        assertTrue(events.filterIsInstance<LearnerBuddy.BuddyStreamEvent.Completed>().isEmpty())
        assertEquals(1, events.filterIsInstance<LearnerBuddy.BuddyStreamEvent.Failed>().size)
    }

    @Test
    fun streamTurn_cancel_propagates_without_commit() {
        val (_, gemini, engine) = streamingPair()
        var sawCompleted = false
        try {
            runBlocking {
                buddyParts(gemini, engine).streamTurn("drift speed?", "Physics", BuddyState(), requestId = "r1")
                    .collect { event ->
                        if (event is LearnerBuddy.BuddyStreamEvent.Started) throw CancellationException("test-cancel")
                        if (event is LearnerBuddy.BuddyStreamEvent.Completed) sawCompleted = true
                    }
            }
            fail("expected CancellationException")
        } catch (e: CancellationException) {
            assertFalse(sawCompleted)
        }
    }

    @Test
    fun language_switch_applies_next_turn() = runBlocking {
        val calls = FakeCalls({ req ->
            when {
                req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    jsonResponse(req, 200, "[${rpcRow("U1", 0.8, title = "Drift Speed")}]")
                else -> jsonResponse(req, 200, genJson("ok"))
            }
        })
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val engine = RetrievalEngine(gemini, SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")))
        val buddy = buddyParts(gemini, engine)
        val r1 = buddy.turn("motion kya hai?", "Physics", BuddyState(), language = BuddyMode.SIMPLE, requestId = "r1")
        assertEquals("Simple English", r1.state.language)
        val r2 = buddy.turn("aur example?", "Physics", r1.state, language = BuddyMode.HINGLISH, requestId = "r2")
        assertEquals("Simple Hinglish", r2.state.language)
        assertEquals(2, r2.state.history.size) // history intact across the switch
        val gen2 = calls.bodies.last { it.contains("user_query:") }
        assertTrue(gen2.contains("language: Simple Hinglish"))
        assertTrue(gen2.contains("Turn 1 user: motion kya hai?"))
    }

    // ---- snapshot + history rebuild ----

    @Test
    fun snapshot_round_trip_excludes_history() {
        val state = BuddyState(
            subject = "Physics", classNumber = 11, chapter = 4, language = "Simple Hinglish",
            anchor = "Drift Speed",
            previousUnitIds = (1..10).map { "U$it" },
            history = listOf(BuddyTurn("q", "secret-answer-text")),
        )
        val json = state.toSnapshotJson()
        assertFalse(json.contains("secret-answer-text")) // history never persisted
        val back = buddyStateFromJson(json)
        assertNotNull(back)
        assertEquals("Physics", back!!.subject)
        assertEquals(11, back.classNumber)
        assertEquals(4, back.chapter)
        assertEquals("Simple Hinglish", back.language)
        assertEquals("Drift Speed", back.anchor)
        assertEquals((5..10).map { "U$it" }, back.previousUnitIds) // bounded to finalK
        assertTrue(back.history.isEmpty())
    }

    @Test
    fun snapshot_corrupt_returns_null() {
        assertNull(buddyStateFromJson("{not json"))
        assertNull(buddyStateFromJson(""))
        assertNull(buddyStateFromJson(null))
        assertNull(buddyStateFromJson("   "))
    }

    private fun buddyMessages(turns: Int): List<com.penguiniq.ai.data.Message> {
        val out = mutableListOf<com.penguiniq.ai.data.Message>()
        repeat(turns) { i ->
            out.add(com.penguiniq.ai.data.Message(com.penguiniq.ai.data.MessageRole.USER, "q$i"))
            out.add(com.penguiniq.ai.data.Message(com.penguiniq.ai.data.MessageRole.AI, "a$i"))
        }
        return out
    }

    @Test
    fun history_rebuild_bounded_last_six() {
        val history = rebuildBuddyHistory(buddyMessages(8))
        assertEquals(6, history.size)
        assertEquals("q2", history.first().query) // first two turns dropped
        assertEquals("q7", history.last().query)
        assertTrue(rebuildBuddyHistory(emptyList()).isEmpty())
    }

    @Test
    fun history_rebuild_truncates_long_answers_and_skips_pending() {
        val msgs = buddyMessages(1).toMutableList()
        msgs[1] = msgs[1].copy(text = "x".repeat(1500))
        msgs.add(com.penguiniq.ai.data.Message(com.penguiniq.ai.data.MessageRole.USER, "q-pending"))
        msgs.add(
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.AI, "", pending = true,
                words = listOf("Thinking…"),
            ),
        )
        val history = rebuildBuddyHistory(msgs)
        assertEquals(1, history.size) // pending turn never enters history
        assertEquals(1200, history[0].answer.length)
    }

    @Test
    fun resumed_history_variable_parity() {
        val restored = restoreBuddyState(null, buddyMessages(8))
        assertEquals(6, restored.history.size)
        assertNull(restored.anchor) // corrupt/absent JSON → fresh topic memory
        val block = buddyVariables("Physics", 11, null, "Simple Hinglish", "latest?", null, restored.history, emptyList())
        assertTrue(block.contains("Turn 1 user: q2"))
        assertTrue(block.contains("Turn 6 user: q7"))
        assertFalse(block.contains("q0"))
        assertFalse(block.contains("[NO_PREVIOUS_CONVERSATION]"))
        val empty = buddyVariables("Physics", 11, null, "Simple Hinglish", "hi?", null, emptyList(), emptyList())
        assertTrue(empty.contains("[NO_PREVIOUS_CONVERSATION]"))
        // Language guard: stated at the top and repeated after the units.
        assertEquals(2, empty.split("RESPONSE LANGUAGE: Write the ENTIRE reply in Simple Hinglish").size - 1)
        assertTrue(empty.contains("never copy their English wording"))
        assertTrue(empty.lastIndexOf("RESPONSE LANGUAGE:") > empty.indexOf("[NO_SOURCE_CONTEXT]"))
        val english = buddyVariables("Physics", 11, null, "Simple English", "hi?", null, emptyList(), emptyList())
        assertEquals(2, english.split("RESPONSE LANGUAGE: Write the ENTIRE reply in Simple English").size - 1)
        assertFalse(english.contains("Simple Hinglish"))
    }

    @Test
    fun restore_prefers_snapshot_over_fresh() {
        val state = BuddyState(subject = "Chemistry", classNumber = 11, chapter = 2, anchor = "Mole")
        val restored = restoreBuddyState(state.toSnapshotJson(), buddyMessages(2))
        assertEquals("Chemistry", restored.subject)
        assertEquals("Mole", restored.anchor)
        assertEquals(2, restored.history.size)
    }

    // ---- facade: streaming deltas + commit, failure leaves state ----

    private fun facade(calls: FakeCalls): RealStreamingFacade = RealStreamingFacade(
        credentialStore = FakeStore(),
        remoteConfig = RemoteConfigManager(MemDisk(), AssetTextReader { "ASSET" }, 1),
        supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")),
        calls = calls,
    )

    private fun buddySnapshot(query: String): RequestSnapshot = RequestSnapshot(
        requestId = newRequestId(), tool = Tool.BUDDY, query = query,
        subject = "Physics", chapter = null, buddyMode = BuddyMode.SIMPLE,
        attachment = null, conversation = emptyList(), providerId = "", configVersion = "", createdAtMs = 0L,
    )

    @Test
    fun facade_buddy_streams_and_commits() = runBlocking {
        val (calls, _, _) = streamingPair()
        val f = facade(calls)
        val events = f.streamAnswer(buddySnapshot("motion kya hota hai?")).toList()
        val deltas = events.filterIsInstance<GenerationEvent.Delta>()
        assertTrue(deltas.isNotEmpty())
        assertTrue(events.last() is GenerationEvent.Completed)
        assertEquals(1, f.buddyState.history.size) // committed on success
        assertEquals("Drift Speed", f.buddyState.anchor)
    }

    @Test
    fun facade_buddy_failure_leaves_state() = runBlocking {
        val (calls, _, _) = streamingPair(genCode = 500)
        val f = facade(calls)
        f.setBuddyState(BuddyState(subject = "Physics", classNumber = 11, anchor = "Kept"))
        val events = f.streamAnswer(buddySnapshot("motion kya hota hai?")).toList()
        assertTrue(events.last() is GenerationEvent.Failed)
        assertEquals("Kept", f.buddyState.anchor) // no commit on failure
        assertTrue(f.buddyState.history.isEmpty())
    }

    // Batch 4 (#12) fix: after regenerate on turn 1, the BUDDY state restored
    // from messages.subList(0, 0) (empty) must have an empty history — the
    // clean baseline the model saw before the first answer was generated.
    @Test
    fun regenerate_turn1_buddy_history_starts_empty() {
        val messages = listOf(
            com.penguiniq.ai.data.Message(com.penguiniq.ai.data.MessageRole.USER, "Q1"),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.AI, "", pending = true,
            ),
        )
        val state = restoreBuddyState(null, messages.subList(0, 0))
        assertTrue("turn-1 regenerate must start with empty history", state.history.isEmpty())
    }

    // ---- Batch 5A B2: Buddy phase emission + empty-turn edge case ----

    @Test
    fun facade_buddy_phases_precede_deltas() = runBlocking {
        val (calls, _, _) = streamingPair()
        val events = facade(calls).streamAnswer(buddySnapshot("motion kya hota hai?")).toList()
        val phases = events.filterIsInstance<GenerationEvent.Phase>().map { it.context }
        assertEquals(
            listOf(PhaseKey.UNDERSTANDING, PhaseKey.SEARCHING_TEXTBOOK, PhaseKey.DRAFTING),
            phases.map { it.phase },
        )
        assertTrue(phases.all { it.tool == Tool.BUDDY })
        assertNull(phases[1].chapterNo) // "All chapters" stays context-free
        assertTrue(
            "last phase must precede first delta",
            events.indexOfLast { it is GenerationEvent.Phase } <
                events.indexOfFirst { it is GenerationEvent.Delta },
        )
    }

    @Test
    fun facade_buddy_blank_query_fails_before_any_phase_or_network() = runBlocking {
        val (calls, _, _) = streamingPair()
        val events = facade(calls).streamAnswer(buddySnapshot("   ")).toList()
        val failed = events.filterIsInstance<GenerationEvent.Failed>().single()
        assertTrue(failed.failure is NetworkFailure.Validation)
        assertTrue(
            "an invalid empty turn must not flash a phase",
            events.filterIsInstance<GenerationEvent.Phase>().isEmpty(),
        )
        assertTrue("validation must run before any HTTP call", calls.seen.isEmpty())
    }

    // Batch 4 (#12) fix: after regenerate on turn 2, the BUDDY state restored
    // from messages.subList(0, 2) = [user Q1, ai A1] must contain exactly ONE
    // pair — NOT the old [(Q1,A1), (Q2,A2_old), (Q2,A2_new)] shape the
    // pollution bug produced. This is the core regression guard for the fix.
    @Test
    fun regenerate_turn2_buddy_history_has_one_pair_not_two() {
        val messages = listOf(
            com.penguiniq.ai.data.Message(com.penguiniq.ai.data.MessageRole.USER, "Q1"),
            com.penguiniq.ai.data.Message(com.penguiniq.ai.data.MessageRole.AI, "A1"),
            com.penguiniq.ai.data.Message(com.penguiniq.ai.data.MessageRole.USER, "Q2"),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.AI, "", pending = true,
            ),
        )
        val state = restoreBuddyState(null, messages.subList(0, 2))
        assertEquals(1, state.history.size)
        assertEquals("Q1", state.history[0].query)
        assertEquals("A1", state.history[0].answer)
    }
}
