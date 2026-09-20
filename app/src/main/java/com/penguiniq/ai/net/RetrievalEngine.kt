package com.penguiniq.ai.net

import kotlin.math.sqrt

/*
 * Phase 5 — Kotlin retrieval engine: exact port of lab retrieval.py
 * (reference only; the lab files stay untracked and are never compiled in).
 *
 * Preserved exactly: subject code maps, [a-z]{4,} keyword signal,
 * example/diagram type signals, chapter fallback (chapter_no -> _CHNN_ id
 * -> section path), dedupe-first-wins, hybrid weights, (score, similarity,
 * id) descending sort, end-backwards concept-mix replacement with re-sort,
 * five-type eligibility with soft priority, section round-robin, and the
 * min(eligible, max(25, floor(sections * 0.90))) budget.
 *
 * Deliberate mobile divergences (documented, selection-identical): the
 * chapter-units read omits embed_text (vectors would bloat responses);
 * display_text is kept because Phase 6 generation consumes it.
 */

const val RETRIEVAL_CANDIDATE_COUNT = 30
const val RETRIEVAL_FINAL_K = 6
const val RETRIEVAL_MIN_CONCEPT = 2
const val EXERCISE_MIN_BUDGET = 25
const val EXERCISE_SECTION_FRACTION = 0.90

const val VECTOR_WEIGHT = 0.70
const val KEYWORD_WEIGHT = 0.20
const val TYPE_WEIGHT = 0.05
const val CHAPTER_WEIGHT = 0.10

val SUBJECT_CODES: Map<String, String> = mapOf(
    "PHY" to "PHY",
    "PHYSICS" to "PHY",
    "CHE" to "CHE",
    "CHEMISTRY" to "CHE",
    "BIO" to "BIO",
    "BIOLOGY" to "BIO",
    "MTH1" to "MTH1",
    "MATHS1" to "MTH1",
    "MATHS 1" to "MTH1",
    "MATH 1" to "MTH1",
    "MTH2" to "MTH2",
    "MATHS2" to "MTH2",
    "MATHS 2" to "MTH2",
    "MATH 2" to "MTH2",
)

val SUBJECT_NAMES: Map<String, String> = mapOf(
    "PHY" to "Physics",
    "CHE" to "Chemistry",
    "BIO" to "Biology",
    "MTH1" to "Maths 1",
    "MTH2" to "Maths 2",
)

val ALL_EXERCISE_UNIT_TYPES: List<String> = listOf("concept", "example", "table", "diagram", "note")

/** Soft ordering only; every type remains eligible. */
val EXERCISE_TYPE_PRIORITY: Map<String, Int> = mapOf(
    "concept" to 0,
    "example" to 1,
    "table" to 2,
    "diagram" to 3,
    "note" to 4,
)

private val WORD_RE = Regex("[a-z]{4,}")
private val CHAPTER_ID_RE = Regex("(?:^|_)CH(\\d+)(?:_|$)", RegexOption.IGNORE_CASE)
private val CHAPTER_PATH_RE = Regex("\\bCh(?:apter)?\\s*(\\d+)\\b", RegexOption.IGNORE_CASE)
private val DIGIT_RE = Regex("\\d")
private val DIAGRAM_SIGNAL_RE = Regex("diagram|figure|label|dikha|draw")

fun normalizeSubjectCode(input: String): String {
    val key = input.trim().replace(Regex("\\s+"), " ").uppercase()
    return SUBJECT_CODES[key] ?: throw IllegalArgumentException("unknown subject")
}

/** L2-normalizes an embedding for cosine-via-dot RPC comparison. */
fun normalizeEmbedding(values: List<Float>): List<Float> {
    if (values.isEmpty()) throw IllegalArgumentException("empty embedding")
    var norm = 0.0
    for (value in values) norm += value * value
    norm = sqrt(norm)
    if (norm == 0.0) throw IllegalArgumentException("zero-norm embedding")
    return values.map { (it / norm).toFloat() }
}

fun keywordScore(query: String, unitTitle: String, displayText: String): Double {
    val queryWords = WORD_RE.findAll(query.lowercase()).map { it.value }.toSet()
    if (queryWords.isEmpty()) return 0.0
    val blobWords = WORD_RE.findAll("$unitTitle $displayText".lowercase()).map { it.value }.toSet()
    return (queryWords intersect blobWords).size.toDouble() / queryWords.size.toDouble()
}

fun typeBoost(query: String, unitType: String): Double {
    val lower = query.lowercase()
    val type = unitType.lowercase()
    if (type == "example" && (DIGIT_RE.containsMatchIn(lower) || '=' in lower)) return 1.0
    if (type == "diagram" && DIAGRAM_SIGNAL_RE.containsMatchIn(lower)) return 1.0
    return 0.0
}

/**
 * Chapter metadata without requiring an RPC change: explicit chapter_no,
 * then the stable parser _CHNN_ id component, then the section path.
 */
fun chapterFromUnit(chapterNo: Int?, unitId: String, sectionPath: String): Int? {
    if (chapterNo != null) return chapterNo
    CHAPTER_ID_RE.find(unitId)?.let { return it.groupValues[1].toIntOrNull() }
    CHAPTER_PATH_RE.find(sectionPath)?.let { return it.groupValues[1].toIntOrNull() }
    return null
}

/** Final ranked unit with the lab diagnostic fields. */
data class RankedUnit(
    val unit: RetrievedUnit,
    val score: Double,
    val vectorSimilarity: Double,
    val keyword: Double,
    val typeSignal: Double,
    val chapterSignal: Double,
)

private data class RankCandidate(
    val id: String,
    val title: String,
    val text: String,
    val sectionPath: String,
    val pageStart: Int?,
    val pageEnd: Int?,
    val unitType: UnitType,
    val similarity: Double,
    val chapterNo: Int?,
)

private fun RpcUnitRow.toCandidate(): RankCandidate = RankCandidate(
    id = id,
    title = unitTitle,
    text = displayText,
    sectionPath = sectionPath,
    pageStart = pageStart,
    pageEnd = pageEnd,
    unitType = UnitType.fromId(unitType.lowercase()) ?: UnitType.CONCEPT,
    similarity = similarity,
    chapterNo = chapterFromUnit(null, id, sectionPath),
)

private fun rankCandidates(
    query: String,
    candidates: List<RankCandidate>,
    chapter: Int?,
    citationBase: Int = 0,
): List<RankedUnit> {
    val queryLower = query.lowercase()
    return candidates.mapIndexed { index, candidate ->
        val lexical = keywordScore(query, candidate.title, candidate.text)
        val typeSignal = typeBoost(queryLower, candidate.unitType.id)
        val chapterSignal = if (chapter != null && candidate.chapterNo == chapter) 1.0 else 0.0
        val score = VECTOR_WEIGHT * candidate.similarity +
            KEYWORD_WEIGHT * lexical +
            TYPE_WEIGHT * typeSignal +
            CHAPTER_WEIGHT * chapterSignal
        RankedUnit(
            unit = RetrievedUnit(
                unitId = candidate.id,
                citationId = "u${citationBase + index + 1}",
                title = candidate.title,
                unitType = candidate.unitType,
                subject = "",
                chapter = candidate.chapterNo?.let { "Chapter $it" },
                sectionNo = null,
                sectionTitle = null,
                source = candidate.sectionPath,
                pageStart = candidate.pageStart,
                pageEnd = candidate.pageEnd,
                text = candidate.text,
                score = score,
                rankMetadata = RankMetadata(
                    cosine = candidate.similarity,
                    keywordOverlap = lexical,
                    typeBoost = typeSignal,
                    chapterBoost = chapterSignal,
                    finalScore = score,
                ),
            ),
            score = score,
            vectorSimilarity = candidate.similarity,
            keyword = lexical,
            typeSignal = typeSignal,
            chapterSignal = chapterSignal,
        )
    }.sortedWith(
        compareByDescending<RankedUnit> { it.score }
            .thenByDescending { it.vectorSimilarity }
            .thenByDescending { it.unit.unitId },
    )
}

/** End-backwards concept replacement with re-sort; mirrors the reference. */
fun ensureConceptMix(
    ranked: List<RankedUnit>,
    finalK: Int,
    minConcept: Int = RETRIEVAL_MIN_CONCEPT,
): List<RankedUnit> {
    val selected = ranked.take(finalK).toMutableList()
    if (finalK < 2 || minConcept <= 0) return selected
    val target = minOf(minConcept, finalK)
    var conceptCount = selected.count { it.unit.unitType == UnitType.CONCEPT }
    if (conceptCount >= target) return selected
    val selectedIds = selected.map { it.unit.unitId }.toSet()
    val replacements = ranked.drop(finalK).filter {
        it.unit.unitType == UnitType.CONCEPT && it.unit.unitId !in selectedIds
    }
    val replacePositions = selected.indices
        .filter { selected[it].unit.unitType != UnitType.CONCEPT }
        .sortedDescending()
    for ((replacement, position) in replacements.zip(replacePositions)) {
        selected[position] = replacement
        conceptCount++
        if (conceptCount >= target) break
    }
    return selected.sortedWith(
        compareByDescending<RankedUnit> { it.score }
            .thenByDescending { it.vectorSimilarity }
            .thenByDescending { it.unit.unitId },
    )
}

/** Engine retrieval output with lab-compatible diagnostics. */
data class EngineRetrieval(
    val query: String,
    val subjectCode: String,
    val classNumber: Int,
    val chapter: Int?,
    val candidatesRequested: Int,
    val candidatesReceived: Int,
    val finalK: Int,
    val units: List<RankedUnit>,
) {
    val topScore: Double
        get() = units.firstOrNull()?.score ?: 0.0
}

class RetrievalEngine(
    private val gemini: GeminiClient,
    private val supabase: SupabaseClient,
    private val candidateCount: Int = RETRIEVAL_CANDIDATE_COUNT,
    private val finalK: Int = RETRIEVAL_FINAL_K,
) {
    /**
     * Normal query retrieval: validate scope, embed (normalized), RPC with
     * filter_chapter ALWAYS null, dedupe first-wins, rerank, concept mix.
     */
    suspend fun retrieve(
        query: String,
        subject: String,
        chapter: Int? = null,
        classNumber: Int = 11,
        requestId: String? = null,
    ): EngineRetrieval {
        val cleanQuery = query.trim().takeIf { it.isNotEmpty() }
            ?: throw BridgedFailure(NetworkFailure.Validation(requestId, "query must be non-empty"))
        val code = try {
            normalizeSubjectCode(subject)
        } catch (e: IllegalArgumentException) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "unknown subject"))
        }
        if (classNumber != 11 && classNumber != 12) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "class must be 11 or 12"))
        }
        if (chapter != null && chapter <= 0) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "chapter must be positive"))
        }
        val rawVector = gemini.embedQuery(cleanQuery, requestId)
        val vector = try {
            normalizeEmbedding(rawVector)
        } catch (e: IllegalArgumentException) {
            throw BridgedFailure(NetworkFailure.MalformedResponse(requestId, providerId = "gemini"))
        }
        val rows = supabase.matchUnits(vector, classNumber, code, candidateCount, requestId)
        // Dedupe first-wins in candidate order, then normalise.
        val seen = LinkedHashSet<String>()
        val candidates = rows.filter { seen.add(it.id) }.map { it.toCandidate() }
        val ranked = rankCandidates(cleanQuery, candidates, chapter)
        val finalUnits = ensureConceptMix(ranked, finalK).mapIndexed { index, unit ->
            unit.copy(unit = unit.unit.copy(subject = SUBJECT_NAMES[code] ?: code, citationId = "u${index + 1}"))
        }
        return EngineRetrieval(
            query = cleanQuery,
            subjectCode = code,
            classNumber = classNumber,
            chapter = chapter,
            candidatesRequested = candidateCount,
            candidatesReceived = candidates.size,
            finalK = finalK,
            units = finalUnits,
        )
    }

    /** One exercise source unit with full provenance metadata. */
    data class ExerciseSource(
        val unitId: String,
        val sectionNo: String?,
        val sectionTitle: String?,
        val sectionOrdinal: Int,
        val chapterNo: Int?,
        val unitType: UnitType,
        val noteRole: String?,
        val pageStart: Int?,
        val pageEnd: Int?,
        val refFigures: List<String>,
        val eqNumbers: List<String>,
        val qualitySignals: Int,
        val title: String,
        val text: String,
        val source: String,
    )

    data class ExerciseSelection(
        val subjectCode: String,
        val classNumber: Int,
        val chapter: Int,
        val budget: Int,
        val eligibleCount: Int,
        val sectionCount: Int,
        val units: List<ExerciseSource>,
    )

    /**
     * Deterministic chapter source selection: eligible load, per-section
     * soft-priority order, dynamic budget, section round-robin. No embedding
     * or vector RPC is used.
     */
    suspend fun selectChapterUnits(
        subject: String,
        chapter: Int,
        classNumber: Int = 11,
        budget: Int? = null,
        requestId: String? = null,
    ): ExerciseSelection {
        val code = try {
            normalizeSubjectCode(subject)
        } catch (e: IllegalArgumentException) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "unknown subject"))
        }
        if (classNumber != 11 && classNumber != 12) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "class must be 11 or 12"))
        }
        if (chapter <= 0) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "chapter must be positive"))
        }
        // Explicit budgets are validated before any IO: an invalid budget
        // must fail fast with zero requests issued.
        if (budget != null && budget <= 0) {
            throw BridgedFailure(NetworkFailure.Validation(requestId, "budget must be positive"))
        }
        val rows = supabase.readChapterUnits(classNumber, code, chapter, ALL_EXERCISE_UNIT_TYPES, requestId)
        val groups = sortedMapOf<Int, MutableList<ExerciseUnitRow>>()
        for (row in rows) {
            groups.getOrPut(row.sectionOrdinal) { mutableListOf() }.add(row)
        }
        for (sectionUnits in groups.values) {
            sectionUnits.sortWith(
                compareBy<ExerciseUnitRow> { EXERCISE_TYPE_PRIORITY[it.unitType.lowercase()] ?: EXERCISE_TYPE_PRIORITY.size }
                    .thenByDescending { qualitySignals(it) }
                    .thenBy { it.id },
            )
        }
        val sectionCount = groups.size
        val selectionBudget = if (budget == null) {
            minOf(rows.size, maxOf(EXERCISE_MIN_BUDGET, (sectionCount * EXERCISE_SECTION_FRACTION).toInt()))
        } else {
            minOf(rows.size, budget)
        }
        val orderedSections = groups.keys.sorted()
        val selected = mutableListOf<ExerciseUnitRow>()
        var round = 0
        while (selected.size < selectionBudget) {
            var added = false
            for (section in orderedSections) {
                val units = groups[section] ?: continue
                if (round < units.size) {
                    selected.add(units[round])
                    added = true
                    if (selected.size >= selectionBudget) break
                }
            }
            if (!added) break
            round++
        }
        return ExerciseSelection(
            subjectCode = code,
            classNumber = classNumber,
            chapter = chapter,
            budget = selectionBudget,
            eligibleCount = rows.size,
            sectionCount = sectionCount,
            units = selected.map { it.toSource() },
        )
    }

    private fun qualitySignals(row: ExerciseUnitRow): Int {
        var count = 0
        if (row.hasDefinition) count++
        if (row.hasFormula) count++
        if (row.hasDerivation) count++
        if (row.hasNumbers) count++
        if (row.isTheorem) count++
        return count
    }

    private fun ExerciseUnitRow.toSource(): ExerciseSource = ExerciseSource(
        unitId = id,
        sectionNo = sectionNo,
        sectionTitle = sectionTitle,
        sectionOrdinal = sectionOrdinal,
        chapterNo = chapterNo,
        unitType = UnitType.fromId(unitType.lowercase()) ?: UnitType.CONCEPT,
        noteRole = noteRole,
        pageStart = pageStart,
        pageEnd = pageEnd,
        refFigures = refFigures,
        eqNumbers = eqNumbers,
        qualitySignals = qualitySignals(this),
        title = unitTitle,
        text = displayText,
        source = sectionPath,
    )
}
