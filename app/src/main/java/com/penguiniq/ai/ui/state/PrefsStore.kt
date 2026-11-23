package com.penguiniq.ai.ui.state

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.DEFAULT_PROVIDER_ID
import com.penguiniq.ai.ui.theme.ThemePref
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/*
 * PrefsStore — DataStore-backed persisted prefs (frontend.md §8; roadmap 5.5).
 * Keys: klass, themePref, tool, subject, chapter, buddyMode,
 *       activeIds (map tool→id encoded as a set of "tool:id" strings),
 *       providerId + keyMigrated (Phase 2 credential metadata).
 * Phase 2: the user key is NEVER stored here. `setup.apiKey` remains only as
 * a legacy migration source: it is read once at boot, moved into the
 * Keystore-backed CredentialStore, and removed. showKey is deliberately NOT
 * persisted (forced false on load — §8).
 */

private val Context.dataStore by preferencesDataStore(name = "penguiniq")

data class PersistedPrefs(
    val klass: String? = null,
    /**
     * Legacy plaintext key (pre-Phase 2). Migration source only: read once at
     * boot, moved to CredentialStore, then removed. Never written by new code.
     */
    val legacyApiKey: String = "",
    /** Selected provider ID (opaque string, no secret). */
    val providerId: String = DEFAULT_PROVIDER_ID,
    /** True once the legacy key has been migrated out of DataStore. */
    val keyMigrated: Boolean = false,
    val themePref: ThemePref = ThemePref.SYSTEM,
    val tool: Tool? = null,
    val subject: String? = null,
    val chapter: String? = null,
    val buddyMode: BuddyMode = BuddyMode.SIMPLE,
    val activeIds: Map<Tool, String?> = emptyMap(),
    val seeded: Boolean = false,
    val splashSeen: Boolean = false,
    /** Batch 1 / P0-fix (#3): persisted composer draft; survives process death. */
    val draft: String = "",
)

class PrefsStore(private val context: Context) {

    private object Keys {
        val KLASS = stringPreferencesKey("setup.klass")
        /** Legacy only: read for migration, removed after. Never written. */
        val API_KEY = stringPreferencesKey("setup.apiKey")
        val PROVIDER_ID = stringPreferencesKey("setup.providerId")
        val KEY_MIGRATED = booleanPreferencesKey("setup.keyMigrated")
        val THEME = stringPreferencesKey("themePref")
        val TOOL = stringPreferencesKey("tool")
        val SUBJECT = stringPreferencesKey("subject")
        val CHAPTER = stringPreferencesKey("chapter")
        val BUDDY_MODE = stringPreferencesKey("buddyMode")
        val ACTIVE_IDS = stringSetPreferencesKey("activeIds")
        val SEEDED = booleanPreferencesKey("seeded")
        val SPLASH_SEEN = booleanPreferencesKey("splashSeen")
        val DRAFT = stringPreferencesKey("draft")
    }

    val prefs: Flow<PersistedPrefs> = context.dataStore.data.map { p ->
        PersistedPrefs(
            klass = p[Keys.KLASS],
            legacyApiKey = p[Keys.API_KEY] ?: "",
            providerId = p[Keys.PROVIDER_ID] ?: DEFAULT_PROVIDER_ID,
            keyMigrated = p[Keys.KEY_MIGRATED] ?: false,
            themePref = enumOr(p[Keys.THEME], ThemePref.SYSTEM),
            tool = p[Keys.TOOL]?.let { Tool.fromId(it) },
            subject = p[Keys.SUBJECT],
            chapter = p[Keys.CHAPTER],
            buddyMode = enumOr(p[Keys.BUDDY_MODE], BuddyMode.SIMPLE),
            activeIds = (p[Keys.ACTIVE_IDS] ?: emptySet()).mapNotNull { entry ->
                val idx = entry.indexOf(':')
                if (idx <= 0) return@mapNotNull null
                val tool = Tool.fromId(entry.substring(0, idx)) ?: return@mapNotNull null
                tool to entry.substring(idx + 1).ifEmpty { null }
            }.toMap(),
            seeded = p[Keys.SEEDED] ?: false,
            splashSeen = p[Keys.SPLASH_SEEN] ?: false,
            draft = p[Keys.DRAFT] ?: "",
        )
    }

    suspend fun snapshot(): PersistedPrefs = prefs.first()

    suspend fun saveSnapshot(
        klass: String?,
        themePref: ThemePref,
        tool: Tool?,
        subject: String?,
        chapter: String?,
        buddyMode: BuddyMode,
        activeIds: Map<Tool, String?>,
        providerId: String,
        keyMigrated: Boolean,
        seeded: Boolean? = null,
        draft: String? = null,
    ) {
        context.dataStore.edit { p ->
            putOrRemove(p, Keys.KLASS, klass)
            p[Keys.THEME] = themePref.name
            putOrRemove(p, Keys.TOOL, tool?.id)
            putOrRemove(p, Keys.SUBJECT, subject)
            putOrRemove(p, Keys.CHAPTER, chapter) // H1: null = key REMOVE, purani chapter clear
            p[Keys.BUDDY_MODE] = buddyMode.name
            p[Keys.ACTIVE_IDS] = activeIds.entries.map { (t, id) -> "${t.id}:${id ?: ""}" }.toSet()
            p[Keys.PROVIDER_ID] = providerId
            p[Keys.KEY_MIGRATED] = keyMigrated
            seeded?.let { p[Keys.SEEDED] = it }
            // Batch 1 / P0-fix (#3): caller may pass the current draft to keep
            // DataStore in sync (used by persist() so send/newChat/pickTool
            // clear the persisted draft at the same instant they clear state).
            // Null = leave the persisted draft untouched (used by boot's
            // saveSnapshot which restores it from prefs first).
            draft?.let { p[Keys.DRAFT] = it }
        }
    }

    /** Removes the legacy plaintext key after (or during) migration. */
    suspend fun clearLegacyApiKey() {
        context.dataStore.edit { p ->
            p.remove(Keys.API_KEY)
        }
    }

    /** H1: null value ka matlab "field clear karo" — partial save() yeh express nahi kar sakta tha. */
    private fun <T> putOrRemove(
        p: androidx.datastore.preferences.core.MutablePreferences,
        key: androidx.datastore.preferences.core.Preferences.Key<T>,
        value: T?,
    ) {
        if (value == null) p.remove(key) else p[key] = value
    }

    companion object {
        /** Migration helper (task 5.8): parse an enum name, falling back on invalid values. */
        inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
            enumValues<T>().firstOrNull { it.name == name } ?: default

         /** Chapter valid only if it belongs to the subject's corpus (task 5.8). */
        fun chapterValid(subject: String?, chapter: String?): Boolean =
            subject != null && chapter != null &&
                (com.penguiniq.ai.data.Syllabus.SUBJECTS[subject]?.contains(chapter) == true)
    }

    suspend fun markSplashSeen() {
        context.dataStore.edit { p ->
            p[Keys.SPLASH_SEEN] = true
        }
    }

    /**
     * Batch 1 / P0-fix (#3): debounced draft persistence. Called from the
     * ViewModel's SetDraft handler after a 500 ms quiet window, so fast
     * typing does not generate per-keystroke disk writes.
     */
    suspend fun saveDraft(text: String) {
        context.dataStore.edit { p ->
            p[Keys.DRAFT] = text
        }
    }
}
