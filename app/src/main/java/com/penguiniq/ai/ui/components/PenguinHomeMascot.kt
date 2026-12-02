package com.penguiniq.ai.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/** Asset path inside `src/main/assets`; dotLottie archives are supported by Lottie 6. */
private const val HomeLottieAsset = "home.lottie"

/**
 * The first-run Home hero: a looping dotLottie illustration of the penguin
 * trying a brass key against a keyhole above a stack of books.
 *
 * The animation is decorative; the heading and supporting copy carry the
 * message, so the whole stage clears its semantics. It sits directly on the
 * app background with only the shared theme-aware glow and drop shadow, so
 * there is no white plate behind the artwork.
 */
@Composable
fun PenguinHomeMascot(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    PenguinLottieStage(
        asset = HomeLottieAsset,
        size = size,
        modifier = modifier,
    )
}
