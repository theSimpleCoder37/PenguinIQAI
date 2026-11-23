package com.penguiniq.ai.net

/*
 * Phase 1 — Generation contracts (provider-neutral, UI-free).
 *
 * Streaming semantics preserved from the AiService seam: Answer/Buddy emit
 * incremental non-cumulative deltas; Exercise emits one complete result.
 * Prompt TEXT never lives here — only a prompt ID referencing the immutable
 * bundled prompt files.
 */

/** Generation input assembled from a request snapshot plus retrieved context. */
data class GenerationRequest(
    val snapshot: RequestSnapshot,
    /** Ranked context units (may be empty for Exercise Maker: SQL, no search). */
    val contextUnits: List<RetrievedUnit>,
    /** Immutable prompt reference, e.g. "answer-maker". Never the prompt text. */
    val promptId: String,
    /** Recent conversation turns for Buddy continuity (empty for Answer/Exercise). */
    val conversation: List<ConversationMessage> = emptyList(),
    /** Optional image analysis backing a multimodal turn. */
    val image: ImageAnalysisResult? = null,
)

/**
 * Stream lifecycle. Terminal states (Completed / Failed / Cancelled) are
 * mutually exclusive: the first terminal event wins, later ones are ignored.
 */
sealed class GenerationEvent {
    abstract val requestId: String

    data class Started(override val requestId: String) : GenerationEvent()

    /** Incremental non-cumulative text chunk. */
    data class Delta(override val requestId: String, val delta: String) : GenerationEvent()

    data class Completed(override val requestId: String, val result: GenerationResult) : GenerationEvent()

    data class Failed(override val requestId: String, val failure: NetworkFailure) : GenerationEvent()

    data class Cancelled(override val requestId: String) : GenerationEvent()

    /**
     * Batch 5A Phase B: contextual status event. One at a time. Carries no
     * text — just what step is currently executing. Emitted before the first
     * Delta; superseded by streaming text once it starts. Not a terminal
     * state — does not affect isTerminal.
     */
    data class Phase(
        override val requestId: String,
        val context: PhaseContext,
    ) : GenerationEvent()

    val isTerminal: Boolean
        get() = this is Completed || this is Failed || this is Cancelled
}

/** Final generation output with its supporting citations. */
data class GenerationResult(
    val requestId: String,
    val text: String,
    val citations: List<Citation>,
    val providerId: String,
    /** Redacted size metric only (bytes of the response). */
    val responseBytes: Long,
) {
    /** Blank output is never a successful answer (see [requireNonEmpty]). */
    val isNonEmpty: Boolean
        get() = text.isNotBlank()
}

/**
 * Returns an [NetworkFailure.EmptyGeneration] when [result] carries no usable
 * text, null otherwise. Empty successful output must not be treated as a
 * successful answer.
 */
fun requireNonEmpty(result: GenerationResult): NetworkFailure.EmptyGeneration? =
    if (result.isNonEmpty) null else NetworkFailure.EmptyGeneration(result.requestId, providerId = result.providerId)

/**
 * First terminal event in emission order, or null if the stream is still
 * open. A Cancelled stream can never later resolve to Completed: the first
 * terminal wins, so cancellation cannot become success.
 */
fun terminalOutcome(events: List<GenerationEvent>): GenerationEvent? =
    events.firstOrNull { it.isTerminal }

/** Provider-neutral image analysis backing multimodal turns. */
data class ImageAnalysisResult(
    val requestId: String,
    val imageName: String,
    /** Short description/OCR summary. Never raw image bytes. */
    val description: String?,
    val mimeType: String?,
    val failure: NetworkFailure?,
) {
    val isSupported: Boolean
        get() = failure == null
}
