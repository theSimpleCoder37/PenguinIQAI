package com.penguiniq.ai.ui.markdown

/*
 * Phase SVG-M1 — diagram blocks in an AI answer.
 *
 * The model emits diagrams as fenced ```svg blocks (see the prompt contract).
 * Markdown must never see that fence: the raw XML would be escaped into a code
 * block, and during streaming a half-written document would flash on screen.
 * So the text is split into ordered RenderBlocks before markdown parsing:
 *
 *   [Text(markdown)] [Diagram(svg)] [Text] ... [Diagram] [Text]
 *
 * This file is pure Kotlin (no Compose, no Android) so every rule below is
 * JVM-testable — the same reason StreamRender.kt keeps its segmenter pure.
 *
 * Streaming rule: an OPEN fence is never rendered as content. Inside a live
 * stream it becomes DiagramOpen (a pending card); at settle time it becomes
 * DiagramInvalid(INCOMPLETE). The raw XML is never shown to the student.
 */

/** One renderable piece of an AI answer, in document order. */
sealed interface RenderBlock {
    /**
     * Normal markdown+LaTeX text. [streaming] keeps the existing per-segment
     * streaming behaviour for math (an incomplete `$$` still renders as a
     * streaming block) even when a message is split into several blocks.
     */
    data class Text(val markdown: String, val streaming: Boolean = false) : RenderBlock

    /** A complete, sanitised SVG document. */
    data class Diagram(val svg: String, val ordinal: Int) : RenderBlock

    /**
     * Streaming only: a diagram fence is open and its document is still
     * arriving. The UI shows a pending card, never the partial XML.
     */
    data class DiagramOpen(val ordinal: Int, val receivedChars: Int) : RenderBlock

    /** A diagram block that cannot be drawn safely. The UI shows a short card. */
    data class DiagramInvalid(val ordinal: Int, val reason: SvgRejectReason) : RenderBlock
}

/** Why an SVG block was not handed to the renderer. Never shown verbatim. */
enum class SvgRejectReason {
    EMPTY,
    /** The fence closed (or the stream ended) without producing a full `<svg>…</svg>`. */
    INCOMPLETE,
    /** Content is not an SVG document (no `<svg>` root). */
    NOT_SVG,
    TOO_LARGE,
    TOO_MANY_ELEMENTS,
    TOO_DEEP,
    /** Element outside the prompt contract's allow-list (script, image, style, …). */
    UNSUPPORTED_TAG,
    /** `on*=` handlers and similar active content. */
    FORBIDDEN_ATTRIBUTE,
    /** `href`/`xlink:href` that is not a local `#fragment`, plus remote/`data:` URLs. */
    EXTERNAL_REFERENCE,
    /** `<!DOCTYPE>` / `<!ENTITY>` / `<?xml-stylesheet?>` declarations. */
    DECLARATION,
}

/** Blocks plus the next free diagram ordinal, so callers can chain segments. */
data class SvgExtraction(
    val blocks: List<RenderBlock>,
    val nextOrdinal: Int,
)

/**
 * Splits [text] into text and diagram blocks.
 *
 * @param streaming true while tokens are still arriving: an unclosed diagram
 *   fence becomes [RenderBlock.DiagramOpen] instead of an invalid block.
 * @param startOrdinal ordinal for the first diagram found (keeps numbering
 *   stable when a message is rendered as several segments).
 */
fun extractSvgBlocks(
    text: String,
    streaming: Boolean,
    startOrdinal: Int = 0,
): SvgExtraction {
    if (text.isEmpty()) return SvgExtraction(emptyList(), startOrdinal)

    val lines = lineRanges(text)
    val blocks = mutableListOf<RenderBlock>()
    var ordinal = startOrdinal
    var cursorLine = 0
    var textStart = 0

    fun flushText(untilOffset: Int) {
        if (untilOffset <= textStart) return
        val slice = text.substring(textStart, untilOffset)
        // Whitespace-only slices between blocks would only add vertical gap;
        // the diagram card owns its own spacing. Real paragraph breaks stay.
        if (slice.isNotBlank()) blocks += RenderBlock.Text(slice.trim { it == '\n' || it == '\r' }, streaming)
    }

    while (cursorLine < lines.size) {
        val line = lines[cursorLine]
        val raw = text.substring(line.start, line.end)
        val fence = matchFenceOpen(raw)
        if (fence == null) {
            cursorLine++
            continue
        }

        val close = findFenceClose(text, lines, cursorLine + 1, fence)
        val isDiagram = fence.info.split(WHITESPACE).firstOrNull()?.lowercase() == "svg"

        if (!isDiagram) {
            if (close == null) break // unclosed ordinary fence: markdown owns it
            cursorLine = close + 1
            continue
        }

        flushText(line.start)
        if (close == null) {
            if (streaming) {
                // How much of the document has arrived after the opening line.
                val received = (text.length - (line.end + 1)).coerceAtLeast(0)
                blocks += RenderBlock.DiagramOpen(ordinal, received)
            } else {
                blocks += RenderBlock.DiagramInvalid(ordinal, SvgRejectReason.INCOMPLETE)
            }
            ordinal++
            textStart = text.length
            cursorLine = lines.size
            break
        }

        val svg = contentOf(text, lines, cursorLine + 1, close)
        val reason = SvgSanitizer.check(svg)
        blocks += if (reason == null) {
            RenderBlock.Diagram(svg, ordinal)
        } else {
            RenderBlock.DiagramInvalid(ordinal, reason)
        }
        ordinal++
        cursorLine = close + 1
        textStart = if (cursorLine < lines.size) lines[cursorLine].start else text.length
    }

    flushText(text.length)
    return SvgExtraction(blocks, ordinal)
}

/**
 * Human-readable label for a diagram: `<title>` first, then `<desc>`.
 * Pure and JVM-tested so TalkBack copy never depends on the renderer.
 * Returns null when the document has neither (caller falls back to an ordinal).
 */
fun svgAccessibilityLabel(svg: String): String? {
    val title = firstTextElement(svg, "title")
    val desc = firstTextElement(svg, "desc")
    return (title ?: desc)?.take(160)
}

private fun firstTextElement(svg: String, tag: String): String? {
    val m = Regex("<$tag[^>]*>(.*?)</$tag>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        .find(svg) ?: return null
    val raw = m.groupValues[1]
        .replace("<![CDATA[", "")
        .replace("]]>", "")
        .replace(Regex("<[^>]+>"), " ")
    val text = decodeXmlEntities(raw).replace(WHITESPACE, " ").trim()
    return text.takeIf { it.isNotEmpty() }
}

private fun decodeXmlEntities(text: String): String = text
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&apos;", "'")
    .replace("&amp;", "&")

/** Checks that an SVG string is safe and within budget. Null means "render it". */
object SvgSanitizer {
    /** Hard ceiling; the prompt contract's soft budget is far smaller (~8 KB). */
    const val MAX_CHARS = 64_000
    const val MAX_ELEMENTS = 300
    const val MAX_DEPTH = 16

    /**
     * Elements the prompt contract allows. Everything else is rejected, which
     * also blocks script/foreignObject/style/image and unknown future tags.
     */
    val ALLOWED_TAGS: Set<String> = setOf(
        "svg", "g", "defs", "title", "desc",
        "rect", "circle", "ellipse", "line", "polyline", "polygon", "path",
        "text", "tspan", "marker", "use",
        "lineargradient", "radialgradient", "stop",
        "clippath",
    )

    private val CLOSE_ROOT_RE = Regex("""</svg\s*>\s*$""", RegexOption.IGNORE_CASE)
    private val TAG_RE = Regex("""<(/?)([A-Za-z][\w:.]*)((?:[^>"']|"[^"]*"|'[^']*')*)>""")
    private val EVENT_ATTR_RE = Regex("""\son[a-z]+\s*=""", RegexOption.IGNORE_CASE)
    private val EXTERNAL_HREF_RE = Regex("""(?:xlink:)?href\s*=\s*["']\s*(?!#)""", RegexOption.IGNORE_CASE)
    private val DECLARATION_RE = Regex("""<!\s*(?:DOCTYPE|ENTITY)|<\?xml-stylesheet""", RegexOption.IGNORE_CASE)
    /** A data: URI is never legitimate here (no <image> support) and can hide payloads. */
    private val DATA_URI_RE = Regex("""\bdata:[^\s"'<>]""", RegexOption.IGNORE_CASE)

    /** Returns null when the document may be rendered. */
    fun check(svg: String): SvgRejectReason? {
        val trimmed = svg.trim()
        if (trimmed.isEmpty()) return SvgRejectReason.EMPTY
        if (trimmed.length > MAX_CHARS) return SvgRejectReason.TOO_LARGE
        // Declarations first: a DOCTYPE/ENTITY must never be described as merely
        // "not svg", and its presence is always a rejection.
        if (DECLARATION_RE.containsMatchIn(trimmed)) return SvgRejectReason.DECLARATION

        // The first real tag must be the <svg> root (an XML prolog and
        // comments may precede it, which is why this is tag-based, not prefix-based).
        val first = TAG_RE.find(trimmed) ?: return SvgRejectReason.NOT_SVG
        if (first.groupValues[1] == "/" || first.groupValues[2].lowercase() != "svg") {
            return SvgRejectReason.NOT_SVG
        }
        if (!CLOSE_ROOT_RE.containsMatchIn(trimmed)) return SvgRejectReason.INCOMPLETE
        if (EVENT_ATTR_RE.containsMatchIn(trimmed)) return SvgRejectReason.FORBIDDEN_ATTRIBUTE
        if (EXTERNAL_HREF_RE.containsMatchIn(trimmed)) return SvgRejectReason.EXTERNAL_REFERENCE
        if (DATA_URI_RE.containsMatchIn(trimmed)) return SvgRejectReason.EXTERNAL_REFERENCE

        var depth = 0
        var elements = 0
        var roots = 0
        for (match in TAG_RE.findAll(trimmed)) {
            val closing = match.groupValues[1] == "/"
            val name = match.groupValues[2].lowercase()
            val attrs = match.groupValues[3]
            if (closing) {
                depth = (depth - 1).coerceAtLeast(0)
                continue
            }
            if (name !in ALLOWED_TAGS) return SvgRejectReason.UNSUPPORTED_TAG
            // Two documents in one fence cannot be rendered: KSVG parses the
            // first root and treats the rest as junk. Reject instead of
            // silently dropping the second diagram.
            if (name == "svg" && ++roots > 1) return SvgRejectReason.NOT_SVG
            elements++
            if (elements > MAX_ELEMENTS) return SvgRejectReason.TOO_MANY_ELEMENTS
            val selfClosing = attrs.trimEnd().endsWith("/")
            if (!selfClosing) {
                depth++
                if (depth > MAX_DEPTH) return SvgRejectReason.TOO_DEEP
            }
        }
        // No start tag at all (e.g. "<svg/>" would be one; this catches junk
        // that merely contains the root markers inside text).
        if (elements == 0) return SvgRejectReason.NOT_SVG
        return null
    }
}

// ---------------------------------------------------------------------------
// Fence scanning
// ---------------------------------------------------------------------------

private val WHITESPACE = Regex("""\s+""")

/** 0–3 leading spaces, then 3+ backticks or tildes, then the info string. */
private val FENCE_OPEN_RE = Regex("""^ {0,3}(`{3,}|~{3,})(.*)$""")

/** Closing fence: same marker character, at least as long, nothing after it. */
private val FENCE_CLOSE_RE = Regex("""^ {0,3}(`{3,}|~{3,})\s*$""")

private data class FenceOpen(val char: Char, val length: Int, val info: String)

private data class LineRange(val start: Int, val end: Int)

private fun lineRanges(text: String): List<LineRange> {
    val out = ArrayList<LineRange>(64)
    var start = 0
    while (start <= text.length) {
        val nl = text.indexOf('\n', start)
        val end = if (nl < 0) text.length else nl
        out += LineRange(start, end)
        if (nl < 0) break
        start = nl + 1
    }
    return out
}

private fun stripCr(line: String): String = line.trimEnd('\r')

private fun matchFenceOpen(rawLine: String): FenceOpen? {
    val line = stripCr(rawLine)
    val m = FENCE_OPEN_RE.matchEntire(line) ?: return null
    val marker = m.groupValues[1]
    val info = m.groupValues[2].trim()
    // CommonMark: a backtick fence's info string may not contain a backtick.
    if (marker[0] == '`' && info.contains('`')) return null
    return FenceOpen(marker[0], marker.length, info)
}

/** Index of the matching closing fence line, or null. */
private fun findFenceClose(
    text: String,
    lines: List<LineRange>,
    from: Int,
    open: FenceOpen,
): Int? {
    for (i in from until lines.size) {
        val line = stripCr(text.substring(lines[i].start, lines[i].end))
        val m = FENCE_CLOSE_RE.matchEntire(line) ?: continue
        val marker = m.groupValues[1]
        if (marker[0] == open.char && marker.length >= open.length) return i
    }
    return null
}

private fun contentOf(text: String, lines: List<LineRange>, from: Int, to: Int): String {
    if (from >= to) return ""
    val sb = StringBuilder()
    for (i in from until to) {
        if (sb.isNotEmpty()) sb.append('\n')
        sb.append(stripCr(text.substring(lines[i].start, lines[i].end)))
    }
    return sb.toString()
}
