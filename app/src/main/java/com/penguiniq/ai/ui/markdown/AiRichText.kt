package com.penguiniq.ai.ui.markdown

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hrm.latex.renderer.LatexAutoWrap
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
 * Phase 11 — AiRichText: library-based rich rendering adapter.
 *
 * Pipeline: raw Message.text → ONE mikepenz Markdown (full GFM: lists stay
 * intact, tables, code) → huarangmeng LatexAutoWrap for display math via
 * the lib's `custom` block hook (GFM BLOCK_MATH nodes) → measured inline
 * `$...$` via the lib's own annotator hook (all other spans stay default).
 * Malformed content degrades to styled plain text; nothing ever crashes.
 *
 * No source splitting: an earlier design cut `$$...$$` out into separate
 * composables and thereby severed list-item continuations (orphaned
 * "1." markers + stranded code bubbles). Block math now renders in place.
 *
 * Raw-source rule: Message.text is untouched (copy/retry/persist intact);
 * this layer is presentation only. Theme comes from the composed M3
 * scheme (follows app themePref incl. in-app Light/Dark overrides —
 * including inline math, which explicitly uses LatexTheme.material3()).
 */

/** Display math baseline: body + 2sp. */
private val DISPLAY_MATH_SIZE = 18.sp

/**
 * Tall display constructs that overflow an inline line (row breaks or
 * matrix environments). Pure + JVM-testable.
 */
private fun isTallMath(latex: String): Boolean =
    "\\\\" in latex || "\\begin{" in latex

/**
 * Lifts tall single-line `$$...$$` spans (whole trimmed line) to top-level
 * display blocks by blank-separating them. The parser nests such spans
 * inside paragraphs, where an inline placeholder overflows the line;
 * lifted, they become sibling BLOCK_MATH nodes (list indent preserved, so
 * items stay intact) rendered by the display hook below.
 *
 * Untouched: mid-text `$$` (stays inline), short spans (inline is fine),
 * unclosed `$$` (streaming-safe raw), fenced code, table rows.
 * Presentation-only transform; Message.text is never modified.
 */
fun liftTallDisplayMath(src: String): String {
    val text = src.replace("\r\n", "\n").replace('\r', '\n')
    val lines = text.split('\n')
    // Fast path: no display math at all.
    if (!lines.any { "$$" in it }) return text
    val out = mutableListOf<String>()
    var inFence: String? = null
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        val fence = if (trimmed.startsWith("```")) "```" else if (trimmed.startsWith("~~~")) "~~~" else null
        if (fence != null) {
            inFence = if (inFence == null) fence else if (inFence == fence) null else inFence
            out.add(line)
            i++
            continue
        }
        if (inFence != null || trimmed.startsWith("|")) {
            out.add(line)
            i++
            continue
        }
        val first = trimmed.indexOf("$$")
        if (first < 0) {
            out.add(line)
            i++
            continue
        }
        // Whole trimmed line = one $$...$$ span?
        val last = trimmed.lastIndexOf("$$")
        if (first == 0 && last > first && trimmed.indexOf("$$", first + 2) == last &&
            isTallMath(trimmed.substring(first + 2, last))
        ) {
            if (out.isNotEmpty() && out.last().isNotBlank()) out.add("")
            out.add(line)
            if (i + 1 < lines.size && lines[i + 1].isNotBlank()) out.add("")
            i++
            continue
        }
        out.add(line)
        i++
    }
    return out.joinToString("\n")
}

@Composable
fun AiRichText(
    text: String,
    modifier: Modifier = Modifier,
    streaming: Boolean = false,
    selectable: Boolean = false,
) {
    val lifted = remember(text) { liftTallDisplayMath(text) }
    val content: @Composable () -> Unit = {
        MikepenzSegment(text = lifted, modifier = modifier)
    }
    if (selectable) {
        SelectionContainer(content = content)
    } else {
        content()
    }
}

@Composable
private fun MikepenzSegment(text: String, modifier: Modifier = Modifier) {
    // Retained across full-so-far updates: no loading flicker while streaming.
    val state = rememberMarkdownState(text, retainState = true)
    val ambientAnnotator = LocalMarkdownAnnotator.current
    // Self-reference for the custom-fallback recursion below.
    var componentsRef: MarkdownComponents? = null
    val components = remember(text) {
        markdownComponents(
                paragraph = {
                    // NOTE: it.content is the WHOLE message text (node offsets
                    // align into it) — never slice it; routing must inspect the
                    // node's own subtree, not the full content.
                    val nodeText = it.content.substring(
                        it.node.startOffset.coerceIn(0, it.content.length),
                        it.node.endOffset.coerceIn(0, it.content.length),
                    ).trimStart()
                    when {
                    nodeText.startsWith("Refer") -> {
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
                    nodeHasMath(it.node) -> {
                        MarkdownMathParagraph(
                            content = it.content,
                            node = it.node,
                            ambientAnnotator = ambientAnnotator,
                        )
                    }
                    else -> MarkdownParagraph(it.content, it.node)
                }
            },
            custom = { type, model ->
                android.util.Log.d("AiRichText", "custom type=$type")
                if (type == GFMElementTypes.BLOCK_MATH) {
                    val raw = model.content.substring(
                        model.node.startOffset.coerceIn(0, model.content.length),
                        model.node.endOffset.coerceIn(0, model.content.length),
                    )
                    DisplayMathBlock(raw)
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
            .padding(bottom = 4.dp),
    )
}

/**
 * `$`-paragraph: default lib spans (bold/italic/code/link) via its own
 * builder; the chained annotator consumes INLINE_MATH/BLOCK_MATH nodes.
 *
 * Gap-proofing: the GFM parser owns math boundaries (TEXT-node scanning
 * never saw the formulas — the lib drops unhandled math nodes silently).
 * Every formula is PRE-MEASURED before the string build: measured →
 * placeholder, unmeasured (fonts still loading) → raw `$...$` appended
 * literally. A missing inlineContent id renders NOTHING in Compose, so
 * omission is now impossible. Unmeasured paragraphs retry (fresh measurer,
 * capped) so typeset math upgrades in place once fonts arrive.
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
            // Explicit M3 mapping (not auto/system): on a light app theme
            // with dark system theme, auto() rendered near-invisible white.
            theme = LatexTheme.material3(),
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
        // Append-order counter: ids match the inlineMap construction below
        // (same predicate, same document order).
        val idCounter = intArrayOf(0)
        val settings = annotatorSettings(
            annotator = com.mikepenz.markdown.model.markdownAnnotator { fullText, child ->
                if (isMathNode(child)) {
                    val raw = fullText.substring(child.startOffset, child.endOffset)
                    val latex = cleanMathLatex(raw)
                    // Measured → placeholder; blank/currency-shaped or
                    // unmeasured → raw literal. Always consumed: the default
                    // lib path drops math nodes silently.
                    if (latex != null && measured[latex] == true) {
                        appendInlineContent("math${idCounter[0]++}", raw)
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
        // Counter is append-order deterministic; ids unique per paragraph.
        // (Recomputed here to match emission order above.)
        val inlineMap: Map<String, InlineTextContent> = linkedMapOf<String, String>().let { idToLatex ->
            var counter = 0
            collectInlineLatex(node, content).forEach { latex ->
                if (measured[latex] == true) {
                    idToLatex["math${counter++}"] = latex
                }
            }
            idToLatex.mapNotNull { (id, latex) ->
                measurer.inlineContent(latex, inlineConfig)?.let { id to it }
            }.toMap()
        }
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

/**
 * Cleaned latex for a math-node literal, or null when it must stay raw:
 * blank, single-`$` with edge spaces (currency rule), or degenerate.
 * Double-`$$` padding spaces are trimmed (display content, never currency).
 * Pure + JVM-testable.
 */
fun cleanMathLatex(raw: String): String? {
    var s = stripMathDelims(raw) ?: return null
    if (raw.startsWith("$$")) s = s.trim()
    if (s.isBlank() || hasEdgeSpaces(s)) return null
    // A clean formula never holds a raw `$` (currency pairs like `$5 and
    // $10` collapse here and stay literal).
    if ('$' in s) return null
    return s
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

/** Display `$$...$$` raw span: auto-wrapping LaTeX, app-theme mapped. */
@Composable
private fun DisplayMathBlock(rawSpan: String) {
    val latex = stripMathDelims(rawSpan)?.trim().orEmpty()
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
