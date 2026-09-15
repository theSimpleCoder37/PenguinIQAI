package com.penguiniq.ai.ui.shell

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.penguiniq.ai.ui.components.InfoSheet
import com.penguiniq.ai.ui.components.PenguinDrawer
import com.penguiniq.ai.ui.components.PenguinToastHost
import com.penguiniq.ai.ui.components.PickerSheet
import com.penguiniq.ai.ui.components.SettingsSheet
import com.penguiniq.ai.ui.navigation.AppNavHost
import com.penguiniq.ai.ui.state.AppViewModel
import com.penguiniq.ai.ui.state.UiEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * RootShell — overlay stacking + wiring (frontend.md §1, §3.6–3.11; roadmap
 * 4.3, 7.7). Box children paint bottom→top, mirroring the spec z-order:
 *
 *   screens (z 0) < splash < scrim (z 45) < drawer/sheets (z 50)
 *                 < dropdown (z 60) < toast (z 70)
 *
 * Scrim tap closes the drawer AND all sheets (§7 action 2). Dropdown owns its
 * dismissal (does not use the scrim). Toast auto-dismisses after 3000 ms.
 */
@Composable
fun RootShell(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    viewModel: AppViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    // Keep M3 drawer state and reducer state in sync.
    LaunchedEffect(uiState.drawerOpen) {
        if (uiState.drawerOpen && drawerState.currentValue != DrawerValue.Open) {
            drawerState.open()
        } else if (!uiState.drawerOpen && drawerState.currentValue == DrawerValue.Open) {
            drawerState.close()
        }
        // Hold composition until the close animation finishes, then unmount.
        if (!uiState.drawerOpen) {
            kotlinx.coroutines.delay(300)
        }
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

            // z 45 — scrim: visible whenever drawer or any sheet is open.
            // Tap closes drawer AND all sheets (§7 action 2).
            val overlayOpen = uiState.drawerOpen || uiState.settingsOpen ||
                uiState.infoSheet != null || uiState.picker != null
            if (overlayOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable { viewModel.onEvent(UiEvent.ScrimTap) },
                )
            }

            // z 50 — drawer / sheets.
            // FIX: ModalNavigationDrawer installs a full-size touch-consuming
            // Box (anchoredDraggable) + Canvas scrim even when closed, so it must
            // only be composed while open — otherwise every screen tap dies here.
            if (uiState.drawerOpen || drawerState.currentValue == DrawerValue.Open || drawerState.isAnimationRunning) {
                PenguinDrawer(
                    sessionsByTool = uiState.sessions,
                    onOpenHistory = { viewModel.onEvent(UiEvent.OpenHistory(it)) },
                    onResume = { tool, id -> viewModel.onEvent(UiEvent.Resume(tool, id)) },
                    onOpenInfo = { viewModel.onEvent(UiEvent.OpenInfo(it)) },
                    onClose = { viewModel.onEvent(UiEvent.CloseDrawer) },
                    drawerState = drawerState,
                )
            }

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
                    onOpenClassMenu = { viewModel.onEvent(UiEvent.OpenDropdown(com.penguiniq.ai.ui.state.DropdownKind.CLASS)) },
                    classMenuOpen = uiState.dropdown == com.penguiniq.ai.ui.state.DropdownKind.CLASS,
                )
            }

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
