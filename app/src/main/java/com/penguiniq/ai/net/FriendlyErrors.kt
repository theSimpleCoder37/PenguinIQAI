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
        "Add your Gemini API key first — open Settings and paste your key."
    is NetworkFailure.Unauthorized, is NetworkFailure.Forbidden ->
        "That API key isn't working. Check the key in Settings, or create a new one at aistudio.google.com."
    is NetworkFailure.RateLimited -> {
        val base = "The request limit for this key has been reached. Wait for it to reset, or try a different key in Settings."
        val mins = f.retryAfterSecs?.let { ((it + 59) / 60).coerceAtLeast(1) }
        if (mins != null) "$base Try again in about $mins minutes." else base
    }
    is NetworkFailure.QuotaExceeded ->
        "The request limit for this key has been reached. Wait for it to reset, or try a different key in Settings."
    is NetworkFailure.Offline, is NetworkFailure.Dns ->
        "No internet connection. Check your network and try again."
    is NetworkFailure.Timeout ->
        "The request took too long. Check your connection and try again."
    is NetworkFailure.Tls ->
        "Secure connection failed. Check your internet and try again."
    is NetworkFailure.SupabaseRlsDenied ->
        "Textbook data couldn't be accessed right now. Please try again in a bit."
    is NetworkFailure.RemoteConfigUnavailable ->
        "Couldn't load app settings. Your last saved settings will be used."
    is NetworkFailure.RemoteConfigInvalid ->
        "App settings update was invalid. Your saved settings will be used."
    is NetworkFailure.EmptyContext ->
        "I couldn't find this in your textbook. Try rephrasing, or pick a different chapter."
    is NetworkFailure.EmptyGeneration ->
        "No answer came back. Please try again."
    is NetworkFailure.MalformedResponse ->
        "Something unexpected came back from the server. Please try again."
    is NetworkFailure.UnsupportedImage ->
        "That image couldn't be used. Try a clearer photo or a different image."
    is NetworkFailure.UnsupportedProviderCapability -> when (f.capability) {
        "retrieval" -> "Textbook search is temporarily unavailable. Please try again later."
        "generation" -> "This AI provider is currently unavailable. Pick another provider in Settings."
        else -> "This feature isn't available with your current setup."
    }
    is NetworkFailure.Validation -> validationMessage(f.reason)
    is NetworkFailure.Cancelled -> null
    is NetworkFailure.Unknown ->
        if (f.httpStatus != null && f.httpStatus in 500..599) {
            "Google's servers are temporarily busy. Please try again in a moment."
        } else {
            "Something went wrong. Please try again."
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
            "Class 12 is coming soon — Class 11 works today."
        "tool disabled" in r ->
            "This tool is temporarily unavailable."
        "supabase not configured" in r || "supabase url" in r ->
            "Textbook data isn't set up yet."
        else -> reason.ifBlank { "Something went wrong. Please try again." }
    }
}
