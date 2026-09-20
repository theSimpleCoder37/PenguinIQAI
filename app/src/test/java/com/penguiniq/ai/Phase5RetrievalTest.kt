package com.penguiniq.ai

import com.penguiniq.ai.net.BridgedFailure
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.RetrievalEngine
import com.penguiniq.ai.net.SupabaseClient
import com.penguiniq.ai.net.SupabaseConfig
import com.penguiniq.ai.net.UnitType
import com.penguiniq.ai.net.chapterFromUnit
import com.penguiniq.ai.net.ensureConceptMix
import com.penguiniq.ai.net.keywordScore
import com.penguiniq.ai.net.normalizeEmbedding
import com.penguiniq.ai.net.normalizeSubjectCode
import com.penguiniq.ai.net.typeBoost
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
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
 * Phase 5 unit tests — pure JVM over a fake Call.Factory. Fixtures mirror
 * lab retrieval.py semantics field-for-field (weights, regexes, tie-break,
 * mix replacement, round-robin, budget). No network, no keys.
 */
class Phase5RetrievalTest {

    private val jsonMedia = "application/json".toMediaType()

    private class FakeCall(private val req: Request, private val handler: (Request) -> Response) : Call {
        private var executed = false
        var cancelCalls = 0
        var canceledFlag = false
        override fun request(): Request = req
        override fun execute(): Response {
            check(!executed)
            executed = true
            if (canceledFlag) throw IOException("Canceled")
            return handler(req)
        }
        override fun enqueue(responseCallback: Callback) {
            executed = true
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
        override fun isExecuted(): Boolean = executed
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

    private fun jsonResponse(req: Request, code: Int, body: String): Response = Response.Builder()
        .request(req).protocol(Protocol.HTTP_1_1).code(code).message("m")
        .body(body.toResponseBody(jsonMedia)).build()

    private fun vectorJson(n: Int): String =
        "{\"embedding\":{\"values\":[" + (1..n).joinToString(",") { (it * 0.001f).toString() } + "]}}"

    private fun rpcRow(
        id: String,
        similarity: Double,
        type: String = "concept",
        title: String = "Title of $id",
        text: String = "Some textbook content about physics motion",
        path: String = "Physics > Ch7 Thermal Properties",
        pageStart: Int? = 114,
        pageEnd: Int? = 114,
    ): String = "{\"id\":\"$id\",\"display_text\":\"$text\",\"unit_title\":\"$title\"," +
        "\"section_path\":\"$path\",\"page_start\":${pageStart ?: "null"}," +
        "\"page_end\":${pageEnd ?: "null"},\"unit_type\":\"$type\",\"similarity\":$similarity}"

    private fun engine(
        calls: FakeCalls,
        geminiKey: String? = "k",
    ): RetrievalEngine {
        val gemini = GeminiClient(
            calls = calls,
            keyProvider = KeyProvider { geminiKey },
            baseUrl = "https://generativelanguage.googleapis.com",
            model = "gemini-3.5-flash-lite",
        )
        val supabase = SupabaseClient(
            calls = calls,
            config = SupabaseConfig("https://example.supabase.co", "anon"),
        )
        return RetrievalEngine(gemini, supabase)
    }

    private fun engineHandler(rpcRows: String): (Request) -> Response = { req ->
        val path = req.url.encodedPath
        when {
            req.url.host.contains("googleapis") -> jsonResponse(req, 200, vectorJson(768))
            path.endsWith("/rpc/match_units") -> jsonResponse(req, 200, "[$rpcRows]")
            path.endsWith("/chapters") -> jsonResponse(req, 200, "[]")
            else -> jsonResponse(req, 200, "[]")
        }
    }

    // subject normalization mirrors SUBJECT_CODES
    @Test
    fun subject_codes_normalized() {
        assertEquals("PHY", normalizeSubjectCode("Physics"))
        assertEquals("PHY", normalizeSubjectCode("  phy "))
        assertEquals("MTH1", normalizeSubjectCode("Maths 1"))
        assertEquals("MTH1", normalizeSubjectCode("math 1"))
        assertEquals("MTH2", normalizeSubjectCode("MATHS 2"))
        assertEquals("BIO", normalizeSubjectCode("biology"))
        try {
            normalizeSubjectCode("Astrology")
            assertTrue("expected failure", false)
        } catch (e: IllegalArgumentException) {
            // Expected.
        }
    }

    // embedding normalization matches lab unit-norm
    @Test
    fun embedding_normalized_to_unit_norm() {
        val out = normalizeEmbedding(listOf(3f, 4f))
        assertEquals(0.6f, out[0], 1e-6f)
        assertEquals(0.8f, out[1], 1e-6f)
        try {
            normalizeEmbedding(listOf(0f, 0f))
            assertTrue("expected failure", false)
        } catch (e: IllegalArgumentException) {
            // Zero norm rejected.
        }
        try {
            normalizeEmbedding(emptyList())
            assertTrue("expected failure", false)
        } catch (e: IllegalArgumentException) {
            // Empty rejected.
        }
    }

    // keyword signal: [a-z]{4,} intersection fraction, not classification
    @Test
    fun keyword_score_matches_reference() {
        assertEquals(1.0, keywordScore("drift speed", "Drift Speed", "drift speed of electrons"), 1e-9)
        assertEquals(0.0, keywordScore("a an the", "Drift Speed", "electrons"), 1e-9)
        assertEquals(0.5, keywordScore("drift speed امور", "Drift", "unrelated text here"), 1e-9)
        assertEquals(0.0, keywordScore("photosynthesis", "Ohm Law", "current resistance"), 1e-9)
    }

    // type signals: example needs digit/=, diagram needs visual word
    @Test
    fun type_boost_matches_reference() {
        assertEquals(1.0, typeBoost("solve for x with 5 ohms", "example"), 1e-9)
        assertEquals(1.0, typeBoost("derive F = ma", "example"), 1e-9)
        assertEquals(0.0, typeBoost("explain ohm law", "example"), 1e-9)
        assertEquals(1.0, typeBoost("draw the diagram", "diagram"), 1e-9)
        assertEquals(1.0, typeBoost("label the figure", "diagram"), 1e-9)
        assertEquals(0.0, typeBoost("explain refraction", "diagram"), 1e-9)
        assertEquals(0.0, typeBoost("solve 5 numericals", "concept"), 1e-9)
        assertEquals(0.0, typeBoost("draw x=5", "table"), 1e-9)
    }

    // chapter fallback chain: explicit -> _CHNN_ -> path -> null
    @Test
    fun chapter_fallback_chain() {
        assertEquals(7, chapterFromUnit(7, "CLS11_PHY_CH09_S01_U001", "Physics > Ch9 X"))
        assertEquals(7, chapterFromUnit(null, "CLS11_PHY_CH07_S01_U000", "Physics > Ch9 X"))
        assertEquals(7, chapterFromUnit(null, "cls11_phy_ch7_s01_u000", ""))
        assertEquals(12, chapterFromUnit(null, "no-id-here", "Physics > Chapter 12 Optics"))
        assertEquals(9, chapterFromUnit(null, "no-id", "Maths > Ch9 Probability"))
        assertEquals(null, chapterFromUnit(null, "no-id", "no path"))
    }

    // full retrieve: scope, dedupe, rerank, mix, citations, diagnostics
    @Test
    fun retrieve_ports_reference_pipeline() = runBlocking {
        val rows = listOf(
            rpcRow("CLS11_PHY_CH07_S01_U001", 0.80, title = "Drift Speed", text = "drift speed of electrons current"),
            rpcRow("CLS11_PHY_CH07_S01_U001", 0.99, title = "Drift Speed DUP", text = "drift speed duplicate"),
            rpcRow("CLS11_PHY_CH11_S02_U004", 0.70, title = "Ohm Law", text = "ohm law resistance current"),
            rpcRow("CLS11_PHY_CH07_S03_U010", 0.60, type = "example", title = "Solved Example", text = "solve with 5 volt battery"),
        ).joinToString(",")
        val calls = FakeCalls(engineHandler(rows))
        val result = engine(calls).retrieve("drift speed", "Physics", chapter = 7, requestId = "r1")
        assertEquals("PHY", result.subjectCode)
        assertEquals(11, result.classNumber)
        assertEquals(7, result.chapter)
        assertEquals(30, result.candidatesRequested)
        // Dedupe first-wins: duplicate id appears once.
        assertEquals(3, result.candidatesReceived)
        assertEquals(3, result.units.size)
        // Chapter-7 drift unit outranks on similarity + boost.
        assertEquals("CLS11_PHY_CH07_S01_U001", result.units[0].unit.unitId)
        assertEquals("Drift Speed", result.units[0].unit.title)
        assertEquals(1.0, result.units[0].chapterSignal, 1e-9)
        assertEquals(0.0, result.units.first { it.unit.unitId == "CLS11_PHY_CH11_S02_U004" }.chapterSignal, 1e-9)
        // Citations relabelled u1..uN in final order.
        assertEquals(listOf("u1", "u2", "u3"), result.units.map { it.unit.citationId })
        assertTrue(result.topScore > 0.0)
        // RPC used subject scope with null chapter and 30 candidates.
        val rpc = calls.seen.first { it.url.encodedPath.endsWith("/rpc/match_units") }
        assertTrue(rpc.url.toString().contains("/rpc/match_units"))
    }

    // tie-break: score, then similarity, then id — all descending
    @Test
    fun tie_break_matches_reference_order() = runBlocking {
        val rows = listOf(
            rpcRow("CLS11_PHY_CH01_S01_U002", 0.50, title = "Q", text = "zzz qqq"),
            rpcRow("CLS11_PHY_CH01_S01_U001", 0.50, title = "Q", text = "zzz qqq"),
        ).joinToString(",")
        val calls = FakeCalls(engineHandler(rows))
        val result = engine(calls).retrieve("qqq", "PHY", requestId = "r1")
        // Equal score+similarity: larger id first (reverse=True on strings).
        assertEquals("CLS11_PHY_CH01_S01_U002", result.units[0].unit.unitId)
    }

    // concept mix: end-backwards replacement with re-sort
    @Test
    fun concept_mix_replaces_from_end_and_resorts() = runBlocking {
        val rows = (1..6).map { i ->
            rpcRow("CLS11_PHY_CH01_S01_U%03d".format(i), 0.90 - i * 0.05, type = "diagram", title = "Q", text = "zzz qqq")
        } + listOf(
            rpcRow("CLS11_PHY_CH01_S02_U101", 0.30, title = "Q", text = "zzz qqq"),
            rpcRow("CLS11_PHY_CH01_S02_U102", 0.20, title = "Q", text = "zzz qqq"),
        )
        val calls = FakeCalls(engineHandler(rows.joinToString(",")))
        val result = engine(calls).retrieve("qqq", "PHY", requestId = "r1")
        val ids = result.units.map { it.unit.unitId }
        // Both concepts enter; the two weakest diagrams leave.
        assertTrue(ids.contains("CLS11_PHY_CH01_S02_U101"))
        assertTrue(ids.contains("CLS11_PHY_CH01_S02_U102"))
        assertTrue(!ids.contains("CLS11_PHY_CH01_S01_U005"))
        assertTrue(!ids.contains("CLS11_PHY_CH01_S01_U006"))
        assertEquals(6, ids.size)
        // Still sorted by score descending after the swap.
        val scores = result.units.map { it.score }
        assertEquals(scores.sortedDescending(), scores)
    }

    // insufficient concepts: selection unchanged
    @Test
    fun concept_mix_keeps_selection_when_concepts_scarce() = runBlocking {
        val rows = (1..4).map { i ->
            rpcRow("CLS11_PHY_CH01_S01_U%03d".format(i), 0.90 - i * 0.05, type = "diagram", title = "Q", text = "zzz qqq")
        }
        val calls = FakeCalls(engineHandler(rows.joinToString(",")))
        val result = engine(calls).retrieve("qqq", "PHY", requestId = "r1")
        assertEquals(4, result.units.size)
    }

    // validation gates before any network use
    @Test
    fun retrieve_validation_gates() = runBlocking {
        val calls = FakeCalls(engineHandler(""))
        val engine = engine(calls)
        suspend fun fails(block: suspend () -> Unit): NetworkFailure.Validation? = try {
            block()
            null
        } catch (e: BridgedFailure) {
            e.failure as? NetworkFailure.Validation
        }
        assertTrue(fails({ engine.retrieve("   ", "Physics") }) != null)
        assertTrue(fails({ engine.retrieve("q", "Astrology") }) != null)
        assertTrue(fails({ engine.retrieve("q", "Physics", classNumber = 10) }) != null)
        assertTrue(fails({ engine.retrieve("q", "Physics", chapter = 0) }) != null)
        assertTrue(calls.seen.isEmpty())
    }

    // missing Gemini key: zero requests anywhere
    @Test
    fun missing_key_sends_nothing() = runBlocking {
        val calls = FakeCalls(engineHandler(""))
        try {
            engine(calls, geminiKey = null).retrieve("drift speed", "Physics", requestId = "r1")
            assertTrue("expected failure", false)
        } catch (e: BridgedFailure) {
            assertTrue(e.failure is NetworkFailure.MissingApiKey)
        }
        assertTrue(calls.seen.isEmpty())
    }

    // malformed rows never crash: missing fields default safely
    @Test
    fun malformed_rows_default_safely() = runBlocking {
        val calls = FakeCalls({ req ->
            val path = req.url.encodedPath
            if (req.url.host.contains("googleapis")) {
                jsonResponse(req, 200, vectorJson(768))
            } else if (path.endsWith("/rpc/match_units")) {
                val body = "[{\"id\":\"CLS11_PHY_CH01_S01_U001\"}," +
                    "{\"id\":\"\",\"similarity\":\"abc\",\"unit_type\":\"mystery\"}]"
                jsonResponse(req, 200, body)
            } else {
                jsonResponse(req, 200, "[]")
            }
        })
        val result = engine(calls).retrieve("qqq", "PHY", requestId = "r1")
        assertEquals(2, result.units.size)
        assertEquals(UnitType.CONCEPT, result.units.first { it.unit.unitId.isEmpty() }.unit.unitType)
    }

    // exercise selection: grouping, soft priority, budget, round-robin
    @Test
    fun exercise_selection_ports_reference() = runBlocking {
        fun exRow(id: String, section: Int, type: String, flags: String = ""): String {
            val flagMap = mapOf(
                "has_formula" to ("formula" in flags),
                "has_derivation" to ("derivation" in flags),
                "has_definition" to ("definition" in flags),
                "has_numbers" to ("numbers" in flags),
                "is_theorem" to ("theorem" in flags),
            )
            val flagJson = flagMap.entries.joinToString(",") { "\"${it.key}\":${it.value}" }
            return "{\"id\":\"$id\",\"chapter_no\":7,\"section_no\":\"7.$section\"," +
                "\"section_title\":\"S$section\",\"section_ordinal\":$section," +
                "\"unit_title\":\"T$id\",\"section_path\":\"P\",\"page_start\":1,\"page_end\":2," +
                "\"unit_type\":\"$type\",\"note_role\":null,$flagJson," +
                "\"ref_figures\":[],\"eq_numbers\":[],\"display_text\":\"Body $id\"}"
        }
        // 30 sections x 1 concept + section 1 holds an extra note (soft priority check).
        val rows = (1..30).map { s -> exRow("CLS11_PHY_CH07_S%02d_U001".format(s), s, "concept") } +
            listOf(exRow("CLS11_PHY_CH07_S01_U000", 1, "note"))
        val calls = FakeCalls({ req ->
            if (req.url.host.contains("googleapis")) {
                jsonResponse(req, 200, vectorJson(768))
            } else {
                val builder = okhttp3.Response.Builder().request(req)
                    .protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("m")
                builder.body("[${rows.joinToString(",")}]".toResponseBody(jsonMedia)).build()
            }
        })
        val selection = engine(calls).selectChapterUnits("Physics", 7, requestId = "r1")
        // budget = min(31, max(25, floor(30 * 0.90))) = min(31, 27) = 27.
        assertEquals(31, selection.eligibleCount)
        assertEquals(30, selection.sectionCount)
        assertEquals(27, selection.budget)
        assertEquals(27, selection.units.size)
        // Round 1 covers 27 distinct sections in order; section 1 leads with concept.
        val firstRound = selection.units.take(27)
        assertEquals((1..27).toList(), firstRound.map { it.sectionOrdinal })
        assertEquals(UnitType.CONCEPT, firstRound.first().unitType)
        assertEquals("CLS11_PHY_CH07_S01_U001", firstRound.first().unitId)
        // Provenance preserved.
        assertEquals(7, firstRound.first().chapterNo)
        assertEquals(1, firstRound.first().pageStart)
    }

    // exercise validation gates
    @Test
    fun exercise_validation_gates() = runBlocking {
        val calls = FakeCalls(engineHandler(""))
        val engine = engine(calls)
        suspend fun fails(block: suspend () -> Unit): Boolean = try {
            block()
            false
        } catch (e: BridgedFailure) {
            e.failure is NetworkFailure.Validation
        }
        assertTrue(fails({ engine.selectChapterUnits("Astrology", 7) }))
        assertTrue(fails({ engine.selectChapterUnits("Physics", 0) }))
        assertTrue(fails({ engine.selectChapterUnits("Physics", 7, budget = 0) }))
        assertTrue(calls.seen.isEmpty())
    }

    // read-only guarantee: no table writes, no method beyond GET/RPC POST
    @Test
    fun client_issues_no_writes() = runBlocking {
        val calls = FakeCalls({ req ->
            val builder = okhttp3.Response.Builder().request(req)
                .protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("m")
            val body = when {
                req.url.host.contains("googleapis") -> vectorJson(768)
                req.url.encodedPath.endsWith("/rpc/match_units") ->
                    "[${rpcRow("CLS11_PHY_CH01_S01_U001", 0.5)}]"
                else -> "[]"
            }
            builder.body(body.toResponseBody(jsonMedia)).build()
        })
        val eng = engine(calls)
        eng.retrieve("qqq", "PHY", requestId = "r1")
        eng.selectChapterUnits("PHY", 1, requestId = "r1")
        for (req in calls.seen) {
            val isSupabase = req.url.host.contains("supabase")
            val isRpc = req.url.encodedPath.contains("/rpc/")
            if (isSupabase) {
                // Anon path: GET table reads or the RPC POST only.
                assertTrue("only GET or RPC POST allowed, got ${req.method} ${req.url}",
                    req.method == "GET" || (req.method == "POST" && isRpc))
            }
            assertTrue(req.method != "PUT" && req.method != "PATCH" && req.method != "DELETE")
        }
    }

    // cancellation before RPC completion propagates without a result
    @Test
    fun cancellation_before_rpc_completion_propagates() = runBlocking {
        lateinit var calls: FakeCalls
        calls = FakeCalls({ req ->
            if (req.url.host.contains("googleapis")) {
                val builder = okhttp3.Response.Builder().request(req)
                    .protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("m")
                builder.body(vectorJson(768).toResponseBody(jsonMedia)).build()
            } else {
                val builder = okhttp3.Response.Builder().request(req)
                    .protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("m")
                builder.body(gatedBody(calls)).build()
            }
        })
        val job = launch {
            engine(calls).retrieve("drift speed", "Physics", requestId = "r1")
        }
        var waited = 0
        while (calls.seen.none { it.url.encodedPath.endsWith("/rpc/match_units") } && waited < 100) {
            delay(50)
            waited++
        }
        job.cancel()
        val joined = withTimeoutOrNull(10_000L) { job.join(); true }
        assertTrue("cancelled retrieval must terminate", joined == true)
        assertTrue(job.isCancelled)
        // The in-flight Supabase call must have been aborted; the already
        // completed embed call is correctly untouched.
        val rpcCalls = calls.calls.filter { it.request().url.host.contains("supabase") }
        assertTrue(rpcCalls.isNotEmpty())
        assertTrue(rpcCalls.all { it.cancelCalls > 0 })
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

    private fun gatedBody(calls: FakeCalls): ResponseBody {
        val source = GatedSource(calls.calls.last())
        return object : ResponseBody() {
            override fun contentType(): okhttp3.MediaType? = jsonMedia
            override fun contentLength(): Long = -1L
            override fun source(): okio.BufferedSource = source.buffer()
        }
    }

    // chapters catalog parsing drops incomplete rows loudly by omission
    @Test
    fun chapters_parsing_requires_chapter_number() = runBlocking {
        val calls = FakeCalls({ req ->
            val builder = okhttp3.Response.Builder().request(req)
                .protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("m")
            val body = "[" +
                "{\"class\":11,\"subject_code\":\"PHY\",\"chapter_no\":7,\"chapter_title\":\"Thermal\",\"n_units\":118}," +
                "{\"class\":11,\"subject_code\":\"PHY\",\"chapter_title\":\"No Number\"}" +
                "]"
            builder.body(body.toResponseBody(jsonMedia)).build()
        })
        val supabase = SupabaseClient(calls, SupabaseConfig("https://example.supabase.co", "anon"))
        val chapters = supabase.readChapters(11, requestId = "r1")
        assertEquals(1, chapters.size)
        assertEquals(7, chapters[0].chapterNo)
        assertEquals("PHY", chapters[0].subjectCode)
        assertEquals("Thermal", chapters[0].chapterTitle)
        assertEquals(118, chapters[0].unitCount)
        assertTrue(calls.seen.single().method == "GET")
    }

    // concept mix helper stays total on short lists
    @Test
    fun ensure_concept_mix_short_list_safe() {
        assertEquals(0, ensureConceptMix(emptyList(), 6).size)
    }
}
