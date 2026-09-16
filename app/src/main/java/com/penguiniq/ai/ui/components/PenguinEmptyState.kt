package com.penguiniq.ai.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.ui.theme.CaveatTitle
import com.penguiniq.ai.ui.theme.LocalPenguinColors
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.S4
import com.penguiniq.ai.ui.theme.ThemePref

@Composable
fun EmptyState(
    caption: String?,
    text: String,
    modifier: Modifier = Modifier,
    penguinSize: Dp = 88.dp,
    compact: Boolean = false,
) {
    val mascotPlate = LocalPenguinColors.current.mascotPlate

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = mascotPlate,
            modifier = Modifier.size(penguinSize + 32.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                Image(
                    painter = painterResource(R.drawable.penguin_nobg),
                    contentDescription = "PenguinIQ AI mascot",
                    modifier = Modifier.size(penguinSize),
                )
            }
        }

        if (caption != null) {
            Text(
                text = caption,
                style = CaveatTitle,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = S3, bottom = S2),
            )
        }

        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = S4),
        )
    }
}

@Preview(name = "EmptyState — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun EmptyStateDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            EmptyState(caption = "Let's begin!", text = "Pick a subject above, then ask your question.")
        }
    }
}

@Preview(name = "EmptyState — Light (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun EmptyStateLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            EmptyState(caption = "Let's begin!", text = "Pick a subject above, then ask your question.")
        }
    }
}

@Preview(name = "EmptyState compact — Dark", showBackground = true, widthDp = 360, heightDp = 400)
@Composable
private fun EmptyStateCompactDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            EmptyState(
                caption = "Hmm…",
                text = "No matches for “zzz”",
                penguinSize = 56.dp,
                compact = true,
            )
        }
    }
}

@Preview(name = "EmptyState compact — Light", showBackground = true, widthDp = 360, heightDp = 400)
@Composable
private fun EmptyStateCompactLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            EmptyState(
                caption = "Hmm…",
                text = "No matches for “zzz”",
                penguinSize = 56.dp,
                compact = true,
            )
        }
    }
}
