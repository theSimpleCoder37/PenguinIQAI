package com.penguiniq.ai.ui.markdown

/*
 * Phase 11 follow-up — LaTeX simplifier (pure Kotlin, zero dependencies).
 *
 * Problem: the model emits real LaTeX (`\times`, `\frac{}{}`, `a_{ij}`,
 * `\begin{bmatrix}...\end{bmatrix}`), but our renderer only hides the `$`
 * delimiters — raw commands reached the screen unreadably. Full typesetting
 * (RaTeX native bitmaps) costs MBs + alpha APIs and breaks text selection,
 * so this lossy-but-readable transform runs at render time instead:
 *
 *   m \times n            →  m × n
 *   a_{ij}                →  aᵢⱼ        (unicode sub/superscripts)
 *   i^{\text{th}}         →  iᵗʰ
 *   \frac{a+b}{c}         →  (a + b)/c
 *   \sqrt{x}              →  √(x)
 *   \begin{bmatrix}…\end  →  padded [ ] grid, one row per line
 *   \\ (outside grids)    →  line break        & (outside grids) → space
 *   \vdots \cdots \ddots  →  ⋮ ⋯ ⋱             \alpha → α, etc.
 *
 * Unknown `\command` degrades to its name (content is never eaten);
 * unmappable sub/superscript chars fall back to plain `_(…)` / `^(…)`.
 * Grouping braces `{}` left over after expansion are dropped.
 * Chemical notation never reaches here (plain pass-through upstream).
 */

private val COMMANDS = mapOf(
    "times" to "×", "cdot" to "·", "div" to "÷", "pm" to "±",
    "leq" to "≤", "geq" to "≥", "neq" to "≠", "approx" to "≈",
    "infty" to "∞", "to" to "→", "Rightarrow" to "⇒", "Leftarrow" to "⇐",
    "ldots" to "…", "cdots" to "⋯", "vdots" to "⋮", "ddots" to "⋱",
    "circ" to "∘", "alpha" to "α", "beta" to "β", "gamma" to "γ",
    "delta" to "δ", "theta" to "θ", "lambda" to "λ", "mu" to "μ",
    "pi" to "π", "sigma" to "σ", "phi" to "φ", "omega" to "ω",
    "Delta" to "Δ", "sum" to "Σ", "prod" to "Π", "int" to "∫",
    "ln" to "ln", "log" to "log", "sin" to "sin", "cos" to "cos",
    "tan" to "tan", "lim" to "lim",
)

private val SUPER = mapOf(
    '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
    '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
    '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
    'a' to 'ᵃ', 'b' to 'ᵇ', 'c' to 'ᶜ', 'd' to 'ᵈ', 'e' to 'ᵉ',
    'f' to 'ᶠ', 'g' to 'ᵍ', 'h' to 'ʰ', 'i' to 'ⁱ', 'j' to 'ʲ',
    'k' to 'ᵏ', 'l' to 'ˡ', 'm' to 'ᵐ', 'n' to 'ⁿ', 'o' to 'ᵒ',
    'p' to 'ᵖ', 'r' to 'ʳ', 's' to 'ˢ', 't' to 'ᵗ', 'u' to 'ᵘ',
    'v' to 'ᵛ', 'w' to 'ʷ', 'x' to 'ˣ', 'y' to 'ʸ', 'z' to 'ᶻ',
)

private val SUB = mapOf(
    '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
    '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
    '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
    'a' to 'ₐ', 'e' to 'ₑ', 'h' to 'ₕ', 'i' to 'ᵢ', 'j' to 'ⱼ',
    'k' to 'ₖ', 'l' to 'ₗ', 'm' to 'ₘ', 'n' to 'ₙ', 'o' to 'ₒ',
    'p' to 'ₚ', 'r' to 'ᵣ', 's' to 'ₛ', 't' to 'ₜ', 'u' to 'ᵤ',
    'v' to 'ᵥ', 'x' to 'ₓ',
)

private val MATRIX_ENVS = setOf(
    "bmatrix", "pmatrix", "vmatrix", "Vmatrix", "matrix", "smallmatrix",
)

/** Reads `{...}` starting at [at] (which points at `{`); returns content + index past `}`. */
private fun readBrace(s: String, at: Int): Pair<String, Int>? {
    if (at >= s.length || s[at] != '{') return null
    var depth = 0
    var i = at
    while (i < s.length) {
        when (s[i]) {
            '{' -> depth++
            '}' -> {
                depth--
                if (depth == 0) return s.substring(at + 1, i) to (i + 1)
            }
        }
        i++
    }
    return null // unbalanced → caller keeps text as-is
}

/** Simplifies one matrix environment starting at [at] (`\begin{...}`); null when not one. */
private fun readMatrix(s: String, at: Int, depth: Int): Pair<String, Int>? {
    if (!s.startsWith("\\begin{", at)) return null
    val nameEnd = s.indexOf('}', at + 7)
    if (nameEnd < 0) return null
    val env = s.substring(at + 7, nameEnd)
    val endTag = "\\end{$env}"
    val endAt = s.indexOf(endTag, nameEnd + 1)
    if (endAt < 0) return null
    val inner = s.substring(nameEnd + 1, endAt)
    val after = endAt + endTag.length
    if (env !in MATRIX_ENVS) {
        // Unknown environment: keep inner content readable, drop the tags.
        return simplifyLatex(inner, depth + 1) to after
    }
    val rows = inner.split(Regex("\\\\\\\\")).map { row ->
        row.split('&').map { simplifyLatex(it.trim(), depth + 1) }
    }.filter { row -> row.any { it.isNotEmpty() } }
    if (rows.isEmpty()) return "" to after
    val cols = rows.maxOf { it.size }
    val widths = IntArray(cols) { c -> rows.maxOf { it.getOrElse(c) { "" }.length } }
    val grid = rows.joinToString("\n") { row ->
        "[ " + row.mapIndexed { c, cell -> cell.padEnd(widths[c]) }
            .joinToString("  ").trimEnd() + " ]"
    }
    return grid to after
}

private fun parenIfNeeded(s: String): String =
    if (s.length <= 1 || (s.startsWith("(") && s.endsWith(")"))) s else "($s)"

fun simplifyLatex(latex: String, depth: Int = 0): String {
    if (depth > 4) return latex
    val out = StringBuilder()
    var i = 0
    while (i < latex.length) {
        val c = latex[i]
        when {
            latex.startsWith("\\begin{", i) -> {
                val m = readMatrix(latex, i, depth)
                if (m != null) {
                    out.append(m.first)
                    i = m.second
                } else {
                    out.append(c)
                    i++
                }
            }
            c == '\\' && i + 1 < latex.length -> {
                val n = latex[i + 1]
                when {
                    n == '\\' -> {
                        // Row break outside grids: trim spaces around it so
                        // aligned equations snap to clean lines.
                        while (out.isNotEmpty() && out.last().isWhitespace() && out.last() != '\n') {
                            out.deleteCharAt(out.length - 1)
                        }
                        out.append('\n')
                        i += 2
                        while (i < latex.length && latex[i].isWhitespace() && latex[i] != '\n') i++
                    }
                    n in "{}%$&_$# " -> {
                        out.append(n) // escaped literal
                        i += 2
                    }
                    n.isLetter() || n == '_' -> {
                        var j = i + 1
                        while (j < latex.length && (latex[j].isLetter() || latex[j] == '_')) j++
                        val raw = latex.substring(i + 1, j)
                        val name = raw.trimEnd('_')
                        when (name) {
                            "frac", "dfrac", "tfrac" -> {
                                var k = j
                                while (k < latex.length && latex[k].isWhitespace()) k++
                                val num = readBrace(latex, k)
                                val den = if (num != null) {
                                    var k2 = num.second
                                    while (k2 < latex.length && latex[k2].isWhitespace()) k2++
                                    readBrace(latex, k2)
                                } else null
                                if (num != null && den != null) {
                                    val nSimpl = simplifyLatex(num.first, depth + 1)
                                    val dSimpl = simplifyLatex(den.first, depth + 1)
                                    val frac = if (nSimpl.length <= 1 && dSimpl.length <= 1) {
                                        "$nSimpl/$dSimpl"
                                    } else {
                                        "${parenIfNeeded(nSimpl)}/${parenIfNeeded(dSimpl)}"
                                    }
                                    out.append(frac)
                                    i = den.second
                                } else {
                                    out.append(name)
                                    i = j
                                }
                            }
                            "sqrt" -> {
                                var k = j
                                while (k < latex.length && latex[k].isWhitespace()) k++
                                // optional [n] root index
                                if (k < latex.length && latex[k] == '[') {
                                    val close = latex.indexOf(']', k)
                                    if (close >= 0) k = close + 1
                                }
                                val arg = readBrace(latex, k)
                                if (arg != null) {
                                    out.append("√(${simplifyLatex(arg.first, depth + 1)})")
                                    i = arg.second
                                } else {
                                    out.append("√")
                                    i = j
                                }
                            }
                            "text", "mathrm", "mathit", "textbf", "mathbf" -> {
                                var k = j
                                while (k < latex.length && latex[k].isWhitespace()) k++
                                val arg = readBrace(latex, k)
                                if (arg != null) {
                                    out.append(simplifyLatex(arg.first, depth + 1))
                                    i = arg.second
                                } else {
                                    out.append(name)
                                    i = j
                                }
                            }
                            else -> {
                                val mapped = COMMANDS[name]
                                if (mapped != null) {
                                    // Preserve one following space (word separator),
                                    // e.g. `\times n` → `× n`, not `×n`.
                                    out.append(mapped)
                                    i = j
                                } else {
                                    out.append(name) // unknown command → name only
                                    i = j
                                }
                            }
                        }
                    }
                    else -> {
                        out.append(n)
                        i += 2
                    }
                }
            }
            c == '^' -> {
                if (i + 1 < latex.length && latex[i + 1] == '{') {
                    val arg = readBrace(latex, i + 1)
                    if (arg != null) {
                        val inner = simplifyLatex(arg.first, depth + 1)
                        val mapped = inner.map { SUPER[it] }
                        out.append(if (mapped.all { it != null }) mapped.joinToString("") { it.toString() } else "^($inner)")
                        i = arg.second
                    } else {
                        out.append(c)
                        i++
                    }
                } else if (i + 1 < latex.length) {
                    val mapped = SUPER[latex[i + 1]]
                    if (mapped != null) {
                        out.append(mapped)
                        i += 2
                    } else {
                        out.append(c)
                        i++
                    }
                } else {
                    out.append(c)
                    i++
                }
            }
            c == '_' -> {
                if (i + 1 < latex.length && latex[i + 1] == '{') {
                    val arg = readBrace(latex, i + 1)
                    if (arg != null) {
                        val inner = simplifyLatex(arg.first, depth + 1)
                        val mapped = inner.map { SUB[it] }
                        out.append(if (mapped.all { it != null }) mapped.joinToString("") { it.toString() } else "_($inner)")
                        i = arg.second
                    } else {
                        out.append(c)
                        i++
                    }
                } else if (i + 1 < latex.length) {
                    val mapped = SUB[latex[i + 1]]
                    if (mapped != null) {
                        out.append(mapped)
                        i += 2
                    } else {
                        out.append(c)
                        i++
                    }
                } else {
                    out.append(c)
                    i++
                }
            }
            c == '&' -> {
                // Alignment tab outside grids: collapse to one space.
                if (out.isNotEmpty() && out.last() == ' ') out.deleteCharAt(out.length - 1)
                out.append(' ')
                i++
                while (i < latex.length && latex[i] == ' ') i++
            }
            c == '{' || c == '}' -> i++ // leftover grouping braces
            else -> {
                out.append(c)
                i++
            }
        }
    }
    return out.toString()
}
