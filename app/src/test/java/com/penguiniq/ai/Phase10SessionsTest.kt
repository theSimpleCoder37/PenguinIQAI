package com.penguiniq.ai

import com.penguiniq.ai.data.Message
import com.penguiniq.ai.data.MessageRole
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.ui.state.AppUiState
import com.penguiniq.ai.ui.state.MIGRATION_1_2
import com.penguiniq.ai.ui.state.MessageEntity
import com.penguiniq.ai.ui.state.PendingDelete
import com.penguiniq.ai.ui.state.SessionEntity
import com.penguiniq.ai.ui.state.combineSessions
import com.penguiniq.ai.ui.state.decodeCitations
import com.penguiniq.ai.ui.state.encodeCitations
import com.penguiniq.ai.ui.state.mapSession
import com.penguiniq.ai.ui.state.toEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Phase 10 — sessions/history robustness: mapping guards, orphan drops,
 * pending-transience, entity round-trip, migration identity + exported
 * schema check, delete-dialog state contract.
 */
class Phase10SessionsTest {

    private fun sessionRow(
        id: String = "s1",
        tool: String = "answer",
        title: String = "t",
        ts: Long = 1000L,
        buddyState: String? = null,
    ) = SessionEntity(id, tool, title, ts, "Physics", null, "", buddyState)

    private fun msgRow(sessionId: String = "s1", idx: Int = 0, role: String = "user", text: String = "hi") =
        MessageEntity(sessionId, idx, role, text, null, null)

    @Test
    fun blank_title_falls_back() {
        assertEquals("Chat", mapSession(sessionRow(title = "  "), emptyList())!!.title)
        assertEquals("t", mapSession(sessionRow(), emptyList())!!.title)
    }

    @Test
    fun unknown_tool_skipped() {
        val combined = combineSessions(listOf(sessionRow(tool = "nope")), emptyList())
        assertTrue(combined.isEmpty())
        val kept = combineSessions(listOf(sessionRow(tool = "buddy")), emptyList())
        assertEquals(1, kept[Tool.BUDDY]!!.size)
    }

    @Test
    fun orphan_messages_dropped() {
        val combined = combineSessions(
            listOf(sessionRow(id = "s1")),
            listOf(msgRow("s1", 0, "user", "hello"), msgRow("ghost", 0, "user", "orphan")),
        )
        val session = combined[Tool.ANSWER]!!.single()
        assertEquals(1, session.messages.size)
        assertEquals("hello", session.messages[0].text)
    }

    @Test
    fun nonpositive_ts_falls_back_to_now() {
        val before = System.currentTimeMillis()
        val zero = mapSession(sessionRow(ts = 0), emptyList())!!
        val neg = mapSession(sessionRow(ts = -50), emptyList())!!
        assertTrue(zero.ts >= before)
        assertTrue(neg.ts >= before)
        assertEquals(1000L, mapSession(sessionRow(ts = 1000L), emptyList())!!.ts)
    }

    @Test
    fun pending_never_restored_from_room() {
        // Message rows carry no pending/error columns by design; reloads are
        // always settled (mid-stream kills reopen as normal bubbles).
        val session = mapSession(
            sessionRow(),
            listOf(msgRow("s1", 0, "user", "q"), msgRow("s1", 1, "ai", "partial")),
        )!!
        assertFalse(session.messages[1].pending)
        assertNull(session.messages[1].error)
    }

    @Test
    fun image_path_round_trip() {
        val row = MessageEntity("s1", 0, "user", "", "pic.jpg", "/files/attachments/pic.jpg")
        val session = mapSession(sessionRow(), listOf(row))!!
        assertEquals("pic.jpg", session.messages[0].image!!.name)
        assertEquals("/files/attachments/pic.jpg", session.messages[0].image!!.uri)
    }

    @Test
    fun entity_round_trip_keeps_buddy_snapshot() {
        val session = com.penguiniq.ai.data.Session(
            id = "b1", tool = Tool.BUDDY, title = "t", ts = 1000L,
            subject = "Physics", chapter = null,
            messages = listOf(Message(MessageRole.USER, "q")),
            buddyStateJson = "{\"subject\":\"Physics\"}",
        )
        val entity = session.toEntity()
        assertEquals("{\"subject\":\"Physics\"}", entity.buddyState)
        val back = mapSession(entity, listOf(msgRow("b1", 0, "user", "q")))!!
        assertEquals("{\"subject\":\"Physics\"}", back.buddyStateJson)
    }

    @Test
    fun migration_identity() {
        assertEquals(1, MIGRATION_1_2.startVersion)
        assertEquals(2, MIGRATION_1_2.endVersion)
    }

    @Test
    fun exported_v2_schema_has_buddy_column() {
        val schema = File("schemas").walkTopDown().firstOrNull { it.name == "2.json" }
            ?: throw AssertionError("Room schema 2.json not exported (ksp room.schemaLocation?)")
        val text = schema.readText()
        assertTrue(text.contains("\"tableName\": \"sessions\""))
        assertTrue(text.contains("buddyState"))
    }

    @Test
    fun pending_delete_state_contract() {
        assertNull(AppUiState().pendingDelete)
        val set = AppUiState().copy(pendingDelete = PendingDelete(Tool.ANSWER, "s1", "t"))
        assertEquals("s1", set.pendingDelete!!.sessionId)
        assertNull(set.copy(pendingDelete = null).pendingDelete) // dismiss clears
    }

    // Batch 4B (#17): citation JSON round-trips through MessageEntity.
    @Test
    fun citations_json_round_trip_through_message_entity() {
        val cits = listOf(
            com.penguiniq.ai.net.Citation(
                citationId = "S1", unitId = "u1", chapter = "Chapter 7",
                section = "Physics > Ch7 > 7.5.3", pageStart = 114, pageEnd = 114,
                title = "Drift Speed", unitType = "concept", text = "The drift speed...",
            ),
            com.penguiniq.ai.net.Citation(
                citationId = "S2", unitId = "u2", chapter = "Chapter 7",
                section = "Physics > Ch7 > 7.5.4", pageStart = 115, pageEnd = 116,
                title = "Ohm's Law", unitType = "concept", text = "Ohm's law states...",
            ),
        )
        val json = encodeCitations(cits)
        assertNotNull(json)
        val row = MessageEntity(
            sessionId = "s1", idx = 0, role = "ai", text = "answer [S1][S2]",
            imageName = null, imageUri = null, status = 0, error = null,
            citationsJson = json,
        )
        val session = mapSession(sessionRow(), listOf(row))!!
        val decoded = session.messages[0].citations
        assertNotNull(decoded)
        assertEquals(2, decoded!!.size)
        assertEquals("S1", decoded[0].citationId)
        assertEquals("Drift Speed", decoded[0].title)
        assertEquals("The drift speed...", decoded[0].text)
        assertEquals("S2", decoded[1].citationId)
        assertEquals("Ohm's Law", decoded[1].title)
    }

    // Batch 4B (#17): null citationsJson decodes to null (no regression for
    // legacy rows that predate schema v6).
    @Test
    fun null_citations_json_reads_back_as_null() {
        val row = MessageEntity("s1", 0, "ai", "old answer [S1]", null, null)
        val session = mapSession(sessionRow(), listOf(row))!!
        assertNull(session.messages[0].citations)
    }

    // Batch 4B (#17): empty-string and corrupt-JSON citations defensively
    // decode to null (never crash, never surface garbage).
    @Test
    fun corrupt_citations_json_decodes_to_null() {
        assertNull(decodeCitations(""))
        assertNull(decodeCitations("   "))
        assertNull(decodeCitations("{not valid json"))
        assertNull(decodeCitations("[]"))       // empty list → null (no chips)
    }
}
