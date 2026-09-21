package com.penguiniq.ai.ui.markdown

/*
 * Phase 11 — Math segmenter (pure Kotlin, JVM-testable).
 *
 * This is NOT a markdown parser: it only finds `$$...$$` display-math
 * boundaries so display equations can route to the LaTeX renderer. All
 * other markdown is parsed by mikepenz; inline `$...$` is handled inside
 * the custom paragraph component (§2.2).
 *
 * Rules: ``` / ~~~ fences win over `$$` (in-fence tracking); `$$` opens
 * and the next unescaped `$$` closes; unclosed tails stay Markdown
 * (streaming-safe: incomplete display math renders plain until complete);
 * `\$` escapes respected; CRLF normalized; >50k chars skips segmentation.
 */

/** Segmentation skipped beyond this size (whole text = one Markdown segment). */
const val MAX_MARKDOWN_CHARS = 50_000

/** One renderable segment of a chat message. */
sealed interface Segment {
    data class Markdown(val text: String) : Segment
    data class DisplayMath(val latex: String) : Segment
}

fun segmentMarkdown(src: String): List<Segment> {
    val text = src.replace("\r\n", "\n").replace('\r', '\n')
    if (text.length > MAX_MARKDOWN_CHARS) return listOf(Segment.Markdown(text))
    val out = mutableListOf<Segment>()
    val current = StringBuilder()
    fun flushMarkdown() {
        if (current.isNotEmpty()) {
            out.add(Segment.Markdown(current.toString()))
            current.clear()
        }
    }
    var i = 0
    var inFence: String? = null // ``` or ~~~
    var lineStart = true
    while (i < text.length) {
        // Fence toggle only at line starts: copy the whole fence line
        // through verbatim, then toggle (content inside never segments).
        if (lineStart) {
            val fence = fenceAt(text, i)
            if (fence != null) {
                var k = i
                while (k < text.length && text[k] != '\n') {
                    current.append(text[k])
                    k++
                }
                inFence = when {
                    inFence == null -> fence
                    inFence == fence -> null // matching fence closes
                    else -> inFence // other fence type stays literal inside
                }
                i = k
                continue
            }
        }
        val c = text[i]
        if (c == '\n') {
            current.append(c)
            i++
            lineStart = true
            continue
        }
        lineStart = false
        if (inFence == null && c == '$' && text.startsWith("$$", i) && !isEscaped(text, i)) {
            // Find unescaped closing $$.
            var close = -1
            var k = i + 2
            while (k < text.length - 1) {
                if (text[k] == '$' && text.startsWith("$$", k) && !isEscaped(text, k)) {
                    close = k
                    break
                }
                k++
            }
            if (close < 0) {
                // Unclosed tail → plain Markdown (streaming-safe default).
                current.append(text.substring(i))
                i = text.length
            } else {
                val latex = text.substring(i + 2, close)
                flushMarkdown()
                if (latex.isBlank()) {
                    current.append(text.substring(i, close + 2))
                } else {
                    out.add(Segment.DisplayMath(latex))
                }
                i = close + 2
            }
            continue
        }
        current.append(c)
        i++
    }
    flushMarkdown()
    return out.ifEmpty { listOf(Segment.Markdown("")) }
}

// Fence marker (``` / ~~~) at a line start (up to 3-space indent); null otherwise.
private fun fenceAt(text: String, i: Int): String? {
    var j = i
    var spaces = 0
    while (j < text.length && (text[j] == ' ' || text[j] == '\t') && spaces < 4) {
        j++
        spaces++
    }
    if (spaces >= 4) return null
    return listOf("```", "~~~").firstOrNull { text.startsWith(it, j) }
}

/** True when the char at [at] is preceded by an odd run of backslashes. */
internal fun isEscaped(text: String, at: Int): Boolean {
    var backslashes = 0
    var k = at - 1
    while (k >= 0 && text[k] == '\\') {
        backslashes++
        k--
    }
    return backslashes % 2 == 1
}

/**
 * Inline `$...$` ranges in a paragraph's raw text (same-line closer,
 * non-empty, no edge spaces). Backtick code spans are excluded. Single
 * `$` (currency etc.) never matches.
 */
fun findInlineMathRanges(text: String): List<IntRange> {
    // Code spans first (non-greedy pairs; contents excluded from math).
    val codeRanges = mutableListOf<IntRange>()
    var ci = 0
    while (ci < text.length) {
        if (text[ci] == '`') {
            val close = text.indexOf('`', ci + 1)
            if (close > ci + 1) {
                codeRanges.add(ci..close)
                ci = close + 1
                continue
            }
        }
        ci++
    }
    fun inCode(at: Int): Boolean = codeRanges.any { at in it }
    val out = mutableListOf<IntRange>()
    var i = 0
    while (i < text.length) {
        if (text[i] != '$' || inCode(i) || isEscaped(text, i)) {
            i++
            continue
        }
        // Display `$$` is not inline math.
        if (text.startsWith("$$", i)) {
            i += 2
            continue
        }
        var close = text.indexOf('$', i + 1)
        var matched = false
        while (close >= 0 && !matched) {
            if (inCode(close) || isEscaped(text, close)) {
                close = text.indexOf('$', close + 1)
                continue
            }
            if (text.indexOf('\n', i + 1).let { it >= 0 && it < close }) break
            val content = text.substring(i + 1, close)
            if (content.isNotEmpty() && !content.first().isWhitespace() && !content.last().isWhitespace()) {
                out.add(i..close)
                i = close + 1
                matched = true
            } else {
                close = text.indexOf('$', close + 1)
            }
        }
        if (!matched) i++
    }
    return out
}
