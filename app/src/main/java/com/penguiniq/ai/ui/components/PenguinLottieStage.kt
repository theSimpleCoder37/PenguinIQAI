package com.penguiniq.ai.ui.components

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.penguiniq.ai.R
import com.penguiniq.ai.ui.theme.LocalPenguinColors

/**
 * Decorative, looping dotLottie with no solid plate behind it.
 *
 * The artwork itself is transparent in every hero dotLottie archive. The only
 * background is a theme-aware radial halo: a faint ice-blue glow on dark,
 * and a soft grey-blue shadow-like glow on light. This keeps the navy
 * penguin readable without reintroducing the white circle/square that made
 * the old design feel pasted on.
 *
 * The glow is drawn as a true circle with `drawCircle`, never a rectangle.
 * A layer-based blur shadow was removed: its rectangular layer bounds and
 * edge-clamped blur could make a faint square behind the art, which is the
 * exact "dabba" this stage must avoid. The transparent character, the
 * circular halo and the page background now blend with no visible border.
 *
 * Missing or broken assets and reduced-motion (`ANIMATOR_DURATION_SCALE == 0`,
 * observed live) show the static penguin in the same circular glow. While a
 * newly selected asset loads, the previous composition stays on screen; the
 * hand-off is a short crossfade instead of a static flash or an abrupt cut.
 * The first load fades from the static penguin, so even a cold start is never
 * a blank box, and the glow never moves because only the inner layers swap.
 */
@Composable
fun PenguinLottieStage(
    asset: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val penguinColors = LocalPenguinColors.current
    // Observed, not sampled once: if the student turns on "Remove animations"
    // while the app is open, the next composition pick drops the Lottie and
    // the crossfade collapses to an instant swap.
    var animationsScale by remember(context) {
        mutableFloatStateOf(
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ),
        )
    }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                animationsScale = Settings.Global.getFloat(
                    resolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f,
                )
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    val reduceMotion = animationsScale == 0f
    val compositionResult = rememberLottieComposition(
        LottieCompositionSpec.Asset(asset),
    )
    // Keep the last good scene while the next asset loads. Without this,
    // rememberLottieComposition briefly reports null on every asset switch and
    // the stage would flash the static penguin or a blank frame.
    var lastComposition by remember { mutableStateOf<LottieComposition?>(null) }
    LaunchedEffect(
        compositionResult.isSuccess,
        compositionResult.isFailure,
        compositionResult.value,
    ) {
        when {
            compositionResult.isSuccess -> lastComposition = compositionResult.value
            compositionResult.isFailure -> lastComposition = null
        }
    }
    val displayedComposition = when {
        reduceMotion -> null
        compositionResult.isFailure -> null
        compositionResult.isSuccess -> compositionResult.value
        else -> lastComposition
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        // No solid colour and no rectangular layer: only a circular radial
        // halo. The middle stop stays strong until 60% of the radius, so the
        // ring is still visible on the light SnowField; the old curve fell
        // below a perceptible delta before the edge. The last stop is fully
        // transparent, so the circle has no visible edge.
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val glowRadius = this.size.minDimension / 2f
                    val glow = penguinColors.lottieGlow
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to glow,
                            0.60f to glow.copy(alpha = glow.alpha * 0.65f),
                            1f to glow.copy(alpha = 0f),
                            center = center,
                            radius = glowRadius,
                        ),
                        radius = glowRadius,
                        center = center,
                    )
                    // A quiet orbit ring gives the floating artwork a designed
                    // edge without adding a solid plate or a rectangular shadow.
                    drawCircle(
                        color = glow.copy(alpha = (glow.alpha * 2.1f).coerceAtMost(0.5f)),
                        radius = glowRadius * 0.82f,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(
                targetState = displayedComposition,
                animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
                label = "penguinHero",
            ) { composition ->
                if (composition == null || reduceMotion) {
                    Image(
                        painter = painterResource(R.drawable.penguin_nobg),
                        contentDescription = null, // decorative: surrounding copy carries the message
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(0.72f),
                    )
                } else {
                    LottieLoop(composition)
                }
            }
        }
    }
}

/** One looping composition; kept separate so Crossfade can animate two safely. */
@Composable
private fun LottieLoop(composition: LottieComposition) {
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever,
    )
    LottieAnimation(
        composition = composition,
        progress = { progress },
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Fit,
        alignment = Alignment.Center,
    )
}
