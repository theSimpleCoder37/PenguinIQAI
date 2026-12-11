package com.penguiniq.ai.ui.state

import com.penguiniq.ai.net.PhaseContext

/**
 * Minimum time one phase label stays on screen before the next may replace it.
 *
 * Why this exists (device-verified): `RealFacade` emits `UNDERSTANDING` and
 * `SEARCHING_TEXTBOOK` back-to-back with **no suspension point between them**.
 * Both writes land inside the same Compose frame, the state coalesces, and the
 * first label is never rasterised. That is the "sirf ek phase text dikhta hai"
 * symptom reported from the Exercise Maker recording: "Collecting chapter 9
 * concepts…" was the only visible phase for ~15 s of a ~20 s capture.
 *
 * A ~0.65 s dwell makes each emitted step perceptible without inventing work
 * or delaying content: the first token still clears the label immediately.
 */
const val MIN_PHASE_DWELL_MS: Long = 650L

/**
 * Ordered, minimum-dwell gate for generation phase labels. Pure +
 * JVM-testable (no Compose, no coroutines, no wall clock of its own).
 *
 * Rules:
 *  - FIFO, never latest-wins: `UNDERSTANDING -> SEARCHING_TEXTBOOK -> DRAFTING`
 *    must keep its order.
 *  - A phase publishes only once the previous one has been visible for
 *    [minDwellMs]; until then it waits in the queue.
 *  - Adjacent duplicates collapse (a re-emitted phase is not re-shown).
 *  - [clear] is total: nothing queued may publish afterwards. This is what
 *    first-token / terminal / cancel / tool-switch call.
 */
class PhaseQueue(private val minDwellMs: Long = MIN_PHASE_DWELL_MS) {

    private val pending = ArrayDeque<PhaseContext>()

    /** The phase currently on screen (null = no label). */
    var current: PhaseContext? = null
        private set

    private var currentAtMs: Long = 0L

    /** How many phases are waiting behind [current]. Test seam. */
    val pendingCount: Int get() = pending.size

    /**
     * Queues [context] for display. Returns true when it is due right now
     * (caller should call [publishDue] immediately); false when it must wait.
     */
    fun enqueue(context: PhaseContext, nowMs: Long): Boolean {
        if (pending.isNotEmpty()) {
            if (pending.last().sameStep(context)) return false
        } else if (current != null && current.sameStep(context)) {
            return false
        }
        pending.addLast(context)
        return dueDelayMs(nowMs) == 0L
    }

    /**
     * 0 when the head of the queue may publish now, otherwise the remaining
     * wait in ms. 0 for an empty queue (nothing to wait for).
     */
    fun dueDelayMs(nowMs: Long): Long {
        if (pending.isEmpty()) return 0L
        current ?: return 0L
        val elapsed = nowMs - currentAtMs
        return (minDwellMs - elapsed).coerceAtLeast(0L)
    }

    /** Publishes the head when due, else null. */
    fun publishDue(nowMs: Long): PhaseContext? {
        if (pending.isEmpty()) return null
        if (dueDelayMs(nowMs) > 0L) return null
        val next = pending.removeFirst()
        current = next
        currentAtMs = nowMs
        return next
    }

    /** Drops the visible label and everything queued. */
    fun clear() {
        pending.clear()
        current = null
        currentAtMs = 0L
    }
}

/** Same step + same context payload: nothing new to show. */
private fun PhaseContext?.sameStep(other: PhaseContext): Boolean {
    if (this == null) return false
    return phase == other.phase &&
        tool == other.tool &&
        chapterNo == other.chapterNo &&
        questionCount == other.questionCount &&
        imageAttached == other.imageAttached
}
