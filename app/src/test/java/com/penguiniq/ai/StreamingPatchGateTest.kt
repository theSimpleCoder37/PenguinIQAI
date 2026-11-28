package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.STREAM_CARET
import com.penguiniq.ai.ui.screens.bottomFollowDeltaPx
import com.penguiniq.ai.ui.screens.isAtListEnd
import com.penguiniq.ai.ui.state.StreamingPatchGate
import com.penguiniq.ai.ui.state.buildStreamingPatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingPatchGateTest {

    @Test
    fun coalescesBurstToAtMostOneSnapshotPerInterval() {
        val gate = StreamingPatchGate(minIntervalNanos = 16_000_000L)
        var emitted = 0
        repeat(100) {
            if (gate.tryEmit(0L)) emitted++
        }
        assertEquals(1, emitted)
    }

    @Test
    fun emitsAgainAtTheIntervalBoundary() {
        val gate = StreamingPatchGate(minIntervalNanos = 16_000_000L)
        assertTrue(gate.tryEmit(0L))
        assertFalse(gate.tryEmit(15_999_999L))
        assertTrue(gate.tryEmit(16_000_000L))
    }

    @Test
    fun forceBypassesTheIntervalAndStampsTheGate() {
        val gate = StreamingPatchGate(minIntervalNanos = 16_000_000L)
        assertTrue(gate.tryEmit(0L))
        assertTrue(gate.tryEmit(1L, force = true))
        assertFalse(gate.tryEmit(2L))
        assertTrue(gate.tryEmit(16_000_001L))
    }

    @Test
    fun markEmittedStartsANewWindow() {
        val gate = StreamingPatchGate(minIntervalNanos = 16_000_000L)
        assertTrue(gate.tryEmit(0L))
        gate.markEmitted(5_000_000L)
        assertFalse(gate.tryEmit(20_999_999L))
        assertTrue(gate.tryEmit(21_000_000L))
    }

    @Test
    fun patchStringAddsCaretOnlyWhenRequested() {
        val builder = StringBuilder("answer")
        assertEquals("answer", buildStreamingPatch(builder, caret = false))
        assertEquals("answer" + STREAM_CARET, buildStreamingPatch(builder, caret = true))
    }

    @Test
    fun bottomFollowDeltaOnlyMovesForContentBelowTheViewport() {
        assertEquals(0, bottomFollowDeltaPx(0))
        assertEquals(0, bottomFollowDeltaPx(24))
        assertEquals(12, bottomFollowDeltaPx(-12))
    }

    @Test
    fun tallLastItemIsNotMisreadAsAtBottom() {
        // The old gap-only formula returned true here even though the student
        // had scrolled to the top of a tall answer.
        assertFalse(isAtListEnd(totalItems = 3, lastVisibleIndex = 2, canScrollForward = true))
        assertTrue(isAtListEnd(totalItems = 3, lastVisibleIndex = 2, canScrollForward = false))
        assertFalse(isAtListEnd(totalItems = 3, lastVisibleIndex = 1, canScrollForward = false))
        assertTrue(isAtListEnd(totalItems = 0, lastVisibleIndex = null, canScrollForward = false))
    }
}