package com.penguiniq.ai.ui.markdown

/**
 * Phase P1 — deterministic "the student asked for a picture and did not get one" check.
 *
 * Why this exists: prompts strongly encourage diagrams, but a model can still answer
 * an explicitly visual question with prose. One bounded retry fixes the common case
 * without touching the normal streaming path.
 *
 * Design rules:
 *  - Pure + JVM-tested, so the decision is deterministic and cheap (no network).
 *  - Conservative: a false negative only loses one nice-to-have diagram, while a
 *    false positive costs an API call. Requiring an explicit visual word keeps it tight.
 *  - Hinglish aware, because students type "diagram banao", not only "draw a diagram".
 */
object DiagramRequest {

    /** Words/phrases that make the request explicitly visual. */
    private val VISUAL_CUES: List<Regex> = listOf(
        Regex("""\bdiagram\b""", RegexOption.IGNORE_CASE),
        Regex("""\bdraw\b""", RegexOption.IGNORE_CASE),
        Regex("""\bdrawing\b""", RegexOption.IGNORE_CASE),
        Regex("""\bsketch\b""", RegexOption.IGNORE_CASE),
        Regex("""\blabel(?:led|ed)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bgraph\b""", RegexOption.IGNORE_CASE),
        Regex("""\bplot\b""", RegexOption.IGNORE_CASE),
        Regex("""\bflow ?chart\b""", RegexOption.IGNORE_CASE),
        Regex("""\bcircuit\b""", RegexOption.IGNORE_CASE),
        Regex("""\bray diagram\b""", RegexOption.IGNORE_CASE),
        Regex("""\bfree[- ]body\b""", RegexOption.IGNORE_CASE),
        Regex("""\bapparatus\b""", RegexOption.IGNORE_CASE),
        Regex("""\bstructure of\b""", RegexOption.IGNORE_CASE),
        Regex("""\bmechanism\b""", RegexOption.IGNORE_CASE),
        Regex("""\bcross[- ]section\b""", RegexOption.IGNORE_CASE),
        Regex("""\bchitra\b""", RegexOption.IGNORE_CASE),
        Regex("""\bchitr\b""", RegexOption.IGNORE_CASE),
        Regex("""\bdiagram (?:banao|banado|banaye|chahiye)\b""", RegexOption.IGNORE_CASE),
    )

    /** Answers shorter than this are treated as refusals/one-liners, not teachable answers. */
    private const val MIN_ANSWER_CHARS = 160

    /** A repaired fence larger than this is not appended (pathological model output). */
    const val MAX_FENCE_CHARS = 20_000

    /**
     * True when the student explicitly asked for a visual and [answer] contains no
     * renderable diagram fence.
     */
    fun needs(query: String, answer: String): Boolean {
        if (query.isBlank() || answer.length < MIN_ANSWER_CHARS) return false
        if (containsDiagram(answer)) return false
        return VISUAL_CUES.any { it.containsMatchIn(query) }
    }

    /** A closed ```svg fence is what the renderer consumes; anything else is not a diagram. */
    fun containsDiagram(answer: String): Boolean =
        extractSvgBlocks(answer, streaming = false).blocks.any { it is RenderBlock.Diagram }

    /**
     * Extracts the first usable diagram from a diagram-only reply and returns it as a
     * normal ```svg fence, or null when the reply contains no renderable document.
     */
    fun firstDiagramFence(reply: String): String? {
        val blocks = extractSvgBlocks(reply, streaming = false).blocks
        val svg = blocks.filterIsInstance<RenderBlock.Diagram>().firstOrNull()?.svg ?: return null
        return "```svg\n" + svg.trim() + "\n```"
    }
}
