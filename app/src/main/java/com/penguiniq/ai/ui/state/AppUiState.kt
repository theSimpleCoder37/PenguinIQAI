package com.penguiniq.ai.ui.state

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.data.Message
import com.penguiniq.ai.data.MessageStatus
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.isValidApiKeyFormat

/*
 * AppUiState — frontend.md §8 field table (roadmap task 5.2).
 * Immutable (task 5.10); updates only via AppViewModel reducer + copy().
 *
 * Persisted = survives process death (DataStore or Room).
 * Transient = recomposition/memory only (or rememberSaveable for draft on Android).
 */
data class AppUiState(
    // --- navigation (transient; Android uses NavController back stack) ---
    val splashVisible: Boolean = true,
    val splashFading: Boolean = false,
    /** splashFull = true on cold start (2.4s splash), false on warm (0.6s). */
    val splashFull: Boolean = true,

    // --- overlays (transient booleans, NOT routes — frontend.md §1) ---
    val drawerOpen: Boolean = false,
    val settingsOpen: Boolean = false,
    /**
     * True while Settings is acting as the first-run welcome. Kept separate
     * from [isSetup] so completing the fields does not swap the sheet's copy
     * under the user's fingers; it closes on dismissal.
     */
    val settingsWelcome: Boolean = false,
    val dropdown: DropdownKind? = null,
    val picker: PickerKind? = null,
    val pickerQuery: String = "",

    // --- setup (persisted via DataStore) ---
    val klass: String? = null,      // setup.klass — null until picked
    val apiKey: String = "",        // setup.apiKey — raw
    val showKey: Boolean = false,   // setup.showKey — transient, forced false on load

    /** Debounced Keystore save feedback for the API-key field. */
    val keySaveState: ApiKeySaveState = ApiKeySaveState.Idle,

    // --- prefs (persisted via DataStore) ---
    val themePref: com.penguiniq.ai.ui.theme.ThemePref = com.penguiniq.ai.ui.theme.ThemePref.SYSTEM,
    val tool: Tool? = null,
    val subject: String? = null,
    val chapter: String? = null,
    // Hinglish default (owner decision, 2026-12-09); restored from prefs on boot.
    val buddyMode: BuddyMode = BuddyMode.HINGLISH,

    // --- data (persisted via Room) ---
    val sessions: Map<Tool, List<Session>> = emptyMap(),
    val activeId: Map<Tool, String?> = emptyMap(),

    // --- history (transient) ---
    val historyTool: Tool? = null,

    // --- delete confirmation (transient; dialog, never persisted) ---
    val pendingDelete: PendingDelete? = null,

    // --- composer (transient; draft = rememberSaveable) ---
    val draft: String = "",
    val attached: AttachImage? = null,

    // --- streaming (transient) ---
    val streaming: Boolean = false,
    val waitWords: List<String>? = null,

    /**
     * Batch 1 / P0-fix (#4): last exercise-generation error message, if any.
     * Renders as an inline AiError + Retry in ExerciseScreen. Transient
     * (in-memory) by design — an exercise failure that survives process death
     * still shows "Stopped — partial answer" from Session.exerciseStatus.
     * Cleared when a new attempt starts, or the user leaves the exercise context.
     */
    val exerciseError: String? = null,

    // --- toast (transient; SnackbarHostState on screen) ---
    val toast: ToastData? = null,

    // --- connection test (transient per-session; never persisted) ---
    val connectionTest: ConnectionTestState? = null,

    /**
     * Batch 4B (#17): the citation whose detail sheet is currently open,
     * or null when no sheet is showing. Transient (process death dismisses
     * safely — the sheet just doesn't reopen). Set by tapping a chip below
     * an AI answer; cleared on dismiss/scrim-tap.
     */
    val openCitation: com.penguiniq.ai.net.Citation? = null,

    /**
     * Batch 5A: today's per-model usage (PT date + generation/embedding counts).
     * Populated by an always-on Flow collector in AppViewModel.init; DataStore-
     * backed so it survives process death. Null until the first emission
     * (typically within milliseconds of boot).
     */
    val dailyUsage: com.penguiniq.ai.net.DailyUsage? = null,

    /** Last Gemini generation model that answered (waterfall transparency). */
    val activeGeminiModel: String? = null,

    /**
     * Batch 5A Phase B: current contextual status while a generation is in
     * flight, or null when idle / streaming has started producing text.
     * Populated by AppViewModel.streamReply on GenerationEvent.Phase; cleared
     * on the first Delta, and on any terminal (Completed / Failed /
     * Cancelled). Transient — never persisted (process death just clears
     * it; old pending messages fall back to their stored waiting words).
     */
    val activePhase: com.penguiniq.ai.net.PhaseContext? = null,

    // --- production pass E: skip setup / key gate ---------------------------
    /** True once the student chose "Skip for now" on the welcome Home. */
    val setupSkipped: Boolean = false,
    /**
     * The first generation attempt the student made without a key. EXERCISE
     * = Exercise Maker's Generate; any other tool = chat Send. Cleared when
     * the gate is answered (continue dialog) or abandoned.
     */
    val pendingAfterSetup: Tool? = null,
    /** Shows "Add your key to get answers" note at the top of the setup sheet. */
    val keyGateNote: Boolean = false,
    /** Shows the "Continue your earlier question?" dialog after setup completes. */
    val showContinueDialog: Boolean = false,

    // --- production pass F/G/H: one-time flags, feedback, coach marks --------
    /** True once the first-answer card has been shown and dismissed. */
    val firstAnswerCardSeen: Boolean = false,
    /** Update announcement waiting to be shown (null = nothing to announce). */
    val updateAnnouncement: com.penguiniq.ai.net.UpdateAnnouncement? = null,
    /** One-time coach marks: subject chips, Exercise generate, Buddy language chip. */
    val coachFilterSeen: Boolean = false,
    val coachExerciseSeen: Boolean = false,
    val coachBuddySeen: Boolean = false,
) {
    /**
     * A class is chosen and the key passes the same format gate used before a
     * request. Keeping this stricter than "non-blank" means the Home screen
     * never promises setup with a value that can't be used.
     */
    val isSetup: Boolean
        get() = klass != null && isValidApiKeyFormat(apiKey.trim())

    /** Active session of the current tool, if any. */
    fun activeSession(tool: Tool): Session? =
        activeId[tool]?.let { id -> sessions[tool]?.firstOrNull { it.id == id } }

    /** 12.4: active session ka exercise text, sirf tab jab uska subject+chapter current filters
     *  se match kare — warna doosre chapter ka stale exercise screen par ruk jata. */
    fun activeExercise(tool: Tool, subject: String?, chapter: String?): String {
        val s = activeSession(tool) ?: return ""
        return if (s.subject == subject && s.chapter == chapter) s.exercise else ""
    }

    /** Waterfall model for the same filter-keyed exercise session, if known. */
    fun activeExerciseModelId(tool: Tool, subject: String?, chapter: String?): String? {
        val s = activeSession(tool) ?: return null
        return if (s.subject == subject && s.chapter == chapter) s.exerciseModelId else null
    }

    /** Phase 11R: exercise completion status for the same filter-keyed session. */
    fun activeExerciseStatus(tool: Tool, subject: String?, chapter: String?): MessageStatus {
        val s = activeSession(tool) ?: return MessageStatus.COMPLETE
        return if (s.subject == subject && s.chapter == chapter) s.exerciseStatus
        else MessageStatus.COMPLETE
    }
}

/** Phase 10 delete-confirmation target (transient; process death dismisses safely). */
data class PendingDelete(
    val tool: Tool,
    val sessionId: String,
    val title: String,
)

/** Debounced save status for the API-key field (transient; never persisted). */
enum class ApiKeySaveState { Idle, Saving, Saved, Failed }

/** Phase 7 Test Connection status (transient; never persisted). */
data class ConnectionTestState(
    val running: Boolean = false,
    val message: String? = null,
    val success: Boolean? = null,
)

/** Toast payload with optional Undo restore data (§7 action 19). */
data class ToastData(
    val text: String,
    val undoPayload: UndoPayload? = null,
)

/** Payload restored by toast-undo (§7): the session fields needed to re-materialize a row. */
data class UndoPayload(
    val tool: Tool,
    val sessionId: String,
    val title: String,
    val ts: Long = System.currentTimeMillis(), // H3: exact restore — original ts rakho, "now" re-stamp nahi
    val subject: String?,
    val chapter: String?,
    val messages: List<Message> = emptyList(),
    val draft: String = "",                     // H3/14.3: composer bhi restore
    val attached: AttachImage? = null,           // H3/14.3
    val filterSubject: String? = null,   // 14.3: New-Chat waqt ke FILTER values (§3.11: "Undo restores
    val filterChapter: String? = null,   //   ... subject, chapter exactly as captured")
    val buddyStateJson: String? = null,  // Phase 10: delete→undo restores the Buddy snapshot too
)

/** Info bottom sheet kinds (frontend.md §1). */
/** Picker sheet kinds. */
enum class PickerKind { SUBJECT, CHAPTER }

/** Dropdown menu kinds. */
enum class DropdownKind { TOOL, CLASS }
