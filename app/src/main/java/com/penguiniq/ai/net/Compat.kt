package com.penguiniq.ai.net

import com.penguiniq.ai.data.AiService
import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Tool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/*
 * Phase 1 — AiService compatibility facade (UI-free, no network calls).
 *
 * The existing `AiService` seam is preserved untouched for the screens and
 * ViewModel. New snapshot-based implementations expose [StreamingFacade];
 * these bridges translate between the two without leaking provider DTOs
 * into UI state:
 *
 * - [StreamingFacade.asAiService] lets a new implementation serve the
 *   CURRENT ViewModel with identical semantics (delta chunks, streamed
 *   exercise deltas, cancellation propagation, typed errors, empty-output
 *   guard).
 * - [LegacyAiServiceBridge] lets the current MockAiService serve NEW
 *   snapshot-based callers during the transition.
 */

/** Snapshot-based generation facade. Implemented by real providers later. */
interface StreamingFacade {
    fun streamAnswer(snapshot: RequestSnapshot): Flow<GenerationEvent>
    fun streamExercise(snapshot: RequestSnapshot): Flow<GenerationEvent>
}

/** Typed failure crossing the legacy String-chunk seam as an exception. */
class BridgedFailure(val failure: NetworkFailure) : Exception(failure.code)

/**
 * Exposes a [StreamingFacade] through the legacy [AiService] interface.
 * Failed events surface as [BridgedFailure] (the ViewModel already maps
 * exceptions to its error state); blank completions surface as
 * [NetworkFailure.EmptyGeneration] instead of a false success.
 */
fun StreamingFacade.asAiService(): AiService = object : AiService {
    override suspend fun streamAnswer(
        tool: Tool,
        question: String,
        subject: String,
        chapter: String?,
        mode: BuddyMode,
    ): Flow<String> = flow {
        var sawTerminal = false
        streamAnswer(
            RequestSnapshot(
                requestId = newRequestId(),
                tool = tool,
                query = question,
                subject = subject,
                chapter = chapter,
                buddyMode = mode,
                attachment = null,
                conversation = emptyList(),
                providerId = "",
                configVersion = "",
                createdAtMs = System.currentTimeMillis(),
            ),
        ).collect { event ->
            when (event) {
                is GenerationEvent.Started -> Unit
                is GenerationEvent.Delta -> emit(event.delta)
                is GenerationEvent.Completed -> {
                    sawTerminal = true
                    val empty = requireNonEmpty(event.result)
                    if (empty != null) throw BridgedFailure(empty)
                }
                is GenerationEvent.Failed -> {
                    sawTerminal = true
                    throw BridgedFailure(event.failure)
                }
                is GenerationEvent.Cancelled -> {
                    sawTerminal = true
                    throw CancellationException("cancelled: ${event.requestId}")
                }
                // Batch 5A Phase B: this legacy String-chunk bridge does not
                // surface phases — the AiService contract is plain chunks.
                // The modern facade emits Phase directly; callers on this
                // path simply ignore them.
                is GenerationEvent.Phase -> Unit
            }
        }
        if (!sawTerminal) throw BridgedFailure(NetworkFailure.EmptyGeneration(requestId = null))
    }

    override suspend fun streamExercise(subject: String, chapter: String): Flow<String> = flow {
        var sawTerminal = false
        streamExercise(
            RequestSnapshot(
                requestId = newRequestId(),
                tool = Tool.EXERCISE,
                query = "",
                subject = subject,
                chapter = chapter,
                buddyMode = BuddyMode.SIMPLE,
                attachment = null,
                conversation = emptyList(),
                providerId = "",
                configVersion = "",
                createdAtMs = System.currentTimeMillis(),
            ),
        ).collect { event ->
            when (event) {
                is GenerationEvent.Started -> Unit
                is GenerationEvent.Delta -> emit(event.delta)
                is GenerationEvent.Completed -> {
                    sawTerminal = true
                    val empty = requireNonEmpty(event.result)
                    if (empty != null) throw BridgedFailure(empty)
                    emit(event.result.text)
                }
                is GenerationEvent.Failed -> {
                    sawTerminal = true
                    throw BridgedFailure(event.failure)
                }
                is GenerationEvent.Cancelled -> {
                    sawTerminal = true
                    throw CancellationException("cancelled: ${event.requestId}")
                }
                // Batch 5A Phase B: no-op (see streamAnswer above).
                is GenerationEvent.Phase -> Unit
            }
        }
        if (!sawTerminal) throw BridgedFailure(NetworkFailure.EmptyGeneration(requestId = null))
    }
}

/**
 * Serves snapshot-based callers from a legacy [AiService] (e.g. the mock
 * during transition). Cancellation from the caller propagates to the
 * underlying chunk flow and is observed as [GenerationEvent.Cancelled].
 */
class LegacyAiServiceBridge(private val service: AiService) : StreamingFacade {
    override fun streamAnswer(snapshot: RequestSnapshot): Flow<GenerationEvent> = flow {
        val requestId = snapshot.requestId
        emit(GenerationEvent.Started(requestId))
        try {
            val full = StringBuilder()
            service.streamAnswer(
                snapshot.tool,
                snapshot.query,
                snapshot.subject,
                snapshot.chapter,
                snapshot.buddyMode,
            ).collect { chunk ->
                full.append(chunk)
                emit(GenerationEvent.Delta(requestId, chunk))
            }
            val result = GenerationResult(
                requestId = requestId,
                text = full.toString(),
                citations = emptyList(),
                providerId = snapshot.providerId,
                responseBytes = full.length.toLong(),
            )
            val empty = requireNonEmpty(result)
            if (empty != null) {
                emit(GenerationEvent.Failed(requestId, empty))
            } else {
                emit(GenerationEvent.Completed(requestId, result))
            }
        } catch (e: CancellationException) {
            emit(GenerationEvent.Cancelled(requestId))
            throw e
        } catch (e: BridgedFailure) {
            emit(GenerationEvent.Failed(requestId, e.failure))
        } catch (e: Exception) {
            emit(GenerationEvent.Failed(requestId, NetworkFailure.Unknown(requestId, providerId = snapshot.providerId)))
        }
    }

    override fun streamExercise(snapshot: RequestSnapshot): Flow<GenerationEvent> = flow {
        val requestId = snapshot.requestId
        emit(GenerationEvent.Started(requestId))
        try {
            val full = StringBuilder()
            service.streamExercise(snapshot.subject, snapshot.chapter ?: "").collect { chunk ->
                full.append(chunk)
                emit(GenerationEvent.Delta(requestId, chunk))
            }
            val result = GenerationResult(
                requestId = requestId,
                text = full.toString(),
                citations = emptyList(),
                providerId = snapshot.providerId,
                responseBytes = full.length.toLong(),
            )
            val empty = requireNonEmpty(result)
            if (empty != null) {
                emit(GenerationEvent.Failed(requestId, empty))
            } else {
                emit(GenerationEvent.Completed(requestId, result))
            }
        } catch (e: CancellationException) {
            emit(GenerationEvent.Cancelled(requestId))
            throw e
        } catch (e: BridgedFailure) {
            emit(GenerationEvent.Failed(requestId, e.failure))
        } catch (e: Exception) {
            emit(GenerationEvent.Failed(requestId, NetworkFailure.Unknown(requestId, providerId = snapshot.providerId)))
        }
    }
}
