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
 * Answer batching divergence (documented): the lab batches N questions into
 * one generation call with shared context. Android sends one sequential
 * generation call per question (order preserved, independent retrieval
 * each). This avoids inventing output markers the asset never defines and
 * matches the single-question composer; the quota cost is N calls instead
 * of 1 and is recorded per request.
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

    sealed interface QuestionEvent {
        val requestId: String
        val questionId: String
        data class Started(override val requestId: String, override val questionId: String) : QuestionEvent
        data class Delta(override val requestId: String, override val questionId: String, val delta: String) : QuestionEvent
        data class Completed(override val requestId: String, override val questionId: String, val answer: AnsweredQuestion) : QuestionEvent
        data class Failed(override val requestId: String, override val questionId: String, val failure: NetworkFailure) : QuestionEvent
        data class Cancelled(override val requestId: String, override val questionId: String) : QuestionEvent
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
            imageDescription = null,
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
