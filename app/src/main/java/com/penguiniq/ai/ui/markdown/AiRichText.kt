package com.penguiniq.ai.ui.markdown

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import com.hrm.latex.renderer.Latex
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import com.hrm.latex.renderer.measure.LatexMeasurerState
import com.hrm.latex.renderer.measure.rememberLatexMeasurer
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexTheme
import com.mikepenz.markdown.annotator.annotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.compose.LocalMarkdownAnnotator
import com.mikepenz.markdown.compose.MarkdownElement
import com.mikepenz.markdown.compose.components.MarkdownComponents
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownParagraph
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.rememberMarkdownState
import kotlinx.coroutines.delay
import org.intellij.markdown.flavours.gfm.GFMElementTypes

/*
 * Phase 11R — AiRichText: segmented streaming render + measured math routing.
 *
 * - Settled-prefix / active-tail segmentation (StreamRender.kt): settled
 *   segments parse ONCE (keyed, frozen); only the active tail reparses per
 *   coalesced patch (~30 Hz from the ViewModel). Whole-document reparse
 *   during streaming is gone by construction.
 * - Measurement-driven routing: each math node is measured with the SAME
 *   LatexConfig used for rendering; fits -> InlineTextContent, too
 *   wide/tall -> promoted to a full-width display line directly under
 *   its paragraph (render time only; the source string is never rewritten),
 *   unmeasurable -> styled raw literal. Blank/clipped/overlapped output is
 *   impossible by construction: every branch has a visible fallback.
 * - Display blocks retry measurement while fonts load, plus one settle
 *   re-measure when streaming ends, so late fonts always upgrade the frame.
 *
 * Raw-source rule: Message.text is untouched (copy/retry/persist intact);
 * this layer is presentation only. Theme comes from the composed M3 scheme.
 */

/** Display math baseline: body + 2sp. */
private val DISPLAY_MATH_SIZE = 18.sp

/** Max font-load retry rounds per math site (then the raw fallback stands). */
private const val MAX_MATH_RETRY = 4

/**
 * Tall display constructs that overflow an inline line (row breaks or
 * matrix environments). Pure + JVM-testable. Used only as a fast-path hint;
 * the measured height rule in decideMathPlacement is authoritative.
 */
fun isTallMath(latex: String): Boolean =
    "\\\\" in latex || "\\begin{" in latex

@Composable
fun AiRichText(
    text: String,
    modifier: Modifier = Modifier,
    streaming: Boolean = false,
    selectable: Boolean = false,
) {
    // Render debounce (Phase 31): sample the LATEST text every 45 ms while
    // streaming. The previous implementation keyed the effect on `text`, so
    // every delta cancelled and restarted the delay — at Gemini's
    // delta rate the body never repainted until the stream ended (verified
    // on device: 1.68 s frozen then a one-frame jump). Keying only on
    // `streaming` and reading the latest value via rememberUpdatedState
    // makes the sampler independent of delta frequency.
    var renderText by remember { mutableStateOf(text) }
    val latestText by rememberUpdatedState(text)
    LaunchedEffect(streaming) {
        if (!streaming) {
            renderText = latestText
            return@LaunchedEffect
        }
        while (true) {
            delay(45L)
            renderText = latestText
        }
    }
    // A settled message can be replaced without a streaming transition
    // (session resume, exercise switch). Apply that text immediately.
    LaunchedEffect(text, streaming) {
        if (!streaming) renderText = text
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val availableWidthPx = with(density) { maxWidth.toPx() }
        val type = MaterialTheme.typography.bodyLarge
        val lineHeightPx = with(density) {
            if (type.lineHeight.isUnspecified) (type.fontSize.value * 1.6f).sp.toPx()
            else type.lineHeight.toPx()
        }
        // Warm once per message (remember keys are density/measurer/fonts —
        // stable, so this never re-creates per delta or per paragraph).
        val measurer = rememberLatexMeasurer()
        // Segmentation: streaming -> settled prefix frozen + active tail;
        // settled history -> everything settled up front, parsed once.
        //
        // SVG-M3: each segment is further split into ordered RenderBlocks so a
        // ```svg fence becomes a diagram instead of a code block. Extraction
        // runs BEFORE math normalisation, because `normalizeMathDelimiters`
        // rewrites `$` and an SVG label may legitimately contain one.
        val blocks: List<RenderBlock> = remember(renderText, streaming) {
            buildRenderBlocks(renderText, streaming)
        }

        val content: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth()) {
                blocks.forEachIndexed { i, block ->
                    // Stable ordinal key: block identity is its position, not its
                    // content (content changes every delta). Keying on content
                    // re-mounted the subtree and caused the old ghost-text bug.
                    key("blk-$i") {
                        when (block) {
                            is RenderBlock.Text -> SegmentBlock(
                                segment = block.markdown,
                                streaming = block.streaming,
                                measurer = measurer,
                                availableWidthPx = availableWidthPx,
                                lineHeightPx = lineHeightPx,
                            )

                            is RenderBlock.Diagram -> DiagramBlock(
                                svg = block.svg,
                                ordinal = block.ordinal,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )

                            is RenderBlock.DiagramOpen -> DiagramPendingBlock(
                                aspectHint = block.aspectHint,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )

                            is RenderBlock.DiagramInvalid -> DiagramInvalidBlock(
                                reason = block.reason,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                    }
                }
            }
        }
        if (selectable) {
            SelectionContainer(content = content)
        } else {
            content()
        }
    }
}

/**
 * Builds the ordered block list for one message.
 *
 * Order matters: SVG extraction runs first so a diagram is never fed to the
 * markdown/math pipeline (its XML would be escaped into a code block, and its
 * `$` characters would be rewritten by the math normaliser). Math normalisation
 * and the dangling-`**` repair then apply to TEXT blocks only, keeping the
 * previous settled/active behaviour exactly.
 */
internal fun buildRenderBlocks(text: String, streaming: Boolean): List<RenderBlock> {
    val segments: List<Pair<String, Boolean>> = if (streaming) {
        val (settled, active) = splitForStreaming(text)
        buildList(settled.size + 1) {
            settled.forEach { add(it to false) }
            if (active.isNotEmpty()) add(active to true)
        }
    } else {
        settledRenderBlocks(text).map { it to false }
    }

    val out = ArrayList<RenderBlock>(segments.size)
    var ordinal = 0
    for ((segment, isLive) in segments) {
        val extraction = extractSvgBlocks(segment, streaming = isLive, startOrdinal = ordinal)
        ordinal = extraction.nextOrdinal
        for (block in extraction.blocks) {
            out += when (block) {
                is RenderBlock.Text -> {
                    val normalized = normalizeMathDelimiters(block.markdown)
                    val repaired = if (streaming) hideUnmatchedEmphasis(normalized) else normalized
                    block.copy(markdown = repaired)
                }
                else -> block
            }
        }
    }
    return out
}

@Composable
private fun SegmentBlock(
    segment: String,
    streaming: Boolean,
    measurer: LatexMeasurerState,
    availableWidthPx: Float,
    lineHeightPx: Float,
    modifier: Modifier = Modifier,
) {
    // No alpha animation here, deliberately. A per-segment fade-in during
    // streaming meant adjacent segments were briefly semi-transparent while a
    // re-split swapped their content — read as ghost text / jumbled lines.
    // Content must appear at full opacity the moment it is laid out.
    // Retained across tail updates: no loading flicker while streaming.
    val state = rememberMarkdownState(segment, retainState = true)
    val ambientAnnotator = LocalMarkdownAnnotator.current
    val theme = LatexTheme.material3()
    val bodyFontSize = MaterialTheme.typography.bodyLarge.fontSize
    val inlineConfig = remember(theme, bodyFontSize) {
        LatexConfig(
            fontSize = bodyFontSize,
            // Explicit M3 mapping (not auto/system): on a light app theme
            // with dark system theme, auto() rendered near-invisible white.
            theme = theme,
            accessibilityEnabled = true,
        )
    }
    // Self-reference for the custom-fallback recursion below.
    var componentsRef: MarkdownComponents? = null
    // Stable across deltas by construction: no per-delta key. Rebuilds only
    // when truly structural inputs (annotator, measurer, width) change.
    val components = remember(ambientAnnotator, measurer, availableWidthPx, lineHeightPx, streaming) {
        markdownComponents(
            paragraph = {
                // Node slice (never the whole message): routing inspects the
                // node's own subtree; Refer styling renders the slice only.
                val slice = it.content.substring(
                    it.node.startOffset.coerceIn(0, it.content.length),
                    it.node.endOffset.coerceIn(0, it.content.length),
                )
                val nodeText = slice.trimStart()
                val displayMathNode = standaloneDisplayMathNode(it.node, it.content)
                if (displayMathNode != null) {
                    val raw = it.content.substring(
                        displayMathNode.startOffset.coerceIn(0, it.content.length),
                        displayMathNode.endOffset.coerceIn(0, it.content.length),
                    )
                    DisplayMathBlock(raw, streaming = streaming, measurer = measurer)
                } else when {
                    nodeText.startsWith("Refer") -> {
                        // Legacy Refer-line styling (primary + bold), scoped
                        // to this paragraph's own slice.
                        Text(
                            text = slice.trimEnd(),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    nodeHasMath(it.node) -> {
                        MarkdownMathParagraph(
                            content = it.content,
                            node = it.node,
                            ambientAnnotator = ambientAnnotator,
                            measurer = measurer,
                            inlineConfig = inlineConfig,
                            availableWidthPx = availableWidthPx,
                            lineHeightPx = lineHeightPx,
                            streaming = streaming,
                        )
                    }
                    else -> MarkdownParagraph(it.content, it.node)
                }
            },
            table = { model -> RichMarkdownTable(model, measurer, inlineConfig, lineHeightPx) },
            custom = { type, model ->
                if (type == GFMElementTypes.BLOCK_MATH) {
                    val raw = model.content.substring(
                        model.node.startOffset.coerceIn(0, model.content.length),
                        model.node.endOffset.coerceIn(0, model.content.length),
                    )
                    DisplayMathBlock(raw, streaming = streaming, measurer = measurer)
                } else {
                    // Preserve the lib's default unknown-type behavior
                    // (recurse into children) instead of swallowing content.
                    val refs = componentsRef
                    if (refs != null) {
                        model.node.children.forEach { child ->
                            MarkdownElement(child, refs, model.content, false)
                        }
                    }
                }
            },
        ).also { componentsRef = it }
    }
    // Ordered-list numbering comes from the SOURCE item marker, not from
    // (start + index). Streaming splits a long question set into segments at
    // blank lines, so one loose list can be rendered as several documents;
    // the library's `listNumber + index` would then restart at 1 for the
    // second half. Reading the marker the model actually printed keeps the
    // numbering stable across splits. Falls back to the library rule when a
    // list is auto-numbered (marker "1." repeated) — see orderedMarker().
    androidx.compose.runtime.CompositionLocalProvider(
        com.mikepenz.markdown.compose.LocalOrderedListHandler provides
            com.mikepenz.markdown.model.BulletHandler { _, bullet, index, listNumber, _ ->
                orderedListMarker(bullet, index, listNumber)
            },
    ) {
        Markdown(
            state,
            colors = markdownColor(
                text = MaterialTheme.colorScheme.onSurface,
                codeBackground = MaterialTheme.colorScheme.surfaceVariant,
                dividerColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            typography = markdownTypography(
                text = MaterialTheme.typography.bodyLarge,
                h1 = MaterialTheme.typography.titleLarge,
                h2 = MaterialTheme.typography.titleMedium,
                h3 = MaterialTheme.typography.titleSmall,
                paragraph = MaterialTheme.typography.bodyLarge,
                ordered = MaterialTheme.typography.bodyLarge,
                bullet = MaterialTheme.typography.bodyLarge,
                list = MaterialTheme.typography.bodyLarge,
                quote = MaterialTheme.typography.bodyLarge,
                code = MaterialTheme.typography.bodyLarge,
                table = MaterialTheme.typography.bodyLarge,
            ),
            components = components,
            modifier = modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
        )
    }
}

/**
 * `$`-paragraph: default lib spans (bold/italic/code/link) via its own
 * builder; the chained annotator consumes INLINE_MATH/BLOCK_MATH nodes.
 *
 * ONE shared walk produces the ordered (latex, placement) jobs: measured
 * with the same config used for render, routed by decideMathPlacement.
 * INLINE -> placeholder, PROMOTE -> consumed silently here and typeset as a
 * full-width display line under the paragraph, RAW -> literal source.
 * Every formula lands somewhere visible; omission is impossible.
 */
@Composable
private fun MarkdownMathParagraph(
    content: String,
    node: org.intellij.markdown.ast.ASTNode,
    ambientAnnotator: MarkdownAnnotator,
    measurer: LatexMeasurerState,
    inlineConfig: LatexConfig,
    availableWidthPx: Float,
    lineHeightPx: Float,
    streaming: Boolean,
) {
    // GFM nests `$$...$$` inside the surrounding paragraph (common inside
    // list items). The inline annotated-string path has no block-math
    // drawing primitive: the block placeholder is measured but renders as
    // an empty gap. Split direct BLOCK_MATH children out and render them
    // with DisplayMathBlock in document order instead.
    val runs = remember(node, content) { splitMathParagraphRuns(node) }
    if (runs.none { it is MathParagraphRun.Block }) {
        MathInlineRun(
            content = content,
            children = node.children,
            ambientAnnotator = ambientAnnotator,
            measurer = measurer,
            inlineConfig = inlineConfig,
            availableWidthPx = availableWidthPx,
            lineHeightPx = lineHeightPx,
            streaming = streaming,
        )
        return
    }
    Column(Modifier.fillMaxWidth()) {
        runs.forEach { run ->
            when (run) {
                is MathParagraphRun.Inline -> if (run.children.isNotEmpty()) {
                    MathInlineRun(
                        content = content,
                        children = run.children,
                        ambientAnnotator = ambientAnnotator,
                        measurer = measurer,
                        inlineConfig = inlineConfig,
                        availableWidthPx = availableWidthPx,
                        lineHeightPx = lineHeightPx,
                        streaming = streaming,
                    )
                }
                is MathParagraphRun.Block -> {
                    val raw = content.substring(
                        run.node.startOffset.coerceIn(0, content.length),
                        run.node.endOffset.coerceIn(0, content.length),
                    )
                    DisplayMathBlock(raw, streaming = streaming, measurer = measurer)
                }
            }
        }
    }
}

/** One ordered piece of a paragraph that contains display math. */
sealed interface MathParagraphRun {
    data class Inline(val children: List<org.intellij.markdown.ast.ASTNode>) : MathParagraphRun
    data class Block(val node: org.intellij.markdown.ast.ASTNode) : MathParagraphRun
}

/**
 * Splits a paragraph's direct children into text runs and `$$` blocks.
 * Pure + JVM-testable so the document order can be pinned without Compose.
 */
fun splitMathParagraphRuns(node: org.intellij.markdown.ast.ASTNode): List<MathParagraphRun> {
    val runs = mutableListOf<MathParagraphRun>()
    val pending = mutableListOf<org.intellij.markdown.ast.ASTNode>()
    for (child in node.children) {
        if (child.type == GFMElementTypes.BLOCK_MATH) {
            if (pending.isNotEmpty()) {
                runs.add(MathParagraphRun.Inline(pending.toList()))
                pending.clear()
            }
            runs.add(MathParagraphRun.Block(child))
        } else {
            pending.add(child)
        }
    }
    if (pending.isNotEmpty()) runs.add(MathParagraphRun.Inline(pending.toList()))
    return runs
}

@Composable
private fun MathInlineRun(
    content: String,
    children: List<org.intellij.markdown.ast.ASTNode>,
    ambientAnnotator: MarkdownAnnotator,
    measurer: LatexMeasurerState,
    inlineConfig: LatexConfig,
    availableWidthPx: Float,
    lineHeightPx: Float,
    streaming: Boolean,
) {
    var tick by remember(content) { mutableIntStateOf(0) }
    // Settle re-measure: late fonts upgrade the final frame.
    LaunchedEffect(streaming, content) {
        if (!streaming && tick <= MAX_MATH_RETRY) tick++
    }
    val fontScale = LocalDensity.current.fontScale
    val retriesExhausted = tick >= MAX_MATH_RETRY
    key(tick) {
        data class Job(val latex: String, val placement: MathPlacement, val config: LatexConfig, val dims: Pair<Float, Float>?)

        // Single shared walk: measure + route each formula once. Phase 3:
        // terminal outcomes (Success/Unsupported/Invalid/Timeout) are cached
        // per (latex, width bucket, font-scale bucket, config version), so a
        // repeated formula — repeated message text, rotation, tablet — is
        // measured once. Transient failures (Pending) are never cached.
        // Routing is unchanged: decideMathPlacement still decides INLINE vs
        // PROMOTE vs RAW from the (possibly cached) dimensions.
        val jobs = remember(
            content, children, measurer, tick, retriesExhausted, fontScale, availableWidthPx,
        ) {
            children.flatMap { collectInlineLatex(it, content) }.map { latex ->
                var currentConfig = inlineConfig
                var state = measureCached(
                    cache = MathMeasure.cache,
                    measurer = measurer,
                    latex = latex,
                    config = currentConfig,
                    availableWidthPx = availableWidthPx,
                    fontScale = fontScale,
                    configVersion = MATH_CONFIG_VERSION,
                    attemptsExhausted = retriesExhausted,
                )
                var dims = state.dims
                // Phase 10: if the formula is too tall for the line, scale it
                // down gradually (0.8x, then 0.65x) before promoting it to a
                // separate block. This keeps list items visually attached to
                // their formula and avoids the raw-text fallback entirely for
                // most HSC-level content.
                if (dims != null && (dims.first > availableWidthPx || dims.second > 2.0f * lineHeightPx)) {
                    val scale = 0.8f
                    val scaledConfig = currentConfig.copy(fontSize = currentConfig.fontSize * scale)
                    val scaledState = measureCached(
                        cache = MathMeasure.cache,
                        measurer = measurer,
                        latex = latex,
                        config = scaledConfig,
                        availableWidthPx = availableWidthPx,
                        fontScale = fontScale * scale,
                        configVersion = MATH_CONFIG_VERSION,
                        attemptsExhausted = retriesExhausted,
                    )
                    if (scaledState.dims != null) {
                        state = scaledState
                        dims = scaledState.dims
                        currentConfig = scaledConfig
                    }
                }
                if (dims != null && (dims.first > availableWidthPx || dims.second > 2.0f * lineHeightPx)) {
                    val scale = 0.65f
                    val scaledConfig = currentConfig.copy(fontSize = currentConfig.fontSize * scale)
                    val scaledState = measureCached(
                        cache = MathMeasure.cache,
                        measurer = measurer,
                        latex = latex,
                        config = scaledConfig,
                        availableWidthPx = availableWidthPx,
                        fontScale = fontScale * scale,
                        configVersion = MATH_CONFIG_VERSION,
                        attemptsExhausted = retriesExhausted,
                    )
                    if (scaledState.dims != null) {
                        state = scaledState
                        dims = scaledState.dims
                        currentConfig = scaledConfig
                    }
                }
                // Phase 5c: when measurement fails, PROMOTE to the display
                // renderer instead of falling straight to RAW. The display
                // path (measured `Latex`) handles `\displaystyle \lim` and
                // similar constructs that the inline measurer rejects; if
                // the display path also fails, PromotedMathLine falls back
                // to visible raw text — never blank.
                var placement = decidePlacementWithFallback(
                    state = state,
                    latex = latex,
                    availableWidthPx = availableWidthPx,
                    lineHeightPx = lineHeightPx,
                    retriesExhausted = retriesExhausted,
                )
                // Phase 17: Force RAW fallback for cases/arrays. The library
                // parses them but draws nothing, leaving a giant blank space.
                // Forcing RAW ensures the text is visible and copyable.
                if (latex.contains("\\begin{cases}") || latex.contains("\\begin{array}")) {
                    placement = MathPlacement.RAW
                }
                Job(latex, placement, currentConfig, dims)
            }
        }
        val unmeasured = jobs.count { it.placement == MathPlacement.RAW }
        if (unmeasured > 0 && tick < MAX_MATH_RETRY) {
            LaunchedEffect(jobs, tick) {
                delay(400L * (tick + 1))
                tick++
            }
        }
        var cursor = 0
        val settings = annotatorSettings(
            annotator = com.mikepenz.markdown.model.markdownAnnotator { fullText, child ->
                if (isMathNode(child)) {
                    val raw = fullText.substring(child.startOffset, child.endOffset)
                    val latex = cleanMathLatex(raw)
                    if (latex == null) {
                        // Not in `jobs` at all: collectInlineLatex skips
                        // uncleanable nodes (currency-shaped `$5 and $10`,
                        // blank spans). Advancing the cursor here would make
                        // every LATER formula read its predecessor's job —
                        // wrong placement, duplicated or missing inline
                        // content. Append raw and never touch the cursor.
                        append(raw)
                    } else {
                        val jobIndex = cursor
                        cursor++
                        val job = jobs.getOrNull(jobIndex)
                        if (job != null && job.latex == latex &&
                            job.placement == MathPlacement.INLINE
                        ) {
                            appendInlineContent("math$jobIndex", raw)
                        } else if (job != null && job.placement == MathPlacement.PROMOTE) {
                            // Consumed: typeset below the paragraph (never
                            // blank, never duplicated — the display line
                            // always renders).
                        } else {
                            append(raw)
                        }
                    }
                    true
                } else {
                    ambientAnnotator.annotate?.invoke(this, fullText, child) ?: false
                }
            },
        )
        val annotated = androidx.compose.ui.text.buildAnnotatedString {
            pushStyle(MaterialTheme.typography.bodyLarge.toSpanStyle())
            // Builder-receiver overload (appends in place) — NOT the
            // returning overload whose result would be silently dropped,
            // yielding an empty paragraph.
            buildMarkdownAnnotatedString(
                content,
                children,
                settings,
            )
            pop()
        }
        // Ids match emission order (same shared jobs list, same order).
        val inlineMap: Map<String, InlineTextContent> = jobs.mapIndexedNotNull { index, job ->
            if (job.placement != MathPlacement.INLINE) return@mapIndexedNotNull null
            try {
                measurer.inlineContent(job.latex, job.config)?.let { "math$index" to it }
            } catch (e: Exception) {
                null
            }
        }.toMap()
        // Phase 12: If inline math is taller than the line height, setting
        // an explicit lineHeight causes InlineTextContent to overlap the
        // next line. Setting it to Unspecified allows the line to expand.
        val hasTallInline = jobs.any { it.placement == MathPlacement.INLINE && (it.dims?.second ?: 0f) > lineHeightPx * 1.2f }
        val textStyle = if (hasTallInline) {
            MaterialTheme.typography.bodyLarge.copy(lineHeight = TextUnit.Unspecified)
        } else {
            MaterialTheme.typography.bodyLarge
        }
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = annotated,
                style = textStyle,
                color = MaterialTheme.colorScheme.onSurface,
                inlineContent = inlineMap,
                modifier = Modifier.fillMaxWidth(),
            )
            // Promoted math: full-width wrapped lines directly under the
            // owning paragraph (render-time promotion; source untouched).
            // Phase 5e: measurer is passed so PromotedMathLine can gate on
            // actual measurement — unmeasurable formulas fall back to
            // visible raw source instead of a blank gap.
            jobs.filter { it.placement == MathPlacement.PROMOTE }.forEach { job ->
                PromotedMathLine(job.latex ?: "", measurer)
            }
        }
    }
}

/**
 * Promoted inline math: own full-width display line. Wide formulas are
 * horizontally scrollable (the base Latex renderer never wraps text).
 */
@Composable
private fun PromotedMathLine(latex: String, measurer: LatexMeasurerState) {
    val theme = LatexTheme.material3()
    val config = remember(theme) {
        LatexConfig(
            fontSize = DISPLAY_MATH_SIZE,
            theme = theme,
            accessibilityEnabled = true,
        )
    }
    val rawFallback: @Composable () -> Unit = {
        Text(
            text = "$$$latex$$",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
        )
    }
    // Phase 15: Same safety net for promoted inline math.
    // Phase 18: Broad match for cases/array.
    val isUnrenderableBlock = latex.contains("cases") || latex.contains("array")
    val renderable = remember(latex, isUnrenderableBlock) { latex.isNotEmpty() && !isUnrenderableBlock && isRenderableLatex(latex) }
    if (!renderable) {
        rawFallback()
        return
    }
    // Phase 5e — never blank. The display renderer can produce zero-height
    // output for formulas it parses but cannot measure (verified on device
    // with `\lim` in `$$` blocks). Measurement gate + retries mirror
    // DisplayMathBlock; any failure falls back to visible raw source.
    var tick by remember(latex) { mutableIntStateOf(0) }
    val measurable = remember(latex, tick) {
        try {
            val dims = measurer.measure(latex, config)
            dims != null && dims.widthPx > 0f && dims.heightPx > 0f
        } catch (e: Exception) {
            false
        }
    }
    if (!measurable) {
        if (tick < MAX_MATH_RETRY) {
            LaunchedEffect(latex, tick) {
                delay(400L * (tick + 1))
                tick++
            }
        }
        rawFallback()
        return
    }
    // Phase 11: Replaced LatexAutoWrap with Latex + horizontalScroll.
    // LatexAutoWrap allocates blank space for wide formulas with
    // \left[ \right] but renders nothing. Latex always renders;
    // horizontalScroll keeps wide content accessible.
    key(tick) {
        Box(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Latex(
                latex = latex,
                modifier = Modifier.padding(vertical = 2.dp),
                config = config,
            )
        }
    }
}

/**
 * Display `$$...$$` raw span: measured first (zero-area/null/throw ->
 * styled raw fallback, never blank), then the base Latex renderer (which
 * always draws) inside horizontal scroll. Retries while fonts load, plus a
 * settle re-measure when streaming ends.
 */
@Composable
private fun DisplayMathBlock(
    rawSpan: String,
    streaming: Boolean,
    measurer: LatexMeasurerState,
) {
    val theme = LatexTheme.material3()
    val config = remember(theme) {
        LatexConfig(
            fontSize = DISPLAY_MATH_SIZE,
            theme = theme,
            accessibilityEnabled = true,
        )
    }
    val latex = canonicalizeRendererLatex(stripMathDelims(rawSpan)?.trim().orEmpty())
    val fallback: @Composable () -> Unit = {
        val pretty = formatPiecewiseAsText(rawSpan)
        if (pretty != null) {
            Text(
                text = pretty,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )
        } else {
            Text(
                text = rawSpan,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
        }
    }
    // Diagnostics-driven gate (plain function, remembered): severe parse
    // errors render the raw source styled instead of risking composition.
    // Phase 15: huarangmeng parses \begin{cases} and \begin{array} but draws
    // NOTHING (blank space). If we detect these, force the raw text fallback
    // so it doesn't leave a giant gap in the UI.
    // Phase 16: regex matches `\begin{cases}` AND `\begin {cases}`
    // (space variants) so the fallback reliably fires and never leaves a
    // giant blank space where the formula should be.
    val isUnrenderableBlock = Regex("""\\begin\s*\{(cases|array)\}""").containsMatchIn(rawSpan)
    val renderable = remember(rawSpan, isUnrenderableBlock) { latex.isNotEmpty() && !isUnrenderableBlock && isRenderableLatex(latex) }
    if (!renderable) {
        fallback()
        return
    }
    var tick by remember(rawSpan) { mutableIntStateOf(0) }
    // Settle re-measure: late fonts ALWAYS upgrade the final frame.
    LaunchedEffect(streaming, rawSpan) {
        if (!streaming && tick <= MAX_MATH_RETRY) tick++
    }
    // Pre-measure with the SAME config as render: null/zero-area/throw ->
    // styled raw fallback (never an allocated-but-blank block). Phase 3:
    // display measurement is width-independent (the display line scrolls
    // horizontally rather than wrapping), so width is deliberately not part
    // of the key. Terminal outcomes are cached; a settled display block never
    // re-measures on recomposition.
    val fontScale = LocalDensity.current.fontScale
    val retriesExhausted = tick >= MAX_MATH_RETRY
    val measureState = remember(rawSpan, tick, fontScale, retriesExhausted) {
        measureCached(
            cache = MathMeasure.cache,
            measurer = measurer,
            latex = latex,
            config = config,
            availableWidthPx = 0f,
            fontScale = fontScale,
            configVersion = MATH_CONFIG_VERSION,
            attemptsExhausted = retriesExhausted,
        )
    }
    val measurable = measureState is MathMeasureState.Success
    if (!measurable) {
        if (tick < MAX_MATH_RETRY) {
            LaunchedEffect(rawSpan, tick) {
                delay(400L * (tick + 1))
                tick++
            }
        }
        fallback()
        return
    }
    key(tick) {
        // The display renderer can parse a formula yet draw zero ink (known
        // library behavior: measured space, nothing visible). Use the base
        // Latex renderer, which always draws, and give wide formulas
        // horizontal scroll instead of silent clipping.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            Latex(
                latex = latex,
                modifier = Modifier.padding(vertical = 4.dp),
                config = config,
            )
        }
    }
}

/**
 * Returns a paragraph's sole display-math child. GFM places `$$...$$` inside
 * paragraphs, so this route—not the generic block-math fallback—owns upright
 * display blocks and keeps their full-width measurement/fallback behavior.
 */
fun standaloneDisplayMathNode(
    node: org.intellij.markdown.ast.ASTNode,
    fullText: String,
): org.intellij.markdown.ast.ASTNode? {
    var block: org.intellij.markdown.ast.ASTNode? = null
    for (child in node.children) {
        if (child.type == GFMElementTypes.BLOCK_MATH) {
            if (block != null) return null
            block = child
        } else {
            val text = try {
                fullText.substring(
                    child.startOffset.coerceIn(0, fullText.length),
                    child.endOffset.coerceIn(0, fullText.length),
                )
            } catch (e: Exception) {
                return null
            }
            if (text.isNotBlank()) return null
        }
    }
    return block
}

/** True for GFM math nodes (inline + block); everything else uses defaults. */
fun isMathNode(child: org.intellij.markdown.ast.ASTNode): Boolean {
    val type = child.type
    return type == GFMElementTypes.INLINE_MATH ||
        type == GFMElementTypes.BLOCK_MATH
}

/** True when the node's subtree holds any math node (routing gate). */
fun nodeHasMath(node: org.intellij.markdown.ast.ASTNode): Boolean {
    if (isMathNode(node)) return true
    return node.children.any(::nodeHasMath)
}

/**
 * Strips one `$` (or one `$$` pair) from each side; null when degenerate
 * (too short to hold content). Pure + JVM-testable.
 */
fun stripMathDelims(literal: String): String? {
    var s = literal
    repeat(2) {
        if (s.length >= 2 && s.startsWith("$") && s.endsWith("$")) {
            s = s.substring(1, s.length - 1)
        }
    }
    // "$$"→"" collapses here; "$$$"→"$" survives but is harmless (the
    // measurer rejects it and the raw literal stays visible).
    // Callers additionally reject blank/edge-spaced content (currency rule).
    return s.takeIf { it.isNotEmpty() }
}

/** True when content has a leading/trailing space (currency-shaped, not math). */
fun hasEdgeSpaces(s: String): Boolean =
    s.isNotEmpty() && (s.first().isWhitespace() || s.last().isWhitespace())

// Phase 16: eat trailing whitespace after the strip commands.
// Without this, "$\displaystyle \lim...$" → after strip → " \lim...".
// hasEdgeSpaces() then rejects it as currency → cleanMathLatex → null →
// the whole formula falls to RAW display. Verified by LatexPipelineDiagnosticTest:
// all four Q8i/ii/iii and Q15 (all have \displaystyle) failed at step 1;
// the control without \displaystyle passed with parser errors [].
private val displayStyleCommand = Regex("""\\displaystyle(?![A-Za-z])\s*""")
private val limitsCommand = Regex("""\\limits(?![A-Za-z])\s*""")

/**
 * Renderer-safe canonical form for a LaTeX fragment. This bridges common AI
 * output to constructs exercised by the bundled renderer: piecewise `cases`
 * becomes the supported left-brace array, while explicit display-style and
 * limits-placement overrides are removed because display styling is supplied
 * by the rendering path. The caller retains the raw span for fallback.
 */
fun canonicalizeRendererLatex(latex: String): String {
    var canonical = latex
    // Phase 16: regex (not literal) so `\begin {cases}` with a space is
    // also caught. Literal replacement missed it (AI sometimes adds the
    // space) and left the block unrenderable on device.
    // Phase 19 (CRITICAL FIX): Matcher.replaceAll treats `\` in the
    // replacement string as an escape — `\l` → `l`, `\{` → `{`, `\b` → `b`.
    // That silently stripped every backslash, producing `left{begin{array}`
    // which is invalid LaTeX → the whole block was unrenderable. The
    // lambda form returns the string VERBATIM (no Matcher processing), so
    // backslashes survive. Verified by Q7CasesRoutingTest.
    canonical = canonical.replace(Regex("""\\begin\s*\{cases\}""")) { "\\left\\{\\begin{array}{ll}" }
    canonical = canonical.replace(Regex("""\\end\s*\{cases\}""")) { "\\end{array}\\right." }
    
    canonical = canonical.replace(displayStyleCommand, "")
    canonical = canonical.replace(limitsCommand, "")
    canonical = canonical.replace("\\rightarrow", "\\to")
    canonical = canonical.replace("\\Rightarrow", "\\implies")
    return canonical
}

/**
 * Phase 20: Pretty-print for piecewise functions. The library cannot render
 * cases/arrays, so we format them as clean, readable text instead of
 * dumping raw LaTeX (which looks broken).
 */
fun formatPiecewiseAsText(raw: String): String? {
    val isCases = raw.contains("\\begin{cases}")
    val isArray = raw.contains("\\begin{array}")
    if (!isCases && !isArray) return null
    
    val startTag = if (isCases) "\\begin{cases}" else "\\begin{array}{ll}"
    val endTag = if (isCases) "\\end{cases}" else "\\end{array}"
    
    if (!raw.contains(startTag) || !raw.contains(endTag)) return null
    
    // Phase 20c: strip $$ and any leading/trailing whitespace so the
    // pretty output starts clean (was: "$$\nf(x) = {" — leaked marker).
    val prefix = raw
        .substringBefore(startTag)
        .replace("$$", "")
        .trim()
        .trimEnd('=', ' ')
        .trim()
    val body = raw.substringAfter(startTag).substringBefore(endTag).trim()
    val rows = body.split("\\\\").map { it.trim() }.filter { it.isNotEmpty() }
    
    if (rows.isEmpty()) return null
    
    val formattedRows = rows.map { row ->
        val parts = row.split("&").map { it.trim() }
        val valPart = parts.getOrNull(0) ?: ""
        var condPart = parts.getOrNull(1) ?: ""
        condPart = condPart
            // Phase 20b: both `\text{if }` and `\text{if}` are replaced
            // WITH a trailing space, because `\text{if } x` and `\text{if }x`
            // both need a space between "if" and the condition. The collapse
            // step below then normalizes double spaces (which happens when
            // the original text already had a space after the closing brace).
            .replace("\\text{if }", "if ")
            .replace("\\text{if}", "if ")
            .replace("\\geq", "≥")
            .replace("\\leq", "≤")
            .replace("\\ge", "≥")
            .replace("\\le", "≤")
            .replace("\\left\\{", "")
            .replace("\\right.", "")
            .trim()
            .replace(Regex(" +"), " ")
        if (condPart.isNotEmpty()) "$valPart    ($condPart)" else valPart
    }
    
    return buildString {
        if (prefix.isNotEmpty()) appendLine("$prefix = {")
        formattedRows.forEach { row ->
            appendLine("  $row")
        }
        append("}")
    }
}

/**
 * Cleaned latex for a math-node literal, or null when it must stay raw:
 * blank, single-`$` with edge spaces (currency rule), or degenerate.
 * Double-`$$` padding spaces are trimmed (display content, never currency).
 * Pure + JVM-testable.
 */
fun cleanMathLatex(raw: String): String? {
    var s = stripMathDelims(raw) ?: return null
    if (raw.startsWith("$$")) s = s.trim()
    val canonical = canonicalizeRendererLatex(s)
    val normalized = if (raw.startsWith("$$")) canonical.trim() else canonical
    if (normalized.isBlank() || hasEdgeSpaces(normalized)) return null
    // A clean formula never holds a raw `$` (currency pairs like `$5 and
    // $10` collapse here and stay literal).
    if ('$' in normalized) return null
    return normalized
}

/**
 * Collects CLEANED inline-math latexes by walking the AST (the parser —
 * not regex — owns math boundaries, so code spans can never leak in).
 * Uncleanable nodes (blank/currency-shaped) are excluded. Pure +
 * JVM-testable.
 */
fun collectInlineLatex(
    node: org.intellij.markdown.ast.ASTNode,
    fullText: String,
): List<String> {
    val out = mutableListOf<String>()
    fun walk(n: org.intellij.markdown.ast.ASTNode) {
        if (isMathNode(n)) {
            cleanMathLatex(fullText.substring(n.startOffset, n.endOffset))?.let { out.add(it) }
        } else {
            n.children.forEach(::walk)
        }
    }
    walk(node)
    return out
}

/**
 * Diagnostics-driven renderability: ERROR-severity diagnostics (or a
 * parser throw) mean styled-plain fallback. The parser is near-total by
 * design (incomplete fragments parse clean for streaming), so this gate
 * fires rarely — unknown commands render in the lib's error color instead
 * of crashing. Pure + JVM-testable.
 */
fun isRenderableLatex(latex: String): Boolean {
    if (latex.isBlank()) return false
    return try {
        com.hrm.latex.parser.LatexParser().parseWithDiagnostics(latex).errors.isEmpty()
    } catch (e: Exception) {
        false
    }
}
