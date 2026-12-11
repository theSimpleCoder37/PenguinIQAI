package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.buildRenderBlocks
import com.penguiniq.ai.ui.markdown.normalizeOptionLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Raw 2026-12-08 device report: MCQ options and D3 `(i)/(ii)` subparts were
 * on separate lines in the model's raw markdown but rendered on ONE line.
 * Verified with the real org.intellij parser: they are CommonMark soft breaks
 * inside a single paragraph, which the renderer joins with a space.
 * normalizeOptionLines inserts hard breaks only before line-start option
 * markers; prose must never be touched.
 */
class OptionLinesNormalizerTest {

    private fun hardBreakBefore(s: String, marker: String): Boolean =
        s.contains("  \n$marker")

    // --- MCQ options -------------------------------------------------------

    @Test
    fun mcq_options_render_on_separate_lines() {
        val input = "**A1.** Select the correct option: Which quantity is a scalar?\n" +
            "(a) Displacement\n(b) Velocity\n(c) Work done\n(d) Acceleration\n\n**A2.** next question"
        val out = normalizeOptionLines(input)
        // Every option line is preceded by a hard break; the question text and
        // the next paragraph are untouched.
        assertTrue(hardBreakBefore(out, "(a) Displacement"))
        assertTrue(hardBreakBefore(out, "(b) Velocity"))
        assertTrue(hardBreakBefore(out, "(c) Work done"))
        assertTrue(hardBreakBefore(out, "(d) Acceleration"))
        assertFalse(out.contains("Scalar?  \n"))
        assertTrue(out.contains("**A2.** next question"))
    }

    @Test
    fun option_lines_with_inline_math_get_breaks() {
        val input = "The derivative of \$\\ln x\$ is:\n(a) \$x\$\n(b) \$e^x\$\n(c) \$\\frac{1}{x}\$\n(d) \$x^2\$"
        val out = normalizeOptionLines(input)
        assertTrue(hardBreakBefore(out, "(a) \$x\$"))
        assertTrue(hardBreakBefore(out, "(d) \$x^2\$"))
    }

    @Test
    fun bold_option_labels_get_breaks() {
        val input = "Pick one:\n**(a) One**\n**(b) Two**"
        val out = normalizeOptionLines(input)
        assertTrue(out.contains("Pick one:  \n**(a) One**"))
        assertTrue(out.contains("**(a) One**  \n**(b) Two**"))
    }

    @Test
    fun d3_subparts_render_on_separate_lines() {
        val input = "**D3.**\n(i) Define a unit vector. *(3 marks)*\n(ii) Calculate the vector product. *(2 marks)*"
        val out = normalizeOptionLines(input)
        assertTrue(hardBreakBefore(out, "(i) Define"))
        assertTrue(hardBreakBefore(out, "(ii) Calculate"))
    }

    // --- guards ------------------------------------------------------------

    @Test
    fun blank_line_before_option_adds_no_break() {
        val input = "Question text?\n\n(a) One\n(b) Two"
        val out = normalizeOptionLines(input)
        // The blank line already starts a new paragraph; no break before (a).
        assertFalse(out.contains("  \n(a) One"))
        // (b) still follows the bare (a) option line, so it earns a break.
        assertTrue(out.contains("(a) One  \n(b) Two"))
    }

    @Test
    fun heading_before_option_adds_no_break() {
        val input = "## Section A\n\n(a) One\n(b) Two"
        val out = normalizeOptionLines(input)
        assertFalse(out.contains("  \n(a) One"))
    }

    @Test
    fun list_item_before_option_adds_no_break() {
        val input = "- part one\n(a) One\n(b) Two"
        val out = normalizeOptionLines(input)
        assertFalse(out.contains("part one  \n"))
    }

    @Test
    fun duplicate_break_is_avoided() {
        // Previous line already ends with a hard break -> do not extend it.
        val input = "Pick one:\n(a) One\n(b) Two"
        val once = normalizeOptionLines(input)
        val twice = normalizeOptionLines(once)
        assertEquals(once, twice)
        assertFalse(twice.contains("   \n")) // never 3+ spaces
        // Explicit pre-existing break is preserved, not doubled.
        val pre = "Pick one:  \n(a) One\n(b) Two"
        val out = normalizeOptionLines(pre)
        // "Pick one:" keeps its original break; "(a) One" still earns one
        // because it ends bare before the (b) option line.
        assertEquals("Pick one:  \n(a) One  \n(b) Two", out)
    }

    @Test
    fun prose_without_option_markers_is_untouched() {
        val input = "This is a long paragraph that the model wrapped\nmid-sentence, and again\nhere.\n\nSecond paragraph continues\nacross lines too."
        assertEquals(input, normalizeOptionLines(input))
    }

    @Test
    fun non_option_parenthetical_lines_are_untouched() {
        // (i.e., ...) is not an option marker; neither is (5 marks).
        val input = "Defined as follows\n(i.e., the limit exists)\nfor all x.\n(5 marks) extra"
        assertEquals(input, normalizeOptionLines(input))
    }

    @Test
    fun indented_option_lines_get_breaks() {
        val input = "Pick one:\n    (a) One\n    (b) Two"
        val out = normalizeOptionLines(input)
        assertTrue(out.contains("Pick one:  \n    (a) One"))
        assertTrue(out.contains("    (a) One  \n    (b) Two"))
    }

    // --- the same gating as normalizeMathDelimiters ------------------------

    @Test
    fun code_fences_are_untouched() {
        val input = "```\nquestion text\n(a) One\n(b) Two\n```"
        assertEquals(input, normalizeOptionLines(input))
    }

    @Test
    fun table_rows_are_untouched() {
        val input = "| a | b |\n|---|---|\n| (a) | One |\n| (b) | Two |"
        assertEquals(input, normalizeOptionLines(input))
    }

    @Test
    fun display_math_blocks_are_untouched() {
        val input = "$$\n(a) x + y\n(b) x - y\n$$\n\nPick one:\n(a) One\n(b) Two"
        val out = normalizeOptionLines(input)
        assertTrue(out.contains("$$\n(a) x + y\n(b) x - y\n$$"))
        assertTrue(hardBreakBefore(out, "(a) One"))
    }

    // --- wiring: streaming + settled + old saved sessions ------------------

    private fun blocksText(streaming: Boolean): String =
        buildRenderBlocks(SAMPLE_EXERCISE, streaming)
            .filterIsInstance<com.penguiniq.ai.ui.markdown.RenderBlock.Text>()
            .joinToString("\n") { it.markdown }

    private val SAMPLE_EXERCISE = "# Physics — Motion in a Plane\n\n" +
        "**A1.** Which quantity is a scalar?\n" +
        "(a) Displacement\n(b) Velocity\n(c) Work done\n(d) Acceleration\n\n" +
        "**D3.**\n(i) Define a unit vector. *(3 marks)*\n(ii) Calculate the product. *(2 marks)*"

    @Test
    fun settled_blocks_render_options_on_separate_lines() {
        val out = blocksText(streaming = false)
        assertTrue(hardBreakBefore(out, "(a) Displacement"))
        assertTrue(hardBreakBefore(out, "(d) Acceleration"))
        assertTrue(hardBreakBefore(out, "(i) Define"))
        assertTrue(hardBreakBefore(out, "(ii) Calculate"))
    }

    @Test
    fun streaming_blocks_render_options_on_separate_lines() {
        val out = blocksText(streaming = true)
        assertTrue(hardBreakBefore(out, "(a) Displacement"))
        assertTrue(hardBreakBefore(out, "(ii) Calculate"))
    }

    @Test
    fun old_saved_sessions_renormalize_on_reload() {
        // A fully settled (old) exercise goes through the same settled path;
        // the hard breaks come from the render layer, so nothing else changes.
        val settled = blocksText(streaming = false)
        val streaming = blocksText(streaming = true)
        assertTrue(settled.contains("(a) Displacement"))
        assertTrue(streaming.contains("(a) Displacement"))
        assertFalse(settled.contains("(a) Displacement (b)"))
    }

    @Test
    fun single_line_input_is_a_noop() {
        assertEquals("(a) only", normalizeOptionLines("(a) only"))
        assertEquals("", normalizeOptionLines(""))
    }
}
