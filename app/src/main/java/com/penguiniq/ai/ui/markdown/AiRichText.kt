package com.penguiniq.ai.ui.markdown

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import com.hrm.latex.renderer.LatexAutoWrap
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
 *   coalesced patch (<=10 Hz from the ViewModel). Whole-document reparse
 *   during streaming is gone by construction.
 * - Measurement-driven routing: each math node is measured with the SAME
 *   LatexConfig used for rendering; fits -> InlineTextContent, too
 *   wide/tall -> promoted to a full-width LatexAutoWrap line directly under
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
        val split: Pair<List<String>, String> = remember(text, streaming) {
            if (streaming) {
                val (s, a) = splitForStreaming(stripCaretForCopy(text))
                Pair(s.map(::normalizeMathDelimiters), a)
            } else {
                val (s, a) = splitForStreaming(stripCaretForCopy(text))
                // Settle: the tail becomes settled segments (one final parse
                // each); the message is never reparsed again.
                val whole = s + a
                val blocks = if (whole.isEmpty()) {
                    emptyList()
                } else {
                    whole.joinToString("\n\n").split(Regex("\n\\s*\n"))
                        .map { it.trim() }.filter { it.isNotEmpty() }
                }
                Pair(blocks.map(::normalizeMathDelimiters), "")
            }
        }
        val settled: List<String> = split.first
        val active: String = split.second

        val content: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth()) {
                settled.forEachIndexed { i, seg ->
                    // Stable while the prefix is stable: no recompute when
                    // `active` changes. Fade runs once for newly-settled
                    // segments during streaming; history renders instantly.
                    key("settled-$i-${seg.hashCode()}") {
                        SegmentBlock(
                            segment = seg,
                            streaming = false,
                            animateSettle = streaming,
                            measurer = measurer,
                            availableWidthPx = availableWidthPx,
                            lineHeightPx = lineHeightPx,
                        )
                    }
                }
                if (active.isNotEmpty()) {
                    key("active-tail") {
                        SegmentBlock(
                            segment = active,
                            streaming = true,
                            animateSettle = false,
                            measurer = measurer,
                            availableWidthPx = availableWidthPx,
                            lineHeightPx = lineHeightPx,
                        )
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

@Composable
private fun SegmentBlock(
    segment: String,
    streaming: Boolean,
    animateSettle: Boolean,
    measurer: LatexMeasurerState,
    availableWidthPx: Float,
    lineHeightPx: Float,
    modifier: Modifier = Modifier,
) {
    var entered by remember(segment) { mutableStateOf(!animateSettle) }
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "settle-fade",
    )
    if (animateSettle) {
        LaunchedEffect(segment) { entered = true }
    }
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
            .padding(bottom = 4.dp)
            .graphicsLayer { this.alpha = alpha },
    )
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
    var tick by remember(content) { mutableIntStateOf(0) }
    // Settle re-measure: late fonts upgrade the final frame.
    LaunchedEffect(streaming, content) {
        if (!streaming && tick <= MAX_MATH_RETRY) tick++
    }
    key(tick) {
        data class Job(val latex: String, val placement: MathPlacement)

        // Single shared walk: measure + route each formula once.
        val jobs = remember(content, node, measurer, tick) {
            collectInlineLatex(node, content).map { latex ->
                val dims = try {
                    measurer.measure(latex, inlineConfig)
                } catch (e: Exception) {
                    null
                }
                val placement = decideMathPlacement(
                    measuredWidthPx = dims?.widthPx,
                    measuredHeightPx = dims?.heightPx,
                    availableWidthPx = availableWidthPx,
                    lineHeightPx = lineHeightPx,
                )
                Job(latex, placement)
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
                    val job = jobs.getOrNull(cursor++)
                    if (latex != null && job != null && job.latex == latex &&
                        job.placement == MathPlacement.INLINE
                    ) {
                        appendInlineContent("math${cursor - 1}", raw)
                    } else if (job != null && job.placement == MathPlacement.PROMOTE) {
                        // Consumed: typeset below the paragraph (never blank,
                        // never duplicated — the display line always renders).
                    } else {
                        append(raw)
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
                node,
                settings,
            )
            pop()
        }
        // Ids match emission order (same shared jobs list, same order).
        val inlineMap: Map<String, InlineTextContent> = jobs.mapIndexedNotNull { index, job ->
            if (job.placement != MathPlacement.INLINE) return@mapIndexedNotNull null
            try {
                measurer.inlineContent(job.latex, inlineConfig)?.let { "math$index" to it }
            } catch (e: Exception) {
                null
            }
        }.toMap()
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = annotated,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                inlineContent = inlineMap,
                modifier = Modifier.fillMaxWidth(),
            )
            // Promoted math: full-width wrapped lines directly under the
            // owning paragraph (render-time promotion; source untouched).
            jobs.filter { it.placement == MathPlacement.PROMOTE }.forEach { job ->
                PromotedMathLine(job.latex)
            }
        }
    }
}

/** Promoted inline math: own LatexAutoWrap line (wraps long chains). */
@Composable
private fun PromotedMathLine(latex: String) {
    val theme = LatexTheme.material3()
    val config = remember(theme) {
        LatexConfig(
            fontSize = DISPLAY_MATH_SIZE,
            theme = theme,
            accessibilityEnabled = true,
        )
    }
    val renderable = remember(latex) { latex.isNotEmpty() && isRenderableLatex(latex) }
    if (!renderable) {
        // Styled raw fallback: visible, never blank.
        Text(
            text = "$$$latex$$",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        )
        return
    }
    LatexAutoWrap(
        latex = latex,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        config = config,
    )
}

/**
 * Display `$$...$$` raw span: measured first (zero-area/null/throw ->
 * styled raw fallback, never blank), then LatexAutoWrap. Retries while
 * fonts load, plus a settle re-measure when streaming ends.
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
        Text(
            text = rawSpan,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        )
    }
    // Diagnostics-driven gate (plain function, remembered): severe parse
    // errors render the raw source styled instead of risking composition.
    val renderable = remember(rawSpan) { latex.isNotEmpty() && isRenderableLatex(latex) }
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
    // styled raw fallback (never an allocated-but-blank block).
    val measurable = remember(rawSpan, tick) {
        try {
            val dims = measurer.measure(latex, config)
            dims != null && dims.widthPx > 0f && dims.heightPx > 0f
        } catch (e: Exception) {
            false
        }
    }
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
        LatexAutoWrap(
            latex = latex,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            config = config,
        )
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

private val rendererCasesEnvironments = mapOf(
    "cases" to "\\left\\{\\begin{array}{ll}",
    "dcases" to "\\left\\{\\begin{array}{ll}",
)
private val displayStyleCommand = Regex("""\\displaystyle(?![A-Za-z])""")
private val limitsCommand = Regex("""\\limits(?![A-Za-z])""")

/**
 * Renderer-safe canonical form for a LaTeX fragment. This bridges common AI
 * output to constructs exercised by the bundled renderer: piecewise `cases`
 * becomes the supported left-brace array, while explicit display-style and
 * limits-placement overrides are removed because display styling is supplied
 * by the rendering path. The caller retains the raw span for fallback.
 */
fun canonicalizeRendererLatex(latex: String): String {
    var canonical = latex
    for ((environment, replacement) in rendererCasesEnvironments) {
        canonical = canonical.replace(Regex("""\\begin\{$environment\*?\}""")) { replacement }
        canonical = canonical.replace(Regex("""\\end\{$environment\*?\}""")) { "\\end{array}\\right." }
    }
    canonical = canonical.replace(displayStyleCommand, "")
    canonical = canonical.replace(limitsCommand, "")
    return canonical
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
