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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.ui.state.ToastData
import com.penguiniq.ai.ui.theme.IconButtonSize
import com.penguiniq.ai.ui.theme.MotionStandardMs
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.ToastBottomOffset

/*
 * Toast / Snackbar (frontend.md §3.11; roadmap 7.6) — inverse surface, inset
 * 16, bottom 88 dp (floats above the input bar), min-h 48, shared surface radius, e2; optional
 * trailing Undo; liveRegion semantics (§13 accessibility mapping).
 *
 * 15.3: enter/exit 250 ms — opacity + translateY 8→0 (§9 "Toast show 250 ms
 * ease, Snackbar enter"). AnimatedVisibility owns the toast lifecycle, so an
 * early Undo (dismiss) also exits cleanly instead of vanishing. Auto-dismiss
 * timing (3000 ms) is still driven by RootShell's LaunchedEffect.
 *
 * Fix: `shown` retains the last non-null toast so the EXIT animation renders
 * real content — reading `toast?.text` directly recomposed to an empty pill
 * the instant `toast` flipped to null. Slide offset is a fixed 8 dp (not a
 * fraction of the fillMaxSize container height, which made it ~50 dp).
 */
private const val TOAST_MS = MotionStandardMs

@Composable
fun PenguinToastHost(
    toast: ToastData?,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Retain the last non-null toast so the EXIT animation renders REAL content. Without this
        // the content recomposes to an empty pill the instant `toast` flips to null.
        var shown by remember { mutableStateOf(toast) }
        LaunchedEffect(toast) { if (toast != null) shown = toast }
        // Toast copy comes from resources like every other user-visible string.
        val undoLabel = stringResource(com.penguiniq.ai.R.string.pg_toast_undo)

        val slidePx = with(LocalDensity.current) { 8.dp.roundToPx() }

        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn(tween(TOAST_MS)) + slideInVertically(tween(TOAST_MS)) { slidePx },
            exit = fadeOut(tween(TOAST_MS)) + slideOutVertically(tween(TOAST_MS)) { slidePx },
        ) {
            shown?.let { data ->
                Surface(
                    shape = SurfaceShape,
                    color = MaterialTheme.colorScheme.inverseSurface,
                    shadowElevation = com.penguiniq.ai.ui.theme.E2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = ToastBottomOffset)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 8.dp, bottom = 4.dp),
                    ) {
                        Text(
                            text = data.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (data.undoPayload != null) {
                            TextButton(
                                onClick = onUndo,
                                modifier = Modifier.heightIn(min = IconButtonSize), // Material minimum touch target
                            ) {
                                Text(
                                    text = undoLabel,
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
}
