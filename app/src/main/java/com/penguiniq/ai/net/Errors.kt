package com.penguiniq.ai.net

/*
 * Phase 1 — Error contract (provider-neutral, UI-free).
 *
 * Every failure carries redacted diagnostics only: request ID, pipeline stage,
 * provider ID, and a stable machine-readable code. Raw provider response
 * bodies, API keys, request bodies, image bytes, prompts, questions, and
 * model output must NEVER be stored here.
 */

/** Pipeline stage where a failure occurred. */
enum class OperationStage {
    VALIDATION,
    CONFIG,
    RETRIEVAL,
    GENERATION,
    IMAGE,
    PERSISTENCE,
}

/**
 * Lifecycle of one send/generate operation.
 * Terminal states (SUCCEEDED / FAILED / CANCELLED) are mutually exclusive:
 * once terminal, [transition] never leaves that state, and CANCELLED can
 * never become SUCCEEDED.
 */
enum class OperationStatus {
    IDLE,
    RUNNING,
    SUCCEEDED,
    FAILED,
    CANCELLED;

    val isTerminal: Boolean
        get() = this == SUCCEEDED || this == FAILED || this == CANCELLED
}

/** Typed, provider-neutral failure. No raw bodies, keys, bytes, or prompts. */
sealed class NetworkFailure {
    abstract val requestId: String?
    abstract val stage: OperationStage
    abstract val providerId: String?
    abstract val code: String

    data class Validation(
        override val requestId: String?,
        val reason: String,
        override val stage: OperationStage = OperationStage.VALIDATION,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "validation"
    }

    data class MissingApiKey(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.CONFIG,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "missing_api_key"
    }

    data class Offline(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.RETRIEVAL,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "offline"
    }

    data class Timeout(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.RETRIEVAL,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "timeout"
    }

    data class Dns(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.RETRIEVAL,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "dns"
    }

    data class Tls(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.RETRIEVAL,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "tls"
    }

    data class Unauthorized(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.GENERATION,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "unauthorized"
    }

    data class Forbidden(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.GENERATION,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "forbidden"
    }

    data class RateLimited(
        override val requestId: String?,
        val retryAfterSecs: Long? = null,
        override val stage: OperationStage = OperationStage.GENERATION,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "rate_limited"
    }

    data class QuotaExceeded(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.GENERATION,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "quota_exceeded"
    }

    data class SupabaseRlsDenied(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.RETRIEVAL,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "supabase_rls_denied"
    }

    data class MalformedResponse(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.GENERATION,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "malformed_response"
    }

    data class EmptyContext(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.RETRIEVAL,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "empty_context"
    }

    data class EmptyGeneration(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.GENERATION,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "empty_generation"
    }

    data class UnsupportedImage(
        override val requestId: String?,
        val reason: String,
        override val stage: OperationStage = OperationStage.IMAGE,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "unsupported_image"
    }

    data class UnsupportedProviderCapability(
        override val requestId: String?,
        val capability: String,
        override val stage: OperationStage = OperationStage.CONFIG,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "unsupported_provider_capability"
    }

    data class RemoteConfigUnavailable(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.CONFIG,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "remote_config_unavailable"
    }

    data class RemoteConfigInvalid(
        override val requestId: String?,
        val reason: String,
        override val stage: OperationStage = OperationStage.CONFIG,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "remote_config_invalid"
    }

    data class Cancelled(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.GENERATION,
        override val providerId: String? = null,
    ) : NetworkFailure() {
        override val code: String = "cancelled"
    }

    data class Unknown(
        override val requestId: String?,
        override val stage: OperationStage = OperationStage.GENERATION,
        override val providerId: String? = null,
        /**
         * Upstream HTTP status when the failure came from a real response
         * (e.g. 503). Null for transport/unknown-throw failures. Kept only
         * so callers can distinguish a transient provider outage from a
         * genuinely unknown error; the raw body is never stored.
         */
        val httpStatus: Int? = null,
    ) : NetworkFailure() {
        override val code: String = "unknown"
    }
}

/**
 * State-machine step for [OperationStatus] driven by generation events.
 * Terminal states stick: a CANCELLED operation can never become SUCCEEDED,
 * and FAILED can never become SUCCEEDED either.
 */
fun transition(current: OperationStatus, event: GenerationEvent): OperationStatus {
    if (current.isTerminal) return current
    return when (event) {
        is GenerationEvent.Started -> OperationStatus.RUNNING
        is GenerationEvent.Delta -> OperationStatus.RUNNING
        is GenerationEvent.Completed -> OperationStatus.SUCCEEDED
        is GenerationEvent.Failed -> OperationStatus.FAILED
        is GenerationEvent.Cancelled -> OperationStatus.CANCELLED
        // Batch 5A Phase B: Phase means "work in progress" — same as Started
        // or Delta from a state-machine perspective. Never terminal.
        is GenerationEvent.Phase -> OperationStatus.RUNNING
    }
}
