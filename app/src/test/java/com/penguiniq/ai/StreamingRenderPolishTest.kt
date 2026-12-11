package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.STREAM_CARET
import com.penguiniq.ai.ui.markdown.hideUnmatchedEmphasis
import com.penguiniq.ai.ui.markdown.orderedListMarker
import com.penguiniq.ai.ui.markdown.settledRenderBlocks
import com.penguiniq.ai.ui.markdown.splitForStreaming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression pins for the streaming UX polish (Phase 31).
 *
 * The device recording showed a half-written `**Question` rendered literally,
 * and a first-delta blank frame because the renderer stripped the caret. These
 * tests keep the pure helpers honest; the Compose wiring is verified on device.
 */
class StreamingRenderPolishTest {

    @Test
    fun hides_unmatched_leading_bold_marker() {
        assertEquals("Question:", hideUnmatchedEmphasis("**Question:"))
    }

    @Test
    fun keeps_balanced_bold_markers() {
        assertEquals("**Question:**", hideUnmatchedEmphasis("**Question:**"))
        assertEquals(
            "**bold** and *ital",
            hideUnmatchedEmphasis("**bold** and *ital"),
        )
    }

    @Test
    fun hides_unmatched_mid_text_marker() {
        assertEquals("Some bold", hideUnmatchedEmphasis("Some **bold"))
    }

    @Test
    fun plain_text_is_untouched() {
        assertEquals("Why does motion exist?", hideUnmatchedEmphasis("Why does motion exist?"))
        assertEquals("", hideUnmatchedEmphasis(""))
    }

    @Test
    fun dangling_markers_are_all_removed_not_just_one() {
        // Device frame showed a literal `**Chapter` while the stream was cut
        // mid-heading. Every unmatched marker must go, and the loop must stop
        // at a balanced document.
        assertEquals("Chapter one", hideUnmatchedEmphasis("**Chapter one"))
        assertEquals("a **b** c bold", hideUnmatchedEmphasis("**a **b** c bold"))
        assertEquals("**a** **b**", hideUnmatchedEmphasis("**a** **b**"))
    }

    @Test
    fun underscores_and_single_asterisks_are_never_touched() {
        // Source IDs (CLS11_PHY_CH03_...) and bullet asterisks must survive.
        assertEquals("CLS11_PHY_CH03_UNIT_02", hideUnmatchedEmphasis("CLS11_PHY_CH03_UNIT_02"))
        assertEquals("* bullet", hideUnmatchedEmphasis("* bullet"))
    }

    @Test
    fun ordered_markers_survive_a_segment_split() {
        // A long question set is split at blank lines, so the second half is
        // rendered as its own document. Numbering must continue, not restart.
        assertEquals("12. ", orderedListMarker("12.", index = 0, listNumber = 1))
        assertEquals("13. ", orderedListMarker("13.", index = 1, listNumber = 1))
        // Auto-numbered list (every marker is "1."): library rule.
        assertEquals("1. ", orderedListMarker("1.", index = 0, listNumber = 1))
        assertEquals("2. ", orderedListMarker("1.", index = 1, listNumber = 1))
        // Section that legitimately starts at 1 -> library rule agrees.
        assertEquals("1. ", orderedListMarker("1.", index = 0, listNumber = 1))
        // Unknown marker -> library rule, never a blank marker.
        assertEquals("5. ", orderedListMarker(null, index = 4, listNumber = 1))
    }

    @Test
    fun caret_survives_the_bold_fix() {
        assertEquals(
            "Question$STREAM_CARET",
            hideUnmatchedEmphasis("**Question$STREAM_CARET"),
        )
    }

    @Test
    fun streaming_tail_keeps_the_caret_for_rendering() {
        // AiRichText keeps the caret in the active tail; only copy/persist
        // paths strip it. This guards the first-delta blank frame.
        val (settled, active) = splitForStreaming("**Question:$STREAM_CARET")
        assertTrue(settled.isEmpty())
        assertTrue(active.endsWith(STREAM_CARET))
    }

    @Test
    fun settled_blocks_keep_a_fenced_code_block_with_blank_lines_intact() {
        val text = """
            Intro paragraph.

            ```kotlin
            fun a() {}

            fun b() {}
            ```

            Closing paragraph.
        """.trimIndent()
        val blocks = settledRenderBlocks(text)
        // One document: LazyColumn re-entry must not rebuild one tree per paragraph.
        assertEquals(1, blocks.size)
        assertTrue(blocks.single().startsWith("Intro paragraph."))
        assertTrue(blocks.single().contains("```kotlin"))
        assertTrue(blocks.single().contains("fun a() {}"))
        assertTrue(blocks.single().contains("fun b() {}"))
        assertTrue(blocks.single().endsWith("Closing paragraph."))
    }

    @Test
    fun settled_blocks_keep_plain_paragraphs_in_one_document_and_strip_the_caret() {
        val blocks = settledRenderBlocks("One.\n\nTwo.$STREAM_CARET")
        assertEquals(listOf("One.\n\nTwo."), blocks)
        assertEquals(emptyList<String>(), settledRenderBlocks(""))
    }

    @Test
    fun settled_blocks_trim_blank_edges() {
        val blocks = settledRenderBlocks("\n\n  \n\nAlpha\n\n   \n\nBeta")
        assertEquals(listOf("Alpha\n\n   \n\nBeta"), blocks)
    }
}
