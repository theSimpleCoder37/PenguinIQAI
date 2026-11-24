package com.penguiniq.ai.net

import com.penguiniq.ai.data.Tool

/**
 * Batch 5A Phase B — contextual generation phase status.
 *
 * Instead of rotating generic words ("Thinking…", "Pondering…"), each tool
 * emits explicit phases describing exactly which internal step is running.
 * Students see "Searching chapter 7 textbook…" instead of a black box.
 *
 * One phase at a time — no chain display, no overwhelm. Phase events are
 * transient (never persisted); the UI shows them only until the first token
 * of generated text arrives.
 */

/** The ordered steps a tool goes through during one generation. */
enum class PhaseKey {
    /** Validation + question parsing (usually <100ms). */
    UNDERSTANDING,

    /** Vision analysis of an attached image. Only fires if image present. */
    READING_IMAGE,

    /** Retrieval: embed + rerank + cite. The long phase (~1-3s typical). */
    SEARCHING_TEXTBOOK,

    /** Buddy anchor-assist. Declared for completeness — NOT emitted today. */
    RECALLING,

    /** Pre-token generation window (TTFT). */
    DRAFTING,

    /** Post-stream finalization: citation mapping, persistence.
     *  Declared for completeness — NOT emitted today. */
    FINALIZING,
}

/**
 * Everything the UI needs to render one phase. Typed fields (not a
 * stringly-typed map) so rendering cannot silently break on typos or
 * missing keys.
 *
 *  - [chapterNo]: shown by SEARCHING_TEXTBOOK to add "chapter 7" context.
 *  - [questionCount]: shown when the user sent multiple questions at once,
 *    so "3 questions" is visible during the retrieval loop.
 *  - [imageAttached]: lets the UI verify the READING_IMAGE phase fires only
 *    when an image was actually attached.
 */
data class PhaseContext(
    val phase: PhaseKey,
    val tool: Tool,
    val chapterNo: Int? = null,
    val questionCount: Int = 1,
    val imageAttached: Boolean = false,
)

/**
 * Student-facing label for a phase. Pure, JVM-testable, no Compose dependency.
 *
 * Each tool's workflow is reflected in its own phrasing: Answer Maker says
 * "Drafting your answer…", Learner Buddy says "Putting it in simple words…",
 * Exercise Maker says "Structuring your questions…". Same phase, appropriate
 * tone per tool.
 *
 * Messages reflect actual code state, never invented — no AI call, no
 * latency, no cost. The full stop ellipsis is U+2026 (…) not three dots, so
 * a single Unicode char keeps visual rhythm consistent with the existing
 * copy style (waiting words, error text).
 */
fun phaseMessage(context: PhaseContext): String {
    val chapter = context.chapterNo
    val multi = context.questionCount > 1

    return when (context.tool) {
        Tool.ANSWER -> when (context.phase) {
            PhaseKey.UNDERSTANDING -> "Reading your question…"
            PhaseKey.READING_IMAGE -> "Looking at your image…"
            PhaseKey.SEARCHING_TEXTBOOK -> when {
                chapter != null && multi ->
                    "Searching chapter $chapter · ${context.questionCount} questions…"
                chapter != null -> "Searching chapter $chapter textbook…"
                multi -> "Searching your textbook · ${context.questionCount} questions…"
                else -> "Searching your textbook…"
            }
            PhaseKey.RECALLING -> "Searching your textbook…" // not emitted by Answer
            PhaseKey.DRAFTING -> "Drafting your answer…"
            PhaseKey.FINALIZING -> "Adding sources…"
        }
        Tool.BUDDY -> when (context.phase) {
            PhaseKey.UNDERSTANDING -> "Understanding what you need…"
            PhaseKey.READING_IMAGE -> "Looking at your image…"
            PhaseKey.SEARCHING_TEXTBOOK -> when (chapter) {
                null -> "Finding the right chapter…"
                else -> "Finding chapter $chapter concepts…"
            }
            PhaseKey.RECALLING -> "Recalling our conversation…"
            PhaseKey.DRAFTING -> "Putting it in simple words…"
            PhaseKey.FINALIZING -> "Wrapping up…"
        }
        Tool.EXERCISE -> when (context.phase) {
            PhaseKey.UNDERSTANDING -> "Setting up your exercise…"
            PhaseKey.READING_IMAGE -> "Setting up your exercise…" // not emitted by Exercise
            PhaseKey.SEARCHING_TEXTBOOK -> when (chapter) {
                null -> "Collecting key concepts…"
                else -> "Collecting chapter $chapter concepts…"
            }
            PhaseKey.RECALLING -> "Collecting key concepts…" // not emitted by Exercise
            PhaseKey.DRAFTING -> "Structuring your questions…"
            PhaseKey.FINALIZING -> "Balancing marks…"
        }
    }
}