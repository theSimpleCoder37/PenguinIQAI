package com.penguiniq.ai.ui.state

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * F-02 — serialises persistence writes and drops superseded snapshots.
 *
 * State mutations update [_uiState] synchronously but persistence runs in
 * viewModelScope. Two writes can therefore overlap and the slower one can
 * finish last, resurrecting an older draft or session list. Callers obtain a
 * sequence with [next] at capture time; the actual write only runs when that
 * sequence is still the newest one. The mutex also guarantees a single writer
 * for Room, so snapshots cannot interleave their delete/upsert steps.
 */
internal class LatestWriteGate {
    private val sequence = AtomicLong(0L)
    private val mutex = Mutex()

    /** Capture a monotonically increasing ticket before launching the write. */
    fun next(): Long = sequence.incrementAndGet()

    /** Runs [block] only when [ticket] is still current, serialised with peers. */
    suspend fun commitIfLatest(ticket: Long, block: suspend () -> Unit) {
        mutex.withLock {
            if (ticket == sequence.get()) block()
        }
    }

    /**
     * Runs an operation that must not be dropped (a delete/clear), but still
     * serialises behind in-flight snapshots so an older save cannot follow it.
     */
    suspend fun runSerialized(block: suspend () -> Unit) {
        mutex.withLock { block() }
    }
}
