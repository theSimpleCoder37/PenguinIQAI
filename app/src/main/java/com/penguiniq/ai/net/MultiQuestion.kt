package com.penguiniq.ai.net

/*
 * Phase 8 — Multi-question parsing (deterministic, pure Kotlin, no AI).
 *
 * Splits one composer message into 1..MAX_QUESTIONS questions, preserving
 * order and text byte-for-byte (structure only is inspected — emoji,
 * Hinglish/Marathi unicode, and special characters are never modified).
 *
 * Shapes:
 * - Numbered lines (`1.`, `1)`, `1:`, `1-`, `Q1:`, `q2.` …) start a new
 *   question; following lines join it until the next marker. Sub-letter
 *   markers (`a)`, `(b)`) never split — they stay part of the question.
 * - With no markers: blank lines split; without blank lines, 2+ lines where
 *   at least 2 carry a question/length signal (end with `?`, contain `?`
 *   with a real word, or simply contain a word of 3+ chars) split per line;
 *   otherwise the whole input is one question (ambiguous typing is never
 *   forced apart).
 * - A short intro (< 40 chars) before the first marker is dropped as
 *   boilerplate ("solve these:"); a longer intro becomes its own first
 *   question so no content is lost.
 *
 * Caps (truncate + inform, never hard-block): max 10 questions, 2000 chars
 * per question, 12000 chars total. Marks hints are NOT extracted (text is
 * left as-is; the asset's §7 guides depth).
 */
const val MAX_QUESTIONS = 10
const val MAX_QUESTION_CHARS = 2000
const val MAX_TOTAL_CHARS = 12000
const val SHORT_INTRO_CHARS = 40

/** One parsed question. `number` is the original marker number, if any. */
data class ParsedQuestion(
    val number: Int?,
    val text: String,
    val marks: Int? = null,
)

sealed interface ParseNote {
    /** Marker(s) with no text were skipped. */
    data class EmptySkipped(val count: Int) : ParseNote
    /** Some text was cut (per-question or total-char cap). */
    data object Truncated : ParseNote
    /** More than [cap] questions were sent; only the first [cap] went. */
    data class LimitApplied(val cap: Int) : ParseNote
    /** Short (< 40 chars) intro boilerplate before the first marker. */
    data object ShortIntroDropped : ParseNote
}

data class ParsedQuestions(
    val questions: List<ParsedQuestion>,
    val notes: List<ParseNote>,
)

private val NUMBERED_RE = Regex("""^\s*(\d{1,2})\s*[.\)\:\-]\s+(.+?)\s*$""")
private val NUMBERED_EMPTY_RE = Regex("""^\s*(\d{1,2})\s*[.\)\:\-]\s*$""")
private val QNUMBERED_RE = Regex("""^\s*[Qq](\d{1,2})\s*[.\)\:]?\s+(.+?)\s*$""")
private val QNUMBERED_EMPTY_RE = Regex("""^\s*[Qq](\d{1,2})\s*[.\)\:]?\s*$""")
private val WS_COLLAPSE_RE = Regex("""\s+""")
private val LONG_WORD_RE = Regex("""[A-Za-z\u0900-\u097F]{3,}""")

/** Dedupe key: trim + collapse whitespace + lowercase. */
fun normalizedKey(text: String): String =
    WS_COLLAPSE_RE.replace(text.trim(), " ").lowercase()

private fun matchMarker(line: String): Pair<Int, String?> {
    NUMBERED_RE.find(line)?.let { return it.groupValues[1].toInt() to it.groupValues[2] }
    QNUMBERED_RE.find(line)?.let { return it.groupValues[1].toInt() to it.groupValues[2] }
    NUMBERED_EMPTY_RE.find(line)?.let { return it.groupValues[1].toInt() to null }
    QNUMBERED_EMPTY_RE.find(line)?.let { return it.groupValues[1].toInt() to null }
    return -1 to null
}

private fun hasMarker(lines: List<String>): Boolean =
    lines.any { matchMarker(it).first >= 0 }

private fun isQuestionSignal(line: String): Boolean {
    val t = line.trim()
    if (t.endsWith("?")) return true
    if ("?" in t && LONG_WORD_RE.containsMatchIn(t)) return true
    return LONG_WORD_RE.containsMatchIn(t)
}

fun parseQuestions(raw: String): ParsedQuestions {
    val notes = mutableListOf<ParseNote>()
    val lines = raw.lines()
    if (lines.all { it.isBlank() }) return ParsedQuestions(emptyList(), notes)

    val out = mutableListOf<ParsedQuestion>()
    if (hasMarker(lines)) {
        // Numbered mode: markers open questions; other lines continue them.
        var intro = StringBuilder()
        var currentNumber: Int? = null
        var current = StringBuilder()
        var hasCurrent = false
        var emptySkipped = 0
        fun flush() {
            if (!hasCurrent) return
            val text = current.toString().trim()
            if (text.isEmpty()) {
                emptySkipped++
            } else {
                out.add(ParsedQuestion(currentNumber, text))
            }
            current = StringBuilder()
            currentNumber = null
            hasCurrent = false
        }
        var seenFirstMarker = false
        for (line in lines) {
            val (number, text) = matchMarker(line)
            if (number >= 0) {
                if (!seenFirstMarker) {
                    seenFirstMarker = true
                    val introText = intro.toString().trim()
                    if (introText.isNotEmpty()) {
                        if (introText.length < SHORT_INTRO_CHARS) {
                            notes.add(ParseNote.ShortIntroDropped)
                        } else {
                            out.add(ParsedQuestion(null, introText))
                        }
                    }
                } else {
                    flush()
                }
                currentNumber = number
                current = StringBuilder()
                hasCurrent = true
                if (text != null) current.append(text.trim())
            } else if (!seenFirstMarker) {
                if (line.isNotBlank()) {
                    if (intro.isNotEmpty()) intro.append(' ')
                    intro.append(line.trim())
                }
            } else {
                if (line.isNotBlank()) {
                    if (current.toString().isNotEmpty()) current.append(' ')
                    current.append(line.trim())
                }
            }
        }
        flush()
        if (emptySkipped > 0) notes.add(ParseNote.EmptySkipped(emptySkipped))
    } else if (lines.none { it.isBlank() }) {
        // No blank lines: per-line split only on 2+ question signals,
        // else the whole input is one question (never force ambiguous text).
        val content = lines.map { it.trim() }.filter { it.isNotEmpty() }
        if (content.size >= 2 && content.count { isQuestionSignal(it) } >= 2) {
            out.addAll(content.map { ParsedQuestion(null, it) })
        } else if (content.isNotEmpty()) {
            out.add(ParsedQuestion(null, content.joinToString(" ")))
        }
    } else {
        // Blank-line separated groups.
        val groups = mutableListOf<StringBuilder>()
        for (line in lines) {
            if (line.isBlank()) {
                groups.add(StringBuilder())
            } else {
                if (groups.isEmpty()) groups.add(StringBuilder())
                val g = groups.last()
                if (g.isNotEmpty()) g.append(' ')
                g.append(line.trim())
            }
        }
        groups.map { it.toString().trim() }
            .filter { it.isNotEmpty() }
            .forEach { out.add(ParsedQuestion(null, it)) }
    }

    // Caps: per-question chars, then count, then total chars (truncate + note).
    var truncated = false
    val cut = out.map { q ->
        if (q.text.length > MAX_QUESTION_CHARS) {
            truncated = true
            q.copy(text = q.text.take(MAX_QUESTION_CHARS))
        } else q
    }.toMutableList()
    if (cut.size > MAX_QUESTIONS) {
        notes.add(ParseNote.LimitApplied(MAX_QUESTIONS))
        while (cut.size > MAX_QUESTIONS) cut.removeAt(cut.lastIndex)
    }
    var total = cut.sumOf { it.text.length }
    while (cut.size > 1 && total > MAX_TOTAL_CHARS) {
        cut.removeAt(cut.lastIndex)
        truncated = true
        total = cut.sumOf { it.text.length }
    }
    if (cut.size == 1 && total > MAX_TOTAL_CHARS) {
        cut[0] = cut[0].copy(text = cut[0].text.take(MAX_TOTAL_CHARS))
        truncated = true
    }
    if (truncated) notes.add(ParseNote.Truncated)
    return ParsedQuestions(cut, notes)
}
