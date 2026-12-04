package com.penguiniq.ai

import com.penguiniq.ai.ui.state.LatestWriteGate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** F-02 regression: superseded persistence snapshots must not win. */
class LatestWriteGateTest {

    @Test
    fun stale_ticket_is_skipped_before_write() = runBlocking {
        val gate = LatestWriteGate()
        val writes = mutableListOf<String>()
        val stale = gate.next()
        val latest = gate.next()

        gate.commitIfLatest(stale) { writes += "stale" }
        gate.commitIfLatest(latest) { writes += "latest" }

        assertEquals(listOf("latest"), writes)
    }

    @Test
    fun older_in_flight_write_cannot_finish_after_latest() = runBlocking {
        val gate = LatestWriteGate()
        val writes = mutableListOf<String>()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()

        val firstTicket = gate.next()
        val first = launch(Dispatchers.Default) {
            gate.commitIfLatest(firstTicket) {
                started.complete(Unit)
                release.await()
                writes += "first"
            }
        }
        started.await()

        val secondTicket = gate.next()
        val second = launch(Dispatchers.Default) {
            gate.commitIfLatest(secondTicket) { writes += "second" }
        }

        release.complete(Unit)
        first.join()
        second.join()

        // The old snapshot may already be mid-transaction, so it can land,
        // but the newer snapshot is always committed last.
        assertEquals("second", writes.last())
    }

    @Test
    fun serialized_delete_waits_for_in_flight_snapshot() = runBlocking {
        val gate = LatestWriteGate()
        val order = mutableListOf<String>()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()

        val saveTicket = gate.next()
        val save = launch(Dispatchers.Default) {
            gate.commitIfLatest(saveTicket) {
                started.complete(Unit)
                release.await()
                order += "save"
            }
        }
        started.await()

        // A delete is not a snapshot: it must run, but only after the save it
        // would otherwise race with.
        gate.next()
        val delete = launch(Dispatchers.Default) {
            gate.runSerialized { order += "delete" }
        }
        release.complete(Unit)
        save.join()
        delete.join()

        assertEquals(listOf("save", "delete"), order)
    }
}
