package com.penguiniq.ai

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.titlize
import com.penguiniq.ai.net.AnswerMaker
import com.penguiniq.ai.net.AssetTextReader
import com.penguiniq.ai.net.ConfigDisk
import com.penguiniq.ai.net.CredentialStore
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.ParseNote
import com.penguiniq.ai.net.ParsedQuestion
import com.penguiniq.ai.net.PhaseKey
import com.penguiniq.ai.net.RealStreamingFacade
import com.penguiniq.ai.net.RemoteConfigManager
import com.penguiniq.ai.net.RequestSnapshot
import com.penguiniq.ai.net.RetrievalEngine
import com.penguiniq.ai.net.SupabaseClient
import com.penguiniq.ai.net.SupabaseConfig
import com.penguiniq.ai.net.answerVariables
import com.penguiniq.ai.net.combinedAnswerVariables
import com.penguiniq.ai.net.friendlyMessage
import com.penguiniq.ai.net.newRequestId
import com.penguiniq.ai.net.normalizedKey
import com.penguiniq.ai.net.parseQuestions
import com.penguiniq.ai.net.retrievalFailureNote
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Phase 8 tests — multi-question parse → per-question retrieval → ONE
 * combined generation. HTTP is faked; quota/policy behavior is pinned by
 * counting request bodies.
 */
class Phase8MultiQuestionTest {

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

    private fun bodyOf(req: Request): String {
        val buffer = Buffer()
        req.body?.writeTo(buffer)
        return buffer.readUtf8()
    }

    /** Fake net: embed 500s on queries containing FAILME, else ok. */
    private fun answerCalls(rpcBody: String): FakeCalls = FakeCalls({ req ->
        when {
            req.url.host.contains("googleapis") && req.url.encodedPath.contains("embedContent") -> {
                if (bodyOf(req).contains("FAILME")) jsonResponse(req, 500, "{}")
                else jsonResponse(req, 200, vectorJson(768))
            }
            req.url.encodedPath.endsWith("/rpc/match_units") -> jsonResponse(req, 200, rpcBody)
            req.url.encodedPath.contains("streamGenerateContent") -> {
                val sse = "${sseData("A1. ")}\n${sseData("Done. Sources: [S1]")}\ndata: [DONE]\n"
                Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("m")
                    .body(sse.toResponseBody(sseMedia)).build()
            }
            // Exercise's deterministic chapter selection reads /units.
            req.url.encodedPath.endsWith("/units") -> jsonResponse(req, 200, "[]")
            else -> jsonResponse(req, 200, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"x\"}]}}]}")
        }
    })

    private fun maker(calls: FakeCalls): AnswerMaker {
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon"))
        return AnswerMaker(RetrievalEngine(gemini, supabase), gemini, { "STUB" })
    }

    private fun facade(calls: FakeCalls): RealStreamingFacade = RealStreamingFacade(
        credentialStore = FakeStore(),
        remoteConfig = RemoteConfigManager(MemDisk(), AssetTextReader { "ASSET" }, 1),
        supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon")),
        calls = calls,
    )

    private fun answerSnapshot(query: String): RequestSnapshot = RequestSnapshot(
        requestId = newRequestId(), tool = Tool.ANSWER, query = query,
        subject = "Physics", chapter = "Laws of Motion", buddyMode = BuddyMode.SIMPLE,
        attachment = null, conversation = emptyList(), providerId = "", configVersion = "", createdAtMs = 0L,
    )

    private fun exerciseSnapshot(): RequestSnapshot = RequestSnapshot(
        requestId = newRequestId(), tool = Tool.EXERCISE, query = "",
        subject = "Physics", chapter = "Laws of Motion", buddyMode = BuddyMode.SIMPLE,
        attachment = null, conversation = emptyList(), providerId = "", configVersion = "", createdAtMs = 0L,
    )

    // ---- parser: numbered shapes ----

    @Test
    fun parse_numbered_dots() {
        val p = parseQuestions("1. What is Newton's second law?\n2. Derive the relation between g and G.")
        assertEquals(2, p.questions.size)
        assertEquals(1, p.questions[0].number)
        assertEquals("What is Newton's second law?", p.questions[0].text)
        assertEquals(2, p.questions[1].number)
        assertTrue(p.notes.isEmpty())
    }

    @Test
    fun parse_numbered_variants_and_q_prefix() {
        val p = parseQuestions("1) Define momentum\nQ2: What is impulse?\nq3. State SI unit of force")
        assertEquals(3, p.questions.size)
        assertEquals(listOf("Define momentum", "What is impulse?", "State SI unit of force"), p.questions.map { it.text })
    }

    @Test
    fun parse_continuation_lines_join() {
        val p = parseQuestions("1. What is X?\nIt has two parts to consider\n2. What is Y?")
        assertEquals(2, p.questions.size)
        assertEquals("What is X? It has two parts to consider", p.questions[0].text)
        assertEquals("What is Y?", p.questions[1].text)
    }

    @Test
    fun parse_subletters_never_split() {
        val p = parseQuestions("1. Explain X?\na) part one\nb) part two\n2. What is Y?")
        assertEquals(2, p.questions.size)
        assertEquals("Explain X? a) part one b) part two", p.questions[0].text)
    }

    @Test
    fun parse_out_of_order_preserved() {
        val p = parseQuestions("3. Third?\n1. First?\n2. Second?")
        assertEquals(listOf("Third?", "First?", "Second?"), p.questions.map { it.text })
    }

    @Test
    fun parse_number_like_lines_not_markers() {
        val p = parseQuestions("2.5 is just a number here")
        assertEquals(1, p.questions.size)
        assertEquals("2.5 is just a number here", p.questions[0].text)
    }

    // ---- parser: unnumbered shapes ----

    @Test
    fun parse_unnumbered_single_line_list() {
        val p = parseQuestions("Define momentum\nWhat is impulse\nState SI unit of force")
        assertEquals(3, p.questions.size)
        assertEquals("Define momentum", p.questions[0].text)
    }

    @Test
    fun parse_blank_line_separated() {
        val p = parseQuestions("What is friction?\n\nDerive F = ma\n\nState Newton's third law")
        assertEquals(3, p.questions.size)
    }

    @Test
    fun parse_single_paragraph_stays_one() {
        val p = parseQuestions("Explain Newton's second law in detail and derive F = ma")
        assertEquals(1, p.questions.size)
    }

    @Test
    fun parse_ambiguous_fragments_not_forced() {
        val p = parseQuestions("ok\nno")
        assertEquals(1, p.questions.size)
        assertEquals("ok no", p.questions[0].text)
    }

    // ---- parser: mixed / empty / caps ----

    @Test
    fun parse_short_intro_dropped() {
        val p = parseQuestions("solve these:\n1. What is A?\n2. What is B?")
        assertEquals(2, p.questions.size)
        assertEquals("What is A?", p.questions[0].text)
        assertTrue(p.notes.contains(ParseNote.ShortIntroDropped))
    }

    @Test
    fun parse_long_intro_becomes_first_question() {
        val intro = "I have been struggling with this whole chapter for many days now"
        val p = parseQuestions("$intro\n1. What is A?\n2. What is B?")
        assertEquals(3, p.questions.size)
        assertEquals(intro, p.questions[0].text)
        assertEquals(null, p.questions[0].number)
        assertFalse(p.notes.contains(ParseNote.ShortIntroDropped))
    }

    @Test
    fun parse_empty_markers_skipped_with_note() {
        val p = parseQuestions("1. What is A?\n2.\n3. What is C?")
        assertEquals(2, p.questions.size)
        assertEquals(listOf(ParseNote.EmptySkipped(1)), p.notes)
    }

    @Test
    fun parse_all_empty_gives_no_questions() {
        assertTrue(parseQuestions("   \n  ").questions.isEmpty())
        val p = parseQuestions("1.\n2.")
        assertTrue(p.questions.isEmpty())
        assertEquals(listOf(ParseNote.EmptySkipped(2)), p.notes)
    }

    @Test
    fun parse_max_ten_with_limit_note() {
        val raw = (1..12).joinToString("\n") { "$it. Question number $it here?" }
        val p = parseQuestions(raw)
        assertEquals(10, p.questions.size)
        assertEquals(listOf(ParseNote.LimitApplied(10)), p.notes)
    }

    @Test
    fun parse_per_question_char_cut() {
        val p = parseQuestions("1. " + "x".repeat(2500))
        assertEquals(1, p.questions.size)
        assertEquals(2000, p.questions[0].text.length)
        assertTrue(p.notes.contains(ParseNote.Truncated))
    }

    @Test
    fun parse_total_char_cap_drops_from_end() {
        val raw = (1..8).joinToString("\n") { "$it. " + "y".repeat(2000) }
        val p = parseQuestions(raw)
        assertTrue(p.questions.size < 8)
        assertTrue(p.questions.sumOf { it.text.length } <= 12000)
        assertTrue(p.notes.contains(ParseNote.Truncated))
    }

    @Test
    fun parse_duplicates_kept_and_unicode_intact() {
        val p = parseQuestions("1. What is friction?\n2. What is friction?\n3. friction kya hai? 🤔")
        assertEquals(3, p.questions.size)
        assertEquals(p.questions[0].text, p.questions[1].text)
        assertEquals("friction kya hai? 🤔", p.questions[2].text)
        assertEquals(normalizedKey("  What   IS Friction? "), normalizedKey("what is friction?"))
    }

    // ---- combined variables ----

    @Test
    fun n1_combined_equals_legacy_block() {
        val calls = answerCalls("[${rpcRow("U1", 0.8)}]")
        val gemini = GeminiClient(calls, KeyProvider { "k" }, "https://generativelanguage.googleapis.com", "m")
        val supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon"))
        val engine = RetrievalEngine(gemini, supabase)
        val retrieval = kotlinx.coroutines.runBlocking {
            engine.retrieve("drift speed?", "Physics", chapter = 7, requestId = "r1")
        }
        val legacy = answerVariables("Physics", 7, null, "drift speed?", "diagram", retrieval.units)
        val combined = combinedAnswerVariables("Physics", 7, "diagram", listOf("drift speed?"), retrieval.units, listOf(listOf("S1")))
        assertEquals(legacy, combined)
    }

    @Test
    fun combined_block_shape_multi() {
        val block = combinedAnswerVariables(
            subject = "Physics", chapter = 4, imageDescription = null,
            questions = listOf("What is A?", "Derive B"),
            units = emptyList(),
            allowed = listOf(listOf("S1", "S2"), emptyList()),
        )
        assertTrue(block.contains("subject: Physics"))
        assertTrue(block.contains("chapter: 4"))
        assertTrue(block.contains("1. What is A?"))
        assertTrue(block.contains("2. Derive B"))
        assertTrue(block.contains("questions: 2"))
        assertTrue(block.contains("Q1: S1, S2"))
        assertTrue(block.contains("Q2: none"))
        assertTrue(block.contains("[NO_SOURCE_CONTEXT]"))
        assertFalse(block.contains("marks:"))
    }

    @Test
    fun failure_note_exact_text() {
        assertEquals(
            "⚠ Couldn't load textbook sources for question 3. Tap Retry to try again.",
            retrievalFailureNote(listOf(3)),
        )
        assertEquals(
            "⚠ Couldn't load textbook sources for question 2. Tap Retry to try again.\n" +
                "⚠ Couldn't load textbook sources for question 5. Tap Retry to try again.",
            retrievalFailureNote(listOf(5, 2)),
        )
    }

    // ---- engine: retrieval + single generation ----

    @Test
    fun dedupe_shares_one_retrieval() = runBlocking {
        val calls = answerCalls("[${rpcRow("U1", 0.8, title = "Friction", text = "friction opposes motion")}]")
        val events = maker(calls).streamCombined(
            "Physics", 11,
            listOf(ParsedQuestion(1, "What is friction?"), ParsedQuestion(2, "What is friction?")),
            chapter = 4, requestId = "r1",
        ).toList()
        val completed = events.filterIsInstance<AnswerMaker.CombinedEvent.Completed>().single()
        assertTrue(completed.answer.failedPositions.isEmpty())
        // one embed for the shared text (not two); embed bodies carry outputDimensionality
        assertEquals(1, calls.bodies.count { it.contains("What is friction?") && it.contains("outputDimensionality") })
        // exactly one generation carrying both questions
        val gen = calls.bodies.filter { it.contains("user_query:") }
        assertEquals(1, gen.size)
        assertTrue(gen[0].contains("questions: 2"))
    }

    @Test
    fun one_failure_isolated_with_exact_note() = runBlocking {
        val calls = answerCalls("[${rpcRow("U1", 0.8)}]")
        val events = maker(calls).streamCombined(
            "Physics", 11,
            listOf(
                ParsedQuestion(1, "First question here?"),
                ParsedQuestion(2, "FAILME second question here?"),
                ParsedQuestion(3, "Third question here?"),
            ),
            chapter = 4, requestId = "r1",
        ).toList()
        val completed = events.filterIsInstance<AnswerMaker.CombinedEvent.Completed>().single()
        assertEquals(listOf(2), completed.answer.failedPositions)
        assertTrue(
            completed.answer.displayText.endsWith(
                "⚠ Couldn't load textbook sources for question 2. Tap Retry to try again.",
            ),
        )
        assertTrue(completed.answer.rawText.contains("Done."))
        val gen = calls.bodies.single { it.contains("user_query:") }
        assertTrue(gen.contains("1. First question here?"))
        assertTrue(gen.contains("2. Third question here?"))
        assertTrue(gen.contains("questions: 2"))
        assertFalse(gen.contains("FAILME"))
    }

    @Test
    fun all_fail_terminal_failure() = runBlocking {
        val calls = answerCalls("[${rpcRow("U1", 0.8)}]")
        val events = maker(calls).streamCombined(
            "Physics", 11, listOf(ParsedQuestion(1, "FAILME only question here?")),
            chapter = 4, requestId = "r1",
        ).toList()
        val failed = events.filterIsInstance<AnswerMaker.CombinedEvent.Failed>().single()
        assertTrue(failed.failure is NetworkFailure.Unknown)
        assertEquals(
            "Google's servers are temporarily busy. Please try again in a moment.",
            friendlyMessage(failed.failure),
        )
    }

    @Test
    fun shared_units_reuse_labels() = runBlocking {
        val shared = rpcRow("SHARED", 0.9, title = "Shared", text = "shared text here") + "," + rpcRow("SOLO", 0.5)
        val calls = answerCalls("[$shared]")
        val events = maker(calls).streamCombined(
            "Physics", 11,
            listOf(ParsedQuestion(1, "Alpha question here?"), ParsedQuestion(2, "Beta question here?")),
            chapter = 4, requestId = "r1",
        ).toList()
        val completed = events.filterIsInstance<AnswerMaker.CombinedEvent.Completed>().single()
        // registry dedupes: 2 citations, stable S-labels across both questions
        assertEquals(2, completed.answer.citations.size)
        assertEquals(listOf("S1", "S2"), completed.answer.citations.map { it.citationId })
        val gen = calls.bodies.single { it.contains("user_query:") }
        assertTrue(gen.contains("Q1: S1, S2"))
        assertTrue(gen.contains("Q2: S1, S2"))
    }

    @Test
    fun context_cap_trims_with_guarantee() = runBlocking {
        val big = (1..4).joinToString(",") { i ->
            rpcRow("BIG$i", 0.9 - i * 0.01, title = "Big $i", text = "z".repeat(9000))
        }
        val calls = answerCalls("[$big]")
        val events = maker(calls).streamCombined(
            "Physics", 11,
            listOf(ParsedQuestion(1, "Alpha question here?"), ParsedQuestion(2, "Beta question here?")),
            chapter = 4, requestId = "r1",
        ).toList()
        val started = events.filterIsInstance<AnswerMaker.CombinedEvent.Started>().single()
        assertTrue(started.notes.contains(ParseNote.Truncated))
        val completed = events.filterIsInstance<AnswerMaker.CombinedEvent.Completed>().single()
        // top-3 of the (identical) ranking guaranteed; 4th unit dropped
        assertEquals(3, completed.answer.citations.size)
    }

    @Test
    fun empty_registry_still_generates() = runBlocking {
        val calls = answerCalls("[]")
        val events = maker(calls).streamCombined(
            "Physics", 11,
            listOf(ParsedQuestion(1, "Alpha question here?"), ParsedQuestion(2, "Beta question here?")),
            chapter = 4, requestId = "r1",
        ).toList()
        val completed = events.filterIsInstance<AnswerMaker.CombinedEvent.Completed>().single()
        assertTrue(completed.answer.failedPositions.isEmpty())
        val gen = calls.bodies.single { it.contains("user_query:") }
        assertTrue(gen.contains("[NO_SOURCE_CONTEXT]"))
        assertTrue(gen.contains("Q1: none"))
    }

    // ---- facade end-to-end: one stream, limit notes, title composition ----

    @Test
    fun facade_multi_question_single_generation() = runBlocking {
        val calls = answerCalls("[${rpcRow("U1", 0.8)}]")
        val events = facade(calls).streamAnswer(
            answerSnapshot("1. What is Newton's second law?\n2. Derive the relation between g and G."),
        ).toList()
        assertTrue(events.last() is GenerationEvent.Completed)
        val gen = calls.bodies.filter { it.contains("user_query:") }
        assertEquals(1, gen.size)
        assertTrue(gen[0].contains("questions: 2"))
        assertTrue(gen[0].contains("allowed_sources:"))
    }

    @Test
    fun facade_all_empty_is_validation() = runBlocking {
        val calls = answerCalls("[]")
        val events = facade(calls).streamAnswer(answerSnapshot("   ")).toList()
        val failed = events.filterIsInstance<GenerationEvent.Failed>().single()
        assertTrue(failed.failure is NetworkFailure.Validation)
        assertEquals(
            "Type a question or attach an image",
            friendlyMessage(failed.failure),
        )
        assertTrue(calls.seen.isEmpty())
    }

    // ---- Batch 4B (#17) fix: anchor-assisted follow-up retrieval ----

    /**
     * Follow-up query ("make it concise") whose query-only retrieval is weak
     * (topScore < 0.60) must fall back to anchor-assisted retrieval using the
     * last USER turn from history. Preserves previous-topic citations.
     */
    @Test
    fun answer_followup_weak_query_uses_anchor_assist() = runBlocking {
        var rpcCount = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") &&
                    req.url.encodedPath.contains("embedContent") ->
                    jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCount++
                    when (rpcCount) {
                        1 -> jsonResponse(
                            req, 200,
                            "[${rpcRow("NOISE", 0.10, title = "Noise", text = "zzz qqq unrelated")}]",
                        )
                        2 -> jsonResponse(
                            req, 200,
                            "[${rpcRow("DRIFT", 0.90, title = "Drift Speed", text = "drift speed electrons")}]",
                        )
                        else -> jsonResponse(req, 200, "[]")
                    }
                }
                req.url.encodedPath.contains("streamGenerateContent") -> {
                    val sse = "${sseData("Concise answer. Sources: [S1]")}\ndata: [DONE]\n"
                    Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("m")
                        .body(sse.toResponseBody(sseMedia)).build()
                }
                else -> jsonResponse(req, 200, "{\"candidates\":[]}")
            }
        })
        val history = listOf(
            com.penguiniq.ai.net.ConversationMessage(
                role = com.penguiniq.ai.net.ConversationRole.USER,
                text = "What is drift speed",
                attachment = null,
            ),
            com.penguiniq.ai.net.ConversationMessage(
                role = com.penguiniq.ai.net.ConversationRole.AI,
                text = "Drift speed is...",
                attachment = null,
            ),
        )
        val events = maker(calls).streamCombined(
            subject = "Physics", classNumber = 11,
            questions = listOf(ParsedQuestion(1, "make it concise")),
            chapter = 7, history = history, requestId = "r1",
        ).toList()
        val completed = events.filterIsInstance<AnswerMaker.CombinedEvent.Completed>().single()
        assertEquals(1, completed.answer.citations.size)
        assertEquals("DRIFT", completed.answer.citations[0].unitId)
        assertEquals("Drift Speed", completed.answer.citations[0].title)
        // 2 RPC calls: query-only + assisted. Not more, not less.
        assertEquals(2, rpcCount)
    }

    /**
     * Standalone query with a strong score (>= 0.60) must NOT trigger the
     * anchor assist — query-only retrieval stands on its own, and only one
     * RPC call is made.
     */
    @Test
    fun answer_standalone_strong_query_no_anchor_assist() = runBlocking {
        var rpcCount = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") &&
                    req.url.encodedPath.contains("embedContent") ->
                    jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCount++
                    jsonResponse(
                        req, 200,
                        "[${rpcRow("OHM", 0.95, title = "Ohm's Law", text = "ohm law resistance")}]",
                    )
                }
                req.url.encodedPath.contains("streamGenerateContent") -> {
                    val sse = "${sseData("Answer. Sources: [S1]")}\ndata: [DONE]\n"
                    Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("m")
                        .body(sse.toResponseBody(sseMedia)).build()
                }
                else -> jsonResponse(req, 200, "{\"candidates\":[]}")
            }
        })
        val history = listOf(
            com.penguiniq.ai.net.ConversationMessage(
                role = com.penguiniq.ai.net.ConversationRole.USER,
                text = "What is drift speed", attachment = null,
            ),
            com.penguiniq.ai.net.ConversationMessage(
                role = com.penguiniq.ai.net.ConversationRole.AI,
                text = "Drift speed is...", attachment = null,
            ),
        )
        val events = maker(calls).streamCombined(
            subject = "Physics", classNumber = 11,
            questions = listOf(ParsedQuestion(1, "What is Ohm's law?")),
            chapter = 7, history = history, requestId = "r1",
        ).toList()
        val completed = events.filterIsInstance<AnswerMaker.CombinedEvent.Completed>().single()
        assertEquals("OHM", completed.answer.citations[0].unitId)
        // Only one RPC call: anchor assist was skipped (score >= threshold).
        assertEquals(1, rpcCount)
    }

    /**
     * Multi-question batches (N >= 2) never use the anchor assist — the batch
     * is treated as mutually coherent. Sub-question weak scores stay on their
     * own query-only retrieval.
     */
    @Test
    fun answer_multi_question_batch_skips_anchor_assist() = runBlocking {
        var rpcCount = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") &&
                    req.url.encodedPath.contains("embedContent") ->
                    jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCount++
                    jsonResponse(req, 200, "[${rpcRow("U$rpcCount", 0.50)}]")
                }
                req.url.encodedPath.contains("streamGenerateContent") -> {
                    val sse = "${sseData("Answers. Sources: [S1]")}\ndata: [DONE]\n"
                    Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("m")
                        .body(sse.toResponseBody(sseMedia)).build()
                }
                else -> jsonResponse(req, 200, "{\"candidates\":[]}")
            }
        })
        val history = listOf(
            com.penguiniq.ai.net.ConversationMessage(
                role = com.penguiniq.ai.net.ConversationRole.USER,
                text = "What is drift speed", attachment = null,
            ),
        )
        val events = maker(calls).streamCombined(
            subject = "Physics", classNumber = 11,
            questions = listOf(ParsedQuestion(1, "Q1?"), ParsedQuestion(2, "Q2?")),
            chapter = 7, history = history, requestId = "r1",
        ).toList()
        events.filterIsInstance<AnswerMaker.CombinedEvent.Completed>().single()
        // 2 questions → 2 query-only RPC calls. NO assisted calls even at 0.50.
        assertEquals(2, rpcCount)
    }

    // Batch 3 (#5): helper — empty or fully-pending list yields no history.
    @Test
    fun build_answer_conversation_empty_when_no_history() {
        assertEquals(
            emptyList<com.penguiniq.ai.net.ConversationMessage>(),
            com.penguiniq.ai.net.buildAnswerConversation(emptyList()),
        )
        val onlyPending = listOf(
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.USER, "q1",
            ),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.AI, "", pending = true,
            ),
        )
        assertEquals(
            emptyList<com.penguiniq.ai.net.ConversationMessage>(),
            com.penguiniq.ai.net.buildAnswerConversation(onlyPending),
        )
    }

    // Batch 3 (#5): helper — strips pending AI and current user, keeps complete pairs.
    @Test
    fun build_answer_conversation_pairs_complete_turns_only() {
        val msgs = listOf(
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.USER, "Explain Ohm",
            ),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.AI, "V = IR",
            ),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.USER, "example do",
            ),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.AI, "", pending = true,
            ),
        )
        val conv = com.penguiniq.ai.net.buildAnswerConversation(msgs)
        assertEquals(2, conv.size)
        assertEquals(com.penguiniq.ai.net.ConversationRole.USER, conv[0].role)
        assertEquals("Explain Ohm", conv[0].text)
        assertEquals(com.penguiniq.ai.net.ConversationRole.AI, conv[1].role)
        assertEquals("V = IR", conv[1].text)
    }

    // Batch 3 (#5): helper — skips failed AI replies (error != null).
    @Test
    fun build_answer_conversation_skips_failed_replies() {
        val msgs = listOf(
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.USER, "first",
            ),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.AI, "failed text",
                error = "network error",
            ),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.USER, "second",
            ),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.AI, "second answer",
            ),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.USER, "current",
            ),
            com.penguiniq.ai.data.Message(
                com.penguiniq.ai.data.MessageRole.AI, "", pending = true,
            ),
        )
        val conv = com.penguiniq.ai.net.buildAnswerConversation(msgs)
        // Only the second pair survives: first had failed AI, current is stripped.
        assertEquals(2, conv.size)
        assertEquals("second", conv[0].text)
        assertEquals("second answer", conv[1].text)
    }

    // Batch 3 (#5): helper — caps at ANSWER_MAX_HISTORY_TURNS pairs (last 6).
    @Test
    fun build_answer_conversation_caps_at_six_pairs() {
        val msgs = (1..8).flatMap { i ->
            listOf(
                com.penguiniq.ai.data.Message(
                    com.penguiniq.ai.data.MessageRole.USER, "u$i",
                ),
                com.penguiniq.ai.data.Message(
                    com.penguiniq.ai.data.MessageRole.AI, "a$i",
                ),
            )
        }
        val conv = com.penguiniq.ai.net.buildAnswerConversation(msgs)
        // 8 pairs → last 6 pairs (12 messages), first 2 pairs dropped.
        assertEquals(12, conv.size)
        assertEquals("u3", conv[0].text)
        assertEquals("u8", conv[10].text)
    }

    // Batch 3 (#5): a populated snapshot.conversation must reach the variables
    // block (via AnswerMaker.streamCombined → combinedAnswerVariables.history).
    @Test
    fun facade_answer_passes_history_to_variables() = runBlocking {
        val calls = answerCalls("[${rpcRow("U1", 0.8)}]")
        val conv = listOf(
            com.penguiniq.ai.net.ConversationMessage(
                role = com.penguiniq.ai.net.ConversationRole.USER,
                text = "Explain Ohm's law",
                attachment = null,
            ),
            com.penguiniq.ai.net.ConversationMessage(
                role = com.penguiniq.ai.net.ConversationRole.AI,
                text = "Ohm's law states V = IR",
                attachment = null,
            ),
        )
        val snap = RequestSnapshot(
            requestId = newRequestId(), tool = Tool.ANSWER,
            query = "example do",
            subject = "Physics", chapter = "Laws of Motion",
            buddyMode = BuddyMode.SIMPLE,
            attachment = null, conversation = conv,
            providerId = "", configVersion = "", createdAtMs = 0L,
        )
        val events = facade(calls).streamAnswer(snap).toList()
        assertTrue(events.last() is GenerationEvent.Completed)
        val genBody = calls.bodies.first { it.contains("user_query:") }
        assertTrue(
            "history user turn must reach variables, body=${genBody.take(400)}",
            genBody.contains("Turn 1 user: Explain Ohm"),
        )
        assertTrue(
            "history assistant turn must reach variables",
            genBody.contains("Turn 2 Assistant: Ohm's law"),
        )
    }

    @Test
    fun session_title_uses_first_question() {
        val first = parseQuestions("1. What is friction?\n2. What is inertia?").questions.first().text
        assertEquals("What is friction?", titlize(first))
    }

    /**
     * Diagnostic (Answer Maker Retry-button investigation).
     *
     * Shape: retrieval succeeds, combined generation returns 500. The facade
     * MUST surface GenerationEvent.Failed — never Completed — so the ViewModel
     * can call markError and the AiError+Retry UI can render.
     *
     * If this test FAILS  -> the bug is in RealFacade / AnswerMaker.streamCombined.
     * If this test PASSES -> the bug is downstream (streamReply / markError / UI).
     *
     * Note: 500 maps to NetworkFailure.Unknown (retryable pre-delta), so
     * GeminiClient retries once before terminal Failed. This is expected;
     * the assertions only care about the terminal event.
     */
    @Test
    fun facade_answer_generation_failure_emits_failed() = runBlocking {
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") &&
                    req.url.encodedPath.contains("embedContent") ->
                    jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    jsonResponse(req, 200, "[${rpcRow("U1", 0.8)}]")
                req.url.encodedPath.contains("streamGenerateContent") ->
                    jsonResponse(req, 500, "{}")
                else -> jsonResponse(req, 200, "{\"candidates\":[]}")
            }
        })
        val events = facade(calls).streamAnswer(
            answerSnapshot("What is Newton's second law?"),
        ).toList()

        val terminals = events.filter { it.isTerminal }
        assertEquals("exactly one terminal event", 1, terminals.size)
        val terminal = terminals.single()
        assertTrue(
            "terminal must be Failed, got $terminal — a 500 from the combined " +
                "generation was silently treated as success, which is exactly the " +
                "shape the missing-Retry-button bug has",
            terminal is GenerationEvent.Failed,
        )
        val failed = terminal as GenerationEvent.Failed
        assertTrue(
            "500 must map to NetworkFailure.Unknown, got ${failed.failure}",
            failed.failure is NetworkFailure.Unknown,
        )
        assertEquals(
            "Google's servers are temporarily busy. Please try again in a moment.",
            friendlyMessage(failed.failure),
        )
    }

    // ---- Batch 5A B2: phase emission (all three tools) ----

    @Test
    fun answer_phases_precede_deltas_and_carry_context() = runBlocking {
        val calls = answerCalls("[${rpcRow("U1", 0.8)}]")
        val events = facade(calls).streamAnswer(
            answerSnapshot("What is Newton's second law?"),
        ).toList()
        val phases = events.filterIsInstance<GenerationEvent.Phase>().map { it.context }
        assertEquals(
            listOf(PhaseKey.UNDERSTANDING, PhaseKey.SEARCHING_TEXTBOOK, PhaseKey.DRAFTING),
            phases.map { it.phase },
        )
        assertTrue(phases.all { it.tool == Tool.ANSWER })
        assertEquals(4, phases[1].chapterNo) // Laws of Motion
        assertEquals(1, phases[1].questionCount)
        assertTrue(phases.none { it.imageAttached })
        assertTrue(
            "last phase must precede first delta",
            events.indexOfLast { it is GenerationEvent.Phase } <
                events.indexOfFirst { it is GenerationEvent.Delta },
        )
    }

    @Test
    fun answer_multi_question_search_phase_reports_count() = runBlocking {
        val calls = answerCalls("[${rpcRow("U1", 0.8)}]")
        val events = facade(calls).streamAnswer(
            answerSnapshot("1. What is Newton's second law?\n2. Derive the relation between g and G."),
        ).toList()
        val search = events.filterIsInstance<GenerationEvent.Phase>()
            .map { it.context }
            .single { it.phase == PhaseKey.SEARCHING_TEXTBOOK }
        assertEquals(2, search.questionCount)
        assertEquals(4, search.chapterNo)
    }

    @Test
    fun exercise_phases_precede_deltas_and_carry_chapter() = runBlocking {
        val calls = answerCalls("[]")
        val events = facade(calls).streamExercise(exerciseSnapshot()).toList()
        val phases = events.filterIsInstance<GenerationEvent.Phase>().map { it.context }
        assertEquals(
            listOf(PhaseKey.UNDERSTANDING, PhaseKey.SEARCHING_TEXTBOOK, PhaseKey.DRAFTING),
            phases.map { it.phase },
        )
        assertTrue(phases.all { it.tool == Tool.EXERCISE })
        assertTrue(phases.all { it.chapterNo == 4 })
        assertTrue(
            "last phase must precede first delta",
            events.indexOfLast { it is GenerationEvent.Phase } <
                events.indexOfFirst { it is GenerationEvent.Delta },
        )
    }
}
