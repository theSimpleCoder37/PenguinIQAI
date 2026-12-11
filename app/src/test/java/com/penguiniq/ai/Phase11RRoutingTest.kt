package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.MathPlacement
import com.penguiniq.ai.ui.markdown.decideMathPlacement
import com.penguiniq.ai.ui.markdown.isTallMath
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 11R T-ladder — measurement-driven routing (§5) as a pure decision
 * function (width/height as plain floats, no Compose deps) + T-refer
 * (node-scope rendering decision inputs).
 */
class Phase11RRoutingTest {

    @Test
    fun fits_inline_stays_inline() {
        assertEquals(
            MathPlacement.INLINE,
            decideMathPlacement(120f, 20f, 600f, 26f),
        )
    }

    @Test
    fun wide_promotes_to_display_line() {
        // STR-TRIG-INLINE class: wider than the paragraph -> own line.
        assertEquals(
            MathPlacement.PROMOTE,
            decideMathPlacement(900f, 22f, 600f, 26f),
        )
    }

    @Test
    fun tall_promotes_even_when_narrow() {
        // STR-FRAC-STACK class: stacked constructs escape inline boxes.
        // Threshold increased to 2.5f, so we use 70f (which is > 65f).
        assertEquals(
            MathPlacement.PROMOTE,
            decideMathPlacement(100f, 70f, 600f, 26f),
        )
    }

    @Test
    fun unmeasurable_goes_raw_never_blank() {
        assertEquals(MathPlacement.RAW, decideMathPlacement(null, 20f, 600f, 26f))
        assertEquals(MathPlacement.RAW, decideMathPlacement(100f, null, 600f, 26f))
        assertEquals(MathPlacement.RAW, decideMathPlacement(0f, 20f, 600f, 26f))
        assertEquals(MathPlacement.RAW, decideMathPlacement(100f, 0f, 600f, 26f))
        assertEquals(MathPlacement.RAW, decideMathPlacement(-5f, 20f, 600f, 26f))
    }

    @Test
    fun shrink_ladder_order_wide_before_tall() {
        // Both violations -> PROMOTE (the display path wraps + shrinks).
        assertEquals(
            MathPlacement.PROMOTE,
            decideMathPlacement(900f, 80f, 600f, 26f),
        )
    }

    @Test
    fun unknown_width_keeps_short_inline_promotes_tall() {
        // PROMOTE threshold is 2.5 * lineHeight (26 * 2.5 = 65f).
        // 20f stays INLINE, 70f promotes (60f was the old threshold's cutoff).
        assertEquals(MathPlacement.INLINE, decideMathPlacement(120f, 20f, 0f, 26f))
        assertEquals(MathPlacement.PROMOTE, decideMathPlacement(120f, 70f, 0f, 26f))
        assertEquals(MathPlacement.INLINE, decideMathPlacement(120f, 20f, -1f, 26f))
    }

    @Test
    fun tall_hint_shapes() {
        assertTrue(isTallMath("\\frac{a}{b}\\\\c"))
        assertTrue(isTallMath("\\begin{cases}x\\end{cases}"))
        assertEquals(false, isTallMath("\\tan(3x)\\tan(2x)"))
    }

    // --- T-refer: the Refer branch must render the node's own slice. ---

    @Test
    fun refer_paragraph_slice_is_not_whole_message() {
        val content = "Refer Fig 4.2 for the diagram.\n\nSecond paragraph here."
        val root = MarkdownParser(GFMFlavourDescriptor())
            .parse(MarkdownElementTypes.MARKDOWN_FILE, content)
        val paras = root.children.filter { it.type == MarkdownElementTypes.PARAGRAPH }
        assertEquals(2, paras.size)
        val first = paras[0]
        val slice = content.substring(first.startOffset, first.endOffset)
        // The slice is exactly the Refer line — rendering it (not content)
        // keeps the message text appearing exactly once.
        assertEquals("Refer Fig 4.2 for the diagram.", slice)
        assertTrue(slice.length < content.length)
        assertTrue(slice.trimStart().startsWith("Refer"))
    }
}
