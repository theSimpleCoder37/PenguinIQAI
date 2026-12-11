package com.penguiniq.ai.ui.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hrm.latex.renderer.measure.LatexMeasurerState
import com.hrm.latex.renderer.model.LatexConfig
import com.mikepenz.markdown.annotator.annotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.compose.LocalMarkdownColors
import com.mikepenz.markdown.compose.LocalMarkdownDimens
import com.mikepenz.markdown.compose.components.MarkdownComponentModel
import com.mikepenz.markdown.model.markdownAnnotator
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes.HEADER
import org.intellij.markdown.flavours.gfm.GFMElementTypes.ROW
import org.intellij.markdown.flavours.gfm.GFMTokenTypes.CELL

/** Narrowest width a column may take (readability floor). */
val TableMinColumnWidth: Dp = 96.dp

/** Practical upper bound for natural (unforced) column growth. */
val TableMaxColumnWidth: Dp = 640.dp

/**
 * Safety valve for pathological unbreakable tokens (a pasted multi-KB
 * URL with no separators). Beyond this we prefer a scrollable clip over
 * an unusably wide table.
 */
val TableHardMaxColumnWidth: Dp = 1600.dp

/**
 * Pure column-width solver. All inputs/outputs are in PIXELS so the
 * function has no Compose or density dependency and is JVM-testable.
 */
fun computeTableColumnWidthsPx(
    columnMinIntrinsicPx: List<Float>,
    columnContentPx: List<Float>,
    availableWidthPx: Float,
    minColumnPx: Float = 96f,
    maxColumnPx: Float = 640f,
    hardMaxPx: Float = 1600f,
): List<Float> {
    require(columnMinIntrinsicPx.size == columnContentPx.size) {
        "columnMinIntrinsicPx and columnContentPx must have the same size " +
            "(got ${columnMinIntrinsicPx.size} vs ${columnContentPx.size})"
    }
    if (columnMinIntrinsicPx.isEmpty()) return emptyList()
    val n = columnMinIntrinsicPx.size

    val floors = FloatArray(n) { i ->
        columnMinIntrinsicPx[i].coerceIn(minColumnPx, hardMaxPx)
    }
    val floorSum = floors.sum()

    if (availableWidthPx <= 0f || floorSum >= availableWidthPx) return floors.toList()

    val desired = FloatArray(n) { i ->
        val contentCapped = columnContentPx[i].coerceAtMost(maxColumnPx)
        maxOf(contentCapped, floors[i])
    }

    val result = floors.copyOf()
    var budget = availableWidthPx - floorSum

    repeat(2) {
        if (budget <= 0.5f) return@repeat
        val wants = FloatArray(n) { i -> (desired[i] - result[i]).coerceAtLeast(0f) }
        val totalWant = wants.sum()
        if (totalWant <= 0.5f) return@repeat
        val scale = minOf(1f, budget / totalWant)
        for (i in 0 until n) {
            val add = wants[i] * scale
            result[i] += add
            budget -= add
        }
    }

    val leftover = availableWidthPx - result.sum()
    if (leftover > 1f) {
        val rooms = FloatArray(n) { i ->
            (maxOf(maxColumnPx, floors[i]) - result[i]).coerceAtLeast(0f)
        }
        val totalRoom = rooms.sum()
        if (totalRoom > 1f) {
            val scale = minOf(1f, leftover / totalRoom)
            for (i in 0 until n) result[i] += rooms[i] * scale
        }
    }
    return result.toList()
}

fun maxPerColumn(rows: List<List<Float>>): List<Float> {
    val cols = rows.maxOfOrNull { it.size } ?: return emptyList()
    return (0 until cols).map { col ->
        rows.maxOfOrNull { row -> if (col < row.size) row[col] else 0f } ?: 0f
    }
}

private fun unbreakableWidthPx(
    text: AnnotatedString,
    style: TextStyle,
    measurer: TextMeasurer,
    density: Density,
): Float {
    val plain = text.text
    if (plain.isEmpty()) return 0f
    val tokens = plain.split(' ', '\t', '\n', '\u00A0').filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return 0f
    var max = 0f
    for (t in tokens) {
        val w = unwrappedWidthPx(AnnotatedString(t), style, measurer, density)
        if (w > max) max = w
    }
    return max
}

/**
 * `TextMeasurer.measure` is main-thread work. It was repeated for every cell
 * token each time LazyColumn re-composed the message, so a table cost the same
 * on every scroll re-entry. Widths are pure values; cache them by content,
 * style and the display density. The measurer is deliberately not part of the
 * key: `rememberTextMeasurer()` returns a new instance on every re-entry, so
 * keying on it would miss the cache on exactly the scroll path this protects.
 */
private fun unwrappedWidthPx(
    text: AnnotatedString,
    style: TextStyle,
    measurer: TextMeasurer,
    density: Density,
): Float {
    if (text.isEmpty()) return 0f
    val key = TableMeasureKey(text, style, density.density, density.fontScale)
    val cached = synchronized(tableMeasureCache) { tableMeasureCache[key] }
    if (cached != null) return cached
    val width = measurer.measure(
        text = text,
        style = style,
        softWrap = false,
        maxLines = 1,
    ).size.width.toFloat()
    synchronized(tableMeasureCache) { tableMeasureCache[key] = width }
    return width
}

private data class TableMeasureKey(
    val text: AnnotatedString,
    val style: TextStyle,
    val density: Float,
    val fontScale: Float,
)

private const val MAX_CACHED_TABLE_MEASURES = 512

private val tableMeasureCache =
    object : LinkedHashMap<TableMeasureKey, Float>(MAX_CACHED_TABLE_MEASURES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TableMeasureKey, Float>): Boolean =
            size > MAX_CACHED_TABLE_MEASURES
    }

/**
 * Content-aware Markdown table. Wraps text, distributes column widths
 * from measured content, and scrolls horizontally only when the summed
 * floors overflow the viewport. Never truncates content.
 */
@Composable
fun RichMarkdownTable(
    model: MarkdownComponentModel,
    measurer: LatexMeasurerState,
    inlineConfig: LatexConfig,
    lineHeightPx: Float,
    modifier: Modifier = Modifier,
) {
    val content = model.content
    val node = model.node
    // RichTable lives inside the study-content renderer; the Manrope
    // default-liga "(c)"→© substitution must not leak into cells either.
    val style = model.typography.table.copy(fontFeatureSettings = NO_FONT_LIGATURES)
    val dimens = LocalMarkdownDimens.current
    val cellPadding = dimens.tableCellPadding
    val cornerSize = dimens.tableCornerSize
    val tableBackground = LocalMarkdownColors.current.tableBackground
    val density = LocalDensity.current

    val rowNodes = remember(node) {
        node.children
            .filter { it.type == HEADER || it.type == ROW }
            .map { row -> row.children.filter { it.type == CELL }.toList() }
            .toList()
    }
    if (rowNodes.isEmpty()) return
    val columnCount = rowNodes.maxOf { it.size }

    val rawCellTexts = remember(rowNodes, content) {
        rowNodes.map { row ->
            row.map { cell ->
                content.substring(cell.startOffset, cell.endOffset).trim()
            }
        }
    }

    val textMeasurer = rememberTextMeasurer()
    val padPx = with(density) { cellPadding.toPx() } * 2f

    val columnFloorsPx = remember(rawCellTexts, style, density, padPx, columnCount) {
        maxPerColumn(
            rawCellTexts.map { row ->
                List(columnCount) { col ->
                    if (col < row.size) {
                        unbreakableWidthPx(AnnotatedString(row[col]), style, textMeasurer, density) + padPx
                    } else 0f
                }
            },
        )
    }
    val columnContentPx = remember(rawCellTexts, style, density, padPx, columnCount) {
        maxPerColumn(
            rawCellTexts.map { row ->
                List(columnCount) { col ->
                    if (col < row.size) {
                        unwrappedWidthPx(AnnotatedString(row[col]), style, textMeasurer, density) + padPx
                    } else 0f
                }
            },
        )
    }

    val minColPx = with(density) { TableMinColumnWidth.toPx() }
    val maxColPx = with(density) { TableMaxColumnWidth.toPx() }
    val hardMaxPx = with(density) { TableHardMaxColumnWidth.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val availablePx = with(density) { maxWidth.toPx() }
        val widthsPx = remember(columnFloorsPx, columnContentPx, availablePx, minColPx, maxColPx, hardMaxPx) {
            computeTableColumnWidthsPx(
                columnMinIntrinsicPx = columnFloorsPx,
                columnContentPx = columnContentPx,
                availableWidthPx = availablePx,
                minColumnPx = minColPx,
                maxColumnPx = maxColPx,
                hardMaxPx = hardMaxPx,
            )
        }
        if (widthsPx.isEmpty()) return@BoxWithConstraints
        val totalPx = widthsPx.sum()
        val totalDp = with(density) { totalPx.toDp() }
        val scrollable = totalPx > availablePx + 1f
        val columnWidthsDp = widthsPx.map { with(density) { it.toDp() } }

        Box(
            modifier = Modifier
                .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .width(totalDp)
                .background(tableBackground, RoundedCornerShape(cornerSize)),
        ) {
            Column(modifier = Modifier.requiredWidth(totalDp)) {
                rowNodes.forEachIndexed { index, rowCells ->
                    if (index == 1) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            thickness = 0.5.dp,
                        )
                    }
                    RichTableRow(
                        content = content,
                        rowCells = rowCells,
                        columnWidths = columnWidthsDp,
                        cellPadding = cellPadding,
                        isHeader = index == 0,
                        style = style,
                        measurer = measurer,
                        inlineConfig = inlineConfig,
                        lineHeightPx = lineHeightPx,
                    )
                }
            }
        }
    }
}

@Composable
private fun RichTableRow(
    content: String,
    rowCells: List<ASTNode>,
    columnWidths: List<Dp>,
    cellPadding: Dp,
    isHeader: Boolean,
    style: TextStyle,
    measurer: LatexMeasurerState,
    inlineConfig: LatexConfig,
    lineHeightPx: Float,
) {
    Row(verticalAlignment = Alignment.Top) {
        columnWidths.forEachIndexed { col, width ->
            Box(modifier = Modifier.width(width)) {
                if (col < rowCells.size) {
                    RichTableCell(
                        content = content,
                        cellNode = rowCells[col],
                        maxWidth = width - (cellPadding * 2),
                        isHeader = isHeader,
                        style = style,
                        measurer = measurer,
                        inlineConfig = inlineConfig,
                        lineHeightPx = lineHeightPx,
                        modifier = Modifier.padding(cellPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun RichTableCell(
    content: String,
    cellNode: ASTNode,
    maxWidth: Dp,
    isHeader: Boolean,
    style: TextStyle,
    measurer: LatexMeasurerState,
    inlineConfig: LatexConfig,
    lineHeightPx: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val maxWidthPx = with(density) { maxWidth.toPx() }
    val fontScale = LocalDensity.current.fontScale
    val rowStyle = if (isHeader) style.copy(fontWeight = FontWeight.Bold) else style
    val color = LocalMarkdownColors.current.text

    val mathNodes = remember(cellNode) {
        val nodes = mutableListOf<ASTNode>()
        fun walk(n: ASTNode) {
            if (isMathNode(n)) nodes.add(n) else n.children.forEach(::walk)
        }
        walk(cellNode)
        nodes
    }

    val mathJobs = remember(mathNodes, maxWidthPx, measurer, fontScale, lineHeightPx) {
        mathNodes.map { node ->
            val raw = content.substring(node.startOffset, node.endOffset)
            val latex = cleanMathLatex(raw)
            if (latex == null) {
                MathJob(node, null, MathPlacement.RAW, null)
            } else {
                val state = measureCached(
                    cache = MathMeasure.cache,
                    measurer = measurer,
                    latex = latex,
                    config = inlineConfig,
                    availableWidthPx = maxWidthPx,
                    fontScale = fontScale,
                    configVersion = MATH_CONFIG_VERSION,
                    attemptsExhausted = false,
                )
                var placement = decideMathPlacement(
                    measuredWidthPx = state.dims?.first,
                    measuredHeightPx = state.dims?.second,
                    availableWidthPx = maxWidthPx,
                    lineHeightPx = lineHeightPx,
                )
                if (placement == MathPlacement.PROMOTE) {
                    placement = MathPlacement.RAW // cannot promote inside a cell
                }
                val inlineContent = if (placement == MathPlacement.INLINE) {
                    measurer.inlineContent(latex, inlineConfig)
                } else null
                MathJob(node, latex, placement, inlineContent)
            }
        }
    }

    val inlineMap = remember(mathJobs) {
        mathJobs.mapNotNull { job ->
            job.inlineContent?.let { "math_${job.node.startOffset}" to it }
        }.toMap()
    }

    // annotatorSettings() is @Composable — must be called in the composable
    // body, not inside remember. The lambda captures the CURRENT mathJobs
    // (itself remembered), so a recomposition with new math routes uses the
    // new map without re-parsing the cell text.
    val settings = annotatorSettings(
        annotator = markdownAnnotator { text, child ->
            if (isMathNode(child)) {
                val raw = text.substring(child.startOffset, child.endOffset)
                val job = mathJobs.find { it.node == child }
                if (job?.placement == MathPlacement.INLINE && job.inlineContent != null) {
                    appendInlineContent("math_${child.startOffset}", raw)
                } else {
                    append(raw)
                }
                true
            } else {
                false
            }
        }
    )

    val annotatedString = remember(cellNode, content, rowStyle, settings) {
        buildAnnotatedString {
            pushStyle(rowStyle.toSpanStyle())
            buildMarkdownAnnotatedString(
                content = content,
                node = cellNode,
                annotatorSettings = settings,
            )
            pop()
        }
    }

    Text(
        text = annotatedString,
        style = rowStyle,
        color = color,
        maxLines = Int.MAX_VALUE,
        softWrap = true,
        overflow = TextOverflow.Clip,
        inlineContent = inlineMap,
        modifier = modifier,
    )
}

private data class MathJob(
    val node: ASTNode,
    val latex: String?,
    val placement: MathPlacement,
    val inlineContent: InlineTextContent?,
)