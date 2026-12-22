package com.penguiniq.ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import com.penguiniq.ai.ui.theme.E2
import com.penguiniq.ai.ui.theme.IconButtonSize
import com.penguiniq.ai.ui.theme.MotionStandardMs
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.ToastBottomOffset

/*
 * Toast host — Phase 2 styling. Still inverse-surface with optional Undo and
 * polite live-region semantics; now a 20 dp rounded panel with a leading
 * accent dot and roomier text/action spacing.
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
        var shown by remember { mutableStateOf(toast) }
        LaunchedEffect(toast) { if (toast != null) shown = toast }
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
                    shadowElevation = E2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = ToastBottomOffset)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(MaterialTheme.colorScheme.inversePrimary, CircleShape),
                        )
                        Text(
                            text = data.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp),
                        )
                        if (data.undoPayload != null) {
                            TextButton(
                                onClick = onUndo,
                                modifier = Modifier.heightIn(min = IconButtonSize),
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
