package com.penguiniq.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/*
 * Shape roles — Phase 2.
 *
 * One family, five deliberate levels:
 *  - Small marks / chips: 12 dp (SelectorChipShape).
 *  - Buttons, fields, menu rows: 16 dp (ButtonShape / FieldShape).
 *  - Cards and standard surfaces: 20 dp (SurfaceShape).
 *  - Dialogs and large containers: 24 dp (DialogShape).
 *  - Bottom sheets: 28 dp top corners only (SheetTopShape).
 *  - Pills: fully rounded (PillShape).
 *
 * User bubbles get a tighter 6 dp bottom-end corner so the message reads as
 * a spoken prompt rather than a second card.
 */
val SurfaceShape = RoundedCornerShape(20.dp)
val ButtonShape = RoundedCornerShape(16.dp)
val FieldShape = RoundedCornerShape(16.dp)
val SelectorChipShape = RoundedCornerShape(12.dp)
val SmallCardShape = RoundedCornerShape(16.dp)
val DialogShape = RoundedCornerShape(24.dp)

val PenguinShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = ButtonShape,
    large = SurfaceShape,
    extraLarge = RoundedCornerShape(28.dp),
)

/** User bubble: rounded speech shape with a tighter bottom-end corner. */
val BubbleShape = RoundedCornerShape(
    topStart = 20.dp,
    topEnd = 20.dp,
    bottomStart = 20.dp,
    bottomEnd = 6.dp,
)

/** Bottom-sheet top corners: 28 dp only on the top edge. */
val SheetTopShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** Pills, icon buttons, segmented tracks, sheet handle: fully rounded. */
val PillShape = RoundedCornerShape(R_FULL)
