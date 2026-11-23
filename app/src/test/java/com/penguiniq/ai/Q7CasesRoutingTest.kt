package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.collectInlineLatex
import com.penguiniq.ai.ui.markdown.nodeHasMath
import com.penguiniq.ai.ui.markdown.standaloneDisplayMathNode
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.Test

/**
 * Phase 19 diagnostic for Q7 cases-block blank space.
 *
 * The exact raw text from device shows: `function $$` (dollars at end of
 * line, not on own line). GFM may treat this differently than a standalone
 * `$$` block. This test dumps the AST and every routing decision so the
 * fix targets the actual path — not a guess.
 */
class Q7CasesRoutingTest {

    private val q7raw = "7. Find the left-hand limit and right-hand limit of the function \$\$\n" +
        "f(x) =\n" +
        "\\begin{cases}\n" +
        "3x + 1 & \\text{if } x < 1 \\\\\n" +
        "7x^2 - 3 & \\text{if } x \\geq 1\n" +
        "\\end{cases}\n" +
        "\$\$\n" +
        "at \$x = 1\$, and hence determine whether \$\\displaystyle \\lim_{x \\to 1}f(x)\$ exists."

    @Test
    fun diagnoseQ7() {
        println("\n=== Q7 RAW ===")
        println(q7raw)
        println()

        val root = MarkdownParser(GFMFlavourDescriptor())
            .parse(MarkdownElementTypes.MARKDOWN_FILE, q7raw)

        println("=== AST DUMP ===")
        dumpNode(root, q7raw, 0)

        println("\n=== PARAGRAPH ROUTING ===")
        val paras = mutableListOf<ASTNode>()
        fun collect(n: ASTNode) {
            if (n.type == MarkdownElementTypes.PARAGRAPH) paras.add(n)
            n.children.forEach(::collect)
        }
        collect(root)

        for ((i, para) in paras.withIndex()) {
            println("\nParagraph $i:")
            println("  slice: '${q7raw.substring(para.startOffset, para.endOffset).take(120)}'")
            val standalone = standaloneDisplayMathNode(para, q7raw)
            println("  standaloneDisplayMathNode: ${standalone?.let { "NODE type=${it.type}" } ?: "null"}")
            println("  nodeHasMath: ${nodeHasMath(para)}")
            val collected = collectInlineLatex(para, q7raw)
            println("  collectInlineLatex: ${collected.size} formulas")
            for ((j, latex) in collected.withIndex()) {
                println("    [$j] '${latex.take(100)}'")
                println("        has cases: ${latex.contains("\\begin{cases}")}")
                println("        has array: ${latex.contains("\\begin{array}")}")
                println("        Phase 17 -> RAW: ${latex.contains("\\begin{cases}") || latex.contains("\\begin{array}")}")
            }
        }
    }

    private fun dumpNode(n: ASTNode, text: String, depth: Int) {
        val indent = "  ".repeat(depth)
        val slice = try { text.substring(n.startOffset, n.endOffset) } catch (e: Exception) { "?" }
        println("${indent}${n.type} [${n.startOffset}-${n.endOffset}] '${slice.take(40).replace("\n", "\\n")}'")
        n.children.forEach { dumpNode(it, text, depth + 1) }
    }
}