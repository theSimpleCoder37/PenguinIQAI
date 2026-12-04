package com.penguiniq.ai

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.penguiniq.ai.ui.theme.AuroraDeep
import com.penguiniq.ai.ui.theme.AuroraViolet
import com.penguiniq.ai.ui.theme.BeakDeep
import com.penguiniq.ai.ui.theme.BeakOrange
import com.penguiniq.ai.ui.theme.BellyWhite
import com.penguiniq.ai.ui.theme.BubbleShape
import com.penguiniq.ai.ui.theme.CaveatFamily
import com.penguiniq.ai.ui.theme.CaveatTitle
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.E2
import com.penguiniq.ai.ui.theme.FeatherDark
import com.penguiniq.ai.ui.theme.FeatherMid
import com.penguiniq.ai.ui.theme.GlacierDeep
import com.penguiniq.ai.ui.theme.GlacierIce
import com.penguiniq.ai.ui.theme.IceFloe
import com.penguiniq.ai.ui.theme.IceMist
import com.penguiniq.ai.ui.theme.MistGrey
import com.penguiniq.ai.ui.theme.PenguinBack
import com.penguiniq.ai.ui.theme.PenguinShapes
import com.penguiniq.ai.ui.theme.PolarNight
import com.penguiniq.ai.ui.theme.R_FULL
import com.penguiniq.ai.ui.theme.ReaderMaxWidthDp
import com.penguiniq.ai.ui.theme.ReplyModeChipHeight
import com.penguiniq.ai.ui.theme.ToolPillTouchHeight
import com.penguiniq.ai.ui.theme.SelectorChipHeight
import com.penguiniq.ai.ui.theme.SelectorChipShape
import com.penguiniq.ai.ui.theme.SelectorChipTouchMinHeight
import com.penguiniq.ai.ui.theme.R_LG
import com.penguiniq.ai.ui.theme.R_MD
import com.penguiniq.ai.ui.theme.R_SM
import com.penguiniq.ai.ui.theme.R_XL
import com.penguiniq.ai.ui.theme.S1
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.S4
import com.penguiniq.ai.ui.theme.S5
import com.penguiniq.ai.ui.theme.S6
import com.penguiniq.ai.ui.theme.ScrimDark
import com.penguiniq.ai.ui.theme.ScrimLight
import com.penguiniq.ai.ui.theme.FlipperSlate
import com.penguiniq.ai.ui.theme.SheetTopShape
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.SnowField
import com.penguiniq.ai.ui.theme.StoneGrey
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.Typography
import com.penguiniq.ai.ui.theme.BodyLargeMedium
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Phase 2 verification: exact token values from frontend.md §2.1–§2.4.
 * If any hex/size/weight drifts from the spec, these tests fail at build time.
 */
class PenguinTokenTest {

    // ---- §2.1 raw palette (exact hexes) ----

    @Test
    fun rawPalette_matchesExactHexes() {
        assertEquals(Color(0xFF131B22), PenguinBack)
        assertEquals(Color(0xFFF4F8FB), BellyWhite)
        assertEquals(Color(0xFF80D3E6), GlacierIce)
        assertEquals(Color(0xFF0B7895), GlacierDeep)
        assertEquals(Color(0xFFF7A44F), BeakOrange)
        assertEquals(Color(0xFFB85C00), BeakDeep)
        assertEquals(Color(0xFFBCA6FF), AuroraViolet)
        assertEquals(Color(0xFF6651D8), AuroraDeep)
        assertEquals(Color(0xFF0C121A), PolarNight)
        assertEquals(Color(0xFF131B26), FeatherDark)
        assertEquals(Color(0xFF1B2634), FeatherMid)
        assertEquals(Color(0xFF263345), FlipperSlate)
        assertEquals(Color(0xFFEFF5F9), SnowField)
        assertEquals(Color(0xFFDFEAF2), IceMist)
        assertEquals(Color(0xFFC9E1F0), IceFloe)
        assertEquals(Color(0xFF97A7B8), MistGrey)
        assertEquals(Color(0xFF4F6579), StoneGrey)
    }

    @Test
    fun scrimColors_matchRgbaConversion() {
        // rgba(4,8,14,.60) → 0x99 alpha ≈ 153/255
        assertEquals(Color(0x9904080E), ScrimDark)
        // rgba(19,27,34,.42) → 0x6B alpha ≈ 107/255
        assertEquals(Color(0x6B131B22), ScrimLight)
    }

    // ---- §2.2 role slots (dark + light schemes) ----

    @Test
    fun darkScheme_roleTokensMatchSpec() {
        val dark = com.penguiniq.ai.ui.theme.PenguinDarkColors
        assertEquals(Color(0xFF80D3E6), dark.primary)      // glacier-ice
        assertEquals(Color(0xFF05333E), dark.onPrimary)
        assertEquals(Color(0xFFF7A44F), dark.secondary)    // beak-orange
        assertEquals(Color(0xFF3E2100), dark.onSecondary)
        assertEquals(Color(0xFFBCA6FF), dark.tertiary)     // aurora-violet
        assertEquals(Color(0xFF1F1750), dark.onTertiary)
        assertEquals(Color(0xFF0C121A), dark.background)   // polar-night
        assertEquals(Color(0xFFF4F8FB), dark.onSurface)    // belly-white
        assertEquals(Color(0xFF131B26), dark.surfaceContainer) // feather-dark
        assertEquals(Color(0xFF1B2634), dark.surfaceVariant)   // feather-mid
        assertEquals(Color(0xFF263345), dark.surfaceContainerHighest) // flipper-slate = user bubble
        assertEquals(Color(0xFF97A7B8), dark.onSurfaceVariant) // mist-grey
        assertEquals(Color(0xFF5C7187), dark.outline)
        assertEquals(Color(0xFFEFF5F9), dark.inverseSurface)   // toast bg
        assertEquals(Color(0xFF131B22), dark.inverseOnSurface) // toast text
        assertEquals(Color(0xFF0B7895), dark.inversePrimary)   // toast Undo
        assertEquals(ScrimDark, dark.scrim)
    }

    @Test
    fun lightScheme_roleTokensMatchSpec() {
        val light = com.penguiniq.ai.ui.theme.PenguinLightColors
        assertEquals(Color(0xFF0B7895), light.primary)     // glacier-deep
        assertEquals(Color.White, light.onPrimary)
        assertEquals(Color(0xFFB85C00), light.secondary)   // beak-deep
        assertEquals(Color.White, light.onSecondary)
        assertEquals(Color(0xFF6651D8), light.tertiary)    // aurora-deep
        assertEquals(Color.White, light.onTertiary)
        assertEquals(Color(0xFFEFF5F9), light.background)  // snow-field
        assertEquals(Color(0xFF131B22), light.onSurface)   // penguin-back
        assertEquals(Color.White, light.surfaceContainer)  // §12: pure #FFFFFF
        assertEquals(Color(0xFFDFEAF2), light.surfaceVariant)  // ice-mist
        assertEquals(Color(0xFFC9E1F0), light.surfaceContainerHighest) // ice-floe = user bubble
        assertEquals(Color(0xFF4F6579), light.onSurfaceVariant) // stone-grey
        assertEquals(Color(0xFF6B8496), light.outline)
        assertEquals(Color(0xFF0C121A), light.inverseSurface)
        assertEquals(Color(0xFFF4F8FB), light.inverseOnSurface)
        assertEquals(Color(0xFF80D3E6), light.inversePrimary)
        assertEquals(ScrimLight, light.scrim)
    }

    // ---- §2.4 spacing / radii / elevation ----

    @Test
    fun spacingTokens_areMultiplesOf4() {
        assertEquals(4.dp, S1)
        assertEquals(8.dp, S2)
        assertEquals(12.dp, S3)
        assertEquals(16.dp, S4)
        assertEquals(24.dp, S5)
        assertEquals(32.dp, S6)
    }

    @Test
    fun radiusTokens_matchSpec() {
        assertEquals(8.dp, R_SM)
        assertEquals(12.dp, R_MD)
        assertEquals(16.dp, R_LG)
        assertEquals(24.dp, R_XL)
        assertEquals(999.dp, R_FULL)
    }

    @Test
    fun phase18_12_selectorGeometryTokens_areStable() {
        assertEquals(32.dp, SelectorChipHeight)
        assertEquals(48.dp, SelectorChipTouchMinHeight)
        assertEquals(28.dp, ReplyModeChipHeight)
        assertEquals(1000.dp, ReaderMaxWidthDp)
        assertEquals(12f, topLeftRadiusPx(SelectorChipShape))
    }

    @Test
    fun f07_toolPill_touchTarget_meetsMaterialMinimum() {
        // Visible pill remains 40 dp; the clickable wrapper is 48 dp.
        assertEquals(48.dp, ToolPillTouchHeight)
        assertTrue(ToolPillTouchHeight >= 48.dp)
    }

    @Test
    fun elevationTokens_matchSpec() {
        assertEquals(0.dp, com.penguiniq.ai.ui.theme.E0)
        assertEquals(1.dp, E1)
        assertEquals(4.dp, E2)
    }

    // ---- §2.4 shapes (Phase 18.12: two visible roles, surface 16 + pill full) ----

    /**
     * Measures a shape's top-start corner radius in px at density = 1 (i.e. 1 dp = 1 px),
     * matching the project's fixed 360×800 "1 px = 1 dp" rule.
     *
     * Uses CornerSize.toPx (pure math) instead of createOutline, which would need
     * android.graphics — not available in local unit tests ("not mocked" JVM limitation).
     */
    private fun topLeftRadiusPx(shape: Shape): Float =
        (shape as RoundedCornerShape).topStart.toPx(Size(100f, 100f), Density(1f))

    private fun bottomLeftRadiusPx(shape: Shape): Float =
        (shape as RoundedCornerShape).bottomStart.toPx(Size(100f, 100f), Density(1f))

    @Test
    fun phase18_12_shapeSlots_allUseTheSurfaceRole() {
        assertEquals(16f, topLeftRadiusPx(PenguinShapes.extraSmall))
        assertEquals(16f, topLeftRadiusPx(PenguinShapes.small))
        assertEquals(16f, topLeftRadiusPx(PenguinShapes.medium))
        assertEquals(16f, topLeftRadiusPx(PenguinShapes.large))
        assertEquals(16f, topLeftRadiusPx(PenguinShapes.extraLarge))
    }

    @Test
    fun phase18_12_bubbleAndSheetShapes_useSurfaceRole() {
        assertEquals(16f, topLeftRadiusPx(SurfaceShape))
        assertEquals(16f, topLeftRadiusPx(BubbleShape))
        assertEquals(16f, topLeftRadiusPx(SheetTopShape))
        assertEquals(0f, bottomLeftRadiusPx(SheetTopShape)) // top corners only
    }

    // ---- §2.3 typography slots ----

    @Test
    fun typographySlots_matchSpecSizesWeightsLineHeights() {
        Typography.headlineSmall.let {
            assertEquals(24.sp, it.fontSize)
            assertEquals(32.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, it.fontWeight)
        }
        Typography.titleLarge.let {
            assertEquals(19.sp, it.fontSize)
            assertEquals(26.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, it.fontWeight)
        }
        Typography.titleMedium.let {
            assertEquals(16.sp, it.fontSize)
            assertEquals(24.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, it.fontWeight)
        }
        Typography.bodyLarge.let { // --t-ai-body
            assertEquals(16.sp, it.fontSize)
            assertEquals(26.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Normal, it.fontWeight)
        }
        Typography.bodyMedium.let {
            assertEquals(14.sp, it.fontSize)
            assertEquals(21.sp, it.lineHeight)
        }
        Typography.labelLarge.let {
            assertEquals(14.sp, it.fontSize)
            assertEquals(20.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, it.fontWeight)
        }
        Typography.labelSmall.let {
            assertEquals(12.sp, it.fontSize)
            assertEquals(16.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.SemiBold, it.fontWeight)
        }
    }

    @Test
    fun userBodyVariant_isMediumWeight() {
        assertEquals(16.sp, BodyLargeMedium.fontSize)
        assertEquals(24.sp, BodyLargeMedium.lineHeight)
        assertEquals(androidx.compose.ui.text.font.FontWeight.Medium, BodyLargeMedium.fontWeight)
    }

    @Test
    fun caveatTitle_isCaveat600_22over28() {
        assertEquals(CaveatFamily, CaveatTitle.fontFamily)
        assertEquals(androidx.compose.ui.text.font.FontWeight.SemiBold, CaveatTitle.fontWeight)
        assertEquals(22.sp, CaveatTitle.fontSize)
        assertEquals(28.sp, CaveatTitle.lineHeight)
    }

    // ---- ThemePref ----

    @Test
    fun themePref_hasExactlyThreeValues() {
        assertEquals(
            listOf("LIGHT", "DARK", "SYSTEM"),
            ThemePref.entries.map { it.name },
        )
    }
}
