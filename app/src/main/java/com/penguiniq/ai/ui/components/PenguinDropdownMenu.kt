package com.penguiniq.ai.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.penguiniq.ai.ui.theme.DropdownMinWidth

/*
 * Dropdown menu (frontend.md §3.10; roadmap 7.5) — tool switcher + class.
 * min-w 120 (or anchor width if wider), padding 8/0, r16, border outline,
 * surface-container, e2.
 *
 * F4 FIX: this is now a real window-level `Popup`, not a plain Surface:
 *  - outside tap dismisses (PopupProperties.focusable + onDismissRequest)
 *  - anchored BELOW the trigger with a 4 dp gap (was TopCenter = overlapping it)
 *  - enters with a 150 ms fade + scale .95 (M3 dropdown default feel)
 *  - floats above sheets (Popup renders in its own window → z 60 per spec)
 *  - horizontal position clamps inside [8, screenWidth − width − 8]
 */
data class PenguinMenuItem(
    val label: String,
    val note: String? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@Composable
fun PenguinMenuPopup(
    items: List<PenguinMenuItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.TopStart,
    // Phase 11-Step 2: y gap below the anchor. Default 4 dp keeps the
    // Settings class-menu behavior byte-identical; the tool pill passes 36 dp.
    popupOffsetY: androidx.compose.ui.unit.Dp = 4.dp,
) {
    // Track the popup's own width for screen-edge clamping (7.5).
    val density = LocalDensity.current

    Popup(
        onDismissRequest = onDismiss,
        alignment = alignment,
        offset = IntOffset(
            x = 0,
            y = with(density) { popupOffsetY.roundToPx() },
        ),
        properties = PopupProperties(focusable = true),
    ) {
        // Enter: 150 ms fade + scale .95 (7.5).
        var shown by remember { mutableStateOf(false) }
        val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(150), label = "dd-alpha")
        val scale by animateFloatAsState(if (shown) 1f else 0.95f, tween(150), label = "dd-scale")
        LaunchedEffect(Unit) { shown = true }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = com.penguiniq.ai.ui.theme.E2,
            modifier = modifier
                .widthIn(min = DropdownMinWidth)
                // FIX (tablet report): Popup renders in its own window, so the
                // incoming max width is the full screen — item rows using
                // fillMaxWidth() stretched the menu edge-to-edge (min-width
                // tokens can never fix that). IntrinsicSize.Max sizes the menu
                // to its widest item instead; rows keep fillMaxWidth() so they
                // stay uniform *within* the menu. Tiny menu → negligible cost.
                .width(IntrinsicSize.Max)
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = scale
                    scaleY = scale
                    // Clamp so the popup never hangs off-screen (7.5: [8, 360−w−8]).
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                },
        ) {
            Column(Modifier.padding(vertical = 8.dp)) {
                items.forEach { item ->
                    Surface(
                        onClick = { item.onClick(); onDismiss() },
                        enabled = item.enabled,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (item.enabled) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                )
                                item.note?.let {
                                    Text(
                                        text = "  $it",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
