package com.penguiniq.ai.net

import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

/*
 * Phase 4 — Firebase configuration path (UI-free, publish-free).
 *
 * Uses the actual Firebase project from app/google-services.json (package
 * com.penguiniq.ai). This phase wires initialization + a fetch transport
 * only: it NEVER publishes Remote Config values (explicit user approval is
 * required for that in a later phase), and refresh keeps resolving to
 * bundled/cached until a parameter name is approved from the console.
 */

/** Project identity check for the gate report (no secrets involved). */
fun firebaseProjectIdOrNull(): String? = try {
    FirebaseApp.getInstance().options.projectId
} catch (e: Exception) {
    null
} catch (e: NoClassDefFoundError) {
    null
}

/**
 * Fetches one approved Remote Config string parameter and returns its raw
 * JSON, or null when unavailable/blank. The parameter name must come from
 * the Firebase console definition — it is a constructor argument precisely
 * so no name is invented here.
 */
class FirebaseRemoteFetcher(private val configParam: String) : RemoteFetcher {
    override suspend fun fetchJson(): String? {
        val config = try {
            FirebaseRemoteConfig.getInstance()
        } catch (e: Exception) {
            return null
        }
        try {
            config.setConfigSettingsAsync(
                FirebaseRemoteConfigSettings.Builder()
                    .setMinimumFetchIntervalInSeconds(3600L)
                    .setFetchTimeoutInSeconds(60L)
                    .build(),
            )
        } catch (e: Exception) {
            return null
        }
        val activated = try {
            awaitFetchAndActivate(config)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        if (!activated) return null
        return try {
            config.getString(configParam).takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun awaitFetchAndActivate(config: FirebaseRemoteConfig): Boolean =
        suspendCancellableCoroutine { cont ->
            val task = config.fetchAndActivate()
            task.addOnSuccessListener { cont.resumeWith(Result.success(it)) }
            task.addOnFailureListener { cont.resumeWith(Result.success(false)) }
            task.addOnCanceledListener { cont.cancel(CancellationException("firebase fetch cancelled")) }
        }
}
