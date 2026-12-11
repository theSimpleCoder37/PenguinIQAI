package com.penguiniq.ai.ui.state

import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * UiEvent — every user action flows through ONE reducer (frontend.md §7,
 * roadmap task 5.3). Names mirror the web action names 1:1.
 */
sealed class UiEvent {

    // --- overlays (§7 actions 2–5, 8, 11) ---
    data object OpenDrawer : UiEvent()
    data object CloseDrawer : UiEvent()
    data object ScrimTap : UiEvent()          // closes drawer AND all sheets
    data object OpenSettings : UiEvent()      // blocked during splash
    data class OpenDropdown(val kind: DropdownKind) : UiEvent()   // toggles
    data object CloseDropdown : UiEvent()   // explicit close — selection/dismiss par toggle
                                            // re-open kar deta tha (PickTool null karta, phir
                                            // onDismiss toggle phir se set kar deta)
    data class OpenPicker(val kind: PickerKind) : UiEvent()       // resets pickerQuery
    data object ClearSearch : UiEvent()
    data class SetApiKey(val key: String) : UiEvent()   // debounced Keystore save (§3.7)
    data class SetPickerQuery(val query: String) : UiEvent()

    // --- picks (§7 actions 6–7, 9–10, 12–14) ---
    data class PickTool(val tool: Tool) : UiEvent()               // push/replaceTop per current screen
    data class PickClass(val klass: String) : UiEvent()
    data class PickSubject(val subject: String) : UiEvent()       // chapter = null
    data class PickChapter(val chapter: String?) : UiEvent()      // null = All chapters
    data object ToggleEye : UiEvent()
    data class SetTheme(val pref: ThemePref) : UiEvent()
    data class SetMode(val mode: BuddyMode) : UiEvent()

    // --- composer (§7 actions 15–16, 20) ---
    data class SetDraft(val text: String) : UiEvent()
    // Production pass F: one-time first-answer card.
    data object DismissFirstAnswerCard : UiEvent()
    data object DismissCoachFilter : UiEvent()
    data object DismissCoachExercise : UiEvent()
    data object DismissCoachBuddy : UiEvent()
    /** Update announcement: student tapped "Later" (or dismissed). */
    data object DismissUpdateAnnouncement : UiEvent()
    /** Update announcement: student tapped "Download update". Shell opens the URL. */
    data object OpenUpdateAnnouncement : UiEvent()
    data class Attach(val image: AttachImage) : UiEvent()
    data object AttachFailed : UiEvent()      // 16.1: defensive copy fail — toast feedback (§13 addition)
    data object RemoveAttach : UiEvent()
    data object Send : UiEvent()              // chat tools
    data object Generate : UiEvent()          // exercise

    // --- streaming / session lifecycle (§7 actions 17–19, 22) ---
    data class Resume(val tool: Tool, val sessionId: String) : UiEvent()
    data object NewChat : UiEvent()           // cancel stream, clear, Undo snackbar
    data object StopGeneration : UiEvent()    // Batch 2 (#6): stop streaming, keep partial, keep filters/draft/activeId
    data object Regenerate : UiEvent()        // Batch 4 (#12): replace trailing AI reply with a fresh attempt
    data object ToastUndo : UiEvent()
    data object DismissToast : UiEvent()
    data object RetryMessage : UiEvent()      // Phase 9: re-run a failed AI message
    data object Copied : UiEvent()            // Phase 11R: copy feedback toast ("Copied")
    data class OpenCitation(val citation: com.penguiniq.ai.net.Citation) : UiEvent() // Batch 4B (#17)
    data object CloseCitation : UiEvent()     // Batch 4B (#17): dismiss the detail sheet

    // --- history (§7 actions 21, 23) ---
    data class OpenHistory(val tool: Tool) : UiEvent()
    data class RequestDelete(val tool: Tool, val id: String) : UiEvent()  // Phase 10: swipe → dialog
    data object ConfirmDelete : UiEvent()   // Phase 10: dialog Delete button
    data object CancelDelete : UiEvent()    // Phase 10: dialog Cancel/dismiss
    data object HistoryBack : UiEvent()       // goHome()

    // --- splash (§7 action 1) ---
    data object SplashFinished : UiEvent()

    // --- phase 7: Test Connection (SettingsSheet; transient, never persisted) ---
    data class TestConnection(val fieldValue: String) : UiEvent()

    // --- production pass E: skip + key gate ---------------------------------
    /** Home "Skip for now": browse without a key; the gate appears on first generate. */
    data object SkipSetup : UiEvent()
    /** "Send it" in the continue dialog: run the gated generation the student asked for. */
    data object ContinueAfterSetup : UiEvent()
    /** "Not now": keep the draft, do nothing. */
    data object DeclineAfterSetup : UiEvent()
}
