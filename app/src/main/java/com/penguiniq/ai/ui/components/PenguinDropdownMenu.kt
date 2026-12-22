package com.penguiniq.ai.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.penguiniq.ai.ui.theme.DropdownMinWidth
import com.penguiniq.ai.ui.theme.E2
import com.penguiniq.ai.ui.theme.SmallCardShape

/*
 * Dropdown menu — Phase 2.
 *
 * A raised 16 dp panel with inset rounded rows. Notes (for example "Coming
 * soon") now sit on their own line instead of being appended with spaces, so
 * disabled choices stay readable and cannot be mistaken for part of the label.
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
    alignment: androidx.compose.ui.Alignment = androidx.compose.ui.Alignment.TopStart,
    popupOffsetY: androidx.compose.ui.unit.Dp = 8.dp,
) {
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
        var shown by remember { mutableStateOf(false) }
        val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(160), label = "dd-alpha")
        val scale by animateFloatAsState(if (shown) 1f else 0.96f, tween(160), label = "dd-scale")
        LaunchedEffect(Unit) { shown = true }

        Surface(
            shape = SmallCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = E2,
            modifier = modifier
                .widthIn(min = DropdownMinWidth)
                .width(IntrinsicSize.Max)
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                },
        ) {
            Column(Modifier.padding(6.dp)) {
                items.forEach { item ->
                    Surface(
                        onClick = { item.onClick(); onDismiss() },
                        enabled = item.enabled,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Row {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (item.enabled) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            item.note?.let {
                                Text(
                                    text = it,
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
