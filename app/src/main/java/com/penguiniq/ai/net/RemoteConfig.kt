package com.penguiniq.ai.net

import com.penguiniq.ai.data.Tool
import java.net.URI
import java.security.MessageDigest
import kotlinx.serialization.Serializable

/*
 * Phase 3 — Typed Remote Config payload (UI-free, transport-free).
 *
 * Small versioned surface: three prompts, one provider catalog, one flag
 * set, plus schema/app-gating metadata. No per-user, per-subject,
 * per-chapter, or per-session parameters. Secrets can never be represented:
 * the schema has no secret fields, and every string value is secret-scanned.
 *
 * Prompt TEXT is never generated here — it arrives either from the exact
 * bundled assets or from a validated fetched payload, byte-for-byte, with no
 * prepended wrappers, appended instructions, or interpolated variables.
 */

/**
 * Wire schema version. Payloads with any other version are rejected.
 *
 * Batch 5A (Gemma): bumped 1 -> 2 when the "gemma" provider was added to the
 * default catalog. Without this bump, existing installs would keep using a
 * disk/Firebase-cached payload that predates Gemma and silently fall back
 * to the truncation title forever. The bump forces cache invalidation on
 * boot: cache/remote payloads with schemaVersion=1 fail validation and
 * fall through to the bundled payload, which now includes Gemma.
 *
 * Schema 3 (Gemini waterfall): WireProvider gains fallbackModels so the
 * generation chain can change via Remote Config without an app update.
 *
 * Future schema-affecting additions must bump this constant again.
 */
const val CONFIG_SCHEMA_VERSION = 3

/** Versioned prompt parameter keys. */
const val PROMPT_ANSWER_KEY = "answer_prompt_v3"
const val PROMPT_BUDDY_KEY = "buddy_prompt_v3"
const val PROMPT_EXERCISE_KEY = "exercise_prompt_v3"

val REQUIRED_PROMPT_KEYS: Set<String> = setOf(PROMPT_ANSWER_KEY, PROMPT_BUDDY_KEY, PROMPT_EXERCISE_KEY)

/** Upper bound for one prompt body; larger bodies are rejected as oversized. */
const val MAX_PROMPT_CHARS = 200_000

/** Protocols an installed generation adapter can speak. */
val INSTALLED_PROTOCOLS: Map<String, ProviderProtocol> = mapOf(
    "GEMINI_GENERATIVE_LANGUAGE" to ProviderProtocol.GEMINI_GENERATIVE_LANGUAGE,
    "OPENAI_COMPATIBLE" to ProviderProtocol.OPENAI_COMPATIBLE,
)

/** Auth schemes an installed adapter supports. Keys travel via secure header only. */
val SUPPORTED_AUTH_SCHEMES: Set<String> = setOf("API_KEY_HEADER")

/** Hosts that may serve provider traffic only when explicitly allowlisted. */
fun isPrivateOrLocalHost(host: String): Boolean {
    val h = host.lowercase().trimEnd('.')
    if (h == "localhost" || h == "0.0.0.0" || h == "::1") return true
    val v4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
    if (!v4.matches(h)) return false
    val parts = h.split(".").mapNotNull { it.toIntOrNull() }
    if (parts.size != 4 || parts.any { it !in 0..255 }) return false
    val (a, b) = parts
    return a == 10 || a == 127 || (a == 172 && b in 16..31) || (a == 192 && b == 168) || (a == 169 && b == 254)
}

@Serializable
data class WirePrompt(
    val text: String,
    val version: String,
    val sha256: String? = null,
)

@Serializable
data class WireProvider(
    val providerId: String,
    val displayName: String,
    val keyGenerationUrl: String,
    val baseUrl: String,
    val generationModelId: String,
    val protocol: String,
    val authScheme: String,
    val supportsStreaming: Boolean,
    val supportsVision: Boolean,
    /** Ordered fallback models (empty = single-model legacy behaviour). */
    val fallbackModels: List<String> = emptyList(),
    val maximumContext: Int,
    val enabled: Boolean,
    val configVersion: String,
)

@Serializable
data class WireFlags(
    val generationEnabled: Boolean,
    val answerMakerEnabled: Boolean,
    val buddyEnabled: Boolean,
    val exerciseMakerEnabled: Boolean,
    val retrievalEnabled: Boolean,
)

/**
 * Batch 5A: per-model daily request limits for the free tier. Enforced by
 * Google per model; baked-in defaults below reflect Google's published
 * values at write time (Nov 2026). Overridable via Remote Config so a
 * Google quota change ships without an app update. `UsageTracker` reads
 * these lazily so a mid-session Remote Config refresh takes effect on the
 * next API call's UI refresh — without resetting today's count.
 */
@Serializable
data class WireQuota(
    val generationRpdLimit: Int = 500,
    val embeddingRpdLimit: Int = 1000,
    /** Per-model daily request limits for waterfall models (display + docs). */
    val perModelRpdLimits: Map<String, Int> = emptyMap(),
)

@Serializable
data class WirePayload(
    val schemaVersion: Int,
    val configVersion: String,
    val minAppVersionCode: Int,
    val prompts: Map<String, WirePrompt>,
    val providers: List<WireProvider>,
    val flags: WireFlags,
    /** Batch 5A: per-model daily limits. Defaults reflect Google's free tier. */
    val quota: WireQuota = WireQuota(),
    /**
     * Update announcement (release workflow): the newest published build and
     * its What's-New copy. All fields default off, so payloads written before
     * this feature keep decoding and simply never announce. Tapping "Later"
     * snoozes the reminder for 7 days (prefs marker); a newer version always
     * shows. An empty [updateUrl] falls back to [OFFICIAL_WEBSITE_URL].
     */
    val updateLatestVersionCode: Int = 0,
    val updateTitle: String = "",
    val updateBody: String = "",
    val updateUrl: String = "",
    /** Set by the manager when a payload activates; 0 = bundled at build. */
    val fetchedAtMs: Long = 0L,
)

/**
 * Official PenguinIQ AI website — the ONE place to set it. Empty until the
 * site is live. Used as the fallback destination for update announcements
 * and for the About screen website row, so going live is a one-line change
 * (plus an app update for already-installed builds), never a redesign.
 */
const val OFFICIAL_WEBSITE_URL: String = "https://penguiniq.pages.dev"

/** How long "Later" hides an update reminder before it shows again. */
const val UPDATE_SNOOZE_DURATION_MS: Long = 7L * 24 * 60 * 60 * 1000L

/** A ready-to-show "what's new" announcement for the installed build. */
data class UpdateAnnouncement(
    val versionCode: Int,
    val title: String,
    val body: String,
    val url: String,
)

/**
 * Pure announcement decision, so it is JVM-testable without Android.
 *
 * Shows only when the payload names a build NEWER than the installed one,
 * the reminder for that version is not currently snoozed, and the copy plus
 * an HTTPS destination are present. The destination is the payload's
 * [WirePayload.updateUrl] when set, else [fallbackUrl] (the official
 * website). Anything incomplete stays silent — a half-filled Remote Config
 * edit must never surface a broken dialog. "Later" snoozes the same version
 * for [UPDATE_SNOOZE_DURATION_MS]; a newer version always shows.
 */
fun updateAnnouncementFor(
    payload: WirePayload,
    installedVersionCode: Int,
    snoozedVersionCode: Int = 0,
    snoozeUntilMs: Long = 0L,
    nowMs: Long = System.currentTimeMillis(),
    fallbackUrl: String = OFFICIAL_WEBSITE_URL,
): UpdateAnnouncement? {
    val latest = payload.updateLatestVersionCode
    if (latest <= installedVersionCode) return null
    if (latest == snoozedVersionCode && nowMs < snoozeUntilMs) return null
    val title = payload.updateTitle.trim()
    val body = payload.updateBody.trim()
    val url = payload.updateUrl.trim().ifBlank { fallbackUrl.trim() }
    if (title.isEmpty() || body.isEmpty()) return null
    if (!url.startsWith("https://") || url.any { it.isWhitespace() }) return null
    if (title.length > 120 || body.length > 2_000 || url.length > 500) return null
    return UpdateAnnouncement(versionCode = latest, title = title, body = body, url = url)
}

/** SHA-256 hex (lowercase) of UTF-8 text. Used for prompt integrity metadata. */
fun sha256Hex(text: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

/**
 * Provider URL gate: HTTPS only, no embedded credentials, no unsupported
 * schemes, no local/private target unless [allowlistedHosts] names it.
 */
fun isValidProviderUrl(raw: String, allowlistedHosts: Set<String> = emptySet()): Boolean {
    val uri = try {
        URI(raw)
    } catch (e: Exception) {
        return false
    }
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (uri.userInfo != null) return false
    val host = uri.host ?: return false
    if (host.isBlank()) return false
    if (host !in allowlistedHosts && isPrivateOrLocalHost(host)) return false
    return true
}

private val SECRET_VALUE_PATTERNS: List<Regex> = listOf(
    Regex("""AIza[0-9A-Za-z_\-]{10,}"""),
    Regex("""sk-[A-Za-z0-9]{8,}"""),
    Regex("""xox[bpas]-[A-Za-z0-9\-]+"""),
    Regex("""(?i)\bservice_role\b"""),
    Regex("""(?i)\bsupabase[_-]?(service|secret)\b"""),
)

/** True when any string value in the payload looks like secret material. */
fun WirePayload.containsSecretMaterial(): Boolean {
    val strings = buildList {
        prompts.forEach { (key, prompt) ->
            add(key); add(prompt.text); add(prompt.version); prompt.sha256?.let { add(it) }
        }
        providers.forEach { provider ->
            add(provider.providerId); add(provider.displayName)
            add(provider.keyGenerationUrl); add(provider.baseUrl)
            add(provider.generationModelId); add(provider.protocol)
            provider.fallbackModels.forEach { add(it) }
            add(provider.authScheme); add(provider.configVersion)
        }
        add(configVersion)
    }
    return strings.any { value -> SECRET_VALUE_PATTERNS.any { pattern -> pattern.containsMatchIn(value) } }
}

/** Validates one provider entry. Null = valid. */
fun validateProvider(entry: WireProvider): NetworkFailure.RemoteConfigInvalid? {
    if (entry.providerId.isBlank()) return invalid("provider without id")
    if (entry.displayName.isBlank()) return invalid("provider without display name")
    if (!isValidProviderUrl(entry.keyGenerationUrl)) return invalid("provider key link is not valid https")
    if (!isValidProviderUrl(entry.baseUrl)) return invalid("provider base url is not valid https")
    if (entry.generationModelId.isBlank()) return invalid("provider without model id")
    if (!INSTALLED_PROTOCOLS.containsKey(entry.protocol)) return invalid("unsupported provider protocol")
    if (entry.authScheme !in SUPPORTED_AUTH_SCHEMES) return invalid("unsupported auth scheme")
    if (entry.fallbackModels.size > 5) return invalid("fallback chain too long")
    if (entry.fallbackModels.any { it.isBlank() }) return invalid("fallback model without id")
    if (entry.fallbackModels.toSet().size != entry.fallbackModels.size) {
        return invalid("duplicate fallback model")
    }
    if (entry.generationModelId in entry.fallbackModels) return invalid("fallback repeats primary model")
    if (entry.maximumContext <= 0) return invalid("provider context must be positive")
    if (entry.configVersion.isBlank()) return invalid("provider without config version")
    return null
}

private fun invalid(reason: String): NetworkFailure.RemoteConfigInvalid =
    NetworkFailure.RemoteConfigInvalid(requestId = null, reason = reason)

/**
 * Full payload validation. Returns null when the payload may activate.
 * Reasons stay generic so validation can never leak payload contents.
 */
fun validateWirePayload(payload: WirePayload): NetworkFailure? {
    if (payload.schemaVersion != CONFIG_SCHEMA_VERSION) {
        return NetworkFailure.RemoteConfigInvalid(null, "unsupported schema version")
    }
    if (payload.configVersion.isBlank()) {
        return NetworkFailure.RemoteConfigInvalid(null, "config without version")
    }
    if (payload.minAppVersionCode < 0) {
        return NetworkFailure.RemoteConfigInvalid(null, "invalid minimum app version")
    }
    for (key in REQUIRED_PROMPT_KEYS) {
        val prompt = payload.prompts[key]
            ?: return NetworkFailure.RemoteConfigInvalid(null, "missing prompt")
        if (prompt.text.isBlank()) {
            return NetworkFailure.RemoteConfigInvalid(null, "blank prompt")
        }
        if (prompt.text.length > MAX_PROMPT_CHARS) {
            return NetworkFailure.RemoteConfigInvalid(null, "oversized prompt")
        }
        if (prompt.version.isBlank()) {
            return NetworkFailure.RemoteConfigInvalid(null, "prompt without version")
        }
        val declared = prompt.sha256
        if (declared != null && !declared.equals(sha256Hex(prompt.text), ignoreCase = true)) {
            return NetworkFailure.RemoteConfigInvalid(null, "prompt integrity mismatch")
        }
    }
    // Batch 5A: quota limits must be positive (zero or negative is a config bug).
    if (payload.quota.generationRpdLimit <= 0) {
        return NetworkFailure.RemoteConfigInvalid(null, "invalid generation quota limit")
    }
    if (payload.quota.embeddingRpdLimit <= 0) {
        return NetworkFailure.RemoteConfigInvalid(null, "invalid embedding quota limit")
    }
    if (payload.quota.perModelRpdLimits.values.any { it <= 0 }) {
        return NetworkFailure.RemoteConfigInvalid(null, "invalid per-model quota limit")
    }
    if (payload.quota.perModelRpdLimits.keys.any { it.isBlank() }) {
        return NetworkFailure.RemoteConfigInvalid(null, "invalid per-model quota limit")
    }
    if (payload.providers.isEmpty()) {
        return NetworkFailure.RemoteConfigInvalid(null, "empty provider catalog")
    }
    val ids = payload.providers.map { it.providerId }
    if (ids.any { it.isBlank() } || ids.toSet().size != ids.size) {
        return NetworkFailure.RemoteConfigInvalid(null, "duplicate provider id")
    }
    for (entry in payload.providers) {
        validateProvider(entry)?.let { return it }
    }
    if (payload.containsSecretMaterial()) {
        return NetworkFailure.RemoteConfigInvalid(null, "forbidden value in config")
    }
    return null
}

/** Maps a validated catalog entry onto the Phase 1 provider config. */
fun WireProvider.toProviderConfig(): ProviderConfig {
    val capabilities = buildSet {
        if (supportsStreaming) add(ProviderCapability.STREAMING)
        if (supportsVision) add(ProviderCapability.VISION)
    }
    return ProviderConfig(
        providerId = providerId,
        protocol = INSTALLED_PROTOCOLS[protocol] ?: ProviderProtocol.GEMINI_GENERATIVE_LANGUAGE,
        baseUrl = baseUrl,
        generationModelId = generationModelId,
        fallbackModels = fallbackModels,
        platformLink = keyGenerationUrl,
        capabilities = capabilities,
        configVersion = configVersion,
    )
}

/** Kill-switch evaluation. Generation kill dominates every tool. */
fun WireFlags.isToolEnabled(tool: Tool): Boolean {
    if (!generationEnabled) return false
    return when (tool) {
        Tool.ANSWER -> answerMakerEnabled
        Tool.BUDDY -> buddyEnabled
        Tool.EXERCISE -> exerciseMakerEnabled
    }
}

/** Minimum-version gate. */
fun WirePayload.isAppSupported(appVersionCode: Int): Boolean =
    appVersionCode >= minAppVersionCode
