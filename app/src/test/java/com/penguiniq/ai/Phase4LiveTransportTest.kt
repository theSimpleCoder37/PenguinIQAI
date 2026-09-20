package com.penguiniq.ai

import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.MAX_GENERATION_CHARS
import com.penguiniq.ai.net.PenguinHttp
import com.penguiniq.ai.net.terminalOutcome
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Phase 4 deliberate live path — runs ONLY when GEMINI_TEST_KEY is present,
 * otherwise skipped (NOT RUN). Short non-sensitive probes: one embedding,
 * one generation, one stream. Asserts shapes/sizes only, never bodies.
 */
class Phase4LiveTransportTest {

    private fun liveClient(): GeminiClient {
        val key = System.getenv("GEMINI_TEST_KEY")
        assumeTrue("live Gemini check skipped: GEMINI_TEST_KEY absent", !key.isNullOrBlank())
        return GeminiClient(
            calls = PenguinHttp.client,
            keyProvider = KeyProvider { key },
            baseUrl = "https://generativelanguage.googleapis.com",
            model = "gemini-3.5-flash-lite",
            providerId = "gemini",
        )
    }

    @Test
    fun live_embed_returns_768_nonzero() = runBlocking {
        val values = liveClient().embedQuery("photosynthesis light reaction", requestId = "live-embed")
        assertEquals(768, values.size)
        assertTrue(values.any { it != 0f })
    }

    @Test
    fun live_generate_returns_nonempty() = runBlocking {
        val result = liveClient().generateText("Reply with exactly: OK", requestId = "live-gen")
        assertTrue(result.isNonEmpty)
        assertTrue(result.text.length < MAX_GENERATION_CHARS)
    }

    @Test
    fun live_stream_reassembles_single_terminal() = runBlocking {
        val events = liveClient().streamText("Reply with exactly: OK", requestId = "live-stream").toList()
        assertTrue(events.first() is GenerationEvent.Started)
        assertTrue(events.filterIsInstance<GenerationEvent.Delta>().isNotEmpty())
        val terminals = events.filter { it.isTerminal }
        assertEquals(1, terminals.size)
        assertTrue(terminals.single() is GenerationEvent.Completed)
        assertTrue((terminals.single() as GenerationEvent.Completed).result.isNonEmpty)
    }
}
