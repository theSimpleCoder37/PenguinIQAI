package com.penguiniq.ai.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.components.AttachChip
import com.penguiniq.ai.ui.components.AiText
import com.penguiniq.ai.ui.components.FilterRow
import com.penguiniq.ai.ui.components.PenguinTertiaryButton
import com.penguiniq.ai.ui.components.InputBar
import com.penguiniq.ai.ui.components.PenguinIcons
import com.penguiniq.ai.ui.components.PenguinMenuPopup
import com.penguiniq.ai.ui.components.PenguinMenuItem
import com.penguiniq.ai.ui.components.PenguinTopBar
import com.penguiniq.ai.ui.components.SegmentedPill
import com.penguiniq.ai.ui.components.SessionRow
import com.penguiniq.ai.ui.components.TopBarCenter
import com.penguiniq.ai.ui.components.UserBubble
import com.penguiniq.ai.ui.components.WaitingWords
import com.penguiniq.ai.ui.theme.CaveatTitle
import com.penguiniq.ai.ui.theme.ChatEmptyMaxWidth
import com.penguiniq.ai.ui.theme.GateTextMaxWidth
import com.penguiniq.ai.ui.theme.R_XL
import com.penguiniq.ai.ui.theme.E1
import kotlinx.coroutines.delay
import com.penguiniq.ai.ui.theme.S4
import com.penguiniq.ai.ui.theme.S5
import kotlinx.coroutines.delay

/*
 * Placeholder screens — Phase 4 scaffolding only.
 *
 * Each screen is a minimal, token-correct shell so routes can be navigated and
 * verified. Real screens arrive in Phases 8 (Splash), 9 (Home), 11 (Chat),
 * 12 (Exercise), 13 (History). Edge-to-edge is handled here with
 * systemBarsPadding + imePadding per roadmap task 4.5.
 */

@Composable
private fun PlaceholderScaffold(title: String, subtitle: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = S5, vertical = S4),
            verticalArrangement = Arrangement.spacedBy(S4),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            content()
        }
    }
}

@Composable
fun SplashScreen(onSplashDone: () -> Unit) {
    /*
     * Splash (frontend.md §3.1; roadmap 8.2–8.5) — Lottie mascot + Caveat tagline.
     * Timing: 2400 ms hold → onSplashDone triggers the 250 ms crossfade handled
     * by AppNavHost's route transitions. Taps are ignored (no click handlers).
     * The animation runs 90 frames @ 60 fps (1.5 s) and loops until the hold ends.
     */
    val lottieComposition by rememberLottieComposition(
        LottieCompositionSpec.Asset("splash_penguin.json"),
    )
    val progress by animateLottieCompositionAsState(
        composition = lottieComposition,
        iterations = LottieConstants.IterateForever,
        speed = 1f,
    )

    // Entry: alpha 0→1 + scale .92→1, 500 ms ease-out (spec §3.1 entry).
    val entered by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "splash-entry",
    )

    LaunchedEffect(Unit) {
        delay(2400)
        onSplashDone()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .graphicsLayer {
                alpha = entered
                val s = 0.92f + 0.08f * entered
                scaleX = s
                scaleY = s
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LottieAnimation(
                composition = lottieComposition,
                progress = { progress },
                modifier = Modifier
                    .size(160.dp)
                    // 16.3: role=img + label (§14 "role=img + label on mascot").
                    .semantics {
                        role = Role.Image
                        contentDescription = "PenguinIQ AI mascot"
                    },
            )
            Spacer(Modifier.height(S4))
            Text(
                text = "curious minds, clear answers",
                style = CaveatTitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Home gate (frontend.md §3.2; roadmap 9.1–9.4).
 * TopBar (Menu, center pill-or-spacer, Settings) + centered gate text.
 * - Not set up: pill absent; gate + inline [Settings] link → Settings sheet.
 * - Set up: pill "Select" → tool dropdown; gate "Select a tool from above".
 * Reactive unlock is free: everything reads uiState, so isSetup flipping inside
 * the open Settings sheet recomposes home behind it instantly (spec §3.2).
 */
@Composable
fun HomeScreen(
    isSetup: Boolean,
    dropdown: com.penguiniq.ai.ui.state.DropdownKind?,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleDropdown: () -> Unit,
    onPickTool: (Tool) -> Unit,
    onDismissDropdown: () -> Unit,
) {
    val isInDropdown = dropdown == com.penguiniq.ai.ui.state.DropdownKind.TOOL

    Column(Modifier.fillMaxSize()) {
        PenguinTopBar(
            onMenuClick = onOpenDrawer,
            center = if (isSetup) TopBarCenter.TOOL_PILL else TopBarCenter.NONE,
            tool = null,
            title = if (isSetup) "Select" else "",
            onToolPillClick = if (isSetup) onToggleDropdown else ({}),
            onSettingsClick = onOpenSettings,
        )
        if (isInDropdown) {
            // Window-level Popup: centered 4 dp below the top bar (the pill is
            // centered there). Wrapping in a Box gives the Popup its anchor bounds.
            Box {
                PenguinMenuPopup(
                    items = Tool.entries.map { t ->
                        PenguinMenuItem(toolLabel(t.id)) { onPickTool(t) }
                    },
                    onDismiss = onDismissDropdown,
                    alignment = Alignment.TopCenter,
                )
            }
        }
        // Gate text — t-body-medium muted, max-width 260, centered (Box padding 24)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isSetup) "Select a tool from above"
                           else "Please select your class and add your Gemini API key",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = GateTextMaxWidth),
                )
                if (!isSetup) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "[Settings]",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

/**
 * Chat screen (frontend.md §3.3; roadmap 11.1–11.12) — Answer Maker + Learner Buddy.
 * Layout: TopBar + FilterRow + (buddy) ModeToggle + chat-scroll + InputBar (+ AttachChip).
 */
@Composable
fun ChatScreen(
    tool: Tool,
    subject: String?,
    chapter: String?,
    session: com.penguiniq.ai.data.Session?,
    streaming: Boolean,
    draft: String,
    attached: com.penguiniq.ai.data.AttachImage?,
    buddyMode: com.penguiniq.ai.data.BuddyMode,
    onOpenHistory: () -> Unit,
    onBack: () -> Unit,
    onOpenPicker: (com.penguiniq.ai.ui.state.PickerKind) -> Unit,
    onDraftChange: (String) -> Unit,
    onAttach: (com.penguiniq.ai.data.AttachImage) -> Unit,
    onAttachFailed: () -> Unit, // 16.1: copy fail par toast feedback (§13 — addition)
    onRemoveAttach: () -> Unit,
    onSend: () -> Unit,
    onNewChat: () -> Unit,
    onSetMode: (com.penguiniq.ai.data.BuddyMode) -> Unit,
    onOpenSettings: () -> Unit, // H2: Settings icon tha par callback wired hi nahi tha
    dropdown: com.penguiniq.ai.ui.state.DropdownKind?, // 14.4: tool pill dropdown
    onToggleDropdown: () -> Unit,
    onDismissDropdown: () -> Unit, // P1: dismiss = explicit close (toggle re-open bug)
    onPickTool: (Tool) -> Unit,
) {
    val isBuddy = tool == Tool.BUDDY
    val sendEnabled = subject != null && !streaming && (draft.isNotBlank() || attached != null)
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    // F9: real image picker (11.12). Image-only; URI is copied to app-internal
    // storage so the session stores a durable file path, never a content:// grant.
    val context = LocalContext.current
    val pickMedia = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val copied = copyImageToInternal(context, uri)
            if (copied != null) onAttach(copied)
            else onAttachFailed() // 16.1: defensive copy fail hua — spec ke toast pattern se feedback (§13 addition)
        }
    }
    // §7 action 18: new-chat disabled when screen is blank
    val screenBlank = remember(session, streaming, draft, attached) {
        (session?.messages?.isEmpty() ?: true) && !streaming && draft.isEmpty() && attached == null
    }

    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        PenguinTopBar(
            onMenuClick = onBack,
            leftIcon = PenguinIcons.Back,
            leftContentDescription = "Back",
            center = TopBarCenter.TOOL_PILL,
            tool = tool,
            onToolPillClick = onToggleDropdown, // 14.4: pill se tool dropdown
            showNewChat = true,
            newChatEnabled = !screenBlank, // 14.1: blank screen par icon disabled (dead screenBlank ab used)
            onNewChatClick = {
                focusManager.clearFocus() // 14.1: New Chat IME hide karta hai — UI concern, VM nahi
                onNewChat()
            },
            onSettingsClick = onOpenSettings, // H2
        )
        if (dropdown == com.penguiniq.ai.ui.state.DropdownKind.TOOL) {
            // 14.4: tool dropdown pill ke neeche (HomeScreen jaisa pattern, popup reuse)
            Box {
                PenguinMenuPopup(
                    items = Tool.entries.map { t -> PenguinMenuItem(toolLabel(t.id)) { onPickTool(t) } },
                    onDismiss = onDismissDropdown, // P1: close, toggle nahi
                    alignment = Alignment.TopCenter,
                )
            }
        }
        FilterRow(
            subject = subject,
            chapter = chapter,
            onOpenSubjectPicker = { onOpenPicker(com.penguiniq.ai.ui.state.PickerKind.SUBJECT) },
            onOpenChapterPicker = { onOpenPicker(com.penguiniq.ai.ui.state.PickerKind.CHAPTER) },
        )
        if (isBuddy) {
            // §7 action 14 — mode toggle changes future replies only
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                SegmentedPill(
                    options = listOf("Simple English", "Hinglish"),
                    selectedIndex = if (buddyMode == com.penguiniq.ai.data.BuddyMode.HINGLISH) 1 else 0,
                    onSelect = { onSetMode(if (it == 1) com.penguiniq.ai.data.BuddyMode.HINGLISH else com.penguiniq.ai.data.BuddyMode.SIMPLE) },
                    modifier = Modifier.widthIn(max = 280.dp),
                )
            }
        }

        // chat-scroll — LazyColumn pinned to bottom while streaming
        val listState = rememberLazyListState()
        val messages = session?.messages ?: emptyList()
        LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }
        if (messages.isEmpty()) {
            // §3.3 empty-state copy (4 variants, exact)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = when {
                        subject == null && !isBuddy -> "Pick a subject above, then ask your question."
                        subject == null -> "Pick a subject above — then ask me anything!"
                        !isBuddy -> "Ask a question from your syllabus to begin."
                        else -> "I'm your Learner Buddy — ask me anything!"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = ChatEmptyMaxWidth)
                        .padding(horizontal = 16.dp),
                )
            }
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(messages.size) { i ->
                    val m = messages[i]
                    when (m.role) {
                        com.penguiniq.ai.data.MessageRole.USER -> UserBubble(text = m.text, image = m.image)
                        com.penguiniq.ai.data.MessageRole.AI ->
                            if (m.pending && m.words != null) PendingWaitingWords(words = m.words)
                            else AiText(text = m.text)
                    }
                }
            }
        }

        // AttachChip above the bar (margin 0/16/8); close clears
        attached?.let { img ->
            AttachChip(
                image = img,
                onRemove = onRemoveAttach,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 0.dp),
            )
        }
        InputBar(
            draft = draft,
            onDraftChange = onDraftChange,
            sendEnabled = sendEnabled,
            onSend = onSend,
            onAttach = {
                pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
        Spacer(Modifier.height(16.dp)) // fixed-bottom padding-bottom 16 (§3.3)
    }
}

/** Pending AI row: single waiting-word line, rotated 480 ms by LaunchedEffect. */
@Composable
private fun PendingWaitingWords(words: List<String>) {
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(words) {
        while (true) {
            delay(480)
            index = (index + 1) % words.size
        }
    }
    WaitingWords(listOf(words[index % words.size]), modifier = Modifier.padding(vertical = 4.dp))
}

/**
 * Exercise Maker (frontend.md §3.4; roadmap 12.1–12.5).
 * TopBar + FilterRow (chapter required) + exercise-scroll + full-width CTA.
 * Staged empty copy (exact): no subject / subject-no-chapter / both-set.
 * Session reuse keyed subject+chapter (reducer does the keying — §7 action 16).
 */
@Composable
fun ExerciseScreen(
    subject: String?,
    chapter: String?,
    exercise: String,
    streaming: Boolean,
    onBack: () -> Unit,
    onOpenPicker: (com.penguiniq.ai.ui.state.PickerKind) -> Unit,
    onGenerate: () -> Unit,
    onOpenSettings: () -> Unit, // H2
    dropdown: com.penguiniq.ai.ui.state.DropdownKind?, // 14.4: tool pill dropdown
    onToggleDropdown: () -> Unit,
    onDismissDropdown: () -> Unit, // P1: dismiss = explicit close (toggle re-open bug)
    onPickTool: (Tool) -> Unit,
) {
    // M5: navigationBarsPadding — CTA 3-button nav ke upar bhi dikhe. statusBarsPadding
    // NAHI (TopBar andar hi lagata hai — double-apply hota); imePadding nahi (koi input nahi).
    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        PenguinTopBar(
            onMenuClick = onBack,
            leftIcon = PenguinIcons.Back,
            leftContentDescription = "Back",
            center = TopBarCenter.TOOL_PILL,
            tool = Tool.EXERCISE,
            onToolPillClick = onToggleDropdown, // 14.4
            onSettingsClick = onOpenSettings, // H2
        )
        if (dropdown == com.penguiniq.ai.ui.state.DropdownKind.TOOL) {
            // 14.4: tool dropdown pill ke neeche (HomeScreen jaisa pattern, popup reuse)
            Box {
                PenguinMenuPopup(
                    items = Tool.entries.map { t -> PenguinMenuItem(toolLabel(t.id)) { onPickTool(t) } },
                    onDismiss = onDismissDropdown, // P1: close, toggle nahi
                    alignment = Alignment.TopCenter,
                )
            }
        }
        // R4: FilterRow was accidentally deleted with the duplicate-PickerSheet
        // cleanup (F10) — without it subject/chapter are unpickable here and the
        // Generate CTA stays permanently disabled.
        FilterRow(
            subject = subject,
            chapter = chapter,
            onOpenSubjectPicker = { onOpenPicker(com.penguiniq.ai.ui.state.PickerKind.SUBJECT) },
            onOpenChapterPicker = { onOpenPicker(com.penguiniq.ai.ui.state.PickerKind.CHAPTER) },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
        ) {
            when {
                streaming -> PendingWaitingWords(
                    words = com.penguiniq.ai.data.MockAi.waitWordsFor(Tool.EXERCISE, hasImage = false),
                )
                exercise.isNotEmpty() -> AiText(text = exercise)
                subject == null -> StagedEmptyCopy(
                    text = "Select a subject and chapter, then tap Generate Exercise.",
                )
                chapter == null -> StagedEmptyCopy(
                    text = "Now pick a chapter above — then tap Generate Exercise.",
                )
                else -> StagedEmptyCopy(
                    text = "Tap Generate Exercise to build a practice set.",
                )
            }
        }

        // exercise-cta (padding 0/16/16): tertiary h52; disabled unless subject && chapter && !streaming
        PenguinTertiaryButton(
            text = "Generate Exercise",
            onClick = onGenerate,
            enabled = subject != null && chapter != null && !streaming,
            busy = streaming,
            modifier = Modifier.padding(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 16.dp),
        )
    }
}

/** F9 helper: copy a picked image Uri into app-internal storage; returns durable file path. */
private fun copyImageToInternal(context: android.content.Context, uri: android.net.Uri): com.penguiniq.ai.data.AttachImage? {
    return try {
        val resolver = context.contentResolver
        val name = queryDisplayName(context, uri) ?: "attached-image"
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = java.io.File(context.filesDir, "attachments/$safe-${System.currentTimeMillis()}")
        file.parentFile?.mkdirs()
        resolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        com.penguiniq.ai.data.AttachImage(name = name, uri = file.absolutePath)
    } catch (e: Exception) {
        null
    }
}

private fun queryDisplayName(context: android.content.Context, uri: android.net.Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }
}

@Composable
private fun StagedEmptyCopy(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * History screen (frontend.md §3.5; roadmap 13.1–13.4). Real sessions from
 * uiState (Room-backed) — the MockAi.seedSessions() placeholder is gone (L3).
 * Card r24 surface-container e1, flat rows newest-first with hairline dividers.
 */
@Composable
fun HistoryScreen(
    tool: Tool,
    sessions: List<com.penguiniq.ai.data.Session>,
    onResume: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ordered = sessions.sortedByDescending { it.ts } // 13.2: newest first
    Column(
        modifier
            .fillMaxSize()
            .navigationBarsPadding() // bottom inset (M5-class bug, yahin bhi zaroori)
    ) {
        PenguinTopBar(
            onMenuClick = onBack,
            leftIcon = PenguinIcons.Back,
            leftContentDescription = "Back",
            center = TopBarCenter.TITLE,
            title = "${toolLabel(tool.id)} (History)", // 13.1 exact format (§3.5)
        )
        if (ordered.isEmpty()) {
            // 13.3: centered "No sessions yet", no card
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No sessions yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = GateTextMaxWidth),
                )
            }
        } else {
            // 13.2: card r24, surface-container, e1; rows flat inside + hairline dividers
            Surface(
                shape = RoundedCornerShape(R_XL),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = E1,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column {
                    ordered.forEachIndexed { i, session ->
                        SessionRow(
                            session = session,
                            onClick = { onResume(session.id) },
                            flat = true, // card ke andar transparent — card khud chrome deta hai
                        )
                        if (i < ordered.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.5.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}
