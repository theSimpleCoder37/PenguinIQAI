package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.MathParagraphRun
import com.penguiniq.ai.ui.markdown.cleanMathLatex
import com.penguiniq.ai.ui.markdown.isRenderableLatex
import com.penguiniq.ai.ui.markdown.splitMathParagraphRuns
import com.penguiniq.ai.ui.markdown.standaloneDisplayMathNode
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression pins for the reported `$$...$$` blank-space bug.
 *
 * GFM nests display math inside the enclosing paragraph (very common inside
 * list items). The old inline path measured the block but had no drawing
 * primitive, leaving an empty gap. The fix splits direct BLOCK_MATH children
 * out and renders them with DisplayMathBlock, preserving document order.
 */
class BlockMathParagraphTest {

    private val answer = """
**Question:** What causes rotation, or why does rotation exist in a body?

**Answer:**

1. **Definition:** Torque is the turning effect of a force acting on a body. It is given by the vector product of the position vector (${'$'}\vec{r}${'$'}) and the applied force (${'$'}\vec{F}${'$'}):
${'$'}${'$'}
\vec{\tau} = \vec{r} \times \vec{F}
${'$'}${'$'}

2. **Magnitude of Torque:**
${'$'}${'$'}
\tau = r F \sin \theta
${'$'}${'$'}
where ${'$'}r${'$'} is the distance from the axis of rotation.
    """.trimIndent()

    private fun paragraphs(root: ASTNode): List<ASTNode> {
        val out = mutableListOf<ASTNode>()
        fun walk(n: ASTNode) {
            if (n.type == MarkdownElementTypes.PARAGRAPH) out.add(n)
            n.children.forEach(::walk)
        }
        walk(root)
        return out
    }

    @Test
    fun block_math_inside_list_item_is_split_in_document_order() {
        val root = MarkdownParser(GFMFlavourDescriptor())
            .parse(MarkdownElementTypes.MARKDOWN_FILE, answer)
        val paras = paragraphs(root)

        // First torque formula follows the "Definition:" text in the same
        // paragraph, so it is NOT a standalone display node.
        val first = paras.first { p ->
            answer.substring(p.startOffset, p.endOffset).contains("\\vec{\\tau} =")
        }
        assertNull(standaloneDisplayMathNode(first, answer))
        val firstRuns = splitMathParagraphRuns(first)
        assertTrue(firstRuns.first() is MathParagraphRun.Inline)
        assertTrue(firstRuns.last() is MathParagraphRun.Block)
        val firstBlock = firstRuns.filterIsInstance<MathParagraphRun.Block>().single()
        val firstRaw = answer.substring(firstBlock.node.startOffset, firstBlock.node.endOffset)
        assertEquals("\\vec{\\tau} = \\vec{r} \\times \\vec{F}", cleanMathLatex(firstRaw))
        assertTrue(isRenderableLatex(cleanMathLatex(firstRaw)!!))

        // Second formula sits between the heading and the "where..." prose:
        // Inline, Block, Inline. A text-then-block collapse would lose order.
        val second = paras.first { p ->
            answer.substring(p.startOffset, p.endOffset).contains("\\tau = r F")
        }
        assertNull(standaloneDisplayMathNode(second, answer))
        val secondRuns = splitMathParagraphRuns(second)
        assertEquals(3, secondRuns.size)
        assertTrue(secondRuns[0] is MathParagraphRun.Inline)
        assertTrue(secondRuns[1] is MathParagraphRun.Block)
        assertTrue(secondRuns[2] is MathParagraphRun.Inline)
        val secondBlock = secondRuns[1] as MathParagraphRun.Block
        val secondRaw = answer.substring(
            secondBlock.node.startOffset,
            secondBlock.node.endOffset,
        )
        assertEquals("\\tau = r F \\sin \\theta", cleanMathLatex(secondRaw))
    }

    @Test
    fun standalone_display_block_still_uses_the_existing_route() {
        val content = "Before.\n\n$$\n\\vec{\\tau} = \\vec{r} \\times \\vec{F}\n$$\n\nAfter."
        val root = MarkdownParser(GFMFlavourDescriptor())
            .parse(MarkdownElementTypes.MARKDOWN_FILE, content)
        val blockParagraph = paragraphs(root).first { p ->
            content.substring(p.startOffset, p.endOffset).contains("\\vec{\\tau}")
        }
        val node = standaloneDisplayMathNode(blockParagraph, content)
        assertTrue("standalone block must keep the DisplayMathBlock route", node != null)
        assertEquals(
            "\\vec{\\tau} = \\vec{r} \\times \\vec{F}",
            cleanMathLatex(content.substring(node!!.startOffset, node.endOffset)),
        )
    }
}
