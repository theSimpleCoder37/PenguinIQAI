package com.penguiniq.ai.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/*
 * AiService — the single seam a real Gemini/RAG backend plugs into (Phase 9).
 *
 * The ViewModel consumes ONLY this interface for generation. `MockAiService` is the
 * current implementation (owns the §7 action 17 timing: TTFT 1200 ms, 1–2 chars per
 * 15–25 ms tick). A real backend later becomes a second implementation, injected via
 * a ViewModel factory at that time — no UI or reducer changes needed. `MockAi`
 * itself is unchanged (pure deterministic text builders).
 */
interface AiService {
    /** Emits incremental text chunks (NOT cumulative). Completes when done. */
    suspend fun streamAnswer(
        tool: Tool,
        question: String,
        subject: String,
        chapter: String?,
        mode: BuddyMode,
    ): Flow<String>

    /** Exercise arrives as ONE chunk after the TTFT (parity with today). */
    suspend fun streamExercise(subject: String, chapter: String): Flow<String>
}

class MockAiService(
    private val ttftMs: Long = 1200,          // §7 action 17 — exact spec value
    private val tickMs: IntRange = 15..25,
    private val chunkSize: IntRange = 1..2,
) : AiService {

    override suspend fun streamAnswer(
        tool: Tool,
        question: String,
        subject: String,
        chapter: String?,
        mode: BuddyMode,
    ): Flow<String> = flow {
        delay(ttftMs) // TTFT — waiting words show meanwhile
        val reply = MockAi.replyFor(tool, question, subject, chapter, mode)
        var emitted = 0
        while (emitted < reply.length) {
            val n = chunkSize.random().coerceIn(1, reply.length - emitted)
            emit(reply.substring(emitted, emitted + n))
            emitted += n
            if (emitted < reply.length) delay(tickMs.random().toLong())
        }
    }

    override suspend fun streamExercise(subject: String, chapter: String): Flow<String> = flow {
        delay(ttftMs)
        emit(MockAi.exerciseGen(subject, chapter))
    }
}
