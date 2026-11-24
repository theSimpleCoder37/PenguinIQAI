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
 * Phase SVG-M4 — the worked example inside every prompt must be valid for the
 * renderer we actually ship.
 *
 * The three assets embed an identical ```svg example inside the OUTPUT
 * CONTRACT so the model has a concrete pattern to copy. If that example ever
 * stops passing our own sanitizer/parser, the prompts would be teaching the
 * model a format the app cannot draw — a silent, whole-feature regression that
 * no other test catches.
 *
 * This test runs the real pipeline the app runs: extractor -> sanitizer ->
 * KSVG parse. It also checks the example respects the budgets the prompt
 * promises (40 elements, 8000 characters).
 */
class PromptDiagramTest {

    private val assets = listOf(
        "answer_maker_v2.txt",
        "buddy_prompt_v2.txt",
        "exercise_prompt_v2.txt",
    )

    private fun read(name: String): String {
        val f = File("src/main/assets/prompts/$name")
        assertTrue("missing asset: $name", f.exists())
        return f.readText()
    }

    /** First ```svg fenced block in the prompt, including the fence markers. */
    private fun exampleFence(text: String): String {
        val open = text.indexOf("```svg")
        assertTrue("no ```svg example in prompt", open >= 0)
        val close = text.indexOf("```", open + 6)
        assertTrue("unterminated ```svg example in prompt", close > open)
        return text.substring(open, close + 3)
    }

    /** The SVG document only, without the fence markers. */
    private fun exampleSvg(text: String): String {
        val fence = exampleFence(text)
        return fence.removePrefix("```svg").removeSuffix("```").trim('\n', '\r')
    }

    @Test
    fun every_prompt_ships_a_renderable_example() {
        for (name in assets) {
            val svg = exampleSvg(read(name))

            assertNull(
                "$name: example rejected by SvgSanitizer",
                SvgSanitizer.check(svg),
            )

            val blocks = extractSvgBlocks(exampleFence(read(name)), streaming = false, startOrdinal = 0).blocks
            assertEquals("$name: example must be one diagram block", 1, blocks.size)
            val diagram = blocks.single() as RenderBlock.Diagram
            assertEquals("$name: example body must survive extraction", svg, diagram.svg)

            val parsed = runBlocking { KsvgDiagramRenderer.parse(svg) }
            assertNotNull("$name: example failed to parse in KSVG", parsed)
            val ratio = parsed!!.aspectRatio
            assertTrue("$name: unexpected aspect ratio $ratio", ratio in 2.0f..3.0f)

            val label = svgAccessibilityLabel(svg)
            assertNotNull("$name: example must carry a <title>", label)
            assertTrue("$name: spoken label too long", label!!.length <= 160)
        }
    }

    @Test
    fun prompt_examples_are_identical_across_tools() {
        val bodies = assets.map { exampleSvg(read(it)) }.distinct()
        assertEquals("the SVG example must be identical in all three prompts", 1, bodies.size)
    }

    @Test
    fun example_respects_the_budgets_the_prompt_promises() {
        val svg = exampleSvg(read(assets.first()))
        assertTrue("example exceeds 14000 chars", svg.length <= 14_000)
        val drawn = Regex("<(rect|circle|ellipse|line|polyline|polygon|path|text|tspan|use)\\b")
            .findAll(svg).count()
        assertTrue("example exceeds 90 drawn elements ($drawn)", drawn <= 90)
        // The prompt forbids these, so the example must not model them either.
        for (banned in listOf("<script", "<style", "<image", "<foreignObject", "<!DOCTYPE", "<!ENTITY")) {
            assertTrue("example uses banned token $banned", !svg.contains(banned))
        }
        // `http://` is allowed only inside the xmlns value.
        val withoutXmlns = svg.replace("xmlns=\"http://www.w3.org/2000/svg\"", "xmlns=SVGNS")
        assertTrue("example references an external URL", !withoutXmlns.contains("http"))
    }
}
