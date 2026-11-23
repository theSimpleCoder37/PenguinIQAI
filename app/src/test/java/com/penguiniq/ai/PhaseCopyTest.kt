package com.penguiniq.ai

import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.PhaseContext
import com.penguiniq.ai.net.PhaseKey
import com.penguiniq.ai.net.phaseMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 5A Phase B — pure-JVM tests for the phase copy.
 *
 * Two invariants:
 *   1. Every (tool, phase) combination has a non-blank message. A missing
 *      case here would render an invisible loading state on the device.
 *   2. Copy reflects real tool tone — Answer says "Drafting your answer",
 *      Buddy says "simple words", Exercise says "questions". A refactor that
 *      homogenises all three loses the contextual feel this feature exists
 *      for.
 *
 * Not tested here: the actual timing of phase emission (B2) or the visual
 * (B3) — those are verified by the respective sub-phase.
 */
class PhaseCopyTest {

    // ---- non-blank coverage ----

    @Test
    fun every_answer_phase_has_non_blank_copy() {
        for (phase in PhaseKey.entries) {
            val msg = phaseMessage(PhaseContext(phase = phase, tool = Tool.ANSWER))
            assertTrue("Answer/$phase blank", msg.isNotBlank())
        }
    }

    @Test
    fun every_buddy_phase_has_non_blank_copy() {
        for (phase in PhaseKey.entries) {
            val msg = phaseMessage(PhaseContext(phase = phase, tool = Tool.BUDDY))
            assertTrue("Buddy/$phase blank", msg.isNotBlank())
        }
    }

    @Test
    fun every_exercise_phase_has_non_blank_copy() {
        for (phase in PhaseKey.entries) {
            val msg = phaseMessage(PhaseContext(phase = phase, tool = Tool.EXERCISE))
            assertTrue("Exercise/$phase blank", msg.isNotBlank())
        }
    }

    // ---- per-tool tone (would break if refactor homogenised) ----

    @Test
    fun drafting_copy_differs_per_tool() {
        val answer = phaseMessage(PhaseContext(PhaseKey.DRAFTING, Tool.ANSWER))
        val buddy = phaseMessage(PhaseContext(PhaseKey.DRAFTING, Tool.BUDDY))
        val exercise = phaseMessage(PhaseContext(PhaseKey.DRAFTING, Tool.EXERCISE))
        assertTrue("Answer: $answer", answer.contains("answer"))
        assertTrue("Buddy: $buddy", buddy.contains("simple words"))
        assertTrue("Exercise: $exercise", exercise.contains("questions"))
        // Sanity: all three differ, no accidental collision.
        assertFalse(answer == buddy || buddy == exercise || answer == exercise)
    }

    // ---- chapter context ----

    @Test
    fun chapter_number_appears_when_supplied() {
        val answer = phaseMessage(
            PhaseContext(PhaseKey.SEARCHING_TEXTBOOK, Tool.ANSWER, chapterNo = 7),
        )
        assertTrue("expected 'chapter 7' in: $answer", answer.contains("chapter 7"))

        val buddy = phaseMessage(
            PhaseContext(PhaseKey.SEARCHING_TEXTBOOK, Tool.BUDDY, chapterNo = 7),
        )
        assertTrue("expected 'chapter 7' in: $buddy", buddy.contains("chapter 7"))

        val exercise = phaseMessage(
            PhaseContext(PhaseKey.SEARCHING_TEXTBOOK, Tool.EXERCISE, chapterNo = 7),
        )
        assertTrue("expected 'chapter 7' in: $exercise", exercise.contains("chapter 7"))
    }

    @Test
    fun null_chapter_falls_back_to_no_chapter_copy() {
        val msg = phaseMessage(PhaseContext(PhaseKey.SEARCHING_TEXTBOOK, Tool.ANSWER))
        assertFalse("null-chapter copy must not say 'chapter null': $msg", msg.contains("null"))
        assertTrue(msg.contains("textbook"))
    }

    // ---- multi-question context ----

    @Test
    fun multi_question_count_appears_in_search_message() {
        val msg = phaseMessage(
            PhaseContext(
                PhaseKey.SEARCHING_TEXTBOOK,
                Tool.ANSWER,
                chapterNo = 4,
                questionCount = 3,
            ),
        )
        assertTrue("expected '3 questions' in: $msg", msg.contains("3 questions"))
        assertTrue("expected 'chapter 4' in: $msg", msg.contains("chapter 4"))
    }

    @Test
    fun single_question_does_not_add_question_count() {
        val msg = phaseMessage(
            PhaseContext(
                PhaseKey.SEARCHING_TEXTBOOK,
                Tool.ANSWER,
                questionCount = 1,
            ),
        )
        assertFalse("single-question must not say '1 questions': $msg", msg.contains("1 questions"))
    }

    // ---- stability ----

    @Test
    fun message_uses_ellipsis_not_dots() {
        // Existing copy style is U+2026 (single char). Three-dot version would
        // visually wobble in the font (Caveat 600) at different sizes.
        val msg = phaseMessage(PhaseContext(PhaseKey.UNDERSTANDING, Tool.ANSWER))
        assertTrue("must use … (U+2026): $msg", msg.contains("\u2026"))
        assertFalse("must not use '...': $msg", msg.contains("..."))
    }

    @Test
    fun message_has_no_double_whitespace() {
        for (tool in Tool.entries) {
            for (phase in PhaseKey.entries) {
                val msg = phaseMessage(
                    PhaseContext(phase, tool, chapterNo = 7, questionCount = 3),
                )
                assertFalse(
                    "double space in $tool/$phase: '$msg'",
                    msg.contains("  "),
                )
            }
        }
    }
}