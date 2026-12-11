package com.penguiniq.ai.ui.components

/*
 * Pure selector/reply-mode label rules for Phase 18.12.
 *
 * Kept Compose-free so the JVM suite can pin every empty/optional/required state without
 * a device. The visible chip is intentionally value-only; these strings carry the role and
 * the full untruncated value for TalkBack.
 */

internal const val SELECTOR_SUBJECT_EMPTY = "Subject"
internal const val SELECTOR_CHAPTER_ANY = "All chapters"
internal const val SELECTOR_CHAPTER_EMPTY_REQUIRED = "Chapter"

internal fun selectorChipLabel(
    value: String?,
    isChapter: Boolean,
    chapterOptional: Boolean,
): String = when {
    value != null -> value
    !isChapter -> SELECTOR_SUBJECT_EMPTY
    chapterOptional -> SELECTOR_CHAPTER_ANY
    else -> SELECTOR_CHAPTER_EMPTY_REQUIRED
}

internal fun selectorChipDescription(
    value: String?,
    isChapter: Boolean,
    chapterOptional: Boolean,
    enabled: Boolean = true,
): String {
    if (isChapter && !enabled) return "Chapter: choose a subject first."
    val role = if (isChapter) "Chapter" else "Subject"
    val state = when {
        value != null -> value
        isChapter && chapterOptional -> "all chapters"
        else -> "not selected"
    }
    val optionality = when {
        !isChapter -> ""
        chapterOptional -> " Optional."
        else -> " Required."
    }
    val action = if (value == null && !(isChapter && chapterOptional)) {
        "Tap to choose."
    } else {
        "Tap to change."
    }
    return "$role: $state.$optionality $action"
}

internal fun replyModeLabel(hinglish: Boolean): String =
    if (hinglish) "\u21c4 Hinglish" else "\u21c4 English"

internal fun replyModeDescription(hinglish: Boolean): String =
    if (hinglish) {
        "Reply language: Hinglish. Tap to switch to English."
    } else {
        "Reply language: English. Tap to switch to Hinglish."
    }
