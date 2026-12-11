package com.penguiniq.ai

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import com.mikepenz.markdown.annotator.DefaultAnnotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.model.markdownAnnotator
import com.penguiniq.ai.ui.markdown.collectInlineLatex
import com.penguiniq.ai.ui.markdown.cleanMathLatex
import com.penguiniq.ai.ui.markdown.hasEdgeSpaces
import com.penguiniq.ai.ui.markdown.isMathNode
import com.penguiniq.ai.ui.markdown.stripMathDelims
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Inline-math gap-proofing: the GFM parser owns math boundaries
 * (INLINE_MATH nodes — plain mikepenz rendering drops them silently, which
 * was the reported bug). Node collection, delimiter stripping, the
 * currency rule, and end-to-end annotator emission (placeholder vs raw).
 * Nothing may ever render as an empty gap.
 */
class Phase11InlineGapTest {

    private fun parse(content: String): org.intellij.markdown.ast.ASTNode =
        MarkdownParser(GFMFlavourDescriptor()).parse(MarkdownElementTypes.MARKDOWN_FILE, content)

    private fun paragraphNode(content: String): org.intellij.markdown.ast.ASTNode =
        parse(content).children.first { it.type == MarkdownElementTypes.PARAGRAPH }

    @Test
    fun parser_marks_inline_math_nodes() {
        val para = paragraphNode("Evaluate \$x^2\$ now")
        val maths = para.children.filter(::isMathNode)
        assertEquals(1, maths.size)
        assertEquals(GFMElementTypes.INLINE_MATH, maths[0].type)
    }

    @Test
    fun collectInlineLatex_lists_formulas() {
        val got = collectInlineLatex(paragraphNode("If \$a\$ then \$b\$ ok"), "If \$a\$ then \$b\$ ok")
        assertEquals(listOf("a", "b"), got)
    }

    @Test
    fun collectInlineLatex_empty_when_none() {
        assertTrue(collectInlineLatex(paragraphNode("plain text"), "plain text").isEmpty())
    }

    @Test
    fun stripMathDelims_shapes() {
        assertEquals("x^2", stripMathDelims("\$x^2\$"))
        assertEquals("x", stripMathDelims("\$\$x\$\$"))
        assertNull(stripMathDelims("\$\$"))
        assertEquals("x", stripMathDelims("x")) // no delimiters: passthrough (callers only send math nodes)
        assertEquals("\$", stripMathDelims("\$")) // degenerate: stays visible via raw fallback
    }

    @Test
    fun currency_rule_edge_spaces() {
        assertTrue(hasEdgeSpaces("5 and "))
        assertTrue(hasEdgeSpaces(" x"))
        assertFalse(hasEdgeSpaces("x^2"))
        assertFalse(hasEdgeSpaces(""))
    }

    @Test
    fun cleanMathLatex_display_padding_vs_currency() {
        // Display padding trimmed (renders); single-$ edge spaces kept raw.
        assertEquals("\\text{A} + \\text{B}", cleanMathLatex("\$\$ \\text{A} + \\text{B} \$\$"))
        assertEquals("x^2", cleanMathLatex("\$x^2\$"))
        assertNull(cleanMathLatex("\$5 and \$10"))
        assertNull(cleanMathLatex("\$\$"))
        assertNull(cleanMathLatex(""))
    }

    private fun buildWithDecisions(
        content: String,
        measured: (String) -> Boolean,
    ): androidx.compose.ui.text.AnnotatedString {
        val node = paragraphNode(content)
        var counter = 0
        val settings = DefaultAnnotatorSettings(
            linkTextSpanStyle = TextLinkStyles(),
            codeSpanStyle = SpanStyle(),
            annotator = markdownAnnotator { fullText, child ->
                if (isMathNode(child)) {
                    val raw = fullText.substring(child.startOffset, child.endOffset)
                    val latex = stripMathDelims(raw)
                    if (latex != null && !hasEdgeSpaces(latex) && measured(latex)) {
                        appendInlineContent("math${counter++}", raw)
                    } else {
                        append(raw)
                    }
                    true
                } else {
                    false
                }
            },
        )
        return content.buildMarkdownAnnotatedString(node, TextStyle.Default, settings)
    }

    private fun inlineIds(annotated: androidx.compose.ui.text.AnnotatedString): List<String> =
        annotated.getStringAnnotations("androidx.compose.foundation.text.inlineContent", 0, annotated.text.length)
            .map { it.item }

    @Test
    fun annotator_emits_placeholder_for_measured() {
        val annotated = buildWithDecisions("Evaluate \$x^2\$ now") { true }
        assertEquals(listOf("math0"), inlineIds(annotated))
        assertEquals("Evaluate \$x^2\$ now", annotated.text)
    }

    @Test
    fun annotator_emits_raw_for_unmeasured() {
        val annotated = buildWithDecisions("Evaluate \$x^2\$ now") { false }
        // Raw source visible — never an empty gap (the reported bug).
        assertEquals("Evaluate \$x^2\$ now", annotated.text)
        assertTrue(inlineIds(annotated).isEmpty())
    }

    @Test
    fun annotator_mixed_measured_and_raw() {
        val annotated = buildWithDecisions("If \$a\$ then \$b\$ ok") { it == "b" }
        assertEquals(listOf("math0"), inlineIds(annotated))
        assertEquals("If \$a\$ then \$b\$ ok", annotated.text)
    }

    @Test
    fun annotator_currency_stays_literal() {
        val annotated = buildWithDecisions("It costs \$5 and \$10 today") { true }
        // Edge-spaced content is not math: literal text, no placeholders.
        assertTrue(inlineIds(annotated).isEmpty())
        assertTrue(annotated.text.contains("\$5 and \$10"))
    }

    @Test
    fun redox_gap_shape_covered() {
        // The exact reported shape: formulas vanished mid-sentence.
        val content = "formation of magnesium fluoride (\$MgF_2\$) from magnesium"
        val measured = buildWithDecisions(content) { true }
        assertEquals(listOf("math0"), inlineIds(measured))
        assertEquals("formation of magnesium fluoride (\$MgF_2\$) from magnesium", measured.text)
        val raw = buildWithDecisions(content) { false }
        assertEquals("formation of magnesium fluoride (\$MgF_2\$) from magnesium", raw.text)
    }

    @Test
    fun code_span_math_untouched() {
        // `$` inside backticks is a CODE_SPAN, not a math node.
        val para = paragraphNode("code `\$a\$` and \$b\$")
        val maths = mutableListOf<String>()
        fun walk(n: org.intellij.markdown.ast.ASTNode) {
            if (isMathNode(n)) maths.add("\$x\$")
            else n.children.forEach(::walk)
        }
        walk(para)
        assertEquals(1, maths.size)
        val got = collectInlineLatex(para, "code `\$a\$` and \$b\$")
        assertEquals(listOf("b"), got)
    }
}
