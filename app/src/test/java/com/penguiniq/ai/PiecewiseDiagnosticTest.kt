package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.formatPiecewiseAsText
import org.junit.Test

/**
 * Diagnostic (not a regression test). Runs the exact raw Q13 text through
 * formatPiecewiseAsText and prints every intermediate step so we can see
 * exactly where it fails.
 */
class PiecewiseDiagnosticTest {

    private val q13 = "$$\nf(x) =\n\\begin{cases}\nx^2 + x + 1, & 2 \\leq x \\leq 3 \\\\\n2x + 1, & 3 < x \\leq 4\n\\end{cases}\n$$"

    @Test
    fun diagnose_q13() {
        println("\n=== Q13 RAW ===")
        println("'$q13'")
        println()
        println("has \\begin{cases}: ${q13.contains("\\begin{cases}")}")
        println("has \\end{cases}: ${q13.contains("\\end{cases}")}")
        println("has \\begin{array}: ${q13.contains("\\begin{array}")}")
        println()

        val result = formatPiecewiseAsText(q13)
        println("=== formatPiecewiseAsText RESULT ===")
        if (result == null) {
            println("NULL (this is the bug!)")
        } else {
            println("'$result'")
        }
    }

    @Test
    fun diagnose_q13_without_dollar() {
        val raw = "f(x) =\n\\begin{cases}\nx^2 + x + 1, & 2 \\leq x \\leq 3 \\\\\n2x + 1, & 3 < x \\leq 4\n\\end{cases}"
        println("\n=== Q13 RAW (no $$) ===")
        println("'$raw'")
        val result = formatPiecewiseAsText(raw)
        if (result == null) println("NULL") else println("'$result'")
    }
}