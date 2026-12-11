package com.penguiniq.ai

import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.AssetTextReader
import com.penguiniq.ai.net.RemoteConfigSnapshot
import com.penguiniq.ai.net.updateAnnouncementFor
import com.penguiniq.ai.net.CONFIG_SCHEMA_VERSION
import com.penguiniq.ai.net.ConfigDisk
import com.penguiniq.ai.net.ConfigSource
import com.penguiniq.ai.net.DEFAULT_PROVIDER_ID
import com.penguiniq.ai.net.EMBEDDING_MODEL
import com.penguiniq.ai.net.MAX_CACHED_AGE_MS
import com.penguiniq.ai.net.MAX_PROMPT_CHARS
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.PROMPT_ANSWER_KEY
import com.penguiniq.ai.net.PROMPT_BUDDY_KEY
import com.penguiniq.ai.net.PROMPT_EXERCISE_KEY
import com.penguiniq.ai.net.RefreshOutcome
import com.penguiniq.ai.net.RemoteConfigManager
import com.penguiniq.ai.net.RemoteFetcher
import com.penguiniq.ai.net.WireFlags
import com.penguiniq.ai.net.WirePayload
import com.penguiniq.ai.net.WirePrompt
import com.penguiniq.ai.net.WireProvider
import com.penguiniq.ai.net.bundledPayload
import com.penguiniq.ai.net.defaultFlags
import com.penguiniq.ai.net.defaultProviders
import com.penguiniq.ai.net.isAppSupported
import com.penguiniq.ai.net.isToolEnabled
import com.penguiniq.ai.net.isValidProviderUrl
import com.penguiniq.ai.net.remoteJson
import com.penguiniq.ai.net.sha256Hex
import com.penguiniq.ai.net.validateProvider
import com.penguiniq.ai.net.validateWirePayload
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 3 tests — pure JVM. Fake disk/assets/fetcher; placeholder prompt
 * bodies (never real prompt text). Asset byte-exactness is verified by hash
 * comparison at verification time, not by duplicating prompts here.
 */
class Phase3RemoteConfigTest {

    private class FakeDisk(var raw: String? = null) : ConfigDisk {
        var writes = 0
        override fun readRaw(): String? = raw
        override fun writeRaw(json: String) {
            raw = json
            writes++
        }
        override fun clear() {
            raw = null
        }
    }

    private class FakeAssets(private val bodies: Map<String, String>) : AssetTextReader {
        override fun readAsset(path: String): String? = bodies[path]
    }

    private fun bodies(
        answer: String = "answer prompt body",
        buddy: String = "buddy prompt body",
        exercise: String = "exercise prompt body",
    ) = mapOf(
        "prompts/answer_maker_v3.txt" to answer,
        "prompts/buddy_prompt_v3.txt" to buddy,
        "prompts/exercise_prompt_v3.txt" to exercise,
    )

    private fun prompt(text: String, sha: String? = sha256Hex(text)) =
        WirePrompt(text = text, version = "v1", sha256 = sha)

    private fun provider(
        providerId: String = DEFAULT_PROVIDER_ID,
        baseUrl: String = "https://generativelanguage.googleapis.com",
        keyLink: String = "https://aistudio.google.com",
        model: String = "gemini-3.5-flash-lite",
        protocol: String = "GEMINI_GENERATIVE_LANGUAGE",
        auth: String = "API_KEY_HEADER",
    ) = WireProvider(
        providerId = providerId,
        displayName = "Gemini",
        keyGenerationUrl = keyLink,
        baseUrl = baseUrl,
        generationModelId = model,
        protocol = protocol,
        authScheme = auth,
        supportsStreaming = true,
        supportsVision = true,
        maximumContext = 1_048_576,
        enabled = true,
        configVersion = "v1",
    )

    private fun payload(
        prompts: Map<String, WirePrompt> = mapOf(
            PROMPT_ANSWER_KEY to prompt("answer prompt body"),
            PROMPT_BUDDY_KEY to prompt("buddy prompt body"),
            PROMPT_EXERCISE_KEY to prompt("exercise prompt body"),
        ),
        providers: List<WireProvider> = listOf(provider()),
        flags: WireFlags = defaultFlags(),
        schema: Int = CONFIG_SCHEMA_VERSION,
        configVersion: String = "rc-7",
        minApp: Int = 1,
        fetchedAt: Long = 0L,
    ) = WirePayload(
        schemaVersion = schema,
        configVersion = configVersion,
        minAppVersionCode = minApp,
        prompts = prompts,
        providers = providers,
        flags = flags,
        fetchedAtMs = fetchedAt,
    )

    private fun manager(
        disk: FakeDisk = FakeDisk(),
        assets: FakeAssets = FakeAssets(bodies()),
        now: Long = 1_700_000_000_000L,
        timeoutMs: Long = 8_000L,
        attempts: Int = 3,
    ) = RemoteConfigManager(
        disk = disk,
        assets = assets,
        appVersionCode = 1,
        nowMs = { now },
        json = remoteJson,
        fetchTimeoutMs = timeoutMs,
        fetchMaxAttempts = attempts,
    )

    private fun fetcherOf(vararg responses: String?): RemoteFetcher {
        var calls = 0
        return RemoteFetcher {
            val response = responses.getOrNull(calls)
            calls++
            response
        }
    }

    // first install with no cached config -> exact bundled fallback
    @Test
    fun first_install_uses_bundled_exact_prompts() {
        val tricky = "  exact \${'$'} body with \n newlines and \${'$'}F = ma\${'$'} — verbatim!  "
        val state = manager(assets = FakeAssets(bodies(answer = tricky))).current
        assertEquals(ConfigSource.BUNDLED, state.source)
        assertEquals(tricky, state.promptText(PROMPT_ANSWER_KEY))
        assertEquals("buddy prompt body", state.promptText(PROMPT_BUDDY_KEY))
        assertFalse(state.stale)
    }

    // invalid cache falls back to bundled
    @Test
    fun corrupt_cache_falls_back_to_bundled() {
        val disk = FakeDisk("{not json")
        val state = manager(disk = disk).current
        assertEquals(ConfigSource.BUNDLED, state.source)
    }

    // valid fetched config activates + persists last-known-good
    @Test
    fun valid_fetch_activates_and_persists() = runBlocking {
        val disk = FakeDisk()
        val manager = manager(disk = disk)
        val outcome = manager.refresh(fetcherOf(remoteJson.encodeToString(payload(configVersion = "rc-8"))))
        assertTrue(outcome is RefreshOutcome.Activated)
        assertEquals(ConfigSource.FETCHED, manager.current.source)
        assertEquals("rc-8", manager.current.payload.configVersion)
        assertEquals(1, disk.writes)
        // A fresh manager over the same disk boots from cache.
        val rebooted = manager(disk = disk)
        assertEquals(ConfigSource.CACHED, rebooted.current.source)
        assertEquals("rc-8", rebooted.current.payload.configVersion)
    }

    // F-01: a cached payload from a newer app must not activate on downgrade.
    @Test
    fun unsupported_cached_payload_is_ignored() {
        val disk = FakeDisk(
            remoteJson.encodeToString(payload(minApp = 999, configVersion = "rc-newer")),
        )
        val state = manager(disk = disk).current
        assertEquals(ConfigSource.BUNDLED, state.source)
        assertTrue(state.payload.configVersion != "rc-newer")
    }

    // F-01: an unsupported fetched payload keeps the old config and is not cached.
    @Test
    fun unsupported_fetch_keeps_current_and_does_not_persist() = runBlocking {
        val disk = FakeDisk()
        val manager = manager(disk = disk)
        val before = manager.current
        val outcome = manager.refresh(
            fetcherOf(remoteJson.encodeToString(payload(minApp = 999, configVersion = "rc-newer"))),
        )
        assertTrue(outcome is RefreshOutcome.InvalidKeptCurrent)
        assertSame(before, manager.current)
        assertEquals(0, disk.writes)
    }

    // malformed JSON keeps current state untouched
    @Test
    fun malformed_json_keeps_current() = runBlocking {
        val manager = manager()
        val before = manager.current
        val outcome = manager.refresh(fetcherOf("{oops"))
        assertTrue(outcome is RefreshOutcome.InvalidKeptCurrent)
        assertEquals(before, manager.current)
    }

    // missing required field rejected
    @Test
    fun missing_field_rejected() = runBlocking {
        val raw = remoteJson.encodeToString(payload()).replace("\"flags\":", "\"flags_removed\":")
        val outcome = manager().refresh(fetcherOf(raw))
        assertTrue(outcome is RefreshOutcome.InvalidKeptCurrent)
    }

    // unknown fields rejected (small strict surface)
    @Test
    fun unknown_field_rejected() {
        // Batch 5A: use CONFIG_SCHEMA_VERSION dynamically so a future schema
        // bump cannot silently break this test (the earlier hardcoded "1"
        // stopped matching when the constant became 2, which made the test
        // do nothing and pass-through the valid payload).
        val raw = remoteJson.encodeToString(payload()).replace(
            "\"schemaVersion\":$CONFIG_SCHEMA_VERSION",
            "\"schemaVersion\":$CONFIG_SCHEMA_VERSION,\"perUser\":{}",
        )
        assertNotNull(validateWirePayloadLenient(raw))
    }

    private fun validateWirePayloadLenient(raw: String): NetworkFailure? = try {
        validateWirePayload(remoteJson.decodeFromString<WirePayload>(raw))
    } catch (e: Exception) {
        NetworkFailure.RemoteConfigInvalid(null, "malformed config payload")
    }

    // unsupported schema version
    @Test
    fun unsupported_schema_rejected() = runBlocking {
        val outcome = manager().refresh(fetcherOf(remoteJson.encodeToString(payload(schema = 999))))
        val result = outcome as RefreshOutcome.InvalidKeptCurrent
        assertTrue(result.failure is NetworkFailure.RemoteConfigInvalid)
    }

    // blank prompt rejected, previous kept
    @Test
    fun blank_prompt_rejected_atomically() = runBlocking {
        val manager = manager()
        val before = manager.current
        val bad = payload(
            prompts = mapOf(
                PROMPT_ANSWER_KEY to prompt("   "),
                PROMPT_BUDDY_KEY to prompt("buddy prompt body"),
                PROMPT_EXERCISE_KEY to prompt("exercise prompt body"),
            ),
        )
        val outcome = manager.refresh(fetcherOf(remoteJson.encodeToString(bad)))
        assertTrue(outcome is RefreshOutcome.InvalidKeptCurrent)
        assertEquals(before, manager.current)
    }

    // missing prompt key rejected
    @Test
    fun missing_prompt_key_rejected() {
        val bad = payload(
            prompts = mapOf(PROMPT_ANSWER_KEY to prompt("answer prompt body")),
        )
        assertTrue(validateWirePayload(bad) is NetworkFailure.RemoteConfigInvalid)
    }

    // oversized prompt rejected
    @Test
    fun oversized_prompt_rejected() {
        val big = "x".repeat(MAX_PROMPT_CHARS + 1)
        val bad = payload(
            prompts = mapOf(
                PROMPT_ANSWER_KEY to WirePrompt(big, "v1", null),
                PROMPT_BUDDY_KEY to prompt("buddy prompt body"),
                PROMPT_EXERCISE_KEY to prompt("exercise prompt body"),
            ),
        )
        assertTrue(validateWirePayload(bad) is NetworkFailure.RemoteConfigInvalid)
    }

    // prompt integrity: sha mismatch rejected, match accepted
    @Test
    fun prompt_sha_mismatch_rejected() {
        val bad = payload(
            prompts = mapOf(
                PROMPT_ANSWER_KEY to prompt("answer prompt body", sha = "deadbeef"),
                PROMPT_BUDDY_KEY to prompt("buddy prompt body"),
                PROMPT_EXERCISE_KEY to prompt("exercise prompt body"),
            ),
        )
        assertTrue(validateWirePayload(bad) is NetworkFailure.RemoteConfigInvalid)
        assertNull(validateWirePayload(payload()))
    }

    // invalid provider URL: http scheme
    @Test
    fun http_provider_url_rejected() {
        assertNotNull(validateProvider(provider(baseUrl = "http://example.com/v1")))
    }

    // invalid provider URL: embedded credentials
    @Test
    fun credentialed_provider_url_rejected() {
        assertNotNull(validateProvider(provider(baseUrl = "https://user:pass@example.com/v1")))
        assertFalse(isValidProviderUrl("https://user:pass@example.com/v1"))
    }

    // invalid provider URL: private/local targets
    @Test
    fun private_provider_urls_rejected() {
        assertFalse(isValidProviderUrl("https://192.168.1.10/v1"))
        assertFalse(isValidProviderUrl("https://10.0.0.5/v1"))
        assertFalse(isValidProviderUrl("https://localhost/v1"))
        assertFalse(isValidProviderUrl("https://127.0.0.1/v1"))
        assertFalse(isValidProviderUrl("file:///etc/passwd"))
        assertTrue(isValidProviderUrl("https://generativelanguage.googleapis.com"))
        // Explicit allowlist is the only escape hatch.
        assertTrue(isValidProviderUrl("https://10.0.0.5/v1", allowlistedHosts = setOf("10.0.0.5")))
    }

    // unsupported provider protocol
    @Test
    fun unsupported_protocol_rejected() {
        assertNotNull(validateProvider(provider(protocol = "CARRIER_PIGEON")))
    }

    // unsupported auth scheme
    @Test
    fun unsupported_auth_scheme_rejected() {
        assertNotNull(validateProvider(provider(auth = "QUERY_PARAM_KEY")))
    }

    // duplicate provider ids rejected
    @Test
    fun duplicate_provider_ids_rejected() {
        assertTrue(validateWirePayload(payload(providers = listOf(provider(), provider()))) is NetworkFailure.RemoteConfigInvalid)
    }

    // secret values rejected wherever they hide
    @Test
    fun secret_in_prompt_rejected() {
        val bad = payload(
            prompts = mapOf(
                PROMPT_ANSWER_KEY to prompt("body with AIzaCanarySecretKey1234567890 inside"),
                PROMPT_BUDDY_KEY to prompt("buddy prompt body"),
                PROMPT_EXERCISE_KEY to prompt("exercise prompt body"),
            ),
        )
        val failure = validateWirePayload(bad)
        assertTrue(failure is NetworkFailure.RemoteConfigInvalid)
    }

    @Test
    fun secret_in_provider_rejected() {
        val bad = provider().copy(displayName = "x service_role y")
        assertTrue(validateWirePayload(payload(providers = listOf(bad))) is NetworkFailure.RemoteConfigInvalid)
    }

    // config fetch timeout keeps current (fast: injected bounds)
    @Test
    fun fetch_timeout_keeps_current() = runBlocking {
        val manager = manager(timeoutMs = 50L, attempts = 2)
        val before = manager.current
        var calls = 0
        val outcome = manager.refresh(RemoteFetcher {
            calls++
            delay(5_000L)
            null
        })
        assertEquals(RefreshOutcome.FetchUnavailable, outcome)
        assertEquals(before, manager.current)
        assertEquals(2, calls)
    }

    // null transport keeps current without looping
    @Test
    fun null_fetch_bounded_and_keeps_current() = runBlocking {
        var calls = 0
        val manager = manager(attempts = 3)
        val before = manager.current
        val outcome = manager.refresh(RemoteFetcher {
            calls++
            null
        })
        assertEquals(RefreshOutcome.FetchUnavailable, outcome)
        assertEquals(before, manager.current)
        assertEquals(3, calls)
    }

    // stale cached config stays usable and is flagged
    @Test
    fun stale_cache_usable_and_flagged() {
        val now = 1_700_000_000_000L
        val cached = remoteJson.encodeToString(payload(fetchedAt = now - MAX_CACHED_AGE_MS - 1))
        val state = manager(disk = FakeDisk(cached), now = now).current
        assertEquals(ConfigSource.CACHED, state.source)
        assertTrue(state.stale)
        assertEquals("answer prompt body", state.promptText(PROMPT_ANSWER_KEY))
        val fresh = remoteJson.encodeToString(payload(fetchedAt = now - 1_000L))
        val freshState = manager(disk = FakeDisk(fresh), now = now).current
        assertFalse(freshState.stale)
    }

    // atomic rollback: multi-error payload changes nothing, writes nothing
    @Test
    fun multi_error_payload_changes_nothing() = runBlocking {
        val disk = FakeDisk()
        val manager = manager(disk = disk)
        val before = manager.current
        val bad = payload(
            schema = CONFIG_SCHEMA_VERSION,
            prompts = mapOf(PROMPT_ANSWER_KEY to prompt("only one")),
            providers = listOf(provider(protocol = "NOPE")),
        )
        val outcome = manager.refresh(fetcherOf(remoteJson.encodeToString(bad)))
        assertTrue(outcome is RefreshOutcome.InvalidKeptCurrent)
        assertEquals(before, manager.current)
        assertEquals(0, disk.writes)
    }

    // feature kill switches
    @Test
    fun kill_switches_evaluated() {
        val off = defaultFlags().copy(generationEnabled = false)
        assertFalse(off.isToolEnabled(Tool.ANSWER))
        assertFalse(off.isToolEnabled(Tool.BUDDY))
        assertFalse(off.isToolEnabled(Tool.EXERCISE))
        val buddyOff = defaultFlags().copy(buddyEnabled = false)
        assertTrue(buddyOff.isToolEnabled(Tool.ANSWER))
        assertFalse(buddyOff.isToolEnabled(Tool.BUDDY))
        assertTrue(buddyOff.isToolEnabled(Tool.EXERCISE))
    }

    // app-version gating
    @Test
    fun min_version_gate() {
        assertTrue(payload(minApp = 1).isAppSupported(1))
        assertFalse(payload(minApp = 999).isAppSupported(1))
        // Gating never invalidates an otherwise good payload.
        assertNull(validateWirePayload(payload(minApp = 999)))
    }

    // bundled defaults are internally valid
    @Test
    fun bundled_defaults_validate() {
        val bundled = bundledPayload(FakeAssets(bodies()))
        assertNull(validateWirePayload(bundled))
        assertEquals(DEFAULT_PROVIDER_ID, bundled.providers.first().providerId)
    }

    // default catalog entries are individually valid
    @Test
    fun default_catalog_valid() {
        assertTrue(defaultProviders().isNotEmpty())
        for (entry in defaultProviders()) {
            assertNull("default provider invalid: ${entry.providerId}", validateProvider(entry))
            assertTrue(entry.generationModelId.isNotBlank())
        }
    }

    // embedding model stays fixed and out of the wire schema
    @Test
    fun embedding_model_fixed_and_unconfigured() {
        assertEquals("gemini-embedding-2", EMBEDDING_MODEL)
        val encoded = remoteJson.encodeToString(payload())
        assertFalse(encoded.contains("embedding", ignoreCase = true))
        // Buddy threshold constant preserved from Phase 1.
        assertEquals(0.60, RemoteConfigSnapshot.BUDDY_FALLBACK_THRESHOLD, 0.0)
    }

    // ---- update announcement decision (release workflow) ----

    private fun payloadWithUpdate(
        latest: Int = 2,
        title: String = "Version 1.1 is ready",
        body: String = "Faster answers and bug fixes.",
        url: String = "https://penguiniq.example/download",
    ): WirePayload = payload().copy(
        updateLatestVersionCode = latest,
        updateTitle = title,
        updateBody = body,
        updateUrl = url,
    )

    @Test
    fun update_shows_for_newer_unsnoozed_version() {
        val announcement = updateAnnouncementFor(payloadWithUpdate(), installedVersionCode = 1)
        assertNotNull(announcement)
        assertEquals(2, announcement?.versionCode)
        assertEquals("Version 1.1 is ready", announcement?.title)
    }

    @Test
    fun update_hidden_when_not_newer() {
        assertNull(updateAnnouncementFor(payloadWithUpdate(latest = 1), installedVersionCode = 1))
        assertNull(updateAnnouncementFor(payloadWithUpdate(latest = 0), installedVersionCode = 1))
    }

    @Test
    fun update_snoozed_version_hidden_until_expiry_then_reminds() {
        val now = 1_000_000L
        // Snoozed and not yet expired: hidden.
        assertNull(
            updateAnnouncementFor(
                payloadWithUpdate(), installedVersionCode = 1,
                snoozedVersionCode = 2, snoozeUntilMs = now + 60_000, nowMs = now,
            ),
        )
        // Snooze expired (the 7-day reminder): shows again.
        assertNotNull(
            updateAnnouncementFor(
                payloadWithUpdate(), installedVersionCode = 1,
                snoozedVersionCode = 2, snoozeUntilMs = now, nowMs = now,
            ),
        )
        // A newer version than the snoozed one always shows.
        assertNotNull(
            updateAnnouncementFor(
                payloadWithUpdate(latest = 3), installedVersionCode = 1,
                snoozedVersionCode = 2, snoozeUntilMs = now + 60_000, nowMs = now,
            ),
        )
    }

    @Test
    fun update_falls_back_to_website_url_when_payload_url_blank() {
        val announcement = updateAnnouncementFor(
            payloadWithUpdate(url = ""),
            installedVersionCode = 1,
            fallbackUrl = "https://penguiniq.example/download",
        )
        assertEquals("https://penguiniq.example/download", announcement?.url)
        // Both blank: silent, never a broken dialog. (Explicit empty fallback:
        // the production default is the live website URL since v1.0.)
        assertNull(
            updateAnnouncementFor(
                payloadWithUpdate(url = ""),
                installedVersionCode = 1,
                fallbackUrl = "",
            )
        )
    }

    @Test
    fun update_hidden_when_copy_or_url_incomplete() {
        assertNull(updateAnnouncementFor(payloadWithUpdate(title = " "), installedVersionCode = 1))
        assertNull(updateAnnouncementFor(payloadWithUpdate(body = ""), installedVersionCode = 1))
        assertNull(updateAnnouncementFor(payloadWithUpdate(url = "http://insecure.example/x"), installedVersionCode = 1))
        assertNull(updateAnnouncementFor(payloadWithUpdate(url = "https://exam ple.com/x"), installedVersionCode = 1))
    }

    @Test
    fun update_bundled_defaults_announce_nothing() {
        val bundled = bundledPayload(FakeAssets(bodies()))
        assertNull(updateAnnouncementFor(bundled, installedVersionCode = 1))
    }
}
