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
 * Phase 2 "Ink & Ice" verification: exact palette, role, shape, spacing and
 * typography values. If a token drifts from the design system, these tests
 * fail at build time.
 */
class PenguinTokenTest {

    // ---- §2.1 raw palette (exact hexes) ----

    @Test
    fun rawPalette_matchesExactHexes() {
        assertEquals(Color(0xFF0D1822), PenguinBack)
        assertEquals(Color(0xFFF3F7FB), BellyWhite)
        assertEquals(Color(0xFF8AD9EC), GlacierIce)
        assertEquals(Color(0xFF076C86), GlacierDeep)
        assertEquals(Color(0xFFFFB86B), BeakOrange)
        assertEquals(Color(0xFFA85500), BeakDeep)
        assertEquals(Color(0xFFC0ADFF), AuroraViolet)
        assertEquals(Color(0xFF5946C9), AuroraDeep)
        assertEquals(Color(0xFF080D14), PolarNight)
        assertEquals(Color(0xFF101923), FeatherDark)
        assertEquals(Color(0xFF1A2635), FeatherMid)
        assertEquals(Color(0xFF1D3040), FlipperSlate)
        assertEquals(Color(0xFFF4F7FA), SnowField)
        assertEquals(Color(0xFFE7EFF5), IceMist)
        assertEquals(Color(0xFFD6EAF3), IceFloe)
        assertEquals(Color(0xFFA2B2C4), MistGrey)
        assertEquals(Color(0xFF4C6073), StoneGrey)
    }

    @Test
    fun scrimColors_matchRgbaConversion() {
        // rgba(8,13,20,.70) → 0xB3 alpha ≈ 179/255
        assertEquals(Color(0xB3080D14), ScrimDark)
        // rgba(16,24,34,.45) → 0x73 alpha ≈ 115/255
        assertEquals(Color(0x73101822), ScrimLight)
    }

    // ---- §2.2 role slots (dark + light schemes) ----

    @Test
    fun darkScheme_roleTokensMatchSpec() {
        val dark = com.penguiniq.ai.ui.theme.PenguinDarkColors
        assertEquals(Color(0xFF8AD9EC), dark.primary)      // glacier-ice
        assertEquals(Color(0xFF042E3A), dark.onPrimary)
        assertEquals(Color(0xFF0E3D4C), dark.primaryContainer)
        assertEquals(Color(0xFFC8F2FB), dark.onPrimaryContainer)
        assertEquals(Color(0xFFFFB86B), dark.secondary)    // beak-orange
        assertEquals(Color(0xFF402300), dark.onSecondary)
        assertEquals(Color(0xFFC0ADFF), dark.tertiary)     // aurora-violet
        assertEquals(Color(0xFF241A55), dark.onTertiary)
        assertEquals(Color(0xFF2E2752), dark.tertiaryContainer)
        assertEquals(Color(0xFFE4DCFF), dark.onTertiaryContainer)
        assertEquals(Color(0xFF080D14), dark.background)   // polar-night
        assertEquals(Color(0xFFF3F7FB), dark.onSurface)    // belly-white
        assertEquals(Color(0xFF101923), dark.surfaceContainer) // feather-dark
        assertEquals(Color(0xFF1A2635), dark.surfaceVariant)   // feather-mid
        assertEquals(Color(0xFF1D3040), dark.surfaceContainerHighest) // flipper-slate = user bubble
        assertEquals(Color(0xFF0D151E), dark.surfaceContainerLow)
        assertEquals(Color(0xFF16212E), dark.surfaceContainerHigh)
        assertEquals(Color(0xFFA2B2C4), dark.onSurfaceVariant) // mist-grey
        assertEquals(Color(0xFF6F879C), dark.outline)
        assertEquals(Color(0xFF243548), dark.outlineVariant)
        assertEquals(Color(0xFFF3F7FB), dark.inverseSurface)   // toast bg
        assertEquals(Color(0xFF0C141D), dark.inverseOnSurface) // toast text
        assertEquals(Color(0xFF8AD9EC), dark.inversePrimary)   // toast Undo
        assertEquals(ScrimDark, dark.scrim)
    }

    @Test
    fun lightScheme_roleTokensMatchSpec() {
        val light = com.penguiniq.ai.ui.theme.PenguinLightColors
        assertEquals(Color(0xFF076C86), light.primary)     // glacier-deep
        assertEquals(Color.White, light.onPrimary)
        assertEquals(Color(0xFFD5EFF7), light.primaryContainer)
        assertEquals(Color(0xFF06313C), light.onPrimaryContainer)
        assertEquals(Color(0xFFA85500), light.secondary)   // beak-deep
        assertEquals(Color.White, light.onSecondary)
        assertEquals(Color(0xFF5946C9), light.tertiary)    // aurora-deep
        assertEquals(Color.White, light.onTertiary)
        assertEquals(Color(0xFFE8E2FF), light.tertiaryContainer)
        assertEquals(Color(0xFF21164F), light.onTertiaryContainer)
        assertEquals(Color(0xFFF4F7FA), light.background)  // snow-field
        assertEquals(Color(0xFF0D1822), light.onSurface)   // penguin-back
        assertEquals(Color.White, light.surfaceContainer)
        assertEquals(Color(0xFFE7EFF5), light.surfaceVariant)  // ice-mist
        assertEquals(Color(0xFFD6EAF3), light.surfaceContainerHighest) // ice-floe = user bubble
        assertEquals(Color(0xFFFAFCFD), light.surfaceContainerLow)
        assertEquals(Color(0xFFEDF3F7), light.surfaceContainerHigh)
        assertEquals(Color(0xFF4C6073), light.onSurfaceVariant) // stone-grey
        assertEquals(Color(0xFF647F94), light.outline)
        assertEquals(Color(0xFFCBD9E4), light.outlineVariant)
        assertEquals(Color(0xFF0C141D), light.inverseSurface)
        assertEquals(Color(0xFFF3F7FB), light.inverseOnSurface)
        assertEquals(Color(0xFF8AD9EC), light.inversePrimary)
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
        assertEquals(20.dp, com.penguiniq.ai.ui.theme.ScreenPadding)
        assertEquals(12.dp, com.penguiniq.ai.ui.theme.CardGap)
        assertEquals(52.dp, com.penguiniq.ai.ui.theme.ButtonHeight)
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
    fun phase2_shapeSlots_followTheFiveLevelFamily() {
        assertEquals(8f, topLeftRadiusPx(PenguinShapes.extraSmall))
        assertEquals(12f, topLeftRadiusPx(PenguinShapes.small))
        assertEquals(16f, topLeftRadiusPx(PenguinShapes.medium))
        assertEquals(20f, topLeftRadiusPx(PenguinShapes.large))
        assertEquals(28f, topLeftRadiusPx(PenguinShapes.extraLarge))
    }

    @Test
    fun phase2_bubbleAndSheetShapes_haveDistinctRoles() {
        assertEquals(20f, topLeftRadiusPx(SurfaceShape))
        assertEquals(20f, topLeftRadiusPx(BubbleShape))
        assertEquals(6f, (BubbleShape as RoundedCornerShape).bottomEnd.toPx(Size(100f, 100f), Density(1f)))
        assertEquals(28f, topLeftRadiusPx(SheetTopShape))
        assertEquals(0f, bottomLeftRadiusPx(SheetTopShape)) // top corners only
        assertEquals(16f, topLeftRadiusPx(com.penguiniq.ai.ui.theme.ButtonShape))
        assertEquals(24f, topLeftRadiusPx(com.penguiniq.ai.ui.theme.DialogShape))
        assertEquals(16f, topLeftRadiusPx(com.penguiniq.ai.ui.theme.SmallCardShape))
        assertEquals(12f, topLeftRadiusPx(SelectorChipShape))
    }

    // ---- §2.3 typography slots ----

    @Test
    fun typographySlots_matchSpecSizesWeightsLineHeights() {
        Typography.headlineMedium.let {
            assertEquals(26.sp, it.fontSize)
            assertEquals(32.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, it.fontWeight)
        }
        Typography.headlineSmall.let {
            assertEquals(25.sp, it.fontSize)
            assertEquals(31.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.ExtraBold, it.fontWeight)
        }
        Typography.titleLarge.let {
            assertEquals(20.sp, it.fontSize)
            assertEquals(26.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, it.fontWeight)
        }
        Typography.titleMedium.let {
            assertEquals(17.sp, it.fontSize)
            assertEquals(24.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, it.fontWeight)
        }
        Typography.bodyLarge.let { // --t-ai-body
            assertEquals(16.sp, it.fontSize)
            assertEquals(27.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Normal, it.fontWeight)
        }
        Typography.bodyMedium.let {
            assertEquals(14.sp, it.fontSize)
            assertEquals(22.sp, it.lineHeight)
        }
        Typography.labelLarge.let {
            assertEquals(14.sp, it.fontSize)
            assertEquals(20.sp, it.lineHeight)
            assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, it.fontWeight)
        }
        Typography.labelSmall.let {
            assertEquals(11.sp, it.fontSize)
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
    fun caveatTitle_isCaveat600_24over30() {
        assertEquals(CaveatFamily, CaveatTitle.fontFamily)
        assertEquals(androidx.compose.ui.text.font.FontWeight.SemiBold, CaveatTitle.fontWeight)
        assertEquals(24.sp, CaveatTitle.fontSize)
        assertEquals(30.sp, CaveatTitle.lineHeight)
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
