package com.penguiniq.ai.data

import com.penguiniq.ai.net.Citation

/*
 * Models.kt — domain models (roadmap task 3.1, frontend.md §6).
 * ThemePref lives in ui/theme (Phase 2) and is reused from there — no duplicate.
 */

/** The three tools (data.js TOOLS). */
enum class Tool(val id: String, val label: String) {
    ANSWER("answer", "Answer Maker"),
    EXERCISE("exercise", "Exercise Maker"),
    BUDDY("buddy", "Learner Buddy");

    companion object {
        fun fromId(id: String): Tool? = entries.firstOrNull { it.id == id }
    }
}

fun toolLabel(id: String): String = Tool.fromId(id)?.label ?: ""

/** user | ai message role (data.js A(role, text)). */
enum class MessageRole { USER, AI }

/** Attached image — stored as a file path/uri, never a dataUrl blob (roadmap 5.6). */
data class AttachImage(
    val name: String,
    val uri: String,
)

/** Completion status of an AI message (Phase 11R). Persisted in Room. */
enum class MessageStatus { COMPLETE, INTERRUPTED, ERROR }

/** One chat message (data.js message shape). */
data class Message(
    val role: MessageRole,
    val text: String,
    val image: AttachImage? = null,
    /** true while the AI reply is being generated (bubble shows waiting words). */
    val pending: Boolean = false,
    /** waiting words currently displayed on a pending bubble. */
    val words: List<String>? = null,
    /**
     * Generation failure surfaced on this message (Phase 9). Batch 1 / P0-fix:
     * this field is now PERSISTED (Room column `messages.error`, schema v5) so
     * the error state and its Retry affordance survive process death. Null
     * means no error (normal message).
     */
    val error: String? = null,
    /**
     * Phase 11R: persisted completion status. STREAMING is transient (derived
     * from `pending`/active-stream) and is persisted as INTERRUPTED on any
     * abrupt end. Legacy rows read as COMPLETE.
     */
    val status: MessageStatus = MessageStatus.COMPLETE,
    /**
     * Batch 4B (#17): retrieved textbook units cited in this AI reply.
     * Persisted as JSON in `messages.citationsJson` (schema v6) so clickable
     * citations survive process death. Null for user messages, or for AI
     * replies that carried no retrieval (e.g. very old rows).
     */
    val citations: List<Citation>? = null,
    /** Actual generation model for this AI reply (shown as a tiny footer label). */
    val modelId: String? = null,
)

/** Top-level routes (Phase 4 wires these to Navigation-Compose). */
enum class Screen {
    SPLASH,
    HOME,
    CHAT,
    TOOL,
    EXERCISE,
    HISTORY,
}

/** Buddy explanation style (frontend.md §8 buddyMode). */
enum class BuddyMode { SIMPLE, HINGLISH }

/** A conversation/session (data.js session shape). */
data class Session(
    val id: String,
    val tool: Tool,
    val title: String,
    val ts: Long,
    val subject: String,
    val chapter: String?,
    val messages: List<Message> = emptyList(),
    val exercise: String = "",
    /** Phase 10: persisted Buddy topic snapshot (JSON); history rebuilds from messages. */
    val buddyStateJson: String? = null,
    /**
     * Phase 11R: persisted exercise completion status (COMPLETE /
     * INTERRUPTED). Failed generations keep the partial as INTERRUPTED;
     * exercise errors surface via toast (no ERROR row UI in this phase).
     */
    val exerciseStatus: MessageStatus = MessageStatus.COMPLETE,
    /** Actual generation model for the current exercise set, if known. */
    val exerciseModelId: String? = null,
)
