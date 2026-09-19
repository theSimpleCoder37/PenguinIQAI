package com.penguiniq.ai.net

/*
 * Phase 2 — Credential abstraction (UI-free, dependency-free).
 *
 * The ViewModel talks only to [CredentialStore]. Provider IDs are opaque
 * strings kept separate from key values. Nothing here logs, persists to
 * Room/DataStore, or touches the network: implementations own at-rest
 * encryption (see KeystoreCredentialStore).
 */

/** Default provider carrying the user's Gemini key. */
const val DEFAULT_PROVIDER_ID = "gemini"

/** Maximum accepted key length (paste-accident guard, not a format oracle). */
const val MAX_API_KEY_LENGTH = 512

/**
 * Opaque per-provider secret storage. Implementations must encrypt at rest
 * with Android Keystore and must never log values.
 */
interface CredentialStore {
    suspend fun saveKey(providerId: String, key: String)
    suspend fun loadKey(providerId: String): String?
    suspend fun clearKey(providerId: String)
    suspend fun hasKey(providerId: String): Boolean
}

/**
 * Format gate. Returns a bare Boolean on purpose: no reason strings, so a
 * failure can never reveal the expected key format. Checks: non-blank, no
 * accidental leading/trailing whitespace, reasonable max length, and no
 * embedded newline/control characters. No provider-specific pattern guesses.
 */
fun isValidApiKeyFormat(key: String): Boolean {
    if (key.isEmpty()) return false
    if (key.length > MAX_API_KEY_LENGTH) return false
    if (key != key.trim()) return false
    if (key.any { it.isISOControl() }) return false
    return true
}

/**
 * Resolves the key for exactly one request, or null when no request may be
 * sent. A blank, missing, unreadable, or malformed stored value yields null,
 * so a blank key can never cause a network request. Callers map null to
 * [NetworkFailure.MissingApiKey] without sending anything.
 */
suspend fun CredentialStore.keyForRequest(providerId: String): String? {
    val raw = try {
        loadKey(providerId)
    } catch (e: Exception) {
        return null
    }
    if (raw.isNullOrBlank()) return null
    val trimmed = raw.trim()
    if (!isValidApiKeyFormat(trimmed)) return null
    return trimmed
}

/** Migration result. Never carries key material. */
sealed interface KeyMigrationOutcome {
    /** No legacy value existed; nothing to do. */
    data object NoLegacyKey : KeyMigrationOutcome

    /** Store already held the key; redundant legacy copy dropped. */
    data object AlreadyMigrated : KeyMigrationOutcome

    /** Legacy value moved into the secure store; legacy copy dropped. */
    data object Migrated : KeyMigrationOutcome

    /**
     * The secure write failed. The legacy value was left in place because it
     * is still safely usable — the user is NOT locked out and no valid key
     * was lost. The caller must NOT mark migration complete.
     */
    data object KeptLegacyUsable : KeyMigrationOutcome

    /** Legacy value was unusable; it was dropped and the user must re-enter. */
    data object InvalidRequireReentry : KeyMigrationOutcome
}

/**
 * Moves a plaintext legacy key into [store] without ever losing a valid key.
 *
 * - blank legacy -> [KeyMigrationOutcome.NoLegacyKey], store untouched.
 * - store already has a key -> legacy copy dropped ([AlreadyMigrated]).
 * - valid legacy -> saved (trimmed), then legacy dropped ([Migrated]).
 * - store write throws -> legacy kept as-is ([KeptLegacyUsable]).
 * - unusable legacy (blank after trim / fails format) -> dropped
 *   ([InvalidRequireReentry]); the user re-enters.
 *
 * Logs nothing and throws nothing carrying key material: store failures are
 * swallowed into [KeptLegacyUsable], and [clearLegacy] failures also fall
 * back to [KeptLegacyUsable] so the next boot retries.
 */
suspend fun migrateLegacyKey(
    legacyKey: String?,
    providerId: String,
    store: CredentialStore,
    clearLegacy: suspend () -> Unit,
): KeyMigrationOutcome {
    if (legacyKey.isNullOrEmpty()) return KeyMigrationOutcome.NoLegacyKey
    val storeHasKey = try {
        store.hasKey(providerId)
    } catch (e: Exception) {
        false
    }
    if (storeHasKey) {
        return if (clearLegacySafe(clearLegacy)) {
            KeyMigrationOutcome.AlreadyMigrated
        } else {
            KeyMigrationOutcome.KeptLegacyUsable
        }
    }
    val trimmed = legacyKey.trim()
    if (trimmed.isEmpty() || !isValidApiKeyFormat(trimmed)) {
        // Unusable value (only whitespace, or control characters, or past the
        // length guard): drop it so it can never be read as a credential, and
        // require re-entry. Clearing best-effort; a failed drop simply retries
        // next boot and is harmless because the value is unusable either way.
        clearLegacySafe(clearLegacy)
        return KeyMigrationOutcome.InvalidRequireReentry
    }
    try {
        store.saveKey(providerId, trimmed)
    } catch (e: Exception) {
        return KeyMigrationOutcome.KeptLegacyUsable
    }
    return if (clearLegacySafe(clearLegacy)) {
        KeyMigrationOutcome.Migrated
    } else {
        // Key is secured, but the plaintext copy survived: report usable so
        // the next boot retries the drop via the AlreadyMigrated path.
        KeyMigrationOutcome.KeptLegacyUsable
    }
}

private suspend fun clearLegacySafe(clearLegacy: suspend () -> Unit): Boolean =
    try {
        clearLegacy()
        true
    } catch (e: Exception) {
        false
    }
