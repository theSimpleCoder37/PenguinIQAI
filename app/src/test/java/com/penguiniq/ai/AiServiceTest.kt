package com.penguiniq.ai

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Message
import com.penguiniq.ai.data.MessageRole
import com.penguiniq.ai.data.MockAi
import com.penguiniq.ai.data.MockAiService
import com.penguiniq.ai.data.Tool
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 9 seam tests — pure JVM. The reducer's `retry()` is Android-bound
 * (ViewModel) and stays out of unit tests by design; the mock never fails,
 * so retry is a documented manual-verification item only.
 */
class AiServiceTest {

    private fun fastService() = MockAiService(
        ttftMs = 10,
        tickMs = 1..1,
        chunkSize = 20..20,
    )

    // streamAnswer reassembles to exactly MockAi.replyFor for a fixed input
    @Test
    fun streamAnswer_collects_full_mock_reply() = runBlocking {
        val chunks = fastService().streamAnswer(
            Tool.ANSWER, "Explain Ohm's law?", "Physics", "Optics", BuddyMode.SIMPLE,
        ).toList()
        assertTrue(chunks.isNotEmpty())
        assertEquals(
            MockAi.replyFor(Tool.ANSWER, "Explain Ohm's law?", "Physics", "Optics", BuddyMode.SIMPLE),
            chunks.joinToString(""),
        )
    }

    // TTFT is honored: nothing arrives before the delay (loosely measured)
    @Test
    fun streamAnswer_first_emit_after_ttft() = runBlocking {
        val start = System.currentTimeMillis()
        fastService().streamAnswer(
            Tool.BUDDY, "abcd", "Biology", null, BuddyMode.SIMPLE,
        ).first()
        assertTrue(System.currentTimeMillis() - start >= 5)
    }

    // Image-flagged buddy path also streams its deterministic reply
    @Test
    fun streamAnswer_buddy_hinglish_deterministic() = runBlocking {
        val full = fastService().streamAnswer(
            Tool.BUDDY, "ab", "Biology", null, BuddyMode.HINGLISH,
        ).toList().joinToString("")
        assertEquals(MockAi.replyFor(Tool.BUDDY, "ab", "Biology", null, BuddyMode.HINGLISH), full)
    }

    // Exercise arrives as ONE chunk equal to exerciseGen
    @Test
    fun streamExercise_single_chunk_verbatim() = runBlocking {
        val chunks = fastService().streamExercise("Physics", "Laws of Motion").toList()
        assertEquals(1, chunks.size)
        assertEquals(MockAi.exerciseGen("Physics", "Laws of Motion"), chunks.first())
    }

    // Message.error shape: defaults null, copy/equals carry it
    @Test
    fun message_error_field_shape() {
        val m = Message(role = MessageRole.AI, text = "partial")
        assertNull(m.error)
        val failed = m.copy(pending = false, words = null, error = "Something went wrong")
        assertEquals("Something went wrong", failed.error)
        assertEquals("partial", failed.text)
        val cleared = failed.copy(pending = true, words = listOf("Thinking…"), error = null)
        assertNull(cleared.error)
    }
}
