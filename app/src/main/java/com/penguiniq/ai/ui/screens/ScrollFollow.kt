package com.penguiniq.ai.ui.screens

import androidx.compose.foundation.lazy.LazyListState

/**
 * Pure bottom decision. Kept separate so the tall-last-item regression is
 * JVM-testable without a Compose runtime.
 */
internal fun isAtListEnd(
    totalItems: Int,
    lastVisibleIndex: Int?,
    canScrollForward: Boolean,
): Boolean {
    if (totalItems == 0) return true
    if (lastVisibleIndex != totalItems - 1) return false
    return !canScrollForward
}

/**
 * True only when the viewport is at the real end of the list.
 *
 * The old gap-only formula treated a tall last item as "at bottom" even when
 * the student had scrolled to its top, because the item bottom was far below
 * the viewport. canScrollForward distinguishes those two cases.
 */
internal fun LazyListState.isAtListBottom(): Boolean {
    val info = layoutInfo
    return isAtListEnd(
        totalItems = info.totalItemsCount,
        lastVisibleIndex = info.visibleItemsInfo.lastOrNull()?.index,
        canScrollForward = canScrollForward,
    )
}

/**
 * Scroll delta needed to put the last item bottom back on the viewport end.
 *
 * A negative gap means content was appended below the viewport: scroll
 * forward by the absolute gap. A non-negative gap is already at/above the
 * end, so no movement is needed. Pure + JVM-testable.
 */
internal fun bottomFollowDeltaPx(gapPx: Int): Int = if (gapPx < 0) -gapPx else 0