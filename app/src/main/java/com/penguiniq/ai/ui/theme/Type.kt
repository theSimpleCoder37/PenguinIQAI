package com.penguiniq.ai.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.penguiniq.ai.R

/*
 * Typography — frontend.md §2.3 (exact sizes/weights/line-heights).
 *
 * Fonts are bundled (roadmap §7): Manrope 400–800 for UI + reading,
 * Caveat 600 as a handwritten accent ONLY (waiting words + splash tagline).
 * TTFs live in res/font/ (converted from the prototype's WOFF2 files).
 */
val ManropeFamily = FontFamily(
    Font(R.font.manrope_400, FontWeight.Normal),      // 400
    Font(R.font.manrope_500, FontWeight.Medium),      // 500
    Font(R.font.manrope_600, FontWeight.SemiBold),    // 600
    Font(R.font.manrope_700, FontWeight.Bold),        // 700
    Font(R.font.manrope_800, FontWeight.ExtraBold),   // 800
)

val CaveatFamily = FontFamily(
    Font(R.font.caveat_600, FontWeight.SemiBold),     // 600
)

/*
 * Slot mapping (CSS token → M3 slot, per §2.3):
 *  --t-title-large  (700, 19/26, -0.01em) → titleLarge   : topbar + sheet titles
 *  --t-title-medium (700, 16/24, -0.01em) → titleMedium  : section headings, drawer title, selected picker row
 *  --t-ai-body      (400, 16/26)          → bodyLarge    : AI answers + exercise text (reading rhythm)
 *  --t-body-large   (500, 16/24)          → bodyLarge variant — user text uses Medium weight
 *  --t-body-medium  (400, 14/21)          → bodyMedium   : gates, empty states, toast text, session titles
 *  --t-label-large  (700, 14/20)          → labelLarge   : buttons, chips, menu rows, headings
 *  --t-label-small  (600, 12/16)          → labelSmall   : timestamps, captions, field labels, menu notes
 *  --t-hand         (Caveat 600, 22/28)   → caveatTitle  : AI waiting words, splash tagline ONLY
 *
 * A 24/32 Bold heading slot (the screen-title role) is exposed as
 * headlineSmall for Home's welcome and ready-state headings.
 */
val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.01).em,
    ),
    displayMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.01).em,
    ),
    displaySmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.01).em,
    ),
    headlineMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.01).em,
    ),
    headlineLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.01).em,
    ),
    headlineSmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.01).em,
    ),
    titleLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.01).em,
    ),
    titleMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.01).em,
    ),
    titleSmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

/** User text variant of bodyLarge: --t-body-large is Medium (500), 16/24. */
val BodyLargeMedium = Typography.bodyLarge.copy(
    fontWeight = FontWeight.Medium,
    lineHeight = 24.sp,
)

/** --t-hand: Caveat 600, 22/28 — waiting words and splash tagline ONLY. */
val CaveatTitle = TextStyle(
    fontFamily = CaveatFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
)
