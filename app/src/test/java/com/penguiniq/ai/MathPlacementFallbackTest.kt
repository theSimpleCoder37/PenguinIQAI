package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.MathMeasureState
import com.penguiniq.ai.ui.markdown.MathPlacement
import com.penguiniq.ai.ui.markdown.decidePlacementWithFallback
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Phase 5c — placement fallback for measurement failures.
 *
 * Verified on device: long formulas like `\displaystyle \lim_{x \to 0}
 * (3x+1) = 1` failed inline measurement and rendered as raw source. The fix
 * is to PROMOTE to the display renderer (LatexAutoWrap) instead — it handles
 * constructs the inline measurer rejects. Every case below pins a specific
 * decision the routing must make; the composable test comes from real
 * device screenshots.
 */
class MathPlacementFallbackTest {

    private val renderAll: (String) -> Boolean = { true }
    private val renderNone: (String) -> Boolean = { false }

    private fun decide(
        state: MathMeasureState,
        retriesExhausted: Boolean = false,
        isRenderable: (String) -> Boolean = renderAll,
    ): MathPlacement = decidePlacementWithFallback(
        state = state,
        latex = "\\lim_{x \\to 0} (3x+1) = 1",
        availableWidthPx = 1080f,
        lineHeightPx = 78f,
        retriesExhausted = retriesExhausted,
        isRenderable = isRenderable,
    )

    @Test
    fun success_still_routes_via_measurement() {
        // Successful short measurement stays INLINE (legacy path unchanged).
        assertEquals(
            MathPlacement.INLINE,
            decide(MathMeasureState.Success(widthPx = 120f, heightPx = 20f)),
        )
        // Successful tall measurement promotes via decideMathPlacement.
        // PROMOTE threshold is height > 2.5 * lineHeight (78f = 195f).
        // So 200f clears it. (A 140f height would NOT promote).
        assertEquals(
            MathPlacement.PROMOTE,
            decide(MathMeasureState.Success(widthPx = 100f, heightPx = 200f)),
        )
    }

    @Test
    fun invalid_promotes_when_renderable() {
        // The device bug: measurement threw (Invalid), formula went RAW.
        // With the fallback, it promotes to display instead.
        assertEquals(
            MathPlacement.PROMOTE,
            decide(MathMeasureState.Invalid),
        )
    }

    @Test
    fun invalid_stays_raw_when_not_renderable() {
        // If the formula isn't structurally renderable, PROMOTE would just
        // fall to raw text anyway — stay RAW so PromotedMathLine is skipped.
        assertEquals(
            MathPlacement.RAW,
            decide(MathMeasureState.Invalid, isRenderable = renderNone),
        )
    }

    @Test
    fun unsupported_promotes_when_renderable() {
        assertEquals(
            MathPlacement.PROMOTE,
            decide(MathMeasureState.Unsupported),
        )
    }

    @Test
    fun pending_stays_raw_while_retries_remain() {
        // Transient font-load failure: retries are still running, do NOT
        // bake it into a display block yet.
        assertEquals(
            MathPlacement.RAW,
            decide(MathMeasureState.Pending, retriesExhausted = false),
        )
    }

    @Test
    fun pending_promotes_after_retries_exhausted() {
        // Retries finished, still Pending -> treat like a permanent failure.
        assertEquals(
            MathPlacement.PROMOTE,
            decide(MathMeasureState.Pending, retriesExhausted = true),
        )
    }

    @Test
    fun timeout_promotes_after_retries_exhausted() {
        assertEquals(
            MathPlacement.PROMOTE,
            decide(MathMeasureState.Timeout, retriesExhausted = true),
        )
    }

    @Test
    fun unrenderable_falls_to_raw_even_when_exhausted() {
        assertEquals(
            MathPlacement.RAW,
            decide(MathMeasureState.Timeout, retriesExhausted = true, isRenderable = renderNone),
        )
    }
}