package com.penguiniq.ai.ui.markdown

/*
 * Phase 11R — pure streaming/rendering helpers (JVM-testable, no Compose deps).
 *
 * - splitForStreaming: settled-prefix / active-tail segmentation.
 * - normalizeMathDelimiters: conservative render-layer delimiter repair.
 * - normalizeOptionLines: MCQ option / subpart soft breaks -> hard breaks.
 * - decideMathPlacement: measurement-driven inline-vs-promote routing.
 * - caret helpers: stripCaretForCopy / hasStreamingCaret.
 *
 * All transforms are presentation-only: raw Message.text is never mutated.
 */

/** Where a measured math node should render. */
enum class MathPlacement {
    /** Fits the line: Compose Text + InlineTextContent. */
    INLINE,

    /** Too wide/tall for a text line: own full-width display line. */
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
    // Phase 9: Increased from 1.7f to 2.5f. Tall inline math (like \lim with
    // fractions) should expand the line height rather than promote, because
    // promotion detaches it from the (i), (ii), (iii) text in list items.
    if (measuredHeightPx > 2.5f * line) return MathPlacement.PROMOTE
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
    // Phase 2: one unified scan. `insideFence` marks content lines (and the
    // opening marker) of an open fenced block; `isFence` marks both opening
    // and closing markers; `topLevelDollars` counts unescaped `$` outside
    // inline code. Dollars inside fenced code are never math.
    val lexer = StreamLexer()
    val insideFence = BooleanArray(lines.size)
    val isFenceLine = BooleanArray(lines.size)
    val dollarCounts = IntArray(lines.size)
    for (i in lines.indices) {
        val scan = lexer.scan(lines[i])
        insideFence[i] = scan.insideFence
        isFenceLine[i] = scan.isFence
        dollarCounts[i] = scan.topLevelDollars
    }

    var splitAt = -1
    for (b in lines.indices.reversed()) {
        if (!lines[b].isBlank()) continue
        if (insideFence[b]) continue
        // Tail = lines after this blank line.
        val tail = lines.subList(b + 1, lines.size)
        if (tail.isEmpty() || tail.all { it.isBlank() }) continue
        // Unclosed $$ in the tail is unsafe. Fence markers and fenced
        // content are excluded: a `$5` inside a code block is not math.
        var dollars = 0
        for (i in b + 1 until lines.size) {
            if (insideFence[i] || isFenceLine[i]) continue
            dollars += dollarCounts[i]
        }
        if (dollars % 2 != 0) continue
        // Open table tail: last non-blank run is all pipe-lines.
        if (isOpenTableTail(tail)) continue
        splitAt = b
        break
    }
    if (splitAt < 0) return Pair(emptyList(), text)
    val settledRaw = lines.subList(0, splitAt).joinToString("\n").trimEnd()
    val active = lines.subList(splitAt + 1, lines.size).joinToString("\n").trimStart()
    if (settledRaw.isEmpty()) return Pair(emptyList(), text)
    // A settled part may itself hold several blank-line-separated blocks; keep
    // them as a keyed chunk list for rendering. Cut ONLY on blank lines that
    // are outside a fence: a fenced code block containing a blank line is one
    // block, and a naive blank-line split used to cut it into two half-fences
    // that rendered as literal text with stray ``` markers.
    val settled = mutableListOf<String>()
    val current = StringBuilder()
    for (i in 0 until splitAt) {
        val line = lines[i]
        val boundary = line.isBlank() && !insideFence[i]
        if (boundary) {
            val block = current.toString().trim()
            if (block.isNotEmpty()) settled.add(block)
            current.setLength(0)
        } else {
            if (current.isNotEmpty()) current.append('\n')
            current.append(line)
        }
    }
    current.toString().trim().takeIf { it.isNotEmpty() }?.let(settled::add)
    return Pair(settled, active)
}

/**
 * Phase 2 — result of scanning one line for streaming-boundary safety.
 * Deliberately not a Markdown parse: it only decides whether a blank line
 * is a structurally safe place to settle streamed content.
 */
private data class LineScan(
    /** True when this line's content is inside an open fenced code block. */
    val insideFence: Boolean,
    /** True when this line is itself an opening or closing fence marker. */
    val isFence: Boolean,
    /** Unescaped `$` characters outside inline code and outside fences. */
    val topLevelDollars: Int,
)

private class FenceMarker(val char: Char, val length: Int, val endIndex: Int)

/**
 * Phase 2 — unified left-to-right streaming scanner.
 *
 * Tracks, per line:
 *  - fence character and opening run length (a fence closes only with the
 *    SAME character and a run at least as long as the opener);
 *  - inline-code delimiter runs (a run opens/closes only by an equal run,
 *    so ``a ` b`` stays a single code span);
 *  - backslash-escaped dollars.
 */
private class StreamLexer {
    private var openFenceChar: Char? = null
    private var openFenceLen = 0

    fun scan(rawLine: String): LineScan {
        val line = rawLine.trimEnd()
        val marker = fenceMarker(line)
        val currentlyOpen = openFenceChar

        if (currentlyOpen == null) {
            if (marker != null) {
                openFenceChar = marker.char
                openFenceLen = marker.length
                return LineScan(insideFence = true, isFence = true, topLevelDollars = 0)
            }
            return LineScan(
                insideFence = false,
                isFence = false,
                topLevelDollars = countTopLevelDollars(line),
            )
        }

        // Inside a fence: only a matching character with a run >= the opener
        // and nothing but whitespace after it closes the fence.
        if (marker != null &&
            marker.char == currentlyOpen &&
            marker.length >= openFenceLen &&
            line.substring(marker.endIndex).isBlank()
        ) {
            openFenceChar = null
            openFenceLen = 0
            return LineScan(insideFence = false, isFence = true, topLevelDollars = 0)
        }
        return LineScan(insideFence = true, isFence = false, topLevelDollars = 0)
    }
}

/** Leading backtick/tilde run of length >= 3 (CommonMark allows up to 3 spaces). */
private fun fenceMarker(line: String): FenceMarker? {
    var i = 0
    while (i < line.length && i < 3 && line[i] == ' ') i++
    if (i >= line.length) return null
    val ch = line[i]
    if (ch != '`' && ch != '~') return null
    var j = i
    while (j < line.length && line[j] == ch) j++
    val len = j - i
    if (len < 3) return null
    return FenceMarker(ch, len, j)
}

/**
 * Counts unescaped `$` outside inline code on one line. Inline code is
 * delimited by backtick runs of equal length (`` ... `` is one span even
 * when it contains a single backtick), so a `$` inside never counts.
 */
private fun countTopLevelDollars(line: String): Int {
    var n = 0
    var i = 0
    var inlineCodeRun = 0
    while (i < line.length) {
        val c = line[i]
        if (c == '`') {
            var j = i
            while (j < line.length && line[j] == '`') j++
            val run = j - i
            if (inlineCodeRun == 0) {
                inlineCodeRun = run
            } else if (run == inlineCodeRun) {
                inlineCodeRun = 0
            }
            i = j
            continue
        }
        if (c == '$' && inlineCodeRun == 0) {
            var bs = 0
            var k = i - 1
            while (k >= 0 && line[k] == '\\') {
                bs++
                k--
            }
            if (bs % 2 == 0) n++
        }
        i++
    }
    return n
}

/**
 * Phase 5d — counts non-overlapping `$$` occurrences outside inline code and
 * outside escaped positions. Used to toggle display-block state.
 */
private fun countDoubleDollars(line: String): Int {
    var count = 0
    var inlineCodeRun = 0
    var i = 0
    while (i < line.length) {
        val c = line[i]
        if (c == '`') {
            var j = i
            while (j < line.length && line[j] == '`') j++
            val run = j - i
            if (inlineCodeRun == 0) inlineCodeRun = run
            else if (run == inlineCodeRun) inlineCodeRun = 0
            i = j
            continue
        }
        if (c == '$' && inlineCodeRun == 0 && i + 1 < line.length && line[i + 1] == '$') {
            var bs = 0
            var k = i - 1
            while (k >= 0 && line[k] == '\\') { bs++; k-- }
            if (bs % 2 == 0) {
                count++
                i += 2
                continue
            }
        }
        i++
    }
    return count
}

private fun isOpenTableTail(tail: List<String>): Boolean {
    // Text ending in a single newline produces one trailing empty split line;
    // that is not a blank line closing the table. Two empty lines are.
    val semanticTail = if (tail.isNotEmpty() && tail.last().isBlank()) tail.dropLast(1) else tail
    val nonBlank = semanticTail.dropWhile { it.isBlank() }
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

/** Above this size, an active block with an open fence/math/table is painted plainly. */
internal const val MAX_ACTIVE_HEAVY_TAIL_CHARS: Int = 6_000

/** Absolute ceiling for any live tail; keeps one runaway paragraph bounded too. */
internal const val MAX_ACTIVE_PLAIN_TAIL_CHARS: Int = 12_000

/** How the live tail may be rendered without violating the frame budget. */
internal enum class ActiveTailRenderMode {
    /** Normal markdown/LaTeX render. */
    RICH,

    /** Literal body text: no markdown parser, no math measure. */
    PLAIN,

    /** Literal monospace text for an open code fence/table. */
    PLAIN_MONOSPACE,
}

/**
 * P0 tail guard. A model can leave a code fence, `$$` span, or table open for a
 * long time; reparsing that whole tail on every frame is the remaining
 * quadratic path. Below the cap the normal rich renderer runs. Above it, the
 * tail is shown literally (content is never dropped) and is upgraded to rich
 * rendering once the block closes and a safe blank-line boundary appears.
 *
 * Pure + JVM-testable. The scan is limited to the active tail, not the settled
 * prefix.
 */
internal fun activeTailRenderMode(active: String): ActiveTailRenderMode {
    if (active.isEmpty()) return ActiveTailRenderMode.RICH
    val text = active.replace("\r\n", "\n").replace('\r', '\n')
    val lines = text.split('\n')
    val lexer = StreamLexer()
    var openFence = false
    var oddDollars = false
    var openDisplay = false
    for (line in lines) {
        val scan = lexer.scan(line)
        openFence = scan.insideFence
        // A single `$` and a `$$` delimiter are different states: two
        // consecutive `$` are one opening token, not a closed pair.
        oddDollars = oddDollars xor ((scan.topLevelDollars and 1) == 1)
        openDisplay = openDisplay xor ((countDoubleDollars(line) and 1) == 1)
    }
    val openTable = isOpenTableTail(lines)
    val heavyOpen = openFence || oddDollars || openDisplay || openTable
    val limit = if (heavyOpen) MAX_ACTIVE_HEAVY_TAIL_CHARS else MAX_ACTIVE_PLAIN_TAIL_CHARS
    if (active.length <= limit) return ActiveTailRenderMode.RICH
    return if (openFence || openTable) {
        ActiveTailRenderMode.PLAIN_MONOSPACE
    } else {
        ActiveTailRenderMode.PLAIN
    }
}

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
    // Phase 2: same length-aware lexer as splitForStreaming, so a short
    // fence-like line inside a longer fence can never end the block early.
    val lexer = StreamLexer()
    // Phase 5d: track `$$...$$` display blocks. Lines inside a display block
    // must NEVER be touched: normalizeUndelimitedLine would wrap `\lim`
    // (and other math commands) in single `$...$`, which un-pairs the
    // surrounding `$$` markers and makes them render as literal text.
    // Verified on device: Q10 (`\lim` in a `$$` block) rendered as raw
    // `$$` + inline `$\lim...$` because of this exact wrap.
    var inDisplayMath = false
    for (line in lines) {
        val scan = lexer.scan(line)
        if (scan.insideFence || scan.isFence) {
            out.add(line)
            continue
        }
        // Toggle display block on odd `$$` count (single line "$$" opens or
        // closes; balanced "$$x$$" is inline-balanced and does not toggle).
        if (countDoubleDollars(line) % 2 == 1) {
            inDisplayMath = !inDisplayMath
            out.add(line)
            continue
        }
        if (inDisplayMath) {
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

/**
 * MCQ option / subpart lines. A line that starts with one of these markers
 * (optional leading whitespace and bold markers) must never share a rendered
 * line with the paragraph line above it.
 */
private val OPTION_LINE_START = Regex(
    """^\s*(?:\*\*)?\s*\((?:a|b|c|d|e|i|ii|iii|iv)\)(?:\s|\*\*|$)""",
)

/** The previous line already ends with a hard break (2+ trailing spaces or a backslash). */
private val ENDS_WITH_HARD_BREAK = Regex("""(?:\s{2,}|\\)$""")

/** Previous lines that are block markers: adding a break there is pointless. */
private val BLOCK_MARKER_START = Regex(
    """^\s*(?:#|>|[-*+]\s|\d+[.)]\s|\|)""",
)

/**
 * Renders MCQ option lines and `(i)/(ii)` subpart lines as separate visual
 * lines.
 *
 * Root cause (verified with the real org.intellij parser): the model already
 * prints each option on its own line, but consecutive lines inside ONE
 * paragraph are CommonMark soft breaks, which the renderer joins with a
 * space — every option collapsed onto the question line. A line that STARTS
 * with an option marker instead gets a hard break inserted at the end of the
 * paragraph line above it (`Markdown:BR`), so options keep tight line
 * spacing instead of paragraph gaps.
 *
 * Deliberately targeted, never global: a global soft-break conversion would
 * shatter every wrapped prose paragraph. Only line-start option markers
 * trigger it; fences, table rows, `$$` display blocks and blank/heading/list
 * predecessors are skipped (same gating shape as normalizeMathDelimiters,
 * including its length-aware StreamLexer).
 *
 * Idempotent (duplicate-break avoidance): a previous line that already ends
 * with 2+ trailing spaces or a backslash is left alone. Pure + JVM-testable;
 * render-layer only — raw Message.text / Session.exercise are never mutated.
 */
fun normalizeOptionLines(segment: String): String {
    val text = segment.replace("\r\n", "\n").replace('\r', '\n')
    val lines = text.split('\n')
    if (lines.size < 2) return text
    if (lines.none { OPTION_LINE_START.containsMatchIn(it) }) return text
    val out = mutableListOf<String>()
    val lexer = StreamLexer()
    var inDisplayMath = false
    for (line in lines) {
        val scan = lexer.scan(line)
        if (scan.insideFence || scan.isFence) {
            out.add(line)
            continue
        }
        if (countDoubleDollars(line) % 2 == 1) {
            inDisplayMath = !inDisplayMath
            out.add(line)
            continue
        }
        if (inDisplayMath) {
            out.add(line)
            continue
        }
        if (OPTION_LINE_START.containsMatchIn(line) && out.isNotEmpty()) {
            val prev = out.last()
            val prevTrimmed = prev.trim()
            val prevIsBlock = prevTrimmed.isEmpty() || BLOCK_MARKER_START.containsMatchIn(prevTrimmed)
            if (!prevIsBlock && !ENDS_WITH_HARD_BREAK.containsMatchIn(prev)) {
                out[out.lastIndex] = prev.trimEnd() + "  "
            }
        }
        out.add(line)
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

/**
 * Presentation-only polish for the ACTIVE streaming tail.
 *
 * A half-written `**` marker makes the markdown renderer print the literal
 * asterisks (`**Question`) until the closing marker arrives. Removing the
 * single unmatched marker keeps the tail readable; balanced markers are
 * untouched. Only `**` is handled: single `*` is often a list bullet, and
 * `_` legitimately appears in source IDs (CLS11_PHY_CH03_...).
 */
fun hideUnmatchedEmphasis(text: String): String {
    var out = text
    // Only `**` is handled. Single `*` is often a list bullet, and `_`
    // legitimately appears in source IDs (CLS11_PHY_CH03_...), so touching
    // either would corrupt real content.
    // Repeatedly removing ONE dangling marker is the only safe repair: a
    // balanced pair must survive (real bold); an unmatched marker must go,
    // otherwise the tail prints literal asterisks until the closer arrives —
    // a device frame showed a literal `**Chapter` mid-stream.
    var guard = 0
    while (countToken(out, "**") % 2 == 1 && guard++ < 4) {
        if (out.trimStart().startsWith("**")) {
            val at = out.indexOf("**")
            out = out.removeRange(at, at + 2)
        } else {
            val at = out.lastIndexOf("**")
            if (at < 0) break
            out = out.removeRange(at, at + 2)
        }
    }
    return out
}

/** Non-overlapping occurrence count (used only for the `**` marker above). */
private fun countToken(text: String, token: String): Int {
    var count = 0
    var i = 0
    while (i <= text.length - token.length) {
        if (text.startsWith(token, i)) {
            count++
            i += token.length
        } else {
            i++
        }
    }
    return count
}

/**
 * Final-render blocks for a settled (non-streaming) message. Pure +
 * JVM-testable.
 *
 * A settled message is ONE markdown document. Splitting it at blank lines (the
 * old streaming segmenter) created a separate `Markdown` parse/measure tree per
 * paragraph, and every one of them was thrown away and re-created whenever
 * LazyColumn scrolled the message back into view. Long answers paid that cost
 * dozens of times per screen, with a Loading-to-content height change for each
 * segment. Streaming still splits because only the frozen prefix/tail boundary
 * needs that; a finished answer does not.
 *
 * The caret is rendering-only and must never reach a parsed document.
 */
fun settledRenderBlocks(text: String): List<String> {
    val settled = stripCaretForCopy(text).trim()
    return if (settled.isEmpty()) emptyList() else listOf(settled)
}

/**
 * Ordered-list marker text for one item. Pure + JVM-testable.
 *
 * Streaming splits a long question set into segments at blank lines, so one
 * loose list can be rendered as several documents. The library numbers items
 * as `listNumber + index`, which restarts at 1 for every later segment. The
 * model prints explicit numbers, so honour the source marker; fall back to
 * the library rule only for auto-numbered lists (every marker is "1.").
 *
 * @param sourceMarker the item's own marker text from the document (e.g. "12.")
 */
fun orderedListMarker(sourceMarker: CharSequence?, index: Int, listNumber: Int): String {
    val explicit = sourceMarker?.toString()?.trim()?.takeWhile(Char::isDigit)?.toIntOrNull()
    val start = listNumber + index
    // "1." is the canonical auto-number marker: if the source says 1 and the
    // library would also say 1, both agree. Disagreement means the model
    // numbered explicitly and the source wins.
    val number = if (explicit != null && explicit != 1) explicit else start
    return "$number. "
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
