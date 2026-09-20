package com.penguiniq.ai.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.penguiniq.ai.data.MockAi
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.titlize
import com.penguiniq.ai.net.CredentialStore
import com.penguiniq.ai.net.DEFAULT_PROVIDER_ID
import com.penguiniq.ai.net.FileConfigDisk
import com.penguiniq.ai.net.AndroidAssetReader
import com.penguiniq.ai.net.KeyMigrationOutcome
import com.penguiniq.ai.net.KeystoreCredentialStore
import com.penguiniq.ai.net.NoRemoteFetcher
import com.penguiniq.ai.net.RemoteConfigManager
import com.penguiniq.ai.net.appVersionCodeOf
import com.penguiniq.ai.net.isValidApiKeyFormat
import com.penguiniq.ai.net.migrateLegacyKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/*
 * AppViewModel — ONE ViewModel, ONE StateFlow, ONE reducer (frontend.md §7/§8,
 * roadmap 5.4/5.10). Boot: load persisted prefs → restore/migrate/reseed
 * sessions → emit state. All mutations go through onEvent(UiEvent).
 *
 * Streaming (send/generate) is wired in Phase 11/12 — the reducer guards and
 * session lifecycle already exist, with mock replies resolved synchronously.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val prefsStore = PrefsStore(app)
    private val repository = SessionRepository(AppDatabase.get(app))

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    /**
     * Phase 9 seam: ALL generation flows through this interface.
     * Phase 4: selection is explicit via AiServiceGraph — the mock stays
     * ONLY as a flagged debug opt-in until Phase 5 wires the real facade.
     * A real failure never falls back to it (bridges carry typed errors).
     */
    private val aiService: com.penguiniq.ai.data.AiService =
        com.penguiniq.ai.net.AiServiceGraph.create(real = null, enableMock = true)

    /**
     * Phase 2: the ViewModel never reads raw key storage. All key persistence
     * goes through this abstraction (Keystore-backed). `uiState.apiKey` is a
     * memory-only display value for the frozen setup UI; it is never written
     * to DataStore, Room, logs, or diagnostics.
     */
    private val credentialStore: CredentialStore = KeystoreCredentialStore(app)

    /** Selected provider ID (opaque string; details come from config, not UI). */
    private var providerId: String = DEFAULT_PROVIDER_ID

    /** True once no plaintext legacy key remains in DataStore. */
    private var keyMigrated: Boolean = false

    /**
     * Phase 3: typed Remote Config (prompts, catalog, flags). Ready
     * synchronously at boot from bundled exact defaults or the cached
     * snapshot — first render never waits for it. A background refresh runs
     * after boot; until the Firebase phase lands there is no remote
     * transport, so refresh resolves to bundled/cached. Not exposed to
     * screens yet (no UI change); consumed by later network phases.
     */
    val remoteConfig: RemoteConfigManager = RemoteConfigManager(
        disk = FileConfigDisk(app),
        assets = AndroidAssetReader(app),
        appVersionCode = appVersionCodeOf(app),
    )

    init {
        viewModelScope.launch { boot() }
    }

    /** §7 action 1 — Boot: restore persisted; else seed; migrate invalid values. */
    private suspend fun boot() {
        val prefs = prefsStore.snapshot()

        // Migration rule (task 5.8): keep setup/prefs/tool/subject-valid/chapter-valid;
        // reseed sessions with the new corpus when the db is empty (first launch
        // or a v1→v2-style wipe).
        val migratedSubject = prefs.subject?.takeIf { it in MockAiSyllabus }
        val migratedChapter = prefs.chapter
            .takeIf { PrefsStore.chapterValid(migratedSubject, it) }

        if (repository.isEmpty()) {
            repository.saveSessions(MockAi.seedSessions())
        }
        providerId = prefs.providerId
        // Phase 2: migrate the legacy plaintext key into the Keystore store.
        // A valid existing key is never lost: if the secure write fails, the
        // legacy value stays in place, migration stays incomplete, and the
        // in-memory key below still unlocks setup until the next boot retry.
        // Failures are never logged with the key (nothing is logged at all).
        val migration = migrateLegacyKey(
            legacyKey = prefs.legacyApiKey.ifEmpty { null },
            providerId = providerId,
            store = credentialStore,
            clearLegacy = { prefsStore.clearLegacyApiKey() },
        )
        val legacyGone = try {
            prefsStore.snapshot().legacyApiKey.isEmpty()
        } catch (e: Exception) {
            false
        }
        if (migration != KeyMigrationOutcome.KeptLegacyUsable && legacyGone) {
            keyMigrated = true
        } else if (prefs.keyMigrated && legacyGone) {
            keyMigrated = true
        }
        // Memory-only display key: secure store first; while migration is
        // incomplete the still-usable legacy value keeps setup working.
        // Killed mid-request: the stored key (if valid) is simply here again;
        // no request auto-resumes — the user retries explicitly.
        val storedKey = try {
            credentialStore.loadKey(providerId)
        } catch (e: Exception) {
            null
        }
        val memoryKey = when {
            storedKey != null && isValidApiKeyFormat(storedKey.trim()) -> storedKey.trim()
            migration == KeyMigrationOutcome.KeptLegacyUsable ->
                prefs.legacyApiKey.trim().takeIf { isValidApiKeyFormat(it) } ?: ""
            else -> ""
        }
        // H1: boot migration bhi full snapshot — null chapter = removal, baaki prefs unchanged.
        // Phase 2: the snapshot no longer carries key material (metadata only).
        prefsStore.saveSnapshot(
            klass = prefs.klass,
            themePref = prefs.themePref,
            tool = prefs.tool,
            subject = migratedSubject,
            chapter = migratedChapter,
            buddyMode = prefs.buddyMode,
            activeIds = prefs.activeIds,
            providerId = providerId,
            keyMigrated = keyMigrated,
            seeded = true,
        )

        val sessions = currentSessions()
        _uiState.update {
            it.copy(
                klass = prefs.klass,
                apiKey = memoryKey,
                themePref = prefs.themePref,
                tool = prefs.tool,
                subject = migratedSubject,
                chapter = migratedChapter,
                buddyMode = prefs.buddyMode,
                sessions = sessions,
                activeId = prefs.activeIds,
                splashVisible = it.splashVisible,   // C1: re-assert mat karo — RootShell restored route se reconcile karta hai; AppUiState default (true) cold start cover karta hai
                splashFull = !prefs.splashSeen,    // warm-start skip: false if already seen
            )
        }
        // Phase 3: background Remote Config refresh. Non-blocking by
        // construction: boot state was already emitted above, so first render
        // and the splash timer never wait for this job.
        viewModelScope.launch { remoteConfig.refresh(NoRemoteFetcher) }
    }

    private suspend fun currentSessions(): Map<Tool, List<Session>> =
        repository.sessionsByTool().firstOrNull() ?: emptyMap()

    private val MockAiSyllabus: Set<String>
        get() = com.penguiniq.ai.data.Syllabus.SUBJECTS.keys

    /** Task 5.1 helpers — the spec nav model; Android maps onto NavController. */
    fun push() { /* NavController.navigate in RootShell — kept for reducer parity */ }
    fun replaceTop() { /* popUpTo(current)+navigate — kept for reducer parity */ }
    fun goHome() { _uiState.update { it.copy(drawerOpen = false) } }

    /** §7 action 6 — pick-tool screen semantics (push/replaceTop decided by UI). */
    fun onEvent(event: UiEvent) {
        when (event) {
            // --- overlays (R3: all overlay-OPEN events blocked during splash, §7 action 3) ---
            UiEvent.OpenDrawer -> _uiState.update {
                if (it.splashVisible) it else it.copy(drawerOpen = true, dropdown = null)
            }
            UiEvent.CloseDrawer -> _uiState.update { it.copy(drawerOpen = false) }
            UiEvent.ScrimTap -> _uiState.update {
                it.copy(drawerOpen = false, settingsOpen = false, infoSheet = null, picker = null, dropdown = null)
            }
            UiEvent.OpenSettings -> _uiState.update {
                if (it.splashVisible) it // blocked during splash (§7 action 3)
                else it.copy(drawerOpen = false, settingsOpen = true, dropdown = null)
            }
            is UiEvent.OpenInfo -> _uiState.update {
                if (it.splashVisible) it else it.copy(drawerOpen = false, infoSheet = event.kind)
            }
            is UiEvent.OpenDropdown -> _uiState.update {
                if (it.splashVisible) it
                else it.copy(dropdown = if (it.dropdown == event.kind) null else event.kind)
            }
            // Selection/dismiss path: explicit close — toggle re-open bug fix karta hai
            // (PickTool null karta, phir onDismiss toggle phir se set kar deta).
            UiEvent.CloseDropdown -> _uiState.update { it.copy(dropdown = null) }
            is UiEvent.OpenPicker -> _uiState.update {
                if (it.splashVisible) it else it.copy(picker = event.kind, pickerQuery = "")
            }
            UiEvent.ClearSearch -> _uiState.update { it.copy(pickerQuery = "") }
            is UiEvent.SetApiKey -> {
                // Phase 2 key rotation: a changed key invalidates the active
                // request. Cancel first so no chunk can mix old and new
                // credentials; the kept partial stays and the user retries
                // cleanly with a fresh send. Clearing (blank) drops the stored
                // key and safely unsets setup via the unchanged isSetup rule.
                val hadStreaming = _uiState.value.streaming
                if (hadStreaming) streamingJob?.cancel()
                _uiState.update { it.copy(apiKey = event.key) }
                viewModelScope.launch {
                    try {
                        val trimmed = event.key.trim()
                        if (trimmed.isEmpty()) {
                            credentialStore.clearKey(providerId)
                        } else {
                            // Stored trimmed as-is; keyForRequest enforces
                            // format at request time so typing is never
                            // blocked mid-paste. Failures stay silent apart
                            // from the memory value driving setup UI.
                            credentialStore.saveKey(providerId, trimmed)
                        }
                    } catch (e: Exception) {
                        // Never log key material.
                    }
                }
                if (hadStreaming) {
                    _uiState.update { it.copy(streaming = false) }
                    persistSessions() // partial kept & saved, same rule as tool switch
                }
                persist()
            }
            is UiEvent.SetPickerQuery -> _uiState.update { it.copy(pickerQuery = event.query) }

            // --- picks (persisted) ---
            is UiEvent.PickTool -> pickTool(event.tool)
            is UiEvent.PickClass -> {
                _uiState.update { it.copy(klass = event.klass, dropdown = null) }
                persist()
            }
            is UiEvent.PickSubject -> {
                _uiState.update { it.copy(subject = event.subject, chapter = null, picker = null) }
                persist() // H1: update already set chapter = null; snapshot writes the REMOVAL
            }
            is UiEvent.PickChapter -> {
                _uiState.update { it.copy(chapter = event.chapter, picker = null) }
                persist()
            }
            UiEvent.ToggleEye -> _uiState.update { it.copy(showKey = !it.showKey) }
            is UiEvent.SetTheme -> {
                _uiState.update { it.copy(themePref = event.pref) }
                persist()
            }
            is UiEvent.SetMode -> {
                _uiState.update { it.copy(buddyMode = event.mode) }
                persist()
            }

            // --- composer ---
            is UiEvent.SetDraft -> _uiState.update { it.copy(draft = event.text) }
            is UiEvent.Attach -> _uiState.update { it.copy(attached = event.image) }
            UiEvent.RemoveAttach -> _uiState.update { it.copy(attached = null) }
            UiEvent.AttachFailed -> _uiState.update {
                // 16.1: §13 ka defensive failure handling — image copy fail hua to
                // existing toast pattern se feedback (undoPayload null = sirf message).
                // Web source mein bhi ye silent tha; toast surfacing ek flagged ADDITION hai.
                it.copy(toast = ToastData(text = "Couldn't attach that image", undoPayload = null))
            }

            // --- send / generate (guards + session lifecycle; streaming in Phase 11/12) ---
            UiEvent.Send -> send()
            UiEvent.Generate -> generate()

            // --- session lifecycle ---
            is UiEvent.Resume -> resume(event.tool, event.sessionId)
            UiEvent.NewChat -> newChat()
            UiEvent.ToastUndo -> undo()
            UiEvent.DismissToast -> _uiState.update { it.copy(toast = null) }
            UiEvent.RetryMessage -> retry()

            // --- history ---
            is UiEvent.OpenHistory -> _uiState.update { it.copy(historyTool = event.tool, drawerOpen = false) }
            is UiEvent.DeleteSession -> {
                val s = _uiState.value
                val session = s.sessions[event.tool]?.firstOrNull { it.id == event.id } ?: return@onEvent
                // Cancel stream if deleting the active session
                if (s.activeId[event.tool] == event.id) {
                    streamingJob?.cancel()
                }
                // Build undo payload
                val payload = UndoPayload(
                    tool = event.tool,
                    sessionId = session.id,
                    title = session.title,
                    ts = session.ts,
                    subject = session.subject,
                    chapter = session.chapter,
                    messages = session.messages,
                    draft = s.draft,
                    attached = s.attached,
                    filterSubject = s.subject,
                    filterChapter = s.chapter,
                )
                _uiState.update {
                    val list = (it.sessions[event.tool] ?: emptyList()).filter { sess -> sess.id != event.id }
                    it.copy(
                        sessions = it.sessions + (event.tool to list),
                        activeId = it.activeId + (event.tool to null),
                        streaming = false,
                        toast = ToastData("Session deleted", payload),
                    )
                }
                viewModelScope.launch { repository.deleteSession(event.id) }
                persist()
            }
            UiEvent.HistoryBack -> goHome()

            // --- splash ---
            UiEvent.SplashFinished -> {
                _uiState.update { it.copy(splashVisible = false, splashFading = false) }
                viewModelScope.launch { prefsStore.markSplashSeen() }
            }
        }
    }

    private fun pickTool(tool: Tool) {
        // 14.4/A2: tool chhodte waqt in-flight generation cancel. Iske bina exercise ka job
        // GLOBAL streaming flag ~1.2 s ke liye true rakhta aur naye tool ka pehla send
        // (guard pehle aata hai, cancel baad mein) chupchaap drop ho jata.
        val wasStreaming = _uiState.value.streaming
        streamingJob?.cancel()
        _uiState.update {
            it.copy(
                tool = tool,
                dropdown = null,
                draft = "",                 // E11: draft tools ke beech carry nahi hota
                attached = null,
                streaming = false,
                toast = null,               // stale "Chat cleared / Undo" tool switch survive nahi karega
            )
        }
        if (wasStreaming) persistSessions() // partial kept & saved — wahi rule jo New Chat ka hai
        persist()
    }

    /** §7 action 15 — send: guards → ensureSession → user msg → pending AI msg. */
    private fun send() {
        val s = _uiState.value
        val tool = s.tool ?: return
        if (s.streaming) return                       // guard: streaming
        if (tool == Tool.EXERCISE) return             // send is chat-only
        if (s.subject == null) return                 // guard: no subject
        if (s.draft.isBlank() && s.attached == null) return  // guard: empty

        val text = s.draft
        val image = s.attached
        _uiState.update {
            val (sessions, activeId, title) = ensureSession(it, tool, titlize(text))
            val userMsg = com.penguiniq.ai.data.Message(
                role = com.penguiniq.ai.data.MessageRole.USER,
                text = text,
                image = image,
            )
            val pendingMsg = com.penguiniq.ai.data.Message(
                role = com.penguiniq.ai.data.MessageRole.AI,
                text = "",
                pending = true,
                words = MockAi.waitWordsFor(tool, hasImage = image != null),
            )
            val updated = sessions[tool]!!.first { sess -> sess.id == activeId[tool] }
            val withMessages = updated.copy(messages = updated.messages + userMsg + pendingMsg)
            val newSessions = sessions + (tool to (sessions[tool]!!.map { if (it.id == withMessages.id) withMessages else it }))
            it.copy(
                sessions = newSessions,
                activeId = activeId,
                draft = "",
                attached = null,
                streaming = true,
                toast = null,
            )
        }
        // §7 action 17 — streaming engine: TTFT 1200 ms (waiting words already in
        // the pending message, rotating at 480 ms in the UI), then 1–2 chars per
        // 15–25 ms tick. Job is cancellable = New Chat cancels (partial kept).
        persist() // P1: ensureSession ka activeId DataStore mein bhi — warna process death ke
                  // baad "resume last active session" (14.4) purane id par atka rehta
        val question = text.ifBlank { image?.name ?: "image question" }
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch { streamReply(tool, question) }
    }

    private var streamingJob: kotlinx.coroutines.Job? = null

    /**
     * §7 action 17 — stream via the [aiService] seam (Phase 9). Timing (TTFT 1200 ms,
     * 1–2 chars / 15–25 ms) now lives in `MockAiService`; this function only patches
     * chunks into state. Job cancellation (New Chat / tool switch / delete) throws
     * out of `collect`, so the partial text already patched is kept — today's rule,
     * unchanged — and callers reset `streaming` themselves.
     */
    private suspend fun streamReply(tool: Tool, question: String) {
        val s = _uiState.value
        val subject = s.subject ?: ""

        // Swap pending → text node with the first chunk + caret.
        fun patch(aiText: String, caret: Boolean) {
            _uiState.update {
                val id = it.activeId[tool] ?: return@update it
                val list = (it.sessions[tool] ?: emptyList()).map { sess ->
                    if (sess.id != id) sess
                    else sess.copy(messages = sess.messages.mapIndexed { i, m ->
                        if (i == sess.messages.lastIndex && m.role == com.penguiniq.ai.data.MessageRole.AI)
                            m.copy(text = aiText, pending = false, words = null)
                        else m
                    })
                }
                it.copy(sessions = it.sessions + (tool to list), streaming = caret)
            }
        }

        try {
            var full = ""
            aiService.streamAnswer(tool, question, subject, s.chapter, s.buddyMode)
                .collect { chunk ->
                    full += chunk
                    patch(full + "▎", caret = true)
                }
            // Completion: drop caret, streaming=false, save.
            patch(full, caret = false)
            persistSessions()
        } catch (e: CancellationException) {
            throw e // coroutines 1.9: cancellation must propagate — partial stays, callers clean up
        } catch (e: Exception) {
            markError(tool, e.message ?: "Something went wrong")
        }
    }

    /**
     * Phase 9: stamp a generation failure onto the active session's trailing AI
     * message. Partial text (if any chunks arrived) stays in `text`; `error` is
     * transient — Room has no error column, so reloads render the partial as normal.
     */
    private fun markError(tool: Tool, msg: String) {
        _uiState.update {
            val id = it.activeId[tool] ?: return@update it.copy(streaming = false)
            val list = (it.sessions[tool] ?: emptyList()).map { sess ->
                if (sess.id != id) sess
                else sess.copy(messages = sess.messages.mapIndexed { i, m ->
                    if (i == sess.messages.lastIndex && m.role == com.penguiniq.ai.data.MessageRole.AI)
                        m.copy(pending = false, words = null, error = msg)
                    else m
                })
            }
            it.copy(sessions = it.sessions + (tool to list), streaming = false)
        }
    }

    /**
     * Phase 9 (`UiEvent.RetryMessage`): re-run the trailing failed AI message. Takes the
     * preceding user message's text/image as the question, swaps the error message for a
     * fresh pending one (waiting words honor the image rule), and relaunches the same
     * `streamReply` job. Guarded: ignored while streaming or with nothing to retry.
     */
    private fun retry() {
        val s = _uiState.value
        val tool = s.tool ?: return
        if (s.streaming) return
        if (tool == Tool.EXERCISE) return
        val id = s.activeId[tool] ?: return
        val session = (s.sessions[tool] ?: emptyList()).firstOrNull { it.id == id } ?: return
        val errIdx = session.messages.indexOfLast {
            it.role == com.penguiniq.ai.data.MessageRole.AI && it.error != null
        }
        if (errIdx < 0) return
        val userMsg = session.messages.take(errIdx)
            .lastOrNull { it.role == com.penguiniq.ai.data.MessageRole.USER } ?: return
        val question = userMsg.text.ifBlank { userMsg.image?.name ?: "image question" }
        val words = MockAi.waitWordsFor(tool, hasImage = userMsg.image != null)
        _uiState.update {
            val list = (it.sessions[tool] ?: emptyList()).map { sess ->
                if (sess.id != id) sess
                else sess.copy(messages = sess.messages.mapIndexed { i, m ->
                    if (i == errIdx) com.penguiniq.ai.data.Message(
                        role = com.penguiniq.ai.data.MessageRole.AI,
                        text = "",
                        pending = true,
                        words = words,
                    )
                    else m
                })
            }
            it.copy(sessions = it.sessions + (tool to list), streaming = true, toast = null)
        }
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch { streamReply(tool, question) }
    }

    /** §7 action 16 — generate: reuse-or-create exercise session keyed by subject+chapter. */
    private fun generate() {
        val s = _uiState.value
        // 12.3: reducer guard CTA guard ke identical (Golden Rule 5). Exercise ke liye
        // chapter MANDATORY hai (§1: no whole-subject pseudo-item), chat se alag.
        if (s.streaming || s.subject == null || s.chapter == null) return
        if (s.tool != Tool.EXERCISE) return
        val subject = s.subject!!
        val chapter = s.chapter!!

        // P1 note: activeId persist generate() ke end par hota hai (STEP 1b), kyunki
        // reuse branch mein naya session hota hi nahi.
        val existing = (s.sessions[Tool.EXERCISE] ?: emptyList()).firstOrNull { sess ->
            sess.subject == subject && sess.chapter == chapter
        }
        val session = existing ?: Session(
            id = newSessionId(),
            tool = Tool.EXERCISE,
            title = "Exercise — $chapter",        // 12.4
            ts = System.currentTimeMillis(),
            subject = subject,
            chapter = chapter,
        )
        _uiState.update {
            val list = it.sessions[Tool.EXERCISE] ?: emptyList()
            it.copy(
                sessions = it.sessions + (Tool.EXERCISE to
                    (if (existing != null) list else list + session)),
                activeId = it.activeId + (Tool.EXERCISE to session.id),
                streaming = true,
            )
        }

        persist() // P1: activeId DataStore mein — process death ke baad bhi wahi exercise active
        // M1: job track karo taaki send()/NewChat use cancel kar sakein. Pehle anonymous tha →
        // uncancellable, aur TTFT ke dauraan cancel par streaming = true hamesha atka rehta.
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch {
            try {
                // Phase 9: exercise flows through the same seam (ONE chunk after TTFT).
                aiService.streamExercise(subject, chapter).collect { chunk ->
                    _uiState.update {
                        val list = (it.sessions[Tool.EXERCISE] ?: emptyList()).map { sess ->
                            if (sess.id == session.id) sess.copy(exercise = chunk) else sess
                        }
                        it.copy(sessions = it.sessions + (Tool.EXERCISE to list))
                    }
                }
                _uiState.update { it.copy(streaming = false) }
                persistSessions()
            } catch (e: CancellationException) {
                throw e // cancel path: partial exercise text stays, finally unsticks streaming
            } catch (e: Exception) {
                // Exercise has no message list, so no inline error UI in this phase:
                // reuse the AttachFailed toast pattern (message only, no new UI).
                _uiState.update {
                    it.copy(
                        streaming = false,
                        toast = ToastData(text = "Couldn't generate that exercise", undoPayload = null),
                    )
                }
            } finally {
                // H4-style cleanup: TTFT ke beech cancel hua to streaming stuck true na rahe.
                // Normal path par isActive true → koi extra write nahi.
                if (!currentCoroutineContext().isActive) {
                    _uiState.update { it.copy(streaming = false) }
                }
            }
        }
    }

    private fun resume(tool: Tool, sessionId: String) {
        val s = _uiState.value
        val session = s.sessions[tool]?.firstOrNull { it.id == sessionId } ?: return
        _uiState.update {
            it.copy(
                tool = tool,
                activeId = it.activeId + (tool to sessionId),
                subject = session.subject,
                chapter = session.chapter,
                // 13.4: "closes overlays" — Resume sheet/picker/dropdown khule hon tab bhi aa sakta hai.
                drawerOpen = false,
                settingsOpen = false,
                infoSheet = null,
                picker = null,
                dropdown = null,
            )
        }
        persist()
    }

    /** §7 action 18 — new-chat: cancel stream (partial kept), clear, Undo snackbar. */
    private fun newChat() {
        val s = _uiState.value
        val tool = s.tool ?: return
        val active = s.activeSession(tool) ?: return
        streamingJob?.cancel() // cancel stream; partial text already patched is kept

        // H4 / ROADMAP 14.1: TTFT ke andar cancel hua to empty pending AI row
        // reh jati — Undo ke baad waiting-words hamesha ke liye spin karti.
        // Trailing empty-pending rows drop karo; agar pehla token aa chuka tha
        // (text non-empty, pending=false) to partial text kept rehta hai.
        val cleaned = active.messages.dropLastWhile {
            it.role == com.penguiniq.ai.data.MessageRole.AI && it.text.isEmpty() && it.pending
        }
        val cleanedActive = active.copy(messages = cleaned)
        val list = (s.sessions[tool] ?: emptyList()).map {
            if (it.id == cleanedActive.id) cleanedActive else it
        }

        _uiState.update {
            it.copy(
                sessions = it.sessions + (tool to list),
                activeId = it.activeId + (tool to null),
                draft = "",
                attached = null,
                streaming = false,
                waitWords = null,
                drawerOpen = false,
                settingsOpen = false,
                infoSheet = null,
                picker = null,
                dropdown = null,
                toast = ToastData(
                    text = "Chat cleared",
                    undoPayload = UndoPayload(
                        tool = tool,
                        sessionId = cleanedActive.id,
                        title = cleanedActive.title,
                        ts = cleanedActive.ts, // H3: original ts — restore position nahi badalni
                        subject = cleanedActive.subject,
                        chapter = cleanedActive.chapter,
                        messages = cleaned,
                        draft = s.draft,       // pre-clear values (s top par captured)
                        attached = s.attached,
                        filterSubject = s.subject, // 14.3/§3.11: filters "exactly as captured"
                        filterChapter = s.chapter,
                    ),
                ),
            )
        }
        persistSessions() // H4: cleaned session (partial-keep AND empty-drop) Room mein
        persist()         // H1: activeId = null ab DataStore mein bhi removal ke roop mein
    }

    /** §7 action 19 — toast-undo: restore payload, save. */
    private fun undo() {
        val payload = _uiState.value.toast?.undoPayload ?: return
        _uiState.update {
            val list = it.sessions[payload.tool] ?: emptyList()
            val restored = Session(
                id = payload.sessionId,
                tool = payload.tool,
                title = payload.title,
                ts = payload.ts, // H3: original ts, "now" re-stamp nahi — row position stable
                subject = payload.subject ?: "",
                chapter = payload.chapter,
                messages = payload.messages,
            )
            // H3: newChat() session ko list se REMOVE nahi karta tha, to wahi id
            // wapas append karne se duplicate banta tha. Merge karo: existing id
            // replace, warna append (purana behavior jisme session sach mein gayab tha).
            val merged = if (list.any { sess -> sess.id == payload.sessionId }) {
                list.map { sess -> if (sess.id == payload.sessionId) restored else sess }
            } else {
                list + restored
            }
            it.copy(
                sessions = it.sessions + (payload.tool to merged),
                activeId = it.activeId + (payload.tool to payload.sessionId),
                draft = payload.draft, // H3/14.3: composer bhi exact restore
                attached = payload.attached,
                subject = payload.filterSubject, // 14.3: FILTER restore — session fields alag hain
                chapter = payload.filterChapter,
                toast = null,
            )
        }
        persistSessions()
        persist() // 14.3: restored filters DataStore mein bhi — warna cold start par purane filters
    }

    /** ensureSession (§7 action 15): first send creates the session row. */
    private fun ensureSession(state: AppUiState, tool: Tool, title: String): Triple<Map<Tool, List<Session>>, Map<Tool, String?>, String> {
        val existingId = state.activeId[tool]
        val exists = existingId != null && (state.sessions[tool] ?: emptyList()).any { it.id == existingId }
        return if (exists) {
            Triple(state.sessions, state.activeId, title)
        } else {
            val id = newSessionId()
            val session = Session(
                id = id,
                tool = tool,
                title = title,
                ts = System.currentTimeMillis(),
                subject = state.subject ?: "",
                chapter = state.chapter,
            )
            Triple(
                state.sessions + (tool to ((state.sessions[tool] ?: emptyList()) + session)),
                state.activeId + (tool to id),
                title,
            )
        }
    }

    private fun newSessionId(): String =
        "s" + java.util.UUID.randomUUID().toString().replace("-", "").take(7)

    /** H1: full-snapshot writer — har persist() poori state likhta hai, null = key removal. Phase 2: key material excluded (metadata only). */
    private fun persist() {
        val s = _uiState.value
        viewModelScope.launch {
            prefsStore.saveSnapshot(
                klass = s.klass,
                themePref = s.themePref,
                tool = s.tool,
                subject = s.subject,
                chapter = s.chapter,
                buddyMode = s.buddyMode,
                activeIds = s.activeId,
                providerId = providerId,
                keyMigrated = keyMigrated,
            )
        }
    }

    private fun persistSessions() {
        val s = _uiState.value
        viewModelScope.launch { repository.saveSessions(s.sessions.values.flatten()) }
    }
}
