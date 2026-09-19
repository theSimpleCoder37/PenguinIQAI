package com.penguiniq.ai.net

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Phase 2 — Keystore-backed credential storage (no UI, no network).
 *
 * Keys live in EncryptedSharedPreferences (AES256-SIV key wrap +
 * AES256-GCM values, master key in Android Keystore) under
 * [CREDENTIALS_FILE]. The file is excluded from Android backup
 * (backup_rules.xml + data_extraction_rules.xml). Values are never logged.
 */

const val CREDENTIALS_FILE = "penguiniq_credentials"

private fun credentialKey(providerId: String): String = "key.$providerId"

class KeystoreCredentialStore(context: Context) : CredentialStore {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            CREDENTIALS_FILE,
            masterKeyAlias,
            appContext,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    override suspend fun saveKey(providerId: String, key: String): Unit = withContext(Dispatchers.IO) {
        prefs.edit().putString(credentialKey(providerId), key).apply()
    }

    override suspend fun loadKey(providerId: String): String? = withContext(Dispatchers.IO) {
        prefs.getString(credentialKey(providerId), null)
    }

    override suspend fun clearKey(providerId: String): Unit = withContext(Dispatchers.IO) {
        prefs.edit().remove(credentialKey(providerId)).apply()
    }

    override suspend fun hasKey(providerId: String): Boolean = withContext(Dispatchers.IO) {
        prefs.contains(credentialKey(providerId))
    }
}
