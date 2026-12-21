package com.penguiniq.ai.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.penguiniq.ai.ui.components.DrawerLink
import com.penguiniq.ai.ui.components.PenguinDrawer
import com.penguiniq.ai.ui.components.PenguinToastHost
import com.penguiniq.ai.ui.components.PickerSheet
import com.penguiniq.ai.ui.components.SettingsSheet
import com.penguiniq.ai.ui.navigation.AppNavHost
import com.penguiniq.ai.ui.navigation.Routes
import com.penguiniq.ai.ui.state.AppViewModel
import com.penguiniq.ai.ui.state.DropdownKind
import com.penguiniq.ai.ui.state.UiEvent
import kotlinx.coroutines.delay

/*
 * RootShell — overlay stacking + wiring (frontend.md §1, §3.6–3.11; roadmap
 * 4.3, 7.7). The z-order inside the content Box:
 *
 *   screens (z 0) < sheets (z 50) < toast (z 70)
 *
 * REGRESSION FIX (R1): app content now lives INSIDE ModalNavigationDrawer's
 * content slot — the M3-intended pattern. Previously the drawer was composed
 * as a floating sibling AFTER AppNavHost, putting its full-screen
 * anchoredDraggable gesture layer ABOVE every screen; whenever
 * startDragImmediately (= isAnimationRunning) was true it consumed DOWN
 * events in the Initial pass and killed all taps (settings/menu dead, drawer
 * swipe-only). As a parent, the gesture layer sits behind its children and
 * only claims drag gestures after touch-slop.
 *
 * R2: drawer gestures are disabled during splash (no swipe-to-open there).
 * R3: the reducer itself guards all overlay-open events during splash.
 */
@Composable
fun RootShell(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    viewModel: AppViewModel = viewModel(),
) {
    // F-06: STARTED-gated collection (matches MainActivity).
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    // Phase 10: haptic for the toast Undo tap (single source; VM untouched).
    val haptics = LocalHapticFeedback.current

    // C1: NavController back stack process death mein survive karta hai
    // (rememberSaveable-based saver), par ViewModel nahi — boot() phir se
    // splashVisible = true assert karta hai jabki NavHost chat/{tool} restore
    // kar chuka hai. SplashFinished sirf SplashScreen se fire hota hai, jo
    // compose hi nahi hoga → saare overlay guards hamesha block.
    // Reconcile: navigation hi "past splash?" ka source of truth hai.
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    // splashVisible key mein hai: effect self-terminating hai — flag false hote hi
    // restart hota hai, guard hit karta hai, no-op. Pathological ordering (boot() pehle
    // complete) mein bhi deterministic re-run guarantee karta hai.
    LaunchedEffect(currentRoute, uiState.splashVisible) {
        if (currentRoute != null &&
            currentRoute != com.penguiniq.ai.ui.navigation.Routes.SPLASH &&
            uiState.splashVisible
        ) {
            viewModel.onEvent(com.penguiniq.ai.ui.state.UiEvent.SplashFinished)
        }
    }

    // uiState → drawerState (programmatic open/close from the reducer).
    LaunchedEffect(uiState.drawerOpen) {
        if (uiState.drawerOpen) {
            if (drawerState.currentValue != DrawerValue.Open) drawerState.open()
        } else {
            if (drawerState.currentValue != DrawerValue.Closed) drawerState.close()
        }
    }

    // drawerState → uiState (swipe gestures bypass the reducer — mirror them back).
    // Loop-safe: open()/close() are no-ops when already in the target state.
    LaunchedEffect(drawerState) {
        snapshotFlow { drawerState.targetValue }.collect { target ->
            val open = target == DrawerValue.Open
            if (open != viewModel.uiState.value.drawerOpen) {
                viewModel.onEvent(if (open) UiEvent.OpenDrawer else UiEvent.CloseDrawer)
            }
        }
    }

    // F8: hardware/gesture Back closes the top-most overlay instead of navigating.
    val anyOverlayOpen = uiState.drawerOpen || uiState.settingsOpen ||
        uiState.picker != null || uiState.dropdown != null ||
        uiState.pendingDelete != null
    BackHandler(enabled = anyOverlayOpen) {
        viewModel.onEvent(UiEvent.ScrimTap)
    }

    // Toast auto-dismiss: 5 s so Undo is reachable for a delete.
    LaunchedEffect(uiState.toast) {
        if (uiState.toast != null) {
            delay(5_000)
            viewModel.onEvent(UiEvent.DismissToast)
        }
    }

    // Local composable lambda — phone aur tablet dono paths se render hota hai.
    val drawerAndOverlays: @Composable () -> Unit = {
        PenguinDrawer(
            sessionsByTool = uiState.sessions,
            klass = uiState.klass,
            onOpenHistory = { tool ->
                // M4: reducer sirf state set karta hai — navigation yahin (NavController ka owner).
                // Callback-based navigate one-shot-safe hai; LaunchedEffect(historyTool) same-tool
                // dobara open par re-fire nahi hota.
                viewModel.onEvent(UiEvent.OpenHistory(tool))
                navController.navigate(com.penguiniq.ai.ui.navigation.Routes.history(tool)) {
                    launchSingleTop = true
                }
            },
            onResume = { tool, id ->
                // M4: drawer session row → resume + screen push (convention: AppNavHost onPickTool jaisa).
                viewModel.onEvent(UiEvent.Resume(tool, id))
                when (tool) {
                    com.penguiniq.ai.data.Tool.EXERCISE -> navController.navigate(
                        com.penguiniq.ai.ui.navigation.Routes.EXERCISE,
                    ) { launchSingleTop = true }
                    else -> navController.navigate(com.penguiniq.ai.ui.navigation.Routes.chat(tool)) {
                        launchSingleTop = true
                    }
                }
            },
            onOpenInfo = { link ->
                viewModel.onEvent(UiEvent.CloseDrawer)
                when (link) {
                    DrawerLink.ABOUT -> navController.navigate(Routes.ABOUT) { launchSingleTop = true }
                    DrawerLink.HELP -> navController.navigate(Routes.HELP) { launchSingleTop = true }
                }
            },
            onClose = { viewModel.onEvent(UiEvent.CloseDrawer) },
            drawerState = drawerState,
            gesturesEnabled = !uiState.splashVisible, // R2: no swipe-to-open during splash
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // z 0 — screen layer (splash is the start destination)
                AppNavHost(
                    navController = navController,
                    uiState = uiState,
                    onEvent = viewModel::onEvent,
                )

                // z 50 — sheets (drawer is our parent now; its scrim is handled
                // by M3 itself). ModalBottomSheet renders in its own dialog
                // window, so nesting here does not affect its z-order.
                if (uiState.settingsOpen) {
                    SettingsSheet(
                        isSetup = uiState.isSetup,
                        klass = uiState.klass,
                        apiKey = uiState.apiKey,
                        welcome = uiState.settingsWelcome,
                        keyGateNote = uiState.keyGateNote,
                        keySaveState = uiState.keySaveState,
                        themePref = uiState.themePref,
                        showKey = uiState.showKey,
                        onDismiss = { viewModel.onEvent(UiEvent.ScrimTap) },
                        onPickClass = { viewModel.onEvent(UiEvent.PickClass(it)) },
                        onApiKeyChange = { viewModel.onEvent(UiEvent.SetApiKey(it)) },
                        onToggleEye = { viewModel.onEvent(UiEvent.ToggleEye) },
                        onThemeChange = { viewModel.onEvent(UiEvent.SetTheme(it)) },
                        onOpenClassMenu = { viewModel.onEvent(UiEvent.OpenDropdown(DropdownKind.CLASS)) },
                        onDismissClassMenu = { viewModel.onEvent(UiEvent.CloseDropdown) }, // P1: selection par menu close, toggle nahi
                        classMenuOpen = uiState.dropdown == DropdownKind.CLASS,
                        connectionTest = uiState.connectionTest,
                        onTestConnection = { viewModel.onEvent(UiEvent.TestConnection(uiState.apiKey)) },
                        // Batch 5A: live usage + configured limits. `current` is
                        // read at sheet-open time, so a Remote-Config refresh
                        // between opens is reflected on the next open without
                        // any recomposition plumbing.
                        dailyUsage = uiState.dailyUsage,
                        generationLimit = viewModel.remoteConfig.current.payload.quota.generationRpdLimit,
                        embeddingLimit = viewModel.remoteConfig.current.payload.quota.embeddingRpdLimit,
                        activeGeminiModel = uiState.activeGeminiModel,
                        geminiChain = listOfNotNull(
                            viewModel.remoteConfig.current.providerConfigs()[com.penguiniq.ai.net.DEFAULT_PROVIDER_ID]?.generationModelId,
                        ) + (viewModel.remoteConfig.current.providerConfigs()[com.penguiniq.ai.net.DEFAULT_PROVIDER_ID]?.fallbackModels ?: emptyList()),
                        perModelLimits = viewModel.remoteConfig.current.payload.quota.perModelRpdLimits,
                    )
                }

                // Picker is owned exclusively by RootShell (F10) — screens no
                // longer render their own duplicate sheet.
                uiState.picker?.let { kind ->
                    PickerSheet(
                        kind = kind,
                        query = uiState.pickerQuery,
                        tool = uiState.tool,
                        subject = uiState.subject,
                        chapter = uiState.chapter,
                        onDismiss = { viewModel.onEvent(UiEvent.ScrimTap) },
                        onQueryChange = { viewModel.onEvent(UiEvent.SetPickerQuery(it)) },
                        onPickSubject = { viewModel.onEvent(UiEvent.PickSubject(it)) },
                        onPickChapter = { viewModel.onEvent(UiEvent.PickChapter(it)) },
                        onClearSearch = { viewModel.onEvent(UiEvent.ClearSearch) },
                    )
                }

                // Batch 4B (#17): citation detail sheet, shown when the user
                // taps a citation chip below an AI answer. Dismissed by scrim
                // tap, back gesture, or the sheet's own drag-to-close.
                uiState.openCitation?.let { citation ->
                    com.penguiniq.ai.ui.components.CitationDetailSheet(
                        citation = citation,
                        onDismiss = { viewModel.onEvent(UiEvent.CloseCitation) },
                    )
                }

                // Phase 10: delete confirmation dialog (History swipe first
                // opens this; the row snaps back meanwhile). M3 AlertDialog
                // renders in its own window like the sheets above.
                if (uiState.pendingDelete != null) {
                    com.penguiniq.ai.ui.components.DeleteSessionDialog(
                        onCancel = { viewModel.onEvent(UiEvent.CancelDelete) },
                        onConfirm = { viewModel.onEvent(UiEvent.ConfirmDelete) },
                    )
                }

                // E key gate: after setup completes, ask before running the
                // generation the student originally attempted. Never automatic.
                if (uiState.showContinueDialog) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { viewModel.onEvent(UiEvent.DeclineAfterSetup) },
                        title = {
                            androidx.compose.material3.Text(
                                text = androidx.compose.ui.res.stringResource(
                                    com.penguiniq.ai.R.string.pg_welcome_continue_earlier_title,
                                ),
                            )
                        },
                        text = {
                            androidx.compose.material3.Text(
                                text = androidx.compose.ui.res.stringResource(
                                    com.penguiniq.ai.R.string.pg_welcome_continue_earlier_body,
                                ),
                            )
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(
                                onClick = { viewModel.onEvent(UiEvent.ContinueAfterSetup) },
                            ) {
                                androidx.compose.material3.Text(
                                    text = androidx.compose.ui.res.stringResource(
                                        com.penguiniq.ai.R.string.pg_welcome_continue_send,
                                    ),
                                )
                            }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(
                                onClick = { viewModel.onEvent(UiEvent.DeclineAfterSetup) },
                            ) {
                                androidx.compose.material3.Text(
                                    text = androidx.compose.ui.res.stringResource(
                                        com.penguiniq.ai.R.string.pg_welcome_continue_later,
                                    ),
                                )
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = com.penguiniq.ai.ui.theme.SurfaceShape,
                    )
                }

                // Update announcement: after splash. The confirm button opens
                // the download page (official website) in the browser; either
                // button snoozes this version's reminder for 7 days.
                uiState.updateAnnouncement?.takeIf { !uiState.splashVisible }?.let { announcement ->
                    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val linkFailedText = androidx.compose.ui.res.stringResource(
                        com.penguiniq.ai.R.string.pg_link_open_failed,
                    )
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { viewModel.onEvent(UiEvent.DismissUpdateAnnouncement) },
                        title = {
                            androidx.compose.material3.Text(text = announcement.title)
                        },
                        text = {
                            androidx.compose.material3.Text(text = announcement.body)
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(
                                onClick = {
                                    viewModel.onEvent(UiEvent.OpenUpdateAnnouncement)
                                    val opened = runCatching { uriHandler.openUri(announcement.url) }.isSuccess
                                    if (!opened) {
                                        android.widget.Toast.makeText(
                                            context,
                                            linkFailedText,
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                            ) {
                                androidx.compose.material3.Text(
                                    text = androidx.compose.ui.res.stringResource(
                                        com.penguiniq.ai.R.string.pg_update_download,
                                    ),
                                )
                            }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(
                                onClick = { viewModel.onEvent(UiEvent.DismissUpdateAnnouncement) },
                            ) {
                                androidx.compose.material3.Text(
                                    text = androidx.compose.ui.res.stringResource(
                                        com.penguiniq.ai.R.string.pg_update_later,
                                    ),
                                )
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = com.penguiniq.ai.ui.theme.SurfaceShape,
                    )
                }

                // z 70 — toast host
                PenguinToastHost(
                    toast = uiState.toast,
                    onUndo = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.onEvent(UiEvent.ToastUndo)
                    },
                    onDismiss = { viewModel.onEvent(UiEvent.DismissToast) },
                )
            }
        }
    }

    // Full-bleed responsive shell: screens, drawer (+ its scrim), sheets,
    // toast and popups all span the real window — no centered column, so no
    // side bars in any orientation. (A column was tried twice — fixed 400 dp,
    // then proportional — but the drawer's scrim is drawn *inside* the drawer,
    // so any margin outside it stays undimmed and reads as white bars, exactly
    // as the tablet screenshots showed.) Every screen already lays out with
    // fillMaxSize + weight/fraction rules, so each one naturally uses whatever
    // width/height rotation or multi-window gives it.
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        drawerAndOverlays()
    }
}
