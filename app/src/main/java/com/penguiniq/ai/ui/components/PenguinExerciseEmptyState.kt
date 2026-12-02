package com.penguiniq.ai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.ui.theme.CaveatTitle
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S4
import com.penguiniq.ai.ui.theme.S5
import com.penguiniq.ai.ui.theme.exerciseHeroSizeDp

/** dotLottie archives inside `src/main/assets`; Lottie 6 supports the format. */
private const val ExerciseNoSubjectLottieAsset = "exercise-no-subject.lottie"
private const val ExerciseSubjectSelectedLottieAsset = "exercise-subject-selected.lottie"

/**
 * Empty Exercise hero, with the artwork chosen by the current subject state.
 *
 * One call site covers no subject, chapter-missing and ready-to-generate. The
 * stage therefore survives a subject or chapter change: selecting a subject
 * crossfades from the clipboard scene to the library scene, while picking a
 * chapter only swaps the copy and leaves the same library animation running.
 * That avoids a remount, a static fallback frame or an animation restart.
 *
 * The artwork sits directly on the page background: the same transparent
 * Lottie plus circular theme glow as the Chat heroes (`PenguinLottieStage`),
 * the same 72 % width rule and the same 24 dp copy gap. Exercise already has
 * a scrolling body, so this variant deliberately does not use the Chat hero's
 * `weight` layout: it takes the measured body height from the caller and caps
 * the stage against it. A small phone, large font scale, split-screen or
 * landscape therefore either shrinks the art or scrolls the body — it never
 * overlaps the caption or the Generate button. When the body has spare room,
 * the group is centred in it like the Chat hero instead of sticking to the top.
 *
 * The animation is decorative. The caption and body carry the message, and
 * [PenguinLottieStage] clears its own semantics.
 */
@Composable
fun ExerciseEmptyState(
    subjectSelected: Boolean,
    caption: String,
    text: String,
    availableHeightDp: Float,
    modifier: Modifier = Modifier,
) {
    ExerciseHeroEmptyState(
        asset = if (subjectSelected) {
            ExerciseSubjectSelectedLottieAsset
        } else {
            ExerciseNoSubjectLottieAsset
        },
        caption = caption,
        text = text,
        availableHeightDp = availableHeightDp,
        modifier = modifier,
    )
}

/** Shared measured shell for the Exercise empty-state heroes. */
@Composable
private fun ExerciseHeroEmptyState(
    asset: String,
    caption: String,
    text: String,
    availableHeightDp: Float,
    modifier: Modifier = Modifier,
) {
    val minHeight = if (availableHeightDp.isFinite() && availableHeightDp > 0f) {
        availableHeightDp.dp
    } else {
        0.dp
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val stageSize = exerciseHeroSizeDp(
                availableWidthDp = maxWidth.value,
                bodyHeightDp = availableHeightDp,
            ).dp
            if (stageSize > 0.dp) {
                PenguinLottieStage(
                    asset = asset,
                    size = stageSize,
                )
            }
        }
        Text(
            text = caption,
            style = CaveatTitle,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = S5, bottom = S2),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(horizontal = S4),
        )
    }
}