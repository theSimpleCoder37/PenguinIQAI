package com.penguiniq.ai.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.penguiniq.ai.ui.components.InfoSheet
import com.penguiniq.ai.ui.components.PenguinDrawer
import com.penguiniq.ai.ui.components.PenguinToastHost
import com.penguiniq.ai.ui.components.PickerSheet
import com.penguiniq.ai.ui.components.SettingsSheet
import com.penguiniq.ai.ui.navigation.AppNavHost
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
    val uiState by viewModel.uiState.collectAsState()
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
        uiState.infoSheet != null || uiState.picker != null || uiState.dropdown != null
    BackHandler(enabled = anyOverlayOpen) {
        viewModel.onEvent(UiEvent.ScrimTap)
    }

    // Toast auto-dismiss 3000 ms (§3.11).
    LaunchedEffect(uiState.toast) {
        if (uiState.toast != null) {
            delay(3000)
            viewModel.onEvent(UiEvent.DismissToast)
        }
    }

    // 16.5: tablet (width >= 840 dp) par content ko 400 dp column mein CENTER karte hain —
    // frontend.md §11 option (a) "center the 360–420 dp content column" (Phase 11: 400 chosen). Ye ek deliberate
    // ADDITION hai (web source mein no breakpoints). Rail variant nahi chuna — ModalNavigationDrawer
    // restructure R1 regression history ke saath risky hai. Components unscaled rehte hain.
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isExpanded = configuration.screenWidthDp >= com.penguiniq.ai.ui.theme.ExpandedWidthDp

    // Local composable lambda — phone aur tablet dono paths se render hota hai.
    val drawerAndOverlays: @Composable () -> Unit = {
        PenguinDrawer(
            sessionsByTool = uiState.sessions,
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
            onOpenInfo = { viewModel.onEvent(UiEvent.OpenInfo(it)) },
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

                uiState.infoSheet?.let { kind ->
                    InfoSheet(kind = kind, onDismiss = { viewModel.onEvent(UiEvent.ScrimTap) })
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

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        if (isExpanded) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier
                        .widthIn(max = com.penguiniq.ai.ui.theme.ContentColumnDp.dp)
                        .fillMaxSize(),
                ) {
                    drawerAndOverlays()
                }
            }
        } else {
            drawerAndOverlays()
        }
    }
}
