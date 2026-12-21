package com.penguiniq.ai.net

/*
 * Phase 7 — Student-friendly error mapping (foundation).
 *
 * The ViewModel catches BridgedFailure and stamps this message onto the
 * trailing AI bubble (or an exercise toast). Raw diagnostics (status codes,
 * bodies, SQL, key material) never reach the UI — only these short,
 * actionable English strings consistent with the existing copy style.
 * `Cancelled` maps to null: the user cancelled, so the state resets silently.
 */

/** Student-facing message for a typed failure, or null when silent (Cancelled). */
fun friendlyMessage(f: NetworkFailure): String? = when (f) {
    is NetworkFailure.MissingApiKey ->
        "Your key is not set up yet. Open Settings and add your free key."
    is NetworkFailure.Unauthorized, is NetworkFailure.Forbidden ->
        "Your key isn't working. Open Settings to check it, or get a new free key."
    is NetworkFailure.RateLimited -> {
        val base = "You have used today's limit for this key. It resets at ${UsageCalculator.formatResetIstLabel()}."
        val mins = f.retryAfterSecs?.let { ((it + 59) / 60).coerceAtLeast(1) }
        if (mins != null) "$base Try again in about $mins minutes." else base
    }
    is NetworkFailure.QuotaExceeded ->
        "You have used today's limit for this key. It resets at ${UsageCalculator.formatResetIstLabel()}."
    is NetworkFailure.Offline, is NetworkFailure.Dns ->
        "No internet connection. Check your network and try again."
    is NetworkFailure.Timeout ->
        "This took too long. Check your internet and try again."
    is NetworkFailure.Tls ->
        "Your internet isn't stable right now. Try again."
    is NetworkFailure.SupabaseRlsDenied ->
        "Textbook data couldn't be reached right now. Please try again in a bit."
    is NetworkFailure.RemoteConfigUnavailable ->
        "Couldn't load app settings. Your last saved settings will be used."
    is NetworkFailure.RemoteConfigInvalid ->
        "App settings update was invalid. Your saved settings will be used."
    is NetworkFailure.EmptyContext ->
        "This topic may not be in the selected textbook section. Try another chapter, or ask it differently."
    is NetworkFailure.EmptyGeneration ->
        "No answer came back. Please try again."
    is NetworkFailure.MalformedResponse ->
        "The answer didn't come through properly. Please try again."
    is NetworkFailure.UnsupportedImage ->
        "That image couldn't be used. Try a clearer photo."
    is NetworkFailure.UnsupportedProviderCapability -> when (f.capability) {
        "retrieval" -> "Textbook search is temporarily unavailable. Please try again in a bit."
        "generation" -> "This AI provider is currently unavailable."
        else -> "This feature isn't available with your current setup."
    }
    is NetworkFailure.Validation -> validationMessage(f.reason)
    is NetworkFailure.Cancelled -> null
    is NetworkFailure.Unknown ->
        if (f.httpStatus != null && f.httpStatus in 500..599) {
            "PenguinIQ AI's server didn't respond. Try again in a moment."
        } else {
            "PenguinIQ AI didn't send an answer. Check your internet and try again."
        }
}

private fun validationMessage(reason: String): String {
    val r = reason.lowercase()
    return when {
        "subject is required" in r || "unknown subject" in r ->
            "Pick a subject first"
        "empty question" in r || "query must be non-empty" in r ->
            "Type a question or attach an image"
        "exercise requires a chapter" in r ->
            "Pick a chapter first"
        "class not available" in r ->
            "Class 12 is coming soon. Class 11 works today."
        "tool disabled" in r ->
            "This tool is temporarily unavailable."
        "supabase not configured" in r || "supabase url" in r ->
            "Textbook data isn't set up yet."
        else -> reason.ifBlank { "PenguinIQ AI didn't send an answer. Check your internet and try again." }
    }
}
