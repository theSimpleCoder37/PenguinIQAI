package com.penguiniq.ai.net

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Message
import com.penguiniq.ai.data.MessageRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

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

/*
 * Batch 3 (#5): Answer Maker multi-turn context. Same budget as Buddy for
 * consistency — last 6 turns, 1200 chars per assistant reply. History is
 * context-only; factual claims still come from units (enforced by the
 * prompt asset's CONVERSATION CONTINUITY section).
 */
const val ANSWER_MAX_HISTORY_TURNS = 6
const val ANSWER_MAX_HISTORY_CHARS_PER_TURN = 1200

/** Format the `messages:` block for the answer variables. Pure + testable. */
private fun formatAnswerHistory(history: List<ConversationMessage>): String {
    if (history.isEmpty()) return "[NO_PREVIOUS_CONVERSATION]"
    // Each "turn" is a user + assistant pair (2 ConversationMessages); cap
    // at ANSWER_MAX_HISTORY_TURNS pairs = 2 * the constant in raw messages.
    val bounded = history.takeLast(ANSWER_MAX_HISTORY_TURNS * 2)
    return bounded.mapIndexed { index, turn ->
        val role = if (turn.role == ConversationRole.USER) "user" else "Assistant"
        val text = turn.text.take(ANSWER_MAX_HISTORY_CHARS_PER_TURN).trim()
        "Turn ${index + 1} $role: $text"
    }.joinToString("\n")
}

/**
 * Batch 3 (#5): build the multi-turn context list for an Answer Maker send.
 *
 * Input: the raw [Message] list from the active session. At the time this
 * runs, that list already contains the CURRENT user question plus the
 * CURRENT pending AI placeholder (added by `send()` before the stream
 * starts), so both are stripped here — the current question reaches the
 * model via `snapshot.query`, not via history.
 *
 * Output: strict USER→next-AI pairs, blank user text skipped, pending or
 * failed AI replies skipped, each text capped at
 * [ANSWER_MAX_HISTORY_CHARS_PER_TURN], last [ANSWER_MAX_HISTORY_TURNS]
 * pairs kept. Empty for the first message in a session.
 *
 * Pure (no Compose, no I/O) and JVM-testable.
 */
fun buildAnswerConversation(
    messages: List<com.penguiniq.ai.data.Message>,
): List<ConversationMessage> {
    if (messages.isEmpty()) return emptyList()
    // 1. Drop trailing pending AI placeholders (the current generation).
    var end = messages.size
    while (end > 0 &&
        messages[end - 1].role == com.penguiniq.ai.data.MessageRole.AI &&
        messages[end - 1].pending
    ) {
        end--
    }
    // 2. Drop trailing user messages (the current question, already in snapshot.query).
    while (end > 0 &&
        messages[end - 1].role == com.penguiniq.ai.data.MessageRole.USER
    ) {
        end--
    }
    if (end == 0) return emptyList()
    val trimmed = messages.subList(0, end)

    // 3. Strict USER -> next complete AI pairing.
    val out = mutableListOf<ConversationMessage>()
    var i = 0
    while (i < trimmed.size) {
        val user = trimmed[i]
        if (user.role == com.penguiniq.ai.data.MessageRole.USER && user.text.isNotBlank()) {
            var j = i + 1
            var reply: com.penguiniq.ai.data.Message? = null
            while (j < trimmed.size) {
                val next = trimmed[j]
                if (next.role == com.penguiniq.ai.data.MessageRole.AI) {
                    if (!next.pending && next.error == null && next.text.isNotBlank()) {
                        reply = next
                    }
                    break
                }
                j++
            }
            if (reply != null) {
                out.add(
                    ConversationMessage(
                        role = ConversationRole.USER,
                        text = user.text.take(ANSWER_MAX_HISTORY_CHARS_PER_TURN),
                        attachment = null,
                    ),
                )
                out.add(
                    ConversationMessage(
                        role = ConversationRole.AI,
                        text = reply.text.take(ANSWER_MAX_HISTORY_CHARS_PER_TURN),
                        attachment = null,
                    ),
                )
            }
        }
        i++
    }

    // 4. Cap at the last N pairs.
    val maxMessages = ANSWER_MAX_HISTORY_TURNS * 2
    return if (out.size <= maxMessages) out else out.takeLast(maxMessages)
}

/*
 * Budget 6x1200 is LOCKED by lab parity + cost discipline: the `messages`
 * prompt input is always the last 6 turns with answers truncated to 1200
 * chars, never more (asset §18 forbids inventing conversation memory, and
 * unbounded history would balloon quota/latency on long chats). Any change
 * requires live parity evidence + user approval.
 */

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
    // Batch 4B (#17): display payload for the citation detail sheet. Nullable
    // for backward-compat with older callsites; the mapped Citation copies
    // them through when present.
    val unitType: String? = null,
    val text: String? = null,
)

fun RankedUnit.toCitation(): SourceCitation = SourceCitation(
    citationId = unit.citationId,
    unitId = unit.unitId,
    title = unit.title,
    section = unit.source,
    pageStart = unit.pageStart,
    pageEnd = unit.pageEnd,
    unitType = unit.unitType.id,
    text = unit.text,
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

/**
 * Phase 24: Recency-bias rendering safety rules. Appended to the END of every
 * variable block (closest to the user query) so the model reads these LAST.
 * Prevents unrenderable LaTeX at the source.
 */
private const val RENDER_SAFETY = """

---
RENDERING SAFETY (STRICT):
1. NEVER use `\begin{cases}` or `\begin{array}`. Write piecewise functions as standard text equations: `f(x) = 3x + 1` for `x < 1`.
2. NEVER use `\displaystyle` inside inline `$...$`. Use standard inline math.
3. LaTeX commands must be pure ASCII. NEVER use Arabic, Cyrillic, or non-English characters (e.g., `\لم`).
4. Keep inline formulas short.
---
"""

/** Builds the separate Answer variable block (never merged into prompt text). */
fun answerVariables(
    subject: String,
    chapter: Int?,
    marks: Int?,
    query: String,
    imageDescription: String?,
    units: List<RankedUnit>,
    history: List<ConversationMessage> = emptyList(),
): String = buildString {
    appendLine("subject: $subject")
    appendLine("chapter: ${chapter?.toString() ?: "not specified"}")
    appendLine("marks: ${marks?.toString() ?: "not specified"}")
    // Batch 3 (#5): multi-turn context. [NO_PREVIOUS_CONVERSATION] for the
    // first message in a session, or a compact Turn-N history block otherwise.
    appendLine("messages:")
    appendLine(formatAnswerHistory(history))
    if (imageDescription != null) appendLine("user_image_description: $imageDescription")
    appendLine("user_query: ${query.trim()}")
    appendLine("units:")
    if (units.isEmpty()) {
        append("[NO_SOURCE_CONTEXT] No matching textbook units were retrieved.")
    } else {
        append(units.mapIndexed { index, unit -> answerUnitBlock("S${index + 1}", unit) }.joinToString("\n\n"))
    }
    append(RENDER_SAFETY)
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
    history: List<ConversationMessage> = emptyList(),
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
            history = history,
        )
    }
    return buildString {
        appendLine("subject: $subject")
        appendLine("chapter: ${chapter?.toString() ?: "not specified"}")
        // Batch 3 (#5): multi-turn context for multi-question batches too.
        appendLine("messages:")
        appendLine(formatAnswerHistory(history))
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
        append(RENDER_SAFETY)
    }
}

/** Appended after the model output when some questions lost retrieval. */
fun retrievalFailureNote(failedPositions: List<Int>): String =
    failedPositions.sorted().joinToString("\n") { position ->
        "⚠ Couldn't load textbook sources for question $position. Tap Retry to try again."
    }

/**
 * Buddy whole-reply language guard (same rule for every provider).
 * Stated after the language line and repeated after the textbook units so
 * English source wording cannot wash out the selected output language.
 */
private fun buddyResponseLanguageRule(language: String): String = when (language) {
    "Simple Hinglish" -> "RESPONSE LANGUAGE: Write the ENTIRE reply in Simple Hinglish " +
        "(natural Roman Hindi + English). The textbook units are source material only - take facts " +
        "from them, never copy their English wording. Headings, explanations, examples, recap and " +
        "follow-up questions must all be in Simple Hinglish; keep scientific terms, formulas and " +
        "citation labels in English."
    "Simple English" -> "RESPONSE LANGUAGE: Write the ENTIRE reply in Simple English. " +
        "The textbook units are source material only - take facts from them, never copy their " +
        "wording verbatim. Headings, explanations, examples, recap and follow-up questions must " +
        "all be in Simple English; keep scientific terms, formulas and citation labels accurate."
    else -> "RESPONSE LANGUAGE: Write the ENTIRE reply in $language. The textbook units are " +
        "source material only - take facts from them, never copy their wording verbatim."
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
    appendLine(buddyResponseLanguageRule(language))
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
    appendLine()
    appendLine(buddyResponseLanguageRule(language))
    append(RENDER_SAFETY)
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
    append(RENDER_SAFETY)
}

/** One answered question: raw response retained; no invented markers parsed. */
data class AnsweredQuestion(
    val question: AnswerQuestion,
    val citations: List<SourceCitation>,
    val rawAnswer: String,
    val hasSourcesSection: Boolean,
    val retrievalTopScore: Double,
    val modelId: String? = null,
)

/** Marker-free presence check: does the response contain a sources section? */
fun hasSourcesSection(text: String): Boolean =
    Regex("(?im)^\\s*\\*{0,2}\\s*sources\\s*:{0,1}\\*{0,2}\\s*$").containsMatchIn(text) ||
        Regex("(?i)\\[S\\d+\\]").containsMatchIn(text)

class AnswerMaker(
    private val retrieval: RetrievalEngine,
    private val generator: GeminiClient,
    private val prompts: PromptProvider,
    // Diagrams add SVG markup on top of prose, so the 2048 default truncated
    // long answers mid-<svg>. gemini-3.5-flash-lite allows 65,536 output
    // tokens; 30,000 gives a complex answer, its working, and up to three
    // diagrams room to finish without letting a runaway response block the UI.
    private val params: GenerationParams = GenerationParams(maxOutputTokens = 30000),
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
                                    AnsweredQuestion(question, citations, event.result.text, hasSourcesSection(event.result.text), retrieval.topScore, event.result.modelId),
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
                        // Batch 5A Phase B: streamAnswers is the per-question
                        // legacy flow — no phase propagation. The combined
                        // flow (streamCombined) is what the app uses.
                        is GenerationEvent.Phase -> Unit
                        is GenerationEvent.Started -> Unit
                    }
                }
            } catch (e: CancellationException) {
                if (!sawTerminal) send(QuestionEvent.Cancelled(id, question.questionId))
                throw e
            } catch (e: BridgedFailure) {
                if (!sawTerminal) send(QuestionEvent.Failed(id, question.questionId, e.failure))
            } catch (e: Exception) {
                if (!sawTerminal) send(QuestionEvent.Failed(id, question.questionId, NetworkFailure.Unknown("$id:${question.questionId}")))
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
        // Batch 3 (#5): multi-turn context. Defaults to empty so existing
        // callers and golden-pinned single-message behavior stay byte-identical.
        history: List<ConversationMessage> = emptyList(),
        requestId: String? = null,
    ): Flow<CombinedEvent> = channelFlow {
        val id = requestId ?: newRequestId()
        val system = prompts.promptText(ANSWER_PROMPT_KEY)
            ?: throw IllegalStateException("answer prompt unavailable")
        if (questions.isEmpty()) throw IllegalArgumentException("questions must not be empty")
        if (chapter != null && chapter <= 0) throw IllegalArgumentException("chapter must be positive")

        /*
         * Batch 4B (#17) fix: follow-up anchor for Answer Maker.
         *
         * Buddy already handles follow-ups via its persisted anchor: a weak
         * query-only retrieval (< BUDDY_ANCHOR_THRESHOLD) triggers a second
         * retrieval that prepends the previous topic. Answer Maker had no
         * equivalent, so a follow-up like "make it concise" or "example do"
         * pulled random units (the query carries no topical signal) and the
         * rendered citation chips showed unrelated sources.
         *
         * Stateless equivalent: derive the anchor from the LAST USER turn in
         * the history block that 3C already threads through. Only when a
         * SINGLE question was parsed (N == 1). Multi-question batches are
         * treated as mutually coherent — they never borrow context from a
         * prior turn. Same 0.60 threshold as Buddy for consistency.
         */
        val anchorText: String? = if (questions.size == 1) {
            history.lastOrNull { it.role == ConversationRole.USER }
                ?.text?.takeIf { it.isNotBlank() }
        } else null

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
                var result = retrieval.retrieve(effectiveQuery, subject, chapter, classNumber, "$id:q$index")
                /*
                 * Batch 4B (#17) fix: anchor-assisted fallback for weak queries.
                 * Fires only when (a) an anchor exists, (b) query-only looks
                 * weak (< BUDDY_ANCHOR_THRESHOLD), and (c) the assisted result
                 * ranks higher. Best-effort: any failure in the assisted path
                 * keeps the working query-only result — an optional assist
                 * must never degrade a successful retrieval.
                 */
                if (anchorText != null && result.topScore < BUDDY_ANCHOR_THRESHOLD) {
                    try {
                        val assisted = retrieval.retrieve(
                            "$anchorText $effectiveQuery",
                            subject, chapter, classNumber, "$id:qa$index",
                        )
                        if (assisted.topScore > result.topScore) {
                            result = assisted
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        // Swallow: query-only succeeded; assist was best-effort.
                    }
                }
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
            history = history,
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
                                    modelId = event.result.modelId,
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
                    // Batch 5A Phase B: the phase emission itself lands in
                    // B2 (top of this method, before the generation stream);
                    // any Phase the generator emits lower down is a no-op
                    // here because the tool-level phases are the authoritative
                    // ones and are emitted directly through RealFacade.
                    is GenerationEvent.Phase -> Unit
                    is GenerationEvent.Started -> Unit
                }
            }
        } catch (e: CancellationException) {
            if (!sawTerminal) send(CombinedEvent.Cancelled(id))
            throw e
        } catch (e: BridgedFailure) {
            // Phase 29: Catch API/network errors inside the generator stream
            // so they reliably become CombinedEvent.Failed. This matches the
            // LearnerBuddy streamTurn pattern and ensures Answer Maker always
            // surfaces the Retry UI on failure.
            if (!sawTerminal) send(CombinedEvent.Failed(id, e.failure))
        } catch (e: Exception) {
            // Catch unexpected runtime exceptions (parsing, etc).
            if (!sawTerminal) send(CombinedEvent.Failed(id, NetworkFailure.Unknown(id)))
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
        /** Actual generation model (waterfall winner), if known. */
        val modelId: String? = null,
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

/** Local per-conversation Buddy state (memory working copy; Room persists a snapshot). */
data class BuddyState(
    val subject: String? = null,
    val classNumber: Int? = null,
    val chapter: Int? = null,
    val language: String = "Simple Hinglish",
    val anchor: String? = null,
    val previousUnitIds: List<String> = emptyList(),
    val history: List<BuddyTurn> = emptyList(),
)

/**
 * Phase 10 — Persisted Buddy snapshot. History is DELIBERATELY excluded:
 * conversation history is always rebuilt from Room messages (duplication
 * would risk divergence/corruption). Only topic memory travels here.
 */
@Serializable
data class BuddyStateSnapshot(
    val subject: String? = null,
    val classNumber: Int? = null,
    val chapter: Int? = null,
    val language: String = "Simple Hinglish",
    val anchor: String? = null,
    val previousUnitIds: List<String> = emptyList(),
)

private val buddySnapshotJson = Json {
    ignoreUnknownKeys = true
    isLenient = false
    explicitNulls = true
    encodeDefaults = true
}

/** Serializes topic memory only (history excluded by design). */
fun BuddyState.toSnapshotJson(): String = buddySnapshotJson.encodeToString(
    BuddyStateSnapshot(
        subject = subject,
        classNumber = classNumber,
        chapter = chapter,
        language = language,
        anchor = anchor,
        previousUnitIds = previousUnitIds.takeLast(RETRIEVAL_FINAL_K),
    ),
)

/** Parses a snapshot; null when absent/corrupt (caller falls back to fresh state). Content is never logged. */
fun buddyStateFromJson(raw: String?): BuddyState? {
    if (raw.isNullOrBlank()) return null
    return try {
        val s = buddySnapshotJson.decodeFromString<BuddyStateSnapshot>(raw)
        BuddyState(
            subject = s.subject,
            classNumber = s.classNumber,
            chapter = s.chapter,
            language = s.language.ifBlank { "Simple Hinglish" },
            anchor = s.anchor,
            previousUnitIds = s.previousUnitIds,
        )
    } catch (e: Exception) {
        null
    }
}

/**
 * Rebuilds bounded Buddy history from persisted session messages: strict
 * USER→next-AI pairing (non-blank AI text only, so in-flight pending turns
 * never enter history), last 6 pairs, answers truncated to 1200 chars.
 */
fun rebuildBuddyHistory(messages: List<Message>): List<BuddyTurn> {
    val pairs = mutableListOf<BuddyTurn>()
    var i = 0
    while (i < messages.size) {
        val m = messages[i]
        if (m.role == MessageRole.USER) {
            val answer = messages.subList(i + 1, messages.size)
                .firstOrNull { it.role == MessageRole.AI && it.text.isNotBlank() }
            if (answer != null) {
                pairs.add(BuddyTurn(m.text, answer.text.take(BUDDY_MAX_HISTORY_CHARS_PER_TURN)))
            }
        }
        i++
    }
    return pairs.takeLast(BUDDY_MAX_HISTORY_TURNS)
}

/** Restores one session's working BuddyState: stored snapshot + history rebuilt from messages. */
fun restoreBuddyState(rawJson: String?, messages: List<Message>): BuddyState {
    val base = buddyStateFromJson(rawJson) ?: BuddyState()
    return base.copy(history = rebuildBuddyHistory(messages))
}

data class BuddyTurnResult(
    val answer: String,
    val rawAnswer: String,
    val citations: List<SourceCitation>,
    val anchorBefore: String?,
    val anchorAfter: String?,
    val anchorUsed: Boolean,
    val queryOnlyTopScore: Double,
    val state: BuddyState,
    val modelId: String? = null,
)

class LearnerBuddy(
    private val retrieval: RetrievalEngine,
    private val generator: GeminiClient,
    private val prompts: PromptProvider,
    private val params: GenerationParams = GenerationParams(maxOutputTokens = 30000),
    private val anchorThreshold: Double = BUDDY_ANCHOR_THRESHOLD,
) {
    /**
     * One Buddy turn: query-only retrieval first; anchor-assisted retrieval
     * only when an anchor exists and the query-only top score is below the
     * threshold; higher top score wins (ties stay query-only). Anchor and
     * history commit ONLY after successful generation. No keyword
     * topic-switch detection anywhere. For the streaming twin see
     * [streamTurn] — both share [resolveTurn]/[commitTurn] so their
     * semantics cannot diverge.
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
        val resolved = resolveTurn(query, subject, state, classNumber, chapter, language, imageDescription, requestId)
        val generated = generator.generateText(resolved.variables, "${resolved.id}:gen", resolved.system, params)
        return commitTurn(resolved, generated.text, generated.modelId)
    }

    /**
     * Streaming twin of [turn]: identical resolution + retrieval + anchor
     * rules, but generation streams deltas. State commits ONLY on Completed;
     * failure/cancel never commit (lab invariant, shared via [commitTurn]).
     * Assisted retrieval is a no-output phase — deltas are never doubled.
     */
    fun streamTurn(
        query: String,
        subject: String,
        state: BuddyState,
        classNumber: Int = 11,
        chapter: ChapterArg = ChapterArg.Retain,
        language: BuddyMode? = null,
        imageDescription: String? = null,
        requestId: String? = null,
    ): Flow<BuddyStreamEvent> = channelFlow {
        val id = requestId ?: newRequestId()
        send(BuddyStreamEvent.Started(id))
        val resolved = try {
            resolveTurn(query, subject, state, classNumber, chapter, language, imageDescription, id)
        } catch (e: CancellationException) {
            send(BuddyStreamEvent.Cancelled(id))
            throw e
        } catch (e: BridgedFailure) {
            send(BuddyStreamEvent.Failed(id, e.failure))
            return@channelFlow
        } catch (e: IllegalArgumentException) {
            send(BuddyStreamEvent.Failed(id, NetworkFailure.Validation(id, e.message ?: "invalid request")))
            return@channelFlow
        } catch (e: IllegalStateException) {
            send(BuddyStreamEvent.Failed(id, NetworkFailure.RemoteConfigInvalid(id, "missing prompt")))
            return@channelFlow
        }
        var sawTerminal = false
        try {
            generator.streamText(resolved.variables, "${resolved.id}:gen", resolved.system, params).collect { event ->
                when (event) {
                    is GenerationEvent.Delta -> send(BuddyStreamEvent.Delta(id, event.delta))
                    is GenerationEvent.Completed -> {
                        sawTerminal = true
                        send(BuddyStreamEvent.Completed(id, commitTurn(resolved, event.result.text, event.result.modelId)))
                    }
                    is GenerationEvent.Failed -> {
                        sawTerminal = true
                        send(BuddyStreamEvent.Failed(id, event.failure))
                    }
                    is GenerationEvent.Cancelled -> {
                        sawTerminal = true
                        send(BuddyStreamEvent.Cancelled(id))
                        throw CancellationException("cancelled: $id")
                    }
                    // Batch 5A Phase B: phase emission lands in B2, before
                    // the generation stream. Any lower-level Phase here is
                    // a no-op.
                    is GenerationEvent.Phase -> Unit
                    is GenerationEvent.Started -> Unit
                }
            }
        } catch (e: CancellationException) {
            if (!sawTerminal) send(BuddyStreamEvent.Cancelled(id))
            throw e
        }
        if (!sawTerminal) {
            send(BuddyStreamEvent.Failed(id, NetworkFailure.EmptyGeneration(id)))
        }
    }

    /** Resolved Buddy inputs: everything short of generation (shared core). */
    private data class ResolvedBuddyTurn(
        val id: String,
        val working: BuddyState,
        val canonicalSubject: String,
        val effectiveChapter: Int?,
        val language: String,
        val cleanQuery: String,
        val chosen: EngineRetrieval,
        val citations: List<SourceCitation>,
        val anchorBefore: String?,
        val anchorUsed: Boolean,
        val queryOnlyTopScore: Double,
        val variables: String,
        val system: String,
    )

    private suspend fun resolveTurn(
        query: String,
        subject: String,
        state: BuddyState,
        classNumber: Int,
        chapter: ChapterArg,
        language: BuddyMode?,
        imageDescription: String?,
        requestId: String?,
    ): ResolvedBuddyTurn {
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
        // Owner decision (2026-12-09): Learner Buddy source chips read B1, B2,
        // … — matching the B-labels the Buddy prompt already places on each
        // unit block. Answer Maker keeps its S-labels.
        val citations = chosen.units.mapIndexed { index, unit ->
            unit.toCitation().copy(citationId = "B${index + 1}")
        }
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
        return ResolvedBuddyTurn(
            id = id,
            working = working,
            canonicalSubject = canonicalSubject,
            effectiveChapter = effectiveChapter,
            language = chosenLanguage,
            cleanQuery = cleanQuery,
            chosen = chosen,
            citations = citations,
            anchorBefore = anchorBefore,
            anchorUsed = anchorUsed,
            queryOnlyTopScore = queryOnly.topScore,
            variables = variables,
            system = system,
        )
    }

    /** Commits anchor/history AFTER successful generation (both paths). */
    private fun commitTurn(resolved: ResolvedBuddyTurn, generatedText: String, modelId: String? = null): BuddyTurnResult {
        val working = resolved.working
        val anchorAfter = resolved.chosen.units.firstOrNull()?.let { topicFromUnit(it) } ?: resolved.anchorBefore
        val next = working.copy(
            subject = resolved.canonicalSubject,
            classNumber = working.classNumber,
            chapter = resolved.effectiveChapter,
            language = resolved.language,
            anchor = anchorAfter,
            previousUnitIds = resolved.chosen.units.map { it.unit.unitId },
            history = (working.history + BuddyTurn(resolved.cleanQuery, generatedText)).takeLast(BUDDY_MAX_HISTORY_TURNS),
        )
        return BuddyTurnResult(
            answer = generatedText,
            rawAnswer = generatedText,
            citations = resolved.citations,
            anchorBefore = resolved.anchorBefore,
            anchorAfter = anchorAfter,
            anchorUsed = resolved.anchorUsed,
            queryOnlyTopScore = resolved.queryOnlyTopScore,
            state = next,
            modelId = modelId,
        )
    }

    sealed interface BuddyStreamEvent {
        val requestId: String
        data class Started(override val requestId: String) : BuddyStreamEvent
        data class Delta(override val requestId: String, val delta: String) : BuddyStreamEvent
        data class Completed(override val requestId: String, val result: BuddyTurnResult) : BuddyStreamEvent
        data class Failed(override val requestId: String, val failure: NetworkFailure) : BuddyStreamEvent
        data class Cancelled(override val requestId: String) : BuddyStreamEvent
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
    val modelId: String? = null,
)

class ExerciseMaker(
    private val retrieval: RetrievalEngine,
    private val generator: GeminiClient,
    private val prompts: PromptProvider,
    private val params: GenerationParams = GenerationParams(maxOutputTokens = 30000),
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
            modelId = generated.modelId,
        )
    }

    /**
     * Phase 21: streaming variant for real-time UI. Emits deltas as the
     * model produces tokens, then one Completed with the full ExerciseSet.
     * The suspend generate() above is kept for tests and non-streaming
     * callers. Mirrors AnswerMaker.streamCombined's shape.
     */
    fun streamExercise(
        subject: String,
        chapter: Int,
        classNumber: Int = 11,
        requestId: String? = null,
    ): Flow<ExerciseStreamEvent> = channelFlow {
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
        val full = StringBuilder()
        var sawTerminal = false
        try {
            generator.streamText(variables, "$id:gen", system, params).collect { event ->
                when (event) {
                    is GenerationEvent.Delta -> {
                        full.append(event.delta)
                        send(ExerciseStreamEvent.Delta(id, event.delta))
                    }
                    is GenerationEvent.Completed -> {
                        sawTerminal = true
                        val text = event.result.text.ifEmpty { full.toString() }
                        send(ExerciseStreamEvent.Completed(id, ExerciseSet(
                            subject = selection.subjectCode,
                            classNumber = selection.classNumber,
                            chapter = selection.chapter,
                            citations = citations,
                            rawQuestions = text,
                            eligibleCount = selection.eligibleCount,
                            sectionCount = selection.sectionCount,
                            budget = selection.budget,
                            modelId = event.result.modelId,
                        )))
                    }
                    is GenerationEvent.Failed -> {
                        sawTerminal = true
                        send(ExerciseStreamEvent.Failed(id, event.failure))
                    }
                    is GenerationEvent.Cancelled -> {
                        sawTerminal = true
                        send(ExerciseStreamEvent.Cancelled(id))
                        throw CancellationException("cancelled: $id")
                    }
                    // Batch 5A Phase B: phase emission lands in B2, before
                    // the generation stream. Any lower-level Phase here is
                    // a no-op.
                    is GenerationEvent.Phase -> Unit
                    is GenerationEvent.Started -> Unit
                }
            }
        } catch (e: CancellationException) {
            if (!sawTerminal) send(ExerciseStreamEvent.Cancelled(id))
            throw e
        }
        if (!sawTerminal) {
            send(ExerciseStreamEvent.Failed(id, NetworkFailure.EmptyGeneration(id)))
        }
    }
}

/** Phase 21: streaming events for ExerciseMaker. */
sealed interface ExerciseStreamEvent {
    val requestId: String
    data class Delta(override val requestId: String, val delta: String) : ExerciseStreamEvent
    data class Completed(override val requestId: String, val set: ExerciseSet) : ExerciseStreamEvent
    data class Failed(override val requestId: String, val failure: NetworkFailure) : ExerciseStreamEvent
    data class Cancelled(override val requestId: String) : ExerciseStreamEvent
}
