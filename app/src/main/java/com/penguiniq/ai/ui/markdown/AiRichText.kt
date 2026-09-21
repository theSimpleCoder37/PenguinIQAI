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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hrm.latex.renderer.LatexAutoWrap
import com.hrm.latex.renderer.measure.LatexMeasurerState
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
import org.intellij.markdown.MarkdownTokenTypes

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
    val inlineConfig = LatexConfig(
        fontSize = MaterialTheme.typography.bodyLarge.fontSize,
        accessibilityEnabled = true,
    )
    val latexMeasurer = rememberLatexMeasurer(inlineConfig)
    val content: @Composable () -> Unit = {
        Column(modifier = modifier.fillMaxWidth()) {
            segments.forEach { segment ->
                when (segment) {
                    is Segment.Markdown -> MikepenzSegment(
                        text = segment.text,
                        measurer = latexMeasurer,
                        inlineConfig = inlineConfig,
                    )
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
private fun MikepenzSegment(
    text: String,
    measurer: LatexMeasurerState,
    inlineConfig: LatexConfig,
) {
    // Retained across full-so-far updates: no loading flicker while streaming.
    val state = rememberMarkdownState(text, retainState = true)
    // id -> latex, filled during the lib's own string build (same pass).
    val mathSources = remember(text) { mutableMapOf<String, String>() }
    val ambientAnnotator = LocalMarkdownAnnotator.current
    val components = remember(text, measurer) {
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
                            measurer = measurer,
                            inlineConfig = inlineConfig,
                            mathSources = mathSources,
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
 * builder; the chained annotator consumes TEXT nodes carrying inline math
 * and emits measured placeholders. `$` inside code spans never reaches a
 * TEXT node (separate CODE_SPAN); unmatched/currency `$` stays literal.
 * Alt text keeps raw `$...$`, so failed measurements degrade gracefully.
 */
@Composable
private fun MarkdownMathParagraph(
    content: String,
    node: org.intellij.markdown.ast.ASTNode,
    measurer: LatexMeasurerState,
    inlineConfig: LatexConfig,
    mathSources: MutableMap<String, String>,
    ambientAnnotator: MarkdownAnnotator,
) {
    mathSources.clear()
    var counter = 0
    val settings = annotatorSettings(
        annotator = com.mikepenz.markdown.model.markdownAnnotator { fullText, child ->
            if (child.type == MarkdownTokenTypes.TEXT) {
                val literal = fullText.substring(child.startOffset, child.endOffset)
                val ranges = findInlineMathRanges(literal)
                if (ranges.isEmpty()) {
                    false // default handling
                } else {
                    var cursor = 0
                    for (range in ranges) {
                        append(literal.substring(cursor, range.first))
                        val latex = literal.substring(range.first + 1, range.last)
                        val id = "math${counter++}"
                        mathSources[id] = latex
                        appendInlineContent(id, "$" + latex + "$")
                        cursor = range.last + 1
                    }
                    append(literal.substring(cursor))
                    true
                }
            } else {
                ambientAnnotator.annotate?.invoke(this, fullText, child) ?: false
            }
        },
    )
    val annotated = androidx.compose.ui.text.buildAnnotatedString {
        pushStyle(MaterialTheme.typography.bodyLarge.toSpanStyle())
        buildMarkdownAnnotatedString(
            content = content,
            node = node,
            annotatorSettings = settings,
        )
        pop()
    }
    // Measured map: null measurement omits the id so Compose renders the
    // raw `$...$` alt text instead — graceful by design.
    val inlineMap: Map<String, InlineTextContent> = mathSources.mapNotNull { (id, latex) ->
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
