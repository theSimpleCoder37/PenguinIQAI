package com.penguiniq.ai

import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.PenguinHttp
import com.penguiniq.ai.net.RetrievalEngine
import com.penguiniq.ai.net.SupabaseClient
import com.penguiniq.ai.net.SupabaseConfig
import com.penguiniq.ai.net.UnitType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Phase 5 live matrix — runs ONLY with SUPABASE_TEST_URL, SUPABASE_TEST_ANON,
 * and GEMINI_TEST_KEY present, otherwise skipped (NOT RUN). Small redacted
 * probes: parameters, counts, field names, rounded scores. Never logs text,
 * vectors, keys, or full payloads.
 */
class Phase5LiveRetrievalTest {

    private data class LiveEnv(val supabaseUrl: String, val supabaseAnon: String, val geminiKey: String)

    private fun env(): LiveEnv {
        val url = System.getenv("SUPABASE_TEST_URL")
        val anon = System.getenv("SUPABASE_TEST_ANON")
        val key = System.getenv("GEMINI_TEST_KEY")
        assumeTrue("live retrieval skipped: SUPABASE_TEST_URL/ANON + GEMINI_TEST_KEY required",
            !url.isNullOrBlank() && !anon.isNullOrBlank() && !key.isNullOrBlank())
        return LiveEnv(url, anon, key!!)
    }

    private fun engine(env: LiveEnv): RetrievalEngine {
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
        return RetrievalEngine(gemini, supabase)
    }

    private fun client(env: LiveEnv): SupabaseClient = SupabaseClient(
        calls = PenguinHttp.client,
        config = SupabaseConfig(env.supabaseUrl, env.supabaseAnon),
    )

    private fun log(vararg parts: Any?) {
        println("LIVE-MATRIX " + parts.joinToString(" "))
    }

    // catalog: live chapters table shape and counts
    @Test
    fun live_catalog_matches_expected_scope() = runBlocking {
        val chapters = client(env()).readChapters(11, requestId = "m-catalog")
        val perSubject = chapters.groupBy { it.subjectCode }.mapValues { it.value.size }
        log("catalog rows=${chapters.size} perSubject=$perSubject")
        assertEquals(64, chapters.size)
        assertEquals(14, perSubject["PHY"])
        assertEquals(16, perSubject["CHE"])
        assertEquals(16, perSubject["BIO"])
        assertEquals(9, perSubject["MTH1"])
        assertEquals(9, perSubject["MTH2"])
        val thermal = chapters.first { it.subjectCode == "PHY" && it.chapterNo == 7 }
        assertEquals("Thermal Properties of Matter", thermal.chapterTitle)
    }

    // physics query: full pipeline shape
    @Test
    fun live_physics_query_pipeline() = runBlocking {
        val result = engine(env()).retrieve("what is drift speed", "Physics", requestId = "m-phy")
        log("phy requested=${result.candidatesRequested} received=${result.candidatesReceived} " +
            "final=${result.units.size} top=${"%.3f".format(result.topScore)}")
        assertEquals(30, result.candidatesRequested)
        assertEquals(30, result.candidatesReceived)
        assertEquals(6, result.units.size)
        assertEquals(listOf("u1", "u2", "u3", "u4", "u5", "u6"), result.units.map { it.unit.citationId })
        for (unit in result.units) {
            assertTrue(unit.unit.unitId.isNotBlank())
            assertTrue(unit.unit.title.isNotBlank())
            assertTrue(unit.unit.source.isNotBlank())
            assertTrue(unit.unit.unitType in UnitType.entries)
            val end = unit.unit.pageEnd
            if (end != null) {
                assertTrue(unit.unit.pageStart != null && end >= unit.unit.pageStart!!)
            }
        }
        assertTrue(result.topScore > 0.0)
    }

    // second subject + no-chapter query
    @Test
    fun live_chemistry_no_chapter() = runBlocking {
        val result = engine(env()).retrieve("what is chemical bonding", "Chemistry", requestId = "m-che")
        log("che received=${result.candidatesReceived} final=${result.units.size} top=${"%.3f".format(result.topScore)}")
        assertEquals(6, result.units.size)
        assertTrue(result.units.all { it.chapterSignal == 0.0 })
    }

    // selected-chapter boost case
    @Test
    fun live_chapter_boost_recorded() = runBlocking {
        val result = engine(env()).retrieve("what is drift speed", "Physics", chapter = 11, requestId = "m-boost")
        log("boost chapter=${result.chapter} final=${result.units.size} top=${"%.3f".format(result.topScore)}")
        assertEquals(11, result.chapter)
        assertEquals(6, result.units.size)
        // Every PHY candidate resolves a chapter via the stable id fallback.
        assertTrue(result.units.all { it.unit.chapter != null })
    }

    // class 12: populated catalog absent -> empty, never fabricated
    @Test
    fun live_class12_empty_never_fabricated() = runBlocking {
        val result = engine(env()).retrieve("what is drift speed", "Physics", classNumber = 12, requestId = "m-c12")
        log("c12 received=${result.candidatesReceived} final=${result.units.size} top=${result.topScore}")
        assertEquals(0, result.candidatesReceived)
        assertEquals(0, result.units.size)
        assertEquals(0.0, result.topScore, 0.0)
    }

    // exercise chapter selection on live corpus
    @Test
    fun live_exercise_selection_shape() = runBlocking {
        val selection = engine(env()).selectChapterUnits("Physics", 7, requestId = "m-ex")
        val expectedBudget = minOf(selection.eligibleCount, maxOf(25, (selection.sectionCount * 0.90).toInt()))
        log("ex eligible=${selection.eligibleCount} sections=${selection.sectionCount} " +
            "budget=${selection.budget} selected=${selection.units.size}")
        assertTrue(selection.eligibleCount > 0)
        assertTrue(selection.sectionCount > 0)
        assertEquals(expectedBudget, selection.budget)
        assertEquals(selection.budget, selection.units.size)
        // Round 1 covers distinct sections in order.
        val firstRound = selection.units.take(minOf(selection.budget, selection.sectionCount))
        assertEquals(firstRound.map { it.sectionOrdinal }.sorted(), firstRound.map { it.sectionOrdinal })
        assertEquals(firstRound.map { it.sectionOrdinal }.toSet().size, firstRound.size)
        // Five-type eligibility preserved; provenance present.
        assertTrue(selection.units.all { it.unitType in UnitType.entries })
        assertTrue(selection.units.all { it.unitId.isNotBlank() && it.text.isNotBlank() && it.source.isNotBlank() })
    }
}
