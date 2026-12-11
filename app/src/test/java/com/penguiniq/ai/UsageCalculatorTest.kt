package com.penguiniq.ai

import com.penguiniq.ai.net.DailyUsage
import com.penguiniq.ai.net.UsageCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Batch 5A — pure-JVM tests for the counter state machine.
 * No DataStore, no Compose, no Android — fast, deterministic.
 */
class UsageCalculatorTest {

    private fun calcAt(isoInstant: String): UsageCalculator {
        val instant = Instant.parse(isoInstant)
        return UsageCalculator(clock = { instant })
    }

    // ---- todayPt: PT date correctness ----

    @Test
    fun todayPt_returns_pt_date_for_utc_noon() {
        // 2026-11-14T20:00:00Z = 12:00 PST (UTC-8)
        assertEquals("2026-11-14", calcAt("2026-11-14T20:00:00Z").todayPt())
    }

    @Test
    fun todayPt_rolls_back_at_pt_midnight() {
        // 2026-11-14T07:59:59Z = 2026-11-13 23:59:59 PST (still the 13th)
        assertEquals("2026-11-13", calcAt("2026-11-14T07:59:59Z").todayPt())
        // 2026-11-14T08:00:01Z = 2026-11-14 00:00:01 PST (the 14th)
        assertEquals("2026-11-14", calcAt("2026-11-14T08:00:01Z").todayPt())
    }

    // ---- next: increment math and rollover ----

    @Test
    fun next_first_increment_starts_at_1() {
        val calc = calcAt("2026-11-14T20:00:00Z")
        val next = calc.next(current = null, isGeneration = true)
        assertEquals("2026-11-14", next.datePt)
        assertEquals(1, next.generationCount)
        assertEquals(0, next.embeddingCount)
    }

    @Test
    fun next_same_day_preserves_other_counter() {
        val calc = calcAt("2026-11-14T20:00:00Z")
        val prev = DailyUsage("2026-11-14", generationCount = 5, embeddingCount = 3)
        val next = calc.next(prev, isGeneration = true)
        assertEquals(6, next.generationCount)
        assertEquals(3, next.embeddingCount)
    }

    @Test
    fun next_same_day_embed_preserves_generation() {
        val calc = calcAt("2026-11-14T20:00:00Z")
        val prev = DailyUsage("2026-11-14", generationCount = 2, embeddingCount = 7)
        val next = calc.next(prev, isGeneration = false)
        assertEquals(2, next.generationCount)
        assertEquals(8, next.embeddingCount)
    }

    @Test
    fun next_rollover_resets_both_counters() {
        val calc = calcAt("2026-11-14T20:00:00Z")
        val yesterday = DailyUsage("2026-11-13", generationCount = 400, embeddingCount = 800)
        val next = calc.next(yesterday, isGeneration = true)
        assertEquals("2026-11-14", next.datePt)
        assertEquals(1, next.generationCount)
        assertEquals(0, next.embeddingCount)
    }

    @Test
    fun next_clock_backwards_resets() {
        // Stored date is 2026-11-14, but clock says 13th (user changed time).
        // Both counters reset to today's 1/0 — the counter stays usable.
        val calc = calcAt("2026-11-13T20:00:00Z")
        val futureStored = DailyUsage("2026-11-14", generationCount = 50, embeddingCount = 30)
        val next = calc.next(futureStored, isGeneration = true)
        assertEquals("2026-11-13", next.datePt)
        assertEquals(1, next.generationCount)
        assertEquals(0, next.embeddingCount)
    }

    @Test
    fun next_counts_not_clamped_to_any_limit() {
        // Real retries can exceed the RPD; the counter must show truth.
        val calc = calcAt("2026-11-14T20:00:00Z")
        val prev = DailyUsage("2026-11-14", generationCount = 499, embeddingCount = 999)
        val next = calc.next(prev, isGeneration = true)
        assertEquals(500, next.generationCount)
        assertEquals(999, next.embeddingCount)
        val over = calc.next(next, isGeneration = true)
        assertEquals(501, over.generationCount)
    }

    // ---- DST: date must stay correct across both transitions ----

    @Test
    fun next_dst_spring_forward() {
        // DST spring-forward: 2026-03-08 (2am PST -> 3am PDT). The LOCAL DATE
        // is unchanged; LocalDate.ofInstant handles it correctly.
        assertEquals("2026-03-08", calcAt("2026-03-08T09:59:00Z").todayPt())
        assertEquals("2026-03-08", calcAt("2026-03-08T10:01:00Z").todayPt())
    }

    @Test
    fun next_dst_fall_back() {
        // DST fall-back: 2026-11-01 (2am PDT -> 1am PST). Date unchanged.
        assertEquals("2026-11-01", calcAt("2026-11-01T08:30:00Z").todayPt())
        assertEquals("2026-11-01", calcAt("2026-11-01T09:30:00Z").todayPt())
    }

    // ---- secondsUntilReset ----

    @Test
    fun secondsUntilReset_is_non_negative_and_under_a_day() {
        val calc = calcAt("2026-11-14T20:00:00Z")
        val s = calc.secondsUntilReset()
        assertTrue("must be >= 0, got $s", s >= 0)
        assertTrue("must be <= 24h, got $s", s <= 24 * 3600 + 60)
    }

    @Test
    fun secondsUntilReset_approaches_zero_at_midnight() {
        // 2026-11-14T07:59:00Z = 23:59:00 PST (1 minute before reset)
        val calc = calcAt("2026-11-14T07:59:00Z")
        val s = calc.secondsUntilReset()
        assertTrue("should be ~60s, got $s", s in 1..120)
    }

    // ---- Batch 5A UI: formatResetLabel (Settings sheet countdown) ----

    @Test
    fun formatResetLabel_handles_all_boundaries() {
        assertEquals("Resets soon", UsageCalculator.formatResetLabel(0L))
        assertEquals("Resets soon", UsageCalculator.formatResetLabel(-5L))
        assertEquals("Resets in < 1 min", UsageCalculator.formatResetLabel(30L))
        assertEquals("Resets in 5 min", UsageCalculator.formatResetLabel(300L))
        assertEquals("Resets in 59 min", UsageCalculator.formatResetLabel(3_599L))
        assertEquals("Resets in 1 hour", UsageCalculator.formatResetLabel(3_600L))
        assertEquals("Resets in 1 hour", UsageCalculator.formatResetLabel(7_199L))
        assertEquals("Resets in ~5 hours", UsageCalculator.formatResetLabel(18_000L))
        assertEquals("Resets in > 1 day", UsageCalculator.formatResetLabel(90_000L))
    }

    @Test
    fun formatResetLabel_typical_case() {
        // 14 hours = 50,400 seconds
        assertEquals("Resets in ~14 hours", UsageCalculator.formatResetLabel(50_400L))
    }
}