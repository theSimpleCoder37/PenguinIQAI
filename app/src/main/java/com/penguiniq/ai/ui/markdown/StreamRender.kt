package com.penguiniq.ai.ui.markdown

/*
 * Phase 11R — pure streaming/rendering helpers (JVM-testable, no Compose deps).
 *
 * - splitForStreaming: settled-prefix / active-tail segmentation.
 * - normalizeMathDelimiters: conservative render-layer delimiter repair.
 * - decideMathPlacement: measurement-driven inline-vs-promote routing.
 * - caret helpers: stripCaretForCopy / hasStreamingCaret.
 *
 * All transforms are presentation-only: raw Message.text is never mutated.
 */

/** Where a measured math node should render. */
enum class MathPlacement {
    /** Fits the line: Compose Text + InlineTextContent. */
    INLINE,

    /** Too wide/tall for a text line: own full-width LatexAutoWrap line. */
    PROMOTE,

    /** Unmeasurable or ambiguous: styled raw literal (never blank). */
    RAW,
}

/**
 * Routes a measured math node. Null measured dims (measurer returned null /
 * threw) always yield RAW — invisible content is banned.
 *
 * @param measuredWidthPx from LatexMeasurerState.measure().widthPx
 * @param measuredHeightPx from LatexMeasurerState.measure().heightPx
 * @param availableWidthPx paragraph max width in px (<= 0 = unknown -> INLINE
 *   for short content, PROMOTE for tall content; never RAW on width alone)
 * @param lineHeightPx body text line height in px
 */
fun decideMathPlacement(
    measuredWidthPx: Float?,
    measuredHeightPx: Float?,
    availableWidthPx: Float,
    lineHeightPx: Float,
): MathPlacement {
    if (measuredWidthPx == null || measuredHeightPx == null) return MathPlacement.RAW
    if (measuredWidthPx <= 0f || measuredHeightPx <= 0f) return MathPlacement.RAW
    val line = if (lineHeightPx > 0f) lineHeightPx else measuredHeightPx
    // Tall constructs (stacked fracs, limits, multi-row) escape an inline
    // placeholder box -> promote before they can overlap neighbours.
    if (measuredHeightPx > 1.7f * line) return MathPlacement.PROMOTE
    if (availableWidthPx > 0f && measuredWidthPx > availableWidthPx - 8f) {
        return MathPlacement.PROMOTE
    }
    return MathPlacement.INLINE
}

/**
 * Splits a streamed document into settled segments (render once, freeze) and
 * one active tail (reparsed per coalesced patch).
 *
 * Split points are blank-line boundaries, but NEVER inside:
 * - an open code fence (``` or ~~~ with odd count),
 * - an unclosed `$$` span (odd top-level count in the tail),
 * - an open table tail (trailing consecutive `|`-lines without a following
 *   blank line).
 *
 * Total: every input yields a valid split; worst case everything is active.
 * Pure + JVM-testable.
 */
fun splitForStreaming(full: String): Pair<List<String>, String> {
    val text = full.replace("\r\n", "\n").replace('\r', '\n')
    if (text.isEmpty()) return Pair(emptyList(), "")
    // Fast path: no blank line at all -> nothing can settle yet.
    if (!text.contains("\n\n")) return Pair(emptyList(), text)

    val lines = text.split('\n')
    // Find the LAST blank-line boundary that is a safe split point, scanning
    // candidate boundaries from the end. A boundary at line index b (blank)
    // settles lines[0..b-1] and leaves lines[b+1..] active.
    var fence: String? = null
    // Precompute fence state at each line for the open-fence check.
    val fenceAt = BooleanArray(lines.size)
    var cur: String? = null
    for (i in lines.indices) {
        val t = lines[i].trim()
        val f = if (t.startsWith("```")) "```" else if (t.startsWith("~~~")) "~~~" else null
        if (f != null) {
            cur = if (cur == null) f else if (cur == f) null else cur
        }
        fenceAt[i] = cur != null
    }
    // Include the fence line itself as "inside" when it opens.
    val dollarCounts = IntArray(lines.size) { i -> countTopLevelDollars(lines[i]) }

    var splitAt = -1
    for (b in lines.indices.reversed()) {
        if (!lines[b].isBlank()) continue
        if (fenceAt[b]) continue
        // Tail = lines after this blank line.
        val tail = lines.subList(b + 1, lines.size)
        if (tail.isEmpty() || tail.all { it.isBlank() }) continue
        // Unclosed $$ in tail -> unsafe (would split a math span).
        var dollars = 0
        for (i in b + 1 until lines.size) dollars += dollarCounts[i]
        if (dollars % 2 != 0) continue
        // Open table tail: last non-blank run is all pipe-lines.
        if (isOpenTableTail(tail)) continue
        splitAt = b
        break
    }
    if (splitAt < 0) return Pair(emptyList(), text)
    voidUnused(fence)
    val settledRaw = lines.subList(0, splitAt).joinToString("\n").trimEnd()
    val active = lines.subList(splitAt + 1, lines.size).joinToString("\n").trimStart()
    if (settledRaw.isEmpty()) return Pair(emptyList(), text)
    // A settled part may itself hold several blank-line-separated blocks;
    // keep them as one prefix chunk list split on blank lines for keyed render.
    val settled = settledRaw.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
    return Pair(settled, active)
}

/** Counts `$` chars outside backtick spans on one line (fence lines excluded by caller). */
private fun countTopLevelDollars(line: String): Int {
    var n = 0
    var inCode = false
    var i = 0
    while (i < line.length) {
        val c = line[i]
        if (c == '`') {
            inCode = !inCode
        } else if (c == '$' && !inCode) {
            // Skip escaped dollars.
            var bs = 0
            var j = i - 1
            while (j >= 0 && line[j] == '\\') {
                bs++
                j--
            }
            if (bs % 2 == 0) n++
        }
        i++
    }
    return n
}

private fun isOpenTableTail(tail: List<String>): Boolean {
    val nonBlank = tail.dropWhile { it.isBlank() }
    if (nonBlank.isEmpty()) return false
    // Trailing run of pipe-lines with no blank line after -> table may continue.
    var i = nonBlank.size - 1
    var run = 0
    while (i >= 0 && nonBlank[i].trimStart().startsWith("|")) {
        run++
        i--
    }
    return run > 0
}

private fun voidUnused(@Suppress("UNUSED_PARAMETER") v: Any?) = Unit

/**
 * Conservative delimiter repair, applied to SETTLED segments only (never the
 * streaming tail, so half-written spans are untouched).
 *
 * - `\(...\)` -> `$...$`; `\[...\]` -> `$$...$$`.
 * - Undelimited lines whose math-signal is unambiguous (a whitelisted control
 *   sequence AND one of ^/_/=, no prose quotes/currency) get the math-shaped
 *   portion (first math token -> last) wrapped in `$...$`.
 * - Never touches: fenced code, table rows, lines with balanced `$`,
 *   currency (`$5`), URLs, ambiguous prose.
 *
 * Idempotent: normalize(normalize(x)) == normalize(x). Pure + JVM-testable.
 */
fun normalizeMathDelimiters(segment: String): String {
    val text = segment.replace("\r\n", "\n").replace('\r', '\n')
    val lines = text.split('\n')
    if (lines.none { "\\(" in it || "\\[" in it || '\\' in it }) return text
    val out = mutableListOf<String>()
    var inFence = false
    var fenceMark = ""
    for (line in lines) {
        val trimmed = line.trim()
        val fm = if (trimmed.startsWith("```")) "```" else if (trimmed.startsWith("~~~")) "~~~" else null
        if (fm != null) {
            if (!inFence) {
                inFence = true
                fenceMark = fm
            } else if (fm == fenceMark) {
                inFence = false
            }
            out.add(line)
            continue
        }
        if (inFence) {
            out.add(line)
            continue
        }
        var s = line.replace("\\(", "$").replace("\\)", "$")
        s = s.replace("\\[", "$$").replace("\\]", "$$")
        // Repair the doubled closers the naive replace can produce
        // ("$"+"$" is fine; "$$"+"$" -> "$$$" collapses back to "$$").
        s = s.replace("$$$$", "$$")
        if (s != line) {
            out.add(s)
            continue
        }
        out.add(normalizeUndelimitedLine(line))
    }
    return out.joinToString("\n")
}

private val MATH_COMMANDS = setOf(
    "frac", "sqrt", "int", "sum", "prod", "lim", "sin", "cos", "tan",
    "sec", "csc", "cot", "log", "ln", "exp", "theta", "alpha", "beta",
    "gamma", "delta", "pi", "infty", "pm", "times", "cdot", "div",
    "le", "ge", "ne", "approx", "to", "Rightarrow", "in", "subset",
    "cup", "cap", "forall", "exists", "degree", "circ",
)

private fun normalizeUndelimitedLine(line: String): String {
    val trimmed = line.trim()
    if (trimmed.isEmpty()) return line
    if (trimmed.startsWith("|")) return line // table row
    if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) return line
    if ("http://" in trimmed || "https://" in trimmed || "www." in trimmed) return line
    // Already-delimited math on this line: leave alone.
    if (countTopLevelDollars(trimmed) >= 2) return line
    // Currency: digit adjacent to a $ sign.
    if (Regex("""\$\d|\d\s*\$""").containsMatchIn(trimmed)) return line
    val cmd = Regex("""\\([a-zA-Z]+)""").findAll(trimmed)
        .map { it.groupValues[1] }
        .firstOrNull { it in MATH_COMMANDS } ?: return line
    if ('^' !in trimmed && '_' !in trimmed && '=' !in trimmed) return line
    // Prose quotes make intent ambiguous -> leave raw.
    if ('"' in trimmed || '"' in trimmed || '"' in trimmed) return line
    // Wrap from the first math token to the end of the math-shaped run:
    // first occurrence of \cmd and extend to the last ^/_/= or closing paren.
    val start = trimmed.indexOf("\\$cmd")
    if (start < 0) return line
    var end = trimmed.length
    // Trim trailing prose: stop at a sentence-final period followed by space+capital,
    // or at double space. Conservative: only trim trailing plain words after
    // the last math char (^ _ = } ) digit letter).
    val mathChars = "^_=0123456789)}]abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
    var e = trimmed.length - 1
    while (e > start && trimmed[e] !in mathChars) e--
    end = e + 1
    if (end <= start) return line
    val indent = line.substringBefore(trimmed)
    val before = trimmed.substring(0, start)
    val math = trimmed.substring(start, end)
    val after = trimmed.substring(end)
    // 'before' must be prose-prefix shaped (e.g. "Evaluate ", "10. ") —
    // reject if it holds '=' or other formula content.
    if ('=' in before || '^' in before || '_' in before) return line
    return "$indent$before\$$math\$$after"
}

/** Streaming caret character appended to emitted (never persisted) patches. */
const val STREAM_CARET = "▎"

fun hasStreamingCaret(text: String): Boolean = text.endsWith(STREAM_CARET)

/**
 * Copy/settle payload: raw text with any trailing caret(s) stripped.
 * Never returns the caret; empty stays empty.
 */
fun stripCaretForCopy(text: String): String {
    var s = text
    while (s.endsWith(STREAM_CARET)) s = s.dropLast(1)
    return s
}
