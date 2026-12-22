package com.penguiniq.ai.net

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.first
import java.time.Instant

/*
 * Gemini waterfall model health (persisted, key-scoped).
 *
 * Remembers, per API key (SHA-256 hash prefix only - the key itself is
 * never stored) and per generation model:
 * - exhausted: daily quota (429 RPD) used up until next PT midnight;
 * - cooldown: server busy (503) for ~10 minutes;
 * - missing: model not found for this key, long skip.
 * Entries reset automatically at Pacific midnight via the calculator.
 * A successful call clears the model's entry.
 */

private val Context.modelHealthDataStore by preferencesDataStore(name = "penguiniq_model_health")

/** One model's health windows (epoch millis; 0 = inactive). */
data class ModelHealth(
    val exhaustedUntilMs: Long = 0L,
    val cooldownUntilMs: Long = 0L,
    val missingUntilMs: Long = 0L,
) {
    fun isUnavailable(nowMs: Long): Boolean =
        exhaustedUntilMs > nowMs || cooldownUntilMs > nowMs || missingUntilMs > nowMs
}

/** Stable scope id for one API key: truncated SHA-256 hex (never the key). */
fun apiKeyScopeId(apiKey: String): String = sha256Hex(apiKey.trim()).take(16)

/** Pure health-window math, JVM-testable. */
object ModelHealthCalculator {
    const val BUSY_COOLDOWN_MS = 10L * 60L * 1000L
    const val MISSING_SKIP_MS = 24L * 60L * 60L * 1000L

    fun nextPtMidnightMs(nowMs: Long): Long =
        UsageCalculator.nextPtMidnight(Instant.ofEpochMilli(nowMs)).toEpochMilli()

    fun exhaustedUntil(nowMs: Long): Long = nextPtMidnightMs(nowMs)
    fun cooldownUntil(nowMs: Long): Long = nowMs + BUSY_COOLDOWN_MS
    fun missingUntil(nowMs: Long): Long = nowMs + MISSING_SKIP_MS
}

interface ModelHealthStore {
    suspend fun healthFor(scopeId: String, model: String): ModelHealth
    suspend fun markExhausted(scopeId: String, model: String, nowMs: Long)
    suspend fun markCooldown(scopeId: String, model: String, nowMs: Long)
    suspend fun markMissing(scopeId: String, model: String, nowMs: Long)
    suspend fun clear(scopeId: String, model: String)
}

/** In-memory store for tests and as a safe no-disk fallback. */
class InMemoryModelHealthStore : ModelHealthStore {
    private val mutex = Mutex()
    private val entries = mutableMapOf<String, ModelHealth>()

    private fun id(scopeId: String, model: String) = "$scopeId|$model"

    override suspend fun healthFor(scopeId: String, model: String): ModelHealth =
        mutex.withLock {
            val found = entries[id(scopeId, model)] ?: ModelHealth()
            // PT-midnight rollover clears stale windows lazily on read.
            if (found.exhaustedUntilMs > 0 && found.exhaustedUntilMs <= System.currentTimeMillis()) {
                found.copy(exhaustedUntilMs = 0L)
            } else {
                found
            }
        }

    override suspend fun markExhausted(scopeId: String, model: String, nowMs: Long) {
        mutex.withLock {
            val cur = entries[id(scopeId, model)] ?: ModelHealth()
            entries[id(scopeId, model)] = cur.copy(
                exhaustedUntilMs = ModelHealthCalculator.exhaustedUntil(nowMs),
            )
        }
    }

    override suspend fun markCooldown(scopeId: String, model: String, nowMs: Long) {
        mutex.withLock {
            val cur = entries[id(scopeId, model)] ?: ModelHealth()
            entries[id(scopeId, model)] = cur.copy(
                cooldownUntilMs = ModelHealthCalculator.cooldownUntil(nowMs),
            )
        }
    }

    override suspend fun markMissing(scopeId: String, model: String, nowMs: Long) {
        mutex.withLock {
            val cur = entries[id(scopeId, model)] ?: ModelHealth()
            entries[id(scopeId, model)] = cur.copy(
                missingUntilMs = ModelHealthCalculator.missingUntil(nowMs),
            )
        }
    }

    override suspend fun clear(scopeId: String, model: String) {
        mutex.withLock { entries.remove(id(scopeId, model)) }
    }
}

/** DataStore-backed store (separate file so usage prefs stay untouched). */
class DataStoreModelHealthStore(
    private val dataStore: androidx.datastore.core.DataStore<Preferences>,
) : ModelHealthStore {
    private object Keys {
        fun exhausted(scopeId: String, model: String) =
            longPreferencesKey("exh.$scopeId.$model")
        fun cooldown(scopeId: String, model: String) =
            longPreferencesKey("cool.$scopeId.$model")
        fun missing(scopeId: String, model: String) =
            longPreferencesKey("miss.$scopeId.$model")
    }

    private val mutex = Mutex()

    override suspend fun healthFor(scopeId: String, model: String): ModelHealth {
        val prefs = dataStore.data.first()
        return ModelHealth(
            exhaustedUntilMs = prefs[Keys.exhausted(scopeId, model)] ?: 0L,
            cooldownUntilMs = prefs[Keys.cooldown(scopeId, model)] ?: 0L,
            missingUntilMs = prefs[Keys.missing(scopeId, model)] ?: 0L,
        )
    }

    override suspend fun markExhausted(scopeId: String, model: String, nowMs: Long) {
        mutex.withLock {
            dataStore.edit { it[Keys.exhausted(scopeId, model)] = ModelHealthCalculator.exhaustedUntil(nowMs) }
        }
    }

    override suspend fun markCooldown(scopeId: String, model: String, nowMs: Long) {
        mutex.withLock {
            dataStore.edit { it[Keys.cooldown(scopeId, model)] = ModelHealthCalculator.cooldownUntil(nowMs) }
        }
    }

    override suspend fun markMissing(scopeId: String, model: String, nowMs: Long) {
        mutex.withLock {
            dataStore.edit { it[Keys.missing(scopeId, model)] = ModelHealthCalculator.missingUntil(nowMs) }
        }
    }

    override suspend fun clear(scopeId: String, model: String) {
        mutex.withLock {
            dataStore.edit {
                it.remove(Keys.exhausted(scopeId, model))
                it.remove(Keys.cooldown(scopeId, model))
                it.remove(Keys.missing(scopeId, model))
            }
        }
    }

    companion object {
        fun create(context: Context): DataStoreModelHealthStore =
            DataStoreModelHealthStore(context.applicationContext.modelHealthDataStore)
    }
}

