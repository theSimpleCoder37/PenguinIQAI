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
    // Batch 5A: shared usage tracker, forwarded to every GeminiClient the
    // facade builds per request. Null in existing tests (unchanged).
    private val usageTracker: UsageTracker? = null,
    // Gemini waterfall: persisted per-key model health + live model callback.
    private val modelHealthStore: ModelHealthStore? = null,
    private val onGeminiModelSelected: ((String) -> Unit)? = null,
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

    /** Model that produced the last diagram-retry SVG (label honesty). */
    var lastDiagramRetryModelId: String? = null
        private set

    fun setBuddyState(state: BuddyState) {
        buddyState = state
    }

    private fun providerConfig(requestId: String?): ProviderConfig {
        // F-01: a disabled provider must never be selected. Remote Config can
        // keep a provider entry for rollback, so presence alone is not consent.
        val provider = remoteConfig.current.payload.providers
            .firstOrNull { it.providerId == providerId }
            ?: throw BridgedFailure(
                NetworkFailure.UnsupportedProviderCapability(requestId, "generation", providerId = providerId),
            )
        if (!provider.enabled) {
            throw BridgedFailure(
                NetworkFailure.UnsupportedProviderCapability(requestId, "generation", providerId = providerId),
            )
        }
        return provider.toProviderConfig()
    }

    /** F-01: retrieval is a hard dependency of the grounded answer contract. */
    private fun gateRetrieval(requestId: String) {
        if (!remoteConfig.current.payload.flags.retrievalEnabled) {
            throw BridgedFailure(
                NetworkFailure.UnsupportedProviderCapability(
                    requestId,
                    "retrieval",
                    providerId = providerId,
                ),
            )
        }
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
            usageTracker = usageTracker,
            fallbackModels = config.fallbackModels,
            modelHealthStore = modelHealthStore,
            onModelSelected = onGeminiModelSelected,
        )
        return gemini to RetrievalEngine(gemini, supabase)
    }

    private fun gateTool(tool: Tool, requestId: String?) {
        if (!remoteConfig.current.payload.flags.isToolEnabled(tool)) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "tool disabled"))
        }
    }

    /**
     * Batch 5A Phase B2: builds one contextual phase event.
     *
     * Emission lives HERE (not inside the engines) because the facade already
     * holds every input PhaseContext needs — resolved chapter number, parsed
     * question count, attachment presence. Keeping it here also avoids adding
     * a Phase subtype to CombinedEvent / BuddyStreamEvent / ExerciseStreamEvent,
     * which would break their exhaustive `when` collectors for no benefit.
     *
     * Not emitted in B2: RECALLING (the anchor-assist decision happens inside
     * LearnerBuddy.resolveTurn and is not surfaced to the facade) and FINALIZING
     * (Completed is followed immediately by the terminal patch, so it would
     * never be visible). Both need engine-side work, tracked separately.
     */
    private fun phaseEvent(
        requestId: String,
        tool: Tool,
        key: PhaseKey,
        chapterNo: Int? = null,
        questionCount: Int = 1,
        imageAttached: Boolean = false,
    ): GenerationEvent.Phase = GenerationEvent.Phase(
        requestId = requestId,
        context = PhaseContext(
            phase = key,
            tool = tool,
            chapterNo = chapterNo,
            questionCount = questionCount,
            imageAttached = imageAttached,
        ),
    )

    /**
     * Batch 5A: resolves a client for the TITLE job. Uses the "gemma" provider
     * when it's present + enabled; null otherwise (caller falls back to the
     * truncation title). Not counted against the user-facing Gemini RPD —
     * `usageTracker = null` on purpose so the usage card reflects only real
     * answer/exercise requests. Gemma has its own daily budget that we don't
     * currently surface.
     */
    private fun titleClient(): GeminiClient? {
        val cfg = try {
            remoteConfig.current.providerConfigs()["gemma"]
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Diagnostic (Batch 5A debug): reason config lookup failed.
            DiagnosticLog.log { "[SessionTitle] titleClient: config lookup threw ${e::class.simpleName}: ${e.message}" }
            return null
        }
        if (cfg == null) {
            // Diagnostic: gemma entry absent from the active payload.
            val allIds = remoteConfig.current.payload.providers.map { it.providerId }
            DiagnosticLog.log { "[SessionTitle] titleClient: gemma config MISSING; available=${allIds}" }
            return null
        }
        // Provider must be explicitly enabled; null config already handled.
        val enabled = remoteConfig.current.payload.providers
            .firstOrNull { it.providerId == "gemma" }?.enabled ?: false
        if (!enabled) {
            // Diagnostic: gemma present but disabled by flag.
            DiagnosticLog.log { "[SessionTitle] titleClient: gemma provider DISABLED" }
            return null
        }
        // Diagnostic: everything resolved; show what we'll actually call.
        DiagnosticLog.log { "[SessionTitle] titleClient: OK model=${cfg.generationModelId} baseUrl=${cfg.baseUrl}" }
        return GeminiClient(
            calls = calls,
            keyProvider = credentialStore.geminiKeyProvider(providerId),
            baseUrl = cfg.baseUrl,
            model = cfg.generationModelId,
            providerId = "gemma",
            usageTracker = null,
        )
    }

    /**
     * Phase P1 — one bounded "diagram-only" retry.
     *
     * Called by the ViewModel only when the student explicitly asked for a visual
     * (draw / diagram / graph / label / structure …) and the settled answer came
     * back without a renderable ```svg block. The tool's own system prompt is
     * reused, so no diagram rules are duplicated in Kotlin and no new prompt asset
     * is needed; the user turn asks for exactly one fenced SVG document.
     *
     * Contract: never throws, never emits a terminal event, and returns null on any
     * failure so the original (already good) answer is kept untouched. One attempt,
     * small token budget.
     */
    suspend fun diagramOnlyRetry(snapshot: RequestSnapshot): String? {
        return try {
            val key = when (snapshot.tool) {
                Tool.BUDDY -> BUDDY_PROMPT_KEY
                Tool.EXERCISE -> EXERCISE_PROMPT_KEY
                else -> ANSWER_PROMPT_KEY
            }
            val system = prompts().promptText(key) ?: return null
            val (gemini, _) = clients("${snapshot.requestId}:diagram")
            val instruction = buildString {
                append("The student asked: ")
                append(snapshot.query.trim().take(600))
                append("\n\nYour previous reply did not contain a usable diagram. ")
                append("Reply with EXACTLY ONE diagram and nothing else: one fenced code block whose info string is ")
                append("svg, containing a single complete <svg>...</svg> document that follows the DIAGRAMS (SVG) rules. ")
                append("No prose, no headings, no citations, no memory trick, no second draft.")
            }
            lastDiagramRetryModelId = null
            val result = gemini.generateText(
                userText = instruction,
                requestId = "${snapshot.requestId}:diagram",
                systemInstruction = system,
                params = GenerationParams(temperature = 0.2, maxOutputTokens = 8192),
            )
            lastDiagramRetryModelId = result.modelId
            result.text.takeIf { it.isNotBlank() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Size + type only: the reply is never logged.
            DiagnosticLog.log { "[DiagramRetry] skipped ${e::class.simpleName}" }
            null
        }
    }

    /**
     * Batch 5A (#10): AI-generated session title. Fire-and-forget from the
     * ViewModel; failures fall back to the truncation title (caller keeps
     * what it already showed).
     *
     * Batch 5A follow-up: runs on Gemma instead of Gemini so the user's
     * 500 RPD Gemini budget is reserved entirely for answer/exercise work.
     * Gemma's own RPD is much larger and intentionally un-surfaced (its
     * usage is a background detail; a missing bar is cleaner than a third
     * progress row that barely ever moves).
     *
     * Returns null on any failure — never throws.
     */
    suspend fun generateSessionTitle(userQuestion: String): String? {
        val trimmed = userQuestion.trim()
        if (trimmed.isEmpty()) {
            // Diagnostic: silent early return; caller passes blank question.
            DiagnosticLog.log { "[SessionTitle] generateSessionTitle: blank question" }
            return null
        }
        val gemma = titleClient()
        if (gemma == null) {
            // Diagnostic: titleClient already logged the reason.
            DiagnosticLog.log { "[SessionTitle] generateSessionTitle: no client; truncation title stays" }
            return null
        }
        return try {
            val result = gemma.generateText(
                userText = SESSION_TITLE_PROMPT + "\n\nQuestion: " + trimmed.take(500),
                requestId = newRequestId(),
                // Batch 5A: Gemma 4 thinking must be explicitly disabled —
                // default "high" thinking would add 5-10 s latency and burn
                // tokens on hidden reasoning for what is a 3-5 word task.
                params = GenerationParams(
                    temperature = 0.3,
                    maxOutputTokens = 40,
                    thinkingConfig = ThinkingConfig("minimal"),
                ),
            )
            // F-05: never log the model output (or the derived title). The
            // cleaned value is returned to state only.
            cleanGeneratedTitle(result.text)
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Diagnostic: cancellation is expected (user cancelled chat).
            DiagnosticLog.log { "[SessionTitle] generateText cancelled" }
            throw e
        } catch (e: Throwable) {
            // Diagnostic: root cause of any failure — exception class + msg.
            // For BridgedFailure, unwrap to the typed NetworkFailure details
            // (code + stage + providerId; no keys/bodies per existing rule).
            // F-05: type/code only — exception messages can echo request
            // bodies or generated content.
            val kind = (e as? BridgedFailure)?.failure?.code ?: e::class.simpleName
            DiagnosticLog.log { "[SessionTitle] generateText FAILED type=$kind" }
            null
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
            gateRetrieval(id)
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
                    // B2: validation passed — parsing/understanding window.
                    emit(phaseEvent(id, Tool.ANSWER, PhaseKey.UNDERSTANDING, chapterNo = chapterNum))
                    // Phase 9: exactly one vision analysis per request (zero
                    // network when the catalog disables vision).
                    var description: String? = null
                    if (snapshot.attachment != null) {
                        // B2: only when an image is actually attached.
                        emit(
                            phaseEvent(
                                id, Tool.ANSWER, PhaseKey.READING_IMAGE,
                                chapterNo = chapterNum, imageAttached = true,
                            ),
                        )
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
                    // B2: retrieval loop starts here (embed + rerank per question).
                    // questionCount drives the "· N questions" phrasing.
                    emit(
                        phaseEvent(
                            id, Tool.ANSWER, PhaseKey.SEARCHING_TEXTBOOK,
                            chapterNo = chapterNum,
                            questionCount = questions.size,
                            imageAttached = snapshot.attachment != null,
                        ),
                    )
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
                            // Batch 3 (#5): forward the caller-provided conversation
                            // turns into the variables block. Empty by default (the
                            // ViewModel populates it from session.messages in 3C).
                            history = snapshot.conversation,
                            requestId = id,
                        ).collect { event ->
                            when (event) {
                                is AnswerMaker.CombinedEvent.Started -> {
                                    lastAnswerNotes = event.notes
                                    // B2: the engine emits Started AFTER all retrievals
                                    // finish, so this is the true pre-token (TTFT) window.
                                    emit(
                                        phaseEvent(
                                            id, Tool.ANSWER, PhaseKey.DRAFTING,
                                            chapterNo = chapterNum,
                                            questionCount = questions.size,
                                            imageAttached = snapshot.attachment != null,
                                        ),
                                    )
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
                                        modelId = event.answer.modelId,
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
                        // TEMP DIAGNOSTIC: distinguishes a genuine missing-prompt
                        // ISE from a Flow exception-transparency violation.
                        DiagnosticLog.log { "[GenFail] answer ISE ${e::class.simpleName}: ${e.message}" }
                        if (!sawTerminal) {
                            emit(GenerationEvent.Failed(id, NetworkFailure.RemoteConfigInvalid(id, "missing prompt")))
                        }
                    } catch (e: IllegalArgumentException) {
                        if (!sawTerminal) {
                            emit(GenerationEvent.Failed(id, NetworkFailure.Validation(id, e.message ?: "invalid request")))
                        }
                    } catch (e: Exception) {
                        // Phase 28: Catch-all for Answer Maker so no unexpected 
                        // exception escapes without a Failed event. This guarantees
                        // the UI always receives a terminal state and can show Retry.
                        // TEMP DIAGNOSTIC: this branch produces the user-visible
                        // "Something went wrong" — log what actually landed here.
                        DiagnosticLog.log { "[GenFail] answer catch-all ${e::class.simpleName}: ${e.message} sawTerminal=$sawTerminal" }
                        if (!sawTerminal) {
                            emit(GenerationEvent.Failed(id, NetworkFailure.Unknown(id, providerId = providerId)))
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
                    // B2 edge case: validate an empty text-only turn BEFORE
                    // emitting a phase. Answer already validates early; without
                    // this, Buddy flashed "Understanding…" and then failed with
                    // "Type a question…" for a request that never started.
                    if (snapshot.query.isBlank() && snapshot.attachment == null) {
                        throw BridgedFailure(
                            NetworkFailure.Validation(id, "empty question with no image"),
                        )
                    }
                    // B2: understanding window before any network work.
                    emit(phaseEvent(id, Tool.BUDDY, PhaseKey.UNDERSTANDING, chapterNo = chapterNum))
                    val buddy = LearnerBuddy(retrieval, gemini, promptProvider)
                    try {
                        // Phase 9: one vision analysis per turn; image-only
                        // turns ask about the description itself.
                        var description: String? = null
                        if (snapshot.attachment != null) {
                            // B2: image present — vision analysis running.
                            emit(
                                phaseEvent(
                                    id, Tool.BUDDY, PhaseKey.READING_IMAGE,
                                    chapterNo = chapterNum, imageAttached = true,
                                ),
                            )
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
                        // B2: streamTurn resolves retrieval synchronously before
                        // its first event, so this whole call opens with SEARCHING.
                        // DRAFTING follows on the engine's Started (post-retrieval).
                        emit(
                            phaseEvent(
                                id, Tool.BUDDY, PhaseKey.SEARCHING_TEXTBOOK,
                                chapterNo = chapterNum,
                                imageAttached = snapshot.attachment != null,
                            ),
                        )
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
                                is LearnerBuddy.BuddyStreamEvent.Started -> {
                                    // B2: retrieval done, generation about to emit tokens.
                                    emit(
                                        phaseEvent(
                                            id, Tool.BUDDY, PhaseKey.DRAFTING,
                                            chapterNo = chapterNum,
                                            imageAttached = snapshot.attachment != null,
                                        ),
                                    )
                                }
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
                                        modelId = event.result.modelId,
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
                        // TEMP DIAGNOSTIC: typed failure crossing from the engine.
                        DiagnosticLog.log { "[GenFail] buddy bridged code=${e.failure.code} stage=${e.failure.stage}" }
                        emit(GenerationEvent.Failed(id, e.failure))
                    } catch (e: IllegalArgumentException) {
                        DiagnosticLog.log { "[GenFail] buddy IAE: ${e.message}" }
                        emit(GenerationEvent.Failed(id, NetworkFailure.Validation(id, e.message ?: "invalid request")))
                    } catch (e: IllegalStateException) {
                        DiagnosticLog.log { "[GenFail] buddy ISE: ${e.message}" }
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
            // TEMP DIAGNOSTIC: shared outer catch-all for streamAnswer. Buddy has
            // no inner Exception catch, so its unexpected failures land HERE and
            // become the user-visible "Something went wrong".
            DiagnosticLog.log { "[GenFail] answer OUTER ${e::class.simpleName}: ${e.message}" }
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
            gateRetrieval(id)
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
            // B2: setup window, then deterministic chapter-source selection.
            emit(phaseEvent(id, Tool.EXERCISE, PhaseKey.UNDERSTANDING, chapterNo = chapterNum))
            emit(phaseEvent(id, Tool.EXERCISE, PhaseKey.SEARCHING_TEXTBOOK, chapterNo = chapterNum))
            // B2: DRAFTING is the real pre-token (TTFT) window: chapter-unit
            // selection finishes inside streamExercise() and the model then
            // thinks before the first delta. Emitting it lazily on the first
            // delta (the previous behaviour) meant the label and the token
            // arrived in the same frame, so "Structuring your questions…"
            // was never actually readable.
            emit(phaseEvent(id, Tool.EXERCISE, PhaseKey.DRAFTING, chapterNo = chapterNum))
            val maker = ExerciseMaker(retrieval, gemini, prompts())
            try {
                // Phase 21: forward streaming deltas to the UI so the
                // exercise text grows in place instead of appearing all
                // at once after a "Generating..." wait.
                var sawTerminal = false
                maker.streamExercise(snapshot.subject, chapterNum, classNumber = 11, requestId = id).collect { event ->
                    when (event) {
                        is ExerciseStreamEvent.Delta -> {
                            emit(GenerationEvent.Delta(id, event.delta))
                        }
                        is ExerciseStreamEvent.Completed -> {
                            sawTerminal = true
                            val set = event.set
                            val result = GenerationResult(
                                requestId = id,
                                text = set.rawQuestions,
                                citations = set.citations.map { it.toCitation() },
                                providerId = providerId,
                                responseBytes = set.rawQuestions.length.toLong(),
                                modelId = set.modelId,
                            )
                            val empty = requireNonEmpty(result)
                            if (empty != null) emit(GenerationEvent.Failed(id, empty))
                            else emit(GenerationEvent.Completed(id, result))
                        }
                        is ExerciseStreamEvent.Failed -> {
                            sawTerminal = true
                            emit(GenerationEvent.Failed(id, event.failure))
                        }
                        is ExerciseStreamEvent.Cancelled -> {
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
            } catch (e: IllegalStateException) {
                emit(GenerationEvent.Failed(id, NetworkFailure.RemoteConfigInvalid(id, "missing prompt")))
            } catch (e: IllegalArgumentException) {
                // Missing catch: IllegalArgumentException here was falling
                // through to the outer `catch (e: Exception)` and becoming
                // a generic "Unknown" — the user saw "Something went wrong"
                // instead of the specific validation message. Aligns with
                // the chat (ANSWER) branch which already catches it.
                emit(GenerationEvent.Failed(id, NetworkFailure.Validation(id, e.message ?: "invalid request")))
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
        // Batch 4B (#17): carry display fields through to the persisted
        // Citation so the detail sheet has the title / type / full text.
        title = title,
        unitType = unitType,
        text = text,
    )
}
