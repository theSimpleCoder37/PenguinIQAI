package com.penguiniq.ai.net

/*
 * Phase 1 — Provider + remote-configuration contracts (UI-free).
 *
 * The user provides only a key. Base URL, model ID, provider protocol,
 * platform link, and capabilities come from configuration — never from UI
 * input. Secrets (keys, tokens) never live in these types.
 *
 * Embeddings are permanently fixed to [EMBEDDING_MODEL] and are NOT part of
 * provider configuration: no UI, provider, or Remote Config value may change
 * the embedding model.
 */

/** The one and only embedding model. Fixed; never user- or provider-configurable. */
const val EMBEDDING_MODEL = "gemini-embedding-2"

/** Generation-time capabilities a provider may advertise. */
enum class ProviderCapability {
    STREAMING,
    VISION,
    STRUCTURED_OUTPUT,
}

/** Wire protocol spoken by a provider. Resolved from config, never from UI. */
enum class ProviderProtocol {
    GEMINI_GENERATIVE_LANGUAGE,
    OPENAI_COMPATIBLE,
}

/**
 * Non-secret provider description. Contains no keys, tokens, or credentials:
 * the user key is supplied separately at call time via a secure header.
 */
data class ProviderConfig(
    val providerId: String,
    val protocol: ProviderProtocol,
    val baseUrl: String,
    val generationModelId: String,
    val platformLink: String?,
    val capabilities: Set<ProviderCapability>,
    val configVersion: String,
) {
    fun supports(capability: ProviderCapability): Boolean = capabilities.contains(capability)
}

/**
 * Non-secret remote configuration snapshot (Firebase Remote Config shape).
 * Carries provider routing and retrieval tuning only — never prompt text,
 * never user keys, never service credentials.
 */
data class RemoteConfigSnapshot(
    val configVersion: String,
    val defaultProviderId: String,
    val providers: Map<String, ProviderConfig>,
    val retrievalTopK: Int = 6,
    /** Buddy conversation fallback threshold. Preserved at 0.60. */
    val buddyFallbackThreshold: Double = BUDDY_FALLBACK_THRESHOLD,
) {
    companion object {
        const val BUDDY_FALLBACK_THRESHOLD = 0.60
    }
}

/**
 * Validates a remote config snapshot. Returns null when usable:
 * providers must be non-empty and the default must resolve to one entry.
 */
fun validateRemoteConfig(
    snapshot: RemoteConfigSnapshot?,
    requestId: String? = null,
): NetworkFailure? {
    if (snapshot == null) return NetworkFailure.RemoteConfigUnavailable(requestId)
    if (snapshot.providers.isEmpty() || !snapshot.providers.containsKey(snapshot.defaultProviderId)) {
        return NetworkFailure.RemoteConfigInvalid(requestId, "default provider is not configured")
    }
    return null
}
