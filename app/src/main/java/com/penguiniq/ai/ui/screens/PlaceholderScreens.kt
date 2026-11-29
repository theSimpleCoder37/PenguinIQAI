package com.penguiniq.ai.ui.screens

import android.provider.Settings
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.penguiniq.ai.R
import com.penguiniq.ai.data.ImageStore
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.components.AttachChip
import com.penguiniq.ai.ui.components.AiError
import com.penguiniq.ai.ui.components.AiMessageMetaRow
import com.penguiniq.ai.ui.components.AiText
import com.penguiniq.ai.ui.components.EmptyState
import com.penguiniq.ai.ui.components.FilterRow
import com.penguiniq.ai.ui.components.FullscreenImageViewer
import com.penguiniq.ai.ui.components.InputBar
import com.penguiniq.ai.ui.components.PenguinIcons
import com.penguiniq.ai.ui.components.PenguinPrimaryButton
import com.penguiniq.ai.ui.components.PenguinMenuPopup
import com.penguiniq.ai.ui.components.PenguinMenuItem
import com.penguiniq.ai.ui.components.PenguinOutlineButton
import com.penguiniq.ai.ui.components.PenguinTertiaryButton
import com.penguiniq.ai.ui.components.PenguinTopBar
import com.penguiniq.ai.ui.components.SegmentedPill
import com.penguiniq.ai.ui.components.SessionRow
import com.penguiniq.ai.ui.components.TopBarCenter
import com.penguiniq.ai.ui.components.ToolCard
import com.penguiniq.ai.ui.components.UserBubble
import com.penguiniq.ai.ui.components.WaitingWords
import com.penguiniq.ai.ui.theme.CaveatTitle
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.GateTextMaxWidth
import com.penguiniq.ai.ui.theme.LocalPenguinColors
import com.penguiniq.ai.ui.theme.R_XL
import com.penguiniq.ai.ui.theme.ReaderMaxWidthDp
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(full: Boolean, onSplashDone: () -> Unit) {
    val context = LocalContext.current

    // Respect the system "Remove animations" / animator scale setting.
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
    // Start visible when animations are disabled, so there is no blank first frame.
    var shown by remember { mutableStateOf(reduceMotion) }
    val entered by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else 450,
            easing = FastOutSlowInEasing,
        ),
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
            if (reduceMotion || drawable == null) {
                Image(
                    painter = painterResource(R.drawable.penguin_nobg),
                    contentDescription = null, // decorative: tagline is the message
                    modifier = Modifier.size(160.dp),
                )
            } else {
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
                        .clearAndSetSemantics {},
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "curious minds, clear answers",
                style = CaveatTitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    LaunchedEffect(Unit) {
        shown = true
        if (full) {
            if (!reduceMotion) drawable?.start()
            delay(1_800L)
        } else {
            delay(550L)
        }
        onSplashDone()
        drawable?.stop()
    }
}

@Composable
fun HomeScreen(
    isSetup: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickTool: (Tool) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        // Home is a destination chooser, not a filter screen: no selectable
        // tool pill in the centre. That duplicate entry point was the main
        // source of the "what do I tap first?" confusion.
        PenguinTopBar(
            onMenuClick = onOpenDrawer,
            center = TopBarCenter.NONE,
            title = "",
            onSettingsClick = onOpenSettings,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!isSetup) {
                    WelcomeHome(onOpenSettings = onOpenSettings)
                } else {
                    ReadyHome(onPickTool = onPickTool)
                }
            }
        }
    }
}

@Composable
private fun WelcomeHome(onOpenSettings: () -> Unit) {
    val mascotPlate = LocalPenguinColors.current.mascotPlate
    Surface(
        shape = CircleShape,
        color = mascotPlate,
        modifier = Modifier.size(120.dp),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.penguin_nobg),
                contentDescription = null, // decorative: the heading carries the meaning
                modifier = Modifier.size(88.dp),
            )
        }
    }
    Spacer(Modifier.height(24.dp))
    Text(
        text = "Clear answers. Real practice.",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Class 11 Science help, step by step and grounded in your HSC textbook.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 360.dp),
    )
    Spacer(Modifier.height(24.dp))
    PenguinPrimaryButton(
        text = "Set up PenguinIQ",
        onClick = onOpenSettings,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = "You'll need a free Gemini API key. It is encrypted on this device.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = GateTextMaxWidth),
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Class 12 is coming soon.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun ReadyHome(onPickTool: (Tool) -> Unit) {
    Text(
        text = "What are you studying?",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Surface(
        shape = RoundedCornerShape(100),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            text = "Class 11 · HSC Science",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
    Spacer(Modifier.height(24.dp))
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(S3),
    ) {
        ToolCard(tool = Tool.ANSWER, onClick = { onPickTool(Tool.ANSWER) })
        ToolCard(tool = Tool.EXERCISE, onClick = { onPickTool(Tool.EXERCISE) })
        ToolCard(tool = Tool.BUDDY, onClick = { onPickTool(Tool.BUDDY) })
    }
    Spacer(Modifier.height(16.dp))
    Text(
        text = "Answers can point back to the textbook section they came from.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@OptIn(ExperimentalFoundationApi::class)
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
    // Batch 5A B3: contextual generation status. Null = no phase (generic
    // waiting words). Default keeps previews and any other caller compiling.
    activePhase: com.penguiniq.ai.net.PhaseContext? = null,
    onOpenHistory: () -> Unit,
    onBack: () -> Unit,
    onOpenPicker: (com.penguiniq.ai.ui.state.PickerKind) -> Unit,
    onDraftChange: (String) -> Unit,
    onAttach: (com.penguiniq.ai.data.AttachImage) -> Unit,
    onAttachFailed: () -> Unit,
    onRemoveAttach: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit = {},   // Batch 2 (#6): stop streaming, keep partial
    onRegenerate: () -> Unit = {}, // Batch 4 (#12): fresh attempt for the trailing reply
    onCitationClick: (com.penguiniq.ai.net.Citation) -> Unit = {}, // Batch 4B (#17): open citation sheet
    onNewChat: () -> Unit,
    onRetry: () -> Unit,
    onCopied: () -> Unit,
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
            val copied = ImageStore.copyImageToInternal(context, uri)
            if (copied != null) onAttach(copied)
            else onAttachFailed()
        }
    }

    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    val screenBlank = remember(session, streaming, draft, attached) {
        (session?.messages?.isEmpty() ?: true) && !streaming && draft.isEmpty() && attached == null
    }

    // Fullscreen viewer state (Phase 7)
    var viewerImage by remember { mutableStateOf<com.penguiniq.ai.data.AttachImage?>(null) }

    // Phase 10: single haptic source for this screen's key actions (VM untouched).
    val haptics = LocalHapticFeedback.current

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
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
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                focusManager.clearFocus()
                onNewChat()
            },
            showHistory = true,
            onHistoryClick = onOpenHistory,
            onSettingsClick = onOpenSettings,
            // Pill-anchored tool menu (44 dp = pill 40 + 4 gap, same as Home).
            centerOverlay = {
                if (dropdown == com.penguiniq.ai.ui.state.DropdownKind.TOOL) {
                    PenguinMenuPopup(
                        items = Tool.entries.map { t -> PenguinMenuItem(toolLabel(t.id)) { onPickTool(t) } },
                        onDismiss = onDismissDropdown,
                        alignment = Alignment.TopCenter,
                        popupOffsetY = 44.dp,
                    )
                }
            },
        )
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

        // Keep a screen's worth of messages composed on both sides of the
        // viewport. Without it LazyColumn disposes an item as soon as it leaves
        // the screen, and scrolling back re-parses markdown + re-measures LaTeX
        // on the main thread (measured: 36 slow UI-thread frames vs 11 draw
        // frames in gfxinfo). The cache window makes that work happen ahead of
        // the scroll instead of inside the frame that reveals the item.
        val listState = rememberLazyListState(
            cacheWindow = LazyLayoutCacheWindow(ahead = 800.dp, behind = 800.dp),
        )
        val messages = session?.messages ?: emptyList()

        // P0 bottom anchor. The old effect re-targeted scrollToItem(last) on
        // every text-length change, which pins the TOP of a long answer and
        // fights the user when they scroll up. New contract:
        // - follow only while the student is genuinely at the list end;
        // - each vsync, scroll by the exact newly-appended gap (no animation);
        // - a drag immediately pauses follow, and scroll settling re-evaluates.
        val isDragged by listState.interactionSource.collectIsDraggedAsState()
        var followBottom by remember(listState) { mutableStateOf(true) }
        var userScroll by remember(listState) { mutableStateOf(false) }
        // A newly added message is an explicit reason to follow even if its
        // tall bubble currently starts off-screen. A real drag clears it, so
        // scrolling up before the first token still wins.
        var forceFollow by remember(listState) { mutableStateOf(false) }

        // Programmatic follow scrolls and the new-message jump must NOT be
        // mistaken for the student scrolling away. Only a real drag arms this
        // observer; the final position is read after a fling settles.
        LaunchedEffect(listState) {
            snapshotFlow { listState.isScrollInProgress to userScroll }.collect { (scrolling, user) ->
                if (!scrolling && user) {
                    followBottom = listState.isAtListBottom()
                    userScroll = false
                }
            }
        }

        // While a finger is down, mirror the real bottom state continuously so
        // dragging up pauses follow before the next frame can fight the gesture.
        LaunchedEffect(isDragged) {
            if (isDragged) {
                userScroll = true
                forceFollow = false
                snapshotFlow { listState.isAtListBottom() }.collect { atEnd ->
                    followBottom = atEnd
                }
            }
        }

        // If a stream starts without a new message (retry/regenerate), respect
        // the student's current position. A new-message jump keeps its one-shot
        // force flag, so the first tokens still follow a tall bubble.
        LaunchedEffect(streaming) {
            if (streaming) {
                if (!forceFollow) followBottom = listState.isAtListBottom()
                forceFollow = false
            }
        }

        // A: New message always scrolls (user sent / AI finished / resume).
        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) {
                followBottom = true
                forceFollow = true
                listState.scrollToItem(messages.lastIndex)
            }
        }

        // B: One exact gap scroll per frame while pinned. No per-delta
        // re-targeting, no animation, and no movement while the user drags.
        LaunchedEffect(streaming, followBottom, isDragged) {
            if (!streaming || !followBottom || isDragged) return@LaunchedEffect
            while (true) {
                withFrameNanos { }
                if (isDragged) continue
                // Do not fight a fling that the student started; resume
                // following as soon as the list settles.
                if (listState.isScrollInProgress) continue
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull() ?: continue
                if (last.index != info.totalItemsCount - 1) continue
                val gap = info.viewportEndOffset - (last.offset + last.size)
                val delta = bottomFollowDeltaPx(gap)
                if (delta > 0) listState.scrollBy(delta.toFloat())
            }
        }

        // C: Once a stream ends, settle the bottom exactly once if still pinned.
        LaunchedEffect(streaming, followBottom) {
            if (!streaming && followBottom && messages.isNotEmpty()) {
                withFrameNanos { }
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()
                if (last != null && last.index == info.totalItemsCount - 1) {
                    val gap = info.viewportEndOffset - (last.offset + last.size)
                    val delta = bottomFollowDeltaPx(gap)
                    if (delta > 0) listState.scrollBy(delta.toFloat())
                }
            }
        }
        if (messages.isEmpty()) {
            EmptyState(
                caption = when {
                    subject == null -> "Let's begin!"
                    !isBuddy -> "I'm ready"
                    else -> "I'm listening"
                },
                text = when {
                    subject == null && !isBuddy -> "Pick a subject above, then ask your question."
                    subject == null -> "Pick a subject above — then ask me anything!"
                    !isBuddy -> "Ask a question from your syllabus to begin."
                    else -> "I'm your Learner Buddy — ask me anything!"
                },
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = ReaderMaxWidthDp)
                    .fillMaxWidth(),
            )
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = ReaderMaxWidthDp)
                    .fillMaxWidth(),
            ) {
                // Phase 11R: stable keys — (sessionId + idx + role) survives
                // text growth (no slot loss mid-stream) and never leaks one
                // session's retained markdown state into another.
                val sessionKey = session?.id ?: "none"
                items(
                    messages.size,
                    key = { i -> "$sessionKey:$i:${messages[i].role}" },
                ) { i ->
                    val m = messages[i]
                    // The trailing bubble is the only one that can stream;
                    // SelectionContainer applies to settled text only.
                    val isLive = streaming && i == messages.lastIndex
                    when (m.role) {
                        com.penguiniq.ai.data.MessageRole.USER -> UserBubble(
                            text = m.text,
                            image = m.image,
                            onImageClick = { if (m.image != null) viewerImage = m.image },
                        )
                        com.penguiniq.ai.data.MessageRole.AI ->
                            if (m.pending && m.words != null) PendingWaitingWords(
                                words = m.words,
                                // B3: only the live trailing reply of THIS tool may
                                // show a phase. The tool check matters because Answer
                                // and Buddy share the chat/{tool} route — a phase from
                                // a just-cancelled request must not leak across.
                                phase = activePhase?.takeIf { isLive && it.tool == tool },
                            )
                            else Column {
                                // Phase 9: partial text (if any chunks arrived) stays
                                // readable above the error + Retry.
                                // Phase 10: settled AI text (no pending, no error)
                                // is selectable — never while the caret ticks.
                                if (m.text.isNotEmpty()) AiText(
                                    text = m.text,
                                    selectable = !m.pending && m.error == null && !isLive,
                                    rich = true,
                                    // Only the trailing bubble can stream; settled
                                    // history always parses immediately.
                                    streaming = isLive,
                                )
                                if (m.error != null) {
                                    AiError(error = m.error, onRetry = onRetry)
                                    // Error-with-partial: copy the kept text.
                                    if (m.text.isNotEmpty()) AiMessageMetaRow(
                                        rawText = m.text,
                                        status = com.penguiniq.ai.data.MessageStatus.ERROR,
                                        onCopied = onCopied,
                                    )
                                } else if (!m.pending && m.text.isNotEmpty() && !isLive) {
                                    // Phase 11R: settled statuses — COMPLETE
                                    // shows copy only; INTERRUPTED adds the
                                    // "Stopped — partial answer" caption.
                                    // Batch 4 (#12): only the trailing reply of
                                    // the active session can be regenerated
                                    // (positional check: last index and active).
                                    // Batch 4B (#17): secondary source index in the
                                    // footer when the reply carried retrieval.
                                    val isTrailing = i == messages.lastIndex
                                    AiMessageMetaRow(
                                        rawText = m.text,
                                        status = m.status,
                                        onCopied = onCopied,
                                        onRegenerate = if (isTrailing) onRegenerate else null,
                                        citations = m.citations,
                                        onCitationClick = onCitationClick,
                                    )
                                }
                            }
                    }
                }
            }
        }

        attached?.let { img ->
            AttachChip(
                image = img,
                onRemove = onRemoveAttach,
                onImageClick = { viewerImage = img },
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 0.dp),
            )
        }
        InputBar(
            draft = draft,
            onDraftChange = onDraftChange,
            sendEnabled = sendEnabled,
            onSend = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSend()
            },
            onAttach = {
                pickMedia.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            streaming = streaming,
            onStop = onStop,
            placeholder = when {
                subject == null -> "Choose a subject to start…"
                isBuddy -> "Ask Buddy anything…"
                else -> "Ask a question…"
            },
            sendBlockedReason = if (subject == null && !streaming) {
                "Choose a subject above to send your question."
            } else {
                null
            },
            modifier = Modifier
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
    }

    // Fullscreen viewer overlay (Phase 7)
    viewerImage?.let { img ->
        FullscreenImageViewer(image = img, onDismiss = { viewerImage = null })
    }
    }
}

/**
 * Batch 5A Phase B3: pre-token status line.
 *
 * When a contextual [phase] is active, its student-facing label replaces the
 * rotating generic words ("Searching chapter 7 textbook…" instead of
 * "Pondering…"). With no phase, the original rotation runs unchanged — so
 * every existing caller and preview keeps its exact behavior.
 *
 * Same widget, same tokens: WaitingWords already crossfades successive lines
 * at 480 ms in CaveatTitle/primary, which is precisely the rhythm Phase.kt's
 * copy was written for. No new visual language is introduced.
 */
@Composable
private fun PendingWaitingWords(
    words: List<String>,
    phase: com.penguiniq.ai.net.PhaseContext? = null,
) {
    if (phase != null) {
        WaitingWords(
            listOf(com.penguiniq.ai.net.phaseMessage(phase)),
            modifier = Modifier.padding(vertical = 4.dp),
            announce = true,
        )
        return
    }
    // Rotation only runs when there are words to rotate (empty list would
    // divide by zero in the modulo below).
    if (words.isEmpty()) return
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
fun ExerciseScreen(
    subject: String?,
    chapter: String?,
    exercise: String,
    exerciseStatus: com.penguiniq.ai.data.MessageStatus,
    streaming: Boolean,
    exerciseError: String? = null,
    // Batch 5A B3: contextual generation status (null = generic words).
    activePhase: com.penguiniq.ai.net.PhaseContext? = null,
    onBack: () -> Unit,
    onOpenPicker: (com.penguiniq.ai.ui.state.PickerKind) -> Unit,
    onGenerate: () -> Unit,
    onCopied: () -> Unit,
    onOpenSettings: () -> Unit,
    dropdown: com.penguiniq.ai.ui.state.DropdownKind?,
    onToggleDropdown: () -> Unit,
    onDismissDropdown: () -> Unit,
    onPickTool: (Tool) -> Unit,
    onNewChat: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
) {
    var confirmReplace by remember { mutableStateOf(false) }
    val hasExercise = exercise.isNotBlank()
    val requestGenerate = {
        if (hasExercise && !streaming) confirmReplace = true else onGenerate()
    }
    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        val screenBlank = exercise.isEmpty() && !streaming
        PenguinTopBar(
            onMenuClick = onBack,
            leftIcon = PenguinIcons.Back,
            leftContentDescription = "Back",
            center = TopBarCenter.TOOL_PILL,
            tool = Tool.EXERCISE,
            onToolPillClick = onToggleDropdown,
            showNewChat = true,
            newChatEnabled = !screenBlank,
            onNewChatClick = {
                haptics.performHapticFeedback(
                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
                )
                focusManager.clearFocus()
                onNewChat()
            },
            showHistory = true,
            onHistoryClick = onOpenHistory,
            onSettingsClick = onOpenSettings,
            // Pill-anchored tool menu (44 dp = pill 40 + 4 gap, same as Home).
            centerOverlay = {
                if (dropdown == com.penguiniq.ai.ui.state.DropdownKind.TOOL) {
                    PenguinMenuPopup(
                        items = Tool.entries.map { t -> PenguinMenuItem(toolLabel(t.id)) { onPickTool(t) } },
                        onDismiss = onDismissDropdown,
                        alignment = Alignment.TopCenter,
                        popupOffsetY = 44.dp,
                    )
                }
            },
        )
        FilterRow(
            subject = subject,
            chapter = chapter,
            onOpenSubjectPicker = { onOpenPicker(com.penguiniq.ai.ui.state.PickerKind.SUBJECT) },
            onOpenChapterPicker = { onOpenPicker(com.penguiniq.ai.ui.state.PickerKind.CHAPTER) },
            chapterOptional = false,
        )
        Text(
            text = "Build one practice set at a time from the chapter you choose.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 0.dp),
        )
        // Exercise body: a plain scrolling Column (not a LazyColumn — the
        // markdown segment tree must keep its state). Streaming follow is
        // instant and only when the reader is already near the bottom, so a
        // manual drag upward is never yanked back to the tail.
        val exerciseScroll = rememberScrollState()
        val followThresholdPx = with(LocalDensity.current) { 64.dp.roundToPx() }
        LaunchedEffect(exercise.length, streaming) {
            // New content lays out after this composition pass.
            withFrameNanos { }
            val max = exerciseScroll.maxValue
            if (max - exerciseScroll.value <= followThresholdPx) {
                exerciseScroll.scrollTo(max)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth()
                .verticalScroll(exerciseScroll)
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
        ) {
            when {
                // Phase 11R: live segmented rendering — waiting words only
                // until the first patch arrives; partial content streams
                // visibly; copy + status appear once settled.
                // Batch 1 (#4): if a generation failed, show the inline
                // AiError + Retry, either below any partial text or alone.
                exercise.isNotEmpty() -> {
                    AiText(
                        text = exercise,
                        selectable = !streaming,
                        rich = true,
                        streaming = streaming,
                    )
                    if (exerciseError != null) {
                        AiError(error = exerciseError, onRetry = onGenerate)
                    } else if (!streaming) AiMessageMetaRow(
                        rawText = exercise,
                        status = exerciseStatus,
                        onCopied = onCopied,
                    )
                }
                streaming -> PendingWaitingWords(
                    words = com.penguiniq.ai.data.MockAi.waitWordsFor(Tool.EXERCISE, hasImage = false),
                    // B3: exercise phases only (same cross-tool guard as chat).
                    phase = activePhase?.takeIf { it.tool == Tool.EXERCISE },
                )
                exerciseError != null -> AiError(error = exerciseError, onRetry = onGenerate)
                subject == null -> EmptyState(
                    caption = "Ready when you are",
                    text = "Choose a subject and chapter, then generate a practice set.",
                )
                chapter == null -> EmptyState(
                    caption = "One more step",
                    text = "Choose a chapter above, then generate your practice set.",
                )
                else -> EmptyState(
                    caption = "Ready when you are",
                    text = "Generate a practice set for this chapter.",
                )
            }
        }

        PenguinTertiaryButton(
            text = if (hasExercise) "Replace exercise" else "Generate exercise",
            onClick = requestGenerate,
            enabled = subject != null && chapter != null && !streaming,
            busy = streaming,
            modifier = Modifier
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth()
                .padding(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 16.dp),
        )
    }
    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("Replace this practice set?") },
            text = {
                Text("The current questions will be replaced by a new set. This can't be undone.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReplace = false
                    onGenerate()
                }) {
                    Text("Replace")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplace = false }) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
fun HistoryScreen(
    tool: Tool,
    sessions: List<com.penguiniq.ai.data.Session>,
    onResume: (String) -> Unit,
    onDelete: (com.penguiniq.ai.data.Session) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            title = toolLabel(tool.id) + " history",
        )
        if (ordered.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                EmptyState(
                    caption = "No sessions yet",
                    text = "Your saved " + toolLabel(tool.id).lowercase() + " sessions will appear here.",
                )
                Spacer(Modifier.height(16.dp))
                PenguinOutlineButton(
                    text = "Go back",
                    onClick = onBack,
                    modifier = Modifier.widthIn(max = 240.dp),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Surface(
                    shape = RoundedCornerShape(R_XL),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shadowElevation = E1,
                    modifier = Modifier
                        .widthIn(max = ReaderMaxWidthDp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    // Phase 10: LazyColumn (was Column + verticalScroll). items() is
                    // keyed by session id — each row's remembered swipe state lives
                    // and dies with its session (the "red remains after delete" fix
                    // carries over: key() wrapper no longer needed, items-key covers it).
                    // Look preserved exactly: card corners, hairline between rows,
                    // none after the last, 64 dp rows.
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        // NOTE: count-overload + explicit id key (the List overload
                        // needs an import this file deliberately avoids; behavior is
                        // identical — rows stay keyed by session id).
                        items(ordered.size, key = { i -> ordered[i].id }) { i ->
                            val session = ordered[i]
                            Column {
                                SessionRow(
                                    session = session,
                                    onClick = { onResume(session.id) },
                                    onDelete = {
                                        onDelete(session)
                                    },
                                    flat = true,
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
    }
}

/*
 * Phase 11-Step 6 regression previews — every supported size class, both
 * themes. A preview showing clipping/overflow is a Phase-11 failure.
 */

@Composable
private fun PreviewHome(
    isSetup: Boolean,
    themePref: ThemePref,
) {
    PenguinIQTheme(themePref = themePref) {
        HomeScreen(
            isSetup = isSetup,
            onOpenDrawer = {},
            onOpenSettings = {},
            onPickTool = {},
        )
    }
}

@Composable
private fun PreviewChat(themePref: ThemePref) {
    PenguinIQTheme(themePref = themePref) {
        ChatScreen(
            tool = Tool.ANSWER,
            subject = null,
            chapter = null,
            session = null,
            streaming = false,
            draft = "",
            attached = null,
            buddyMode = com.penguiniq.ai.data.BuddyMode.SIMPLE,
            onOpenHistory = {},
            onBack = {},
            onOpenPicker = {},
            onDraftChange = {},
            onAttach = {},
            onAttachFailed = {},
            onRemoveAttach = {},
            onSend = {},
            onNewChat = {},
            onRetry = {},
            onCopied = {},
            onSetMode = {},
            onOpenSettings = {},
            dropdown = null,
            onToggleDropdown = {},
            onDismissDropdown = {},
            onPickTool = {},
        )
    }
}

@Composable
private fun PreviewHistory(themePref: ThemePref) {
    PenguinIQTheme(themePref = themePref) {
        HistoryScreen(
            tool = Tool.ANSWER,
            sessions = listOf(
                com.penguiniq.ai.data.Session(
                    id = "preview-1",
                    tool = Tool.ANSWER,
                    title = "Why does myopia happen?",
                    ts = System.currentTimeMillis(),
                    subject = "Physics",
                    chapter = "Optics",
                ),
            ),
            onResume = {},
            onDelete = {},
            onBack = {},
        )
    }
}

@Preview(name = "Home not-setup — small (320×568) Dark", showBackground = true, widthDp = 320, heightDp = 568)
@Composable
private fun HomeNotSetupSmallDarkPreview() { PreviewHome(isSetup = false, themePref = ThemePref.DARK) }

@Preview(name = "Home not-setup — small (320×568) Light", showBackground = true, widthDp = 320, heightDp = 568)
@Composable
private fun HomeNotSetupSmallLightPreview() { PreviewHome(isSetup = false, themePref = ThemePref.LIGHT) }

@Preview(name = "Home setup — small (320×568) Dark", showBackground = true, widthDp = 320, heightDp = 568)
@Composable
private fun HomeSetupSmallDarkPreview() { PreviewHome(isSetup = true, themePref = ThemePref.DARK) }

@Preview(name = "Home setup — small (320×568) Light", showBackground = true, widthDp = 320, heightDp = 568)
@Composable
private fun HomeSetupSmallLightPreview() { PreviewHome(isSetup = true, themePref = ThemePref.LIGHT) }

@Preview(name = "Home setup — large (412×915) Dark", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun HomeSetupLargeDarkPreview() { PreviewHome(isSetup = true, themePref = ThemePref.DARK) }

@Preview(name = "Home setup — large (412×915) Light", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun HomeSetupLargeLightPreview() { PreviewHome(isSetup = true, themePref = ThemePref.LIGHT) }

@Preview(name = "Chat — large (412×915) Dark", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun ChatLargeDarkPreview() { PreviewChat(themePref = ThemePref.DARK) }

@Preview(name = "Chat — large (412×915) Light", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun ChatLargeLightPreview() { PreviewChat(themePref = ThemePref.LIGHT) }

@Preview(name = "Home setup — tablet (800×1280) Dark", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun HomeSetupTabletDarkPreview() { PreviewHome(isSetup = true, themePref = ThemePref.DARK) }

@Preview(name = "Home setup — tablet (800×1280) Light", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun HomeSetupTabletLightPreview() { PreviewHome(isSetup = true, themePref = ThemePref.LIGHT) }

@Preview(name = "Chat — tablet (800×1280) Dark", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun ChatTabletDarkPreview() { PreviewChat(themePref = ThemePref.DARK) }

@Preview(name = "Chat — tablet (800×1280) Light", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun ChatTabletLightPreview() { PreviewChat(themePref = ThemePref.LIGHT) }

@Preview(name = "History — tablet (800×1280) Dark", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun HistoryTabletDarkPreview() { PreviewHistory(themePref = ThemePref.DARK) }

@Preview(name = "History — tablet (800×1280) Light", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun HistoryTabletLightPreview() { PreviewHistory(themePref = ThemePref.LIGHT) }

@Preview(name = "Home setup — landscape (1280×800) Dark", showBackground = true, widthDp = 1280, heightDp = 800)
@Composable
private fun HomeSetupLandscapeDarkPreview() { PreviewHome(isSetup = true, themePref = ThemePref.DARK) }

@Preview(name = "Home setup — landscape (1280×800) Light", showBackground = true, widthDp = 1280, heightDp = 800)
@Composable
private fun HomeSetupLandscapeLightPreview() { PreviewHome(isSetup = true, themePref = ThemePref.LIGHT) }

@Preview(name = "Chat — landscape (1280×800) Dark", showBackground = true, widthDp = 1280, heightDp = 800)
@Composable
private fun ChatLandscapeDarkPreview() { PreviewChat(themePref = ThemePref.DARK) }

@Preview(name = "Chat — landscape (1280×800) Light", showBackground = true, widthDp = 1280, heightDp = 800)
@Composable
private fun ChatLandscapeLightPreview() { PreviewChat(themePref = ThemePref.LIGHT) }
