package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.computeTableColumnWidthsPx
import com.penguiniq.ai.ui.markdown.maxPerColumn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 1 — table layout math. Pure JVM; no Compose, no density, no
 * rendering. Every assertion pins a guarantee that the composable relies
 * on to prevent the frozen-cell bug from recurring.
 */
class MarkdownTableLayoutTest {

    @Test
    fun empty_input_returns_empty() {
        assertEquals(emptyList<Float>(), computeTableColumnWidthsPx(emptyList(), emptyList(), 800f))
    }

    @Test
    fun short_content_in_wide_viewport_fills_up_to_cap() {
        // Two short columns in a wide viewport: fill step should grow them
        // to the available width, capped by maxColumnPx.
        val widths = computeTableColumnWidthsPx(
            columnMinIntrinsicPx = listOf(96f, 96f),
            columnContentPx = listOf(100f, 96f),
            availableWidthPx = 800f,
        )
        assertEquals(2, widths.size)
        assertEquals(800f, widths.sum(), 1f)
        assertTrue("each col <= cap: $widths", widths.all { it <= 640f + 1f })
    }

    @Test
    fun min_column_floor_respected_for_short_tokens() {
        // 1-character unbreakable tokens still respect the readability floor.
        val widths = computeTableColumnWidthsPx(
            columnMinIntrinsicPx = listOf(10f, 10f),
            columnContentPx = listOf(10f, 10f),
            availableWidthPx = 800f,
            minColumnPx = 96f,
        )
        assertTrue("col 0 >= floor: ${widths[0]}", widths[0] >= 96f)
        assertTrue("col 1 >= floor: ${widths[1]}", widths[1] >= 96f)
    }

    @Test
    fun long_unbreakable_token_capped_at_hard_max() {
        // 2000px unbreakable token in a single column: floor is clamped by
        // hardMaxPx (safety valve); caller scrolls.
        val widths = computeTableColumnWidthsPx(
            columnMinIntrinsicPx = listOf(2000f),
            columnContentPx = listOf(2100f),
            availableWidthPx = 800f,
            hardMaxPx = 1600f,
        )
        assertEquals(1, widths.size)
        assertEquals(1600f, widths[0], 1f)
        assertTrue("scroll required", widths.sum() > 800f)
    }

    @Test
    fun floors_exceeding_available_trigger_scroll_mode() {
        // Two 500px unbreakable tokens in a 400px viewport. Scroll mode
        // returns floors exactly — each column is its unbreakable width.
        val widths = computeTableColumnWidthsPx(
            columnMinIntrinsicPx = listOf(500f, 500f),
            columnContentPx = listOf(600f, 600f),
            availableWidthPx = 400f,
            hardMaxPx = 1600f,
        )
        assertEquals(500f, widths[0], 1f)
        assertEquals(500f, widths[1], 1f)
        assertTrue("sum exceeds available → scroll", widths.sum() > 400f)
    }

    @Test
    fun content_wider_than_max_column_is_capped() {
        // Content 1000px but maxColumnPx caps growth at 640.
        val widths = computeTableColumnWidthsPx(
            columnMinIntrinsicPx = listOf(96f),
            columnContentPx = listOf(1000f),
            availableWidthPx = 800f,
            minColumnPx = 96f,
            maxColumnPx = 640f,
            hardMaxPx = 1600f,
        )
        assertEquals(1, widths.size)
        assertTrue("capped at max: ${widths[0]}", widths[0] <= 640f + 1f)
    }

    @Test
    fun long_content_gets_more_width_than_short_content() {
        // Tight viewport (400px) forces the budget to split by content.
        val widths = computeTableColumnWidthsPx(
            columnMinIntrinsicPx = listOf(80f, 80f),
            columnContentPx = listOf(800f, 100f),
            availableWidthPx = 400f,
            minColumnPx = 96f,
            maxColumnPx = 640f,
            hardMaxPx = 1600f,
        )
        assertTrue("long ${widths[0]} > short ${widths[1]}", widths[0] > widths[1])
    }

    @Test
    fun zero_available_returns_floors() {
        val widths = computeTableColumnWidthsPx(
            columnMinIntrinsicPx = listOf(80f, 80f),
            columnContentPx = listOf(200f, 200f),
            availableWidthPx = 0f,
        )
        assertEquals(2, widths.size)
        // Floors are max of the floor and minColumnPx; nothing should be
        // squeezed below that.
        assertTrue(widths.all { it >= 96f })
    }

    @Test
    fun sum_never_exceeds_available_when_available_positive() {
        val widths = computeTableColumnWidthsPx(
            columnMinIntrinsicPx = listOf(96f, 96f, 96f, 96f),
            columnContentPx = listOf(300f, 400f, 200f, 500f),
            availableWidthPx = 1024f,
        )
        assertTrue(
            "sum ${widths.sum()} <= 1024",
            widths.sum() <= 1024f + 1f,
        )
    }

    @Test
    fun size_mismatch_throws_clear_error() {
        try {
            computeTableColumnWidthsPx(listOf(96f), listOf(96f, 96f), 800f)
            throw AssertionError("expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("same size") == true)
        }
    }

    @Test
    fun max_per_column_uses_widest_across_rows() {
        val rows = listOf(
            listOf(100f, 200f),
            listOf(500f, 50f),
            listOf(300f, 150f),
        )
        assertEquals(listOf(500f, 200f), maxPerColumn(rows))
    }

    @Test
    fun max_per_column_handles_ragged_rows() {
        val rows = listOf(
            listOf(100f),
            listOf(50f, 200f),
            listOf(75f, 25f, 300f),
        )
        assertEquals(listOf(100f, 200f, 300f), maxPerColumn(rows))
    }

    @Test
    fun max_per_column_empty() {
        assertEquals(emptyList<Float>(), maxPerColumn(emptyList()))
    }
}