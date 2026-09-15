package com.penguiniq.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes

/*
 * Shape tokens — frontend.md §2.4.
 *
 * M3 slot mapping (used by built-in components):
 *  - extraSmall = 8  (chips, small fills)
 *  - small      = 12 (buttons, dd-btns, session rows, field boxes, menu notes)
 *  - medium     = 16 (user bubble, dropdown menu)
 *  - large      = 24
 *  - extraLarge = 24 (ModalBottomSheet container → sheet-top radius 24 per spec;
 *                     the spec's 28 was snapped to the R_XL token — §18.6)
 *
 * The R_FULL (999) pill/circle radius is NOT an M3 slot; use [PillShape].
 */
val PenguinShapes = Shapes(
    extraSmall = RoundedCornerShape(R_SM),
    small = RoundedCornerShape(R_MD),
    medium = RoundedCornerShape(R_LG),
    large = RoundedCornerShape(R_XL),
    extraLarge = RoundedCornerShape(R_XL),
)

/** User bubble: 16 (spec 18 snapped to R_LG token — §18.6). */
val BubbleShape = RoundedCornerShape(R_LG)

/** Bottom-sheet top corners: 24 (spec 28 snapped to R_XL token — §18.6). */
val SheetTopShape = RoundedCornerShape(topStart = R_XL, topEnd = R_XL)

/** Input-bar capsule: 24. */
val InputBarShape = RoundedCornerShape(R_XL)

/** Pills, icon buttons, segmented group, sheet handle: fully rounded (999). */
val PillShape = RoundedCornerShape(R_FULL)
