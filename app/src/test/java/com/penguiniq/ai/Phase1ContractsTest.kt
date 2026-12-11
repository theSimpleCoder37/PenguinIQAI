package com.penguiniq.ai

import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.BridgedFailure
import com.penguiniq.ai.net.ConversationMessage
import com.penguiniq.ai.net.ConversationRole
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.GenerationResult
import com.penguiniq.ai.net.LegacyAiServiceBridge
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.OperationStage
import com.penguiniq.ai.net.OperationStatus
import com.penguiniq.ai.net.UnitType
import com.penguiniq.ai.net.asAiService
import com.penguiniq.ai.net.newRequestId
import com.penguiniq.ai.net.newRequestSnapshot
import com.penguiniq.ai.net.requireNonEmpty
import com.penguiniq.ai.net.terminalOutcome
import com.penguiniq.ai.net.transition
import com.penguiniq.ai.net.validateRemoteConfig
import com.penguiniq.ai.net.validateRetrievalScope
import com.penguiniq.ai.net.validateToolRequest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 1 contract tests — pure JVM, no network, no UI.
 * Covers the required verification list: validation, representability,
 * request-ID uniqueness, terminal-state exclusivity, cancellation safety,
 * the empty-output guard, and the AiService compatibility bridge.
 */
class Phase1ContractsTest {

    private fun snapshot(tool: Tool = Tool.ANSWER, query: String = "Why is the sky blue?") =
        newRequestSnapshot(
            tool = tool,
            query = query,
            subject = "Physics",
            chapter = "Optics",
            buddyMode = BuddyMode.SIMPLE,
            attachment = null,
            conversation = emptyList(),
            providerId = "gemini",
            configVersion = "v1",
        )

    // invalid subject/chapter is rejected
    @Test
    fun retrieval_unknown_subject_rejected() {
        assertNotNull(validateRetrievalScope("Astrology", null, requestId = "r1"))
    }

    @Test
    fun retrieval_unknown_chapter_rejected() {
        assertNotNull(validateRetrievalScope("Physics", "No Such Chapter", requestId = "r1"))
    }

    @Test
    fun retrieval_null_chapter_allowed_whole_subject() {
        assertNull(validateRetrievalScope("Physics", null, requestId = "r1"))
    }

    @Test
    fun tool_unknown_subject_rejected() {
        assertNotNull(validateToolRequest(Tool.ANSWER, "q?", "Astrology", null, null))
    }

    // exercise without chapter is rejected
    @Test
    fun exercise_without_chapter_rejected() {
        assertNotNull(validateToolRequest(Tool.EXERCISE, "", "Physics", null, null))
    }

    @Test
    fun exercise_with_chapter_accepted() {
        assertNull(validateToolRequest(Tool.EXERCISE, "", "Physics", "Optics", null))
    }

    // empty question plus no image is rejected
    @Test
    fun empty_question_without_image_rejected() {
        assertNotNull(validateToolRequest(Tool.ANSWER, "   ", "Physics", null, null))
    }

    // image-only request is representable
    @Test
    fun image_only_request_valid() {
        val image = AttachImage(name = "q.png", uri = "/files/attachments/q.png")
        assertNull(validateToolRequest(Tool.ANSWER, "  ", "Physics", null, image))
        val snap = newRequestSnapshot(
            tool = Tool.ANSWER, query = "", subject = "Physics", chapter = null,
            buddyMode = BuddyMode.SIMPLE, attachment = image,
            conversation = emptyList(), providerId = "gemini", configVersion = "v1",
        )
        assertNotNull(snap.attachment)
        assertEquals("", snap.query)
    }

    // all five Exercise Maker unit types are representable
    @Test
    fun all_five_unit_types_representable() {
        assertEquals(5, UnitType.entries.size)
        assertEquals(
            setOf("concept", "example", "table", "diagram", "note"),
            UnitType.entries.map { it.id }.toSet(),
        )
        for (type in UnitType.entries) {
            assertNotNull(UnitType.fromId(type.id))
        }
    }

    // request IDs are unique
    @Test
    fun request_ids_unique() {
        val ids = (1..200).map { newRequestId() }.toSet()
        assertEquals(200, ids.size)
    }

    // snapshots are immutable: later list mutation cannot affect the snapshot
    @Test
    fun snapshot_conversation_defensively_copied() {
        val convo = mutableListOf(ConversationMessage(ConversationRole.USER, "hi", null))
        val snap = newRequestSnapshot(
            tool = Tool.BUDDY, query = "why?", subject = "Physics", chapter = null,
            buddyMode = BuddyMode.HINGLISH, attachment = null,
            conversation = convo, providerId = "gemini", configVersion = "v1",
        )
        convo.add(ConversationMessage(ConversationRole.USER, "mutated", null))
        assertEquals(1, snap.conversation.size)
    }

    // operation terminal states are mutually exclusive
    @Test
    fun terminal_states_mutually_exclusive() {
        assertTrue(OperationStatus.SUCCEEDED.isTerminal)
        assertTrue(OperationStatus.FAILED.isTerminal)
        assertTrue(OperationStatus.CANCELLED.isTerminal)
        assertTrue(!OperationStatus.IDLE.isTerminal)
        assertTrue(!OperationStatus.RUNNING.isTerminal)
    }

    // cancellation cannot become success
    @Test
    fun cancelled_stays_cancelled_on_completed_event() {
        val afterCancel = transition(OperationStatus.RUNNING, GenerationEvent.Cancelled("r1"))
        assertEquals(OperationStatus.CANCELLED, afterCancel)
        assertEquals(
            OperationStatus.CANCELLED,
            transition(afterCancel, GenerationEvent.Completed("r1", result("r1", "late text"))),
        )
    }

    @Test
    fun first_terminal_wins_cancelled_before_completed() {
        val events = listOf(
            GenerationEvent.Started("r1"),
            GenerationEvent.Delta("r1", "partial"),
            GenerationEvent.Cancelled("r1"),
            GenerationEvent.Completed("r1", result("r1", "late text")),
        )
        val terminal = terminalOutcome(events)
        assertTrue(terminal is GenerationEvent.Cancelled)
    }

    @Test
    fun failed_never_becomes_success() {
        val failed = transition(
            OperationStatus.RUNNING,
            GenerationEvent.Failed("r1", NetworkFailure.Timeout("r1")),
        )
        assertEquals(OperationStatus.FAILED, failed)
        assertEquals(
            OperationStatus.FAILED,
            transition(failed, GenerationEvent.Completed("r1", result("r1", "late text"))),
        )
    }

    // empty successful output must not be treated as a successful answer
    @Test
    fun blank_completion_maps_to_empty_generation() {
        val failure = requireNonEmpty(result("r1", "   "))
        assertNotNull(failure)
        assertTrue(failure is NetworkFailure.EmptyGeneration)
        assertEquals(OperationStage.GENERATION, failure?.stage)
    }

    @Test
    fun non_blank_completion_passes_guard() {
        assertNull(requireNonEmpty(result("r1", "real answer")))
    }

    // AiService compatibility: bridge serves snapshot callers from legacy chunks
    @Test
    fun bridge_reassembles_legacy_deltas() = runBlocking {
        val legacy = object : com.penguiniq.ai.data.AiService {
            override suspend fun streamAnswer(
                tool: Tool, question: String, subject: String, chapter: String?, mode: BuddyMode,
            ) = flowOf("hel", "lo")
            override suspend fun streamExercise(subject: String, chapter: String) = flowOf("set")
        }
        val events = LegacyAiServiceBridge(legacy).streamAnswer(snapshot()).toList()
        assertTrue(events.first() is GenerationEvent.Started)
        val completed = terminalOutcome(events)
        assertTrue(completed is GenerationEvent.Completed)
        assertEquals("hello", (completed as GenerationEvent.Completed).result.text)
    }

    @Test
    fun bridge_blank_legacy_output_becomes_typed_failure() = runBlocking {
        val legacy = object : com.penguiniq.ai.data.AiService {
            override suspend fun streamAnswer(
                tool: Tool, question: String, subject: String, chapter: String?, mode: BuddyMode,
            ) = flowOf("   ")
            override suspend fun streamExercise(subject: String, chapter: String) = flowOf("set")
        }
        val terminal = terminalOutcome(LegacyAiServiceBridge(legacy).streamAnswer(snapshot()).toList())
        assertTrue(terminal is GenerationEvent.Failed)
        assertTrue((terminal as GenerationEvent.Failed).failure is NetworkFailure.EmptyGeneration)
    }

    @Test
    fun facade_asAiService_preserves_delta_semantics() = runBlocking {
        val facade = object : com.penguiniq.ai.net.StreamingFacade {
            override fun streamAnswer(snap: com.penguiniq.ai.net.RequestSnapshot) =
                flowOf<GenerationEvent>(
                    GenerationEvent.Started(snap.requestId),
                    GenerationEvent.Delta(snap.requestId, "a"),
                    GenerationEvent.Delta(snap.requestId, "b"),
                    GenerationEvent.Completed(snap.requestId, result(snap.requestId, "ab")),
                )
            override fun streamExercise(snap: com.penguiniq.ai.net.RequestSnapshot) =
                flowOf<GenerationEvent>(GenerationEvent.Completed(snap.requestId, result(snap.requestId, "set")))
        }
        val chunks = facade.asAiService().streamAnswer(Tool.ANSWER, "q?", "Physics", null, BuddyMode.SIMPLE).toList()
        assertEquals(listOf("a", "b"), chunks)
    }

    @Test
    fun facade_asAiService_surfaces_typed_failure() = runBlocking {
        val failure = NetworkFailure.RateLimited("r9")
        val facade = object : com.penguiniq.ai.net.StreamingFacade {
            override fun streamAnswer(snap: com.penguiniq.ai.net.RequestSnapshot) =
                flowOf<GenerationEvent>(GenerationEvent.Failed(snap.requestId, failure))
            override fun streamExercise(snap: com.penguiniq.ai.net.RequestSnapshot) =
                flowOf<GenerationEvent>(GenerationEvent.Failed(snap.requestId, failure))
        }
        try {
            facade.asAiService().streamAnswer(Tool.ANSWER, "q?", "Physics", null, BuddyMode.SIMPLE).toList()
            assertTrue("expected BridgedFailure", false)
        } catch (e: BridgedFailure) {
            assertEquals(failure, e.failure)
        }
    }

    // remote config validation
    @Test
    fun remote_config_null_unavailable_default_mismatch_invalid() {
        assertTrue(validateRemoteConfig(null) is NetworkFailure.RemoteConfigUnavailable)
        val empty = com.penguiniq.ai.net.RemoteConfigSnapshot("v1", "gemini", emptyMap())
        assertTrue(validateRemoteConfig(empty) is NetworkFailure.RemoteConfigInvalid)
    }

    @Test
    fun error_codes_stable_and_distinct() {
        val failures: List<NetworkFailure> = listOf(
            NetworkFailure.Validation("r", "x"),
            NetworkFailure.MissingApiKey("r"),
            NetworkFailure.Offline("r"),
            NetworkFailure.Timeout("r"),
            NetworkFailure.Dns("r"),
            NetworkFailure.Tls("r"),
            NetworkFailure.Unauthorized("r"),
            NetworkFailure.Forbidden("r"),
            NetworkFailure.RateLimited("r"),
            NetworkFailure.QuotaExceeded("r"),
            NetworkFailure.SupabaseRlsDenied("r"),
            NetworkFailure.MalformedResponse("r"),
            NetworkFailure.EmptyContext("r"),
            NetworkFailure.EmptyGeneration("r"),
            NetworkFailure.UnsupportedImage("r", "x"),
            NetworkFailure.UnsupportedProviderCapability("r", "VISION"),
            NetworkFailure.RemoteConfigUnavailable("r"),
            NetworkFailure.RemoteConfigInvalid("r", "x"),
            NetworkFailure.Cancelled("r"),
            NetworkFailure.Unknown("r"),
        )
        assertEquals(20, failures.map { it.code }.toSet().size)
    }

    @Test
    fun transition_happy_path_idle_to_success() {
        var status = OperationStatus.IDLE
        status = transition(status, GenerationEvent.Started("r1"))
        assertEquals(OperationStatus.RUNNING, status)
        status = transition(status, GenerationEvent.Delta("r1", "x"))
        assertEquals(OperationStatus.RUNNING, status)
        status = transition(status, GenerationEvent.Completed("r1", result("r1", "done")))
        assertEquals(OperationStatus.SUCCEEDED, status)
        // terminal sticks
        assertNotEquals(
            OperationStatus.RUNNING,
            transition(status, GenerationEvent.Delta("r1", "late")),
        )
    }

    private fun result(requestId: String, text: String) = GenerationResult(
        requestId = requestId,
        text = text,
        citations = emptyList(),
        providerId = "gemini",
        responseBytes = text.length.toLong(),
    )
}
