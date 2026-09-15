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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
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
 * 4.3, 7.7). Box children paint bottom→top, mirroring the spec z-order:
 *
 *   screens (z 0) < splash < drawer/sheets (z 50) < dropdown (z 60) < toast (z 70)
 *
 * FIXES (F2/F3/F11/F12/F8):
 *  - NO custom scrim Box. M3 ModalNavigationDrawer + ModalBottomSheet render
 *    their own scrim using MaterialTheme.colorScheme.scrim (the design token).
 *    A second hand-rolled scrim caused double-darkening + instant fade and
 *    stuck around after swipe-close (one-way drawer sync).
 *  - Drawer sync is TWO-WAY: uiState → drawerState (programmatic) and
 *    drawerState → uiState (swipe gestures, via snapshotFlow on targetValue).
 *  - Drawer stays composed (M3 handles closed-state hit testing; its closed
 *    gesture layer does not consume taps).
 *  - ScrimTap closes the dropdown too; Back closes the top-most overlay.
 */
@Composable
fun RootShell(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    viewModel: AppViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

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

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // z 0 — screen layer (splash is the start destination)
            AppNavHost(
                navController = navController,
                uiState = uiState,
                onEvent = viewModel::onEvent,
            )

            // z 50 — drawer / sheets. M3 renders its own token-based scrim.
            PenguinDrawer(
                sessionsByTool = uiState.sessions,
                onOpenHistory = { viewModel.onEvent(UiEvent.OpenHistory(it)) },
                onResume = { tool, id -> viewModel.onEvent(UiEvent.Resume(tool, id)) },
                onOpenInfo = { viewModel.onEvent(UiEvent.OpenInfo(it)) },
                onClose = { viewModel.onEvent(UiEvent.CloseDrawer) },
                drawerState = drawerState,
            )

            if (uiState.settingsOpen) {
                SettingsSheet(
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
                    classMenuOpen = uiState.dropdown == DropdownKind.CLASS,
                )
            }

            // Picker is owned exclusively by RootShell (F10) — screens no longer
            // render their own duplicate sheet.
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
                onUndo = { viewModel.onEvent(UiEvent.ToastUndo) },
                onDismiss = { viewModel.onEvent(UiEvent.DismissToast) },
            )
        }
    }
}
