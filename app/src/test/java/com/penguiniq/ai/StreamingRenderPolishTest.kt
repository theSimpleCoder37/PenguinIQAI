package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.STREAM_CARET
import com.penguiniq.ai.ui.markdown.hideUnmatchedEmphasis
import com.penguiniq.ai.ui.markdown.splitForStreaming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression pins for the streaming UX polish (Phase 31).
 *
 * The device recording showed a half-written `**Question` rendered literally,
 * and a first-delta blank frame because the renderer stripped the caret. These
 * tests keep the pure helpers honest; the Compose wiring is verified on device.
 */
class StreamingRenderPolishTest {

    @Test
    fun hides_unmatched_leading_bold_marker() {
        assertEquals("Question:", hideUnmatchedEmphasis("**Question:"))
    }

    @Test
    fun keeps_balanced_bold_markers() {
        assertEquals("**Question:**", hideUnmatchedEmphasis("**Question:**"))
        assertEquals(
            "**bold** and *ital",
            hideUnmatchedEmphasis("**bold** and *ital"),
        )
    }

    @Test
    fun hides_unmatched_mid_text_marker() {
        assertEquals("Some bold", hideUnmatchedEmphasis("Some **bold"))
    }

    @Test
    fun plain_text_is_untouched() {
        assertEquals("Why does motion exist?", hideUnmatchedEmphasis("Why does motion exist?"))
        assertEquals("", hideUnmatchedEmphasis(""))
    }

    @Test
    fun caret_survives_the_bold_fix() {
        assertEquals(
            "Question$STREAM_CARET",
            hideUnmatchedEmphasis("**Question$STREAM_CARET"),
        )
    }

    @Test
    fun streaming_tail_keeps_the_caret_for_rendering() {
        // AiRichText keeps the caret in the active tail; only copy/persist
        // paths strip it. This guards the first-delta blank frame.
        val (settled, active) = splitForStreaming("**Question:$STREAM_CARET")
        assertTrue(settled.isEmpty())
        assertTrue(active.endsWith(STREAM_CARET))
    }
}
