package com.penguiniq.ai

import com.mikepenz.markdown.model.ReferenceLinkHandlerImpl
import com.mikepenz.markdown.model.State
import com.penguiniq.ai.ui.markdown.MarkdownParseCache
import com.penguiniq.ai.ui.markdown.MathMeasureCache
import com.penguiniq.ai.ui.markdown.MathMeasureState
import com.penguiniq.ai.ui.markdown.computeTableColumnWidthsPx
import com.penguiniq.ai.ui.markdown.fontScaleBucket
import com.penguiniq.ai.ui.markdown.mathMeasureKey
import com.penguiniq.ai.ui.markdown.normalizeMathDelimiters
import com.penguiniq.ai.ui.markdown.splitForStreaming
import com.penguiniq.ai.ui.markdown.widthBucket
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 4 — performance guards and cache-invalidation contracts.
 *
 * These are NOT microbenchmarks. They pin two things the rest of the renderer
 * relies on:
 *
 *   1. Hot-path functions remain linear-ish and complete within a generous
 *      bound on realistic input, so a future change that accidentally makes
 *      them quadratic fails loudly instead of silently degrading the app.
 *
 *   2. Cache keys change when the layout context changes (screen width,
 *      font scale), which is what prevents stale measured dimensions from
 *      surviving a rotation or an accessibility font-scale bump.
 *
 * Time bounds are deliberately loose (10–20x headroom over observed local
 * runs) so this file never becomes flaky on slow CI. A failure means the
 * change is *pathological*, not merely "a bit slower".
 */
class RendererPerformanceTest {

    // ---- streaming splitter ----

    /**
     * A realistic long AI answer: ~60 paragraphs, mixed prose and a few
     * fenced blocks, ~12 KB total.
     */
    private fun longAnswer(paragraphs: Int = 100): String = buildString {
        repeat(paragraphs) { i ->
            appendLine("Paragraph $i about photosynthesis and the light reaction.")
            appendLine()
            if (i % 15 == 7) {
                appendLine("```kotlin")
                appendLine("val x = $i // some code \$5 inside a fence")
                appendLine("```")
                appendLine()
            }
        }
    }.trimEnd()

    @Test
    fun split_for_streaming_long_answer_is_fast() {
        val text = longAnswer()
        assertTrue("fixture must be substantial", text.length > 5_000)

        // Warm up so JIT noise does not dominate a single measurement.
        repeat(20) { splitForStreaming(text) }

        val startNs = System.nanoTime()
        val iterations = 100
        repeat(iterations) { splitForStreaming(text) }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val perCallMs = elapsedMs / iterations

        // Generous bound: local runs are well under 1 ms on a 12 KB input.
        // 25 ms/call would mean the splitter became quadratic.
        assertTrue(
            "splitForStreaming averaged ${"%.2f".format(perCallMs)} ms/call on a " +
                "${text.length}-char input; expected < 25 ms",
            perCallMs < 25.0,
        )
    }

    /**
     * Doubling input length should not more than ~3x the cost.
     *
     * Linear cost is 2x; a quadratic regression is 4x+. The 3.0x threshold
     * keeps the 4x+ detection with a 25% safety margin on the linear side,
     * while absorbing the sub-millisecond JVM measurement noise that made a
     * 2.5x threshold flaky on loaded CI machines (observed: 2.75x on a run
     * where the underlying function itself was unchanged).
     *
     * Warmup bumped 20 -> 100 and iterations 50 -> 500 so JIT compilation,
     * garbage collection, and OS scheduler jitter average out. Not a
     * benchmark — a regression gate. If a future change makes this fail
     * repeatedly in isolation, that IS a real signal worth investigating.
     */
    @Test
    fun split_for_streaming_is_linear_in_input_size() {
        val small = longAnswer(paragraphs = 60)
        val large = longAnswer(paragraphs = 120)
        repeat(100) { splitForStreaming(small); splitForStreaming(large) }

        fun perCallNs(text: String): Double {
            val iterations = 500
            val startNs = System.nanoTime()
            repeat(iterations) { splitForStreaming(text) }
            return (System.nanoTime() - startNs).toDouble() / iterations
        }

        val smallNs = perCallNs(small)
        val largeNs = perCallNs(large)
        val ratio = largeNs / smallNs.coerceAtLeast(1.0)
        assertTrue(
            "splitForStreaming scaled ${"%.2f".format(ratio)}x for ~2x input " +
                "(small=${"%.0f".format(smallNs)}ns, large=${"%.0f".format(largeNs)}ns); " +
                "expected < 3.0x — a larger ratio suggests a quadratic regression",
            ratio < 3.0,
        )
    }

    // ---- normalizer (runs once per settled segment during streaming) ----

    @Test
    fun normalize_is_linear_and_fast() {
        val segment = buildString {
            repeat(40) { appendLine("Line $it with \\(x^2\\) and plain prose around it.") }
        }
        repeat(20) { normalizeMathDelimiters(segment) }
        val startNs = System.nanoTime()
        val iterations = 200
        repeat(iterations) { normalizeMathDelimiters(segment) }
        val perCallMs = ((System.nanoTime() - startNs) / 1_000_000.0) / iterations
        assertTrue(
            "normalizeMathDelimiters averaged ${"%.3f".format(perCallMs)} ms/call; expected < 10 ms",
            perCallMs < 10.0,
        )
    }

    // ---- table width solver ----

    @Test
    fun table_width_solver_handles_many_columns_quickly() {
        // 20 columns x 50 rows = 1000 cells. Real tables in this app are far
        // smaller; this is a stress case, not a realistic one.
        val cols = 20
        val rows = 50
        val floors = List(cols) { 120f }
        val content = List(cols) { 800f }

        repeat(20) { computeTableColumnWidthsPx(floors, content, 1200f) }
        val startNs = System.nanoTime()
        val iterations = 200
        repeat(iterations) { computeTableColumnWidthsPx(floors, content, 1200f) }
        val perCallMs = ((System.nanoTime() - startNs) / 1_000_000.0) / iterations
        assertTrue(
            "computeTableColumnWidthsPx averaged ${"%.4f".format(perCallMs)} ms/call " +
                "for a $cols-column table; expected < 5 ms",
            perCallMs < 5.0,
        )
        // Sanity: the solver still produces a valid result under stress.
        val widths = computeTableColumnWidthsPx(floors, content, 1200f)
        assertEquals(cols, widths.size)
        assertTrue(widths.all { it >= 120f - 0.5f })
    }

    // ---- cache key invalidation ----

    @Test
    fun screen_resize_changes_cache_key() {
        // Same formula, same font scale, two different viewport widths on
        // opposite sides of a bucket boundary.
        val narrow = mathMeasureKey("\\frac{a}{b}", availableWidthPx = 360f, fontScale = 1f, configVersion = 1)
        val wide = mathMeasureKey("\\frac{a}{b}", availableWidthPx = 1024f, fontScale = 1f, configVersion = 1)
        assertNotEquals(
            "different screen widths must not share a cache entry — " +
                "a stale width would misroute INLINE vs PROMOTE after rotation",
            narrow, wide,
        )
        // Small jitter within one bucket must still share.
        val a = mathMeasureKey("\\frac{a}{b}", 600f, 1f, 1)
        val b = mathMeasureKey("\\frac{a}{b}", 608f, 1f, 1)
        assertEquals(a, b)
    }

    @Test
    fun font_scale_change_changes_cache_key() {
        val normal = mathMeasureKey("x^2", 600f, fontScale = 1.0f, configVersion = 1)
        val large = mathMeasureKey("x^2", 600f, fontScale = 1.5f, configVersion = 1)
        assertNotEquals(
            "accessibility font-scale bump must invalidate the measurement",
            normal, large,
        )
        assertNotEquals(fontScaleBucket(1.0f), fontScaleBucket(1.5f))
    }

    @Test
    fun config_version_bump_invalidates_entire_cache() {
        val before = mathMeasureKey("x^2", 600f, 1f, configVersion = 1)
        val after = mathMeasureKey("x^2", 600f, 1f, configVersion = 2)
        assertNotEquals(
            "bumping MATH_CONFIG_VERSION must invalidate every entry — " +
                "this is how a renderer-config change avoids stale dimensions",
            before, after,
        )
    }

    @Test
    fun distinct_formulas_never_collide() {
        val a = mathMeasureKey("x^2", 600f, 1f, 1)
        val b = mathMeasureKey("y^2", 600f, 1f, 1)
        assertNotEquals(a, b)
    }

    @Test
    fun width_and_font_buckets_stay_stable_under_jitter() {
        // A cluster of near-identical widths collapses to one bucket.
        val widths = listOf(600f, 602f, 605f, 608f, 610f)
        assertEquals(1, widths.map(::widthBucket).toSet().size)
        // A cluster of near-identical font scales collapses to one bucket.
        val scales = listOf(1.00f, 1.02f, 1.05f, 1.08f)
        assertEquals(1, scales.map(::fontScaleBucket).toSet().size)
    }

    // ---- cache integration: repeated measurement is served from cache ----

    @Test
    fun repeated_terminal_state_does_not_evict_itself() {
        // Simulates the "large conversation with a repeated equation" case:
        // the same formula is looked up many times. Its cache entry must
        // survive — a cache that evicted on every read would re-measure.
        val cache = MathMeasureCache(maxEntries = 4)
        val key = mathMeasureKey("E = mc^2", 600f, 1f, 1)
        cache.put(key, MathMeasureState.Success(100f, 20f))
        repeat(50) {
            assertEquals(MathMeasureState.Success(100f, 20f), cache.get(key))
        }
        assertEquals(1, cache.size)
    }

    // ---- settled markdown cache ----

    private fun success(markdown: String): State.Success {
        val root = MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(markdown)
        return State.Success(root, markdown, true, ReferenceLinkHandlerImpl())
    }

    @Test
    fun parsed_markdown_is_reused_for_the_same_content() {
        MarkdownParseCache.clearForTests()
        MarkdownParseCache.put("hello", success("hello"))
        val first = MarkdownParseCache.get("hello")
        val second = MarkdownParseCache.get("hello")
        assertSame("a scroll re-entry must not rebuild the parse state", first, second)
        val state = first?.state?.value
        assertTrue(state is State.Success)
        assertEquals("hello", (state as State.Success).content)
    }

    @Test
    fun settled_markdown_cache_is_bounded_and_evicts_the_oldest() {
        MarkdownParseCache.clearForTests()
        repeat(30) { i -> MarkdownParseCache.put("doc-$i", success("doc $i")) }
        assertEquals(24, MarkdownParseCache.sizeForTests())
        assertNull("oldest document should be evicted", MarkdownParseCache.get("doc-0"))
        assertTrue(MarkdownParseCache.get("doc-29") != null)
    }

    @Test
    fun mixed_conversation_does_not_grow_cache_unbounded() {
        // Simulates a long conversation streaming many distinct formulas.
        // The cache must stay at its capacity no matter how many formulas
        // are measured.
        val cache = MathMeasureCache(maxEntries = 16)
        repeat(500) { i ->
            cache.put(
                mathMeasureKey("f_{$i}(x)", 600f, 1f, 1),
                MathMeasureState.Success(i.toFloat() + 1f, 10f),
            )
        }
        assertEquals(16, cache.size)
    }
}