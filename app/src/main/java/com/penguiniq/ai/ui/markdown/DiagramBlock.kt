package com.penguiniq.ai.ui.markdown

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/*
 * Phase SVG-M3 — diagram rendering inside an AI answer.
 *
 * Constraints inherited from the existing chat experience:
 *  - A diagram must appear at FULL opacity immediately (no fade): the streaming
 *    polish work removed per-segment animation for exactly this reason.
 *  - The card sits on a fixed "paper" background. The prompt contract makes the
 *    model draw dark-on-light; following the app theme would make a diagram
 *    unreadable in dark mode, so the paper is deliberately theme-independent.
 *  - One tap opens a full-screen, vector-sharp view (no bitmap, no rasterising).
 *  - Parsing happens off the main thread in DiagramRenderer; while it runs the
 *    card keeps its bounds so the answer never jumps.
 */

private val PAPER = Color(0xFFFFFFFF)
private val INK_MUTED = Color(0xFF5B6572)
private val SCRIM = Color(0xF20B0F14)
private val MIN_HEIGHT = 120.dp
private val MAX_HEIGHT = 340.dp
private val DIALOG_PADDING = 16.dp

/** Renders a complete, already-sanitised SVG document. */
@Composable
fun DiagramBlock(
    svg: String,
    ordinal: Int,
    modifier: Modifier = Modifier,
) {
    val label = remember(svg) { svgAccessibilityLabel(svg) }
    val spoken = label ?: "Diagram ${ordinal + 1}"

    val state by produceState<DiagramRenderState>(DiagramRenderState.Loading, svg) {
        value = KsvgDiagramRenderer.parse(svg)
            ?.let { DiagramRenderState.Ready(it) }
            ?: DiagramRenderState.Failed
    }

    var expanded by remember { mutableStateOf(false) }

    when (val current = state) {
        DiagramRenderState.Loading -> DiagramCard(
            height = MIN_HEIGHT,
            spoken = spoken,
            clickable = false,
            onClickLabel = null,
            onTap = {},
        ) {
            CenteredNote("Drawing diagram…")
        }

        DiagramRenderState.Failed -> DiagramCard(
            height = MIN_HEIGHT,
            spoken = spoken,
            clickable = false,
            onClickLabel = null,
            onTap = {},
        ) {
            CenteredNote("This diagram couldn't be drawn.")
        }

        is DiagramRenderState.Ready -> {
            BoxWithConstraints(modifier.fillMaxWidth()) {
                val height = diagramHeight(current.parsed.aspectRatio, maxWidth, MIN_HEIGHT, MAX_HEIGHT)
                DiagramCard(
                    height = height,
                    spoken = spoken,
                    clickable = true,
                    onClickLabel = "Enlarge diagram",
                    onTap = { expanded = true },
                    modifier = Modifier.testTag("diagram-$ordinal"),
                ) {
                    DiagramCanvas(current.parsed, spoken, Modifier.fillMaxSize())
                }
            }
            if (expanded) {
                FullScreenDiagram(
                    label = label ?: "Diagram",
                    parsed = current.parsed,
                    onDismiss = { expanded = false },
                )
            }
        }
    }
}

/** Streaming: the fence is open, the document is still arriving. */
@Composable
fun DiagramPendingBlock(modifier: Modifier = Modifier) {
    DiagramCard(
        height = MIN_HEIGHT,
        spoken = "Diagram being drawn",
        clickable = false,
        onClickLabel = null,
        onTap = {},
        modifier = modifier,
    ) {
        CenteredNote("Drawing diagram…")
    }
}

/** The block could not be drawn safely (malformed, incomplete, or rejected). */
@Composable
fun DiagramInvalidBlock(reason: SvgRejectReason, modifier: Modifier = Modifier) {
    val text = when (reason) {
        SvgRejectReason.INCOMPLETE -> "Diagram incomplete — try regenerating."
        else -> "This diagram couldn't be drawn."
    }
    DiagramCard(
        height = MIN_HEIGHT,
        spoken = text,
        clickable = false,
        onClickLabel = null,
        onTap = {},
        modifier = modifier,
    ) {
        CenteredNote(text)
    }
}

// ---------------------------------------------------------------------------
// Pieces
// ---------------------------------------------------------------------------

private sealed interface DiagramRenderState {
    data object Loading : DiagramRenderState
    data class Ready(val parsed: ParsedDiagram) : DiagramRenderState
    data object Failed : DiagramRenderState
}

@Composable
private fun DiagramCard(
    height: Dp,
    spoken: String,
    clickable: Boolean,
    onClickLabel: String?,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val base = modifier
        .fillMaxWidth()
        .height(height)
        .semantics(mergeDescendants = true) { contentDescription = spoken }
    val clickModifier = if (clickable) {
        base.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onTap)
    } else {
        base
    }
    Surface(
        modifier = clickModifier,
        color = PAPER,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun CenteredNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = INK_MUTED,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(16.dp),
    )
}

@Composable
private fun DiagramCanvas(parsed: ParsedDiagram, spoken: String, modifier: Modifier) {
    Canvas(modifier = modifier.semantics { contentDescription = spoken }) {
        KsvgDiagramRenderer.draw(parsed, drawContext.canvas.nativeCanvas)
    }
}

@Composable
private fun FullScreenDiagram(label: String, parsed: ParsedDiagram, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(color = SCRIM) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val available = (maxWidth - DIALOG_PADDING * 2).coerceAtLeast(1.dp)
                val height = diagramHeight(
                    parsed.aspectRatio,
                    available,
                    MIN_HEIGHT,
                    (maxHeight * 0.8f).coerceAtLeast(MIN_HEIGHT),
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        color = PAPER,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.widthIn(max = available).height(height),
                    ) {
                        Box(Modifier.fillMaxSize().padding(12.dp)) {
                            DiagramCanvas(parsed, label, Modifier.fillMaxSize())
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(56.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close diagram",
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/**
 * Height for a given width + aspect ratio, clamped so a very tall diagram cannot
 * take over the screen. [max] is guaranteed to be ≥ [min] by the caller.
 */
internal fun diagramHeight(aspectRatio: Float, width: Dp, min: Dp, max: Dp): Dp {
    val safe = if (aspectRatio.isFinite() && aspectRatio > 0.05f) aspectRatio else 16f / 9f
    val upper = if (max > min) max else min
    return (width / safe).coerceIn(min, upper)
}
