package com.penguiniq.ai.ui.markdown

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.ZoomIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import com.penguiniq.ai.R
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/*
 * Phase SVG-M3/M5 — diagram rendering inside an AI answer.
 *
 * Constraints inherited from the existing chat experience:
 *  - A diagram must appear at FULL opacity immediately (no fade): the streaming
 *    polish work removed per-segment animation for exactly this reason.
 *  - The card sits on a fixed light "paper" background. The prompt contract makes
 *    the model draw dark-on-light; following the app theme would make a diagram
 *    unreadable in dark mode, so the paper stays light in both themes (only the
 *    border and shadow take theme colours).
 *  - Parsing happens off the main thread in DiagramRenderer; while it runs the
 *    card keeps its bounds so the answer never jumps.
 *  - The full-screen view is vector and supports pinch-zoom / double-tap / pan,
 *    because a dense textbook figure is unreadable at card size.
 */

/** Soft paper: easier on the eye than pure white, still high contrast for dark ink. */
private val PAPER = Color(0xFFFBFCFE)
private val INK_MUTED = Color(0xFF5B6572)
private val SCRIM = Color(0xF20B0F14)
private val MIN_HEIGHT = 130.dp
private val MAX_HEIGHT = 480.dp
private val CARD_SHAPE = RoundedCornerShape(16.dp)
private val DIALOG_PADDING = 16.dp
private const val MAX_ZOOM = 4f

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
    // Reserve the final height immediately: the viewBox is present in the first
    // line of almost every document, so the skeleton card can already be the
    // right size and the answer never reflows when the parse lands.
    val hint = remember(svg) { svgViewBoxAspect(svg) }

    when (val current = state) {
        DiagramRenderState.Loading -> DiagramCard(
            height = hintHeight(hint),
            spoken = spoken,
            clickable = false,
            onClickLabel = null,
            onTap = {},
        ) {
            DrawingNote()
        }

        DiagramRenderState.Failed -> DiagramCard(
            height = MIN_HEIGHT,
            spoken = spoken,
            clickable = false,
            onClickLabel = null,
            onTap = {},
        ) {
            UnavailableNote("This diagram couldn't be drawn.")
        }

        is DiagramRenderState.Ready -> {
            BoxWithConstraints(modifier.fillMaxWidth()) {
                val height = diagramHeight(
                    aspectRatio = current.parsed.aspectRatio,
                    width = maxWidth,
                    min = MIN_HEIGHT,
                    max = chartMaxHeight(),
                )
                DiagramCard(
                    height = height,
                    spoken = spoken,
                    clickable = true,
                    onClickLabel = "Enlarge diagram",
                    onTap = { expanded = true },
                    modifier = Modifier.testTag("diagram-$ordinal"),
                ) {
                    DiagramCanvas(current.parsed, Modifier.fillMaxSize())
                    EnlargeBadge(Modifier.align(Alignment.TopEnd))
                }
            }
            if (expanded) {
                FullScreenDiagram(
                    label = label ?: "Diagram ${ordinal + 1}",
                    parsed = current.parsed,
                    onDismiss = { expanded = false },
                )
            }
        }
    }
}

/** Streaming: the fence is open, the document is still arriving. */
@Composable
fun DiagramPendingBlock(modifier: Modifier = Modifier, aspectHint: Float? = null) {
    DiagramCard(
        height = hintHeight(aspectHint),
        spoken = "Diagram being drawn",
        clickable = false,
        onClickLabel = null,
        onTap = {},
        modifier = modifier,
    ) {
        DrawingNote()
    }
}

/** The block could not be drawn safely (malformed, incomplete, or rejected). */
@Composable
fun DiagramInvalidBlock(reason: SvgRejectReason, modifier: Modifier = Modifier) {
    val text = when (reason) {
        SvgRejectReason.INCOMPLETE -> "Diagram incomplete — try regenerating."
        SvgRejectReason.EXTERNAL_REFERENCE,
        SvgRejectReason.UNSUPPORTED_TAG,
        SvgRejectReason.FORBIDDEN_ATTRIBUTE,
        SvgRejectReason.DECLARATION,
        -> "This diagram used unsupported content, so it wasn't drawn."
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
        UnavailableNote(text)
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
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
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
        shape = CARD_SHAPE,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        shadowElevation = 1.dp,
        tonalElevation = 0.dp,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

/** Small corner hint that the card can be opened — no text, so it never competes with the figure. */
@Composable
private fun EnlargeBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(2.dp)
            .size(26.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.OpenInFull,
            contentDescription = null,
            tint = INK_MUTED,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun DrawingNote() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        SkeletonBars()
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.pg_diagram_drawing),
            style = MaterialTheme.typography.bodySmall,
            color = INK_MUTED,
        )
    }
}

/** Three quiet bars: communicates "a figure is coming" without a spinner jitter. */
@Composable
private fun SkeletonBars() {
    val tint = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    Column(
        Modifier.fillMaxWidth(0.62f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(1f, 0.7f, 0.45f).forEach { fraction ->
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .background(tint, RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
private fun UnavailableNote(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = INK_MUTED,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = INK_MUTED,
            textAlign = TextAlign.Start,
        )
    }
}

@Composable
private fun DiagramCanvas(parsed: ParsedDiagram, modifier: Modifier) {
    Canvas(modifier = modifier) {
        KsvgDiagramRenderer.draw(parsed, drawContext.canvas.nativeCanvas)
    }
}

/**
 * Full-screen viewer: vector, pinch-zoomable, double-tap to zoom, pan when zoomed.
 * A dense figure at card size is unreadable, so this is the primary reading view.
 */
@Composable
private fun FullScreenDiagram(label: String, parsed: ParsedDiagram, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        var scale by remember { mutableStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        var frame by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
        val transformState = rememberTransformableState { zoomChange, panChange, _ ->
            val next = (scale * zoomChange).coerceIn(1f, MAX_ZOOM)
            scale = next
            // Keep the figure reachable: at 1× there is nothing to pan, and when
            // zoomed the offset may not exceed the hidden half on each axis.
            val maxX = (frame.width * (next - 1f)) / 2f
            val maxY = (frame.height * (next - 1f)) / 2f
            offset = if (next <= 1.01f) {
                Offset.Zero
            } else {
                Offset(
                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                )
            }
        }

        Surface(color = SCRIM) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val available = (maxWidth - DIALOG_PADDING * 2).coerceAtLeast(1.dp)
                val height = diagramHeight(
                    aspectRatio = parsed.aspectRatio,
                    width = available,
                    min = MIN_HEIGHT,
                    max = (maxHeight * 0.78f).coerceAtLeast(MIN_HEIGHT),
                )
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(DIALOG_PADDING),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        color = PAPER,
                        shape = CARD_SHAPE,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .widthIn(max = available)
                            .height(height)
                            .onSizeChanged { frame = it }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                            .transformable(transformState)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.01f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2.5f
                                        }
                                    },
                                )
                            },
                    ) {
                        Box(Modifier.fillMaxSize().padding(12.dp)) {
                            DiagramCanvas(parsed, Modifier.fillMaxSize())
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = label,
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    Text(
                        text = stringResource(R.string.pg_diagram_zoom_hint),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.35f), CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.pg_diagram_close),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/** Height for a loading/pending card: the final size when the viewBox is known. */
@Composable
private fun hintHeight(hint: Float?): Dp =
    if (hint == null) MIN_HEIGHT else hintSize(hint)

/** Resolves a hint through the same clamps the ready card uses. */
@Composable
private fun hintSize(hint: Float): Dp {
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val screenHeight = with(density) { window.height.toDp() }
    val screenWidth = with(density) { window.width.toDp() }
    val upper = (screenHeight * 0.52f).coerceIn(MIN_HEIGHT, MAX_HEIGHT)
    val width = screenWidth - 32.dp
    return diagramHeight(hint, width.coerceAtLeast(1.dp), MIN_HEIGHT, upper)
}

/** Card ceiling: tall figures get more room than wide ones, without taking the screen. */
@Composable
private fun chartMaxHeight(): Dp {
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val screenHeight = with(density) { window.height.toDp() }
    return (screenHeight * 0.52f).coerceIn(MIN_HEIGHT, MAX_HEIGHT)
}

/**
 * Height for a given width + aspect ratio, clamped so a very tall diagram cannot
 * take over the screen. [max] is guaranteed to be ≥ [min] by the caller.
 */
internal fun diagramHeight(aspectRatio: Float, width: Dp, min: Dp, max: Dp): Dp {
    val safe = if (aspectRatio.isFinite() && aspectRatio > 0.05f) aspectRatio else 16f / 9f
    val upper = if (max > min) max else min
    return (width / safe).coerceIn(min, upper)
}
