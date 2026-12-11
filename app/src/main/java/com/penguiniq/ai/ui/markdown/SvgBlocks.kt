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
     *
     * [plain] is the bounded fallback for an oversized live tail: render the
     * source literally instead of re-parsing a huge incomplete block on every
     * frame. [monospace] is used for an open code fence/table; prose stays in
     * the body font. Plain text is never persisted and is replaced by the rich
     * render as soon as the block closes.
     */
    data class Text(
        val markdown: String,
        val streaming: Boolean = false,
        val plain: Boolean = false,
        val monospace: Boolean = false,
    ) : RenderBlock

    /** A complete, sanitised SVG document. */
    data class Diagram(val svg: String, val ordinal: Int) : RenderBlock

    /**
     * Streaming only: a diagram fence is open and its document is still
     * arriving. The UI shows a pending card, never the partial XML.
     */
    data class DiagramOpen(
        val ordinal: Int,
        val receivedChars: Int,
        /** Layout hint from the partial stream so the card keeps its final height. */
        val aspectHint: Float? = null,
    ) : RenderBlock

    /** A diagram block that cannot be drawn safely. The UI shows a short card. */
    data class DiagramInvalid(val ordinal: Int, val reason: SvgRejectReason) : RenderBlock
}

/**
 * Aspect ratio from the `viewBox` attribute, without parsing the document.
 *
 * Used to reserve the exact card height **before** KSVG finishes parsing, so a
 * diagram never makes the answer jump while the student is reading/streaming.
 * Returns null when the viewBox is missing or implausible (the caller falls back
 * to the renderer's measured ratio).
 */
fun svgViewBoxAspect(svg: String): Float? {
    val m = VIEW_BOX_RE.find(svg) ?: return null
    val w = m.groupValues[1].toFloatOrNull() ?: return null
    val h = m.groupValues[2].toFloatOrNull() ?: return null
    if (w <= 0f || h <= 0f) return null
    val ratio = w / h
    return ratio.takeIf { it.isFinite() && it in 0.05f..20f }
}

private val VIEW_BOX_RE = Regex(
    """viewBox\s*=\s*["']\s*[-0-9.]+[\s,]+[-0-9.]+[\s,]+([0-9.]+)(?:[\s,]+)([0-9.]+)\s*["']""",
    RegexOption.IGNORE_CASE,
)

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

    fun addText(raw: String) {
        // Whitespace-only slices between blocks would only add vertical gap;
        // the diagram card owns its own spacing. Real paragraph breaks stay.
        val trimmed = raw.trim { it == '\n' || it == '\r' }
        if (trimmed.isNotBlank()) blocks += RenderBlock.Text(trimmed, streaming)
    }

    /**
     * Emits one text slice, pulling out any *unfenced* `<svg>…</svg>` document.
     * Models sometimes skip the fence entirely; without this the whole answer
     * would show raw XML. A short or non-svg candidate stays plain text so a
     * prose mention of `<svg>` never becomes a broken card.
     */
    fun emitSlice(slice: String) {
        if (containsCodeRegion(slice)) {
            addText(slice)
            return
        }
        var rest = slice
        while (true) {
            val open = findSvgOpen(rest, 0)
            if (open < 0) break
            val end = INLINE_SVG_END.find(rest, open)
            val head = rest.substring(0, open)
            if (end == null) {
                val candidate = rest.substring(open)
                if (!streaming && candidate.length <= INLINE_MIN_CHARS) break
                addText(head)
                blocks += if (streaming) {
                    RenderBlock.DiagramOpen(ordinal, candidate.length)
                } else {
                    RenderBlock.DiagramInvalid(ordinal, SvgRejectReason.INCOMPLETE)
                }
                ordinal++
                rest = ""
                break
            }
            val doc = rest.substring(open, end.range.last + 1)
            // Too short to be a real figure: keep the mention as text.
            if (doc.length < INLINE_MIN_CHARS) break
            val reason = SvgSanitizer.check(doc)
            addText(head)
            val accepted = when {
                reason == null -> doc
                else -> SvgSanitizer.repair(doc)
            }
            blocks += if (accepted != null) {
                RenderBlock.Diagram(SvgQuality.polishSvg(accepted), ordinal)
            } else {
                RenderBlock.DiagramInvalid(ordinal, reason ?: SvgRejectReason.NOT_SVG)
            }
            ordinal++
            rest = rest.substring(end.range.last + 1)
        }
        addText(rest)
    }

    fun flushText(untilOffset: Int) {
        if (untilOffset <= textStart) return
        emitSlice(text.substring(textStart, untilOffset))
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
        val diagramFence = isDiagramInfo(fence.info)

        if (!diagramFence) {
            if (close == null) break // unclosed ordinary fence: markdown owns it
            cursorLine = close + 1
            continue
        }

        // `xml`/`html` fences are only consumed when the body really is an SVG;
        // otherwise the fence belongs to the markdown renderer as code.
        val fencedSvg = if (close != null) contentOf(text, lines, cursorLine + 1, close) else null
        val strictInfo = fence.info.split(WHITESPACE).firstOrNull()?.lowercase() == "svg"
        // An unclosed `xml`/`html` fence has no body to inspect: it is the
        // markdown renderer's problem, not a diagram that is still streaming.
        if (!strictInfo && close == null) break
        if (close != null && !strictInfo && fencedSvg != null) {
            val notSvg = SvgSanitizer.check(fencedSvg) != null && SvgSanitizer.repair(fencedSvg) == null
            if (notSvg) {
                cursorLine = close + 1
                continue
            }
        }

        flushText(line.start)
        if (close == null) {
            if (streaming) {
                // How much of the document has arrived after the opening line.
                val received = (text.length - (line.end + 1)).coerceAtLeast(0)
                blocks += RenderBlock.DiagramOpen(
                    ordinal = ordinal,
                    receivedChars = received,
                    aspectHint = svgViewBoxAspect(
                        text.substring((line.end + 1).coerceAtMost(text.length)),
                    ),
                )
            } else {
                blocks += RenderBlock.DiagramInvalid(ordinal, SvgRejectReason.INCOMPLETE)
            }
            ordinal++
            textStart = text.length
            cursorLine = lines.size
            break
        }

        val body = contentOf(text, lines, cursorLine + 1, close)
        val reason = SvgSanitizer.check(body)
        // Recover a valid figure when the model only added decorative markup
        // (a <style> block, a filter def, an <image>); see SvgSanitizer.repair.
        val accepted = when {
            reason == null -> body
            else -> SvgSanitizer.repair(body)
        }
        // Then drop/clamp unusable leaves (empty text, text at the origin, wild
        // font sizes, NaN geometry) without ever losing the figure.
        blocks += if (accepted != null) {
            RenderBlock.Diagram(SvgQuality.polishSvg(accepted), ordinal)
        } else {
            RenderBlock.DiagramInvalid(ordinal, reason ?: SvgRejectReason.NOT_SVG)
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
        "text", "tspan", "textpath", "marker", "use", "symbol",
        "lineargradient", "radialgradient", "stop",
        "clippath", "mask", "pattern",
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

    private val BANNED_ELEMENT_RE = Regex(
        """<\s*(style|filter|foreignObject|script|animate|animatetransform|animatemotion|animatecolor)\b[^>]*>.*?<\s*/\s*\1\s*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val BANNED_LEAF_RE = Regex(
        """<\s*(image|iframe)\b[^>]*?/?>""",
        RegexOption.IGNORE_CASE,
    )
    private val FILTER_ATTR_RE = Regex("""\s+filter\s*=\s*("[^"]*"|'[^']*')""", RegexOption.IGNORE_CASE)

    /**
     * Best-effort recovery for a document the model over-decorated.
     *
     * Real output sometimes carries `<style>`, `<filter>` defs, `<image>` or an
     * animation attribute. Rejecting the whole figure loses a correct diagram, so
     * unsupported *markup* is dropped and the result is re-validated with the same
     * allow-list. Nothing is ever executed: script/style/filter bodies are removed
     * entirely (not sanitised), and the repaired document must pass [check].
     *
     * Returns null when repair cannot produce a valid document (caller shows the
     * friendly card instead).
     */
    fun repair(svg: String): String? {
        var out = svg
        repeat(3) {
            val next = FILTER_ATTR_RE.replace(BANNED_LEAF_RE.replace(BANNED_ELEMENT_RE.replace(out, ""), ""), "")
            if (next == out) return@repeat
            out = next
        }
        out = out.trim()
        if (out == svg.trim()) return null
        if (check(out) != null) return null
        // A repair that deletes the whole figure is not a rescue.
        val drawable = Regex(
            """<(rect|circle|ellipse|line|polyline|polygon|path|text|tspan|use)\b""",
            RegexOption.IGNORE_CASE,
        )
        return if (drawable.containsMatchIn(out)) out else null
    }
}

// ---------------------------------------------------------------------------
// Quality polish
// ---------------------------------------------------------------------------

/**
 * Additive, non-destructive clean-up applied to every accepted document before
 * it reaches KSVG.
 *
 * The sanitiser answers "is this safe?", this answers "will the *student* see a
 * usable figure?". It only ever **drops or clamps individual leaf elements**, so
 * one bad label can never cost the whole diagram:
 *
 *  - an empty `<text>` (or self-closing one) draws nothing but costs layout;
 *  - a `<text>` without `x`/`y` is painted at the origin, where it overlaps the
 *    figure's top-left corner;
 *  - a `font-size` outside 8–48 renders as an unreadable speck or a label that
 *    covers half the drawing (the prompt contract says 12–16);
 *  - NaN/Infinity coordinates or a negative width/radius are parse-time junk.
 *
 * Everything else is left byte-identical, so a correct document is untouched.
 */
object SvgQuality {

    data class Result(
        val svg: String,
        val droppedElements: Int,
        val clampedFonts: Int,
        val viewBoxFit: Boolean = false,
    ) {
        val changed: Boolean get() = droppedElements > 0 || clampedFonts > 0 || viewBoxFit
    }

    private val TEXT_RE = Regex(
        """<text\b([^>]*?)(?:/>|>(.*?)</text\s*>)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    /**
     * Captures the attribute text and whether the element was self-closed.
     * The closing form is preserved on rewrite: `<path ...></path>` must stay
     * well-formed, otherwise appending `/>` would leave an orphan `</path>`
     * and KSVG would reject the whole document.
     */
    private val SHAPE_RE = Regex(
        """<(rect|circle|ellipse|line|polyline|polygon|path)\b([^>]*?)(/?)>""",
        RegexOption.IGNORE_CASE,
    )
    private val ATTR_X = Regex("""\bx\s*=\s*["']?[^\s"'>/]+""", RegexOption.IGNORE_CASE)
    private val ATTR_Y = Regex("""\by\s*=\s*["']?[^\s"'>/]+""", RegexOption.IGNORE_CASE)
    private val FONT_SIZE_RE = Regex("""\bfont-size\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
    private val BAD_NUMBER_RE = Regex("""\b(?:NaN|Infinity|-Infinity)\b""", RegexOption.IGNORE_CASE)
    private val NEGATIVE_SIZE_RE = Regex(
        """\b(?:width|height|r|rx|ry)\s*=\s*"(-[0-9.]+)"""",
        RegexOption.IGNORE_CASE,
    )

    private const val MIN_FONT = 8f
    private const val SAFE_FONT = 12f
    private const val MAX_FONT = 48f
    private const val SAFE_MAX_FONT = 24f

    fun polish(svg: String): Result {
        var dropped = 0
        var clamped = 0

        var out = TEXT_RE.replace(svg) { m ->
            val attrs = m.groupValues[1]
            val body = m.groups[2]?.value
            val hasText = !body.isNullOrBlank()
            val placed = ATTR_X.containsMatchIn(attrs) && ATTR_Y.containsMatchIn(attrs)
            if (!hasText || !placed) {
                dropped++
                ""
            } else {
                val fixed = clampFont(attrs) { clamped++ }
                "<text$fixed>$body</text>"
            }
        }

        out = SHAPE_RE.replace(out) { m ->
            val tag = m.groupValues[1]
            val attrs = m.groupValues[2]
            val selfClosing = m.groupValues[3] == "/"
            if (BAD_NUMBER_RE.containsMatchIn(attrs) || NEGATIVE_SIZE_RE.containsMatchIn(attrs)) {
                dropped++
                ""
            } else if (selfClosing) {
                "<$tag$attrs/>"
            } else {
                "<$tag$attrs>"
            }
        }

        // A polish pass must never destroy the figure: if everything discrete was
        // dropped, keep the original document (the renderer still has a chance).
        if (drawableCount(out) == 0) {
            return Result(svg, droppedElements = 0, clampedFonts = 0)
        }
        // KSVG clips to the SVG viewport, so a label drawn just outside the
        // viewBox is silently cut off in the card. Expand the viewBox to include
        // the figure's own geometry (never shrink it).
        val fitted = fitViewBox(out)
        return Result(fitted, dropped, clamped, viewBoxFit = fitted != out)
    }

    /** Convenience for production paths that only need the document. */
    fun polishSvg(svg: String): String = polish(svg).svg

    private fun clampFont(attrs: String, onClamped: () -> Unit): String {
        val m = FONT_SIZE_RE.find(attrs) ?: return attrs
        val raw = m.groupValues[1].trim().removeSuffix("px")
        val value = raw.toFloatOrNull() ?: return attrs
        val fixed = when {
            value < MIN_FONT -> SAFE_FONT
            value > MAX_FONT -> SAFE_MAX_FONT
            else -> return attrs
        }
        onClamped()
        return attrs.replace(m.value, "font-size=\"${trimNumber(fixed)}\"" )
    }

    private fun trimNumber(value: Float): String =
        if (value == value.toInt().toFloat()) value.toInt().toString() else value.toString()

    private fun drawableCount(svg: String): Int =
        SHAPE_RE.findAll(svg).count() + TEXT_RE.findAll(svg).count()

    // -----------------------------------------------------------------------
    // ViewBox fitting
    // -----------------------------------------------------------------------

    private val VIEW_BOX_ATTR = Regex(
        """viewBox\s*=\s*["']\s*([-0-9.]+)[\s,]+([-0-9.]+)[\s,]+([0-9.]+)[\s,]+([0-9.]+)\s*["']""",
        RegexOption.IGNORE_CASE,
    )
    private val TRANSFORM_ATTR_RE = Regex("""\btransform\s*=""", RegexOption.IGNORE_CASE)
    private val TEXT_ATTR_RE = Regex("""<text\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val ANY_ATTR = Regex("""([A-Za-z-]+)\s*=\s*"([^"]*)"""")
    private val POINTS_ATTR = Regex("""\bpoints\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
    private const val FIT_MARGIN = 8f
    /** Never rescale by more than 2x per axis: a wild model number must not shrink a figure to a dot. */
    private const val MAX_GROWTH = 2f

    /**
     * Expands the root `viewBox` so every element the renderer can measure fits.
     *
     * The SVG viewport clips content, so `<text y="4">` or a shape crossing the
     * right edge is cut in the card. This only ever *grows* the viewBox (adds
     * whitespace / shrinks the drawing), which is the safe direction.
     *
     * Documents containing any `transform` are returned untouched: a transformed
     * shape's painted position cannot be derived from its attributes, and a wrong
     * expansion would shrink a correct figure. Paths are ignored for the same
     * reason (their extents live in `d`).
     */
    fun fitViewBox(svg: String): String {
        val box = VIEW_BOX_ATTR.find(svg) ?: return svg
        if (TRANSFORM_ATTR_RE.containsMatchIn(svg)) return svg
        val minX = box.groupValues[1].toFloatOrNull() ?: return svg
        val minY = box.groupValues[2].toFloatOrNull() ?: return svg
        val width = box.groupValues[3].toFloatOrNull() ?: return svg
        val height = box.groupValues[4].toFloatOrNull() ?: return svg
        if (width <= 0f || height <= 0f) return svg

        var left = minX
        var top = minY
        var right = minX + width
        var bottom = minY + height

        fun include(x0: Float, y0: Float, x1: Float, y1: Float) {
            left = minOf(left, x0)
            top = minOf(top, y0)
            right = maxOf(right, x1)
            bottom = maxOf(bottom, y1)
        }

        // Text first: labels are the most common overflow.
        for (m in TEXT_ATTR_RE.findAll(svg)) {
            val attrs = m.groupValues[1]
            if (TRANSFORM_ATTR_RE.containsMatchIn(attrs)) continue
            val x = attrFloat(attrs, "x") ?: continue
            val y = attrFloat(attrs, "y") ?: continue
            val size = (attrFloat(attrs, "font-size") ?: 14f).coerceIn(8f, 48f)
            val anchor = attr(attrs, "text-anchor")?.lowercase()
            // Body text without markup, to estimate the painted width.
            val bodyStart = svg.indexOf('>', m.range.first + 1)
            val bodyEnd = svg.indexOf("</text", if (bodyStart < 0) m.range.last else bodyStart)
            val chars = if (bodyStart in 0..bodyEnd) {
                svg.substring(bodyStart + 1, bodyEnd).replace(Regex("<[^>]*>"), " ").trim().length
            } else {
                0
            }
            val textWidth = chars.coerceAtMost(80) * size * 0.55f
            val x0 = when (anchor) {
                "middle" -> x - textWidth / 2f
                "end" -> x - textWidth
                else -> x
            }
            include(x0, y - size, x0 + textWidth, y + size * 0.3f)
        }

        for (m in SHAPE_RE.findAll(svg)) {
            val tag = m.groupValues[1].lowercase()
            val attrs = m.groupValues[2]
            if (TRANSFORM_ATTR_RE.containsMatchIn(attrs)) continue
            when (tag) {
                "rect" -> {
                    val x = attrFloat(attrs, "x") ?: 0f
                    val y = attrFloat(attrs, "y") ?: 0f
                    val w = attrFloat(attrs, "width") ?: continue
                    val h = attrFloat(attrs, "height") ?: continue
                    include(x, y, x + w, y + h)
                }
                "circle" -> {
                    val cx = attrFloat(attrs, "cx") ?: 0f
                    val cy = attrFloat(attrs, "cy") ?: 0f
                    val r = attrFloat(attrs, "r") ?: continue
                    include(cx - r, cy - r, cx + r, cy + r)
                }
                "ellipse" -> {
                    val cx = attrFloat(attrs, "cx") ?: 0f
                    val cy = attrFloat(attrs, "cy") ?: 0f
                    val rx = attrFloat(attrs, "rx") ?: continue
                    val ry = attrFloat(attrs, "ry") ?: continue
                    include(cx - rx, cy - ry, cx + rx, cy + ry)
                }
                "line" -> {
                    val x1 = attrFloat(attrs, "x1") ?: 0f
                    val y1 = attrFloat(attrs, "y1") ?: 0f
                    val x2 = attrFloat(attrs, "x2") ?: 0f
                    val y2 = attrFloat(attrs, "y2") ?: 0f
                    include(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2))
                }
                "polyline", "polygon" -> {
                    val points = POINTS_ATTR.find(attrs)?.groupValues?.get(1) ?: continue
                    val nums = Regex("""[-0-9.]+""").findAll(points).mapNotNull { it.value.toFloatOrNull() }.toList()
                    if (nums.size < 4) continue
                    var px = Float.MAX_VALUE; var py = Float.MAX_VALUE
                    var qx = -Float.MAX_VALUE; var qy = -Float.MAX_VALUE
                    nums.chunked(2).forEach { pair ->
                        if (pair.size == 2) {
                            px = minOf(px, pair[0]); qx = maxOf(qx, pair[0])
                            py = minOf(py, pair[1]); qy = maxOf(qy, pair[1])
                        }
                    }
                    if (px != Float.MAX_VALUE) include(px, py, qx, qy)
                }
            }
        }

        // Already inside (with a small tolerance) -> byte-identical result.
        val changed = left < minX - 0.5f || top < minY - 0.5f ||
            right > minX + width + 0.5f || bottom > minY + height + 0.5f
        if (!changed) return svg

        var newMinX = minOf(minX, left - FIT_MARGIN)
        var newMinY = minOf(minY, top - FIT_MARGIN)
        var newMaxX = maxOf(minX + width, right + FIT_MARGIN)
        var newMaxY = maxOf(minY + height, bottom + FIT_MARGIN)
        // Cap the growth relative to the declared box.
        val maxW = width * MAX_GROWTH
        val maxH = height * MAX_GROWTH
        if (newMaxX - newMinX > maxW) newMaxX = newMinX + maxW
        if (newMaxY - newMinY > maxH) newMaxY = newMinY + maxH
        if (newMaxX - newMinX <= 0f || newMaxY - newMinY <= 0f) return svg

        val replaced = "viewBox=\"${trim(newMinX)} ${trim(newMinY)} ${trim(newMaxX - newMinX)} ${trim(newMaxY - newMinY)}\""
        return svg.replace(box.value, replaced)
    }

    private fun attr(attrs: String, name: String): String? =
        ANY_ATTR.findAll(attrs).firstOrNull { it.groupValues[1].equals(name, ignoreCase = true) }?.groupValues?.get(2)

    private fun attrFloat(attrs: String, name: String): Float? =
        attr(attrs, name)?.trim()?.removeSuffix("px")?.toFloatOrNull()

    private fun trim(value: Float): String {
        val rounded = Math.round(value * 10f) / 10f
        return if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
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

/**
 * Info strings that models actually put on an SVG fence. The strict contract
 * asks for `svg`, but real output also uses `xml`, `html` or a MIME type; those
 * bodies are only accepted when the sanitiser passes, otherwise the fence stays
 * an ordinary code block (never a broken diagram card).
 */
private val DIAGRAM_INFO = setOf(
    "svg", "svgxml", "svg+xml", "image/svg+xml", "xml", "html", "xhtml",
)

private fun isDiagramInfo(info: String): Boolean {
    val first = info.split(WHITESPACE).firstOrNull()?.lowercase() ?: return false
    return first in DIAGRAM_INFO
}

private val INLINE_SVG_END = Regex("""</svg\s*>""", RegexOption.IGNORE_CASE)

/**
 * Shorter than this, a stray `<svg>` mention is treated as prose/code rather
 * than a broken diagram (a real document is always longer than this).
 */
private const val INLINE_MIN_CHARS = 160

/** A line that opens an indented code block and mentions markup or a fence. */
private val INDENTED_CODE_RE = Regex("""^(?: {4,}|\t).*(?:<svg|```|~~~)""", RegexOption.IGNORE_CASE)

/**
 * True when the slice contains a code region. Inline (unfenced) SVG detection
 * must not fire inside one: a documentation example such as
 * "````md\n```svg\n<svg></svg>\n```\n````" has to stay code, not become a card.
 */
private fun containsCodeRegion(slice: String): Boolean =
    slice.lineSequence().any { line ->
        val l = stripCr(line)
        FENCE_OPEN_RE.matchEntire(l) != null || INDENTED_CODE_RE.containsMatchIn(l)
    }

/** First `<svg` start tag at or after [from], or -1. */
private fun findSvgOpen(text: String, from: Int): Int {
    var i = text.indexOf("<svg", from)
    while (i >= 0) {
        val after = text.getOrNull(i + 4)
        if (after == null || after == '>' || after == '/' || after == ' ' || after == '\t' || after == '\n' || after == '\r') return i
        i = text.indexOf("<svg", i + 4)
    }
    return -1
}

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
