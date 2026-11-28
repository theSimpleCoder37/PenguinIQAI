package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.MAX_ACTIVE_HEAVY_TAIL_CHARS
import com.penguiniq.ai.ui.markdown.RenderBlock
import com.penguiniq.ai.ui.markdown.STREAM_CARET
import com.penguiniq.ai.ui.markdown.StreamingRenderCache
import com.penguiniq.ai.ui.markdown.buildRenderBlocks
import com.penguiniq.ai.ui.markdown.renderBlockKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingRenderCacheTest {

    private val fence = "\u0060".repeat(3)

    private val validSvg = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 180">
          <title>Flow</title>
          <rect x="10" y="10" width="100" height="40" fill="#fff" stroke="#1F2A37"/>
        </svg>
    """.trimIndent()

    private fun fixture(): String = buildString {
        appendLine("# Motion")
        appendLine()
        appendLine("Speed is \$v = \\frac{d}{t}\$ when the body moves.")
        appendLine()
        appendLine(fence + "kotlin")
        appendLine("val speed = distance / time")
        appendLine(fence)
        appendLine()
        appendLine("| Quantity | Unit |")
        appendLine("|---|---|")
        appendLine("| speed | m/s |")
        appendLine()
        appendLine(fence + "svg")
        appendLine(validSvg)
        appendLine(fence)
        appendLine()
        appendLine("Final paragraph about uniform motion.")
    }

    @Test
    fun appendPrefixBlocksMatchFullDocumentBuilder() {
        val doc = fixture()
        for (end in 1..doc.length) {
            val text = doc.substring(0, end)
            val expected = buildRenderBlocks(text, streaming = true)
            val actual = StreamingRenderCache().blocks(text, streaming = true)
            assertEquals("prefix length=$end", expected, actual)
        }
    }

    @Test
    fun incrementalAppendReachesFullDocument() {
        val doc = fixture()
        val cache = StreamingRenderCache()
        for (end in 1..doc.length) {
            cache.blocks(doc.substring(0, end), streaming = true)
        }
        assertEquals(buildRenderBlocks(doc, streaming = true), cache.blocks(doc, streaming = true))
    }

    @Test
    fun caretMovementDoesNotInvalidateSettledBlocks() {
        val cache = StreamingRenderCache()
        val first = cache.blocks("First paragraph.\n\nSecond paragraph$STREAM_CARET", true)
        val settled = first.first()
        val second = cache.blocks("First paragraph.\n\nSecond paragraph grows$STREAM_CARET", true)
        assertSame(settled, second.first())
        assertTrue((second.last() as RenderBlock.Text).markdown.endsWith(STREAM_CARET))
    }

    @Test
    fun nonAppendReplacementReseedsSafely() {
        val cache = StreamingRenderCache()
        cache.blocks("One.\n\nTwo$STREAM_CARET", true)
        val replaced = cache.blocks("Completely different answer$STREAM_CARET", true)
        assertEquals(buildRenderBlocks("Completely different answer$STREAM_CARET", true), replaced)
    }

    @Test
    fun oversizedOpenFenceDegradesWithoutDroppingText() {
        val text = fence + "kotlin\n" + "x".repeat(MAX_ACTIVE_HEAVY_TAIL_CHARS + 100)
        val blocks = StreamingRenderCache().blocks(text, true)
        assertEquals(1, blocks.size)
        val block = blocks.single() as RenderBlock.Text
        assertTrue(block.plain)
        assertTrue(block.monospace)
        assertEquals(text, block.markdown)
    }

    @Test
    fun oversizedOpenSvgNeverExposesRawXml() {
        val text = fence + "svg\n<svg xmlns=\"http://www.w3.org/2000/svg\">\n" +
            "<rect x=\"0\" y=\"0\" width=\"10\" height=\"10\"/>\n".repeat(400)
        val blocks = StreamingRenderCache().blocks(text, true)
        assertTrue(blocks.none { it is RenderBlock.Text && "<svg" in it.markdown })
        assertTrue(blocks.any { it is RenderBlock.DiagramOpen })
    }

    @Test
    fun oversizedOpenTableDegradesToMonospace() {
        val text = "| A | B |\n|---|---|\n" + "| x | y |\n".repeat(900)
        val block = StreamingRenderCache().blocks(text, true).single() as RenderBlock.Text
        assertTrue("block=$block", block.plain)
        assertTrue("block=$block", block.monospace)
        assertEquals(text, block.markdown)
    }

    @Test
    fun oversizedOpenDisplayMathFallsBackThenClosesRich() {
        val open = "$$\\frac{a}{b} " + "x ".repeat(3_200)
        val plain = StreamingRenderCache().blocks(open, true).single() as RenderBlock.Text
        assertTrue(plain.plain)
        assertFalse(plain.monospace)

        val closed = StreamingRenderCache().blocks(open + "$$", true).single() as RenderBlock.Text
        assertFalse(closed.plain)
    }

    @Test
    fun runawayProseUsesBodyFontAndKeepsAllText() {
        val text = "word ".repeat(3_500)
        val block = StreamingRenderCache().blocks(text, true).single() as RenderBlock.Text
        assertTrue(block.plain)
        assertFalse(block.monospace)
        assertEquals(text, block.markdown)
    }

    @Test
    fun liveTailKeyIsStableAcrossGrowth() {
        val first = renderBlockKeys(listOf(RenderBlock.Text("A", streaming = true)))
        val second = renderBlockKeys(listOf(RenderBlock.Text("A grows", streaming = true)))
        assertEquals(first, second)
    }

    @Test
    fun stableKeysKeepDiagramIdentityWhenTextIsInsertedAbove() {
        val before = listOf(RenderBlock.Text("Intro"), RenderBlock.Diagram(validSvg, 1))
        val after = listOf(
            RenderBlock.Text("Intro"),
            RenderBlock.Text("More"),
            RenderBlock.Diagram(validSvg, 1),
        )
        val beforeKeys = renderBlockKeys(before)
        val afterKeys = renderBlockKeys(after)
        assertEquals(beforeKeys.last(), afterKeys.last())
        assertEquals(afterKeys.size, afterKeys.toSet().size)
    }

    @Test
    fun duplicateSettledTextStillGetsUniqueKeys() {
        val keys = renderBlockKeys(
            listOf(RenderBlock.Text("Same"), RenderBlock.Text("Same"), RenderBlock.Text("Same")),
        )
        assertEquals(3, keys.toSet().size)
        assertNotEquals(keys[0], keys[1])
    }
}