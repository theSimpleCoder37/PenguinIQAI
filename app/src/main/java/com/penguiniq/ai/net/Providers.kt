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
    /**
     * Ordered fallback generation models tried ONLY before the first
     * streamed token when the primary is quota-exhausted, busy, missing,
     * or hangs past the first-token deadline. Empty = single-model legacy
     * behaviour. Embeddings are never part of this chain.
     */
    val fallbackModels: List<String> = emptyList(),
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


/** Human name for a Gemini generation model (UI status/usage rows). */
fun geminiModelDisplayName(modelId: String): String = when (modelId) {
    "gemini-helium" -> "Gemini Helium"
    "gemini-4-hydrogen" -> "Gemini Hydrogen"
    "gemini-3.8-flash" -> "Gemini 3.8 Flash"
    "gemini-3.6-flash" -> "Gemini 3.6 Flash"
    "gemini-3.5-flash-lite" -> "Gemini 3.5 Flash-Lite"
    "gemini-3.1-flash-lite" -> "Gemini 3.1 Flash-Lite"
    else -> modelId
}

/**
 * Bundled Gemini waterfall order (live-verified 2026-12-21, thinking OFF):
 * Helium first (TTFT ~1.9s, thoughts 0 with MINIMAL), then Hydrogen
 * (MINIMAL rejected by the API; budget0 is its only off-style format),
 * then the two Flash models (503 high-demand at test time, short cooldown
 * in the client), with Flash-Lite as the proven-fast floor.
 */
val DEFAULT_GEMINI_FALLBACK_MODELS: List<String> = listOf(
    "gemini-4-hydrogen",
    "gemini-3.8-flash",
    "gemini-3.6-flash",
    "gemini-3.5-flash-lite",
)
