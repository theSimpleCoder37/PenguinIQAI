package com.penguiniq.ai

import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.PhaseContext
import com.penguiniq.ai.net.PhaseKey
import com.penguiniq.ai.ui.state.MIN_PHASE_DWELL_MS
import com.penguiniq.ai.ui.state.PhaseQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase label presentation — the "sirf ek phase dikhta hai" bug.
 *
 * RealFacade emits `UNDERSTANDING` then `SEARCHING_TEXTBOOK` with no
 * suspension in between (see streamExercise). Before this queue those two
 * writes landed in the same Compose frame, coalesced, and only the second was
 * ever rasterised. These tests pin the ordering + dwell contract that makes
 * every emitted step visible.
 */
class PhaseQueueTest {

    private fun ctx(phase: PhaseKey, tool: Tool = Tool.EXERCISE, chapter: Int? = 9) =
        PhaseContext(phase = phase, tool = tool, chapterNo = chapter)

    @Test
    fun first_phase_publishes_immediately() {
        val q = PhaseQueue()
        assertTrue(q.enqueue(ctx(PhaseKey.UNDERSTANDING), nowMs = 0L))
        assertEquals(PhaseKey.UNDERSTANDING, q.publishDue(0L)?.phase)
        assertEquals(PhaseKey.UNDERSTANDING, q.current?.phase)
    }

    @Test
    fun back_to_back_phase_waits_for_the_dwell() {
        val q = PhaseQueue()
        q.enqueue(ctx(PhaseKey.UNDERSTANDING), 0L)
        q.publishDue(0L)

        // Emitted 1 ms later — exactly the Exercise case. It must NOT publish
        // in the same frame, otherwise the first label is never rendered.
        q.enqueue(ctx(PhaseKey.SEARCHING_TEXTBOOK), 1L)
        assertNull(q.publishDue(1L))
        assertEquals("searching is still queued", 1, q.pendingCount)

        // Still too early.
        assertNull(q.publishDue(MIN_PHASE_DWELL_MS - 1))
        // Boundary: due.
        assertEquals(
            PhaseKey.SEARCHING_TEXTBOOK,
            q.publishDue(MIN_PHASE_DWELL_MS)?.phase,
        )
        assertEquals(PhaseKey.SEARCHING_TEXTBOOK, q.current?.phase)
        assertEquals(0, q.pendingCount)
    }

    @Test
    fun order_is_fifo_not_latest_wins() {
        val q = PhaseQueue()
        q.enqueue(ctx(PhaseKey.UNDERSTANDING), 0L)
        q.publishDue(0L)
        q.enqueue(ctx(PhaseKey.SEARCHING_TEXTBOOK), 0L)
        q.enqueue(ctx(PhaseKey.DRAFTING), 0L)

        assertEquals(
            PhaseKey.SEARCHING_TEXTBOOK,
            q.publishDue(MIN_PHASE_DWELL_MS)?.phase,
        )
        assertEquals(
            PhaseKey.DRAFTING,
            q.publishDue(MIN_PHASE_DWELL_MS * 2)?.phase,
        )
        assertNull(q.publishDue(MIN_PHASE_DWELL_MS * 3))
    }

    @Test
    fun duplicate_phase_is_collapsed() {
        val q = PhaseQueue()
        q.enqueue(ctx(PhaseKey.SEARCHING_TEXTBOOK), 0L)
        q.publishDue(0L)
        // Same step re-emitted: nothing new to show, nothing queued.
        assertTrue(!q.enqueue(ctx(PhaseKey.SEARCHING_TEXTBOOK), 10L))
        assertEquals(0, q.pendingCount)
    }

    @Test
    fun clear_drops_queue_so_nothing_surfaces_after_content() {
        val q = PhaseQueue()
        q.enqueue(ctx(PhaseKey.UNDERSTANDING), 0L)
        q.publishDue(0L)
        q.enqueue(ctx(PhaseKey.SEARCHING_TEXTBOOK), 1L)

        q.clear() // first token arrived
        assertNull(q.publishDue(MIN_PHASE_DWELL_MS * 10))
        assertNull(q.current)
        assertEquals(0, q.pendingCount)
    }

    @Test
    fun due_delay_is_zero_for_empty_queue_and_after_dwell() {
        val q = PhaseQueue()
        assertEquals(0L, q.dueDelayMs(0L))
        q.enqueue(ctx(PhaseKey.UNDERSTANDING), 0L)
        q.publishDue(0L)
        q.enqueue(ctx(PhaseKey.SEARCHING_TEXTBOOK), 0L)
        assertEquals(MIN_PHASE_DWELL_MS, q.dueDelayMs(0L))
        assertEquals(0L, q.dueDelayMs(MIN_PHASE_DWELL_MS + 5))
    }

    @Test
    fun context_change_with_same_step_is_a_new_phase() {
        // Answer Maker can re-emit SEARCHING_TEXTBOOK with a different
        // questionCount; that is genuinely new information for the student.
        val q = PhaseQueue()
        q.enqueue(PhaseContext(PhaseKey.SEARCHING_TEXTBOOK, Tool.ANSWER, 3, 1), 0L)
        q.publishDue(0L)
        q.enqueue(PhaseContext(PhaseKey.SEARCHING_TEXTBOOK, Tool.ANSWER, 3, 2), 0L)
        assertEquals(
            PhaseKey.SEARCHING_TEXTBOOK,
            q.publishDue(MIN_PHASE_DWELL_MS)?.phase,
        )
        assertEquals(2, q.current?.questionCount)
    }

    @Test
    fun dwell_is_perceptible_but_not_sluggish() {
        // Sanity bound: long enough to survive a frame + eye, short enough
        // that four phases never add more than ~2.6 s of label time.
        assertTrue(MIN_PHASE_DWELL_MS in 500L..700L)
    }
}
