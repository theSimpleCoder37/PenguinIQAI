package com.penguiniq.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.penguiniq.ai.ui.shell.RootShell
import com.penguiniq.ai.ui.state.AppViewModel
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * F6 FIX: the theme is no longer hard-coded to SYSTEM. MainActivity owns the
 * single AppViewModel instance and reads uiState.themePref — the Settings
 * sheet toggle now switches instantly and persists across relaunches.
 *
 * F5a: enableEdgeToEdge uses transparent bars with theme-aware icon contrast
 * (auto picks dark icons on light theme, light icons on dark theme).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        setContent {
            val viewModel: AppViewModel = viewModel()
            // F-06: STOPPED composables stop collecting; no background
            // recomposition while the app is not visible.
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val dark = when (uiState.themePref) {
                ThemePref.LIGHT -> false
                ThemePref.DARK -> true
                ThemePref.SYSTEM -> isSystemInDarkTheme()
            }

            // Status/nav bar icon contrast follows the RESOLVED theme (F5/F6).
            // UI-13: the full-bleed splash is always dark, even in light theme,
            // so its bar icons must stay light until navigation leaves splash.
            LaunchedEffect(dark, uiState.splashVisible) {
                val darkBars = dark || uiState.splashVisible
                enableEdgeToEdge(
                    statusBarStyle = if (darkBars) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkBars) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
            }

            PenguinIQTheme(themePref = uiState.themePref) {
                RootShell(navController = rememberNavController(), viewModel = viewModel)
            }
        }
    }
}
