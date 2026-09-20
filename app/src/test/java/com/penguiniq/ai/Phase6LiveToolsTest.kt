package com.penguiniq.ai

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.net.AnswerMaker
import com.penguiniq.ai.net.BuddyState
import com.penguiniq.ai.net.ChapterArg
import com.penguiniq.ai.net.ExerciseMaker
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.LearnerBuddy
import com.penguiniq.ai.net.PenguinHttp
import com.penguiniq.ai.net.PromptProvider
import com.penguiniq.ai.net.RetrievalEngine
import com.penguiniq.ai.net.SupabaseClient
import com.penguiniq.ai.net.SupabaseConfig
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Phase 6 controlled live probes — run ONLY with SUPABASE_TEST_URL,
 * SUPABASE_TEST_ANON, and GEMINI_TEST_KEY present, otherwise skipped.
 * Real assets + real retrieval + real generation; small fixed set, no sweep.
 * Prints redacted evidence only: provider/model category, HTTP category,
 * latency, non-empty flags, completion state, citation counts, and the
 * mandatory semantic-unreviewed label. No prompts, keys, vectors, or bodies.
 */
class Phase6LiveToolsTest {

    private data class LiveEnv(val supabaseUrl: String, val supabaseAnon: String, val geminiKey: String)

    private fun env(): LiveEnv {
        val url = System.getenv("SUPABASE_TEST_URL")
        val anon = System.getenv("SUPABASE_TEST_ANON")
        val key = System.getenv("GEMINI_TEST_KEY")
        assumeTrue("live tools skipped: SUPABASE_TEST_URL/ANON + GEMINI_TEST_KEY required",
            !url.isNullOrBlank() && !anon.isNullOrBlank() && !key.isNullOrBlank())
        return LiveEnv(url, anon, key!!)
    }

    private fun assetText(name: String): String {
        val file = File("src/main/assets/prompts/$name")
        assumeTrue("bundled asset missing: $name", file.exists())
        return file.readText()
    }

    private fun wired(env: LiveEnv, prompts: PromptProvider): Triple<AnswerMaker, LearnerBuddy, ExerciseMaker> {
        val gemini = GeminiClient(
            calls = PenguinHttp.client,
            keyProvider = KeyProvider { env.geminiKey },
            baseUrl = "https://generativelanguage.googleapis.com",
            model = "gemini-3.5-flash-lite",
        )
        val supabase = SupabaseClient(
            calls = PenguinHttp.client,
            config = SupabaseConfig(env.supabaseUrl, env.supabaseAnon),
        )
        val engine = RetrievalEngine(gemini, supabase)
        return Triple(
            AnswerMaker(engine, gemini, prompts),
            LearnerBuddy(engine, gemini, prompts),
            ExerciseMaker(engine, gemini, prompts),
        )
    }

    private fun log(vararg parts: Any?) {
        println("LIVE-TOOLS " + parts.joinToString(" "))
    }

    // exact bundled assets load and are non-trivial prompt documents
    @Test
    fun live_assets_are_exact_and_usable() {
        val answer = assetText("answer_maker_v1.txt")
        val buddy = assetText("buddy_prompt_v1.txt")
        val exercise = assetText("exercise_prompt_v1.txt")
        for ((name, text) in listOf("answer" to answer, "buddy" to buddy, "exercise" to exercise)) {
            assertTrue("$name asset usable", text.isNotBlank() && text.length > 5000)
        }
        log("assets chars answer=${answer.length} buddy=${buddy.length} exercise=${exercise.length}")
    }

    // one Answer Maker request over real retrieved units
    @Test
    fun live_answer_single_question() = runBlocking {
        env()
        val prompts = PromptProvider { key ->
            when (key) {
                "answer_prompt_v1" -> assetText("answer_maker_v1.txt")
                else -> null
            }
        }
        val (answer, _, _) = wired(env(), prompts)
        val question = answer.normalizeQuestion("what is drift speed", 0)
        val started = System.currentTimeMillis()
        val events = answer.streamAnswers("Physics", 11, listOf(question), requestId = "t-answer").toList()
        val ms = System.currentTimeMillis() - started
        val failed = events.filterIsInstance<AnswerMaker.QuestionEvent.Failed>()
        val completed = events.filterIsInstance<AnswerMaker.QuestionEvent.Completed>().singleOrNull()
            ?: error("answer must complete, failures=$failed")
        log("answer model=gemini-3.5-flash-lite http=200 events=${events.size} " +
            "nonempty=${completed.answer.rawAnswer.isNotBlank()} " +
            "citations=${completed.answer.citations.size} " +
            "sourcesSection=${completed.answer.hasSourcesSection} ms=$ms " +
            "semantic=UNREVIEWED")
        assertTrue(completed.answer.rawAnswer.isNotBlank())
        assertTrue(completed.answer.citations.isNotEmpty())
    }

    // Buddy first turn + vague follow-up with retained chapter/state
    @Test
    fun live_buddy_turn_and_followup() = runBlocking {
        env()
        val prompts = PromptProvider { key ->
            when (key) {
                "buddy_prompt_v1" -> assetText("buddy_prompt_v1.txt")
                else -> null
            }
        }
        val (_, buddy, _) = wired(env(), prompts)
        val t1 = System.currentTimeMillis()
        val first = buddy.turn("what is drift speed", "Physics", BuddyState(),
            chapter = ChapterArg.Value(11), language = BuddyMode.SIMPLE, requestId = "t-buddy1")
        val t1ms = System.currentTimeMillis() - t1
        log("buddy-t1 nonempty=${first.answer.isNotBlank()} anchorAfter!=null:${first.anchorAfter != null} " +
            "citations=${first.citations.size} ms=$t1ms semantic=UNREVIEWED")
        assertTrue(first.answer.isNotBlank())

        val t2 = System.currentTimeMillis()
        val second = buddy.turn("ye samajh nahi aaya", "Physics", first.state, language = BuddyMode.SIMPLE, requestId = "t-buddy2")
        val t2ms = System.currentTimeMillis() - t2
        log("buddy-t2 nonempty=${second.answer.isNotBlank()} anchorUsed=${second.anchorUsed} " +
            "queryOnlyTop=${"%.3f".format(second.queryOnlyTopScore)} " +
            "chapterRetained=${second.state.chapter == 11} citations=${second.citations.size} ms=$t2ms semantic=UNREVIEWED")
        assertTrue(second.answer.isNotBlank())
        assertTrue(second.state.chapter == 11)
    }

    // Exercise generation over real selection (experimental until reviewed)
    @Test
    fun live_exercise_generation_experimental() = runBlocking {
        env()
        val prompts = PromptProvider { key ->
            when (key) {
                "exercise_prompt_v1" -> assetText("exercise_prompt_v1.txt")
                else -> null
            }
        }
        val (_, _, exercise) = wired(env(), prompts)
        val started = System.currentTimeMillis()
        val set = exercise.generate("Physics", 7, requestId = "t-exercise")
        val ms = System.currentTimeMillis() - started
        log("exercise budget=${set.budget} eligible=${set.eligibleCount} sections=${set.sectionCount} " +
            "nonempty=${set.rawQuestions.isNotBlank()} citations=${set.citations.size} ms=$ms " +
            "status=EXPERIMENTAL-UNREVIEWED")
        assertTrue(set.rawQuestions.isNotBlank())
        assertTrue(set.citations.isNotEmpty())
    }
}
