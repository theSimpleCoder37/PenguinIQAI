package com.penguiniq.ai

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.net.AnswerMaker
import com.penguiniq.ai.net.AnswerQuestion
import com.penguiniq.ai.net.BuddyState
import com.penguiniq.ai.net.ChapterArg
import com.penguiniq.ai.net.ExerciseMaker
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.GenerationParams
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.LearnerBuddy
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.PromptProvider
import com.penguiniq.ai.net.RetrievalEngine
import com.penguiniq.ai.net.SupabaseClient
import com.penguiniq.ai.net.SupabaseConfig
import com.penguiniq.ai.net.answerVariables
import com.penguiniq.ai.net.assetLanguage
import com.penguiniq.ai.net.hasSourcesSection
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Phase 6 unit tests — orchestration over fakes. Stub prompt text stands in
 * for the exact assets (byte-exactness is proven by hash at verification
 * time, and the live probes read the real asset files).
 */
class Phase6ToolsTest {

    private val jsonMedia = "application/json".toMediaType()
    private val sseMedia = "text/event-stream".toMediaType()

    private val stubPrompts = PromptProvider { key -> "STUB-PROMPT[$key]" }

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

    private fun jsonResponse(req: Request, code: Int, body: String): Response = Response.Builder()
        .request(req).protocol(Protocol.HTTP_1_1).code(code).message("m")
        .body(body.toResponseBody(jsonMedia)).build()

    private fun vectorJson(n: Int): String =
        "{\"embedding\":{\"values\":[" + (1..n).joinToString(",") { (it * 0.001f).toString() } + "]}}"

    private fun rpcRow(id: String, similarity: Double, title: String = "T $id", text: String = "drift speed current"): String =
        "{\"id\":\"$id\",\"display_text\":\"$text\",\"unit_title\":\"$title\"," +
            "\"section_path\":\"Physics > Ch7 X\",\"page_start\":114,\"page_end\":114," +
            "\"unit_type\":\"concept\",\"similarity\":$similarity}"

    private fun clients(
        calls: FakeCalls,
        genText: String = "Generated answer. Sources: [S1]",
    ): Pair<GeminiClient, RetrievalEngine> {
        val gemini = GeminiClient(
            calls = calls,
            keyProvider = KeyProvider { "k" },
            baseUrl = "https://generativelanguage.googleapis.com",
            model = "gemini-3.5-flash-lite",
        )
        val supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon"))
        return gemini to RetrievalEngine(gemini, supabase)
    }

    private fun sseData(text: String): String =
        "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"$text\"}]}}]}"

    // question normalization: ids, marks, chapter gates
    @Test
    fun normalize_question_assigns_ids_and_validates() {
        val maker = AnswerMaker(
            RetrievalEngine(
                GeminiClient(newCalls(), KeyProvider { "k" }, "https://x", "m"),
                SupabaseClient(newCalls(), SupabaseConfig("https://x", "a")),
            ),
            GeminiClient(newCalls(), KeyProvider { "k" }, "https://x", "m"),
            stubPrompts,
        )
        assertEquals("Q1", maker.normalizeQuestion("  why? ", 0).questionId)
        assertEquals("Q2", maker.normalizeQuestion("why?", 1, marks = 3, chapter = 7).questionId)
        try {
            maker.normalizeQuestion("   ", 0)
            assertTrue("expected failure", false)
        } catch (e: IllegalArgumentException) {
        }
        try {
            maker.normalizeQuestion("q", 0, marks = 0)
            assertTrue("expected failure", false)
        } catch (e: IllegalArgumentException) {
        }
    }

    private fun newCalls(): Call.Factory = FakeCalls({ req -> jsonResponse(req, 200, "[]") })

    // language mapping for the asset variable
    @Test
    fun buddy_language_mapping() {
        assertEquals("Simple English", BuddyMode.SIMPLE.assetLanguage())
        assertEquals("Simple Hinglish", BuddyMode.HINGLISH.assetLanguage())
    }

    // variable block carries every asset INPUTS name, units labelled
    @Test
    fun answer_variables_shape() = runBlocking {
        val calls = FakeCalls({ req ->
            if (req.url.host.contains("googleapis")) jsonResponse(req, 200, vectorJson(768))
            else jsonResponse(req, 200, "[${rpcRow("CLS11_PHY_CH07_S01_U001", 0.8)}]")
        })
        val (gemini, engine) = clients(calls)
        val result = engine.retrieve("drift speed", "Physics", chapter = 7, requestId = "r1")
        val block = answerVariables("Physics", 7, 3, "Simple English", "drift speed?", "diagram of circuit", result.units)
        assertTrue(block.contains("subject: Physics"))
        assertTrue(block.contains("chapter: 7"))
        assertTrue(block.contains("marks: 3"))
        assertTrue(block.contains("language: Simple English"))
        assertTrue(block.contains("user_query: drift speed?"))
        assertTrue(block.contains("user_image_description: diagram of circuit"))
        assertTrue(block.contains("units:"))
        assertTrue(block.contains("[S1]"))
        assertTrue(block.contains("source_id=CLS11_PHY_CH07_S01_U001"))
    }

    // sources-section presence check is marker-honest
    @Test
    fun sources_presence_check() {
        assertTrue(hasSourcesSection("Answer body.\n\nSources:\n[S1] ..."))
        assertTrue(hasSourcesSection("**Sources**\ntext"))
        assertTrue(hasSourcesSection("as shown in [S2], current flows"))
        assertFalse(hasSourcesSection("Just an answer with no citations."))
    }

    // answer streaming: deltas per question, failure isolates siblings
    @Test
    fun answer_stream_per_question_terminal_states() = runBlocking {
        var rpcCalls = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") && req.url.encodedPath.contains("embedContent") ->
                    jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCalls++
                    if (rpcCalls == 1) jsonResponse(req, 500, "{}")
                    else jsonResponse(req, 200, "[${rpcRow("CLS11_PHY_CH07_S01_U001", 0.8)}]")
                }
                else -> {
                    val sse = "${sseData("Hi. ")}\n${sseData("Sources: [S1]")}\ndata: [DONE]\n"
                    Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("m")
                        .body(sse.toResponseBody(sseMedia)).build()
                }
            }
        })
        val (gemini, engine) = clients(calls)
        val maker = AnswerMaker(engine, gemini, stubPrompts)
        val questions = listOf(
            maker.normalizeQuestion("first question here", 0),
            maker.normalizeQuestion("second question here", 1),
        )
        val events = maker.streamAnswers("Physics", 11, questions, requestId = "r1").toList()
        val byQuestion = events.groupBy {
            when (it) {
                is AnswerMaker.QuestionEvent.Started -> it.questionId
                is AnswerMaker.QuestionEvent.Delta -> it.questionId
                is AnswerMaker.QuestionEvent.Completed -> it.questionId
                is AnswerMaker.QuestionEvent.Failed -> it.questionId
                is AnswerMaker.QuestionEvent.Cancelled -> it.questionId
            }
        }
        // First question fails at retrieval (500 twice); second completes.
        assertTrue(byQuestion["Q1"]!!.last() is AnswerMaker.QuestionEvent.Failed)
        val q2 = byQuestion["Q2"]!!
        assertTrue(q2.last() is AnswerMaker.QuestionEvent.Completed)
        val completed = q2.last() as AnswerMaker.QuestionEvent.Completed
        assertEquals("Hi. Sources: [S1]", completed.answer.rawAnswer)
        assertEquals(1, completed.answer.citations.size)
        assertEquals("CLS11_PHY_CH07_S01_U001", completed.answer.citations[0].unitId)
        assertTrue(completed.answer.hasSourcesSection)
        // Deltas carry the owning question id.
        assertTrue(q2.filterIsInstance<AnswerMaker.QuestionEvent.Delta>().isNotEmpty())
    }

    // system prompt travels untouched as system_instruction with variables separate
    @Test
    fun system_prompt_and_variables_stay_separate() = runBlocking {
        val calls = FakeCalls({ req ->
            if (req.url.host.contains("googleapis") && req.url.encodedPath.contains("embedContent")) {
                jsonResponse(req, 200, vectorJson(768))
            } else if (req.url.encodedPath.endsWith("/rpc/match_units")) {
                jsonResponse(req, 200, "[${rpcRow("CLS11_PHY_CH07_S01_U001", 0.8)}]")
            } else {
                jsonResponse(req, 200, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}")
            }
        })
        val (gemini, engine) = clients(calls)
        val maker = AnswerMaker(engine, gemini, stubPrompts)
        maker.streamAnswers("Physics", 11, listOf(maker.normalizeQuestion("drift speed now", 0)), requestId = "r1").toList()
        val genBody = calls.bodies.first { it.contains("user_query:") }
        assertTrue(genBody.contains("\"system_instruction\""))
        assertTrue(genBody.contains("STUB-PROMPT[answer_prompt_v1]"))
        assertTrue(genBody.contains("user_query: drift speed now"))
        assertTrue(genBody.contains("\"temperature\":0.2"))
        assertTrue(genBody.contains("\"maxOutputTokens\":2048"))
    }

    // buddy first turn: no anchor call, anchor set from top unit afterwards
    @Test
    fun buddy_first_turn_no_anchor_call() = runBlocking {
        var rpcCount = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") && req.url.encodedPath.contains("embedContent") ->
                    jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCount++
                    jsonResponse(req, 200, "[${rpcRow("CLS11_PHY_CH07_S01_U001", 0.8, title = "Drift Speed")} ]".replace(" ]", "]"))
                }
                else -> jsonResponse(req, 200, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Buddy says hi\"}]}}]}")
            }
        })
        val (gemini, engine) = clients(calls)
        val buddy = LearnerBuddy(engine, gemini, stubPrompts)
        val result = buddy.turn("drift speed?", "Physics", BuddyState(), language = BuddyMode.SIMPLE, requestId = "r1")
        assertEquals(1, rpcCount)
        assertFalse(result.anchorUsed)
        assertNull(result.anchorBefore)
        assertEquals("Drift Speed", result.anchorAfter)
        assertEquals("Simple English", result.state.language)
        assertEquals("Physics", result.state.subject)
        assertEquals(1, result.state.history.size)
        assertEquals(listOf("CLS11_PHY_CH07_S01_U001"), result.state.previousUnitIds)
        assertEquals("Buddy says hi", result.answer)
    }

    // buddy follow-up: full anchor string prepended (never truncated), higher wins
    @Test
    fun buddy_anchor_path_uses_full_anchor() = runBlocking {
        var rpcCount = 0
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") && req.url.encodedPath.contains("embedContent") ->
                    jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") -> {
                    rpcCount++
                    // Query-only scores low; the anchored query scores high.
                    if (rpcCount == 1) {
                        jsonResponse(req, 200, "[${rpcRow("CLS11_PHY_CH01_S01_U009", 0.10, title = "Other", text = "zzz qqq unrelated")}]")
                    } else {
                        jsonResponse(req, 200, "[${rpcRow("CLS11_PHY_CH07_S01_U001", 0.90, title = "Drift Speed", text = "drift speed electrons")}]")
                    }
                }
                else -> {
                    jsonResponse(req, 200, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}")
                }
            }
        })
        val (gemini, engine) = clients(calls)
        val buddy = LearnerBuddy(engine, gemini, stubPrompts)
        val state = BuddyState(subject = "Physics", classNumber = 11, language = "Simple Hinglish", anchor = "Drift Speed")
        val result = buddy.turn("ye samajh nahi aaya", "Physics", state, requestId = "r1")
        assertEquals(2, rpcCount)
        assertTrue(result.anchorUsed)
        assertEquals("Drift Speed", result.anchorBefore)
        assertEquals("Drift Speed", result.anchorAfter)
        // Non-truncation pin: the assisted embed carries the FULL anchor + query.
        val assistedEmbed = calls.bodies.firstOrNull { it.contains("Drift Speed") }
        assertTrue(assistedEmbed != null && assistedEmbed.contains("Drift Speed ye samajh nahi aaya"))
        // Generation grounded in the assisted (higher-scoring) units.
        assertEquals(listOf("CLS11_PHY_CH07_S01_U001"), result.citations.map { it.unitId })
    }

    // buddy chapter retain/clear/value + subject switch semantics
    @Test
    fun buddy_chapter_and_subject_semantics() = runBlocking {
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") && req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    jsonResponse(req, 200, "[${rpcRow("CLS11_PHY_CH07_S01_U001", 0.8, title = "Drift Speed")}]")
                else -> jsonResponse(req, 200, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}")
            }
        })
        val (gemini, engine) = clients(calls)
        val buddy = LearnerBuddy(engine, gemini, stubPrompts)
        val s1 = BuddyState(subject = "Physics", classNumber = 11, chapter = 7, language = "L", anchor = "Old")
        // Chapter change clears anchor, retains language.
        val r1 = buddy.turn("q now here", "Physics", s1, chapter = ChapterArg.Value(11), requestId = "r1")
        assertEquals(11, r1.state.chapter)
        assertEquals("L", r1.state.language)
        assertEquals("Drift Speed", r1.anchorAfter)
        // Explicit clear drops chapter.
        val r2 = buddy.turn("q now here", "Physics", r1.state, chapter = ChapterArg.Clear, requestId = "r2")
        assertNull(r2.state.chapter)
        // Subject switch resets topic memory, keeps language.
        val r3 = buddy.turn("q now here", "Chemistry", r2.state, requestId = "r3")
        assertEquals("Chemistry", r3.state.subject)
        assertEquals("L", r3.state.language)
        assertEquals(1, r3.state.history.size)
    }

    // state commits only after successful generation
    @Test
    fun buddy_state_unchanged_on_generation_failure() = runBlocking {
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") && req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    jsonResponse(req, 200, "[${rpcRow("CLS11_PHY_CH07_S01_U001", 0.8, title = "Drift Speed")}]")
                else -> jsonResponse(req, 403, "{}")
            }
        })
        val (gemini, engine) = clients(calls)
        val buddy = LearnerBuddy(engine, gemini, stubPrompts)
        val before = BuddyState(subject = "Physics", classNumber = 11, language = "Simple English", anchor = "Old")
        try {
            buddy.turn("drift speed now", "Physics", before, requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: com.penguiniq.ai.net.BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.Forbidden)
        }
        assertEquals("Old", before.anchor)
        assertTrue(before.history.isEmpty())
    }

    // exercise generation: selection metadata flows to variables, raw kept
    @Test
    fun exercise_generation_shape() = runBlocking {
        fun exRow(id: String, section: Int): String =
            "{\"id\":\"$id\",\"chapter_no\":7,\"section_no\":\"7.$section\",\"section_title\":\"S$section\"," +
                "\"section_ordinal\":$section,\"unit_title\":\"T$id\",\"section_path\":\"P\"," +
                "\"page_start\":1,\"page_end\":2,\"unit_type\":\"concept\",\"note_role\":null," +
                "\"has_formula\":false,\"has_derivation\":false,\"has_definition\":true," +
                "\"has_numbers\":false,\"is_theorem\":false,\"ref_figures\":[],\"eq_numbers\":[]," +
                "\"display_text\":\"Body $id\"}"
        val rows = (1..30).joinToString(",") { s -> exRow("CLS11_PHY_CH07_S%02d_U001".format(s), s) }
        val calls = FakeCalls({ req ->
            when {
                req.url.host.contains("googleapis") && req.url.encodedPath.contains("embedContent") -> jsonResponse(req, 200, vectorJson(768))
                req.url.encodedPath.endsWith("/units") -> jsonResponse(req, 200, "[$rows]")
                else -> jsonResponse(req, 200, "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Q1. Define drift.\"}]}}]}")
            }
        })
        val (gemini, engine) = clients(calls)
        val maker = ExerciseMaker(engine, gemini, stubPrompts)
        val set = maker.generate("Physics", 7, requestId = "r1")
        assertEquals(27, set.budget)
        assertEquals(27, set.citations.size)
        assertEquals("Q1. Define drift.", set.rawQuestions)
        assertEquals(27, set.citations.size)
        assertEquals("E1", set.citations[0].citationId)
        val genBody = calls.bodies.first { it.contains("chapter: 7") }
        assertTrue(genBody.contains("STUB-PROMPT[exercise_prompt_v1]"))
    }

    // generation params defaults mirror the lab reference
    @Test
    fun generation_params_defaults() {
        val params = GenerationParams()
        assertEquals(0.20, params.temperature, 0.0)
        assertEquals(2048, params.maxOutputTokens)
    }
}
