package com.penguiniq.ai.net

import android.content.Context
import android.content.pm.PackageManager
import java.io.File
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/*
 * Phase 3 — Remote Config cache + activation (UI-free).
 *
 * Layering: bundled exact defaults -> last-known-good disk snapshot ->
 * background fetched payload. Activation is atomic (validate everything,
 * then swap once); any failure keeps the previous state untouched.
 * The manager never blocks first render: [current] is ready synchronously
 * at construction, [refresh] runs in the background.
 *
 * Transport is pluggable via [RemoteFetcher]. No Firebase handle is
 * published or required here: the production ViewModel injects
 * `FirebaseRemoteFetcher`, and a null/absent fetch keeps the bundled or
 * cached payload.
 */

/** Where the active snapshot came from. */
enum class ConfigSource { BUNDLED, CACHED, FETCHED }

/** Maximum age of a cached snapshot before it is reported stale (still usable). */
const val MAX_CACHED_AGE_MS = 24L * 60L * 60L * 1000L

/** Per-attempt fetch timeout; attempts are bounded so fetches never loop. */
const val FETCH_TIMEOUT_MS = 8_000L
const val FETCH_MAX_ATTEMPTS = 3

/** Active configuration. Prompts are exact text; variables travel separately. */
data class RemoteConfigState(
    val payload: WirePayload,
    val source: ConfigSource,
    val stale: Boolean,
    val fetchedAtMs: Long,
) {
    /** Exact prompt body, or null when the key is absent (callers fall back). */
    fun promptText(key: String): String? = payload.prompts[key]?.text

    fun providerConfigs(): Map<String, ProviderConfig> =
        payload.providers.associate { it.providerId to it.toProviderConfig() }
}

/** Refresh result. Failures always keep the previous state (atomic). */
sealed interface RefreshOutcome {
    data class Activated(val source: ConfigSource) : RefreshOutcome
    data object FetchUnavailable : RefreshOutcome
    data class InvalidKeptCurrent(val failure: NetworkFailure) : RefreshOutcome
}

/** Raw-string disk slot for the last-known-good payload. */
interface ConfigDisk {
    fun readRaw(): String?
    fun writeRaw(json: String)
    fun clear()
}

/** Exact bundled prompt assets. Returns null when an asset is missing. */
fun interface AssetTextReader {
    fun readAsset(path: String): String?
}

/** Pluggable fetch transport. Returns raw payload JSON, or null when offline. */
fun interface RemoteFetcher {
    suspend fun fetchJson(): String?
}

class FileConfigDisk(context: Context) : ConfigDisk {
    private val file: File = File(context.applicationContext.filesDir, "remote_config/lkg.json")

    override fun readRaw(): String? = try {
        if (file.exists()) file.readText() else null
    } catch (e: Exception) {
        null
    }

    override fun writeRaw(json: String) {
        file.parentFile?.mkdirs()
        file.writeText(json)
    }

    override fun clear() {
        file.delete()
    }
}

class AndroidAssetReader(context: Context) : AssetTextReader {
    private val assets = context.applicationContext.assets

    override fun readAsset(path: String): String? = try {
        assets.open(path).bufferedReader().use { it.readText() }
    } catch (e: Exception) {
        null
    }
}

val remoteJson: Json = Json {
    ignoreUnknownKeys = false
    isLenient = false
    explicitNulls = true
}

/** Default provider catalog. The user supplies only the key; everything else comes from here. */
fun defaultProviders(): List<WireProvider> = listOf(
    WireProvider(
        providerId = DEFAULT_PROVIDER_ID,
        displayName = "Gemini",
        keyGenerationUrl = "https://aistudio.google.com",
        baseUrl = "https://generativelanguage.googleapis.com",
        generationModelId = "gemini-helium",
        protocol = "GEMINI_GENERATIVE_LANGUAGE",
        authScheme = "API_KEY_HEADER",
        supportsStreaming = true,
        supportsVision = true,
        fallbackModels = DEFAULT_GEMINI_FALLBACK_MODELS,
        maximumContext = 1_048_576,
        enabled = true,
        configVersion = "v1",
    ),
    // Batch 5A: Gemma provides a much larger free-tier RPD than Gemini
    // flash-lite, which makes it a better fit for the background title job.
    // Same auth + protocol + endpoint family as Gemini — the same AI Studio
    // key serves both. Non-streaming because we only ever call :generateContent
    // once and read a short title back. Vision off (titles are text-only).
    //
    // Model: gemma-4-26b-a4b-it — the MoE (26B total / 4B active) variant.
    // 14,400 RPD free tier, ~30 RPM. Faster than gemma-4-31b-it on short
    // outputs like titles. gemma-3-27b-it is no longer hosted on the Gemini
    // API (only Gemma 4 models are; confirmed against Google's live docs).
    WireProvider(
        providerId = "gemma",
        displayName = "Gemma",
        keyGenerationUrl = "https://aistudio.google.com",
        baseUrl = "https://generativelanguage.googleapis.com",
        generationModelId = "gemma-4-26b-a4b-it",
        protocol = "GEMINI_GENERATIVE_LANGUAGE",
        authScheme = "API_KEY_HEADER",
        supportsStreaming = false,
        supportsVision = false,
        maximumContext = 131_072,
        enabled = true,
        configVersion = "v1",
    ),
)

fun defaultFlags(): WireFlags = WireFlags(
    generationEnabled = true,
    answerMakerEnabled = true,
    buddyEnabled = true,
    exerciseMakerEnabled = true,
    retrievalEnabled = true,
)

const val ASSET_ANSWER = "prompts/answer_maker_v3.txt"
const val ASSET_BUDDY = "prompts/buddy_prompt_v3.txt"
const val ASSET_EXERCISE = "prompts/exercise_prompt_v3.txt"

/**
 * Builds the bundled payload from exact local assets. Prompt text is used
 * byte-for-byte with hash metadata attached; nothing is wrapped, trimmed of
 * meaning, or interpolated.
 */
fun bundledPayload(assets: AssetTextReader): WirePayload {
    fun prompt(assetPath: String, key: String): Pair<String, WirePrompt> {
        val text = assets.readAsset(assetPath) ?: ""
        return key to WirePrompt(text = text, version = "v3", sha256 = sha256Hex(text))
    }
    return WirePayload(
        schemaVersion = CONFIG_SCHEMA_VERSION,
        configVersion = "bundled-v3",
        minAppVersionCode = 1,
        prompts = mapOf(
            prompt(ASSET_ANSWER, PROMPT_ANSWER_KEY),
            prompt(ASSET_BUDDY, PROMPT_BUDDY_KEY),
            prompt(ASSET_EXERCISE, PROMPT_EXERCISE_KEY),
        ),
        providers = defaultProviders(),
        flags = defaultFlags(),
        quota = WireQuota(
            generationRpdLimit = 500,
            embeddingRpdLimit = 1000,
            perModelRpdLimits = mapOf(
                "gemini-helium" to 20,
                "gemini-4-hydrogen" to 20,
                "gemini-3.8-flash" to 20,
                "gemini-3.6-flash" to 20,
            ),
        ),
        // Bundled: announce nothing (latest == current build). The owner
        // raises these in Remote Config when a release ships. Empty URL
        // falls back to OFFICIAL_WEBSITE_URL in the announcement decision.
        updateLatestVersionCode = 2,
        updateTitle = "",
        updateBody = "",
        updateUrl = "",
        fetchedAtMs = 0L,
    )
}

/** Installed version code for minimum-version gating. Falls back to 1. */
fun appVersionCodeOf(context: Context): Int = try {
    val pm = context.packageManager
    val info = if (android.os.Build.VERSION.SDK_INT >= 33) {
        pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION") pm.getPackageInfo(context.packageName, 0)
    }
    if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt()
    else {
        @Suppress("DEPRECATION")
        info.versionCode
    }
} catch (e: Exception) {
    1
}

class RemoteConfigManager(
    private val disk: ConfigDisk,
    private val assets: AssetTextReader,
    private val appVersionCode: Int,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val json: Json = remoteJson,
    private val fetchTimeoutMs: Long = FETCH_TIMEOUT_MS,
    private val fetchMaxAttempts: Int = FETCH_MAX_ATTEMPTS,
) {
    /** Ready synchronously: cached snapshot when valid, else exact bundled defaults. */
    var current: RemoteConfigState = loadInitial()
        private set

    private fun loadInitial(): RemoteConfigState {
        val now = nowMs()
        val cached = try {
            disk.readRaw()?.let { json.decodeFromString<WirePayload>(it) }
        } catch (e: Exception) {
            null
        }
        // F-01: a cached payload is only usable when this installed build is
        // allowed to run it. Otherwise a newer config (minimum app version)
        // would keep activating after a downgrade.
        if (
            cached != null &&
            validateWirePayload(cached) == null &&
            cached.isAppSupported(appVersionCode)
        ) {
            val fetchedAt = if (cached.fetchedAtMs > 0) cached.fetchedAtMs else now
            return RemoteConfigState(
                payload = cached,
                source = ConfigSource.CACHED,
                stale = now - fetchedAt > MAX_CACHED_AGE_MS,
                fetchedAtMs = fetchedAt,
            )
        }
        val bundled = bundledPayload(assets)
        return RemoteConfigState(bundled, ConfigSource.BUNDLED, stale = false, fetchedAtMs = now)
    }

    /**
     * Background refresh: bounded attempts with per-attempt timeout, then
     * validate-then-swap atomically. Any failure (offline, timeout,
     * malformed, invalid) keeps [current] untouched.
     */
    suspend fun refresh(fetcher: RemoteFetcher): RefreshOutcome {
        var raw: String? = null
        for (attempt in 0 until fetchMaxAttempts) {
            raw = try {
                withTimeoutOrNull(fetchTimeoutMs) { fetcher.fetchJson() }
            } catch (e: TimeoutCancellationException) {
                null
            } catch (e: Exception) {
                null
            }
            if (!raw.isNullOrBlank()) break
        }
        val jsonText = raw?.takeIf { it.isNotBlank() } ?: return RefreshOutcome.FetchUnavailable
        val payload = try {
            json.decodeFromString<WirePayload>(jsonText)
        } catch (e: Exception) {
            return RefreshOutcome.InvalidKeptCurrent(
                NetworkFailure.RemoteConfigInvalid(null, "malformed config payload"),
            )
        }
        validateWirePayload(payload)?.let { return RefreshOutcome.InvalidKeptCurrent(it) }
        // F-01: never activate a payload that requires a newer installed app.
        // The last known-good [current] payload is deliberately kept.
        if (!payload.isAppSupported(appVersionCode)) {
            return RefreshOutcome.InvalidKeptCurrent(
                NetworkFailure.RemoteConfigInvalid(
                    null,
                    "minimum app version " + payload.minAppVersionCode + " exceeds installed " + appVersionCode,
                ),
            )
        }
        val now = nowMs()
        current = RemoteConfigState(payload.copy(fetchedAtMs = now), ConfigSource.FETCHED, stale = false, fetchedAtMs = now)
        try {
            disk.writeRaw(json.encodeToString(current.payload))
        } catch (e: Exception) {
            // Active state already swapped; persistence is best-effort.
        }
        return RefreshOutcome.Activated(ConfigSource.FETCHED)
    }

    /** Encodes the active payload (used to persist last-known-good). */
    fun encodeCurrent(): String = json.encodeToString(current.payload)
}
