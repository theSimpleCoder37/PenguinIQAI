package com.penguiniq.ai.net

/*
 * Phase 7 — Test Connection helpers (pure Kotlin, JVM-tested).
 *
 * The ViewModel owns the coroutine job; the policy here stays unit-pinned:
 * single flight (a running press is ignored) + 3 s cooldown after any
 * attempt, and the §8 outcome copy (key material never displayed or logged).
 */

/** Single-flight + cooldown gate for the Settings "Test Connection" button. */
class ConnectionTestGate(
    private val cooldownMs: Long = 3_000L,
) {
    private var lastAttemptMs: Long = Long.MIN_VALUE

    /**
     * Returns true when a new attempt may start (records the attempt).
     * False when another attempt is running or the cooldown has not elapsed.
     */
    fun tryAcquire(nowMs: Long, running: Boolean): Boolean {
        if (running) return false
        if (lastAttemptMs != Long.MIN_VALUE && nowMs - lastAttemptMs < cooldownMs) return false
        lastAttemptMs = nowMs
        return true
    }
}

/** Status copy for a Test Connection terminal failure (success has its own string). */
fun connectionTestMessage(f: NetworkFailure): String = when (f) {
    is NetworkFailure.MissingApiKey ->
        "Add your Gemini API key first — open Settings and paste your key."
    is NetworkFailure.Unauthorized, is NetworkFailure.Forbidden ->
        "This key isn't valid. Check it or make a new one at aistudio.google.com."
    is NetworkFailure.Offline, is NetworkFailure.Dns ->
        "No internet — connect and try again."
    is NetworkFailure.RateLimited, is NetworkFailure.QuotaExceeded ->
        "Key works, but its daily limit is over. Wait for reset or use another key."
    is NetworkFailure.Timeout, is NetworkFailure.Unknown ->
        "Google's server didn't respond. Try again in a bit."
    else -> friendlyMessage(f) ?: "Google's server didn't respond. Try again in a bit."
}
