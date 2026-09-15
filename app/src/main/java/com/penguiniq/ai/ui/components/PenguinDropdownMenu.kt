package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.ui.theme.DropdownMinWidth

/*
 * Dropdown menu (frontend.md §3.10; roadmap 7.5) — tool switcher + class.
 * min-w 168 (or anchor width if wider), padding 8/0, r16, border outline,
 * surface-container, e2. Anchored below the trigger; outside tap dismisses
 * (caller wraps in a full-screen transparent catcher when needed).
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
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = com.penguiniq.ai.ui.theme.E2,
        modifier = modifier.widthIn(min = DropdownMinWidth),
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
