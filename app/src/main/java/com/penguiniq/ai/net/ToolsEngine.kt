package com.penguiniq.ai.net

import com.penguiniq.ai.data.BuddyMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow

/*
 * Phase 6 — Tool orchestration over retrieval + generation (UI-free).
 *
 * The three immutable prompt assets are sent byte-identical as the system
 * instruction; runtime inputs travel in a SEPARATE variable block whose
 * names mirror each asset's INPUTS section. Nothing is prepended, appended,
 * interpolated, or rewritten; no output markers are invented (the lab's
 * [ANSWER Qn] batch markers are deliberately not used — see below).
 *
 * Answer batching (documented, Phase 8): the lab batches N questions into
 * one generation call with shared context, and Android now matches it:
 * per-question INDEPENDENT retrieval (order preserved, failures isolated,
 * duplicate texts share one retrieval within the request), then exactly ONE
 * combined streaming generation over a shared unit registry (S1..Sn with
 * per-question allowed-source lists). N=1 collapses byte-identically onto
 * the legacy single-question variable block (golden-pinned). No output
 * markers are invented: the asset's own §22 shape
 * (`**Question:** … **Answer:** …` repeated) carries the structure, and the
 * app appends only a fixed source-failure note (never model text).
 *
 * Answer language divergence (documented, Phase 7): the Answer asset's
 * INPUTS carry no `language` variable (answers are always simple-English),
 * so answerVariables() sends no language line. Buddy keeps its `language`
 * input (SIMPLE -> "Simple English", HINGLISH -> "Simple Hinglish").
 */

/** Language strings matching the Buddy asset's language input. */
fun BuddyMode.assetLanguage(): String = when (this) {
    BuddyMode.SIMPLE -> "Simple English"
    BuddyMode.HINGLISH -> "Simple Hinglish"
}

const val ANSWER_PROMPT_KEY = PROMPT_ANSWER_KEY
const val BUDDY_PROMPT_KEY = PROMPT_BUDDY_KEY
const val EXERCISE_PROMPT_KEY = PROMPT_EXERCISE_KEY

const val BUDDY_ANCHOR_THRESHOLD = 0.60
const val BUDDY_MAX_HISTORY_TURNS = 6
const val BUDDY_MAX_HISTORY_CHARS_PER_TURN = 1200

/**
 * Shared-unit budget for one combined Answer generation. The provider
 * context (`maximumContext`) is far larger; this cap is purely
 * quota/latency discipline. Each question keeps its top-3 units guaranteed;
 * the rest fill by global score order until the cap.
 */
const val MAX_COMBINED_UNIT_CHARS = 24_000
const val GUARANTEED_UNITS_PER_QUESTION = 3

/** Resolves exact prompt text by asset key. Production wires RemoteConfigState. */
fun interface PromptProvider {
    fun promptText(key: String): String?
}

/** One question with its per-question inputs. Marks control depth, never retrieval. */
data class AnswerQuestion(
    val text: String,
    val questionId: String,
    val marks: Int?,
    val chapter: Int?,
)

/** Citation chip data built ONLY from returned retrieval rows. */
data class SourceCitation(
    val citationId: String,
    val unitId: String,
    val title: String,
    val section: String,
    val pageStart: Int?,
    val pageEnd: Int?,
)

fun RankedUnit.toCitation(): SourceCitation = SourceCitation(
    citationId = unit.citationId,
    unitId = unit.unitId,
    title = unit.title,
    section = unit.source,
    pageStart = unit.pageStart,
    pageEnd = unit.pageEnd,
)

fun RetrievalEngine.ExerciseSource.toCitation(citationId: String): SourceCitation = SourceCitation(
    citationId = citationId,
    unitId = unitId,
    title = title,
    section = source,
    pageStart = pageStart,
    pageEnd = pageEnd,
)

private fun pagesLabel(pageStart: Int?, pageEnd: Int?): String = when {
    pageStart == null -> "page unknown"
    pageEnd == null || pageEnd == pageStart -> "p.$pageStart"
    else -> "pp.$pageStart-$pageEnd"
}

private fun unitBlock(label: String, unitId: String, path: String, pages: String, title: String, type: String, text: String): String =
    "[$label] source_id=$unitId | $path | $pages\nTitle: $title\nType: $type\nText:\n${text.trim()}"

/** Shared unit-context block shape (input-side convention, not an output marker). */
fun answerUnitBlock(label: String, unit: RankedUnit): String = unitBlock(
    label = label,
    unitId = unit.unit.unitId,
    path = unit.unit.source,
    pages = pagesLabel(unit.unit.pageStart, unit.unit.pageEnd),
    title = unit.unit.title,
    type = unit.unit.unitType.id,
    text = unit.unit.text,
)

fun buddyUnitBlock(label: String, unit: RankedUnit): String = answerUnitBlock(label, unit)

fun exerciseUnitBlock(label: String, unit: RetrievalEngine.ExerciseSource): String = unitBlock(
    label = label,
    unitId = unit.unitId,
    path = unit.source,
    pages = pagesLabel(unit.pageStart, unit.pageEnd),
    title = unit.title,
    type = unit.unitType.id,
    text = unit.text,
)

/** Builds the separate Answer variable block (never merged into prompt text). */
fun answerVariables(
    subject: String,
    chapter: Int?,
    marks: Int?,
    query: String,
    imageDescription: String?,
    units: List<RankedUnit>,
): String = buildString {
    appendLine("subject: $subject")
    appendLine("chapter: ${chapter?.toString() ?: "not specified"}")
    appendLine("marks: ${marks?.toString() ?: "not specified"}")
    if (imageDescription != null) appendLine("user_image_description: $imageDescription")
    appendLine("user_query: ${query.trim()}")
    appendLine("units:")
    if (units.isEmpty()) {
        append("[NO_SOURCE_CONTEXT] No matching textbook units were retrieved.")
    } else {
        append(units.mapIndexed { index, unit -> answerUnitBlock("S${index + 1}", unit) }.joinToString("\n\n"))
    }
}

/**
 * Builds the combined Answer variable block for N >= 1 parsed questions over
 * a shared unit registry. N == 1 delegates to [answerVariables] so the
 * single-question block stays byte-identical (golden-pinned). Labels and
 * per-question allowed lists use the registry's S-labels; a question with no
 * units gets `QN: none` (its model-side asset rule then applies).
 */
fun combinedAnswerVariables(
    subject: String,
    chapter: Int?,
    imageDescription: String?,
    questions: List<String>,
    units: List<RankedUnit>,
    allowed: List<List<String>>,
): String {
    require(questions.isNotEmpty()) { "questions must not be empty" }
    require(allowed.size == questions.size) { "allowed lists must match questions" }
    if (questions.size == 1) {
        return answerVariables(
            subject = subject,
            chapter = chapter,
            marks = null,
            query = questions[0],
            imageDescription = imageDescription,
            units = units,
        )
    }
    return buildString {
        appendLine("subject: $subject")
        appendLine("chapter: ${chapter?.toString() ?: "not specified"}")
        if (imageDescription != null) appendLine("user_image_description: $imageDescription")
        appendLine("user_query:")
        questions.forEachIndexed { index, text -> appendLine("${index + 1}. ${text.trim()}") }
        appendLine("questions: ${questions.size}")
        appendLine("allowed_sources:")
        allowed.forEachIndexed { index, labels ->
            appendLine("Q${index + 1}: ${if (labels.isEmpty()) "none" else labels.joinToString(", ")}")
        }
        appendLine("units:")
        if (units.isEmpty()) {
            append("[NO_SOURCE_CONTEXT]")
        } else {
            append(units.mapIndexed { index, unit -> answerUnitBlock("S${index + 1}", unit) }.joinToString("\n\n"))
        }
    }
}

/** Appended after the model output when some questions lost retrieval. */
fun retrievalFailureNote(failedPositions: List<Int>): String =
    failedPositions.sorted().joinToString("\n") { position ->
        "⚠ Couldn't load textbook sources for question $position. Tap Retry to try again."
    }

/** Builds the separate Buddy variable block. */
fun buddyVariables(
    subject: String,
    classNumber: Int,
    chapter: Int?,
    language: String,
    query: String,
    imageDescription: String?,
    history: List<BuddyTurn>,
    units: List<RankedUnit>,
): String = buildString {
    appendLine("subject: $subject")
    appendLine("class: $classNumber")
    appendLine("chapter: ${chapter?.toString() ?: "not specified"}")
    appendLine("language: $language")
    appendLine("messages:")
    val turns = history.takeLast(BUDDY_MAX_HISTORY_TURNS)
    if (turns.isEmpty()) {
        appendLine("[NO_PREVIOUS_CONVERSATION]")
    } else {
        turns.forEachIndexed { index, turn ->
            appendLine("Turn ${index + 1} user: ${turn.query}")
            appendLine("Turn ${index + 1} Buddy: ${turn.answer.take(BUDDY_MAX_HISTORY_CHARS_PER_TURN)}")
        }
    }
    if (imageDescription != null) appendLine("user_image_description: $imageDescription")
    appendLine("user_query: ${query.trim()}")
    appendLine("units:")
    if (units.isEmpty()) {
        append("[NO_SOURCE_CONTEXT]")
    } else {
        append(units.mapIndexed { index, unit -> buddyUnitBlock("B${index + 1}", unit) }.joinToString("\n\n"))
    }
}

/** Builds the separate Exercise variable block. */
fun exerciseVariables(
    subject: String,
    chapter: Int,
    units: List<RetrievalEngine.ExerciseSource>,
): String = buildString {
    appendLine("subject: $subject")
    appendLine("chapter: $chapter")
    appendLine("units:")
    if (units.isEmpty()) {
        append("[NO_SOURCE_CONTEXT]")
    } else {
        append(units.mapIndexed { index, unit -> exerciseUnitBlock("E${index + 1}", unit) }.joinToString("\n\n"))
    }
}

/** One answered question: raw response retained; no invented markers parsed. */
data class AnsweredQuestion(
    val question: AnswerQuestion,
    val citations: List<SourceCitation>,
    val rawAnswer: String,
    val hasSourcesSection: Boolean,
    val retrievalTopScore: Double,
)

/** Marker-free presence check: does the response contain a sources section? */
fun hasSourcesSection(text: String): Boolean =
    Regex("(?im)^\\s*\\*{0,2}\\s*sources\\s*:{0,1}\\*{0,2}\\s*$").containsMatchIn(text) ||
        Regex("(?i)\\[S\\d+\\]").containsMatchIn(text)

class AnswerMaker(
    private val retrieval: RetrievalEngine,
    private val generator: GeminiClient,
    private val prompts: PromptProvider,
    private val params: GenerationParams = GenerationParams(),
) {
    fun normalizeQuestion(text: String, index: Int, marks: Int? = null, chapter: Int? = null): AnswerQuestion {
        val clean = text.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("question ${index + 1} has no non-empty text")
        if (marks != null && marks <= 0) throw IllegalArgumentException("question ${index + 1} marks must be positive")
        if (chapter != null && chapter <= 0) throw IllegalArgumentException("question ${index + 1} chapter must be positive")
        return AnswerQuestion(clean, "Q${index + 1}", marks, chapter)
    }

    /**
     * Answers questions sequentially (order preserved, independent retrieval
     * each). Streams each answer's deltas; retrieval failure for one question
     * surfaces as its Failed event without cancelling siblings already
     * emitted — every requested question gets an explicit terminal state.
     */
    fun streamAnswers(
        subject: String,
        classNumber: Int,
        questions: List<AnswerQuestion>,
        imageDescription: String? = null,
        requestId: String? = null,
    ): Flow<QuestionEvent> = channelFlow {
        val id = requestId ?: newRequestId()
        val system = prompts.promptText(ANSWER_PROMPT_KEY)
            ?: throw IllegalStateException("answer prompt unavailable")
        if (questions.isEmpty()) throw IllegalArgumentException("questions must not be empty")
        for (question in questions) {
            send(QuestionEvent.Started(id, question.questionId))
            val retrieval = try {
                retrieval.retrieve(question.text, subject, question.chapter, classNumber, "$id:${question.questionId}")
            } catch (e: BridgedFailure) {
                send(QuestionEvent.Failed(id, question.questionId, e.failure))
                continue
            }
            val citations = retrieval.units.map { it.toCitation() }
            val variables = answerVariables(
                subject = retrieval.subjectCode.let { SUBJECT_NAMES[it] ?: subject },
                chapter = retrieval.chapter,
                marks = question.marks,
                query = question.text,
                imageDescription = imageDescription,
                units = retrieval.units,
            )
            var full = StringBuilder()
            var sawTerminal = false
            try {
                generator.streamText(variables, "$id:${question.questionId}:gen", system, params).collect { event ->
                    when (event) {
                        is GenerationEvent.Delta -> {
                            full.append(event.delta)
                            send(QuestionEvent.Delta(id, question.questionId, event.delta))
                        }
                        is GenerationEvent.Completed -> {
                            sawTerminal = true
                            send(
                                QuestionEvent.Completed(
                                    id, question.questionId,
                                    AnsweredQuestion(question, citations, event.result.text, hasSourcesSection(event.result.text), retrieval.topScore),
                                ),
                            )
                        }
                        is GenerationEvent.Failed -> {
                            sawTerminal = true
                            send(QuestionEvent.Failed(id, question.questionId, event.failure))
                        }
                        is GenerationEvent.Cancelled -> {
                            sawTerminal = true
                            send(QuestionEvent.Cancelled(id, question.questionId))
                            throw CancellationException("cancelled: $id")
                        }
                        is GenerationEvent.Started -> Unit
                    }
                }
            } catch (e: CancellationException) {
                if (!sawTerminal) send(QuestionEvent.Cancelled(id, question.questionId))
                throw e
            }
            if (!sawTerminal) {
                send(QuestionEvent.Failed(id, question.questionId, NetworkFailure.EmptyGeneration("$id:${question.questionId}")))
            }
        }
    }

    /**
     * Phase 8 combined flow: per-question independent retrieval (order
     * preserved, sequential and quota-friendly), duplicate texts sharing one
     * retrieval within this request, failures isolated per question — then
     * exactly ONE streaming generation over the shared S1..Sn registry.
     * Failed-retrieval questions are excluded from generation; their fixed
     * app note is appended to [CombinedAnswer.displayText] (never model
     * text). All retrievals failing ends the whole request as Failed with
     * the first failure. Cancellation propagates.
     */
    fun streamCombined(
        subject: String,
        classNumber: Int,
        questions: List<ParsedQuestion>,
        chapter: Int? = null,
        imageDescription: String? = null,
        parseNotes: List<ParseNote> = emptyList(),
        requestId: String? = null,
    ): Flow<CombinedEvent> = channelFlow {
        val id = requestId ?: newRequestId()
        val system = prompts.promptText(ANSWER_PROMPT_KEY)
            ?: throw IllegalStateException("answer prompt unavailable")
        if (questions.isEmpty()) throw IllegalArgumentException("questions must not be empty")
        if (chapter != null && chapter <= 0) throw IllegalArgumentException("chapter must be positive")

        // 1. Per-question retrieval (sequential; duplicates share one call).
        val retrievals = arrayOfNulls<EngineRetrieval>(questions.size)
        val cache = mutableMapOf<String, EngineRetrieval>()
        val failedPositions = mutableListOf<Int>() // 1-based input positions
        var firstFailure: NetworkFailure? = null
        var canonicalSubject = subject
        for ((index, question) in questions.withIndex()) {
            val key = normalizedKey(question.text)
            val cached = cache[key]
            if (cached != null) {
                retrievals[index] = cached
                continue
            }
            try {
                // Phase 9: effective retrieval query follows the image rule —
                // non-blank user text wins; image-only sends use the vision
                // description (identical string when text is present).
                val effectiveQuery = composeRetrievalQuery(question.text, imageDescription)
                val result = retrieval.retrieve(effectiveQuery, subject, chapter, classNumber, "$id:q$index")
                retrievals[index] = result
                cache[key] = result
                canonicalSubject = SUBJECT_NAMES[result.subjectCode] ?: subject
            } catch (e: BridgedFailure) {
                failedPositions.add(index + 1)
                if (firstFailure == null) firstFailure = e.failure
            }
        }
        if (retrievals.all { it == null }) {
            send(CombinedEvent.Failed(id, firstFailure ?: NetworkFailure.EmptyGeneration(id)))
            return@channelFlow
        }

        // 2. Shared registry: unitId dedupe, first-seen order, S1..Sn.
        // Context trim: top-3 per question guaranteed, rest by global score.
        val perQuestion = retrievals.map { it?.units ?: emptyList() }
        val guaranteed = LinkedHashSet<String>()
        val guaranteedUnits = mutableListOf<RankedUnit>()
        for (units in perQuestion) {
            for (unit in units.take(GUARANTEED_UNITS_PER_QUESTION)) {
                if (guaranteed.add(unit.unit.unitId)) guaranteedUnits.add(unit)
            }
        }
        val pool = perQuestion.flatten()
            .filter { it.unit.unitId !in guaranteed }
            .distinctBy { it.unit.unitId }
            .sortedByDescending { it.score }
        var usedChars = guaranteedUnits.sumOf { it.unit.text.length }
        val kept = guaranteedUnits.toMutableList()
        val keptIds = guaranteed.toMutableSet()
        for (unit in pool) {
            if (usedChars + unit.unit.text.length > MAX_COMBINED_UNIT_CHARS) break
            if (keptIds.add(unit.unit.unitId)) {
                kept.add(unit)
                usedChars += unit.unit.text.length
            }
        }
        val totalUnique = perQuestion.flatten().distinctBy { it.unit.unitId }.size
        val trimmed = totalUnique - kept.size
        val labels = kept.mapIndexed { index, unit -> unit.unit.unitId to "S${index + 1}" }.toMap()
        val allowed = perQuestion.map { units ->
            units.mapNotNull { labels[it.unit.unitId] }.distinct()
        }
        val citations = kept.map { unit ->
            unit.toCitation().copy(citationId = labels[unit.unit.unitId] ?: unit.unit.citationId)
        }
        val engineNotes = if (trimmed > 0) listOf<ParseNote>(ParseNote.Truncated) else emptyList()
        send(CombinedEvent.Started(id, parseNotes + engineNotes))

        // 3. Exactly one streaming generation.
        val includedTexts = questions.filterIndexed { index, _ -> retrievals[index] != null }.map { it.text }
        val variables = combinedAnswerVariables(
            subject = canonicalSubject,
            chapter = chapter,
            imageDescription = imageDescription,
            questions = includedTexts,
            units = kept,
            allowed = allowed.filterIndexed { index, _ -> retrievals[index] != null },
        )
        val full = StringBuilder()
        var sawTerminal = false
        try {
            generator.streamText(variables, "$id:gen", system, params).collect { event ->
                when (event) {
                    is GenerationEvent.Delta -> {
                        full.append(event.delta)
                        send(CombinedEvent.Delta(id, event.delta))
                    }
                    is GenerationEvent.Completed -> {
                        sawTerminal = true
                        val raw = event.result.text
                        val display = if (failedPositions.isEmpty()) raw
                        else "$raw\n\n${retrievalFailureNote(failedPositions)}"
                        send(
                            CombinedEvent.Completed(
                                id,
                                CombinedAnswer(
                                    rawText = raw,
                                    displayText = display,
                                    citations = citations,
                                    hasSourcesSection = hasSourcesSection(raw),
                                    failedPositions = failedPositions.toList(),
                                    topScore = retrievals.filterNotNull().maxOfOrNull { it.topScore } ?: 0.0,
                                ),
                            ),
                        )
                    }
                    is GenerationEvent.Failed -> {
                        sawTerminal = true
                        send(CombinedEvent.Failed(id, event.failure))
                    }
                    is GenerationEvent.Cancelled -> {
                        sawTerminal = true
                        send(CombinedEvent.Cancelled(id))
                        throw CancellationException("cancelled: $id")
                    }
                    is GenerationEvent.Started -> Unit
                }
            }
        } catch (e: CancellationException) {
            if (!sawTerminal) send(CombinedEvent.Cancelled(id))
            throw e
        }
        if (!sawTerminal) {
            send(CombinedEvent.Failed(id, NetworkFailure.EmptyGeneration(id)))
        }
    }

    sealed interface QuestionEvent {
        val requestId: String
        val questionId: String
        data class Started(override val requestId: String, override val questionId: String) : QuestionEvent
        data class Delta(override val requestId: String, override val questionId: String, val delta: String) : QuestionEvent
        data class Completed(override val requestId: String, override val questionId: String, val answer: AnsweredQuestion) : QuestionEvent
        data class Failed(override val requestId: String, override val questionId: String, val failure: NetworkFailure) : QuestionEvent
        data class Cancelled(override val requestId: String, override val questionId: String) : QuestionEvent
    }

    /** One combined multi-question answer: raw model output retained. */
    data class CombinedAnswer(
        val rawText: String,
        /** Model output + fixed app note for failed-retrieval questions. */
        val displayText: String,
        val citations: List<SourceCitation>,
        val hasSourcesSection: Boolean,
        /** 1-based input positions excluded from generation. */
        val failedPositions: List<Int>,
        val topScore: Double,
    )

    sealed interface CombinedEvent {
        val requestId: String
        data class Started(override val requestId: String, val notes: List<ParseNote>) : CombinedEvent
        data class Delta(override val requestId: String, val delta: String) : CombinedEvent
        data class Completed(override val requestId: String, val answer: CombinedAnswer) : CombinedEvent
        data class Failed(override val requestId: String, val failure: NetworkFailure) : CombinedEvent
        data class Cancelled(override val requestId: String) : CombinedEvent
    }
}

/** Chapter argument: omitted retains state, explicit null clears it. */
sealed interface ChapterArg {
    data object Retain : ChapterArg
    data object Clear : ChapterArg
    data class Value(val chapter: Int) : ChapterArg
}

data class BuddyTurn(val query: String, val answer: String)

/** Local per-conversation Buddy state (memory only; Room persistence is Phase 7). */
data class BuddyState(
    val subject: String? = null,
    val classNumber: Int? = null,
    val chapter: Int? = null,
    val language: String = "Simple Hinglish",
    val anchor: String? = null,
    val previousUnitIds: List<String> = emptyList(),
    val history: List<BuddyTurn> = emptyList(),
)

data class BuddyTurnResult(
    val answer: String,
    val rawAnswer: String,
    val citations: List<SourceCitation>,
    val anchorBefore: String?,
    val anchorAfter: String?,
    val anchorUsed: Boolean,
    val queryOnlyTopScore: Double,
    val state: BuddyState,
)

class LearnerBuddy(
    private val retrieval: RetrievalEngine,
    private val generator: GeminiClient,
    private val prompts: PromptProvider,
    private val params: GenerationParams = GenerationParams(),
    private val anchorThreshold: Double = BUDDY_ANCHOR_THRESHOLD,
) {
    /**
     * One Buddy turn: query-only retrieval first; anchor-assisted retrieval
     * only when an anchor exists and the query-only top score is below the
     * threshold; higher top score wins (ties stay query-only). Anchor and
     * history commit ONLY after successful generation. No keyword
     * topic-switch detection anywhere.
     */
    suspend fun turn(
        query: String,
        subject: String,
        state: BuddyState,
        classNumber: Int = 11,
        chapter: ChapterArg = ChapterArg.Retain,
        language: BuddyMode? = null,
        imageDescription: String? = null,
        requestId: String? = null,
    ): BuddyTurnResult {
        val cleanQuery = query.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("query must be non-empty")
        if (classNumber != 11 && classNumber != 12) throw IllegalArgumentException("class must be 11 or 12")
        val id = requestId ?: newRequestId()
        val system = prompts.promptText(BUDDY_PROMPT_KEY)
            ?: throw IllegalStateException("buddy prompt unavailable")

        // Subject/class switch clears topic memory, retains language.
        var working = state
        val code = try {
            normalizeSubjectCode(subject)
        } catch (e: IllegalArgumentException) {
            throw BridgedFailure(NetworkFailure.Validation(id, "unknown subject"))
        }
        val canonicalSubject = SUBJECT_NAMES[code] ?: subject
        if (working.subject == null) {
            working = working.copy(subject = canonicalSubject, classNumber = classNumber)
        } else if (working.subject != canonicalSubject || working.classNumber != classNumber) {
            working = BuddyState(subject = canonicalSubject, classNumber = classNumber, language = working.language)
        }
        // Omitted retains; explicit null clears; value sets (clearing anchor on change).
        val effectiveChapter: Int? = when (chapter) {
            is ChapterArg.Retain -> working.chapter
            is ChapterArg.Clear -> null
            is ChapterArg.Value -> {
                if (chapter.chapter <= 0) throw IllegalArgumentException("chapter must be positive")
                chapter.chapter
            }
        }
        if (working.chapter != effectiveChapter && working.chapter != null) {
            working = working.copy(anchor = null, previousUnitIds = emptyList())
        }
        working = working.copy(chapter = effectiveChapter)
        val chosenLanguage = when (language) {
            null -> working.language.ifBlank { "Simple Hinglish" }
            else -> language.assetLanguage()
        }.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("language must be non-empty")
        working = working.copy(language = chosenLanguage)

        val anchorBefore = working.anchor
        val queryOnly = retrieval.retrieve(cleanQuery, canonicalSubject, effectiveChapter, classNumber, "$id:q")
        var chosen = queryOnly
        var anchorUsed = false
        if (anchorBefore != null && queryOnly.topScore < anchorThreshold) {
            val assisted = retrieval.retrieve("$anchorBefore $cleanQuery", canonicalSubject, effectiveChapter, classNumber, "$id:a")
            if (assisted.topScore > queryOnly.topScore) {
                chosen = assisted
                anchorUsed = true
            }
        }
        val citations = chosen.units.map { it.toCitation() }
        val variables = buddyVariables(
            subject = canonicalSubject,
            classNumber = classNumber,
            chapter = effectiveChapter,
            language = chosenLanguage,
            query = cleanQuery,
            imageDescription = imageDescription,
            history = working.history,
            units = chosen.units,
        )
        val generated = generator.generateText(variables, "$id:gen", system, params)
        // Commit state only after successful generation.
        val anchorAfter = chosen.units.firstOrNull()?.let { topicFromUnit(it) } ?: anchorBefore
        val next = working.copy(
            subject = canonicalSubject,
            classNumber = classNumber,
            chapter = effectiveChapter,
            language = chosenLanguage,
            anchor = anchorAfter,
            previousUnitIds = chosen.units.map { it.unit.unitId },
            history = (working.history + BuddyTurn(cleanQuery, generated.text)).takeLast(BUDDY_MAX_HISTORY_TURNS),
        )
        return BuddyTurnResult(
            answer = generated.text,
            rawAnswer = generated.text,
            citations = citations,
            anchorBefore = anchorBefore,
            anchorAfter = anchorAfter,
            anchorUsed = anchorUsed,
            queryOnlyTopScore = queryOnly.topScore,
            state = next,
        )
    }

    /**
     * Anchor topic from the top unit. Divergence note: the lab prefers
     * section_title, but the RPC return carries no section_title column —
     * only section_path — so Android uses unit title, else section path.
     * Both are stable per-unit strings; no truncation is ever applied.
     */
    fun topicFromUnit(unit: RankedUnit): String? {
        // RankedUnit carries section path; titles come from the unit record.
        val title = unit.unit.title.trim()
        if (title.isNotEmpty()) return title
        val path = unit.unit.source.trim()
        return path.ifEmpty { null }
    }
}

data class ExerciseSet(
    val subject: String,
    val classNumber: Int,
    val chapter: Int,
    val citations: List<SourceCitation>,
    val rawQuestions: String,
    val eligibleCount: Int,
    val sectionCount: Int,
    val budget: Int,
)

class ExerciseMaker(
    private val retrieval: RetrievalEngine,
    private val generator: GeminiClient,
    private val prompts: PromptProvider,
    private val params: GenerationParams = GenerationParams(),
) {
    /**
     * Deterministic source selection (Phase 5) + exact-asset generation.
     * Output is question-set text per the asset; answers are never requested.
     * Labelled experimental until human review (Phase 7 UI marks it).
     */
    suspend fun generate(
        subject: String,
        chapter: Int,
        classNumber: Int = 11,
        requestId: String? = null,
    ): ExerciseSet {
        val id = requestId ?: newRequestId()
        val system = prompts.promptText(EXERCISE_PROMPT_KEY)
            ?: throw IllegalStateException("exercise prompt unavailable")
        val selection = retrieval.selectChapterUnits(subject, chapter, classNumber, null, "$id:sel")
        val citations = selection.units.mapIndexed { index, unit -> unit.toCitation("E${index + 1}") }
        val variables = exerciseVariables(
            subject = selection.subjectCode.let { SUBJECT_NAMES[it] ?: subject },
            chapter = selection.chapter,
            units = selection.units,
        )
        val generated = generator.generateText(variables, "$id:gen", system, params)
        return ExerciseSet(
            subject = selection.subjectCode,
            classNumber = selection.classNumber,
            chapter = selection.chapter,
            citations = citations,
            rawQuestions = generated.text,
            eligibleCount = selection.eligibleCount,
            sectionCount = selection.sectionCount,
            budget = selection.budget,
        )
    }
}
