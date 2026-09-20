package com.penguiniq.ai.ui.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Phase 11 — Inline/block render helpers (pure; composable reads theme and
 * builds MdTextStyle, unit tests pass explicit values).
 *
 * Copy contract: formatting markers (`**`, backticks, list dashes) are
 * dropped from the composed text (selection copies clean prose), EXCEPT
 * math delimiters, which render at 0.sp — visually hidden but present, so
 * long-press copy keeps valid `$...$` / `$$...$$` LaTeX.
 */

/** Explicit text styles for inline spans (theme-provided in production). */
data class MdTextStyle(
    val bold: SpanStyle = SpanStyle(fontWeight = FontWeight.Bold),
    val italic: SpanStyle = SpanStyle(fontStyle = FontStyle.Italic),
    val code: SpanStyle = SpanStyle(
        fontFamily = FontFamily.Monospace,
        background = Color(0xFFE8E8E8),
    ),
    val math: SpanStyle = SpanStyle(fontStyle = FontStyle.Italic),
    /** Zero-size delimiters: hidden visually, preserved for copy. */
    val hidden: SpanStyle = SpanStyle(fontSize = 0.sp),
    val refer: SpanStyle = SpanStyle(fontWeight = FontWeight.Bold),
)

fun List<Inline>.toAnnotatedString(styles: MdTextStyle = MdTextStyle()): AnnotatedString =
    buildAnnotatedString {
        fun walk(nodes: List<Inline>) {
            for (n in nodes) when (n) {
                is Inline.Text -> append(n.s)
                is Inline.Bold -> {
                    val start = length
                    walk(n.c)
                    addStyle(styles.bold, start, length)
                }
                is Inline.Italic -> {
                    val start = length
                    walk(n.c)
                    addStyle(styles.italic, start, length)
                }
                is Inline.Code -> {
                    pushStyle(styles.code)
                    append(n.s)
                    pop()
                }
                is Inline.Math -> {
                    // Phase 11 follow-up: render the SIMPLIFIED form (readable
                    // symbols/grids) while the raw `$` delimiters stay hidden
                    // but present, so selection still copies valid `$...$`.
                    val simplified = simplifyLatex(n.latex)
                    pushStyle(styles.hidden)
                    append("$")
                    pop()
                    val start = length
                    append(simplified)
                    addStyle(styles.math, start, length)
                    pushStyle(styles.hidden)
                    append("$")
                    pop()
                }
            }
        }
        walk(this@toAnnotatedString)
    }

/** Monospace-padded table text (headers + divider + rows). Copy keeps this layout. */
fun renderTableText(headers: List<String>, rows: List<List<String>>): String {
    val cols = headers.size
    if (cols == 0) return ""
    val widths = IntArray(cols) { c ->
        maxOf(
            headers.getOrElse(c) { "" }.length,
            rows.maxOfOrNull { it.getOrElse(c) { "" }.length } ?: 0,
        )
    }
    fun row(cells: List<String>): String =
        cells.mapIndexed { c, cell -> cell.padEnd(widths[c]) }.joinToString("  ")
    return buildString {
        append(row(headers))
        append('\n')
        append(widths.map { "─".repeat(maxOf(it, 1)) }.joinToString("  "))
        for (r in rows) {
            append('\n')
            append(row(r))
        }
    }
}
