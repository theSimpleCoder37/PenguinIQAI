package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.MathMeasureCache
import com.penguiniq.ai.ui.markdown.MathMeasureState
import com.penguiniq.ai.ui.markdown.classifyMeasure
import com.penguiniq.ai.ui.markdown.fontScaleBucket
import com.penguiniq.ai.ui.markdown.mathMeasureKey
import com.penguiniq.ai.ui.markdown.widthBucket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 3 — measurement classification, key bucketing, and cache policy.
 * Pure JVM; every rule the composable relies on is pinned here.
 */
class MathMeasureTest {

    // ---- classification ----

    @Test
    fun thrown_is_invalid_and_terminal() {
        val s = classifyMeasure(dims = null, threw = true, attemptsExhausted = false)
        assertEquals(MathMeasureState.Invalid, s)
        assertFalse(s.isRetryable)
        assertNull(s.dims)
    }

    @Test
    fun null_dimensions_are_pending_while_retries_remain() {
        val s = classifyMeasure(dims = null, threw = false, attemptsExhausted = false)
        assertEquals(MathMeasureState.Pending, s)
        assertTrue(s.isRetryable)
    }

    @Test
    fun null_dimensions_after_budget_are_timeout() {
        val s = classifyMeasure(dims = null, threw = false, attemptsExhausted = true)
        assertEquals(MathMeasureState.Timeout, s)
        assertTrue(s.isRetryable)
    }

    @Test
    fun zero_area_is_unsupported_and_terminal() {
        assertEquals(
            MathMeasureState.Unsupported,
            classifyMeasure(dims = 0f to 20f, threw = false, attemptsExhausted = false),
        )
        assertEquals(
            MathMeasureState.Unsupported,
            classifyMeasure(dims = 100f to 0f, threw = false, attemptsExhausted = false),
        )
        assertEquals(
            MathMeasureState.Unsupported,
            classifyMeasure(dims = -5f to 20f, threw = false, attemptsExhausted = false),
        )
    }

    @Test
    fun positive_dimensions_are_success() {
        val s = classifyMeasure(dims = 120f to 20f, threw = false, attemptsExhausted = false)
        assertEquals(MathMeasureState.Success(120f, 20f), s)
        assertFalse(s.isRetryable)
        assertEquals(120f to 20f, s.dims)
    }

    // ---- bucketing ----

    @Test
    fun width_bucket_groups_close_widths() {
        // 32 px wide buckets centered on 32k-16, so bucket 19 spans [592, 623].
        // Values inside one window agree; values across a boundary do not.
        assertEquals(widthBucket(595f), widthBucket(610f))
        assertEquals(widthBucket(595f), widthBucket(620f))
        assertTrue("600 and 560 straddle a boundary", widthBucket(600f) != widthBucket(560f))
        assertTrue(widthBucket(600f) != widthBucket(700f))
        assertEquals(0, widthBucket(0f))
        assertEquals(0, widthBucket(-10f))
    }

    @Test
    fun font_scale_bucket_groups_quarter_steps() {
        assertEquals(fontScaleBucket(1.0f), fontScaleBucket(1.1f))
        assertEquals(fontScaleBucket(1.0f), fontScaleBucket(0.95f))
        assertTrue(fontScaleBucket(1.0f) != fontScaleBucket(1.6f))
        // Non-positive scale falls back to the 1.0 bucket.
        assertEquals(100, fontScaleBucket(0f))
        assertEquals(100, fontScaleBucket(-1f))
    }

    @Test
    fun key_composes_bucketed_fields() {
        val k1 = mathMeasureKey("x^2", 600f, 1.0f, 1)
        val k2 = mathMeasureKey("x^2", 605f, 1.02f, 1)
        assertEquals(k1, k2)
        val k3 = mathMeasureKey("x^2", 605f, 1.02f, 2)
        assertTrue(k1 != k3)
    }

    // ---- cache ----

    @Test
    fun cache_returns_stored_terminal_state() {
        val cache = MathMeasureCache()
        val key = mathMeasureKey("a", 600f, 1f, 1)
        cache.put(key, MathMeasureState.Success(10f, 5f))
        assertEquals(MathMeasureState.Success(10f, 5f), cache.get(key))
    }

    @Test
    fun cache_never_stores_retryable_states() {
        val cache = MathMeasureCache()
        val key = mathMeasureKey("a", 600f, 1f, 1)
        cache.put(key, MathMeasureState.Pending)
        assertNull(cache.get(key))
        cache.put(key, MathMeasureState.Timeout)
        assertNull(cache.get(key))
        // Terminal states are stored.
        cache.put(key, MathMeasureState.Invalid)
        assertEquals(MathMeasureState.Invalid, cache.get(key))
    }

    @Test
    fun cache_evicts_oldest_beyond_capacity() {
        val cache = MathMeasureCache(maxEntries = 2)
        val k1 = mathMeasureKey("a", 600f, 1f, 1)
        val k2 = mathMeasureKey("b", 600f, 1f, 1)
        val k3 = mathMeasureKey("c", 600f, 1f, 1)
        cache.put(k1, MathMeasureState.Success(1f, 1f))
        cache.put(k2, MathMeasureState.Success(2f, 2f))
        cache.put(k3, MathMeasureState.Success(3f, 3f))
        assertNull(cache.get(k1))
        assertEquals(MathMeasureState.Success(2f, 2f), cache.get(k2))
        assertEquals(MathMeasureState.Success(3f, 3f), cache.get(k3))
        assertEquals(2, cache.size)
    }

    @Test
    fun cache_get_refreshes_recency() {
        val cache = MathMeasureCache(maxEntries = 2)
        val k1 = mathMeasureKey("a", 600f, 1f, 1)
        val k2 = mathMeasureKey("b", 600f, 1f, 1)
        val k3 = mathMeasureKey("c", 600f, 1f, 1)
        cache.put(k1, MathMeasureState.Success(1f, 1f))
        cache.put(k2, MathMeasureState.Success(2f, 2f))
        // Touch k1 so k2 becomes the eldest.
        cache.get(k1)
        cache.put(k3, MathMeasureState.Success(3f, 3f))
        assertEquals(MathMeasureState.Success(1f, 1f), cache.get(k1))
        assertNull(cache.get(k2))
    }

    @Test
    fun cache_clear_empties() {
        val cache = MathMeasureCache()
        cache.put(mathMeasureKey("a", 600f, 1f, 1), MathMeasureState.Success(1f, 1f))
        assertEquals(1, cache.size)
        cache.clear()
        assertEquals(0, cache.size)
    }

    @Test
    fun cache_rejects_non_positive_capacity() {
        try {
            MathMeasureCache(maxEntries = 0)
            throw AssertionError("expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("positive") == true)
        }
    }
}