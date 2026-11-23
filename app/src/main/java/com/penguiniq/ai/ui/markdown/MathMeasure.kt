package com.penguiniq.ai.ui.markdown

import com.hrm.latex.renderer.measure.LatexMeasurerState
import com.hrm.latex.renderer.model.LatexConfig

/*
 * Phase 3 — math measurement reliability (pure, JVM-testable).
 *
 * Existing behavior preserved: [decideMathPlacement] still routes on measured
 * dimensions, and every branch still has a visible fallback. What changes:
 *
 *   1. Measurement outcomes are explicit. A null result (fonts still loading)
 *      is PENDING, a thrown error is INVALID, zero-area is UNSUPPORTED, and
 *      exhausted retries are TIMEOUT. Callers can now distinguish "temporary"
 *      from "permanent" without inspecting dimensions themselves.
 *
 *   2. Results are cached. A bounded LRU keyed by (latex, bucketed width,
 *      bucketed font scale, config version) avoids re-measuring the same
 *      formula on every recomposition or width change.
 *
 *   3. [isRetryable] is explicit: only PENDING and TIMEOUT are worth retrying.
 *      A formula that is INVALID or UNSUPPORTED is terminal — retrying it
 *      would be an infinite loop by construction.
 *
 * Nothing here touches Compose, so every rule is unit-tested directly.
 */

/** Terminal or transient outcome of one math measurement. */
sealed interface MathMeasureState {
    /** Measured successfully; dimensions are positive. */
    data class Success(val widthPx: Float, val heightPx: Float) : MathMeasureState

    /** Measurer returned null: fonts not loaded yet. Retryable. */
    data object Pending : MathMeasureState

    /** Structurally invalid LaTeX (parser threw). Terminal. */
    data object Invalid : MathMeasureState

    /** Measured but zero/negative-area (degenerate output). Terminal. */
    data object Unsupported : MathMeasureState

    /** Retry budget exhausted while still Pending. Revisit on settle. */
    data object Timeout : MathMeasureState

    /** True only for states worth retrying. */
    val isRetryable: Boolean
        get() = this is Pending || this is Timeout

    /** Dimensions when successful, null otherwise. */
    val dims: Pair<Float, Float>?
        get() = (this as? Success)?.let { it.widthPx to it.heightPx }
}

/**
 * Classifies a raw measurer outcome.
 *
 * @param dims result of [LatexMeasurerState.measure] or null
 * @param threw true when the measurer threw
 * @param attemptsExhausted true once the caller's retry budget is spent
 */
fun classifyMeasure(
    dims: Pair<Float, Float>?,
    threw: Boolean,
    attemptsExhausted: Boolean,
): MathMeasureState {
    if (threw) return MathMeasureState.Invalid
    if (dims == null) {
        return if (attemptsExhausted) MathMeasureState.Timeout else MathMeasureState.Pending
    }
    val (w, h) = dims
    if (w <= 0f || h <= 0f) return MathMeasureState.Unsupported
    return MathMeasureState.Success(w, h)
}

/** Bucketed cache key: small width/font jitter must not blow the cache. */
data class MathMeasureKey(
    val latex: String,
    val widthBucketPx: Int,
    val fontScaleBucket: Int,
    val configVersion: Int,
)

/** Bucket width to the nearest 32 px so minor layout jitter reuses entries. */
fun widthBucket(widthPx: Float): Int =
    if (widthPx <= 0f) 0 else ((widthPx + 16f) / 32f).toInt()

/** Bucket font scale to the nearest 0.25 so small scale steps reuse entries. */
fun fontScaleBucket(scale: Float): Int =
    if (scale <= 0f) 100 else ((scale * 4f) + 0.5f).toInt()

fun mathMeasureKey(
    latex: String,
    availableWidthPx: Float,
    fontScale: Float,
    configVersion: Int,
): MathMeasureKey = MathMeasureKey(
    latex = latex,
    widthBucketPx = widthBucket(availableWidthPx),
    fontScaleBucket = fontScaleBucket(fontScale),
    configVersion = configVersion,
)

/**
 * Bounded LRU cache for measurement outcomes. Retryable states are NOT
 * cached — caching a transient failure would freeze it into a permanent
 * one, which is exactly the class of bug this phase exists to prevent.
 */
class MathMeasureCache(private val maxEntries: Int = 128) {
    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val entries = object : LinkedHashMap<MathMeasureKey, MathMeasureState>(
        maxEntries, 0.75f, true,
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<MathMeasureKey, MathMeasureState>) =
            size > maxEntries
    }

    val size: Int get() = entries.size

    fun get(key: MathMeasureKey): MathMeasureState? = entries[key]

    fun put(key: MathMeasureKey, state: MathMeasureState) {
        if (state.isRetryable) {
            entries.remove(key)
            return
        }
        entries[key] = state
    }

    fun clear() = entries.clear()
}

/**
 * Measures [latex] through [measurer] with caching. Retryable outcomes are
 * returned but not stored; terminal outcomes are stored so a settled frame
 * never re-measures the same formula for the same layout bucket.
 */
fun measureCached(
    cache: MathMeasureCache,
    measurer: LatexMeasurerState,
    latex: String,
    config: LatexConfig,
    availableWidthPx: Float,
    fontScale: Float,
    configVersion: Int,
    attemptsExhausted: Boolean,
): MathMeasureState {
    val key = mathMeasureKey(latex, availableWidthPx, fontScale, configVersion)
    cache.get(key)?.let { return it }
    val state = try {
        val dims = measurer.measure(latex, config)
        classifyMeasure(
            dims = dims?.let { it.widthPx to it.heightPx },
            threw = false,
            attemptsExhausted = attemptsExhausted,
        )
    } catch (e: Exception) {
        classifyMeasure(dims = null, threw = true, attemptsExhausted = attemptsExhausted)
    }
    cache.put(key, state)
    return state
}

/**
 * Config version stamped into every cache key. Bump this when the renderer
 * config (font family, theme mapping, measurement strategy) changes in a way
 * that invalidates previously measured dimensions.
 */
const val MATH_CONFIG_VERSION = 1

/**
 * Phase 5c — placement with a "display fallback" for measurement failures.
 *
 * The inline measurer rejects some valid formulas (notably `\displaystyle
 * \lim` constructs) with null dims. Falling straight to RAW hides them.
 * Instead, when the formula is structurally renderable, route to PROMOTE —
 * the display renderer (LatexAutoWrap) handles more constructs than the
 * inline measurer, and PromotedMathLine itself falls back to visible raw
 * text if the display renderer also can't parse it.
 *
 * Retryable states (Pending/Timeout) only promote after retries are
 * exhausted, so a transient font-load failure isn't permanently baked into
 * a display block.
 *
 * Pure + JVM-testable. Lives here (not StreamRender.kt) because it depends
 * on MathMeasureState and is part of the measurement pipeline.
 */
fun decidePlacementWithFallback(
    state: MathMeasureState,
    latex: String,
    availableWidthPx: Float,
    lineHeightPx: Float,
    retriesExhausted: Boolean,
    isRenderable: (String) -> Boolean = ::isRenderableLatex,
): MathPlacement {
    val dims = state.dims
    if (dims != null) {
        return decideMathPlacement(
            measuredWidthPx = dims.first,
            measuredHeightPx = dims.second,
            availableWidthPx = availableWidthPx,
            lineHeightPx = lineHeightPx,
        )
    }
    val canPromote = isRenderable(latex)
    return when {
        state is MathMeasureState.Invalid || state is MathMeasureState.Unsupported ->
            if (canPromote) MathPlacement.PROMOTE else MathPlacement.RAW
        state.isRetryable && retriesExhausted ->
            if (canPromote) MathPlacement.PROMOTE else MathPlacement.RAW
        else -> MathPlacement.RAW
    }
}

/** Process-wide cache shared by paragraph and display measurement sites. */
object MathMeasure {
    val cache = MathMeasureCache()
}