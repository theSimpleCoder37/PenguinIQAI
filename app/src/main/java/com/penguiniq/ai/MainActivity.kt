package com.penguiniq.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.penguiniq.ai.ui.shell.RootShell
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * Phase 4 runtime: RootShell hosts AppNavHost (splash start destination) with
 * edge-to-edge enabled; screens handle systemBars/ime insets themselves
 * (roadmap 4.5). Persisted ThemePref arrives with DataStore in Phase 5.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PenguinIQTheme(themePref = ThemePref.SYSTEM) {
                RootShell(navController = rememberNavController())
            }
        }
    }
}
