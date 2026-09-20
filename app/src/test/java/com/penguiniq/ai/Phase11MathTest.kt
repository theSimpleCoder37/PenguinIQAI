package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.Inline
import com.penguiniq.ai.ui.markdown.parseMarkdown
import com.penguiniq.ai.ui.markdown.simplifyLatex
import com.penguiniq.ai.ui.markdown.toAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 11 follow-up — LaTeX simplifier: symbols, frac/sqrt, scripts,
 * matrix grids, pipeline integration. Real model output shapes pinned.
 */
class Phase11MathTest {

    @Test
    fun simple_formula_untouched() {
        assertEquals("F = ma", simplifyLatex("F = ma"))
    }

    @Test
    fun times_and_order() {
        assertEquals("m × n", simplifyLatex("m \\times n"))
        assertEquals("mn", simplifyLatex("mn"))
    }

    @Test
    fun subscripts() {
        assertEquals("aᵢⱼ", simplifyLatex("a_{ij}"))
        assertEquals("a₂₃", simplifyLatex("a_{23}"))
        assertEquals("x₂", simplifyLatex("x_2"))
    }

    @Test
    fun superscript_text() {
        assertEquals("iᵗʰ", simplifyLatex("i^{\\text{th}}"))
        assertEquals("x²", simplifyLatex("x^2"))
    }

    @Test
    fun frac_and_sqrt() {
        assertEquals("1/2", simplifyLatex("\\frac{1}{2}"))
        assertEquals("(a+b)/c", simplifyLatex("\\frac{a+b}{c}"))
        assertEquals("√(x)", simplifyLatex("\\sqrt{x}"))
    }

    @Test
    fun dots_and_greek() {
        assertEquals("⋯ ⋮ ⋱ …", simplifyLatex("\\cdots \\vdots \\ddots \\ldots"))
        assertEquals("α + β = π", simplifyLatex("\\alpha + \\beta = \\pi"))
    }

    @Test
    fun unknown_command_keeps_name() {
        assertEquals("foo", simplifyLatex("\\foo"))
    }

    @Test
    fun numeric_matrix_grid() {
        val out = simplifyLatex("\\begin{bmatrix} 2 & -3 & 9 \\\\ 1 & 0 & -7 \\end{bmatrix}")
        assertEquals("[ 2  -3  9 ]\n[ 1  0   -7 ]", out)
    }

    @Test
    fun general_matrix_grid() {
        val out = simplifyLatex(
            "A = [a_{ij}]_{m \\times n} = \\begin{bmatrix} " +
                "a_{11} & a_{12} & \\cdots & a_{1n} \\\\ " +
                "a_{21} & a_{22} & \\cdots & a_{2n} \\\\ " +
                "\\vdots & \\vdots & \\ddots & \\vdots \\\\ " +
                "a_{m1} & a_{m2} & \\cdots & a_{mn} " +
                "\\end{bmatrix}",
        )
        assertEquals(
            "A = [aᵢⱼ]_(m × n) = [ a₁₁  a₁₂  ⋯  a₁ₙ ]\n" +
                "[ a₂₁  a₂₂  ⋯  a₂ₙ ]\n" +
                "[ ⋮    ⋮    ⋱  ⋮ ]\n" +
                "[ aₘ₁  aₘ₂  ⋯  aₘₙ ]",
            out,
        )
    }

    @Test
    fun row_break_and_align_outside_grids() {
        assertEquals("a\nb", simplifyLatex("a \\\\ b"))
        assertEquals("a b", simplifyLatex("a & b"))
    }

    @Test
    fun pipeline_render_hides_commands() {
        val annotated = listOf(Inline.Math("m \\times n")).toAnnotatedString()
        assertEquals("\$m × n\$", annotated.text) // copy keeps delimiters + readable form
        assertTrue(annotated.text.contains("×"))
        assertTrue(!annotated.text.contains("times"))
    }

    @Test
    fun pipeline_matrix_block_parses() {
        val src = "\$\$A = \\begin{bmatrix} 2 & -3 \\\\ 1 & 0 \\end{bmatrix}\$\$"
        val blocks = parseMarkdown(src)
        assertEquals(1, blocks.size)
        assertTrue(blocks[0] is com.penguiniq.ai.ui.markdown.MdBlock.MathBlock)
    }
}
