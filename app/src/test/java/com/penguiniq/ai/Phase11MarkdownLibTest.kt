package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.collectInlineLatex
import com.penguiniq.ai.ui.markdown.hasEdgeSpaces
import com.penguiniq.ai.ui.markdown.isMathNode
import com.penguiniq.ai.ui.markdown.isRenderableLatex
import com.penguiniq.ai.ui.markdown.liftTallDisplayMath
import com.penguiniq.ai.ui.markdown.nodeHasMath
import com.penguiniq.ai.ui.markdown.stripMathDelims
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 11 (in-place pipeline) — JVM logic: math-node routing, delimiter
 * stripping, currency rule, collection, diagnostics gate. Rendering itself
 * is covered by the libraries + the USB device checklist.
 */
class Phase11MarkdownLibTest {

    private fun parse(content: String): org.intellij.markdown.ast.ASTNode =
        MarkdownParser(GFMFlavourDescriptor()).parse(MarkdownElementTypes.MARKDOWN_FILE, content)

    private fun firstParagraph(content: String): org.intellij.markdown.ast.ASTNode {
        var found: org.intellij.markdown.ast.ASTNode? = null
        fun walk(n: org.intellij.markdown.ast.ASTNode) {
            if (found == null && n.type == MarkdownElementTypes.PARAGRAPH) found = n
            else n.children.forEach(::walk)
        }
        walk(parse(content))
        return found ?: throw AssertionError("no paragraph in [$content]")
    }

    @Test
    fun routing_math_vs_plain() {
        assertTrue(nodeHasMath(firstParagraph("Evaluate \$x^2\$ now")))
        assertFalse(nodeHasMath(firstParagraph("plain text here")))
        assertFalse(nodeHasMath(firstParagraph("It costs \$5 today")))
    }

    @Test
    fun block_math_detected_as_math() {
        val root = parse("\$\$x^2\$\$")
        var saw = false
        fun walk(n: org.intellij.markdown.ast.ASTNode) {
            if (isMathNode(n)) saw = true
            n.children.forEach(::walk)
        }
        walk(root)
        assertTrue(saw)
    }

    @Test
    fun strip_shapes() {
        assertEquals("x^2", stripMathDelims("\$x^2\$"))
        assertEquals("x", stripMathDelims("\$\$x\$\$"))
        assertEquals("a\nb", stripMathDelims("\$\$a\nb\$\$"))
    }

    @Test
    fun currency_guard() {
        assertTrue(hasEdgeSpaces("5 and "))
        assertFalse(hasEdgeSpaces("K_P"))
    }

    @Test
    fun collect_lists_formulas_in_order() {
        val p = firstParagraph("If \$a\$ then \$b\$ ok")
        assertEquals(listOf("a", "b"), collectInlineLatex(p, "If \$a\$ then \$b\$ ok"))
    }

    @Test
    fun renderable_matrix_and_chemistry() {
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
        assertTrue(!isRenderableLatex("\\"))
        assertTrue(!isRenderableLatex(""))
        assertTrue(!isRenderableLatex("   "))
    }

    @Test
    fun lift_tall_single_line_display() {
        val src = "14. Prove X:\n    \$\$ \\text{A} = \\\\frac{1}{2} \$\$"
        assertEquals(
            "14. Prove X:\n\n    \$\$ \\text{A} = \\\\frac{1}{2} \$\$",
            liftTallDisplayMath(src),
        )
    }

    @Test
    fun lift_leaves_short_midtext_fences_tables_unclosed() {
        // Short whole-line span: inline is fine, untouched.
        assertEquals("\$\$x^2\$\$", liftTallDisplayMath("\$\$x^2\$\$"))
        // Mid-text span: untouched.
        assertEquals("cost is \$\$x\$\$ rupees", liftTallDisplayMath("cost is \$\$x\$\$ rupees"))
        // Fenced code: untouched.
        assertEquals("```\n\$\$x \\\\ y\$\$\n```", liftTallDisplayMath("```\n\$\$x \\\\ y\$\$\n```"))
        // Table row: untouched.
        assertEquals("| \$\$a \\\\ b\$\$ |", liftTallDisplayMath("| \$\$a \\\\ b\$\$ |"))
        // Unclosed tail: untouched (streaming-safe).
        assertEquals("see \$\$\\frac{a}{b}", liftTallDisplayMath("see \$\$\\frac{a}{b}"))
        // No math: identical.
        assertEquals("plain", liftTallDisplayMath("plain"))
    }
}
