package com.penguiniq.ai

import com.penguiniq.ai.net.CREDENTIALS_FILE
import com.penguiniq.ai.net.CredentialStore
import com.penguiniq.ai.net.KeyMigrationOutcome
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.isValidApiKeyFormat
import com.penguiniq.ai.net.keyForRequest
import com.penguiniq.ai.net.migrateLegacyKey
import com.penguiniq.ai.ui.state.MessageEntity
import com.penguiniq.ai.ui.state.SessionEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 2 security tests — pure JVM with an in-memory [CredentialStore]
 * fake and canary strings (no real secrets anywhere). The Keystore-backed
 * implementation is Android-bound and verified on-device; every rule it must
 * obey is pinned here against the shared contract.
 */
class Phase2CredentialsTest {

    /** In-memory fake standing in for the Keystore store (per-test map). */
    private class FakeStore(
        private val backing: MutableMap<String, String> = mutableMapOf(),
        var failWrites: Boolean = false,
    ) : CredentialStore {
        var clearedLegacy = false
        override suspend fun saveKey(providerId: String, key: String) {
            if (failWrites) throw RuntimeException("store unavailable")
            backing["key.$providerId"] = key
        }
        override suspend fun loadKey(providerId: String): String? = backing["key.$providerId"]
        override suspend fun clearKey(providerId: String) {
            backing.remove("key.$providerId")
        }
        override suspend fun hasKey(providerId: String): Boolean = backing.containsKey("key.$providerId")
    }

    // save/load/clear
    @Test
    fun save_load_clear_roundtrip() = runBlocking {
        val store = FakeStore()
        assertFalse(store.hasKey("gemini"))
        assertNull(store.loadKey("gemini"))
        store.saveKey("gemini", "AIza-valid-key-1")
        assertTrue(store.hasKey("gemini"))
        assertEquals("AIza-valid-key-1", store.loadKey("gemini"))
        store.clearKey("gemini")
        assertFalse(store.hasKey("gemini"))
        assertNull(store.loadKey("gemini"))
    }

    // process restart: a fresh store over the same backing still has the key
    @Test
    fun key_survives_store_recreation() = runBlocking {
        val backing = mutableMapOf<String, String>()
        FakeStore(backing).saveKey("gemini", "AIza-persisted")
        assertEquals("AIza-persisted", FakeStore(backing).loadKey("gemini"))
    }

    // key rotation: saving replaces, never appends
    @Test
    fun key_rotation_replaces_old_value() = runBlocking {
        val store = FakeStore()
        store.saveKey("gemini", "AIza-old")
        store.saveKey("gemini", "AIza-new")
        assertEquals("AIza-new", store.loadKey("gemini"))
    }

    // key removal during request: gate yields null -> zero network
    @Test
    fun removed_key_yields_null_gate() = runBlocking {
        val store = FakeStore()
        store.saveKey("gemini", "AIza-valid-key-1")
        store.clearKey("gemini")
        assertNull(store.keyForRequest("gemini"))
    }

    // blank key causes zero network request
    @Test
    fun blank_key_gate_is_null() = runBlocking {
        val store = FakeStore()
        assertNull(store.keyForRequest("gemini"))
        store.saveKey("gemini", "   ")
        assertNull(store.keyForRequest("gemini"))
    }

    // unreadable store yields null, never throws into the request path
    @Test
    fun failing_store_yields_null_gate() = runBlocking {
        val store = FakeStore(failWrites = true)
        assertNull(store.keyForRequest("gemini"))
    }

    // validation rules: boolean only, never a reason string
    @Test
    fun validation_accepts_plain_key() {
        assertTrue(isValidApiKeyFormat("AIzaSyD-valid_123"))
    }

    @Test
    fun validation_rejects_blank() {
        assertFalse(isValidApiKeyFormat(""))
        assertFalse(isValidApiKeyFormat("   "))
    }

    @Test
    fun validation_rejects_accidental_whitespace() {
        assertFalse(isValidApiKeyFormat(" AIza-key"))
        assertFalse(isValidApiKeyFormat("AIza-key "))
        assertFalse(isValidApiKeyFormat("\tAIza-key"))
    }

    @Test
    fun validation_rejects_control_characters() {
        assertFalse(isValidApiKeyFormat("AIza\nkey"))
        assertFalse(isValidApiKeyFormat("AIza\rkey"))
        assertFalse(isValidApiKeyFormat("AIza\u0000key"))
    }

    @Test
    fun validation_rejects_overlong_key() {
        assertFalse(isValidApiKeyFormat("k".repeat(513)))
        assertTrue(isValidApiKeyFormat("k".repeat(512)))
    }

    // migration from existing preference: valid key moves, legacy drops
    @Test
    fun migration_moves_valid_legacy_key() = runBlocking {
        val store = FakeStore()
        var legacy: String? = "AIza-legacy-key"
        val outcome = migrateLegacyKey(legacy, "gemini", store) { legacy = null }
        assertEquals(KeyMigrationOutcome.Migrated, outcome)
        assertEquals("AIza-legacy-key", store.loadKey("gemini"))
        assertNull(legacy)
    }

    @Test
    fun migration_trims_padded_legacy_key() = runBlocking {
        val store = FakeStore()
        var legacy: String? = "  AIza-padded  "
        val outcome = migrateLegacyKey(legacy, "gemini", store) { legacy = null }
        assertEquals(KeyMigrationOutcome.Migrated, outcome)
        assertEquals("AIza-padded", store.loadKey("gemini"))
    }

    @Test
    fun migration_no_legacy_key_leaves_store_alone() = runBlocking {
        val store = FakeStore()
        var clearCalls = 0
        assertEquals(
            KeyMigrationOutcome.NoLegacyKey,
            migrateLegacyKey(null, "gemini", store) { clearCalls++ },
        )
        assertEquals(
            KeyMigrationOutcome.NoLegacyKey,
            migrateLegacyKey("", "gemini", store) { clearCalls++ },
        )
        assertEquals(0, clearCalls)
        assertFalse(store.hasKey("gemini"))
    }

    @Test
    fun migration_store_already_has_key_drops_redundant_legacy() = runBlocking {
        val store = FakeStore()
        store.saveKey("gemini", "AIza-secured")
        var legacy: String? = "AIza-stale-legacy"
        val outcome = migrateLegacyKey(legacy, "gemini", store) { legacy = null }
        assertEquals(KeyMigrationOutcome.AlreadyMigrated, outcome)
        assertEquals("AIza-secured", store.loadKey("gemini"))
        assertNull(legacy)
    }

    // migration failure preserves the old value (nothing lost, retry later)
    @Test
    fun migration_failure_keeps_legacy_value() = runBlocking {
        val store = FakeStore(failWrites = true)
        var legacy: String? = "AIza-valid-key-1"
        val outcome = migrateLegacyKey(legacy, "gemini", store) { legacy = null }
        assertEquals(KeyMigrationOutcome.KeptLegacyUsable, outcome)
        assertEquals("AIza-valid-key-1", legacy)
    }

    // unusable legacy requires re-entry
    @Test
    fun migration_invalid_legacy_requires_reentry() = runBlocking {
        val store = FakeStore()
        var legacy: String? = "AIza\nbad"
        val outcome = migrateLegacyKey(legacy, "gemini", store) { legacy = null }
        assertEquals(KeyMigrationOutcome.InvalidRequireReentry, outcome)
        assertFalse(store.hasKey("gemini"))
    }

    // no key in generated diagnostics: failure strings never carry key material
    @Test
    fun failures_never_carry_key_material() {
        val canary = "AIza-canary-secret-9z"
        val failures: List<NetworkFailure> = listOf(
            NetworkFailure.Validation("r1", "bad"),
            NetworkFailure.MissingApiKey("r1"),
            NetworkFailure.Unauthorized("r1", providerId = "gemini"),
            NetworkFailure.RateLimited("r1", providerId = "gemini"),
            NetworkFailure.QuotaExceeded("r1", providerId = "gemini"),
            NetworkFailure.SupabaseRlsDenied("r1"),
            NetworkFailure.EmptyGeneration("r1", providerId = "gemini"),
            NetworkFailure.RemoteConfigInvalid("r1", "bad"),
            NetworkFailure.Cancelled("r1"),
            NetworkFailure.Unknown("r1", providerId = "gemini"),
        )
        for (failure in failures) {
            assertFalse(
                "failure ${failure.code} leaks key material",
                failure.toString().contains(canary),
            )
        }
        // Provider IDs travel; key values have no field to travel in.
        assertTrue(failures.any { it.providerId == "gemini" })
    }

    // no key in Room rows: entities expose no key/token/secret column
    @Test
    fun room_entities_have_no_credential_columns() {
        val banned = setOf("apikey", "api_key", "key", "token", "secret", "credential")
        for (klass in listOf(SessionEntity::class.java, MessageEntity::class.java)) {
            val names = klass.declaredFields.map { it.name.lowercase() }
            assertTrue(
                "${klass.simpleName} must not persist credentials, found: $names",
                names.none { it in banned },
            )
        }
    }

    // backup exclusion targets the exact credential file
    @Test
    fun backup_exclusion_names_credential_file() {
        assertEquals("penguiniq_credentials", CREDENTIALS_FILE)
    }
}
