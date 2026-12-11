package com.penguiniq.ai.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Raw palette — frontend.md §2.1. Constant across both themes; role mapping lives in Theme.kt.
 * All neutrals share one cold-navy hue (~213°) by design.
 */
val PenguinBack = Color(0xFF131B22)   // --penguin-back: feathers; light-theme on-surface text; mascot body
val BellyWhite = Color(0xFFF4F8FB)    // --belly-white: belly; dark-theme on-surface text; mascot belly/book
val GlacierIce = Color(0xFF80D3E6)    // --glacier-ice: dark primary; send icon, links, ticks
val GlacierDeep = Color(0xFF0B7895)   // --glacier-deep: light primary; dark inverse-primary
val BeakOrange = Color(0xFFF7A44F)    // --beak-orange: dark secondary; selected segment; mascot beak/feet
val BeakDeep = Color(0xFFB85C00)      // --beak-deep: light secondary
val AuroraViolet = Color(0xFFBCA6FF)  // --aurora-violet: dark tertiary; Generate Exercise button
val AuroraDeep = Color(0xFF6651D8)    // --aurora-deep: light tertiary
val PolarNight = Color(0xFF0C121A) // --polar-night: dark background; light inverse-bg

/**
 * Full-bleed dark scene behind splash.lottie. The asset paints the same
 * colour inside its 1080x1920 frame, so Fit letterboxing on other aspect
 * ratios is invisible. XML `splash_background` mirrors this value for the
 * pre-first-frame window background.
 */
val SplashBackdrop = Color(0xFF090B0F)
    // --polar-night: dark background; light inverse-bg
val FeatherDark = Color(0xFF131B26)   // --feather-dark: dark surface-container (input bar, cards, rows)
val FeatherMid = Color(0xFF1B2634)    // --feather-mid: dark surface-variant (pressed fills)
val FlipperSlate = Color(0xFF263345)  // --flipper-slate: dark user bubble
val SnowField = Color(0xFFEFF5F9)     // --snow-field: light background; dark inverse-bg
val IceMist = Color(0xFFDFEAF2)       // --ice-mist: light surface-variant
val IceFloe = Color(0xFFC9E1F0)       // --ice-floe: light user bubble
val MistGrey = Color(0xFF97A7B8)      // --mist-grey: dark on-surface-muted
val StoneGrey = Color(0xFF4F6579)     // --stone-grey: light on-surface-muted

/*
 * Accessible outline tokens — 3:1 non-text contrast on each theme's main
 * surfaces. The decorative hairlines stay on the old outlineVariant values.
 */
val OutlineStrongLight = Color(0xFF6B8496) // 3.56:1 on SnowField, 3.91:1 on white
val OutlineStrongDark = Color(0xFF5C7187)  // 3.44:1 on FeatherDark, 3.73:1 on PolarNight

/*
 * Scrim role colors — frontend.md §2.2 (rgba → ARGB).
 */
val ScrimDark = Color(0x9904080E)     // rgba(4, 8, 14, .60)
val ScrimLight = Color(0x6B131B22)    // rgba(19, 27, 34, .42)
val MascotPlateDark = BellyWhite        // Light plate for dark theme (penguin is dark navy)
val MascotPlateLight = IceMist          // Subtle plate for light theme

/*
 * Lottie halo roles. The stage has no solid plate; these are the only
 * backgrounds behind the transparent artwork. Dark glow is
 * rgba(173,216,230,.15). Light glow is a deeper ice-blue at .45: the old
 * rgba(200,200,220,.30) composited to #E3E8F0 on SnowField (#EFF5F9), only
 * ~12/255 away from the page, so it looked like no glow at all. The new token
 * composites to ~#CBE7F1, which is visible without becoming a solid disc.
 * There is no shadow token: the earlier layer-based shadow could expose a
 * rectangular edge, so the stage is glow-only.
 */
val LottieGlowDark = Color(0x26ADD8E6)
val LottieGlowLight = Color(0x739FD6E8)
