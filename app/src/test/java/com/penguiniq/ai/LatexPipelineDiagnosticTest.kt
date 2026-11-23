package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.cleanMathLatex
import com.penguiniq.ai.ui.markdown.isRenderableLatex
import org.junit.Test

/**
 * Phase 16 — diagnostic (not a regression test).
 *
 * Prints every step of the pipeline for the exact formulas that render as
 * raw text on device (Q8-Q15 from the Limits chapter). Purpose: pinpoint
 * WHICH step fails — cleanMathLatex returning null, isRenderableLatex
 * returning false, or the parser producing errors — so the fix targets
 * the actual failure, not a guessed one.
 */
class LatexPipelineDiagnosticTest {

    private val cases = listOf(
        "single-lim, with brackets (Q8i)" to
            "\$\\displaystyle \\lim_{x\\to 3}\\left[\\frac{x(2x-3)-9}{x^2-4x+3}\\right]\$",
        "single-lim, wide exponent (Q8ii)" to
            "\$\\displaystyle \\lim_{x\\to 4}\\left[\\frac{(x^3-8x^2+16x)^9}{(x^2-x-12)^{18}}\\right]\$",
        "single-lim, two fractions (Q8iii)" to
            "\$\\displaystyle \\lim_{x\\to 1}\\left[\\frac{1}{x-1} + \\frac{2}{1-x^2}\\right]\$",
        "single-lim, exponential (Q15)" to
            "\$\\displaystyle \\lim_{x\\to 0}\\left[\\frac{5^x - 1}{\\sin x}\\right]\$",
        "lim WITHOUT brackets (control)" to
            "\$\\lim_{x\\to 3}\\frac{x(2x-3)-9}{x^2-4x+3}\$",
        "lim WITHOUT displaystyle (control)" to
            "\$\\lim_{x\\to 3}\\left[\\frac{x(2x-3)-9}{x^2-4x+3}\\right]\$",
        "cases (Q5) — should PASS" to
            "\$\$f(x) = \\begin{cases} 3x+1 & x<1 \\\\ 7x^2-3 & x\\ge 1 \\end{cases}\$\$",
    )

    @Test
    fun diagnose_pipeline_steps() {
        println("======== LATEX PIPELINE DIAGNOSTIC ========")
        for ((label, raw) in cases) {
            println()
            println("=== $label ===")
            println("  raw: $raw")

            val cleaned = cleanMathLatex(raw)
            println("  cleanMathLatex → $cleaned")
            if (cleaned == null) {
                println("  ⚠️ FAILED AT STEP 1: cleanMathLatex returned null")
                continue
            }

            val renderable = try {
                isRenderableLatex(cleaned)
            } catch (e: Exception) {
                println("  isRenderableLatex THREW: ${e::class.simpleName}: ${e.message}")
                false
            }
            println("  isRenderableLatex → $renderable")

            if (renderable) {
                val diag = try {
                    com.hrm.latex.parser.LatexParser().parseWithDiagnostics(cleaned)
                } catch (e: Exception) {
                    println("  parser THREW: ${e::class.simpleName}: ${e.message}")
                    null
                }
                if (diag != null) {
                    println("  parser errors: ${diag.errors}")
                    println("  parser warnings: ${diag.warnings}")
                }
            }
        }
        println()
        println("===========================================")
    }
}