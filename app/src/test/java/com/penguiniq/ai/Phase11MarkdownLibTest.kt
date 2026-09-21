package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.MAX_MARKDOWN_CHARS
import com.penguiniq.ai.ui.markdown.Segment
import com.penguiniq.ai.ui.markdown.findInlineMathRanges
import com.penguiniq.ai.ui.markdown.isRenderableLatex
import com.penguiniq.ai.ui.markdown.segmentMarkdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 11 (library upgrade) — JVM logic: display-math segmenter, inline
 * math ranges, diagnostics-driven fallback. Rendering itself is covered by
 * the libraries + the USB device checklist.
 */
class Phase11MarkdownLibTest {

    // ---- segmenter: display blocks ----

    @Test
    fun single_display_block() {
        val segs = segmentMarkdown("Intro text.\n\n\$\$x^2\$\$\n\nOutro.")
        assertEquals(3, segs.size)
        assertEquals(Segment.Markdown("Intro text.\n\n"), segs[0])
        assertEquals(Segment.DisplayMath("x^2"), segs[1])
        assertEquals(Segment.Markdown("\n\nOutro."), segs[2])
    }

    @Test
    fun multiple_blocks_and_same_line_bounds() {
        val segs = segmentMarkdown("cost is \$\$x\$\$ rupees and \$\$y = 2\$\$ done")
        assertEquals(5, segs.size)
        assertEquals(Segment.DisplayMath("x"), segs[1])
        assertEquals(Segment.DisplayMath("y = 2"), segs[3])
    }

    @Test
    fun unclosed_tail_stays_markdown() {
        val segs = segmentMarkdown("Text\n\n\$\$\\frac{a}{b}")
        assertEquals(1, segs.size)
        assertTrue(segs[0] is Segment.Markdown)
        assertTrue((segs[0] as Segment.Markdown).text.contains("\$\$"))
    }

    @Test
    fun blank_math_not_a_block() {
        val segs = segmentMarkdown("a\n\n\$\$\$\$\n\nb")
        assertTrue(segs.all { it is Segment.Markdown })
    }

    @Test
    fun fences_win_over_math() {
        val src = "```\n\$\$not math\$\$\n```\n\n\$\$real\$\$"
        val segs = segmentMarkdown(src)
        assertEquals(2, segs.size)
        assertTrue((segs[0] as Segment.Markdown).text.contains("\$\$not math\$\$"))
        assertEquals(Segment.DisplayMath("real"), segs[1])
    }

    @Test
    fun tilde_fences_respected() {
        val src = "~~~\n\$\$not math\$\$\n~~~\n\n\$\$real\$\$"
        val segs = segmentMarkdown(src)
        assertEquals(Segment.DisplayMath("real"), segs.last())
        assertTrue((segs[0] as Segment.Markdown).text.contains("\$\$not math\$\$"))
    }

    @Test
    fun escaped_dollars_ignored() {
        val segs = segmentMarkdown("Price \\$5 please")
        assertTrue(segs.all { it is Segment.Markdown })
        val open = segmentMarkdown("First \\$\$x\$\$")
        assertTrue(open.all { it is Segment.Markdown }) // escaped opener: no block
    }

    @Test
    fun crlf_normalized() {
        val segs = segmentMarkdown("a\r\n\r\n\$\$x\$\$\r\n\r\nb")
        assertEquals(Segment.DisplayMath("x"), segs[1])
    }

    @Test
    fun oversize_skips_segmentation() {
        val big = "x".repeat(MAX_MARKDOWN_CHARS + 1)
        val segs = segmentMarkdown(big)
        assertEquals(listOf(Segment.Markdown(big)), segs)
    }

    @Test
    fun multiline_display_content_kept() {
        val segs = segmentMarkdown("\$\$\nF = ma\n\$\$")
        assertEquals(Segment.DisplayMath("\nF = ma\n"), segs.single())
    }

    // ---- inline ranges ----

    @Test
    fun inline_single_and_multi() {
        assertEquals(listOf(0..7), findInlineMathRanges("\$F = ma\$ ok"))
        assertEquals(listOf(0..2, 9..11), findInlineMathRanges("\$x\$ plus \$y\$"))
    }

    @Test
    fun inline_currency_and_unmatched_plain() {
        assertTrue(findInlineMathRanges("\$5 and \$10").isEmpty())
        assertTrue(findInlineMathRanges("Price \$5").isEmpty())
        assertTrue(findInlineMathRanges("\$open").isEmpty())
    }

    @Test
    fun inline_code_excluded() {
        assertTrue(findInlineMathRanges("`\u0024x\u0024`").isEmpty())
        val mixed = findInlineMathRanges("code `\u0024a\u0024` and \$b\$")
        assertEquals(1, mixed.size)
    }

    @Test
    fun inline_display_not_inline() {
        assertTrue(findInlineMathRanges("\$\$x\$\$").isEmpty())
    }

    @Test
    fun inline_edge_spaces_rejected() {
        assertTrue(findInlineMathRanges("\$ x\$").isEmpty())
        assertTrue(findInlineMathRanges("\$x \$").isEmpty())
    }

    // ---- diagnostics fallback ----

    @Test
    fun renderable_matrix() {
        assertTrue(isRenderableLatex("\\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}"))
        assertTrue(isRenderableLatex("\\begin{bmatrix} 2 & -3 \\\\ 1 & 0 \\end{bmatrix}"))
        assertTrue(isRenderableLatex("\\ce{2H2 + O2 -> 2H2O}"))
        assertTrue(isRenderableLatex("s = ut + \\frac{1}{2}at^2"))
    }

    @Test
    fun malformed_falls_back() {
        // Near-total parser: fragments stay renderable (streaming-friendly);
        // only true errors and blanks fall back. Never throws, ever.
        assertTrue(isRenderableLatex("\\frac{a"))
        assertTrue(isRenderableLatex("\\end{x}"))
        assertTrue(!isRenderableLatex("\\"))
        assertTrue(!isRenderableLatex(""))
        assertTrue(!isRenderableLatex("   "))
    }
}
