package com.penguiniq.ai.ui.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.ThemePref
import kotlinx.coroutines.delay

/*
 * Phase 11 — Compose markdown surface (in-house, zero dependencies).
 *
 * Token map (frozen typography, documented):
 * - body/paragraphs/lists/quotes: bodyLarge (t-ai-body 16/26)
 * - `#` → titleLarge bold, `##` → titleMedium bold, `###` → titleSmall bold
 * - inline code + code blocks + tables: system FontFamily.Monospace on
 *   surfaceVariant (no new font assets)
 * - math: italic body + primary-tinted bg; `$$` blocks additionally centered
 * - quote: 2dp primary start border + italic body
 * - rule: outlineVariant divider
 * - destructive/selectable behavior unchanged (see AiText).
 *
 * Streaming: settled messages parse once via remember(text). Streaming
 * messages re-parse immediately on newline boundaries, else debounced
 * 120ms (effect restarts per delta, so the timer settles after bursts).
 * Parsing is pure/total — worst case is a plain render, never a crash or
 * flicker-inducing exception. Auto-scroll keys on raw text length upstream
 * and is untouched here.
 */

/** Throttled block parse for streaming text; immediate for settled text. */
@Composable
internal fun rememberParsedMarkdown(text: String, streaming: Boolean): List<MdBlock> {
    if (!streaming) return remember(text) { parseMarkdown(text) }
    var parsed by remember { mutableStateOf(parseMarkdown(text)) }
    LaunchedEffect(text) {
        if (!text.endsWith('\n')) delay(120)
        parsed = parseMarkdown(text)
    }
    return parsed
}

@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    streaming: Boolean = false,
) {
    val blocks = rememberParsedMarkdown(text, streaming)
    val styles = MdTextStyle(
        code = SpanStyle(
            fontFamily = FontFamily.Monospace,
            background = MaterialTheme.colorScheme.surfaceVariant,
        ),
        math = SpanStyle(
            fontStyle = FontStyle.Italic,
            background = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        ),
        refer = SpanStyle(
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        ),
    )
    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEach { block ->
            MdBlockView(block, styles)
        }
    }
}

@Composable
private fun MdBlockView(block: MdBlock, styles: MdTextStyle) {
    when (block) {
        is MdBlock.Paragraph -> {
            if (block.isRefer) {
                Text(
                    text = block.inlines.plainText(),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    text = block.inlines.toAnnotatedString(styles),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        is MdBlock.Heading -> {
            val style = when (block.level) {
                1 -> MaterialTheme.typography.titleLarge
                2 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.titleSmall
            }
            Text(
                text = block.inlines.toAnnotatedString(styles),
                style = style.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
            )
        }
        is MdBlock.Bullets -> {
            Column(Modifier.padding(start = 16.dp)) {
                block.items.forEach { item ->
                    Text(
                        text = bulletAnnotated("•  ", item, styles),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        is MdBlock.Numbered -> {
            Column(Modifier.padding(start = 16.dp)) {
                block.numbers.zip(block.items).forEach { (number, item) ->
                    Text(
                        text = bulletAnnotated("$number. ", item, styles),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        is MdBlock.CodeBlock -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    text = block.code,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        is MdBlock.MathBlock -> {
            // Grids (multi-line after simplification) need monospace to keep
            // columns aligned; single-line formulas stay proportional italic.
            val simplified = simplifyLatex(block.latex)
            val math = listOf(Inline.Math(block.latex)).toAnnotatedString(styles)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    text = math,
                    style = if (simplified.contains('\n')) {
                        MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace)
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }
        is MdBlock.Table -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    text = renderTableText(block.headers, block.rows),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        is MdBlock.Quote -> {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
            ) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(start = 2.dp)
                        .fillMaxHeight(),
                )
                Text(
                    text = block.inlines.toAnnotatedString(styles),
                    style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp, top = 2.dp, bottom = 2.dp),
                )
            }
        }
        MdBlock.Divider -> {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                thickness = 1.dp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

private fun bulletAnnotated(prefix: String, item: List<Inline>, styles: MdTextStyle) =
    androidx.compose.ui.text.buildAnnotatedString {
        append(prefix)
        append(item.toAnnotatedString(styles))
    }

@Preview(name = "Markdown — sample answer (360×800) Dark", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun MarkdownSampleDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        MarkdownText(
            text = "**Question:** What is \$F = ma\$?\n\n**Answer:**\n\nNewton's second law states that:\n\n\$\$F = ma\$\$\n\n1. Force equals mass times acceleration.\n2. SI unit is newton.\n\n**Memory Trick:**\n\n> Remember *FMA* — **F**orce = **m**ass × **a**cceleration.\n\n**Sources:**\n\n- [S1] Laws of Motion\n\nRefer Fig 4.2 in your textbook.",
            modifier = Modifier.padding(16.dp),
        )
    }
}
