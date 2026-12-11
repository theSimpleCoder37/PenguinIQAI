package com.penguiniq.ai.net

/*
 * Batch 5A (#10) — AI-generated session titles.
 *
 * The truncation title from titlize() is a fallback: on the first user
 * message of a new session, a background Gemini call produces a 3-5 word
 * summary that replaces the truncation silently. Cost: +1 Generation RPD
 * per new session (counted honestly by UsageTracker). Failures fall back
 * to the truncation title — never block the chat.
 *
 * Self-contained prompt constant so no Firebase re-paste is needed.
 */

/**
 * Instruction block prepended to the user's first question. Kept short and
 * rule-based: the output goes straight into the session row (no post-edit
 * by the user), so the constraints must be enforced by the prompt + a
 * defensive [cleanGeneratedTitle] pass below.
 */
internal const val SESSION_TITLE_PROMPT =
    "Generate a 3-5 word title that captures the main topic of the student's " +
        "question below. Rules:\n" +
        "1. Output ONLY the title — no quotes, no prefix like 'Title:', no trailing punctuation.\n" +
        "2. Use title case (capitalise major words).\n" +
        "3. Be specific but concise (e.g. 'Ionic vs Covalent Bonds' not 'Chemistry Question').\n" +
        "4. Match the language of the question (English or Hinglish).\n" +
        "5. If the question is unclear or off-topic, output 'Study Session'.\n" +
        "6. Maximum 40 characters."

/**
 * Normalises a model-produced title for safe display in the session row.
 * Handles every model-side failure mode we observed: leading "Title:" prefix,
 * wrapping straight / curly quotes, trailing punctuation, multi-line output,
 * overlong titles, and blank output.
 *
 * Returns null when the result would be unusable — callers keep the
 * truncation title in that case. Pure; no I/O; JVM-testable.
 */
internal fun cleanGeneratedTitle(raw: String): String? {
    // 0. Strip Gemma 4 thinking blocks defensively. With thinkingLevel="minimal"
    //    these should not appear, but if the setting is ever relaxed (or a
    //    future model ignores it), the entire <thought>...</thought> block
    //    must not leak into the title. Non-greedy so multiple blocks are each
    //    removed.
    val withoutThoughts = raw.replace(
        Regex("(?s)<thought>.*?</thought>"),
        "",
    ).trim()
    if (withoutThoughts.isEmpty()) return null

    // 1. First non-empty line only (models sometimes append explanation).
    val firstLine = withoutThoughts.lineSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() }
        ?: return null

    // 2. Strip a leading "Title:" / "title:" prefix (case-insensitive) plus any
    //    colon variants that models occasionally emit after ignoring rule 1.
    var s = firstLine
    val prefixRe = Regex("""^(?i)(title|title name|answer|topic)\s*:\s*""")
    s = prefixRe.replaceFirst(s, "").trim()

    // 3. Strip wrapping quotes — straight " ' and curly “ ” ‘ ’.
    val quotePairs = listOf(
        '"' to '"',
        '\'' to '\'',
        '\u201C' to '\u201D',
        '\u2018' to '\u2019',
    )
    for ((open, close) in quotePairs) {
        if (s.length >= 2 && s.first() == open && s.last() == close) {
            s = s.substring(1, s.length - 1).trim()
        }
    }

    // 4. Trailing punctuation (sentence-final period, semicolon, etc.).
    s = s.trimEnd('.', ';', ',', ':', '!', '?', ' ').trim()

    // 5. Cap at 40 chars; prefer a word boundary when the cut would split a word.
    if (s.length > 40) {
        val cut = s.take(40)
        val lastSpace = cut.lastIndexOf(' ')
        s = if (lastSpace > 20) cut.take(lastSpace).trim() else cut.trim()
    }

    // 6. Empty after all cleanup → unusable; callers keep the fallback title.
    return s.ifEmpty { null }
}