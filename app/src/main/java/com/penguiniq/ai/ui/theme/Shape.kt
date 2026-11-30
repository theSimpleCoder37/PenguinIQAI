package com.penguiniq.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes

/*
 * Shape roles — Phase 18.12 compact selector redesign.
 *
 * The app uses three visible rounded roles:
 *  - SurfaceShape (16 dp) for rounded-rectangle surfaces: user bubble, cards, sheet top,
 *    composer, drawer, exercise card, fields, buttons, menu rows, toast.
 *  - SelectorChipShape (12 dp) only for compact Subject/Chapter form chips. This is what
 *    separates them from the full tool pill; it is not a general surface radius.
 *  - PillShape (full) for interactive pills: tool pill, reply-mode chip, segmented controls,
 *    sheet handle.
 *
 * The M3 slots below all resolve to the surface role so a built-in component cannot
 * silently reintroduce the old 12/24 dp families. R_SM remains for inline marks such as
 * code spans (not a surface), and markdown/diagram internals keep their own local radii.
 */
val SurfaceShape = RoundedCornerShape(R_LG)

/** Compact form-control chip: 12 dp rounded rect, deliberately distinct from surfaces/pills. */
val SelectorChipShape = RoundedCornerShape(R_MD)

val PenguinShapes = Shapes(
    extraSmall = SurfaceShape,
    small = SurfaceShape,
    medium = SurfaceShape,
    large = SurfaceShape,
    extraLarge = SurfaceShape,
)

/** User bubble: the shared surface radius (was 16; token kept as an alias). */
val BubbleShape = SurfaceShape

/** Bottom-sheet top corners: shared surface radius, top corners only. */
val SheetTopShape = RoundedCornerShape(topStart = R_LG, topEnd = R_LG)

/** Pills, icon buttons, segmented group, sheet handle: fully rounded (999). */
val PillShape = RoundedCornerShape(R_FULL)
