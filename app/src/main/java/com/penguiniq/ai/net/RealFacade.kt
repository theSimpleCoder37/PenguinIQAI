package com.penguiniq.ai.net

import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.data.Tool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.Call

/*
 * Phase 7 — Production StreamingFacade (real Gemini + real Supabase).
 *
 * Implements the existing StreamingFacade interface unchanged. Per request:
 * flags gate -> class guard (11 only) -> chapter mapping -> validation ->
 * engine path (AnswerMaker.streamAnswers single-question, LearnerBuddy.turn
 * bridged non-streaming, ExerciseMaker.generate single Completed).
 * Typed NetworkFailure is never stringified here; it crosses as
 * GenerationEvent.Failed (the Compat bridge raises BridgedFailure).
 *
 * Clients are built per request from RemoteConfigManager.current so a
 * fetched provider catalog applies without an app restart. One shared
 * OkHttp lifetime (PenguinHttp.client) is reused; screens never see keys.
 *
 * Buddy turns stream real deltas (Phase 10); this facade keeps one working
 * BuddyState copy that the ViewModel swaps per active Buddy session and
 * persists to Room on every successful turn.
 */
class RealStreamingFacade(
    private val credentialStore: CredentialStore,
    private val remoteConfig: RemoteConfigManager,
    private val supabase: SupabaseClient,
    private val providerId: String = DEFAULT_PROVIDER_ID,
    private val calls: Call.Factory = PenguinHttp.client,
) : StreamingFacade {

    /** Working Buddy state; the ViewModel swaps this per active Buddy session. */
    var buddyState: BuddyState = BuddyState()
        private set

    /**
     * Phase 8: notes from the last Answer request (parse caps + context
     * trim). Set synchronously during streamAnswer collection; the ViewModel
     * reads it after collect to toast e.g. the 10-question limit.
     */
    var lastAnswerNotes: List<ParseNote> = emptyList()
        private set

    fun setBuddyState(state: BuddyState) {
        buddyState = state
    }

    private fun providerConfig(requestId: String?): ProviderConfig {
        val configs = remoteConfig.current.providerConfigs()
        return configs[providerId]
            ?: throw BridgedFailure(
                NetworkFailure.UnsupportedProviderCapability(requestId, "generation", providerId = providerId),
            )
    }

    private fun prompts(): PromptProvider =
        PromptProvider { key -> remoteConfig.current.promptText(key) }

    private fun clients(requestId: String?): Pair<GeminiClient, RetrievalEngine> {
        val config = providerConfig(requestId)
        val gemini = GeminiClient(
            calls = calls,
            keyProvider = credentialStore.geminiKeyProvider(providerId),
            baseUrl = config.baseUrl,
            model = config.generationModelId,
            providerId = providerId,
        )
        return gemini to RetrievalEngine(gemini, supabase)
    }

    private fun gateTool(tool: Tool, requestId: String?) {
        if (!remoteConfig.current.payload.flags.isToolEnabled(tool)) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "tool disabled"))
        }
    }

    /**
     * Phase 9 — one vision analysis for an attached image (never more than
     * one per request; callers reuse the result across N questions). Returns
     * the ImageAnalysisResult contract (failure set instead of throwing so
     * callers map it to a terminal Failed event).
     */
    private suspend fun describeImage(
        ref: AttachmentRef,
        gemini: GeminiClient,
        requestId: String,
    ): ImageAnalysisResult {
        when (val read = readAttachmentBytes(ref.filePath)) {
            is ImageBytes.TooLarge -> return ImageAnalysisResult(
                requestId, ref.name, null, null,
                NetworkFailure.Validation(requestId, "image too large"),
            )
            is ImageBytes.Unreadable -> return ImageAnalysisResult(
                requestId, ref.name, null, null,
                NetworkFailure.UnsupportedImage(requestId, "unreadable image", providerId = providerId),
            )
            is ImageBytes.UnsupportedType -> return ImageAnalysisResult(
                requestId, ref.name, null, null,
                NetworkFailure.UnsupportedImage(requestId, "unsupported image type", providerId = providerId),
            )
            is ImageBytes.Ok -> {
                try {
                    val desc = gemini.analyzeImage(read.bytes, read.mimeType, requestId)
                    return ImageAnalysisResult(requestId, ref.name, desc, read.mimeType, null)
                } catch (e: BridgedFailure) {
                    return ImageAnalysisResult(requestId, ref.name, null, read.mimeType, e.failure)
                }
            }
        }
    }

    /** Phase 9 vision capability gate: throws before any image work (zero network). */
    private fun gateVision(requestId: String?) {
        val caps = providerConfig(requestId).capabilities
        if (!caps.contains(ProviderCapability.VISION)) {
            throw BridgedFailure(
                NetworkFailure.UnsupportedProviderCapability(requestId, VISION_CAPABILITY, providerId = providerId),
            )
        }
    }

    override fun streamAnswer(snapshot: RequestSnapshot): Flow<GenerationEvent> = flow {
        val id = snapshot.requestId
        emit(GenerationEvent.Started(id))
        try {
            gateTool(snapshot.tool, id)
            val (gemini, retrieval) = clients(id)
            val promptProvider = prompts()
            when (snapshot.tool) {
                Tool.EXERCISE -> throw BridgedFailure(
                    NetworkFailure.Validation(id, "exercise requires a chapter"),
                )
                Tool.ANSWER -> {
                    val chapterNum = chapterNumberOf(snapshot.subject, snapshot.chapter)
                    val validation = validateToolRequest(
                        tool = Tool.ANSWER,
                        query = snapshot.query,
                        subject = snapshot.subject,
                        chapter = snapshot.chapter,
                        attachment = snapshot.attachment?.let { AttachImage(it.name, it.filePath) },
                        requestId = id,
                    )
                    if (validation != null) throw BridgedFailure(validation)
                    // Phase 9: exactly one vision analysis per request (zero
                    // network when the catalog disables vision).
                    var description: String? = null
                    if (snapshot.attachment != null) {
                        gateVision(id)
                        val analysis = describeImage(snapshot.attachment, gemini, id)
                        if (analysis.failure != null) throw BridgedFailure(analysis.failure)
                        description = analysis.description?.trim()?.takeIf { it.isNotEmpty() }
                            ?: throw BridgedFailure(
                                NetworkFailure.UnsupportedImage(id, "empty description", providerId = providerId),
                            )
                    }
                    // Phase 8: deterministic parse (caps applied) → per-question
                    // retrieval → ONE combined streaming generation. Image-only
                    // sends (blank text) use the description as the question.
                    val questions: List<ParsedQuestion>
                    if (snapshot.query.isBlank()) {
                        lastAnswerNotes = emptyList()
                        questions = listOf(
                            ParsedQuestion(
                                null,
                                description ?: throw BridgedFailure(
                                    NetworkFailure.Validation(id, "empty question with no image"),
                                ),
                            ),
                        )
                    } else {
                        val parsed = parseQuestions(snapshot.query)
                        if (parsed.questions.isEmpty()) {
                            throw BridgedFailure(NetworkFailure.Validation(id, "empty question with no image"))
                        }
                        lastAnswerNotes = parsed.notes
                        questions = parsed.questions
                    }
                    val maker = AnswerMaker(retrieval, gemini, promptProvider)
                    var sawTerminal = false
                    try {
                        maker.streamCombined(
                            subject = snapshot.subject,
                            classNumber = 11,
                            questions = questions,
                            chapter = chapterNum,
                            imageDescription = description,
                            parseNotes = lastAnswerNotes,
                            requestId = id,
                        ).collect { event ->
                            when (event) {
                                is AnswerMaker.CombinedEvent.Started -> {
                                    lastAnswerNotes = event.notes
                                }
                                is AnswerMaker.CombinedEvent.Delta ->
                                    emit(GenerationEvent.Delta(id, event.delta))
                                is AnswerMaker.CombinedEvent.Completed -> {
                                    sawTerminal = true
                                    val result = GenerationResult(
                                        requestId = id,
                                        text = event.answer.displayText,
                                        citations = event.answer.citations.map { it.toCitation() },
                                        providerId = providerId,
                                        responseBytes = event.answer.displayText.length.toLong(),
                                    )
                                    val empty = requireNonEmpty(result)
                                    if (empty != null) emit(GenerationEvent.Failed(id, empty))
                                    else emit(GenerationEvent.Completed(id, result))
                                }
                                is AnswerMaker.CombinedEvent.Failed -> {
                                    sawTerminal = true
                                    emit(GenerationEvent.Failed(id, event.failure))
                                }
                                is AnswerMaker.CombinedEvent.Cancelled -> {
                                    sawTerminal = true
                                    emit(GenerationEvent.Cancelled(id))
                                    throw CancellationException("cancelled: $id")
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        if (!sawTerminal) emit(GenerationEvent.Cancelled(id))
                        throw e
                    } catch (e: BridgedFailure) {
                        if (!sawTerminal) emit(GenerationEvent.Failed(id, e.failure))
                    } catch (e: IllegalStateException) {
                        if (!sawTerminal) {
                            emit(GenerationEvent.Failed(id, NetworkFailure.RemoteConfigInvalid(id, "missing prompt")))
                        }
                    } catch (e: IllegalArgumentException) {
                        if (!sawTerminal) {
                            emit(GenerationEvent.Failed(id, NetworkFailure.Validation(id, e.message ?: "invalid request")))
                        }
                    }
                    if (!sawTerminal) {
                        emit(GenerationEvent.Failed(id, NetworkFailure.EmptyGeneration(id, providerId = providerId)))
                    }
                }
                Tool.BUDDY -> {
                    val chapterNum = chapterNumberOf(snapshot.subject, snapshot.chapter)
                    val chapterArg = if (snapshot.chapter == null) ChapterArg.Clear
                    else chapterNum?.let { ChapterArg.Value(it) }
                        ?: throw BridgedFailure(NetworkFailure.Validation(id, "unknown chapter for subject"))
                    val buddy = LearnerBuddy(retrieval, gemini, promptProvider)
                    try {
                        // Phase 9: one vision analysis per turn; image-only
                        // turns ask about the description itself.
                        var description: String? = null
                        if (snapshot.attachment != null) {
                            gateVision(id)
                            val analysis = describeImage(snapshot.attachment, gemini, id)
                            if (analysis.failure != null) throw BridgedFailure(analysis.failure)
                            description = analysis.description?.trim()?.takeIf { it.isNotEmpty() }
                                ?: throw BridgedFailure(
                                    NetworkFailure.UnsupportedImage(id, "empty description", providerId = providerId),
                                )
                        }
                        val effectiveQuery = snapshot.query.trim().takeIf { it.isNotEmpty() }
                            ?: description?.takeIf { it.isNotBlank() }
                            ?: throw BridgedFailure(NetworkFailure.Validation(id, "empty question with no image"))
                        // Phase 10: real streaming turn (deltas forwarded);
                        // state commits only on Completed inside the engine.
                        var sawTerminal = false
                        buddy.streamTurn(
                            query = effectiveQuery,
                            subject = snapshot.subject,
                            state = buddyState,
                            classNumber = 11,
                            chapter = chapterArg,
                            language = snapshot.buddyMode,
                            imageDescription = description,
                            requestId = id,
                        ).collect { event ->
                            when (event) {
                                is LearnerBuddy.BuddyStreamEvent.Started -> Unit
                                is LearnerBuddy.BuddyStreamEvent.Delta ->
                                    emit(GenerationEvent.Delta(id, event.delta))
                                is LearnerBuddy.BuddyStreamEvent.Completed -> {
                                    sawTerminal = true
                                    buddyState = event.result.state
                                    val genResult = GenerationResult(
                                        requestId = id,
                                        text = event.result.rawAnswer,
                                        citations = event.result.citations.map { it.toCitation() },
                                        providerId = providerId,
                                        responseBytes = event.result.rawAnswer.length.toLong(),
                                    )
                                    val empty = requireNonEmpty(genResult)
                                    if (empty != null) emit(GenerationEvent.Failed(id, empty))
                                    else emit(GenerationEvent.Completed(id, genResult))
                                }
                                is LearnerBuddy.BuddyStreamEvent.Failed -> {
                                    sawTerminal = true
                                    emit(GenerationEvent.Failed(id, event.failure))
                                }
                                is LearnerBuddy.BuddyStreamEvent.Cancelled -> {
                                    sawTerminal = true
                                    emit(GenerationEvent.Cancelled(id))
                                    throw CancellationException("cancelled: $id")
                                }
                            }
                        }
                        if (!sawTerminal) {
                            emit(GenerationEvent.Failed(id, NetworkFailure.EmptyGeneration(id, providerId = providerId)))
                        }
                    } catch (e: CancellationException) {
                        emit(GenerationEvent.Cancelled(id))
                        throw e
                    } catch (e: BridgedFailure) {
                        emit(GenerationEvent.Failed(id, e.failure))
                    } catch (e: IllegalArgumentException) {
                        emit(GenerationEvent.Failed(id, NetworkFailure.Validation(id, e.message ?: "invalid request")))
                    } catch (e: IllegalStateException) {
                        emit(GenerationEvent.Failed(id, NetworkFailure.RemoteConfigInvalid(id, "missing prompt")))
                    }
                }
            }
        } catch (e: CancellationException) {
            emit(GenerationEvent.Cancelled(snapshot.requestId))
            throw e
        } catch (e: BridgedFailure) {
            emit(GenerationEvent.Failed(snapshot.requestId, e.failure))
        } catch (e: Exception) {
            emit(
                GenerationEvent.Failed(
                    snapshot.requestId,
                    NetworkFailure.Unknown(snapshot.requestId, providerId = providerId),
                ),
            )
        }
    }

    override fun streamExercise(snapshot: RequestSnapshot): Flow<GenerationEvent> = flow {
        val id = snapshot.requestId
        emit(GenerationEvent.Started(id))
        try {
            gateTool(Tool.EXERCISE, id)
            val (gemini, retrieval) = clients(id)
            val chapterNum = chapterNumberOf(snapshot.subject, snapshot.chapter)
                ?: throw BridgedFailure(NetworkFailure.Validation(id, "exercise requires a chapter"))
            val validation = validateToolRequest(
                tool = Tool.EXERCISE,
                query = snapshot.query,
                subject = snapshot.subject,
                chapter = snapshot.chapter,
                attachment = null,
                requestId = id,
            )
            if (validation != null) throw BridgedFailure(validation)
            val maker = ExerciseMaker(retrieval, gemini, prompts())
            try {
                val set = maker.generate(snapshot.subject, chapterNum, classNumber = 11, requestId = id)
                val result = GenerationResult(
                    requestId = id,
                    text = set.rawQuestions,
                    citations = set.citations.map { it.toCitation() },
                    providerId = providerId,
                    responseBytes = set.rawQuestions.length.toLong(),
                )
                val empty = requireNonEmpty(result)
                if (empty != null) emit(GenerationEvent.Failed(id, empty))
                else emit(GenerationEvent.Completed(id, result))
            } catch (e: CancellationException) {
                emit(GenerationEvent.Cancelled(id))
                throw e
            } catch (e: BridgedFailure) {
                emit(GenerationEvent.Failed(id, e.failure))
            } catch (e: IllegalStateException) {
                emit(GenerationEvent.Failed(id, NetworkFailure.RemoteConfigInvalid(id, "missing prompt")))
            }
        } catch (e: CancellationException) {
            emit(GenerationEvent.Cancelled(snapshot.requestId))
            throw e
        } catch (e: BridgedFailure) {
            emit(GenerationEvent.Failed(snapshot.requestId, e.failure))
        } catch (e: Exception) {
            emit(
                GenerationEvent.Failed(
                    snapshot.requestId,
                    NetworkFailure.Unknown(snapshot.requestId, providerId = providerId),
                ),
            )
        }
    }

    private fun SourceCitation.toCitation(): Citation = Citation(
        citationId = citationId,
        unitId = unitId,
        chapter = null,
        section = section,
        pageStart = pageStart,
        pageEnd = pageEnd,
    )
}
