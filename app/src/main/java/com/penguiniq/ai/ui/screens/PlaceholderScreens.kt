package com.penguiniq.ai.ui.screens

import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.penguiniq.ai.R
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.data.fmtDate
import com.penguiniq.ai.ui.components.AttachChip
import com.penguiniq.ai.ui.components.AiText
import com.penguiniq.ai.ui.components.FilterRow
import com.penguiniq.ai.ui.components.InputBar
import com.penguiniq.ai.ui.components.PenguinIcons
import com.penguiniq.ai.ui.components.PenguinPrimaryButton
import com.penguiniq.ai.ui.components.PenguinMenuPopup
import com.penguiniq.ai.ui.components.PenguinMenuItem
import com.penguiniq.ai.ui.components.PenguinTertiaryButton
import com.penguiniq.ai.ui.components.PenguinTopBar
import com.penguiniq.ai.ui.components.SegmentedPill
import com.penguiniq.ai.ui.components.SessionRow
import com.penguiniq.ai.ui.components.TopBarCenter
import com.penguiniq.ai.ui.components.ToolCard
import com.penguiniq.ai.ui.components.UserBubble
import com.penguiniq.ai.ui.components.WaitingWords
import com.penguiniq.ai.ui.theme.CaveatTitle
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.ChatEmptyMaxWidth
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.GateTextMaxWidth
import com.penguiniq.ai.ui.theme.R_XL
import com.penguiniq.ai.ui.theme.S4
import com.penguiniq.ai.ui.theme.S5
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(full: Boolean, onSplashDone: () -> Unit) {
    val context = LocalContext.current

    val entered by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "splash-entry",
    )

    val drawable = remember {
        androidx.vectordrawable.graphics.drawable.AnimatedVectorDrawableCompat.create(context, R.drawable.penguin_animation)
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
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                        setImageDrawable(drawable)
                    }
                },
                modifier = Modifier
                    .size(160.dp)
                    .semantics {
                        role = Role.Image
                        contentDescription = "PenguinIQ AI mascot"
                    },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "curious minds, clear answers",
                style = CaveatTitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    LaunchedEffect(Unit) {
        if (full) {
            drawable?.start()
            delay(2400L)
        } else {
            delay(600L)
        }
        onSplashDone()
        drawable?.stop()
    }
}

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
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (!isSetup) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Please select your class and add your Gemini API key",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = GateTextMaxWidth),
                        )
                        Spacer(Modifier.height(16.dp))
                        PenguinPrimaryButton(
                            text = "Open Settings",
                            onClick = onOpenSettings,
                            modifier = Modifier.widthIn(max = 240.dp),
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Select a tool from above",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(24.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(S3),
                        ) {
                            ToolCard(tool = Tool.ANSWER, onClick = { onPickTool(Tool.ANSWER) })
                            ToolCard(tool = Tool.EXERCISE, onClick = { onPickTool(Tool.EXERCISE) })
                            ToolCard(tool = Tool.BUDDY, onClick = { onPickTool(Tool.BUDDY) })
                        }
                    }
                }
            }
        }
    }
}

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
    onAttachFailed: () -> Unit,
    onRemoveAttach: () -> Unit,
    onSend: () -> Unit,
    onNewChat: () -> Unit,
    onSetMode: (com.penguiniq.ai.data.BuddyMode) -> Unit,
    onOpenSettings: () -> Unit,
    dropdown: com.penguiniq.ai.ui.state.DropdownKind?,
    onToggleDropdown: () -> Unit,
    onDismissDropdown: () -> Unit,
    onPickTool: (Tool) -> Unit,
) {
    val isBuddy = tool == Tool.BUDDY
    val sendEnabled = subject != null && !streaming && (draft.isNotBlank() || attached != null)

    val context = LocalContext.current
    val pickMedia = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val copied = copyImageToInternal(context, uri)
            if (copied != null) onAttach(copied)
            else onAttachFailed()
        }
    }

    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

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
            onToolPillClick = onToggleDropdown,
            showNewChat = true,
            newChatEnabled = !screenBlank,
            onNewChatClick = {
                focusManager.clearFocus()
                onNewChat()
            },
            showHistory = true,
            onHistoryClick = onOpenHistory,
            onSettingsClick = onOpenSettings,
        )
        if (dropdown == com.penguiniq.ai.ui.state.DropdownKind.TOOL) {
            Box {
                PenguinMenuPopup(
                    items = Tool.entries.map { t -> PenguinMenuItem(toolLabel(t.id)) { onPickTool(t) } },
                    onDismiss = onDismissDropdown,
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
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                SegmentedPill(
                    options = listOf("English", "Hinglish"),
                    selectedIndex = if (buddyMode == com.penguiniq.ai.data.BuddyMode.HINGLISH) 1 else 0,
                    onSelect = { onSetMode(if (it == 1) com.penguiniq.ai.data.BuddyMode.HINGLISH else com.penguiniq.ai.data.BuddyMode.SIMPLE) },
                    modifier = Modifier.widthIn(max = 280.dp),
                )
            }
        }

        val listState = rememberLazyListState()
        val messages = session?.messages ?: emptyList()

        // 48 dp threshold for "near bottom" detection (to avoid floating-point edge cases)
        // Hardcoded px value: 48dp ≈ 48px on standard 160dpi baseline
        val nearBottomPx = 48f

        // Check if user is near the bottom of the list (for streaming-follow behavior)
        val atBottom by remember(listState) {
            derivedStateOf {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf true
                last.index == info.totalItemsCount - 1 &&
                    last.offset - last.size <= nearBottomPx
            }
        }

        // A: New message always scrolls (user sent / AI finished / resume)
        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }

        // B: Streaming follows only if user is pinned near bottom
        LaunchedEffect(messages.lastOrNull()?.text?.length) {
            if (messages.isNotEmpty() && atBottom) {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }
        if (messages.isEmpty()) {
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
                pickMedia.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
        Spacer(Modifier.height(16.dp))
    }
}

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

@Composable
fun ExerciseScreen(
    subject: String?,
    chapter: String?,
    exercise: String,
    streaming: Boolean,
    onBack: () -> Unit,
    onOpenPicker: (com.penguiniq.ai.ui.state.PickerKind) -> Unit,
    onGenerate: () -> Unit,
    onOpenSettings: () -> Unit,
    dropdown: com.penguiniq.ai.ui.state.DropdownKind?,
    onToggleDropdown: () -> Unit,
    onDismissDropdown: () -> Unit,
    onPickTool: (Tool) -> Unit,
) {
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
            onToolPillClick = onToggleDropdown,
            onSettingsClick = onOpenSettings,
        )
        if (dropdown == com.penguiniq.ai.ui.state.DropdownKind.TOOL) {
            Box {
                PenguinMenuPopup(
                    items = Tool.entries.map { t -> PenguinMenuItem(toolLabel(t.id)) { onPickTool(t) } },
                    onDismiss = onDismissDropdown,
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

        PenguinTertiaryButton(
            text = "Generate Exercise",
            onClick = onGenerate,
            enabled = subject != null && chapter != null && !streaming,
            busy = streaming,
            modifier = Modifier.padding(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 16.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    tool: Tool,
    sessions: List<com.penguiniq.ai.data.Session>,
    onResume: (String) -> Unit,
    onDelete: (com.penguiniq.ai.data.Session) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<com.penguiniq.ai.data.Session?>(null) }
    val ordered = sessions.sortedByDescending { it.ts }
    Column(
        modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        PenguinTopBar(
            onMenuClick = onBack,
            leftIcon = PenguinIcons.Back,
            leftContentDescription = "Back",
            center = TopBarCenter.TITLE,
            title = "${toolLabel(tool.id)} (History)",
        )
        if (ordered.isEmpty()) {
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
                        val rowModifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(session) {
                                detectTapGestures(
                                    onLongPress = {
                                        pendingDelete = session
                                    }
                                )
                            }
                        SessionRow(
                            session = session,
                            onClick = { onResume(session.id) },
                            modifier = rowModifier,
                            flat = true,
                        )
                        if (i < ordered.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.5.dp,
                            )
                        }
                    }
                    // Delete confirmation dialog (rendered inside Column for proper overlay)
                    pendingDelete?.let { session ->
                        AlertDialog(
                            onDismissRequest = { pendingDelete = null },
                            title = { Text("Delete session?", style = MaterialTheme.typography.titleMedium) },
                            text = {
                                Column {
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(S2))
                                    Text(
                                        text = fmtDate(session.ts),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    onDelete(session)
                                    pendingDelete = null
                                }) {
                                    Text(
                                        text = "Delete",
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingDelete = null }) {
                                    Text("Cancel")
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
