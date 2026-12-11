package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.formatPiecewiseAsText
import org.junit.Assert.assertEquals
import org.junit.Test

class PiecewiseFormatTest {
    @Test
    fun formats_cases_correctly() {
        val input = "f(x) = \\begin{cases} 3x+1 & \\text{if } x < 1 \\\\ 7x^2-3 & \\text{if } x \\ge 1 \\end{cases}"
        val expected = """
            f(x) = {
              3x+1    (if x < 1)
              7x^2-3    (if x ≥ 1)
            }
        """.trimIndent()
        assertEquals(expected, formatPiecewiseAsText(input))
    }

    @Test
    fun formats_array_correctly() {
        val input = "g(x) = \\begin{array}{ll} 2x & \\text{if } x > 0 \\\\ -2x & \\text{if } x \\le 0 \\end{array}"
        val expected = """
            g(x) = {
              2x    (if x > 0)
              -2x    (if x ≤ 0)
            }
        """.trimIndent()
        assertEquals(expected, formatPiecewiseAsText(input))
    }
}