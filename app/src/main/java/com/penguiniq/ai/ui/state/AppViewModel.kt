package com.penguiniq.ai.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.penguiniq.ai.R
import com.penguiniq.ai.data.MockAi
import com.penguiniq.ai.data.MessageStatus
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.titlize
import com.penguiniq.ai.ui.markdown.DiagramRequest
import com.penguiniq.ai.net.CredentialStore
import com.penguiniq.ai.net.DEFAULT_PROVIDER_ID
import com.penguiniq.ai.net.DiagnosticLog
import com.penguiniq.ai.net.FileConfigDisk
import com.penguiniq.ai.net.AndroidAssetReader
import com.penguiniq.ai.net.BridgedFailure
import com.penguiniq.ai.net.BuddyState
import com.penguiniq.ai.net.FirebaseRemoteFetcher
import com.penguiniq.ai.net.RefreshOutcome
import com.penguiniq.ai.net.updateAnnouncementFor
import com.penguiniq.ai.net.GeminiClient
import com.penguiniq.ai.net.GenerationEvent
import com.penguiniq.ai.net.GenerationParams
import com.penguiniq.ai.net.KeyMigrationOutcome
import com.penguiniq.ai.net.KeyProvider
import com.penguiniq.ai.net.KeystoreCredentialStore
import com.penguiniq.ai.net.NetworkFailure
import com.penguiniq.ai.net.PenguinHttp
import com.penguiniq.ai.net.RealStreamingFacade
import com.penguiniq.ai.net.RemoteConfigManager
import com.penguiniq.ai.net.RequestSnapshot
import com.penguiniq.ai.net.SupabaseClient
import com.penguiniq.ai.net.appVersionCodeOf
import com.penguiniq.ai.net.classNumberOf
import com.penguiniq.ai.net.friendlyMessage
import com.penguiniq.ai.net.isValidApiKeyFormat
import com.penguiniq.ai.net.keyForRequest
import com.penguiniq.ai.net.migrateLegacyKey
import com.penguiniq.ai.net.newRequestId
import com.penguiniq.ai.net.supabaseConfigFromBuild
import com.penguiniq.ai.net.toRef
import com.penguiniq.ai.net.toSnapshotJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

    /** Constructor param is not a property; member functions use this. */
    private val applicationRef: Application = app

    private val prefsStore = PrefsStore(app)
    private val repository = SessionRepository(AppDatabase.get(app))

    /** Batch 5A: per-model daily usage tracker (DataStore-backed, PT rollover). */
    private val usageTracker = com.penguiniq.ai.net.UsageTracker.create(app)

    /** Batch waterfall: persisted per-key Gemini model health. */
    private val modelHealthStore = com.penguiniq.ai.net.DataStoreModelHealthStore.create(app)

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    /**
     * Phase 7 seam: ALL generation flows through the real Gemini+Supabase
     * facade. No mock lives in the production graph (MockAiService stays for
     * unit tests only via AiServiceGraph debug opt-in; a real failure never
     * falls back to it — typed errors surface via BridgedFailure).
     */
    private val realFacade: RealStreamingFacade by lazy {
        RealStreamingFacade(
            credentialStore = credentialStore,
            remoteConfig = remoteConfig,
            supabase = SupabaseClient(config = supabaseConfigFromBuild()),
            usageTracker = usageTracker,
            modelHealthStore = modelHealthStore,
            onGeminiModelSelected = { model ->
                _uiState.update { it.copy(activeGeminiModel = model) }
            },
        )
    }

    /**
     * Batch 5A hygiene fix (#11): bounded LRU cache for BuddyStates.
     *
     * Before: a plain MutableMap that grew unbounded — one entry per buddy
     * session ever loaded. After a year of heavy use with 500+ buddy
     * sessions this silently held several MB of state that was never freed
     * (even after session deletion, because the map lacked invalidation).
     *
     * After: LinkedHashMap with access-order = true, capped at 50 entries.
     * Removing the eldest on write keeps memory bounded; a cache miss is
     * lazily repaired from Room by [buddyStateFor] (Room always holds the
     * authoritative snapshot). Zero user-facing behavior change.
     */
    private val buddyStates = object : LinkedHashMap<String, BuddyState>(
        BUDDY_STATES_MAX, 0.75f, /* accessOrder = */ true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, BuddyState>,
        ): Boolean = size > BUDDY_STATES_MAX
    }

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
     * after boot through the Firebase transport (`FirebaseRemoteFetcher`,
     * wired in init) and keeps the last known-good payload when offline.
     * Not exposed to screens yet (no UI change); consumed by the network
     * layer.
     */
    val remoteConfig: RemoteConfigManager = RemoteConfigManager(
        disk = FileConfigDisk(app),
        assets = AndroidAssetReader(app),
        appVersionCode = appVersionCodeOf(app),
    )

    init {
        viewModelScope.launch { boot() }
        // Batch 5A: expose today's live per-model usage to the UI. Flow emits
        // on every increment, PT midnight rollover, and initial DataStore read.
        viewModelScope.launch {
            usageTracker.usage.collect { du ->
                _uiState.update { it.copy(dailyUsage = du) }
            }
        }
    }

    /** Recomputes the update announcement from the active payload + prefs. */
    private suspend fun refreshUpdateAnnouncement() {
        val prefs = prefsStore.snapshot()
        val announcement = updateAnnouncementFor(
            remoteConfig.current.payload,
            appVersionCodeOf(applicationRef),
            snoozedVersionCode = prefs.updateSnoozedVersionCode,
            snoozeUntilMs = prefs.updateSnoozeUntilMs,
            nowMs = System.currentTimeMillis(),
        )
        _uiState.update { it.copy(updateAnnouncement = announcement) }
    }

    /** §7 action 1 — Boot: restore persisted; migrate invalid values. */
    private suspend fun boot() {
        val prefs = prefsStore.snapshot()

        // Migration rule (task 5.8): keep setup/prefs/tool/subject-valid/chapter-valid.
        // Phase 7: first launch shows NO demo sessions — an empty db stays
        // empty and HistoryScreen renders its "No sessions yet" empty state.
        // (MockAi.seedSessions stays for unit tests only.)
        val migratedSubject = prefs.subject?.takeIf { it in MockAiSyllabus }
        val migratedChapter = prefs.chapter
            .takeIf { PrefsStore.chapterValid(migratedSubject, it) }

        if (repository.isEmpty()) {
            // Phase 7: intentionally no seeding — empty stays empty.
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
        
        // Phase 26: Image Storage Garbage Collection.
        // Gather all active image URIs, then delete any file in the
        // attachments folder that is no longer referenced.
        val activeUris = mutableSetOf<String>()
        for (list in sessions.values) {
            for (session in list) {
                for (msg in session.messages) {
                    msg.image?.uri?.let { activeUris.add(it) }
                }
            }
        }
        val appContext = getApplication<Application>()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.penguiniq.ai.data.ImageStore.cleanUpOrphanedAttachments(appContext, activeUris)
        }

        // Phase 10: restore per-session Buddy working state (stored snapshot
        // + history rebuilt from messages). Corrupt/absent JSON → fresh topic
        // memory with rebuilt history; next turn runs query-only.
        for (list in sessions.values) {
            for (session in list) {
                if (session.tool != Tool.BUDDY) continue
                buddyStates[session.id] = com.penguiniq.ai.net.restoreBuddyState(
                    session.buddyStateJson,
                    session.messages,
                )
            }
        }
        _uiState.update {
            it.copy(
                klass = prefs.klass,
                activeGeminiModel = remoteConfig.current.providerConfigs()[providerId]?.generationModelId,
                apiKey = memoryKey,
                keySaveState = if (memoryKey.isNotEmpty()) ApiKeySaveState.Saved else ApiKeySaveState.Idle,
                themePref = prefs.themePref,
                tool = prefs.tool,
                subject = migratedSubject,
                chapter = migratedChapter,
                buddyMode = prefs.buddyMode,
                sessions = sessions,
                activeId = prefs.activeIds,
                splashVisible = it.splashVisible,   // C1: re-assert mat karo — RootShell restored route se reconcile karta hai; AppUiState default (true) cold start cover karta hai
                splashFull = !prefs.splashSeen,    // warm-start skip: false if already seen
                draft = prefs.draft,               // Batch 1 / P0-fix (#3): restore draft on boot
                setupSkipped = prefs.setupSkipped, // E: welcome was skipped earlier
                // F/G/H: one-time flags restored from prefs.
                firstAnswerCardSeen = prefs.firstAnswerCardSeen,
                coachFilterSeen = prefs.coachFilterSeen,
                coachExerciseSeen = prefs.coachExerciseSeen,
                coachBuddySeen = prefs.coachBuddySeen,
                // Update announcement from the already-active payload.
                updateAnnouncement = updateAnnouncementFor(
                    remoteConfig.current.payload,
                    appVersionCodeOf(applicationRef),
                    snoozedVersionCode = prefs.updateSnoozedVersionCode,
                    snoozeUntilMs = prefs.updateSnoozeUntilMs,
                    nowMs = System.currentTimeMillis(),
                ),
            )
        }
        // Phase 3: background Remote Config refresh. Non-blocking by
        // construction: boot state was already emitted above, so first render
        // and the splash timer never wait for this job. Phase 7: fetches the
        // approved console parameter; any failure keeps bundled/cached.
        viewModelScope.launch {
            val outcome = remoteConfig.refresh(FirebaseRemoteFetcher("penguiniq_config_v1"))
            // A fresh payload can carry a newer announcement than the one
            // bundled/cached at boot; recheck once after activation.
            if (outcome is RefreshOutcome.Activated) refreshUpdateAnnouncement()
        }
    }

    private suspend fun currentSessions(): Map<Tool, List<Session>> =
        repository.sessionsByTool().firstOrNull() ?: emptyMap()

    private val MockAiSyllabus: Set<String>
        get() = com.penguiniq.ai.data.Syllabus.SUBJECTS.keys

    /**
     * E key gate: a skipped student browses pickers, Learn, About and Help
     * freely, but the first generation attempt opens the setup sheet with a
     * one-line note instead of failing with an error bubble. The draft is
     * preserved and the generation is NOT auto-run; after setup the student
     * chooses to continue or not.
     */
    private fun gateOnSetup(tool: Tool) {
        val s = _uiState.value
        if (s.isSetup) return
        _uiState.update {
            it.copy(
                settingsOpen = true,
                settingsWelcome = true,
                keyGateNote = true,
                pendingAfterSetup = tool,
            )
        }
    }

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
                // E key gate: the setup sheet was opened by the gate. When the
                // student finishes setup and closes the sheet, offer to run the
                // generation they originally asked for (never automatic). When
                // they close without finishing, drop the pending intent; the
                // next attempt re-opens the gate. The draft is untouched.
                val gateClosing = it.keyGateNote
                if (gateClosing && it.pendingAfterSetup != null && it.isSetup) {
                    it.copy(
                        drawerOpen = false,
                        settingsOpen = false,
                        settingsWelcome = false,
                                                picker = null,
                        dropdown = null,
                        pendingDelete = null,
                        keyGateNote = false,
                        showContinueDialog = true,
                    )
                } else {
                    it.copy(
                        drawerOpen = false,
                        settingsOpen = false,
                        settingsWelcome = false,
                                                picker = null,
                        dropdown = null,
                        pendingDelete = null,
                        keyGateNote = false,
                        pendingAfterSetup = if (gateClosing) null else it.pendingAfterSetup,
                    )
                }
            }
            UiEvent.SkipSetup -> _uiState.update {
                // E: browse without a key. Persisted so the welcome Home does
                // not return on every cold start; Settings remains reachable.
                it.copy(setupSkipped = true, settingsOpen = false, settingsWelcome = false)
            }
            // --- production pass F/G: first-answer card + feedback ----------
            UiEvent.DismissFirstAnswerCard -> {
                _uiState.update { it.copy(firstAnswerCardSeen = true) }
                viewModelScope.launch { prefsStore.markFirstAnswerCardSeen() }
            }
            UiEvent.DismissCoachFilter -> {
                _uiState.update { it.copy(coachFilterSeen = true) }
                viewModelScope.launch { prefsStore.markCoachFilterSeen() }
            }
            UiEvent.DismissCoachExercise -> {
                _uiState.update { it.copy(coachExerciseSeen = true) }
                viewModelScope.launch { prefsStore.markCoachExerciseSeen() }
            }
            UiEvent.DismissCoachBuddy -> {
                _uiState.update { it.copy(coachBuddySeen = true) }
                viewModelScope.launch { prefsStore.markCoachBuddySeen() }
            }
            UiEvent.DismissUpdateAnnouncement, UiEvent.OpenUpdateAnnouncement -> {
                val version = _uiState.value.updateAnnouncement?.versionCode ?: 0
                _uiState.update { it.copy(updateAnnouncement = null) }
                if (version > 0) {
                    // Either button snoozes this version for 7 days; a newer
                    // versionCode in Remote Config always shows again sooner.
                    viewModelScope.launch { prefsStore.markUpdateSnoozed(version) }
                }
            }
            UiEvent.ContinueAfterSetup -> {
                val tool = _uiState.value.pendingAfterSetup
                _uiState.update { it.copy(showContinueDialog = false, pendingAfterSetup = null) }
                when (tool) {
                    Tool.EXERCISE -> generate()
                    else -> send()
                }
            }
            UiEvent.DeclineAfterSetup -> _uiState.update {
                it.copy(showContinueDialog = false, pendingAfterSetup = null)
            }
            UiEvent.OpenSettings -> _uiState.update {
                if (it.splashVisible) it // blocked during splash (§7 action 3)
                else it.copy(
                    drawerOpen = false,
                    settingsOpen = true,
                    settingsWelcome = !it.isSetup,
                    dropdown = null,
                )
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
                _uiState.update {
                    it.copy(
                        apiKey = event.key,
                        keySaveState = if (event.key.isBlank()) {
                            ApiKeySaveState.Idle
                        } else {
                            ApiKeySaveState.Saving
                        },
                    )
                }
                // Debounce Keystore writes while the user types, and expose the
                // result instead of failing silently. The in-memory key still
                // drives setup immediately; a failed write is visible and the
                // next keystroke retries.
                keySaveJob?.cancel()
                keySaveJob = viewModelScope.launch {
                    try {
                        val trimmed = event.key.trim()
                        if (trimmed.isEmpty()) {
                            // Clear immediately: if the user removes their key
                            // and backgrounds the app, the old secret must not
                            // reappear on the next launch.
                            credentialStore.clearKey(providerId)
                            _uiState.update {
                                if (it.apiKey == event.key) {
                                    it.copy(keySaveState = ApiKeySaveState.Idle)
                                } else {
                                    it
                                }
                            }
                        } else {
                            delay(300L)
                            // Stored trimmed as-is; keyForRequest enforces
                            // format at request time so typing is never
                            // blocked mid-paste.
                            credentialStore.saveKey(providerId, trimmed)
                            _uiState.update {
                                if (it.apiKey == event.key) {
                                    it.copy(keySaveState = ApiKeySaveState.Saved)
                                } else {
                                    it
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Never log key material.
                        _uiState.update {
                            if (it.apiKey == event.key) {
                                it.copy(keySaveState = ApiKeySaveState.Failed)
                            } else {
                                it
                            }
                        }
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
            is UiEvent.SetDraft -> {
                _uiState.update { it.copy(draft = event.text) }
                // Batch 1 / P0-fix (#3): debounced draft persistence so a
                // mid-typing process death keeps the composer contents.
                // 500 ms coalesces fast typing; send/newChat/pickTool go
                // through persist() which writes the (already-cleared)
                // draft synchronously, so no race.
                draftPersistJob?.cancel()
                draftPersistJob = viewModelScope.launch {
                    kotlinx.coroutines.delay(500L)
                    // F-02: the debounced write must not outlive the draft it
                    // captured. send()/newChat() cancel it, and this check
                    // covers the cancellation race where the delay already
                    // completed and the coroutine has not committed yet.
                    if (_uiState.value.draft != event.text) return@launch
                    persistNow()
                }
            }
            is UiEvent.Attach -> _uiState.update { it.copy(attached = event.image) }
            UiEvent.RemoveAttach -> _uiState.update { it.copy(attached = null) }
            UiEvent.AttachFailed -> _uiState.update {
                // 16.1: §13 ka defensive failure handling — image copy fail hua to
                // existing toast pattern se feedback (undoPayload null = sirf message).
                // Web source mein bhi ye silent tha; toast surfacing ek flagged ADDITION hai.
                it.copy(toast = ToastData(text = applicationRef.getString(R.string.pg_toast_image_load_failed), undoPayload = null))
            }

            // --- send / generate (guards + session lifecycle; streaming in Phase 11/12) ---
            UiEvent.Send -> send()
            UiEvent.Generate -> generate()
            UiEvent.StopGeneration -> stopGeneration()
            UiEvent.Regenerate -> regenerate()

            // --- session lifecycle ---
            is UiEvent.Resume -> resume(event.tool, event.sessionId)
            UiEvent.NewChat -> newChat()
            UiEvent.ToastUndo -> undo()
            UiEvent.DismissToast -> _uiState.update { it.copy(toast = null) }
            UiEvent.RetryMessage -> retry()
            UiEvent.Copied -> _uiState.update {
                it.copy(toast = ToastData(text = applicationRef.getString(R.string.pg_toast_copied), undoPayload = null))
            }
            is UiEvent.OpenCitation -> {
                _uiState.update {
                    // F: the student's first citation tap also retires the
                    // first-answer card — they have now seen where sources live.
                    it.copy(
                        openCitation = event.citation,
                        firstAnswerCardSeen = true,
                    )
                }
                viewModelScope.launch { prefsStore.markFirstAnswerCardSeen() }
            }
            UiEvent.CloseCitation -> _uiState.update { it.copy(openCitation = null) }

            // --- history ---
            is UiEvent.OpenHistory -> _uiState.update { it.copy(historyTool = event.tool, drawerOpen = false) }
            // Phase 10: swipe opens the confirmation dialog first (row snaps
            // back); the real delete happens only on ConfirmDelete.
            is UiEvent.RequestDelete -> {
                val session = _uiState.value.sessions[event.tool]
                    ?.firstOrNull { it.id == event.id } ?: return@onEvent
                _uiState.update {
                    it.copy(
                        pendingDelete = PendingDelete(event.tool, event.id, session.title),
                    )
                }
            }
            UiEvent.ConfirmDelete -> {
                val target = _uiState.value.pendingDelete ?: return@onEvent // idempotent
                _uiState.update { it.copy(pendingDelete = null) }
                performDelete(target.tool, target.sessionId)
            }
            UiEvent.CancelDelete -> _uiState.update { it.copy(pendingDelete = null) }
            UiEvent.HistoryBack -> goHome()

            // --- splash ---
            UiEvent.SplashFinished -> {
                _uiState.update { it.copy(splashVisible = false, splashFading = false) }
                viewModelScope.launch { prefsStore.markSplashSeen() }
            }

            // --- phase 7: Test Connection (transient; never persisted) ---
            is UiEvent.TestConnection -> testConnection(event.fieldValue)
        }
    }

    /**
     * Batch 5A (#11): resolve the working BuddyState for a session.
     * Fast path = in-memory LRU hit (touch bumps recency). Slow path = read
     * from Room via the session snapshot (buddyStateJson + messages) and
     * re-populate the cache. Empty state only if the session id is unknown —
     * which shouldn't happen for an active session but is safe.
     */
    private suspend fun buddyStateFor(sessionId: String): BuddyState {
        val cached = buddyStates[sessionId]
        if (cached != null) return cached
        val session = (_uiState.value.sessions[Tool.BUDDY] ?: emptyList())
            .firstOrNull { it.id == sessionId }
            ?: return BuddyState()
        val restored = com.penguiniq.ai.net.restoreBuddyState(
            session.buddyStateJson,
            session.messages,
        )
        buddyStates[sessionId] = restored
        return restored
    }

    /** Phase 10: the real delete (dialog-confirmed). Stream-cancel, Undo toast, Room delete. */
    private fun performDelete(tool: Tool, id: String) {
        val s = _uiState.value
        val session = s.sessions[tool]?.firstOrNull { it.id == id } ?: return
        // Cancel stream if deleting the active session
        if (s.activeId[tool] == id) {
            streamingJob?.cancel()
        }
        // Build undo payload
        val payload = UndoPayload(
            tool = tool,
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
            buddyStateJson = session.buddyStateJson,
        )
        _uiState.update {
            val list = (it.sessions[tool] ?: emptyList()).filter { sess -> sess.id != id }
            it.copy(
                sessions = it.sessions + (tool to list),
                activeId = it.activeId + (tool to null),
                streaming = false,
                toast = ToastData("Session deleted", payload),
            )
        }
        // F-02: invalidate snapshots captured before this delete, and queue the
        // delete behind any in-flight write so an older save cannot re-upsert
        // the removed session afterwards.
        sessionWriteGate.next()
        viewModelScope.launch {
            sessionWriteGate.runSerialized { repository.deleteSession(id) }
        }
        // Batch 5A (#11): drop any cached BuddyState — the Room row is gone,
        // so a later buddyStateFor lookup must not resurrect stale data.
        buddyStates.remove(id)
        persist()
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
                exerciseError = null,       // Batch 1 (#4): switching tools clears the exercise error context
                activePhase = null,         // B2: phase belongs to the cancelled request, not the new tool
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
        gateOnSetup(tool)                             // E: first generate without a key goes to setup

        // Batch 2 (#8): 1 s cooldown prevents accidental double-tap from
        // triggering two API calls. Silent guards above already filtered
        // invalid sends; this only fires for an otherwise-valid tap.
        if (!sendCooldown.tryAcquire(System.currentTimeMillis())) {
            _uiState.update {
                it.copy(
                    toast = ToastData(
                        text = applicationRef.getString(R.string.pg_toast_one_request_at_a_time),
                        undoPayload = null,
                    ),
                )
            }
            return
        }

        val text = s.draft
        val image = s.attached
        // Phase 8: session title comes from the FIRST parsed question so a
        // multi-question message still gets a readable title. Blank drafts
        // (image-only) keep the exact previous behavior.
        val titleText = if (text.isNotBlank()) {
            com.penguiniq.ai.net.parseQuestions(text).questions.firstOrNull()?.text ?: text
        } else text
        _uiState.update {
            val (sessions, activeId, title) = ensureSession(it, tool, titlize(titleText))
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
                // Phase 11R: in-progress partials persist as INTERRUPTED, so
                // an abrupt end (New Chat / tool switch / kill) is
                // distinguishable from a completed answer.
                status = MessageStatus.INTERRUPTED,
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
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch { streamReply(tool, text, image) }

        // Batch 5A (#10): fire-and-forget AI title for the first message of a
        // brand-new session. Skipped when:
        //   - this was NOT a new session (existing session resumed),
        //   - the message is image-only (text.isBlank() — nothing to title).
        // The truncation title from ensureSession stays if anything fails.
        //
        // Batch 5A follow-up: the title job now runs on Gemma, not Gemini, so
        // no Gemini RPD safety check is needed here — Gemma's quota is
        // independent and far larger. If Gemma is unavailable (provider off,
        // network error, model rejection), generateSessionTitle returns null
        // and the truncation title stands — silent, no UI impact.
        val wasNewSession = s.activeSession(tool) == null
        val newSessionId = _uiState.value.activeId[tool]
        if (wasNewSession && text.isNotBlank() && newSessionId != null) {
            viewModelScope.launch {
                val generated = realFacade.generateSessionTitle(text) ?: return@launch
                _uiState.update {
                    val list = (it.sessions[tool] ?: emptyList()).map { sess ->
                        if (sess.id == newSessionId) sess.copy(title = generated) else sess
                    }
                    it.copy(sessions = it.sessions + (tool to list))
                }
                persistSessions()
            }
        }
    }

    private var streamingJob: kotlinx.coroutines.Job? = null

    /** Batch 1 / P0-fix (#3): debounced draft-persist job; replaced on each keystroke. */
    private var draftPersistJob: kotlinx.coroutines.Job? = null

    /**
     * F-02: prefs and session snapshots each get one newest-wins writer. This
     * replaces fire-and-forget launches whose completion order was unrelated
     * to state order.
     */
    private val prefsWriteGate = LatestWriteGate()
    private val sessionWriteGate = LatestWriteGate()

    /** Batch 2 (#8): 1 s cooldown on Send to block accidental double-tap API calls. */
    private val sendCooldown = com.penguiniq.ai.net.SendCooldown()

    /*
     * P0 streaming cadence: state snapshots are coalesced by
     * [StreamingPatchGate] at most once per 16 ms, and the renderer samples the
     * latest snapshot on the display vsync. The old 33 ms timer was not
     * frame-aligned and capped the visible stream at ~30 FPS even on 90/120 Hz
     * screens.
     */

    /**
     * Queues one phase label for display (never suspends, never blocks the
     * delta collector). The pump applies [PhaseQueue]'s ordering + dwell.
     */
    private fun postPhase(context: com.penguiniq.ai.net.PhaseContext) {
        phaseInbox.trySend(context)
        if (phasePump?.isActive == true) return
        phasePump = viewModelScope.launch {
            while (isActive) {
                // Wake at the dwell boundary (bounded so a cleared queue
                // never spins). 100 ms idle ceiling costs nothing.
                val now = System.currentTimeMillis()
                val wait = phaseQueue.dueDelayMs(now).let { if (it <= 0L) 100L else it.coerceAtMost(100L) }
                val incoming = kotlinx.coroutines.withTimeoutOrNull(wait) { phaseInbox.receive() }
                if (incoming != null) phaseQueue.enqueue(incoming, System.currentTimeMillis())
                // Invariant: a phase label may only exist while a generation
                // is live. Terminal / cancel / tool-switch paths clear
                // streaming without touching this pump, so this gate is what
                // guarantees no queued label can surface after content.
                if (!_uiState.value.streaming) {
                    phaseQueue.clear()
                    // Park the pump: no live generation left, so nothing may
                    // publish. The next postPhase() restarts it.
                    break
                }
                phaseQueue.publishDue(System.currentTimeMillis())?.let { due ->
                    _uiState.update { st -> if (st.activePhase == due) st else st.copy(activePhase = due) }
                }
            }
        }
    }

    /**
     * Total phase teardown: first token, terminal event, cancel, tool
     * switch. Clears the queue first so a queued label can never appear
     * after real content is on screen, then drops the visible label.
     */
    private fun endPhaseDisplay() {
        phaseQueue.clear()
        _uiState.update { st -> if (st.activePhase == null) st else st.copy(activePhase = null) }
    }

    // ---- Phase label presenter (Batch 5A B2, reworked) --------------------
    // Phase events arrive in order from the facade, but phases that are
    // emitted back-to-back (Exercise: UNDERSTANDING then
    // SEARCHING_TEXTBOOK with no suspension between) land in the same
    // Compose frame and coalesce, so only the last one is ever rasterised.
    // A dedicated pump drains them through PhaseQueue with a minimum dwell.
    // The pump never sits in the delta path: posting is non-blocking, so
    // stream latency is untouched.
    private val phaseInbox = kotlinx.coroutines.channels.Channel<com.penguiniq.ai.net.PhaseContext>(
        kotlinx.coroutines.channels.Channel.UNLIMITED,
    )
    private val phaseQueue = PhaseQueue()
    private var phasePump: Job? = null

    /** Phase 7 Test Connection: single flight + 3 s cooldown; a failure never deletes the key. */
    private var connectionTestJob: Job? = null
    private var keySaveJob: Job? = null
    private val connectionTestGate = com.penguiniq.ai.net.ConnectionTestGate()

    private fun testConnection(fieldValue: String) {
        if (connectionTestJob?.isActive == true) return // single flight: running press ignored
        if (!connectionTestGate.tryAcquire(System.currentTimeMillis(), running = false)) return // cooldown
        _uiState.update {
            it.copy(connectionTest = ConnectionTestState(running = true, message = "Testing…", success = null))
        }
        connectionTestJob?.cancel()
        connectionTestJob = viewModelScope.launch {
            try {
                val override = fieldValue.trim()
                // Field value (latest keystroke) wins; else the stored key.
                val keyProvider = KeyProvider {
                    if (override.isNotEmpty()) override else credentialStore.keyForRequest(providerId)
                }
                val cfg = remoteConfig.current.providerConfigs()[providerId]
                if (cfg == null) {
                    _uiState.update {
                        it.copy(
                            connectionTest = ConnectionTestState(
                                running = false,
                                message = "This feature isn't available with your current setup.",
                                success = false,
                            ),
                        )
                    }
                    return@launch
                }
                val client = GeminiClient(
                    calls = PenguinHttp.client,
                    keyProvider = keyProvider,
                    baseUrl = cfg.baseUrl,
                    model = cfg.generationModelId,
                    providerId = providerId,
                    usageTracker = usageTracker,
                    fallbackModels = cfg.fallbackModels,
                    modelHealthStore = modelHealthStore,
                    onModelSelected = { model ->
                        _uiState.update { it.copy(activeGeminiModel = model) }
                    },
                )
                // (a) embedding must be 768-dim non-zero; (b) one tiny generation.
                client.embedQuery("ping", newRequestId())
                client.generateText(
                    "Say OK",
                    newRequestId(),
                    systemInstruction = null,
                    params = GenerationParams(maxOutputTokens = 10),
                )
                _uiState.update {
                    it.copy(
                        connectionTest = ConnectionTestState(
                            running = false,
                            message = "✓ Connection successful — you're good to go.",
                            success = true,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: BridgedFailure) {
                val msg = com.penguiniq.ai.net.connectionTestMessage(e.failure)
                _uiState.update {
                    it.copy(connectionTest = ConnectionTestState(running = false, message = msg, success = false))
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        connectionTest = ConnectionTestState(
                            running = false,
                            message = "Google's server didn't respond. Try again in a bit.",
                            success = false,
                        ),
                    )
                }
            }
        }
    }

    /**
     * §7 action 17 — stream via the real facade (Phase 7). Timing (TTFT,
     * ticks) now lives in the network path; this function only patches
     * chunks into state. Job cancellation (New Chat / tool switch / delete)
     * throws out of `collect`, so the partial text already patched is kept —
     * today's rule, unchanged — and callers reset `streaming` themselves.
     * The patch is activeId-bound: a stale stream never writes into a newly
     * selected session.
     *
     * Phase 9: [rawText] is the verbatim composer draft (blank for
     * image-only sends) and [image] the attached file, if any. Both travel
     * into the snapshot; the facade owns vision analysis + query composition.
     */
    private suspend fun streamReply(
        tool: Tool,
        rawText: String,
        image: com.penguiniq.ai.data.AttachImage?,
    ) {
        val s = _uiState.value
        val subject = s.subject ?: ""
        val sessionId = s.activeId[tool]
        val question = rawText.ifBlank { image?.name ?: "image question" }
        // Batch 3 (#5): the current session's message list, used to build
        // the multi-turn context. Null-safe; helper returns empty list when null.
        val session = sessionId?.let { id ->
            s.sessions[tool]?.firstOrNull { it.id == id }
        }

        // P0: delta coalescing — internal `full` accumulates every token in a
        // StringBuilder, but the UI snapshot is built only AFTER the frame gate
        // accepts. The old code evaluated `full + "▎"` for every delta, even
        // when the 33 ms throttle immediately returned it. Every emitted patch
        // still carries ALL text so far, so nothing is lost.
        val patchGate = StreamingPatchGate()
        fun patch(aiText: CharSequence, caret: Boolean, force: Boolean = false) {
            if (!patchGate.tryEmit(System.nanoTime(), force)) return
            val visibleText = buildStreamingPatch(aiText, caret)
            _uiState.update {
                val id = it.activeId[tool] ?: return@update it
                val sessionList = it.sessions[tool] ?: return@update it
                val sessionIndex = sessionList.indexOfFirst { it.id == id }
                if (sessionIndex < 0) return@update it
                val session = sessionList[sessionIndex]
                val lastMsgIndex = session.messages.lastIndex
                if (lastMsgIndex < 0) return@update it
                val oldMsg = session.messages[lastMsgIndex]
                if (oldMsg.role != com.penguiniq.ai.data.MessageRole.AI) return@update it
                // Phase 21: indexed mutation — single list copy per layer
                // instead of map/mapIndexed chains (4x less allocation per
                // tick, less GC pressure during long streams).
                val newMsg = oldMsg.copy(text = visibleText, pending = false, words = null)
                val newMessages = session.messages.toMutableList().also { it[lastMsgIndex] = newMsg }
                val newSession = session.copy(messages = newMessages)
                val newSessionList = sessionList.toMutableList().also { it[sessionIndex] = newSession }
                it.copy(sessions = it.sessions + (tool to newSessionList), streaming = caret)
            }
        }

        /**
         * Terminal patch: drop caret, mark COMPLETE, stop streaming, save.
         *
         * Batch 4B (#17): [citations] carries the retrieved-unit payload
         * returned by the facade (already includes title / unit type / full
         * source text after the 4B-1 model extension). Persisted inside the
         * trailing AI message so clickable chips survive process death.
         * Default null preserves the existing behaviour for callsites that
         * have no citations.
         */
        fun settle(
            aiText: String,
            citations: List<com.penguiniq.ai.net.Citation>? = null,
            modelId: String? = null,
        ) {
            patchGate.markEmitted(System.nanoTime())
            _uiState.update {
                val id = it.activeId[tool] ?: return@update it.copy(streaming = false)
                val list = (it.sessions[tool] ?: emptyList()).map { sess ->
                    if (sess.id != id) sess
                    else sess.copy(messages = sess.messages.mapIndexed { i, m ->
                        if (i == sess.messages.lastIndex && m.role == com.penguiniq.ai.data.MessageRole.AI)
                            m.copy(
                                text = aiText,
                                pending = false,
                                words = null,
                                status = MessageStatus.COMPLETE,
                                citations = citations,
                                modelId = modelId,
                            )
                        else m
                    })
                }
                // B2: settled — drop any lingering phase alongside the caret.
                it.copy(sessions = it.sessions + (tool to list), streaming = false, activePhase = null)
            }
        }

        // Phase 7 double-guard: Class 12 (or unset klass) never hits network.
        if (classNumberOf(s.klass) == null) {
            markError(tool, friendlyMessage(NetworkFailure.Validation(null, "class not available")) ?: "Gemini didn't send an answer. Check your internet and try again.")
            return
        }
        // Phase 7: swap this session's BuddyState into the facade's working
        // copy. Batch 5A (#11): use [buddyStateFor] so an LRU eviction falls
        // back to a fresh Room reload instead of an empty state.
        if (tool == Tool.BUDDY && sessionId != null) {
            realFacade.setBuddyState(buddyStateFor(sessionId))
        }
        val snapshot = RequestSnapshot(
            requestId = newRequestId(),
            tool = tool,
            query = question,
            subject = subject,
            chapter = s.chapter,
            buddyMode = s.buddyMode,
            attachment = image?.toRef(),
            // Batch 3 (#5): last 6 USER→AI pairs from the current session, so
            // Answer Maker can continue follow-ups ("aur samjhao", "example do")
            // instead of restarting from scratch. Pending/failed AI replies and
            // the current in-flight question are stripped by the helper.
            conversation = com.penguiniq.ai.net.buildAnswerConversation(
                session?.messages ?: emptyList(),
            ),
            providerId = providerId,
            configVersion = remoteConfig.current.payload.configVersion,
            createdAtMs = System.currentTimeMillis(),
        )

        try {
            // P0: append-only accumulation without re-copying the answer per delta.
            val full = StringBuilder()
            // ANSWER MAKER RETRY FIX: never throw inside collect on Failed.
            // Kotlin Flow enforces exception transparency (SafeCollector): a
            // collector that throws on a terminal event corrupts the flow's
            // emission state. The facade then re-tries to emit from its own
            // catch blocks, triggering `IllegalStateException: Flow exception
            // transparency is violated` — a different symptom per tool:
            //   BUDDY: the ISE eventually escapes to ViewModel's catch(Exception)
            //          and markError runs — which is why its Retry appears.
            //   ANSWER: the facade's guarded catch swallows the throw, collect()
            //          returns normally, settle("") runs, and the failed message
            //          is marked COMPLETE with empty text — no error UI, no
            //          Retry button. That is the reported bug.
            // Fix: record the failure, let collect() return, then call markError
            // explicitly and skip settle/persist. Identical path for both tools.
            var failed: NetworkFailure? = null
            // B2: once the first token lands, no later Phase may resurrect
            // the status. The facade emits phases before deltas, so this is
            // normally a no-op; it makes the ordering guarantee explicit.
            var sawDelta = false
            // Batch 4B (#17): citations from the terminal Completed event.
            // Populated once, read by settle() below. Null when the facade
            // returned none (e.g. no retrieval ran, or provider omitted them).
            var lastCitations: List<com.penguiniq.ai.net.Citation>? = null
            var lastModelId: String? = null
            realFacade.streamAnswer(snapshot).collect { event ->
                when (event) {
                    is GenerationEvent.Started -> Unit
                    is GenerationEvent.Delta -> {
                        sawDelta = true
                        full.append(event.delta)
                        // B2: first real token ends the phase display. Cleared
                        // unconditionally (queue first, so nothing queued can
                        // surface after content is visible).
                        endPhaseDisplay()
                        // Allocation-safe: patch() checks the gate before it
                        // materialises this snapshot + caret.
                        patch(full, caret = true)
                    }
                    is GenerationEvent.Completed -> {
                        // Bridged Buddy path emits no deltas — full text arrives here.
                        if (full.isEmpty()) {
                            full.setLength(0)
                            full.append(event.result.text)
                        }
                        // Batch 4B (#17): capture the retrieved-unit citations.
                        lastCitations = event.result.citations.takeIf { it.isNotEmpty() }
                        lastModelId = event.result.modelId
                        // B2: terminal — no phase may survive into the settled reply.
                        endPhaseDisplay()
                    }
                    is GenerationEvent.Failed -> {
                        failed = event.failure
                        // B2: clear before markError stamps the failure bubble.
                        endPhaseDisplay()
                    }
                    is GenerationEvent.Cancelled ->
                        throw CancellationException("cancelled: ${event.requestId}")
                    // Batch 5A Phase B2: contextual status from the facade. One
                    // phase at a time (latest wins); transient, never persisted.
                    // Guarded by requestId so a stale stream cannot write status
                    // into a newly started request.
                    is GenerationEvent.Phase -> {
                        if (!sawDelta && event.requestId == snapshot.requestId) {
                            postPhase(event.context)
                        }
                    }
                }
            }
            failed?.let { failure ->
                // TEMP DIAGNOSTIC: authoritative UI-side terminal failure.
                DiagnosticLog.log { "[GenFail] ui failure code=${failure.code} stage=${failure.stage} tool=$tool" }
                val msg = friendlyMessage(failure)
                if (msg == null) {
                    _uiState.update { it.copy(streaming = false, activePhase = null) }
                } else {
                    _uiState.update { it.copy(draft = rawText, attached = image, activePhase = null) }
                    markError(tool, msg)
                }
                return
            }
            // Completion: drop caret, mark COMPLETE, streaming=false, save.
            if (tool == Tool.BUDDY && sessionId != null) {
                // Phase 10: commit working state AND persist the snapshot to
                // Room before the terminal save (survives kill/reboot).
                // Subject/chapter/mode change-event saves are deliberately
                // skipped: the engine detects switches at turn time, and
                // pre-writing them would defeat its anchor-wipe logic.
                val committed = realFacade.buddyState
                buddyStates[sessionId] = committed
                _uiState.update {
                    val list = (it.sessions[Tool.BUDDY] ?: emptyList()).map { sess ->
                        if (sess.id == sessionId) {
                            sess.copy(buddyStateJson = committed.toSnapshotJson())
                        } else sess
                    }
                    it.copy(sessions = it.sessions + (Tool.BUDDY to list))
                }
            }
            // Phase P1 — bounded diagram repair.
            //
            // The prompts ask for diagrams aggressively, but a model can still
            // answer "draw a labelled diagram of X" in prose. When that happens,
            // make ONE small extra call that returns only the SVG and append it.
            // The retry never throws, never changes the terminal status, and is
            // skipped for exercise sets (they have no user query).
            if (tool == Tool.ANSWER || tool == Tool.BUDDY) {
                // Materialise once for the terminal decision, never per delta.
                val completedText = full.toString()
                val needsDiagram = DiagramRequest.needs(query = question, answer = completedText)
                if (needsDiagram) {
                    val reply = realFacade.diagramOnlyRetry(snapshot)
                    val fence = reply?.let { DiagramRequest.firstDiagramFence(it) }
                    if (fence != null && fence.length <= DiagramRequest.MAX_FENCE_CHARS) {
                        // The diagram came from this retry model; label honestly.
                        lastModelId = realFacade.lastDiagramRetryModelId ?: lastModelId
                        val repaired = completedText.trimEnd() + "\n\n" + fence + "\n"
                        full.setLength(0)
                        full.append(repaired)
                        // Show it immediately; settle() below persists the same text.
                        patch(full, caret = false, force = true)
                    }
                }
            }
            // Batch 4B (#17): persist the citation payload alongside the text
            // (via settle → Message.citations → saveSessions → citationsJson).
            settle(full.toString(), lastCitations, lastModelId)
            persistSessions()
            // Phase 8: question-count cap → one small toast (no new UI).
            if (tool == Tool.ANSWER) {
                realFacade.lastAnswerNotes
                    .filterIsInstance<com.penguiniq.ai.net.ParseNote.LimitApplied>()
                    .firstOrNull()?.let { limited ->
                        _uiState.update {
                            it.copy(
                                toast = ToastData(
                                    text = applicationRef.getString(R.string.pg_toast_first_questions_sent, limited.cap),
                                    undoPayload = null,
                                ),
                            )
                        }
                    }
            }
        } catch (e: CancellationException) {
            throw e // coroutines 1.9: cancellation must propagate — partial stays, callers clean up
        } catch (e: BridgedFailure) {
            // Cancelled is silent (user cancelled); every other typed failure
            // becomes one short student-friendly message — never raw output.
            // Phase 27 (draft preservation): restore the composer on ANY
            // non-cancelled failure, not just image-branch ones. Previously a
            // network failure cleared the draft; the student had to retype
            // their question from scratch. Now they see their original text
            // (and any attachment) back and can choose:
            //   1. Tap Retry on the error bubble → same request re-run
            //   2. Edit the draft and hit Send → modified request
            // Partial AI text (if any chunks arrived) stays preserved by
            // markError; this restore only touches the composer fields.
            val msg = friendlyMessage(e.failure)
            if (msg == null) {
                _uiState.update { it.copy(streaming = false) }
            } else {
                _uiState.update { it.copy(draft = rawText, attached = image) }
                markError(tool, msg)
            }
        } catch (e: Exception) {
            // Phase 27b: Restore draft on generic exceptions too (safety net)
            _uiState.update { it.copy(draft = rawText, attached = image) }
            markError(tool, friendlyMessage(NetworkFailure.Unknown(null)) ?: "Gemini didn't send an answer. Check your internet and try again.")
        }
    }

    /**
     * Phase 9: stamp a generation failure onto the active session's trailing AI
     * message. Partial text (if any chunks arrived) stays in `text`; `error` is
     * transient — Room has no error column, so reloads render the partial as normal.
     * Phase 11R: partial-with-error persists as ERROR (copyable, retryable).
     */
    private fun markError(tool: Tool, msg: String) {
        _uiState.update {
            val id = it.activeId[tool] ?: return@update it.copy(streaming = false)
            val list = (it.sessions[tool] ?: emptyList()).map { sess ->
                if (sess.id != id) sess
                else {
                    // Phase 28: Robustly find the LAST AI message, not just
                    // lastIndex. If the last message isn't AI (e.g., state race),
                    // the error still lands on the correct target.
                    val lastAiIndex = sess.messages.indexOfLast { m -> m.role == com.penguiniq.ai.data.MessageRole.AI }
                    if (lastAiIndex == -1) sess
                    else sess.copy(messages = sess.messages.mapIndexed { i, m ->
                        if (i == lastAiIndex)
                            m.copy(
                                // Strip the streaming caret from partial text — it
                                // is a live-only marker and must not persist in a
                                // failed message that the user can read or copy.
                                text = com.penguiniq.ai.ui.markdown.stripCaretForCopy(m.text),
                                pending = false,
                                words = null,
                                error = msg,
                                status = MessageStatus.ERROR,
                            )
                        else m
                    })
                }
            }
            // B2: error path is terminal too — never leave a phase spinning.
            it.copy(sessions = it.sessions + (tool to list), streaming = false, activePhase = null)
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
        // Phase 28: If user message isn't found (edge case), fall back to
        // current draft or session title so Retry always works.
        val userMsg = session.messages.take(errIdx)
            .lastOrNull { it.role == com.penguiniq.ai.data.MessageRole.USER }
        val textToRetry = userMsg?.text ?: _uiState.value.draft.ifBlank { session.title }
        val imageToRetry = userMsg?.image ?: _uiState.value.attached
        val words = MockAi.waitWordsFor(tool, hasImage = imageToRetry != null)
        _uiState.update {
            val list = (it.sessions[tool] ?: emptyList()).map { sess ->
                if (sess.id != id) sess
                else sess.copy(messages = sess.messages.mapIndexed { i, m ->
                    if (i == errIdx) com.penguiniq.ai.data.Message(
                        role = com.penguiniq.ai.data.MessageRole.AI,
                        text = "",
                        pending = true,
                        words = words,
                        status = MessageStatus.INTERRUPTED,
                    )
                    else m
                })
            }
            it.copy(sessions = it.sessions + (tool to list), streaming = true, toast = null)
        }
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch { streamReply(tool, textToRetry, imageToRetry) }
    }

    /** §7 action 16 — generate: reuse-or-create exercise session keyed by subject+chapter. */
    private fun generate() {
        val s = _uiState.value
        gateOnSetup(Tool.EXERCISE)                    // E: same key gate for Exercise Maker
        // 12.3: reducer guard CTA guard ke identical (Golden Rule 5). Exercise ke liye
        // chapter MANDATORY hai (§1: no whole-subject pseudo-item), chat se alag.
        if (s.streaming || s.subject == null || s.chapter == null) return
        if (s.tool != Tool.EXERCISE) return
        // Phase 7 double-guard: Class 12 never hits network (toast, no session).
        if (classNumberOf(s.klass) == null) {
            _uiState.update {
                it.copy(
                    toast = ToastData(
                        text = friendlyMessage(NetworkFailure.Validation(null, "class not available"))
                            ?: "Gemini didn't send an answer. Check your internet and try again.",
                        undoPayload = null,
                    ),
                )
            }
            return
        }
        val subject = s.subject!!
        val chapter = s.chapter!!

        // P1 note: activeId persist generate() ke end par hota hai (STEP 1b), kyunki
        // reuse branch mein naya session hota hi nahi.
        // Phase 25 (overwrite fix): reuse only the ACTIVE session's own content,
        // and only if its subject+chapter still match current filters. When
        // newChat cleared activeId, this returns null → always create a new
        // session, so the previous one survives in History. Old behaviour
        // silently overwrote any matching session by subject+chapter,
        // destroying the user's previous exercise.
        val activeExerciseId = s.activeId[Tool.EXERCISE]
        val activeSess = activeExerciseId?.let { id ->
            (s.sessions[Tool.EXERCISE] ?: emptyList()).firstOrNull { it.id == id }
        }
        val existing = activeSess?.takeIf {
            it.subject == subject && it.chapter == chapter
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
            // Phase 11R: generation starts INTERRUPTED (partial kept on any
            // abrupt end); Completed flips it to COMPLETE.
            val marked = list.map { sess ->
                if (sess.id == session.id) sess.copy(exerciseStatus = MessageStatus.INTERRUPTED)
                else sess
            }
            it.copy(
                sessions = it.sessions + (Tool.EXERCISE to
                    (if (existing != null) marked else marked + session.copy(exerciseStatus = MessageStatus.INTERRUPTED))),
                activeId = it.activeId + (Tool.EXERCISE to session.id),
                streaming = true,
                exerciseError = null, // Batch 1 / P0-fix (#4): new attempt clears any prior error
            )
        }

        persist() // P1: activeId DataStore mein — process death ke baad bhi wahi exercise active
        // M1: job track karo taaki send()/NewChat use cancel kar sakein. Pehle anonymous tha →
        // uncancellable, aur TTFT ke dauraan cancel par streaming = true hamesha atka rehta.
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch {
            val exerciseGate = StreamingPatchGate()
            try {
                // Phase 7: exercise flows through the real facade (ONE chunk).
                val snapshot = RequestSnapshot(
                    requestId = newRequestId(),
                    tool = Tool.EXERCISE,
                    query = "",
                    subject = subject,
                    chapter = chapter,
                    buddyMode = _uiState.value.buddyMode,
                    attachment = null,
                    conversation = emptyList(),
                    providerId = providerId,
                    configVersion = remoteConfig.current.payload.configVersion,
                    createdAtMs = System.currentTimeMillis(),
                )
                var failed: NetworkFailure? = null
                var sawDelta = false
                // Authoritative streamed text. UI patches are throttled copies.
                val exerciseFull = StringBuilder()
                realFacade.streamExercise(snapshot).collect { event ->
                    when (event) {
                        is GenerationEvent.Started -> Unit
                        is GenerationEvent.Delta -> {
                            sawDelta = true
                            // B2: first token ends the exercise phase display
                            // (queue cleared first — see endPhaseDisplay).
                            endPhaseDisplay()
                            // P0: accumulate EVERY delta, patch at most once
                            // per frame interval. The previous version returned early
                            // before appending, so any delta that arrived inside
                            // the throttle window was dropped for good — a
                            // stopped/interrupted exercise kept the gap, and the
                            // live text disagreed with the final payload.
                            exerciseFull.append(event.delta)
                            // Check before toString(): a skipped patch must not allocate.
                            if (!exerciseGate.tryEmit(System.nanoTime())) return@collect
                            val snapshotText = exerciseFull.toString()
                            _uiState.update {
                                val list = (it.sessions[Tool.EXERCISE] ?: emptyList()).map { sess ->
                                    if (sess.id == session.id) sess.copy(exercise = snapshotText) else sess
                                }
                                it.copy(sessions = it.sessions + (Tool.EXERCISE to list))
                            }
                        }
                        is GenerationEvent.Completed -> {
                            _uiState.update {
                                val list = (it.sessions[Tool.EXERCISE] ?: emptyList()).map { sess ->
                                    if (sess.id == session.id) sess.copy(
                                        exercise = event.result.text.ifEmpty { exerciseFull.toString() },
                                        exerciseStatus = MessageStatus.COMPLETE,
                                        exerciseModelId = event.result.modelId,
                                    ) else sess
                                }
                                // B2: terminal — clear the phase with the final text.
                                it.copy(
                                    sessions = it.sessions + (Tool.EXERCISE to list),
                                    activePhase = null,
                                )
                            }
                        }
                        is GenerationEvent.Failed -> {
                            failed = event.failure
                            // B2: clear before the inline error renders.
                            endPhaseDisplay()
                        }
                        is GenerationEvent.Cancelled ->
                            throw CancellationException("cancelled: ${event.requestId}")
                        // Batch 5A Phase B2: exercise-side contextual status.
                        // Same requestId guard as the chat path.
                        is GenerationEvent.Phase -> {
                            if (!sawDelta && event.requestId == snapshot.requestId) {
                                postPhase(event.context)
                            }
                        }
                    }
                }
                failed?.let { failure ->
                    // Same flow-transparency fix as streamReply: never throw
                    // from a collect lambda on a terminal event. Handle the
                    // failure here, explicitly, and skip the persist path.
                    // Batch 1 / P0-fix (#4): surface the failure inline with a
                    // Retry button (matches chat's AiError). null (cancelled)
                    // clears the error without showing anything.
                    val msg = friendlyMessage(failure)
                    _uiState.update {
                        it.copy(streaming = false, exerciseError = msg, activePhase = null)
                    }
                    return@launch
                }
                _uiState.update { it.copy(streaming = false, activePhase = null) }
                persistSessions()
            } catch (e: CancellationException) {
                throw e // cancel path: partial exercise text stays, finally unsticks streaming
            } catch (e: BridgedFailure) {
                // Batch 1 / P0-fix (#4): inline AiError + Retry instead of
                // a transient toast, matching the chat surface.
                val msg = friendlyMessage(e.failure)
                _uiState.update {
                    it.copy(streaming = false, exerciseError = msg, activePhase = null)
                }
            } catch (e: Exception) {
                // Batch 1 / P0-fix (#4): generic failures also surface inline
                // so the Retry affordance is always there.
                _uiState.update {
                    it.copy(
                        streaming = false,
                        exerciseError = friendlyMessage(NetworkFailure.Unknown(null))
                            ?: "Gemini didn't send an answer. Check your internet and try again.",
                        activePhase = null,
                    )
                }
            } finally {
                // H4-style cleanup: TTFT ke beech cancel hua to streaming stuck true na rahe.
                // Normal path par isActive true → koi extra write nahi.
                if (!currentCoroutineContext().isActive) {
                    _uiState.update { it.copy(streaming = false, activePhase = null) }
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
                                picker = null,
                dropdown = null,
                pendingDelete = null, // Phase 10: history dialog never follows into chat
                exerciseError = null, // Batch 1 (#4): resuming a session starts a fresh exercise context
            )
        }
        persist()
    }

    /**
     * Batch 4 (#12): replace the trailing completed/stopped AI reply with a
     * fresh attempt for the same preceding user message. Skips the ERROR
     * case — that path already has Retry. No-op when: streaming is in
     * progress, no session is active, no preceding user message exists, or
     * the last AI message is still pending/failed.
     */
    private fun regenerate() {
        val s = _uiState.value
        if (s.streaming) return
        val tool = s.tool ?: return
        if (tool == Tool.EXERCISE) return // exercise has its own regenerate-via-Generate path
        val id = s.activeId[tool] ?: return
        val session = (s.sessions[tool] ?: emptyList()).firstOrNull { it.id == id } ?: return
        val lastAiIdx = session.messages.indexOfLast {
            it.role == com.penguiniq.ai.data.MessageRole.AI
        }
        if (lastAiIdx < 0) return
        val lastAi = session.messages[lastAiIdx]
        if (lastAi.pending || lastAi.error != null) return // ERROR handled by Retry
        // Batch 4 (#12) fix: userMsg's INDEX is needed below for the BUDDY
        // state reset. Prior code captured only the value, which forced the
        // state-reset to be either missing (bug) or guessed from elsewhere.
        val userMsgIdx = (0 until lastAiIdx).lastOrNull { i ->
            session.messages[i].role == com.penguiniq.ai.data.MessageRole.USER
        } ?: return
        val userMsg = session.messages[userMsgIdx]
        val words = MockAi.waitWordsFor(tool, hasImage = userMsg.image != null)
        // Batch 4 (#12) fix: BUDDY keeps an in-memory BuddyState per session
        // whose `history` is NOT rebuilt from Room on each turn — only on boot.
        // Without resetting it here, regenerate commits the NEW answer on top
        // of the OLD answer for the same user message, duplicating that pair
        // in history (observed: [(Q1,A1), (Q1,A1')]). Rebuilding the state
        // from Room messages up to (excluding) the current user message gives
        // a clean history that matches what the model saw the FIRST time.
        // ANSWER tool is unaffected — it rebuilds history from messages on
        // every call via buildAnswerConversation, so regenerate is naturally
        // idempotent for it.
        if (tool == Tool.BUDDY) {
            buddyStates[id] = com.penguiniq.ai.net.restoreBuddyState(
                session.buddyStateJson,
                session.messages.subList(0, userMsgIdx),
            )
        }
        _uiState.update {
            val list = (it.sessions[tool] ?: emptyList()).map { sess ->
                if (sess.id != id) sess
                else sess.copy(messages = sess.messages.mapIndexed { i, m ->
                    if (i == lastAiIdx) com.penguiniq.ai.data.Message(
                        role = com.penguiniq.ai.data.MessageRole.AI,
                        text = "",
                        pending = true,
                        words = words,
                        status = MessageStatus.INTERRUPTED,
                    ) else m
                })
            }
            it.copy(sessions = it.sessions + (tool to list), streaming = true, toast = null)
        }
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch {
            streamReply(tool, userMsg.text, userMsg.image)
        }
    }

    /**
     * Batch 2 (#6): user tapped Stop during streaming. Cancel the active
     * generation job, keep any partial AI text already rendered (mark it
     * INTERRUPTED so the UI shows "Stopped — partial answer"), and drop
     * trailing empty pending AI rows (nothing to show). Filters, draft,
     * and activeId are intentionally NOT touched — only newChat() clears
     * those. Idempotent: no-op when already not streaming.
     */
    private fun stopGeneration() {
        val s = _uiState.value
        if (!s.streaming) return
        streamingJob?.cancel()
        streamingJob = null
        val tool = s.tool ?: return
        val id = s.activeId[tool] ?: return
        _uiState.update {
            val list = (it.sessions[tool] ?: emptyList()).map { sess ->
                if (sess.id != id) sess
                else {
                    val cleaned = sess.messages.dropLastWhile {
                        it.role == com.penguiniq.ai.data.MessageRole.AI &&
                            it.text.isEmpty() && it.pending
                    }
                    val settled = if (cleaned.isNotEmpty() &&
                        cleaned.last().role == com.penguiniq.ai.data.MessageRole.AI &&
                        cleaned.last().text.isNotEmpty()
                    ) {
                        cleaned.dropLast(1) + cleaned.last().copy(
                            pending = false,
                            words = null,
                            status = MessageStatus.INTERRUPTED,
                        )
                    } else cleaned
                    sess.copy(messages = settled)
                }
            }
            // B2: user stopped — the phase must not outlive the cancelled stream.
            it.copy(sessions = it.sessions + (tool to list), streaming = false, activePhase = null)
        }
        persistSessions()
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
                activePhase = null, // B2: cleared chat shows no leftover status
                drawerOpen = false,
                settingsOpen = false,
                                picker = null,
                dropdown = null,
                exerciseError = null, // Batch 1 (#4): NewChat clears any prior exercise error
                toast = ToastData(
                    text = if (tool == com.penguiniq.ai.data.Tool.EXERCISE)
                        "Paper cleared" else "Chat cleared",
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
                buddyStateJson = payload.buddyStateJson, // Phase 10: Buddy snapshot bhi restore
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

    /**
     * H1: full-snapshot writer — every persist() writes the whole state,
     * null = key removal. Phase 2: key material excluded (metadata only).
     *
     * F-02: cancelling the debounce first prevents a queued draft-only write
     * from landing after this full snapshot (which carries draft = "").
     */
    private fun persist() {
        draftPersistJob?.cancel()
        draftPersistJob = null
        persistNow()
    }

    private fun persistNow() {
        val s = _uiState.value
        val ticket = prefsWriteGate.next()
        viewModelScope.launch {
            prefsWriteGate.commitIfLatest(ticket) {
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
                    // Batch 1 / P0-fix (#3): keep DataStore's draft in sync with
                    // state. Called after every state-clearing action (send,
                    // newChat, pickTool, undo) so the persisted draft matches.
                    draft = s.draft,
                    // E: the skip choice is part of the persisted prefs snapshot.
                    setupSkipped = s.setupSkipped,
                )
            }
        }
    }

    private fun persistSessions() {
        val s = _uiState.value
        val ticket = sessionWriteGate.next()
        viewModelScope.launch {
            sessionWriteGate.commitIfLatest(ticket) {
                repository.saveSessions(s.sessions.values.flatten())
            }
        }
    }

    companion object {
        /** Batch 5A (#11): hard cap on cached BuddyStates (LRU-evicted above this). */
        private const val BUDDY_STATES_MAX = 50
    }
}
