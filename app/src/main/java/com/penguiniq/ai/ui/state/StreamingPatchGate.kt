package com.penguiniq.ai.ui.state

import com.penguiniq.ai.ui.markdown.STREAM_CARET

/*
 * P0 streaming patch coalescing.
 *
 * The previous collector throttled with System.currentTimeMillis() AFTER
 * building the argument (`full + "▎"`), so every skipped patch still
 * allocated the whole answer. This gate is checked first; callers build the
 * visible String only when tryEmit() returns true.
 *
 * 16 ms is a 60 Hz upper bound. The renderer samples the latest state on the
 * display vsync (withFrameNanos), so a slower display simply coalesces more
 * than one state snapshot into one painted frame.
 */

/** Upper bound between streamed UI snapshots. */
internal const val STREAM_PATCH_MIN_INTERVAL_MS: Long = 16L

private const val STREAM_PATCH_MIN_INTERVAL_NANOS: Long = STREAM_PATCH_MIN_INTERVAL_MS * 1_000_000L

/** Latest-wins throttle for streamed state snapshots. Not thread-safe; one stream owns one instance. */
internal class StreamingPatchGate(
    private val minIntervalNanos: Long = STREAM_PATCH_MIN_INTERVAL_NANOS,
) {
    private var lastEmitNanos: Long? = null

    /**
     * Returns true when a snapshot should be emitted. On true the gate records
     * [nowNanos] as the emission time; on false nothing is allocated.
     */
    fun tryEmit(nowNanos: Long, force: Boolean = false): Boolean {
        val last = lastEmitNanos
        if (!force && last != null && nowNanos - last < minIntervalNanos) return false
        lastEmitNanos = nowNanos
        return true
    }

    /** Terminal paths can stamp the final emission without emitting a caret patch first. */
    fun markEmitted(nowNanos: Long) {
        lastEmitNanos = nowNanos
    }
}

/**
 * Builds the one String that is stored in AppUiState. Called only after the
 * gate accepts, so a skipped patch never allocates a full-answer copy.
 */
internal fun buildStreamingPatch(source: CharSequence, caret: Boolean): String {
    if (!caret) return source.toString()
    val out = StringBuilder(source.length + STREAM_CARET.length)
    out.append(source)
    out.append(STREAM_CARET)
    return out.toString()
}