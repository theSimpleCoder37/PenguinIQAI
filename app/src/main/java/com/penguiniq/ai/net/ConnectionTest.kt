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

/**
 * Batch 2 (#8): simple cooldown gate for the chat Send action. Streaming
 * guard already blocks concurrent sends; this catches the post-completion
 * rapid-retry case (user taps Send, it fails/completes, they tap again
 * within a second) which would otherwise fire two API calls back-to-back.
 *
 * Default window: 1 second. Measured from the moment a send was *accepted*
 * (not from when the stream finished), so a slow stream does not eat into
 * the next send's budget — the user just waits 1s from their last tap.
 */
class SendCooldown(
    private val cooldownMs: Long = 1_000L,
) {
    private var lastSendMs: Long = Long.MIN_VALUE

    /**
     * Returns true when a send may proceed (records the attempt). False when
     * the previous accepted send was less than [cooldownMs] ago.
     */
    fun tryAcquire(nowMs: Long): Boolean {
        if (lastSendMs != Long.MIN_VALUE && nowMs - lastSendMs < cooldownMs) return false
        lastSendMs = nowMs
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
        "Key works, but its request limit is over. Wait for it to reset or try a different key."
    is NetworkFailure.Timeout ->
        "Google's server didn't respond. Try again in a bit."
    is NetworkFailure.Unknown ->
        if (f.httpStatus != null && f.httpStatus in 500..599) {
            "Google's servers are busy right now. Try again in a bit."
        } else {
            "Google's server didn't respond. Try again in a bit."
        }
    else -> friendlyMessage(f) ?: "Google's server didn't respond. Try again in a bit."
}
