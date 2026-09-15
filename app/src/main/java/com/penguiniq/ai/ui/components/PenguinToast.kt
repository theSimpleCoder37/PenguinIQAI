package com.penguiniq.ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.ui.state.ToastData

/*
 * Toast / Snackbar (frontend.md §3.11; roadmap 7.6) — inverse surface, inset
 * 16, bottom 88 dp (floats above the input bar), min-h 48, r12, e2; optional
 * trailing Undo; liveRegion semantics (§13 accessibility mapping).
 *
 * 15.3: enter/exit 250 ms — opacity + translateY 8→0 (§9 "Toast show 250 ms
 * ease, Snackbar enter"). AnimatedVisibility owns the toast lifecycle, so an
 * early Undo (dismiss) also exits cleanly instead of vanishing. Auto-dismiss
 * timing (3000 ms) is still driven by RootShell's LaunchedEffect.
 */
@Composable
fun PenguinToastHost(
    toast: ToastData?,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn(tween(250)) + slideInVertically(
            animationSpec = tween(250),
            initialOffsetY = { it / 16 }, // ~8 dp at the 48 dp min-h toast height
        ),
        exit = fadeOut(tween(250)) + slideOutVertically(
            animationSpec = tween(250),
            targetOffsetY = { it / 16 },
        ),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = com.penguiniq.ai.ui.theme.E2,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 88.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 8.dp, bottom = 4.dp),
                ) {
                    Text(
                        text = toast?.text.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (toast?.undoPayload != null) {
                        TextButton(onClick = onUndo) {
                            Text(
                                text = "Undo",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.inversePrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}
