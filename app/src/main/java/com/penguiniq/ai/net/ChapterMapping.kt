package com.penguiniq.ai.net

import com.penguiniq.ai.data.Syllabus

/*
 * Phase 7 — Chapter / class mapping (single source).
 *
 * UI state carries chapter as a String title (Syllabus list, null = All
 * chapters); the engine takes Int (list index + 1) as a ranking boost, never
 * a hard RPC filter. Unknown subject/chapter maps to null so the caller can
 * run its own validation — never a silent guess.
 */

/** UI chapter title -> engine chapter number (1-based), or null for All/unknown. */
fun chapterNumberOf(subject: String, chapterTitle: String?): Int? {
    if (chapterTitle == null) return null
    val list = Syllabus.SUBJECTS[subject] ?: return null
    val index = list.indexOf(chapterTitle)
    if (index < 0) return null
    return index + 1
}

/**
 * UI klass label -> class number. Only "Class 11" maps to 11; anything else
 * (null, "Class 12th", garbage) returns null and the caller must reject with
 * NetworkFailure.Validation("class not available") — no network call.
 */
fun classNumberOf(klass: String?): Int? =
    if (klass == "Class 11") 11 else null
