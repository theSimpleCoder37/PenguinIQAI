package com.penguiniq.ai.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Phase 2 — "Ink & Ice" palette.
 *
 * The old palette was low-contrast and every neutral sat within a few points
 * of its neighbours, so cards, fields and the page blended into one flat
 * sheet. The new palette keeps the PenguinIQ identity (cold navy, glacier
 * cyan, warm beak amber, aurora violet) but opens a clear gap between the
 * page, standard cards and elevated controls in both themes.
 *
 * Names are kept stable because components, tests and docs already refer to
 * them; only the values are redesigned.
 */

// Core brand ink + light text.
val PenguinBack = Color(0xFF0D1822)   // light on-surface text; mascot body
val BellyWhite = Color(0xFFF3F7FB)    // dark on-surface text; mascot belly/book

// Primary — glacier cyan. Dark uses the luminous tint; light uses the deep tone.
val GlacierIce = Color(0xFF8AD9EC)
val GlacierDeep = Color(0xFF076C86)

// Secondary — warm beak amber.
val BeakOrange = Color(0xFFFFB86B)
val BeakDeep = Color(0xFFA85500)

// Tertiary — aurora violet for Exercise Maker.
val AuroraViolet = Color(0xFFC0ADFF)
val AuroraDeep = Color(0xFF5946C9)

// Backgrounds & neutral surfaces.
val PolarNight = Color(0xFF080D14)    // dark page background
val FeatherDark = Color(0xFF101923)   // dark standard card
val FeatherMid = Color(0xFF1A2635)    // dark pressed / selected fill
val FlipperSlate = Color(0xFF1D3040)  // dark user bubble
val SnowField = Color(0xFFF4F7FA)     // light page background
val IceMist = Color(0xFFE7EFF5)       // light pressed / selected fill
val IceFloe = Color(0xFFD6EAF3)       // light user bubble
val MistGrey = Color(0xFFA2B2C4)      // dark muted text
val StoneGrey = Color(0xFF4C6073)     // light muted text

/** Accessible control outlines — >= 3:1 non-text contrast on their surfaces. */
val OutlineStrongLight = Color(0xFF647F94)
val OutlineStrongDark = Color(0xFF6F879C)

/** Scrim role colors. */
val ScrimDark = Color(0xB3080D14)
val ScrimLight = Color(0x73101822)

// Decorative hero roles.
val MascotPlateDark = BellyWhite
val MascotPlateLight = Color(0xFFE2EEF5)
val LottieGlowDark = Color(0x33A7DDF0)
val LottieGlowLight = Color(0x739FD6E8)

/**
 * Full-bleed scene behind splash.lottie. The asset paints this exact colour
 * inside its 1080x1920 frame, so Fit letterboxing has no visible seam.
 */
val SplashBackdrop = Color(0xFF090B0F)
