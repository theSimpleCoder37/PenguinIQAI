package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.KsvgDiagramRenderer
import com.penguiniq.ai.ui.markdown.RenderBlock
import com.penguiniq.ai.ui.markdown.SvgSanitizer
import com.penguiniq.ai.ui.markdown.extractSvgBlocks
import com.penguiniq.ai.ui.markdown.svgAccessibilityLabel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Phase SVG-M4 — every worked example inside every prompt must be valid for the
 * renderer we actually ship.
 *
 * The three assets embed the same OUTPUT CONTRACT, including three worked SVG
 * examples (ray optics, chemistry structure, biology process). If any example
 * stops passing our own sanitizer/parser, the prompts would be teaching the
 * model a format the app cannot draw — a silent, whole-feature regression that
 * no other test catches.
 *
 * This test runs the real pipeline the app runs: extractor -> sanitizer ->
 * KSVG parse. It also checks every example respects the budgets the prompt
 * promises (90 drawn elements, 14000 characters).
 */
class PromptDiagramTest {

    private val assets = listOf(
        "answer_maker_v3.txt",
        "buddy_prompt_v3.txt",
        "exercise_prompt_v3.txt",
    )

    private fun read(name: String): String {
        val f = File("src/main/assets/prompts/$name")
        assertTrue("missing asset: $name", f.exists())
        return f.readText()
    }

    /** Every SVG fenced block in the prompt, including the fence markers. */
    private fun exampleFences(text: String): List<String> {
        val fences = mutableListOf<String>()
        var from = 0
        while (true) {
            val open = text.indexOf("```svg", from)
            if (open < 0) break
            val close = text.indexOf("```", open + 6)
            assertTrue("unterminated SVG example in prompt", close > open)
            fences += text.substring(open, close + 3)
            from = close + 3
        }
        return fences
    }

    /** The SVG document only, without the fence markers. */
    private fun exampleSvg(fence: String): String =
        fence.removePrefix("```svg").removeSuffix("```").trim('\n', '\r')

    @Test
    fun every_prompt_ships_renderable_examples() {
        for (name in assets) {
            val fences = exampleFences(read(name))
            assertTrue("$name: expected at least 3 worked examples", fences.size >= 3)

            for ((index, fence) in fences.withIndex()) {
                val svg = exampleSvg(fence)
                val label = "$name example " + (index + 1)

                assertNull("$label: rejected by SvgSanitizer", SvgSanitizer.check(svg))

                val blocks = extractSvgBlocks(fence, streaming = false, startOrdinal = 0).blocks
                assertEquals("$label: must be one diagram block", 1, blocks.size)
                val diagram = blocks.single() as RenderBlock.Diagram
                assertEquals("$label: body must survive extraction", svg, diagram.svg)

                val parsed = runBlocking { KsvgDiagramRenderer.parse(svg) }
                assertNotNull("$label: failed to parse in KSVG", parsed)
                val ratio = parsed!!.aspectRatio
                assertTrue("$label: unexpected aspect ratio $ratio", ratio in 1.2f..4.0f)

                val spoken = svgAccessibilityLabel(svg)
                assertNotNull("$label: must carry a <title>", spoken)
                assertTrue("$label: spoken label too long", spoken!!.length <= 160)

                val viewBox = Regex("viewBox=\"0 0 ([0-9]+) ([0-9]+)\"").find(svg)
                assertNotNull("$label: missing viewBox", viewBox)
                val w = viewBox!!.groupValues[1].toInt()
                val h = viewBox.groupValues[2].toInt()
                assertTrue("$label: width $w outside 200..800", w in 200..800)
                assertTrue("$label: height $h outside 200..800", h in 200..800)
            }
        }
    }

    @Test
    fun prompt_examples_are_identical_across_tools() {
        val examples = assets.map { exampleFences(read(it)) }
        assertEquals(
            "all three prompts must embed the same number of examples",
            1,
            examples.map { it.size }.distinct().size,
        )
        assertEquals("the SVG examples must be identical in all three prompts", examples.first(), examples[1])
        assertEquals("the SVG examples must be identical in all three prompts", examples.first(), examples[2])
    }

    @Test
    fun every_example_respects_the_budgets_the_prompt_promises() {
        for (fence in exampleFences(read(assets.first()))) {
            val svg = exampleSvg(fence)
            assertTrue("example exceeds 14000 chars", svg.length <= 14_000)

            val drawn = Regex("<(rect|circle|ellipse|line|polyline|polygon|path|text|tspan|use)([ >/])")
                .findAll(svg).count()
            assertTrue("example exceeds 90 drawn elements ($drawn)", drawn <= 90)

            // The prompt forbids these, so the example must not model them either.
            for (banned in listOf("<script", "<style", "<image", "<foreignObject", "<!DOCTYPE", "<!ENTITY")) {
                assertTrue("example uses banned token $banned", !svg.contains(banned))
            }

            // http:// is allowed only inside the xmlns value.
            val withoutXmlns = svg.replace("xmlns=\"http://www.w3.org/2000/svg\"", "xmlns=SVGNS")
            assertTrue("example references an external URL", !withoutXmlns.contains("http"))

            // Every SVG must carry accessible title/desc within the stated limits.
            val title = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL).find(svg)
            assertNotNull("example must carry a <title>", title)
            assertTrue("example <title> exceeds 60 chars", title!!.groupValues[1].length <= 60)

            val desc = Regex("<desc>(.*?)</desc>", RegexOption.DOT_MATCHES_ALL).find(svg)
            assertNotNull("example must carry a <desc>", desc)
            assertTrue("example <desc> exceeds 160 chars", desc!!.groupValues[1].length <= 160)

            // Every label must be explicitly sans-serif so the renderer does not
            // fall back to a serif face that breaks the diagram's geometry.
            val texts = svg.split("<text ").size - 1
            val sans = svg.split("font-family=\"sans-serif\"").size - 1
            assertEquals("every <text> must set font-family", texts, sans)
        }
    }
}
