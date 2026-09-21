package com.penguiniq.ai.ui.markdown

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.hrm.latex.renderer.LatexAutoWrap
import com.hrm.latex.renderer.measure.rememberLatexMeasurer
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexTheme
import com.mikepenz.markdown.annotator.annotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.compose.LocalMarkdownAnnotator
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownParagraph
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.rememberMarkdownState

/*
 * Phase 11 — AiRichText: library-based rich rendering adapter.
 *
 * Pipeline: raw Message.text → MathSegmenter (display-math boundaries
 * only) → mikepenz Markdown per text segment → huarangmeng LatexAutoWrap
 * per display block. Inline `$...$` rides the lib's own annotator hook:
 * TEXT nodes carrying math are consumed and re-emitted with measured
 * placeholders; every other span (bold/italic/code/link) stays default.
 * Malformed content degrades to styled plain text; nothing ever crashes.
 *
 * Raw-source rule: Message.text is untouched (copy/retry/persist intact);
 * this layer is presentation only. Theme comes from the composed M3
 * scheme (follows app themePref incl. in-app Light/Dark overrides).
 */

/** Display math baseline: body + 2sp. */
private val DISPLAY_MATH_SIZE = 18.sp

@Composable
fun AiRichText(
    text: String,
    modifier: Modifier = Modifier,
    streaming: Boolean = false,
    selectable: Boolean = false,
) {
    val segments = remember(text) { segmentMarkdown(text) }
    val content: @Composable () -> Unit = {
        Column(modifier = modifier.fillMaxWidth()) {
            segments.forEach { segment ->
                when (segment) {
                    is Segment.Markdown -> MikepenzSegment(text = segment.text)
                    is Segment.DisplayMath -> DisplayMathBlock(segment.latex)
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

@Composable
private fun MikepenzSegment(text: String) {
    // Retained across full-so-far updates: no loading flicker while streaming.
    val state = rememberMarkdownState(text, retainState = true)
    val ambientAnnotator = LocalMarkdownAnnotator.current
    val components = remember(text) {
        markdownComponents(
            paragraph = {
                val raw = it.content.trimStart()
                when {
                    raw.startsWith("Refer") -> {
                        // Legacy Refer-line styling (primary + bold).
                        Text(
                            text = it.content,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    it.content.contains('$') -> {
                        MarkdownMathParagraph(
                            content = it.content,
                            node = it.node,
                            ambientAnnotator = ambientAnnotator,
                        )
                    }
                    else -> MarkdownParagraph(it.content, it.node)
                }
            },
        )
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
    )
}

/**
 * `$`-paragraph: default lib spans (bold/italic/code/link) via its own
 * builder; the chained annotator consumes INLINE_MATH/BLOCK_MATH nodes.
 *
 * Gap-proofing (root-cause fix): the GFM parser owns math boundaries
 * (TEXT-node scanning never even saw the formulas — the lib drops
 * unhandled math nodes silently). Every formula is PRE-MEASURED before
 * the string build: measured → placeholder, unmeasured (fonts still
 * loading) → raw `$...$` appended literally. A missing inlineContent id
 * renders NOTHING in Compose, so omission is now impossible. Unmeasured
 * paragraphs retry (fresh measurer, capped) so typeset math upgrades in
 * place once fonts arrive.
 */
@Composable
private fun MarkdownMathParagraph(
    content: String,
    node: org.intellij.markdown.ast.ASTNode,
    ambientAnnotator: MarkdownAnnotator,
) {
    var tick by remember(content) { mutableIntStateOf(0) }
    key(tick) {
        val inlineConfig = LatexConfig(
            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
            accessibilityEnabled = true,
        )
        // Fresh measurer per tick: the lib caches null measurements, so a
        // retry must remeasure cleanly instead of reading poisoned cache.
        val measurer = rememberLatexMeasurer(inlineConfig)
        val measured = remember(content, node, measurer) {
            collectInlineLatex(node, content).distinct().associateWith { latex ->
                try {
                    measurer.inlineContent(latex, inlineConfig) != null
                } catch (e: Exception) {
                    false
                }
            }
        }
        val unmeasured = measured.count { !it.value }
        if (unmeasured > 0) {
            android.util.Log.d("AiRichText", "inline math unmeasured=$unmeasured total=${measured.size}")
            if (tick < MAX_INLINE_RETRY) {
                LaunchedEffect(measured, tick) {
                    delay(400L * (tick + 1))
                    tick++
                }
            }
        }
        val idToLatex = mutableMapOf<String, String>()
        var counter = 0
        val settings = annotatorSettings(
            annotator = com.mikepenz.markdown.model.markdownAnnotator { fullText, child ->
                if (isMathNode(child)) {
                    val raw = fullText.substring(child.startOffset, child.endOffset)
                    val latex = stripMathDelims(raw)
                    // Measured → placeholder; blank/spaced/currency-shaped or
                    // unmeasured → raw literal. Always consumed: the default
                    // lib path drops math nodes silently.
                    if (latex != null && !hasEdgeSpaces(latex) && measured[latex] == true) {
                        val id = "math${counter++}"
                        idToLatex[id] = latex
                        appendInlineContent(id, raw)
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
            content.buildMarkdownAnnotatedString(
                textNode = node,
                style = MaterialTheme.typography.bodyLarge,
                annotatorSettings = settings,
            )
            pop()
        }
        // Counter is append-order deterministic; ids unique per paragraph.
        val inlineMap: Map<String, InlineTextContent> = idToLatex.mapNotNull { (id, latex) ->
            measurer.inlineContent(latex, inlineConfig)?.let { id to it }
        }.toMap()
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            inlineContent = inlineMap,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Max font-load retry rounds per paragraph (then raw fallback stands). */
private const val MAX_INLINE_RETRY = 3

/** True for GFM math nodes (inline + block); everything else uses defaults. */
fun isMathNode(child: org.intellij.markdown.ast.ASTNode): Boolean {
    val type = child.type
    return type == org.intellij.markdown.flavours.gfm.GFMElementTypes.INLINE_MATH ||
        type == org.intellij.markdown.flavours.gfm.GFMElementTypes.BLOCK_MATH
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

/**
 * Collects inline-math latexes by walking the AST (the parser — not regex
 * — owns math boundaries, so code spans can never leak in). Pure +
 * JVM-testable.
 */
fun collectInlineLatex(
    node: org.intellij.markdown.ast.ASTNode,
    fullText: String,
): List<String> {
    val out = mutableListOf<String>()
    fun walk(n: org.intellij.markdown.ast.ASTNode) {
        if (isMathNode(n)) {
            stripMathDelims(fullText.substring(n.startOffset, n.endOffset))?.let { out.add(it) }
        } else {
            n.children.forEach(::walk)
        }
    }
    walk(node)
    return out
}

/** Display `$$...$$` block: auto-wrapping LaTeX, app-theme mapped. */
@Composable
private fun DisplayMathBlock(latex: String) {
    val fallback: @Composable () -> Unit = {
        Text(
            text = latex,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        )
    }
    // Diagnostics-driven gate (plain function, remembered): severe parse
    // errors render the raw source styled instead of risking composition.
    val renderable = remember(latex) { isRenderableLatex(latex) }
    if (latex.isBlank() || !renderable) {
        fallback()
        return
    }
    LatexAutoWrap(
        latex = latex,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        config = LatexConfig(
            fontSize = DISPLAY_MATH_SIZE,
            theme = LatexTheme.material3(),
            accessibilityEnabled = true,
        ),
    )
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
