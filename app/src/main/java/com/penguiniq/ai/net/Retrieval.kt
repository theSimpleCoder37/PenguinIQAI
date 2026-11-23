package com.penguiniq.ai.net

import com.penguiniq.ai.data.Syllabus
import kotlinx.serialization.Serializable

/*
 * Phase 1 — Retrieval contracts (provider-neutral, UI-free).
 *
 * Subject is a hard scope; chapter is a ranking boost, never a hard filter.
 * Kotlin ranking must match the Python reference weights; the formula lives
 * in the Phase 2 implementation, these types only carry its inputs/outputs.
 */

/** The five Exercise Maker unit types. Every one must stay representable. */
enum class UnitType(val id: String) {
    CONCEPT("concept"),
    EXAMPLE("example"),
    TABLE("table"),
    DIAGRAM("diagram"),
    NOTE("note");

    companion object {
        fun fromId(id: String): UnitType? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Stable citation pointing at one textbook unit. IDs are never invented.
 *
 * Batch 4B (#17): @Serializable so it can be persisted as JSON in
 * `messages.citationsJson` (schema v6) — required for clickable citations
 * to survive process death. New fields (`title`, `unitType`, `text`) carry
 * the display payload for the citation detail sheet.
 */
@Serializable
data class Citation(
    /** Citation label used in prompts/output, e.g. "u1". */
    val citationId: String,
    /** Stable unit ID, e.g. "CLS11_PHY_CH07_S10_U051". */
    val unitId: String,
    val chapter: String?,
    val section: String?,
    val pageStart: Int?,
    val pageEnd: Int?,
    /** Display heading shown in the citation sheet, e.g. "Drift Speed". */
    val title: String? = null,
    /** Unit type id, e.g. "concept" / "example" / "table" / "diagram" / "note". */
    val unitType: String? = null,
    /** Full source text the model was given. Shown in the citation sheet. */
    val text: String? = null,
)

/**
 * One retrieved textbook unit. Preserves the stable ID, type, subject,
 * chapter, section, source path, page range, citation ID, text, and the
 * ranking score/metadata that produced it.
 */
data class RetrievedUnit(
    val unitId: String,
    val citationId: String,
    /** Textbook unit title (source-chip display). */
    val title: String = "",
    val unitType: UnitType,
    val subject: String,
    val chapter: String?,
    val sectionNo: String?,
    val sectionTitle: String?,
    /** Human-readable source path, e.g. "Physics > Ch7 … > 7.5.3 Volume expansion". */
    val source: String,
    val pageStart: Int?,
    val pageEnd: Int?,
    /** Display text sent to generation. Never logged in release builds. */
    val text: String,
    /** Final ranking score, when the ranker produced one. */
    val score: Double?,
    /** Score breakdown matching the Python reference ranker. */
    val rankMetadata: RankMetadata?,
)

/** Ranking inputs/outputs mirroring the Python reference behavior. */
data class RankMetadata(
    val cosine: Double?,
    val keywordOverlap: Double?,
    val typeBoost: Double?,
    val chapterBoost: Double?,
    val finalScore: Double,
)

/** Provider-neutral retrieval input. Chapter is optional (boost, not filter). */
data class RetrievalRequest(
    val requestId: String,
    val subject: String,
    val chapter: String?,
    val queryText: String,
    val topK: Int = 6,
    val klass: String? = null,
)

/** Ranked candidates plus their citations. */
data class RetrievalResult(
    val requestId: String,
    val units: List<RetrievedUnit>,
    val citations: List<Citation>,
)

/**
 * Validates subject/chapter scope. Returns null when valid.
 * An unknown subject is rejected; an unknown chapter is rejected;
 * a null chapter is always allowed (whole-subject = boost off).
 */
fun validateRetrievalScope(
    subject: String,
    chapter: String?,
    requestId: String? = null,
    subjects: Map<String, List<String>> = Syllabus.SUBJECTS,
): NetworkFailure.Validation? {
    val chapters = subjects[subject]
        ?: return NetworkFailure.Validation(requestId, "unknown subject")
    if (chapter != null && !chapters.contains(chapter)) {
        return NetworkFailure.Validation(requestId, "unknown chapter for subject")
    }
    return null
}
