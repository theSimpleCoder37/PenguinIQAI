package com.penguiniq.ai.net

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/*
 * Batch 5A — daily Gemini usage tracking (per-model RPD).
 *
 * Google's free-tier quotas are enforced PER MODEL:
 *   - gemini-3.5-flash-lite (generation + vision): 500 RPD
 *   - gemini-embedding-2  (query embeddings):    1000 RPD
 * Both reset at PT midnight (America/Los_Angeles). Not UTC, not local time.
 *
 * Persistence is DataStore-backed (separate file `penguiniq_usage`) so the
 * counter survives process death. Counting happens inside GeminiClient at
 * the actual HTTP call site, so retries naturally count and missing-key
 * requests do NOT count.
 */

private val Context.usageDataStore by preferencesDataStore(name = "penguiniq_usage")

/** Snapshot of today's PT usage counters. */
data class DailyUsage(
    val datePt: String,          // ISO "2026-11-14"
    val generationCount: Int,
    val embeddingCount: Int,
)

/**
 * Pure state machine for counter math — no I/O, JVM-testable. Handles PT
 * rollover, DST transitions, and clock-backwards edge cases.
 */
class UsageCalculator(
    private val clock: () -> Instant = Instant::now,
) {
    companion object {
        /** Fixed zone — Google's free-tier reset reference. */
        val PT_ZONE: ZoneId = ZoneId.of("America/Los_Angeles")

        /**
         * Batch 5A UI: friendly countdown for the Settings sheet. Pure, so
         * tests can pin every boundary. Never reports negative durations.
         */
        fun formatResetLabel(secs: Long): String = when {
            secs <= 0L -> "Resets soon"
            secs < 60L -> "Resets in < 1 min"
            secs < 3600L -> "Resets in ${secs / 60} min"
            secs < 7200L -> "Resets in 1 hour"
            secs < 86400L -> "Resets in ~${secs / 3600} hours"
            else -> "Resets in > 1 day"
        }
    }

    /** Today's date in PT (ISO-8601). Safe across DST and clock changes. */
    fun todayPt(): String = LocalDate.ofInstant(clock(), PT_ZONE).toString()

    /**
     * Given the previous snapshot (or null on cold start) and which counter
     * fired, returns the next snapshot. When the stored date differs from
     * today PT — either a normal rollover (new day) or a clock-backwards
     * anomaly — both counters reset to 0 and today becomes the new anchor.
     * Counts are NOT clamped to a limit so retries that exceed the RPD stay
     * visible ("501/500" is honest; silencing to "500/500" hides overage).
     */
    fun next(current: DailyUsage?, isGeneration: Boolean): DailyUsage {
        val today = todayPt()
        val base = if (current == null || current.datePt != today) {
            DailyUsage(datePt = today, generationCount = 0, embeddingCount = 0)
        } else current

        return if (isGeneration) {
            base.copy(generationCount = base.generationCount + 1)
        } else {
            base.copy(embeddingCount = base.embeddingCount + 1)
        }
    }

    /** Seconds until next PT midnight. Always >= 0. */
    fun secondsUntilReset(): Long {
        val now = clock()
        val today = LocalDate.ofInstant(now, PT_ZONE)
        val nextMidnight = today.plusDays(1).atStartOfDay(PT_ZONE).toInstant()
        return maxOf(0L, ChronoUnit.SECONDS.between(now, nextMidnight))
    }
}

/**
 * DataStore-backed daily counter. Thread-safe (Mutex) so concurrent streams
 * cannot race the increment. `usage` always reports a fresh snapshot — when
 * the stored date is stale it returns 0/0 without needing a write.
 */
class UsageTracker(
    private val dataStore: DataStore<Preferences>,
    val calculator: UsageCalculator = UsageCalculator(),
) {
    private object Keys {
        val DATE = stringPreferencesKey("datePt")
        val GEN = intPreferencesKey("generationCount")
        val EMB = intPreferencesKey("embeddingCount")
    }

    private val mutex = Mutex()

    /** Live view of today's counters (auto-resets on PT midnight). */
    val usage: Flow<DailyUsage> = dataStore.data.map { prefs ->
        val stored = DailyUsage(
            datePt = prefs[Keys.DATE] ?: "",
            generationCount = prefs[Keys.GEN] ?: 0,
            embeddingCount = prefs[Keys.EMB] ?: 0,
        )
        val today = calculator.todayPt()
        if (stored.datePt != today) {
            DailyUsage(today, 0, 0)
        } else stored
    }

    /** Increment generation counter (called once per real generate/vision call). */
    suspend fun incrementGeneration() = mutex.withLock {
        dataStore.edit { prefs ->
            val current = DailyUsage(
                datePt = prefs[Keys.DATE] ?: "",
                generationCount = prefs[Keys.GEN] ?: 0,
                embeddingCount = prefs[Keys.EMB] ?: 0,
            )
            val next = calculator.next(current, isGeneration = true)
            prefs[Keys.DATE] = next.datePt
            prefs[Keys.GEN] = next.generationCount
            prefs[Keys.EMB] = next.embeddingCount
        }
    }

    /** Increment embedding counter (called once per real embed call). */
    suspend fun incrementEmbedding() = mutex.withLock {
        dataStore.edit { prefs ->
            val current = DailyUsage(
                datePt = prefs[Keys.DATE] ?: "",
                generationCount = prefs[Keys.GEN] ?: 0,
                embeddingCount = prefs[Keys.EMB] ?: 0,
            )
            val next = calculator.next(current, isGeneration = false)
            prefs[Keys.DATE] = next.datePt
            prefs[Keys.GEN] = next.generationCount
            prefs[Keys.EMB] = next.embeddingCount
        }
    }

    companion object {
        /** Convenience factory using the app's DataStore file. */
        fun create(context: Context): UsageTracker =
            UsageTracker(context.applicationContext.usageDataStore)
    }
}