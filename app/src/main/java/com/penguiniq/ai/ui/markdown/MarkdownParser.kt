package com.penguiniq.ai.ui.markdown

/*
 * Phase 11 — In-house Markdown parser (pure Kotlin, zero dependencies).
 *
 * Determinate subset only (see README table in the phase prompt): bold,
 * italic, inline/block code, `#`–`###` headings, numbered/bullet lists,
 * blockquotes, `---` rules, `$...$` / `$$...$$` math (styled fallback, NOT
 * real typesetting), simple GFM tables (monospace-padded text blocks), and
 * `[t](url)` kept literal. Everything else — and any ambiguous construct —
 * renders as plain text: the parser NEVER eats content.
 *
 * Two passes: line-based block scan, then inline spans inside non-code
 * regions (recursion capped). Streaming-safe by construction: every prefix
 * of a document parses without throwing; partial markers stay literal until
 * their closer arrives (final render snaps them into shape).
 *
 * Known limitations (documented, accepted):
 * - `$5 and $10` style currency pairs: rejected only when the paired
 *   content has a leading/trailing space; other pairings may italicize.
 *   Rare in our AI output (assets use dollars strictly for math).
 * - `_italic_`: single underscores need boundary guards; snake_case may
 *   still false-positive. Rare in HSC output.
 * - Tables render as padded monospace text, not grid layouts.
 * - Chemical notation (H2O etc.) has no markup in our assets and passes
 *   through untouched — never parsed as anything.
 */

const val MAX_MARKDOWN_CHARS = 50_000
private const val MAX_INLINE_DEPTH = 8

sealed interface Inline {
    data class Text(val s: String) : Inline
    data class Bold(val c: List<Inline>) : Inline
    data class Italic(val c: List<Inline>) : Inline
    data class Code(val s: String) : Inline
    data class Math(val latex: String) : Inline
}

sealed interface MdBlock {
    data class Paragraph(val inlines: List<Inline>, val isRefer: Boolean = false) : MdBlock
    data class Heading(val level: Int, val inlines: List<Inline>) : MdBlock
    data class Bullets(val items: List<List<Inline>>) : MdBlock
    data class Numbered(val numbers: List<String>, val items: List<List<Inline>>) : MdBlock
    data class CodeBlock(val code: String, val lang: String?) : MdBlock
    data class MathBlock(val latex: String) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data class Quote(val inlines: List<Inline>) : MdBlock
    data object Divider : MdBlock
}

/** Flattened plain text of inline nodes (markers dropped). */
fun List<Inline>.plainText(): String = buildString {
    fun walk(nodes: List<Inline>) {
        for (n in nodes) when (n) {
            is Inline.Text -> append(n.s)
            is Inline.Bold -> walk(n.c)
            is Inline.Italic -> walk(n.c)
            is Inline.Code -> append(n.s)
            is Inline.Math -> append(n.latex)
        }
    }
    walk(this@plainText)
}

fun parseMarkdown(src: String): List<MdBlock> {
    val text = src.replace("\r\n", "\n").replace('\r', '\n')
    if (text.length > MAX_MARKDOWN_CHARS) {
        return listOf(MdBlock.Paragraph(listOf(Inline.Text(text))))
    }
    val lines = text.split('\n')
    val blocks = mutableListOf<MdBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        if (line.isBlank()) {
            i++
            continue
        }
        val trimmed = line.trim()
        // Fenced code (unterminated → rest of input is code).
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim().takeIf { it.isNotEmpty() }
            val buf = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                buf.add(lines[i])
                i++
            }
            if (i < lines.size) i++ // consume closing fence
            blocks.add(MdBlock.CodeBlock(buf.joinToString("\n"), lang))
            continue
        }
        // Display math (unterminated → rest is math; snapped on final).
        if (trimmed.startsWith("$$")) {
            val buf = mutableListOf<String>()
            var rest = trimmed.removePrefix("$$")
            var closed = false
            val sameLineClose = rest.indexOf("$$")
            if (sameLineClose >= 0) {
                buf.add(rest.substring(0, sameLineClose))
                closed = true
            } else {
                if (rest.isNotEmpty()) buf.add(rest)
            }
            i++
            while (!closed && i < lines.size) {
                val l = lines[i]
                val closeAt = l.indexOf("$$")
                if (closeAt >= 0) {
                    buf.add(l.substring(0, closeAt))
                    closed = true
                } else {
                    buf.add(l)
                }
                i++
            }
            blocks.add(MdBlock.MathBlock(buf.joinToString("\n").trim()))
            continue
        }
        // Headings `#`–`###` + space (`#tag` stays plain).
        val heading = Regex("^(#{1,3}) (.*)$").find(trimmed)
        if (heading != null) {
            blocks.add(MdBlock.Heading(heading.groupValues[1].length, parseInline(heading.groupValues[2])))
            i++
            continue
        }
        if (trimmed == "---") {
            blocks.add(MdBlock.Divider)
            i++
            continue
        }
        // GFM table: `|...|` header + separator row.
        if (trimmed.startsWith("|") && i + 1 < lines.size && isSeparatorRow(lines[i + 1])) {
            val headers = splitRow(trimmed)
            val rows = mutableListOf<List<String>>()
            i += 2
            while (i < lines.size && lines[i].trim().startsWith("|")) {
                rows.add(splitRow(lines[i].trim()))
                i++
            }
            blocks.add(MdBlock.Table(headers, rows))
            continue
        }
        // Blockquote: consecutive `>` lines.
        if (trimmed.startsWith(">")) {
            val buf = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                buf.add(lines[i].trim().removePrefix(">").removePrefix(" "))
                i++
            }
            blocks.add(MdBlock.Quote(parseInline(buf.joinToString("\n"))))
            continue
        }
        // Bullet list.
        if (Regex("^\\s*[-*] .*$").matches(line)) {
            val items = mutableListOf<List<Inline>>()
            while (i < lines.size && Regex("^\\s*[-*] .*$").matches(lines[i])) {
                items.add(parseInline(lines[i].trim().substring(2)))
                i++
            }
            blocks.add(MdBlock.Bullets(items))
            continue
        }
        // Numbered list (authored numbers kept as-is).
        if (Regex("^\\s*\\d+\\. .*$").matches(line)) {
            val numbers = mutableListOf<String>()
            val items = mutableListOf<List<Inline>>()
            while (i < lines.size) {
                val m = Regex("^\\s*(\\d+)\\. (.*)$").find(lines[i]) ?: break
                numbers.add(m.groupValues[1])
                items.add(parseInline(m.groupValues[2]))
                i++
            }
            blocks.add(MdBlock.Numbered(numbers, items))
            continue
        }
        // Paragraph: until blank or next block start. A `Refer...` line
        // always opens a fresh paragraph (legacy line-granular styling).
        val buf = mutableListOf<String>()
        while (i < lines.size && lines[i].isNotBlank() && !isBlockStart(lines, i)) {
            buf.add(lines[i])
            i++
            if (i < lines.size && lines[i].trim().startsWith("Refer") && buf.isNotEmpty()) break
        }
        if (buf.isEmpty()) {
            // Defensive: block-start check disagreed; consume one line plain.
            buf.add(lines[i])
            i++
        }
        val raw = buf.joinToString("\n")
        blocks.add(MdBlock.Paragraph(parseInline(raw), isRefer = raw.startsWith("Refer")))
    }
    return blocks
}

private fun isBlockStart(lines: List<String>, i: Int): Boolean {
    val trimmed = lines[i].trim()
    if (trimmed.startsWith("```") || trimmed.startsWith("$$")) return true
    if (Regex("^(#{1,3}) .*$").matches(trimmed)) return true
    if (trimmed == "---") return true
    if (trimmed.startsWith(">")) return true
    if (Regex("^\\s*[-*] .*$").matches(lines[i])) return true
    if (Regex("^\\s*\\d+\\. .*$").matches(lines[i])) return true
    if (trimmed.startsWith("|") && i + 1 < lines.size && isSeparatorRow(lines[i + 1])) return true
    return false
}

private fun isSeparatorRow(line: String): Boolean {
    val cells = splitRow(line.trim())
    if (cells.isEmpty()) return false
    return cells.all { Regex("^:?-{3,}:?$").matches(it) }
}

private fun splitRow(line: String): List<String> {
    var t = line.trim()
    if (t.startsWith("|")) t = t.substring(1)
    if (t.endsWith("|")) t = t.substring(0, t.length - 1)
    return t.split('|').map { it.trim() }
}

private val SEPARATORS = setOf(
    ' ', '\t', '\n', '.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'', '(', '[', '{',
)

fun parseInline(s: String, depth: Int = 0): List<Inline> {
    if (depth > MAX_INLINE_DEPTH) return listOf(Inline.Text(s))
    val out = mutableListOf<Inline>()
    val lit = StringBuilder()
    fun flush() {
        if (lit.isNotEmpty()) {
            out.add(Inline.Text(lit.toString()))
            lit.clear()
        }
    }
    var i = 0
    while (i < s.length) {
        // Inline code (contents literal).
        if (s[i] == '`') {
            val close = s.indexOf('`', i + 1)
            if (close > i + 1) {
                flush()
                out.add(Inline.Code(s.substring(i + 1, close)))
                i = close + 1
                continue
            }
            lit.append('`')
            i++
            continue
        }
        // Display-math on one line.
        if (s.startsWith("$$", i)) {
            val close = s.indexOf("$$", i + 2)
            if (close >= 0) {
                val content = s.substring(i + 2, close)
                if (content.isNotBlank()) {
                    flush()
                    out.add(Inline.Math(content))
                    i = close + 2
                    continue
                }
            }
            lit.append("$$")
            i += 2
            continue
        }
        // Inline math: same-line closer, non-empty, no edge spaces.
        if (s[i] == '$') {
            var close = s.indexOf('$', i + 1)
            var matched = false
            while (close >= 0 && !matched) {
                if (s.indexOf('\n', i + 1).let { it >= 0 && it < close }) break // same line only
                val content = s.substring(i + 1, close)
                if (content.isNotEmpty() && !content.first().isWhitespace() && !content.last().isWhitespace()) {
                    flush()
                    out.add(Inline.Math(content))
                    i = close + 1
                    matched = true
                } else {
                    close = s.indexOf('$', close + 1)
                }
            }
            if (!matched) {
                lit.append('$')
                i++
            }
            continue
        }
        // Bold.
        if (s.startsWith("**", i)) {
            val close = s.indexOf("**", i + 2)
            if (close > i + 2) {
                flush()
                out.add(Inline.Bold(parseInline(s.substring(i + 2, close), depth + 1)))
                i = close + 2
                continue
            }
            lit.append("**")
            i += 2
            continue
        }
        // Italic `*` / `_` with boundary guards (never force ambiguous text).
        if ((s[i] == '*' || s[i] == '_') && boundaryBefore(s, i)) {
            val mark = s[i]
            var close = s.indexOf(mark, i + 1)
            var matched = false
            while (close > i + 1 && !matched) {
                // Skip `**` collisions for the `*` marker.
                if (mark == '*' && (s.startsWith("**", close) || (close > 0 && s[close - 1] == '*'))) {
                    close = s.indexOf(mark, close + 1)
                    continue
                }
                if (boundaryAfter(s, close)) {
                    flush()
                    out.add(Inline.Italic(parseInline(s.substring(i + 1, close), depth + 1)))
                    i = close + 1
                    matched = true
                } else {
                    close = s.indexOf(mark, close + 1)
                }
            }
            if (!matched) {
                lit.append(mark)
                i++
            }
            continue
        }
        lit.append(s[i])
        i++
    }
    flush()
    return out
}

private fun boundaryBefore(s: String, i: Int): Boolean {
    if (i == 0) return true
    if (s[i] == '_' && (s[i - 1].isLetterOrDigit())) return false // snake_case guard
    return s[i - 1] in SEPARATORS
}

private fun boundaryAfter(s: String, i: Int): Boolean {
    if (i + 1 >= s.length) return true
    if (s[i] == '_' && s[i + 1].isLetterOrDigit()) return false
    return s[i + 1] in SEPARATORS
}
