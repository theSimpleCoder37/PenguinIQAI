package com.penguiniq.ai.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/*
 * Phase 2 acceptance demo (ROADMAP Phase 2 "Done jab"):
 * "ek demo composable dono themes me exact hexes/type dikhaaye".
 *
 * Temporary gallery — not a product screen. It renders the raw palette, role
 * tokens, typography slots, shapes and spacing so both themes can be verified
 * side by side in previews. It will be removed when real screens arrive.
 */
@Composable
fun TokenGallery(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val penguin = LocalPenguinColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(cs.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = S4, vertical = S5),
        verticalArrangement = Arrangement.spacedBy(S3),
    ) {
        Text(
            text = "Design Tokens",
            style = MaterialTheme.typography.titleLarge,
            color = cs.onSurface,
        )
        Text(
            text = "PenguinIQ AI · Phase 2 demo",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
        )

        SectionTitle("Colors — role tokens")
        TokenSwatch("primary", cs.primary)
        TokenSwatch("secondary", cs.secondary)
        TokenSwatch("tertiary", cs.tertiary)
        TokenSwatch("background / surface", cs.surface)
        TokenSwatch("surfaceContainer", cs.surfaceContainer)
        TokenSwatch("surfaceVariant", cs.surfaceVariant)
        TokenSwatch("userBubble (custom slot)", penguin.userBubble)
        TokenSwatch("onSurface", cs.onSurface)
        TokenSwatch("onSurfaceVariant", cs.onSurfaceVariant)
        TokenSwatch("outline / outlineVariant", cs.outline)
        TokenSwatch("inverseSurface", cs.inverseSurface)
        TokenSwatch("inversePrimary", cs.inversePrimary)
        TokenSwatch("scrim", cs.scrim)

        SectionTitle("Typography — §2.3 slots")
        TypeSample("titleLarge · 700 · 19/26", MaterialTheme.typography.titleLarge, cs.onSurface)
        TypeSample("titleMedium · 700 · 16/24", MaterialTheme.typography.titleMedium, cs.onSurface)
        TypeSample("bodyLarge · t-ai-body · 400 · 16/26", MaterialTheme.typography.bodyLarge, cs.onSurface)
        TypeSample("bodyLarge medium · t-body-large · 500 · 16/24", BodyLargeMedium, cs.onSurface)
        TypeSample("bodyMedium · 400 · 14/21", MaterialTheme.typography.bodyMedium, cs.onSurface)
        TypeSample("labelLarge · 700 · 14/20", MaterialTheme.typography.labelLarge, cs.primary)
        TypeSample("labelSmall · 600 · 12/16", MaterialTheme.typography.labelSmall, cs.onSurfaceVariant)
        TypeSample("caveatTitle · t-hand · waiting words", CaveatTitle, cs.primary)

        SectionTitle("Shapes — §2.4")
        Row(horizontalArrangement = Arrangement.spacedBy(S3)) {
            ShapeSample("mark 8", RoundedCornerShape(R_SM))
            ShapeSample("surface 16", SurfaceShape)
            ShapeSample("selector 12", SelectorChipShape)
            ShapeSample("bubble 16", BubbleShape)
            ShapeSample("sheet 16", SheetTopShape)
            ShapeSample("pill full", PillShape)
        }

        SectionTitle("Spacing — S1..S6")
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(S2)) {
            listOf("S1" to S1, "S2" to S2, "S3" to S3, "S4" to S4, "S5" to S5, "S6" to S6).forEach { (label, size) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(width = size, height = S6)
                            .background(cs.primary, RoundedCornerShape(2.dp)),
                    )
                    Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(S2))
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}


@Composable
private fun TokenSwatch(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(color, RoundedCornerShape(R_SM))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(R_SM)),
        )
        Spacer(Modifier.width(S3))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun TypeSample(label: String, style: TextStyle, color: Color) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = "PenguinIQ AI — curious minds, clear answers", style = style, color = color)
    }
}

@Composable
private fun ShapeSample(label: String, shape: androidx.compose.ui.graphics.Shape) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 28.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, shape),
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(name = "Tokens — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun TokenGalleryDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        TokenGallery()
    }
}

@Preview(name = "Tokens — Light (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun TokenGalleryLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        TokenGallery()
    }
}
