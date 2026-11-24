package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.KsvgDiagramRenderer
import com.penguiniq.ai.ui.markdown.SvgQuality
import com.penguiniq.ai.ui.markdown.SvgSanitizer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase P0 — the quality pass that runs between "safe" and "renderable".
 *
 * Rule under test: it only ever drops or clamps individual leaf elements, and it
 * never turns a clean document into something different. A diagram that would
 * have rendered must be byte-identical after polish; a figure must never be lost
 * because one label was malformed.
 */
class SvgQualityTest {

    private val good = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 120">
          <title>Box</title>
          <desc>A single labelled box.</desc>
          <rect x="10" y="10" width="80" height="40" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2" />
          <text x="20" y="36" font-family="sans-serif" font-size="14" fill="#1F2A37">Cell</text>
        </svg>
    """.trimIndent()

    @Test
    fun clean_document_is_untouched() {
        val result = SvgQuality.polish(good)
        assertFalse(result.changed)
        assertEquals(good, result.svg)
        assertEquals(0, result.droppedElements)
        assertEquals(0, result.clampedFonts)
    }

    @Test
    fun empty_text_element_is_dropped_but_the_figure_survives() {
        val svg = good.replace(
            """<text x="20" y="36" font-family="sans-serif" font-size="14" fill="#1F2A37">Cell</text>""",
            """<text x="20" y="36" font-family="sans-serif" font-size="14"></text>""",
        )
        val result = SvgQuality.polish(svg)
        assertEquals(1, result.droppedElements)
        assertFalse(result.svg.contains("<text"))
        assertTrue(result.svg.contains("<rect"))
        // Still valid and still parseable.
        assertNull(SvgSanitizer.check(result.svg))
        assertNotNull(runBlocking { KsvgDiagramRenderer.parse(result.svg) })
    }

    @Test
    fun text_without_coordinates_is_dropped() {
        val svg = good.replace(
            """<text x="20" y="36" font-family="sans-serif" font-size="14" fill="#1F2A37">Cell</text>""",
            """<text font-family="sans-serif" font-size="14">Cell</text>""",
        )
        val result = SvgQuality.polish(svg)
        assertEquals(1, result.droppedElements)
        assertFalse("text would paint at the origin", result.svg.contains(">Cell<"))
    }

    @Test
    fun self_closing_text_is_dropped() {
        val svg = good.replace(
            """<text x="20" y="36" font-family="sans-serif" font-size="14" fill="#1F2A37">Cell</text>""",
            """<text x="20" y="36" font-size="14" />""",
        )
        assertEquals(1, SvgQuality.polish(svg).droppedElements)
    }

    @Test
    fun tiny_and_huge_fonts_are_clamped() {
        val tiny = SvgQuality.polish(good.replace("font-size=\"14\"", "font-size=\"5\""))
        assertEquals(1, tiny.clampedFonts)
        assertTrue(tiny.svg.contains("font-size=\"12\""))

        val huge = SvgQuality.polish(good.replace("font-size=\"14\"", "font-size=\"120\""))
        assertEquals(1, huge.clampedFonts)
        assertTrue(huge.svg.contains("font-size=\"24\""))

        // ---------------------------------------------------------------
        // In-range sizes (and non-numeric values) are left alone.
        val middle = SvgQuality.polish(good.replace("font-size=\"14\"", "font-size=\"16\""))
        assertFalse(middle.changed)
    }

    @Test
    fun nan_and_negative_geometry_is_dropped() {
        val nan = good.replace(
            """<rect x="10" y="10" width="80" height="40" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2" />""",
            """<rect x="10" y="10" width="80" height="40" fill="#FFFFFF" transform="translate(NaN 0)" />""",
        )
        assertTrue(SvgQuality.polish(nan).droppedElements >= 1)

        val negative = good.replace("width=\"80\" height=\"40\"", "width=\"-80\" height=\"40\"")
        val result = SvgQuality.polish(negative)
        assertEquals(1, result.droppedElements)
        assertFalse("negative width must not reach KSVG", result.svg.contains("width=\"-80\""))
    }

    @Test
    fun polish_never_removes_the_last_drawable_shape() {
        // Every discrete element is unusable: the original must be returned so a
        // partially broken figure is still attempted instead of showing a card.
        val svg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">
              <rect x="-1" y="10" width="-5" height="10" />
            </svg>
        """.trimIndent()
        val result = SvgQuality.polish(svg)
        assertEquals(svg, result.svg)
        assertFalse(result.changed)
    }

    @Test
    fun repeated_polish_is_idempotent() {
        val messy = good
            .replace("font-size=\"14\"", "font-size=\"4\"")
            .replace(
                """<text x="20" y="36" font-family="sans-serif" font-size="4" fill="#1F2A37">Cell</text>""",
                """<text x="20" y="36" font-size="4">Cell</text><text font-size="14">Orphan</text>""",
            )
        val once = SvgQuality.polish(messy)
        val twice = SvgQuality.polish(once.svg)
        assertEquals(once.svg, twice.svg)
        assertFalse(twice.changed)
    }

    @Test
    fun explicit_closing_tags_are_preserved() {
        // Regression: rewriting `<path ...></path>` into `<path .../></path>` makes
        // the document ill-formed, so KSVG rejected the whole figure.
        val svg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 120">
              <path d="M10 10 L60 60"></path>
              <line x1="10" y1="90" x2="90" y2="90"></line>
              <text x="20" y="36" font-size="14">A</text>
            </svg>
        """.trimIndent()
        val result = SvgQuality.polish(svg)
        assertFalse(result.changed)
        assertEquals(svg, result.svg)
        assertNull(SvgSanitizer.check(result.svg))
        assertNotNull(runBlocking { KsvgDiagramRenderer.parse(result.svg) })
    }

    @Test
    fun extraction_applies_polish_to_the_delivered_document() {
        val fenced = """
            Look at this:

            ```svg
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 120">
              <rect x="10" y="10" width="80" height="40" fill="#FFF" stroke="#1F2A37" />
              <text x="20" y="36" font-size="4">Too small</text>
              <text font-size="14">No position</text>
            </svg>
            ```
        """.trimIndent()
        val blocks = com.penguiniq.ai.ui.markdown.extractSvgBlocks(fenced, streaming = false).blocks
        val diagram = blocks.filterIsInstance<com.penguiniq.ai.ui.markdown.RenderBlock.Diagram>().single()
        assertTrue("clamped font not applied", diagram.svg.contains("font-size=\"12\""))
        assertFalse("unpositioned text survived", diagram.svg.contains("No position"))
        assertNull(SvgSanitizer.check(diagram.svg))
    }
}
