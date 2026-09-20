package com.penguiniq.ai.data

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
     * Generation failure surfaced on this message (Phase 9). Transient by design:
     * Room has NO error column, so on reload `error` is always null and any persisted
     * partial text renders as a normal message.
     */
    val error: String? = null,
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
)
