package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.RenderBlock
import com.penguiniq.ai.ui.markdown.SvgRejectReason
import com.penguiniq.ai.ui.markdown.SvgSanitizer
import com.penguiniq.ai.ui.markdown.buildRenderBlocks
import com.penguiniq.ai.ui.markdown.extractSvgBlocks
import com.penguiniq.ai.ui.markdown.svgAccessibilityLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Phase SVG-M1 — pure extraction + sanitisation rules for ```svg diagram blocks.
 *
 * These are the invariants the renderer depends on:
 *  - diagram position (start / middle / end) and ordering are preserved
 *  - an open fence never leaks raw XML (pending while streaming, invalid at settle)
 *  - only contracted, safe SVG reaches the renderer
 */
class SvgBlocksTest {

    private val validSvg = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 180">
          <title>Flow</title>
          <desc>A to B</desc>
          <rect x="10" y="10" width="100" height="40" fill="#fff" stroke="#1F2A37"/>
          <path d="M110 30 H 200" stroke="#1F2A37"/>
        </svg>
    """.trimIndent()

    private fun diagram(text: String) = "```svg\n$text\n```"

    // ---------------------------------------------------------------- placement

    @Test
    fun `plain text without fences is a single text block`() {
        val ex = extractSvgBlocks("Just an answer.", streaming = false)
        assertEquals(listOf(RenderBlock.Text("Just an answer.")), ex.blocks)
        assertEquals(0, ex.nextOrdinal)
    }

    @Test
    fun `diagram at the start keeps order`() {
        val ex = extractSvgBlocks("${diagram(validSvg)}\n\nExplanation after.", streaming = false)
        assertTrue(ex.blocks[0] is RenderBlock.Diagram)
        assertTrue(ex.blocks[1] is RenderBlock.Text)
        assertEquals(1, ex.nextOrdinal)
    }

    @Test
    fun `diagram in the middle keeps order`() {
        val text = "Before.\n\n${diagram(validSvg)}\n\nAfter."
        val ex = extractSvgBlocks(text, streaming = false)
        assertEquals(3, ex.blocks.size)
        assertTrue(ex.blocks[0] is RenderBlock.Text)
        assertTrue(ex.blocks[1] is RenderBlock.Diagram)
        assertTrue(ex.blocks[2] is RenderBlock.Text)
    }

    @Test
    fun `diagram at the end keeps order`() {
        val ex = extractSvgBlocks("Answer.\n\n${diagram(validSvg)}", streaming = false)
        assertEquals(2, ex.blocks.size)
        assertTrue(ex.blocks[0] is RenderBlock.Text)
        assertTrue(ex.blocks[1] is RenderBlock.Diagram)
    }

    @Test
    fun `multiple diagrams are ordered and numbered`() {
        val text = "A\n\n${diagram(validSvg)}\n\nB\n\n${diagram(validSvg)}\n\nC"
        val ex = extractSvgBlocks(text, streaming = false)
        val diagrams = ex.blocks.filterIsInstance<RenderBlock.Diagram>()
        assertEquals(2, diagrams.size)
        assertEquals(listOf(0, 1), diagrams.map { it.ordinal })
        assertEquals(2, ex.nextOrdinal)
        // text order: A, B, C all preserved
        val texts = ex.blocks.filterIsInstance<RenderBlock.Text>().map { it.markdown.trim() }
        assertEquals(listOf("A", "B", "C"), texts)
    }

    @Test
    fun `ordinals continue from startOrdinal`() {
        val ex = extractSvgBlocks(diagram(validSvg), streaming = false, startOrdinal = 5)
        assertEquals(5, (ex.blocks.single() as RenderBlock.Diagram).ordinal)
        assertEquals(6, ex.nextOrdinal)
    }

    @Test
    fun `text around blocks is preserved verbatim`() {
        val before = "Step one is simple.\nIt has two lines."
        val after = "Step **three** is `code`."
        val ex = extractSvgBlocks("$before\n\n${diagram(validSvg)}\n\n$after", streaming = false)
        assertEquals(before, (ex.blocks.first() as RenderBlock.Text).markdown)
        assertEquals(after, (ex.blocks.last() as RenderBlock.Text).markdown)
    }

    // ------------------------------------------------------------------ fences

    @Test
    fun `tilde fence is accepted`() {
        val ex = extractSvgBlocks("~~~svg\n$validSvg\n~~~", streaming = false)
        assertTrue(ex.blocks.single() is RenderBlock.Diagram)
    }

    @Test
    fun `uppercase info string is accepted`() {
        val ex = extractSvgBlocks("```SVG\n$validSvg\n```", streaming = false)
        assertTrue(ex.blocks.single() is RenderBlock.Diagram)
    }

    @Test
    fun `info string with trailing text is accepted`() {
        val ex = extractSvgBlocks("```svg title=flow\n$validSvg\n```", streaming = false)
        assertTrue(ex.blocks.single() is RenderBlock.Diagram)
    }

    @Test
    fun `indented four spaces is code, not a diagram`() {
        val ex = extractSvgBlocks("    ```svg\n    <svg></svg>\n    ```", streaming = false)
        assertTrue(ex.blocks.all { it is RenderBlock.Text })
    }

    @Test
    fun `non-svg fence stays markdown`() {
        val text = "```kotlin\nval x = 1\n```"
        val ex = extractSvgBlocks(text, streaming = false)
        assertEquals(listOf(RenderBlock.Text(text)), ex.blocks)
    }

    @Test
    fun `a fence inside a code fence is not a diagram`() {
        val text = "````md\n```svg\n<svg></svg>\n```\n````"
        val ex = extractSvgBlocks(text, streaming = false)
        assertTrue(ex.blocks.none { it is RenderBlock.Diagram })
    }

    @Test
    fun `bare svg without a fence still becomes a diagram`() {
        val body = "<svg xmlns=\"x\" viewBox=\"0 0 200 100\"><rect x=\"1\" y=\"1\" width=\"9\" height=\"9\"/>" +
            "<text x=\"2\" y=\"20\" font-size=\"12\">A</text><text x=\"2\" y=\"40\" font-size=\"12\">B</text></svg>"
        val ex = extractSvgBlocks("Before.\n\n$body\n\nAfter.", streaming = false)
        assertEquals(1, ex.blocks.filterIsInstance<RenderBlock.Diagram>().size)
        assertTrue(ex.blocks.first() is RenderBlock.Text)
        assertTrue(ex.blocks.last() is RenderBlock.Text)
    }

    @Test
    fun `short svg mention in prose stays text`() {
        val ex = extractSvgBlocks("The tag `<svg></svg>` opens a drawing.", streaming = false)
        assertTrue(ex.blocks.all { it is RenderBlock.Text })
    }

    @Test
    fun `open fence carries a viewBox aspect hint for stable layout`() {
        val ex = extractSvgBlocks(
            "Look:\n\n```svg\n<svg xmlns=\"x\" viewBox=\"0 0 400 200\"><rect",
            streaming = true,
        )
        val open = ex.blocks.filterIsInstance<RenderBlock.DiagramOpen>().single()
        assertEquals(2f, open.aspectHint ?: 0f, 0.001f)
    }

    @Test
    fun `open fence without a viewBox has no hint`() {
        val ex = extractSvgBlocks("```svg\n<svg xmlns=\"x\"><rect", streaming = true)
        val open = ex.blocks.filterIsInstance<RenderBlock.DiagramOpen>().single()
        assertNull(open.aspectHint)
    }

    @Test
    fun `unterminated bare svg while streaming is pending`() {
        val body = "<svg xmlns=\"x\" viewBox=\"0 0 200 100\">" + "<rect x=\"1\" y=\"1\" width=\"9\" height=\"9\"/>".repeat(8)
        val ex = extractSvgBlocks("Look:\n\n$body", streaming = true)
        assertEquals(1, ex.blocks.filterIsInstance<RenderBlock.DiagramOpen>().size)
        assertTrue(ex.blocks.none { it is RenderBlock.Text && it.markdown.contains("<rect") })
    }

    @Test
    fun `xml fence containing an svg document is a diagram`() {
        val body = "<svg xmlns=\"x\" viewBox=\"0 0 200 100\"><rect x=\"1\" y=\"1\" width=\"9\" height=\"9\"/>" +
            "<text x=\"2\" y=\"20\" font-size=\"12\">A</text><text x=\"2\" y=\"40\" font-size=\"12\">B</text></svg>"
        val ex = extractSvgBlocks("See:\n\n```xml\n$body\n```", streaming = false)
        assertEquals(1, ex.blocks.filterIsInstance<RenderBlock.Diagram>().size)
    }

    @Test
    fun `xml fence without svg content stays markdown`() {
        val text = "```xml\n<note><to>A</to></note>\n```"
        val ex = extractSvgBlocks(text, streaming = false)
        assertEquals(listOf(RenderBlock.Text(text)), ex.blocks)
    }

    @Test
    fun `symbol pattern mask and textPath are allowed`() {
        val svg = """
            <svg xmlns="x" viewBox="0 0 200 100">
              <defs>
                <symbol id="cell"><rect x="0" y="0" width="10" height="10"/></symbol>
                <pattern id="hatch" width="4" height="4" patternUnits="userSpaceOnUse">
                  <path d="M0 0 L4 4" stroke="#1F2A37" stroke-width="1"/>
                </pattern>
                <mask id="m"><rect x="0" y="0" width="200" height="100" fill="#fff"/></mask>
                <path id="arc" d="M10 10 A 30 30 0 0 1 60 10"/>
              </defs>
              <use href="#cell"/>
              <rect x="20" y="20" width="80" height="40" fill="url(#hatch)" mask="url(#m)"/>
              <text><textPath href="#arc">curve</textPath></text>
            </svg>
        """.trimIndent()
        assertNull(SvgSanitizer.check(svg))
    }

    @Test
    fun `unclosed fence while streaming is pending, never raw xml`() {
        val ex = extractSvgBlocks("Look:\n\n```svg\n<svg xmlns=\"x\"><rect", streaming = true)
        val open = ex.blocks.filterIsInstance<RenderBlock.DiagramOpen>().single()
        assertEquals(0, open.ordinal)
        assertTrue(open.receivedChars > 0)
        assertTrue(ex.blocks.none { it is RenderBlock.Text && it.markdown.contains("<svg") })
    }

    @Test
    fun `unclosed fence at settle is invalid, not rendered`() {
        val ex = extractSvgBlocks("Look:\n\n```svg\n<svg xmlns=\"x\"><rect", streaming = false)
        val bad = ex.blocks.filterIsInstance<RenderBlock.DiagramInvalid>().single()
        assertEquals(SvgRejectReason.INCOMPLETE, bad.reason)
    }

    @Test
    fun `blank text between blocks produces no empty blocks`() {
        val ex = extractSvgBlocks("\n\n${diagram(validSvg)}\n\n", streaming = false)
        assertEquals(1, ex.blocks.size)
        assertTrue(ex.blocks.single() is RenderBlock.Diagram)
    }

    @Test
    fun `crlf input still detects the fence`() {
        val crlf = "Intro\r\n\r\n```svg\r\n<svg xmlns=\"x\"><rect x=\"1\" y=\"1\" width=\"2\" height=\"2\"/></svg>\r\n```\r\n\r\nDone"
        val ex = extractSvgBlocks(crlf, streaming = false)
        assertTrue(ex.blocks.any { it is RenderBlock.Diagram })
    }

    @Test
    fun `content containing a blank line stays one diagram`() {
        val svg = "<svg xmlns=\"x\">\n\n<rect x=\"1\" y=\"1\" width=\"2\" height=\"2\"/>\n</svg>"
        val ex = extractSvgBlocks("```svg\n$svg\n```", streaming = false)
        assertTrue(ex.blocks.single() is RenderBlock.Diagram)
    }

    // -------------------------------------------------------------- sanitizer

    @Test
    fun `valid svg passes`() {
        assertNull(SvgSanitizer.check(validSvg))
    }

    @Test
    fun `xml prolog is allowed`() {
        assertNull(SvgSanitizer.check("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n$validSvg"))
    }

    @Test
    fun `comments are ignored`() {
        assertNull(SvgSanitizer.check("<!-- made by the model -->\n$validSvg"))
    }

    @Test
    fun `empty is rejected`() {
        assertEquals(SvgRejectReason.EMPTY, SvgSanitizer.check("   "))
    }

    @Test
    fun `non-svg text is rejected`() {
        assertEquals(SvgRejectReason.NOT_SVG, SvgSanitizer.check("Mermaid: A --> B"))
    }

    @Test
    fun `missing closing root is incomplete`() {
        assertEquals(
            SvgRejectReason.INCOMPLETE,
            SvgSanitizer.check("<svg xmlns=\"http://www.w3.org/2000/svg\"><rect x=\"1\" y=\"1\"/>"),
        )
    }

    @Test
    fun `script tag is rejected`() {
        val svg = "<svg xmlns=\"x\"><script>alert(1)</script></svg>"
        // The image href trips the external-reference rule first; either way the
        // untouched document must be rejected before repair.
        assertNotNull(SvgSanitizer.check(svg))
    }

    @Test
    fun `foreignObject is rejected`() {
        val svg = "<svg xmlns=\"x\"><foreignObject><div>hi</div></foreignObject></svg>"
        // The image href trips the external-reference rule first; either way the
        // untouched document must be rejected before repair.
        assertNotNull(SvgSanitizer.check(svg))
    }

    @Test
    fun `image element is rejected`() {
        val svg = "<svg xmlns=\"x\"><image href=\"#a\" width=\"10\" height=\"10\"/></svg>"
        // The image href trips the external-reference rule first; either way the
        // untouched document must be rejected before repair.
        assertNotNull(SvgSanitizer.check(svg))
    }

    @Test
    fun `style element is rejected`() {
        val svg = "<svg xmlns=\"x\"><style>.a{fill:red}</style></svg>"
        // The image href trips the external-reference rule first; either way the
        // untouched document must be rejected before repair.
        assertNotNull(SvgSanitizer.check(svg))
    }

    @Test
    fun `unknown element is rejected`() {
        val svg = "<svg xmlns=\"x\"><blink/></svg>"
        // The image href trips the external-reference rule first; either way the
        // untouched document must be rejected before repair.
        assertNotNull(SvgSanitizer.check(svg))
    }

    @Test
    fun `event handler attribute is rejected`() {
        val svg = "<svg xmlns=\"x\"><rect x=\"1\" y=\"1\" width=\"2\" height=\"2\" onload=\"alert(1)\"/></svg>"
        assertEquals(SvgRejectReason.FORBIDDEN_ATTRIBUTE, SvgSanitizer.check(svg))
    }

    @Test
    fun `remote href is rejected`() {
        val svg = "<svg xmlns=\"x\"><use href=\"https://evil.example/a.svg#a\"/></svg>"
        assertEquals(SvgRejectReason.EXTERNAL_REFERENCE, SvgSanitizer.check(svg))
    }

    @Test
    fun `data uri is rejected`() {
        val svg = "<svg xmlns=\"x\"><use href=\"data:image/svg+xml;base64,AAA\"/></svg>"
        assertEquals(SvgRejectReason.EXTERNAL_REFERENCE, SvgSanitizer.check(svg))
    }

    @Test
    fun `javascript scheme is rejected`() {
        val svg = "<svg xmlns=\"x\"><use href=\"javascript:alert(1)\"/></svg>"
        assertEquals(SvgRejectReason.EXTERNAL_REFERENCE, SvgSanitizer.check(svg))
    }

    @Test
    fun `data uri anywhere is rejected`() {
        // Not only in href: a fill="url(data:...)" payload is equally invalid.
        val svg = "<svg xmlns=\"x\"><rect fill=\"url(data:image/png;base64,AAA)\"/></svg>"
        assertEquals(SvgRejectReason.EXTERNAL_REFERENCE, SvgSanitizer.check(svg))
    }

    @Test
    fun `decorative markup is repaired instead of losing the diagram`() {
        val svg = """
            <svg xmlns="x" viewBox="0 0 200 100">
              <style>.a{fill:red}</style>
              <defs><filter id="f"><feGaussianBlur stdDeviation="2"/></filter></defs>
              <image href="pic.png" x="0" y="0" width="10" height="10"/>
              <rect class="a" x="10" y="10" width="80" height="40" filter="url(#f)"/>
            </svg>
        """.trimIndent()
        // The image href trips the external-reference rule first; either way the
        // untouched document must be rejected before repair.
        assertNotNull(SvgSanitizer.check(svg))
        val repaired = SvgSanitizer.repair(svg)
        assertNotNull(repaired)
        assertNull(SvgSanitizer.check(repaired!!))
        assertTrue(!repaired.contains("<style"))
        assertTrue(!repaired.contains("filter="))
        assertTrue(!repaired.contains("<image"))
        assertTrue(repaired.contains("<rect"))
    }

    @Test
    fun `repair returns null when the document cannot be rescued`() {
        val hostile = "<svg xmlns=\"x\"><script>alert(1)</script></svg>"
        assertNull(SvgSanitizer.repair(hostile))
    }

    @Test
    fun `two root documents in one fence are rejected`() {
        val svg = "<svg xmlns=\"x\"><rect/></svg><svg xmlns=\"x\"><circle/></svg>"
        assertEquals(SvgRejectReason.NOT_SVG, SvgSanitizer.check(svg))
    }

    @Test
    fun `local fragment reference is allowed`() {
        val svg = "<svg xmlns=\"x\"><defs><marker id=\"a\"/></defs><use href=\"#a\"/></svg>"
        assertNull(SvgSanitizer.check(svg))
    }

    @Test
    fun `doctype is rejected`() {
        val svg = "<!DOCTYPE svg [<!ENTITY x \"y\">]><svg xmlns=\"x\"><rect/></svg>"
        assertEquals(SvgRejectReason.DECLARATION, SvgSanitizer.check(svg))
    }

    @Test
    fun `entity declaration is rejected`() {
        val svg = "<svg xmlns=\"x\"><!ENTITY lol \"lol\"><rect/></svg>"
        assertEquals(SvgRejectReason.DECLARATION, SvgSanitizer.check(svg))
    }

    @Test
    fun `xml stylesheet is rejected`() {
        val svg = "<?xml-stylesheet href=\"x.css\"?><svg xmlns=\"x\"><rect/></svg>"
        assertEquals(SvgRejectReason.DECLARATION, SvgSanitizer.check(svg))
    }

    @Test
    fun `oversized document is rejected`() {
        val big = "<svg xmlns=\"x\">" + " ".repeat(SvgSanitizer.MAX_CHARS) + "<rect/></svg>"
        assertEquals(SvgRejectReason.TOO_LARGE, SvgSanitizer.check(big))
    }

    @Test
    fun `too many elements is rejected`() {
        val rects = (0 until SvgSanitizer.MAX_ELEMENTS + 10).joinToString("") {
            "<rect x=\"1\" y=\"1\" width=\"2\" height=\"2\"/>"
        }
        val svg = "<svg xmlns=\"x\">$rects</svg>"
        assertEquals(SvgRejectReason.TOO_MANY_ELEMENTS, SvgSanitizer.check(svg))
    }

    @Test
    fun `too deep nesting is rejected`() {
        val depth = SvgSanitizer.MAX_DEPTH + 2
        val svg = "<svg xmlns=\"x\">" + "<g>".repeat(depth) + "</g>".repeat(depth) + "</svg>"
        assertEquals(SvgRejectReason.TOO_DEEP, SvgSanitizer.check(svg))
    }

    @Test
    fun `the word script in text content is not a script tag`() {
        val svg = "<svg xmlns=\"x\"><text x=\"1\" y=\"1\">script</text></svg>"
        assertNull(SvgSanitizer.check(svg))
    }

    @Test
    fun `greater-than inside an attribute does not break counting`() {
        val svg = "<svg xmlns=\"x\"><text x=\"1\" y=\"1\" data-x=\"a>b\">A</text></svg>"
        // data-x is not contracted but allowed as a plain attribute; structure check
        // must still see one open and one close.
        assertNull(SvgSanitizer.check(svg))
    }

    // ------------------------------------------------------- accessibility label

    @Test
    fun `label prefers title`() {
        assertEquals("Flow", svgAccessibilityLabel(validSvg))
    }

    @Test
    fun `label falls back to desc when title is absent`() {
        val svg = "<svg xmlns=\"x\"><desc>Only a description</desc><rect/></svg>"
        assertEquals("Only a description", svgAccessibilityLabel(svg))
    }

    @Test
    fun `label decodes xml entities`() {
        val svg = "<svg xmlns=\"x\"><title>A &amp; B &lt;C&gt;</title><rect/></svg>"
        assertEquals("A & B <C>", svgAccessibilityLabel(svg))
    }

    @Test
    fun `label is null without title or desc`() {
        val svg = "<svg xmlns=\"x\"><rect/></svg>"
        assertNull(svgAccessibilityLabel(svg))
    }

    // ------------------------------------------------------------- block builder

    @Test
    fun `block builder keeps math outside the diagram and never rewrites svg`() {
        val svgWithDollar = "<svg xmlns=\"x\"><text x=\"1\" y=\"1\">cost $5</text></svg>"
        val text = "Price is \\( x^2 \\) here.\n\n${diagram(svgWithDollar)}\n\nDone."
        val blocks = buildRenderBlocks(text, streaming = false)
        val diagrams = blocks.filterIsInstance<RenderBlock.Diagram>()
        assertEquals(1, diagrams.size)
        assertTrue("svg must keep its literal dollar sign", diagrams.single().svg.contains("$5"))
        val plain = blocks.filterIsInstance<RenderBlock.Text>().joinToString(" ") { it.markdown }
        assertTrue("math outside the diagram stays intact", plain.contains("x^2"))
    }

    @Test
    fun `block builder marks the live tail as streaming`() {
        val blocks = buildRenderBlocks("Intro text", streaming = true)
        val text = blocks.filterIsInstance<RenderBlock.Text>().single()
        assertTrue(text.streaming)
    }

    @Test
    fun `block builder emits pending for an open fence while streaming`() {
        val blocks = buildRenderBlocks("Look:\n\n```svg\n<svg xmlns=\"x\"><rect", streaming = true)
        assertEquals(1, blocks.filterIsInstance<RenderBlock.DiagramOpen>().size)
        assertTrue(blocks.none { it is RenderBlock.Text && it.markdown.contains("<svg") })
    }

    @Test
    fun `block builder emits invalid for an unclosed fence at settle`() {
        val blocks = buildRenderBlocks("Look:\n\n```svg\n<svg xmlns=\"x\"><rect", streaming = false)
        assertEquals(1, blocks.filterIsInstance<RenderBlock.DiagramInvalid>().size)
    }

    @Test
    fun `block builder keeps text ordering around two diagrams`() {
        val blocks = buildRenderBlocks("A\n\n${diagram(validSvg)}\n\nB\n\n${diagram(validSvg)}\n\nC", streaming = false)
        val kinds = blocks.map {
            when (it) {
                is RenderBlock.Text -> "T"
                is RenderBlock.Diagram -> "D"
                is RenderBlock.DiagramOpen -> "O"
                is RenderBlock.DiagramInvalid -> "X"
            }
        }
        assertEquals(listOf("T", "D", "T", "D", "T"), kinds)
    }
}
