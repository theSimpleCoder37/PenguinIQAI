package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.hasStreamingCaret
import com.penguiniq.ai.ui.markdown.splitForStreaming
import com.penguiniq.ai.ui.markdown.stripCaretForCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 11R T-seg — settled-prefix / active-tail segmentation (§8.3).
 * Total + deterministic: every input yields a valid split.
 */
class Phase11RSegmenterTest {

    @Test
    fun empty_splits_to_nothing_active() {
        val (settled, active) = splitForStreaming("")
        assertTrue(settled.isEmpty())
        assertEquals("", active)
    }

    @Test
    fun no_blank_line_keeps_everything_active() {
        val (settled, active) = splitForStreaming("Prove \$\\tan x\$ now")
        assertTrue(settled.isEmpty())
        assertEquals("Prove \$\\tan x\$ now", active)
    }

    @Test
    fun blank_line_splits_settled_from_active() {
        val (settled, active) = splitForStreaming("Para one.\n\nPara two so far")
        assertEquals(listOf("Para one."), settled)
        assertEquals("Para two so far", active)
    }

    @Test
    fun mid_fence_never_splits() {
        val text = "Intro.\n\n```\ncode \$x\$\n\nmore code\n```\n\nTail live"
        val (settled, active) = splitForStreaming(text)
        // The blank lines inside the fence must not become split points;
        // the last safe boundary is before "Tail live".
        assertEquals("Tail live", active)
        assertTrue(settled.size >= 2)
        assertTrue(settled.all { it.isNotEmpty() })
    }

    @Test
    fun fence_containing_blank_lines_stays_active_when_unclosed() {
        val text = "Intro.\n\n```\ncode\n\nmore"
        val (settled, active) = splitForStreaming(text)
        // Fence never closes -> interior blank line is unsafe; only the
        // boundary after "Intro." is safe.
        assertEquals(listOf("Intro."), settled)
        assertEquals("```\ncode\n\nmore", active)
    }

    @Test
    fun unclosed_display_math_tail_never_splits() {
        val text = "Q10 done.\n\nSee \$\$\\frac{a}{b}"
        val (settled, active) = splitForStreaming(text)
        assertEquals(listOf("Q10 done."), settled)
        assertEquals("See \$\$\\frac{a}{b}", active)
    }

    @Test
    fun closed_display_math_allows_split() {
        val text = "Block:\n\n\$\$x^2\$\$\n\nLive tail"
        val (settled, active) = splitForStreaming(text)
        assertEquals("Live tail", active)
        assertEquals(listOf("Block:", "\$\$x^2\$\$"), settled)
    }

    @Test
    fun dollar_currency_lines_do_not_block_settling() {
        val text = "It costs \$5 and \$10.\n\nNext live"
        val (settled, active) = splitForStreaming(text)
        assertEquals(listOf("It costs \$5 and \$10."), settled)
        assertEquals("Next live", active)
    }

    @Test
    fun open_table_tail_stays_active() {
        val text = "Intro.\n\n| a | b |\n|---|---| \n| 1 | 2 |"
        val (settled, active) = splitForStreaming(text)
        // Table may still grow -> keep the tail active together.
        assertTrue(settled.isEmpty() || !active.contains("| 1 | 2 |"))
    }

    @Test
    fun final_settle_produces_settled_only() {
        // A completed message (trailing blank line trimmed): resplitting the
        // whole yields the same settled blocks (idempotent whole-message
        // resegmentation).
        val text = "A.\n\nB.\n\nC."
        val (s1, a1) = splitForStreaming(text)
        assertEquals("C.", a1)
        val rejoined = (s1 + a1).joinToString("\n\n")
        val (s2, a2) = splitForStreaming(rejoined)
        assertEquals(s1 + a1, s2 + a2)
    }

    @Test
    fun streaming_truncations_grow_monotonically() {
        val full = "Para one.\n\nPara two.\n\nPara three live"
        val prefixes = listOf(
            "Para one.\n\nPara",
            "Para one.\n\nPara two.\n\nPara",
            full,
        )
        var lastSettled = 0
        for (p in prefixes) {
            val (s, _) = splitForStreaming(p)
            assertTrue(s.size >= lastSettled)
            lastSettled = s.size
        }
    }

    // --- T-caret: settled text never ends with the caret; copy is raw. ---

    @Test
    fun caret_helpers() {
        assertTrue(hasStreamingCaret("abc▎"))
        assertFalse(hasStreamingCaret("abc"))
        assertFalse(hasStreamingCaret(""))
        assertEquals("abc", stripCaretForCopy("abc▎"))
        assertEquals("abc", stripCaretForCopy("abc▎▎"))
        assertEquals("abc", stripCaretForCopy("abc"))
        assertEquals("", stripCaretForCopy(""))
        // Caret mid-text is content, never stripped.
        assertEquals("a▎b", stripCaretForCopy("a▎b"))
    }
}
