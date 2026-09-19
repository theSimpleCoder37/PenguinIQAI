package com.penguiniq.ai.net

import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Syllabus
import com.penguiniq.ai.data.Tool
import java.util.UUID

/*
 * Phase 1 — Tool orchestration contracts (provider-neutral, UI-free).
 *
 * The Tool layer knows provider IDs only as opaque strings. Base URLs, model
 * IDs, protocols, and capabilities live in ProviderConfig (Phase 1) and are
 * resolved by the Generation layer — never here.
 */

/** Snapshot of one conversation turn. No pending/transient UI fields. */
enum class ConversationRole { USER, AI }

data class ConversationMessage(
    val role: ConversationRole,
    val text: String,
    val attachment: AttachmentRef?,
)

/** File-path reference to an attached image. Never bytes or base64. */
data class AttachmentRef(
    val name: String,
    val filePath: String,
)

fun AttachImage.toRef(): AttachmentRef = AttachmentRef(name = name, filePath = uri)

/**
 * Immutable snapshot of one send operation. Created once per send; later UI
 * edits (draft, filters, mode) cannot mutate the in-flight request because
 * every field is a val and the conversation list is defensively copied.
 */
data class RequestSnapshot(
    val requestId: String,
    val tool: Tool,
    /** Original user query verbatim (may be blank for image-only requests). */
    val query: String,
    val subject: String,
    val chapter: String?,
    val buddyMode: BuddyMode,
    val attachment: AttachmentRef?,
    val conversation: List<ConversationMessage>,
    /** Opaque provider ID; details resolved from configuration, not the UI. */
    val providerId: String,
    val configVersion: String,
    val createdAtMs: Long,
)

/** Per-tool request carrying its snapshot. */
data class ToolRequest(
    val snapshot: RequestSnapshot,
)

/** Creates a unique immutable snapshot for one send operation. */
fun newRequestSnapshot(
    tool: Tool,
    query: String,
    subject: String,
    chapter: String?,
    buddyMode: BuddyMode,
    attachment: AttachImage?,
    conversation: List<ConversationMessage>,
    providerId: String,
    configVersion: String,
    nowMs: Long = System.currentTimeMillis(),
): RequestSnapshot = RequestSnapshot(
    requestId = newRequestId(),
    tool = tool,
    query = query,
    subject = subject,
    chapter = chapter,
    buddyMode = buddyMode,
    attachment = attachment?.toRef(),
    conversation = conversation.toList(),
    providerId = providerId,
    configVersion = configVersion,
    createdAtMs = nowMs,
)

/** Unique request ID. Uniqueness is pinned by unit test. */
fun newRequestId(): String =
    "req_" + UUID.randomUUID().toString().replace("-", "").take(16)

/**
 * Validates one send before any network work. Returns null when sendable.
 * Rules: known subject; known chapter when present; Exercise requires a
 * chapter; empty question is allowed only with an image attached.
 */
fun validateToolRequest(
    tool: Tool,
    query: String,
    subject: String?,
    chapter: String?,
    attachment: AttachImage?,
    requestId: String? = null,
    subjects: Map<String, List<String>> = Syllabus.SUBJECTS,
): NetworkFailure.Validation? {
    if (subject == null || !subjects.containsKey(subject)) {
        return NetworkFailure.Validation(requestId, "subject is required")
    }
    if (chapter != null && subjects[subject]?.contains(chapter) != true) {
        return NetworkFailure.Validation(requestId, "unknown chapter for subject")
    }
    if (tool == Tool.EXERCISE) {
        // Exercise Maker takes no query: subject + chapter only. An empty
        // query with no image is valid here (Generate CTA, not a composer).
        if (chapter == null) {
            return NetworkFailure.Validation(requestId, "exercise requires a chapter")
        }
        return null
    }
    if (query.isBlank() && attachment == null) {
        return NetworkFailure.Validation(requestId, "empty question with no image")
    }
    return null
}
