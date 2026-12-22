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
 * Theme — Phase 2 "Ink & Ice" role tokens → Compose slots.
 *
 * Every surface-container role is set explicitly in both schemes. The old
 * scheme left the low/high containers to Material's defaults, which introduced
 * unrelated warm-purple neutrals and made component surfaces drift by screen.
 * Dynamic color stays disabled: the brand palette is exact and shared by every
 * device.
 */

internal val PenguinDarkColors = darkColorScheme(
    primary = GlacierIce,
    onPrimary = Color(0xFF042E3A),
    primaryContainer = Color(0xFF0E3D4C),
    onPrimaryContainer = Color(0xFFC8F2FB),
    inversePrimary = GlacierIce,
    secondary = BeakOrange,
    onSecondary = Color(0xFF402300),
    secondaryContainer = Color(0xFF3B2B18),
    onSecondaryContainer = Color(0xFFFFE2C0),
    tertiary = AuroraViolet,
    onTertiary = Color(0xFF241A55),
    tertiaryContainer = Color(0xFF2E2752),
    onTertiaryContainer = Color(0xFFE4DCFF),
    background = PolarNight,
    onBackground = BellyWhite,
    surface = PolarNight,
    onSurface = BellyWhite,
    surfaceVariant = FeatherMid,
    onSurfaceVariant = MistGrey,
    surfaceDim = PolarNight,
    surfaceBright = Color(0xFF223142),
    surfaceContainerLowest = Color(0xFF090F17),
    surfaceContainerLow = Color(0xFF0D151E),
    surfaceContainer = FeatherDark,
    surfaceContainerHigh = Color(0xFF16212E),
    surfaceContainerHighest = FlipperSlate,
    outline = OutlineStrongDark,
    outlineVariant = Color(0xFF243548),
    scrim = ScrimDark,
    inverseSurface = BellyWhite,
    inverseOnSurface = Color(0xFF0C141D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
)

internal val PenguinLightColors = lightColorScheme(
    primary = GlacierDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFF7),
    onPrimaryContainer = Color(0xFF06313C),
    inversePrimary = GlacierIce,
    secondary = BeakDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE7CE),
    onSecondaryContainer = Color(0xFF3B2204),
    tertiary = AuroraDeep,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE8E2FF),
    onTertiaryContainer = Color(0xFF21164F),
    background = SnowField,
    onBackground = PenguinBack,
    surface = SnowField,
    onSurface = PenguinBack,
    surfaceVariant = IceMist,
    onSurfaceVariant = StoneGrey,
    surfaceDim = Color(0xFFDCE6ED),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFCFD),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEDF3F7),
    surfaceContainerHighest = IceFloe,
    outline = OutlineStrongLight,
    outlineVariant = Color(0xFFCBD9E4),
    scrim = ScrimLight,
    inverseSurface = Color(0xFF0C141D),
    inverseOnSurface = BellyWhite,
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

/** Theme preference — persisted as "light" / "dark" / "system". */
enum class ThemePref { LIGHT, DARK, SYSTEM }

/**
 * Local holder for custom roles that do not map 1:1 to a Material slot.
 */
data class PenguinColors(
    val userBubble: Color,
    val mascotPlate: Color,
    val lottieGlow: Color,
    val inputSurface: Color,
    val aiCard: Color,
)

val LocalPenguinColors = staticCompositionLocalOf {
    PenguinColors(
        userBubble = FlipperSlate,
        mascotPlate = MascotPlateDark,
        lottieGlow = LottieGlowDark,
        inputSurface = Color(0xFF16212E),
        aiCard = FeatherDark,
    )
}

/**
 * Root theme composable. Dynamic color is intentionally absent.
 * SYSTEM follows the OS live via [isSystemInDarkTheme].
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
                inputSurface = if (darkTheme) colorScheme.surfaceContainerHigh else Color.White,
                aiCard = if (darkTheme) colorScheme.surfaceContainer else Color.White,
            ),
            content = content,
        )
    }
}
