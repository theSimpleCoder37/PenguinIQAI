package com.penguiniq.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * Theme — frontend.md §2.2 role tokens → Compose slots.
 *
 * Theming is a PURE TOKEN SWAP (roadmap Golden Rule 3): every component reads
 * MaterialTheme.colorScheme only; there is zero theme-conditional component code.
 * dynamicColor = false always.
 */

/** DARK scheme (default) — frontend.md §2.2, DARK column. */
internal val PenguinDarkColors = darkColorScheme(
    primary = GlacierIce,
    onPrimary = Color(0xFF05333E),
    primaryContainer = FeatherDark,
    onPrimaryContainer = BellyWhite,
    inversePrimary = GlacierDeep,          // toast "Undo" (dark)
    secondary = BeakOrange,
    onSecondary = Color(0xFF3E2100),
    secondaryContainer = FeatherMid,
    onSecondaryContainer = BellyWhite,
    tertiary = AuroraViolet,
    onTertiary = Color(0xFF1F1750),
    tertiaryContainer = FeatherMid,
    onTertiaryContainer = BellyWhite,
    background = PolarNight,
    onBackground = BellyWhite,
    surface = PolarNight,
    onSurface = BellyWhite,
    surfaceVariant = FeatherMid,           // pressed/active fills
    onSurfaceVariant = MistGrey,           // on-surface-muted
    surfaceContainer = FeatherDark,        // input bar, cards, drawer rows
    surfaceContainerHighest = FlipperSlate, // custom user-bubble slot (§2.2 mapping note)
    outline = OutlineStrongDark,           // accessible control border (>=3:1)
    outlineVariant = Color(0xFF2F3E52),    // hairline dividers
    scrim = ScrimDark,
    inverseSurface = SnowField,            // toast bg
    inverseOnSurface = PenguinBack,        // toast text
)

/** LIGHT scheme — frontend.md §2.2, LIGHT column. surface-container = pure #FFFFFF. */
internal val PenguinLightColors = lightColorScheme(
    primary = GlacierDeep,
    onPrimary = Color.White,
    primaryContainer = IceMist,
    onPrimaryContainer = PenguinBack,
    inversePrimary = GlacierIce,           // toast "Undo" (light)
    secondary = BeakDeep,
    onSecondary = Color.White,
    secondaryContainer = IceMist,
    onSecondaryContainer = PenguinBack,
    tertiary = AuroraDeep,
    onTertiary = Color.White,
    tertiaryContainer = IceMist,
    onTertiaryContainer = PenguinBack,
    background = SnowField,
    onBackground = PenguinBack,
    surface = SnowField,
    onSurface = PenguinBack,
    surfaceVariant = IceMist,
    onSurfaceVariant = StoneGrey,
    surfaceContainer = Color.White,        // pure #FFFFFF (§12 checklist)
    surfaceContainerHighest = IceFloe,     // custom user-bubble slot
    outline = OutlineStrongLight,          // accessible control border (>=3:1)
    outlineVariant = Color(0xFFC0D3DF),    // hairline dividers
    scrim = ScrimLight,
    inverseSurface = PolarNight,
    inverseOnSurface = BellyWhite,
)

/** Theme preference — persisted as "light" / "dark" / "system" (frontend.md §8). */
enum class ThemePref { LIGHT, DARK, SYSTEM }

/**
 * Local holder for the resolved user-bubble role. frontend.md maps the custom
 * `--user-bubble` role onto `surfaceContainerHighest` (§2.2); this CompositionLocal
 * gives components an explicit, theme-safe alias so the mapping is not scattered.
 */
data class PenguinColors(
    val userBubble: Color,
    val mascotPlate: Color,
    val lottieGlow: Color,
    val inputSurface: Color,
)

val LocalPenguinColors = staticCompositionLocalOf {
    PenguinColors(
        userBubble = FlipperSlate,
        mascotPlate = MascotPlateDark,
        lottieGlow = LottieGlowDark,
        inputSurface = FeatherMid,
    )
}

/**
 * Root theme composable. Replaces the template `PenguinIQAITheme`.
 *
 * Dynamic color is intentionally NOT a parameter: brand colors are exact tokens
 * and `dynamicColor = false` always (frontend.md §2.2) — there is no code path
 * that could ever substitute a Material You palette.
 *
 * SYSTEM follows the OS live via [isSystemInDarkTheme] recomposition.
 */
@Composable
fun PenguinIQTheme(
    themePref: ThemePref = ThemePref.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themePref) {
        ThemePref.LIGHT -> false
        ThemePref.DARK -> true
        ThemePref.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) PenguinDarkColors else PenguinLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = PenguinShapes,
    ) {
        CompositionLocalProvider(
            LocalPenguinColors provides PenguinColors(
                userBubble = colorScheme.surfaceContainerHighest,
                mascotPlate = if (darkTheme) MascotPlateDark else MascotPlateLight,
                lottieGlow = if (darkTheme) LottieGlowDark else LottieGlowLight,
                inputSurface = if (darkTheme) FeatherMid else Color.White,
            ),
            content = content,
        )
    }
}
