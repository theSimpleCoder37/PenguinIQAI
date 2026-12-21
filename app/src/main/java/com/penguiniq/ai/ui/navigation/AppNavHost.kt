package com.penguiniq.ai.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.ui.screens.AboutScreen
import com.penguiniq.ai.ui.screens.HelpScreen
import com.penguiniq.ai.ui.screens.ChatScreen
import com.penguiniq.ai.ui.screens.ExerciseScreen
import com.penguiniq.ai.ui.screens.HistoryScreen
import com.penguiniq.ai.ui.screens.HomeScreen
import com.penguiniq.ai.ui.screens.SplashScreen

/*
 * AppNavHost — routes + 200 ms fades (frontend.md §1, §15; roadmap 4.1–4.2).
 *
 * Routes (frontend.md §1 table):
 *   splash          → brand splash (start destination, 2.4 s hold in Phase 8)
 *   home            → gate / tool entry
 *   chat/{tool}     → Answer Maker (`answer`) & Learner Buddy (`buddy`)
 *   exercise        → Exercise Maker
 *   history/{tool}  → session list for one tool
 *
 * Overlays (drawer, sheets, dropdown, toast) are state booleans in AppUiState,
 * NOT routes — see RootShell for the z-order stack.
 */
object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val CHAT = "chat/{tool}"
    const val EXERCISE = "exercise"
    const val HISTORY = "history/{tool}"
    const val HELP = "help"
    const val ABOUT = "about"

    fun chat(tool: Tool) = "chat/${tool.id}"
    fun history(tool: Tool) = "history/${tool.id}"
}

/** 200 ms ease fade used for every route transition (frontend.md §9: "Screen change 200 ms ease"). */
internal const val FADE_MS = 200

/** 15.1: splash crossfade exception — 250 ms (§9 "Splash exit ... 250 ms ease"; exempt from the 300 ms cap). */
internal const val SPLASH_FADE_MS = 250

@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: com.penguiniq.ai.ui.state.AppUiState = com.penguiniq.ai.ui.state.AppUiState(),
    onEvent: (com.penguiniq.ai.ui.state.UiEvent) -> Unit = {},
) {
    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        modifier = modifier,
        enterTransition = { fadeIn(tween(FADE_MS)) },
        exitTransition = { fadeOut(tween(FADE_MS)) },
        popEnterTransition = { fadeIn(tween(FADE_MS)) },
        popExitTransition = { fadeOut(tween(FADE_MS)) },
    ) {
        composable(
            Routes.SPLASH,
            // 15.1: splash ka apna 250 ms crossfade (generic 200 ms nahi) — exit splash ka fade,
            // popEnter home ka fade-in. Enter/popExit default 200 par hi theek (sirf crossfade pair spec hai).
            exitTransition = { fadeOut(tween(SPLASH_FADE_MS)) },
            popEnterTransition = { fadeIn(tween(SPLASH_FADE_MS)) },
        ) {
            SplashScreen(
                full = uiState.splashFull,
                onSplashDone = {
                    // §7 action 1 completion — unblocks OpenSettings in the reducer.
                    // (Was missing: splashVisible stayed true forever, so the guard
                    // silently swallowed every OpenSettings after splash.)
                    onEvent(com.penguiniq.ai.ui.state.UiEvent.SplashFinished)
                    navController.navigate(Routes.HOME) {
                        // splash never stays in the stack (spec: crossfade to home)
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                showWelcome = !uiState.isSetup && !uiState.setupSkipped,
                onOpenDrawer = { onEvent(com.penguiniq.ai.ui.state.UiEvent.OpenDrawer) },
                onOpenSettings = { onEvent(com.penguiniq.ai.ui.state.UiEvent.OpenSettings) },
                onSkip = { onEvent(com.penguiniq.ai.ui.state.UiEvent.SkipSetup) },
                onPickTool = { tool ->
                    onEvent(com.penguiniq.ai.ui.state.UiEvent.PickTool(tool))
                    // pick-tool stack move (§7 action 6): from home → push
                    when (tool) {
                        Tool.EXERCISE -> navController.navigate(Routes.EXERCISE)
                        else -> navController.navigate(Routes.chat(tool))
                    }
                },
            )
        }
        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.HELP) {
            HelpScreen(onBack = { navController.popBackStack() })
        }
        composable(
            Routes.CHAT,
            arguments = listOf(navArgument("tool") { type = NavType.StringType }),
        ) { entry ->
            val tool = Tool.fromId(entry.arguments?.getString("tool") ?: Tool.ANSWER.id) ?: Tool.ANSWER
            ChatScreen(
                tool = tool,
                subject = uiState.subject,
                chapter = uiState.chapter,
                session = uiState.activeSession(tool),
                streaming = uiState.streaming,
                draft = uiState.draft,
                attached = uiState.attached,
                buddyMode = uiState.buddyMode,
                activePhase = uiState.activePhase, // Batch 5A B3
                firstAnswerCardSeen = uiState.firstAnswerCardSeen, // F: one-time card
                onDismissFirstAnswerCard = { onEvent(com.penguiniq.ai.ui.state.UiEvent.DismissFirstAnswerCard) },
                coachBuddySeen = uiState.coachBuddySeen, // H: one-time chip coach
                onDismissCoachBuddy = { onEvent(com.penguiniq.ai.ui.state.UiEvent.DismissCoachBuddy) },
                coachFilterSeen = uiState.coachFilterSeen, // H: one-time filter coach
                onDismissCoachFilter = { onEvent(com.penguiniq.ai.ui.state.UiEvent.DismissCoachFilter) },
                onOpenHistory = { navController.navigate(Routes.history(tool)) },
                onBack = { navController.popBackStack() },
                onOpenPicker = { onEvent(com.penguiniq.ai.ui.state.UiEvent.OpenPicker(it)) },
                onDraftChange = { onEvent(com.penguiniq.ai.ui.state.UiEvent.SetDraft(it)) },
                onAttach = { onEvent(com.penguiniq.ai.ui.state.UiEvent.Attach(it)) },
                onAttachFailed = { onEvent(com.penguiniq.ai.ui.state.UiEvent.AttachFailed) }, // 16.1 toast feedback
                onRemoveAttach = { onEvent(com.penguiniq.ai.ui.state.UiEvent.RemoveAttach) },
                onSend = { onEvent(com.penguiniq.ai.ui.state.UiEvent.Send) },
                onStop = { onEvent(com.penguiniq.ai.ui.state.UiEvent.StopGeneration) },
                onRegenerate = { onEvent(com.penguiniq.ai.ui.state.UiEvent.Regenerate) },
                onCitationClick = { citation -> onEvent(com.penguiniq.ai.ui.state.UiEvent.OpenCitation(citation)) }, // Batch 4B (#17)
                onNewChat = { onEvent(com.penguiniq.ai.ui.state.UiEvent.NewChat) },
                onRetry = { onEvent(com.penguiniq.ai.ui.state.UiEvent.RetryMessage) },
                onCopied = { onEvent(com.penguiniq.ai.ui.state.UiEvent.Copied) },
                onSetMode = { onEvent(com.penguiniq.ai.ui.state.UiEvent.SetMode(it)) },
                onOpenSettings = { onEvent(com.penguiniq.ai.ui.state.UiEvent.OpenSettings) }, // H2
                dropdown = uiState.dropdown,
                onToggleDropdown = { onEvent(com.penguiniq.ai.ui.state.UiEvent.OpenDropdown(com.penguiniq.ai.ui.state.DropdownKind.TOOL)) },
                onDismissDropdown = { onEvent(com.penguiniq.ai.ui.state.UiEvent.CloseDropdown) }, // dismiss = close, toggle NAHI
                onPickTool = { newTool ->
                    // 14.4: same-screen switch = replaceTop (§7 action 6) — stack depth preserved
                    onEvent(com.penguiniq.ai.ui.state.UiEvent.PickTool(newTool))
                    when (newTool) {
                        Tool.EXERCISE -> navController.navigate(Routes.EXERCISE) {
                            popUpTo(Routes.CHAT) { inclusive = true }
                        }
                        else -> navController.navigate(Routes.chat(newTool)) {
                            popUpTo(Routes.CHAT) { inclusive = true }
                        }
                    }
                },
            )
        }
        composable(Routes.EXERCISE) {
            ExerciseScreen(
                subject = uiState.subject,
                chapter = uiState.chapter,
                exercise = uiState.activeExercise(Tool.EXERCISE, uiState.subject, uiState.chapter), // M3: filter-keyed
                exerciseStatus = uiState.activeExerciseStatus(Tool.EXERCISE, uiState.subject, uiState.chapter),
                exerciseModelId = uiState.activeExerciseModelId(Tool.EXERCISE, uiState.subject, uiState.chapter),
                streaming = uiState.streaming,
                exerciseError = uiState.exerciseError, // Batch 1 (#4): inline error + Retry
                activePhase = uiState.activePhase, // Batch 5A B3
                onBack = { navController.popBackStack() },
                onOpenPicker = { onEvent(com.penguiniq.ai.ui.state.UiEvent.OpenPicker(it)) },
                onGenerate = { onEvent(com.penguiniq.ai.ui.state.UiEvent.Generate) },
                onCopied = { onEvent(com.penguiniq.ai.ui.state.UiEvent.Copied) },
                onOpenSettings = { onEvent(com.penguiniq.ai.ui.state.UiEvent.OpenSettings) }, // H2
                coachExerciseSeen = uiState.coachExerciseSeen, // H: one-time coach mark
                onDismissCoachExercise = { onEvent(com.penguiniq.ai.ui.state.UiEvent.DismissCoachExercise) },
                dropdown = uiState.dropdown,
                onToggleDropdown = { onEvent(com.penguiniq.ai.ui.state.UiEvent.OpenDropdown(com.penguiniq.ai.ui.state.DropdownKind.TOOL)) },
                onDismissDropdown = { onEvent(com.penguiniq.ai.ui.state.UiEvent.CloseDropdown) }, // dismiss = close, toggle NAHI
                onPickTool = { newTool ->
                    // 14.4: exercise se switch = replaceTop. EXERCISE → EXERCISE PickTool hi
                    // sambhalta hai (dropdown band, koi navigation nahi).
                    onEvent(com.penguiniq.ai.ui.state.UiEvent.PickTool(newTool))
                    when (newTool) {
                        Tool.EXERCISE -> { /* already here — dropdown closes via PickTool */ }
                        else -> navController.navigate(Routes.chat(newTool)) {
                            popUpTo(Routes.EXERCISE) { inclusive = true }
                        }
                    }
                },
                onNewChat = { onEvent(com.penguiniq.ai.ui.state.UiEvent.NewChat) },
                onOpenHistory = { navController.navigate(Routes.history(Tool.EXERCISE)) },
            )
        }
        composable(
            Routes.HISTORY,
            arguments = listOf(navArgument("tool") { type = NavType.StringType }),
        ) { entry ->
            val tool = Tool.fromId(entry.arguments?.getString("tool") ?: Tool.ANSWER.id) ?: Tool.ANSWER
            HistoryScreen(
                tool = tool,
                sessions = uiState.sessions[tool] ?: emptyList(),
                onResume = { id ->
                    onEvent(com.penguiniq.ai.ui.state.UiEvent.Resume(tool, id))
                    when (tool) {
                        Tool.EXERCISE -> navController.navigate(Routes.EXERCISE) { launchSingleTop = true }
                        else -> navController.navigate(Routes.chat(tool)) { launchSingleTop = true }
                    }
                },
                onDelete = { session ->
                    onEvent(com.penguiniq.ai.ui.state.UiEvent.RequestDelete(tool, session.id))
                },
                onBack = {
                    // Standard one-step Back: History may have been opened from
                    // the drawer over Chat/Exercise, so jumping straight Home
                    // would skip the screen the student came from.
                    navController.popBackStack()
                },
            )
        }
    }
}
