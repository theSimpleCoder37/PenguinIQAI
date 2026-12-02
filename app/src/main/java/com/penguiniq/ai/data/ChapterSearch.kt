package com.penguiniq.ai.data

import java.text.Normalizer
import java.util.Locale

/*
 * ChapterSearch.kt — chapter-picker matching (UI-14).
 *
 * The picker used to match chapters by title substring only, so typing the
 * visible chapter number ("4", "#12") returned "No matches" even though the
 * row renders "4" next to the title. This file owns the whole match contract:
 * a title hit, a chapter-number hit, or both. Lives in `data/` (Compose-free)
 * so it is JVM-testable without an emulator.
 *
 * Contract:
 * - Chapter numbers are 1-based list positions (same as the picker row).
 * - A query made only of digits is a number query: it matches a chapter whose
 *   number starts with those digits (prefix), so "1" finds 1, 10..19 and "4"
 *   finds only 4 — a typed number is never matched anywhere inside another.
 * - Trailing number words are stripped ("chapter 4", "ch. 4", "ch-4", "unit
 *   12", "ex 4", "4th chapter"), then the same number rule applies. Any other
 *   text after the marker makes it a plain title query.
 * - Any other query is a title query: whole words rank above mid-word
 *   substrings, and a match at the start of the title wins ties.
 * - Nothing is lowercased with the default locale (Turkish "I" trap) and every
 *   Latin diacritic is folded, so "trigonometry ii" still finds "Trigonometry - II".
 * - A blank query matches everything in syllabus order (unchanged picker).
 */

/** One picker row: `number` is the 1-based chapter number (null for subjects). */
data class ChapterMatch(val number: Int, val title: String, val rank: Int)

private val DIGIT_RUN = Regex("\\d{1,3}")
private val NUMBER_MARKER = Regex(
    "^(?:chapter|chap|ch|unit|lesson|topic|exercise|ex|no|number|n)\\.?\\s*[-_:]?\\s*(\\d{1,3})$",
)
private val NUMBER_SUFFIX = Regex(
    "^(?:chapter|chap|ch|unit|lesson|topic|exercise|ex|no|number)?\\s*(\\d{1,3})(?:st|nd|rd|th)?\\s*$",
)
private val NUMBER_CHAPTER_SUFFIX = Regex(
    "^(\\d{1,3})(?:st|nd|rd|th)?\\s*(?:chapter|chap|ch|unit|lesson|topic|exercise|ex|no|number)$",
)
private val SPACES = Regex("\\s+")

/** Lower-case + diacritic fold + single spaces. Empty string for a blank query. */
fun normalizeChapterQuery(raw: String): String {
    val folded = Normalizer.normalize(raw, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)
    return folded.replace(SPACES, " ").trim()
}

/**
 * Chapter number requested by [normalized], or null when the query is words.
 * "4", "#4", "chapter 4", "ch-4", "Ch. 4", "Unit 12", "4th chapter" → the
 * number; "chapter 4 notes" or "sound 4" → null (plain title query).
 */
fun chapterNumberQuery(normalized: String): Int? {
    if (normalized.isEmpty()) return null
    val trimmed = normalized.trimStart('#').trim()
    if (trimmed.isEmpty()) return null
    if (DIGIT_RUN.matches(trimmed)) return trimmed.toIntOrNull()
    val hit = NUMBER_MARKER.matchEntire(trimmed)
        ?: NUMBER_SUFFIX.matchEntire(trimmed)
        ?: NUMBER_CHAPTER_SUFFIX.matchEntire(trimmed)
    return hit?.groupValues?.get(1)?.toIntOrNull()
}

/**
 * Ranked matches for [query] inside [chapters]. Lower rank sorts first:
 * exact number 0, number prefix 1, exact title 2, title word 3, title
 * substring 4. An empty result means the picker shows "No matches".
 */
fun searchChapters(
    chapters: List<String>,
    query: String,
): List<ChapterMatch> {
    if (chapters.isEmpty()) return emptyList()
    val needle = normalizeChapterQuery(query)
    if (needle.isEmpty()) {
        return chapters.mapIndexed { index, title -> ChapterMatch(index + 1, title, 0) }
    }
    val wanted = chapterNumberQuery(needle)
    val out = ArrayList<ChapterMatch>(chapters.size)
    chapters.forEachIndexed { index, title ->
        val number = index + 1
        // A numeric query is chapter-number-only. It must not also scan the
        // titles for digits, otherwise chemistry "4" would drag in
        // "Elements of Groups 13, 14 and 15" as a false positive.
        val rank = if (wanted != null) {
            when {
                number == wanted -> 0
                number.toString().startsWith(wanted.toString()) -> 1
                else -> NO_MATCH
            }
        } else {
            titleRank(title, needle)
        }
        if (rank != NO_MATCH) out += ChapterMatch(number, title, rank)
    }
    // Stable sort: equal ranks keep syllabus order, so the list never jumps.
    return out.sortedBy { it.rank }
}

/** Sentinel returned by [titleRank] when the title does not match. */
private const val NO_MATCH = 99

private fun titleRank(title: String, needle: String): Int {
    val hay = normalizeChapterQuery(title)
    if (hay.isEmpty()) return NO_MATCH
    return when {
        hay == needle -> 2
        matchesWholeWords(hay, needle) -> 3
        hay.contains(needle) -> 4
        else -> NO_MATCH
    }
}

/**
 * Every word of [needle] appears as a whole word in [hay] ("atom" hits
 * "Structure of Atom", "cell division" hits "Cell Division", but "atom" does
 * not hit "Anatomy"). One- and two-letter needles are checked on word
 * boundaries so short queries stay useful without matching everywhere.
 */
private fun matchesWholeWords(hay: String, needle: String): Boolean {
    val words = needle.split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return false
    val hayWords = hay.split(' ')
    return words.all { word ->
        hayWords.any { it == word } ||
            hayWords.any { it.length > word.length && it.startsWith(word) && word.length >= 3 }
    }
}

/** Subject sheet: plain case/diacritic-insensitive substring, syllabus order. */
fun searchSubjects(subjects: Collection<String>, query: String): List<String> {
    val needle = normalizeChapterQuery(query)
    if (needle.isEmpty()) return subjects.toList()
    return subjects.filter { normalizeChapterQuery(it).contains(needle) }
}
