package com.penguiniq.ai

import com.penguiniq.ai.data.Message
import com.penguiniq.ai.data.MessageRole
import com.penguiniq.ai.data.MessageStatus
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.ui.state.AppUiState
import com.penguiniq.ai.ui.state.MIGRATION_1_2
import com.penguiniq.ai.ui.state.MIGRATION_2_3
import com.penguiniq.ai.ui.state.MIGRATION_3_4
import com.penguiniq.ai.ui.state.MessageEntity
import com.penguiniq.ai.ui.state.SessionEntity
import com.penguiniq.ai.ui.state.mapSession
import com.penguiniq.ai.ui.state.toEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 11R T-status — persisted completion statuses: Message defaults,
 * entity round-trip, legacy rows (pre-v3/v4 columns) read as COMPLETE,
 * unknown ordinals guard to COMPLETE, migration chain 1→4, and the
 * exercise-status selector.
 */
class Phase11RStatusTest {

    @Test
    fun message_defaults_to_complete() {
        val m = Message(role = MessageRole.AI, text = "hi")
        assertEquals(MessageStatus.COMPLETE, m.status)
    }

    @Test
    fun migration_chain_versions() {
        assertEquals(1, MIGRATION_1_2.startVersion)
        assertEquals(2, MIGRATION_1_2.endVersion)
        assertEquals(2, MIGRATION_2_3.startVersion)
        assertEquals(3, MIGRATION_2_3.endVersion)
        assertEquals(3, MIGRATION_3_4.startVersion)
        assertEquals(4, MIGRATION_3_4.endVersion)
    }

    @Test
    fun status_round_trips_through_entities() {
        for (s in MessageStatus.entries) {
            val session = Session(
                id = "s1",
                tool = Tool.ANSWER,
                title = "t",
                ts = 1L,
                subject = "Physics",
                chapter = null,
                messages = listOf(Message(MessageRole.AI, "x", status = s)),
                exerciseStatus = s,
            )
            val entity = session.toEntity()
            val back = mapSession(entity, listOf(MessageEntity("s1", 0, "ai", "x", null, null, s.ordinal)))!!
            assertEquals(s, back.messages[0].status)
            assertEquals(s, back.exerciseStatus)
        }
    }

    @Test
    fun legacy_rows_read_as_complete() {
        // Pre-v3 message rows (status default 0) and pre-v4 session rows
        // (exerciseStatus default 0) surface as COMPLETE.
        val session = Session(
            id = "s1",
            tool = Tool.ANSWER,
            title = "t",
            ts = 1L,
            subject = "Physics",
            chapter = null,
            messages = listOf(Message(MessageRole.AI, "partial?")),
        )
        val back = mapSession(
            session.toEntity().copy(exerciseStatus = 0),
            listOf(MessageEntity("s1", 0, "ai", "partial?", null, null)),
        )!!
        assertEquals(MessageStatus.COMPLETE, back.messages[0].status)
        assertEquals(MessageStatus.COMPLETE, back.exerciseStatus)
    }

    @Test
    fun unknown_ordinals_guard_to_complete() {
        val back = mapSession(
            SessionEntity("s1", "answer", "t", 1L, "Physics", null, "", null, 99),
            listOf(MessageEntity("s1", 0, "ai", "x", null, null, 99)),
        )!!
        assertEquals(MessageStatus.COMPLETE, back.messages[0].status)
        assertEquals(MessageStatus.COMPLETE, back.exerciseStatus)
    }

    @Test
    fun interrupted_and_error_persist_distinctly() {
        val back = mapSession(
            SessionEntity("s1", "answer", "t", 1L, "Physics", null, "ex", null, 1),
            listOf(
                MessageEntity("s1", 0, "user", "q", null, null, 0),
                MessageEntity("s1", 1, "ai", "partial", null, null, 1),
            ),
        )!!
        assertEquals(MessageStatus.COMPLETE, back.messages[0].status)
        assertEquals(MessageStatus.INTERRUPTED, back.messages[1].status)
        assertEquals(MessageStatus.INTERRUPTED, back.exerciseStatus)
    }

    @Test
    fun exercise_status_selector_follows_filters() {
        val state = AppUiState(
            subject = "Physics",
            chapter = "Optics",
            sessions = mapOf(
                Tool.EXERCISE to listOf(
                    Session(
                        id = "e1",
                        tool = Tool.EXERCISE,
                        title = "t",
                        ts = 1L,
                        subject = "Physics",
                        chapter = "Optics",
                        exercise = "Q1",
                        exerciseStatus = MessageStatus.INTERRUPTED,
                    ),
                ),
            ),
            activeId = mapOf(Tool.EXERCISE to "e1"),
        )
        assertEquals(
            MessageStatus.INTERRUPTED,
            state.activeExerciseStatus(Tool.EXERCISE, "Physics", "Optics"),
        )
        // Stale chapter filter -> no status leak.
        assertEquals(
            MessageStatus.COMPLETE,
            state.activeExerciseStatus(Tool.EXERCISE, "Physics", "Other"),
        )
        assertTrue(state.activeExercise(Tool.EXERCISE, "Physics", "Other").isEmpty())
    }
}
