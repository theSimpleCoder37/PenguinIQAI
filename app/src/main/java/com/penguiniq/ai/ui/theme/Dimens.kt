package com.penguiniq.ai.ui.theme

import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * Dimension tokens — PenguinIQ AI design system (frontend.md §2, §2.4, §12).
 * The web prototype is a fixed 360×800 frame where 1 px == 1 dp.
 */

/** Spacing scale: 4 / 8 / 12 / 16 / 24 / 32. */
val S1 = 4.dp
val S2 = 8.dp
val S3 = 12.dp
val S4 = 16.dp
val S5 = 24.dp
val S6 = 32.dp

/** Phase 2 layout rhythm — one source for page, card and section spacing. */
val ScreenPadding = 20.dp
val CardPadding = 20.dp
val CardGap = 12.dp
val SectionGap = 28.dp
val HeroGap = 20.dp
val ButtonHeight = 52.dp
val FieldMinHeight = 56.dp

/** Radius tokens (CSS --r-sm..--r-full): 8 / 12 / 16 / 24 / 999. */
val R_SM = 8.dp
val R_MD = 12.dp
val R_LG = 16.dp
val R_XL = 24.dp
val R_FULL = 999.dp

/**
 * Elevation tokens (CSS --e0/--e1/--e2):
 * e0 = none, e1 ≈ 0 1px 2px shadow, e2 ≈ 0 4px 12px shadow.
 */
val E0 = 0.dp
val E1 = 1.dp
val E2 = 4.dp

/*
 * Component geometry — exact values from frontend.md (§2.4, §3, §4, §12 checklist).
 */
val TopBarHeight = 64.dp
val IconButtonSize = 48.dp

/**
 * Source-index link: 40 dp wide, 48 dp tall. The height keeps the tap target
 * comfortable; the narrower width lets six source ids share one footer row
 * on a 360 dp phone and keeps the label from pushing them onto a second line.
 */
val SourceIndexLinkMinWidth = 40.dp

val IconSize = 24.dp
val IconSizeSm = 18.dp

/**
 * First-run Home Lottie stage. The stage follows the real content width, not a
 * device bucket: 72% on phones, with a cap that grows from 240 dp to 320 dp as
 * the content column approaches its 640 dp tablet cap. That gives 196 dp on a
 * 320 dp phone, 225 dp on a 360 dp phone and 320 dp on a tablet. The artwork is
 * transparent, so the stage has no solid plate and the circular glow bleeds
 * into the page background.
 */
val HomeMascotSizeMin = 190.dp
val HomeMascotSizeMax = 320.dp
val HomeMascotPhoneMax = 240.dp

/**
 * Home hero size in dp. A single continuous rule avoids a tablet "corner"
 * jump: phones get 72% width capped at 240 dp; wider content grows smoothly
 * towards the 320 dp tablet size. The caller already constrains the content
 * column, so this never exceeds the available width.
 */
fun homeMascotSizeDp(contentWidthDp: Float): Float {
    val preferred = contentWidthDp * 0.72f
    val cap = (contentWidthDp * 0.50f).coerceIn(
        HomeMascotPhoneMax.value,
        HomeMascotSizeMax.value,
    )
    return preferred.coerceIn(HomeMascotSizeMin.value, cap)
        .coerceAtMost(contentWidthDp)
}

/**
 * Chat/Answer no-subject hero. Phone width gives ~72%, but the cap starts at
 * 280 dp and grows to 360 dp on a wide tablet column. The available height is
 * the real weight-allocated space left after the copy, so a short window or a
 * large font scale shrinks the art instead of pushing it over the caption or
 * composer.
 */
val ChatHeroSizeMin = 200.dp
val ChatHeroSizeMax = 360.dp
val ChatHeroPhoneMax = 280.dp

fun chatHeroSizeDp(availableWidthDp: Float, availableHeightDp: Float): Float {
    val preferred = availableWidthDp * 0.72f
    val cap = (availableWidthDp * 0.50f).coerceIn(
        ChatHeroPhoneMax.value,
        ChatHeroSizeMax.value,
    )
    val widthLimited = preferred.coerceIn(ChatHeroSizeMin.value, cap)
        .coerceAtMost(availableWidthDp)
    return widthLimited.coerceAtMost(availableHeightDp)
}

/**
 * Exercise hero size. The exercise body scrolls, so it cannot weight-measure
 * the copy the way Chat does; reserve a conservative 104 dp for the 24 dp gap,
 * the Caveat caption and the body copy, then apply the same width rule.
 *
 * A 120 dp floor keeps the art readable in a short landscape/split-screen
 * window; the body scrolls when art + copy no longer fit together.
 */
private const val ExerciseHeroCopyReserveDp = 104f
private const val ExerciseHeroStageMinDp = 120f

fun exerciseHeroSizeDp(availableWidthDp: Float, bodyHeightDp: Float): Float {
    val fitted = chatHeroSizeDp(
        availableWidthDp = availableWidthDp,
        availableHeightDp = (bodyHeightDp - ExerciseHeroCopyReserveDp).coerceAtLeast(0f),
    )
    return fitted.coerceAtLeast(
        minOf(ExerciseHeroStageMinDp, availableWidthDp).coerceAtLeast(0f),
    )
}

val ToolPillHeight = 40.dp
val BorderWidth = 1.dp
val ToastBottomOffset = 88.dp
val SheetHandleWidth = 36.dp
val SheetHandleHeight = 4.dp

/** Shared motion durations (ms): fast feedback, standard sheet/toast, line swaps. */
const val MotionFastMs = 200
const val MotionStandardMs = 250
const val MotionSwapMs = 220

/**
 * F-07: the visible pill stays 40 dp, but Material's minimum touch target is
 * 48 dp. The extra 8 dp is transparent hit area, not visual height.
 */
val ToolPillTouchHeight = 48.dp

val DdButtonHeight = 48.dp
val BlockButtonHeight = 52.dp
val SegmentedMinHeight = 48.dp
val HistoryRowMinHeight = 64.dp

val InputBarMinHeight = 56.dp

val SheetMaxHeightFraction = 0.78f

/**
 * Selector chip geometry — Phase 18.12 compact selector redesign.
 *
 * The visible pill is 32 dp; the outer tap box is 48 dp so the whole chip is a comfortable
 * target without making the header taller. Values are single-line and ellipsized; the visual
 * height uses heightIn(min), so a large font scale grows it instead of clipping.
 */
val SelectorChipHeight = 32.dp
val SelectorChipTouchMinHeight = 48.dp

/**
 * A compact chip may use at most 45% of the available row width. Two caps + the 8 dp gap
 * always fit on a 320/360 dp phone, so the row never needs to wrap. Wide tablets get a 55%
 * cap so the longest real chapter (44 characters) still fits at the 800 dp reading width.
 */
const val SelectorChipMaxWidthFractionCompact = 0.45f
const val SelectorChipMaxWidthFractionWide = 0.55f

fun selectorChipMaxWidthDp(rowWidthDp: Int, compact: Boolean): Int {
    val fraction = if (compact) SelectorChipMaxWidthFractionCompact
    else SelectorChipMaxWidthFractionWide
    return (rowWidthDp * fraction).roundToInt()
}

/** Buddy reply-language chip: smaller than the selector pills, still a 48 dp touch target. */
val ReplyModeChipHeight = 28.dp

/**
 * Reading-column cap. Below 1000 dp the column follows the window; on wider tablets it stops
 * at 1000 dp. The 800 dp experiment made 1280 landscape read as a centred portrait box, so the
 * owner-approved adaptive cap was restored after visual review. Chat messages, filters and the
 * composer all use this same column.
 */
val ReaderMaxWidthDp = 1000.dp

/**
 * Responsive width rules — no per-device hardcoding, everything derives from
 * the real window width (rotation / multi-window / foldables remeasure).
 *
 * - Chat/exercise content uses a centred reading column capped by
 *   [ReaderMaxWidthDp] (1000 dp): below the cap it follows the window; wider
 *   windows stop at 1000 dp and centre the column. Messages, filters and the
 *   composer share it.
 * - Shell chrome (drawer, sheets, scrim) stays full-bleed. The drawer scrim is
 *   drawn inside the drawer, so a margin outside it would stay undimmed — the
 *   white side bars in the tablet screenshots.
 * - Dialog sheets keep a proportional content rule ([dialogContentWidthDp]):
 *   full-bleed phones below [CompactMaxWidthDp], else 84 % of the window
 *   capped at 900 dp readability max. The sheet *background* is always
 *   full-width (M3 dialog window); only the inner content follows the rule.
 * The 600 dp boundary is the conventional compact/medium size-class split.
 */
const val CompactMaxWidthDp = 600
const val WideContentFraction = 0.84f
const val WideContentMaxDp = 900

/** Pure helpers — Compose-free so the JVM suite can pin them. */
fun contentColumnWidthDp(screenWidthDp: Int): Int = screenWidthDp

fun dialogContentWidthDp(screenWidthDp: Int): Int =
    if (screenWidthDp < CompactMaxWidthDp) screenWidthDp
    else minOf((screenWidthDp * WideContentFraction).roundToInt(), WideContentMaxDp)

// ToolPill: stable per-device width. Proportional to the window (like
// dialogContentWidthDp), clamped [128, 176] so it is never tiny and never
// oversized, and capped by the center slot's real available width (the right
// icon cluster eats space on Chat/Exercise). Label centers inside; ellipsis
// only when the layout genuinely cannot fit (e.g. "Exercise Maker" on a
// 360 dp Chat screen).
const val ToolPillWidthFraction = 0.46f
const val ToolPillWidthMinDp = 128
const val ToolPillWidthMaxDp = 176
const val ToolPillHardFloorDp = 72   // 320 dp multi-window absolute floor
const val ToolPillSpaceGapDp = 8     // keep 4 dp breathing room each side of the slot

fun toolPillWidthDp(screenWidthDp: Int, availableCenterDp: Int): Int =
    (screenWidthDp * ToolPillWidthFraction).roundToInt()
        .coerceIn(ToolPillWidthMinDp, ToolPillWidthMaxDp)
        .coerceAtMost((availableCenterDp - ToolPillSpaceGapDp)
            .coerceAtLeast(ToolPillHardFloorDp))
        .coerceAtLeast(ToolPillHardFloorDp)

// Drawer: ~82 % of window on compact (the existing 296/360 phone look, preserved),
// capped 400 dp on regular/wide — the M3 modal-navigation-drawer production pattern
// (Gmail/YouTube: capped side panel, never full-width, scrim always visible).
const val DrawerWidthFraction = 0.82f
const val DrawerWidthMinDp = 260
const val DrawerWidthMaxDp = 400

fun drawerWidthDp(screenWidthDp: Int): Int =
    (screenWidthDp * DrawerWidthFraction).roundToInt()
        .coerceIn(DrawerWidthMinDp, DrawerWidthMaxDp)

// A user prompt may not fill the whole reading column on tablets: cap it at the same
// readable width as the conversation, then apply the normal 82 % bubble rule.
fun userBubbleMaxWidthDp(screenWidthDp: Int): Float =
    minOf(contentColumnWidthDp(screenWidthDp), ReaderMaxWidthDp.value.toInt()) *
        UserBubbleMaxWidthFraction

val UserBubbleMaxWidthFraction = 0.82f
val AttachedImageSize = 180.dp
val AttachThumbSize = 32.dp
val AttachChipNameMaxWidth = 132.dp

val GateTextMaxWidth = 260.dp
// Phase 11-Step 2 post-audit tightening (was 168, the frontend.md value):
// menus now hug content (~120–172 dp depending on the longest item).
val DropdownMinWidth = 120.dp
