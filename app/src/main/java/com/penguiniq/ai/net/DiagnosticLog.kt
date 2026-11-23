package com.penguiniq.ai.net

import com.penguiniq.ai.BuildConfig

/**
 * Debug-only diagnostics for the network layer.
 *
 * Release builds compile the call away, so no provider detail, prompt text,
 * question text, response body, or image data can be logged in production.
 * Callers must still keep messages redacted (failure code / stage / status
 * only — never keys, bodies, prompts, or model output).
 */
internal object DiagnosticLog {
    val enabled: Boolean = BuildConfig.DEBUG

    inline fun log(message: () -> String) {
        if (enabled) println(message())
    }
}
