package com.penguiniq.ai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.penguiniq.ai.ui.theme.chatHeroSizeDp

/** Asset paths inside `src/main/assets`; dotLottie archives are supported by Lottie 6. */
private const val ChatNoSubjectLottieAsset = "chat-answer-no-subject.lottie"
private const val ChatSubjectLottieAsset = "chat-answer-subject-selected.lottie"

/**
 * Empty Chat/Answer hero, with the artwork chosen by the current subject state.
 *
 * Keeping one call site for both states means selecting or clearing a subject
 * swaps the Lottie inside the same [PenguinLottieStage] instead of disposing
 * the whole hero. The stage retains the last loaded composition while the new
 * one loads, so the screen cannot fall back to a static frame or restart from
 * zero during that switch.
 *
 * The artwork sits directly on the page background: no white/plate container,
 * only the transparent Lottie plus its circular theme glow. The shared shell
 * sizes it from the real column (72% width, ~200–360 dp) and from the height
 * left after the copy is measured, so a small phone, split-screen, landscape
 * or a large font scale shrinks the art instead of pushing it over the caption
 * or composer. A 24 dp gap keeps the hero and copy from touching.
 *
 * Each dotLottie is repacked with only `manifest.json` + `a/animation.json`.
 * Lottie 6.6 parses every non-manifest JSON and keeps the last one, so a
 * LottieFiles state machine would otherwise replace the scene with an empty
 * composition. `LottieAssetTest` guards that shape for every hero asset.
 */
@Composable
fun ChatEmptyState(
    subjectSelected: Boolean,
    caption: String,
    text: String,
    modifier: Modifier = Modifier,
) {
    ChatHeroEmptyState(
        asset = if (subjectSelected) ChatSubjectLottieAsset else ChatNoSubjectLottieAsset,
        caption = caption,
        text = text,
        modifier = modifier,
    )
}

/**
 * Shared layout for both Chat hero states. Keeping the shell in one place
 * prevents the selected-subject state from drifting in size, gap or glow.
 */
@Composable
private fun ChatHeroEmptyState(
    asset: String,
    caption: String,
    text: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            // The weight measures the copy first, then gives the hero only the
            // real height left over. 72% of the column keeps phones compact;
            // the cap grows to 360 dp on a wide tablet column. Gaps below are
            // outside this box, so the text can never be covered.
            val stageSize = chatHeroSizeDp(
                availableWidthDp = maxWidth.value,
                availableHeightDp = maxHeight.value,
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
