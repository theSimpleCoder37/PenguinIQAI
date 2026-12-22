package com.penguiniq.ai.ui.screens

import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.penguiniq.ai.R
import com.penguiniq.ai.data.ImageStore
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.components.AttachChip
import com.penguiniq.ai.ui.components.AiError
import com.penguiniq.ai.ui.components.AiMessageCard
import com.penguiniq.ai.ui.components.AiMessageMetaRow
import com.penguiniq.ai.ui.components.AiText
import com.penguiniq.ai.ui.components.ChatEmptyState
import com.penguiniq.ai.ui.components.EmptyState
import com.penguiniq.ai.ui.components.FirstAnswerCard
import com.penguiniq.ai.ui.components.ExerciseEmptyState
import com.penguiniq.ai.ui.components.CoachBubble
import com.penguiniq.ai.ui.components.FilterRow
import com.penguiniq.ai.ui.components.FullscreenImageViewer
import com.penguiniq.ai.ui.components.InputBar
import com.penguiniq.ai.ui.components.PenguinHomeMascot
import com.penguiniq.ai.ui.components.PenguinIcons
import com.penguiniq.ai.ui.components.toolIcon
import com.penguiniq.ai.ui.components.PenguinPrimaryButton
import com.penguiniq.ai.ui.components.PenguinMenuPopup
import com.penguiniq.ai.ui.components.PenguinMenuItem
import com.penguiniq.ai.ui.components.PenguinOutlineButton
import com.penguiniq.ai.ui.components.PenguinAlertDialog
import com.penguiniq.ai.ui.components.PenguinTertiaryButton
import com.penguiniq.ai.ui.components.PenguinTopBar
import com.penguiniq.ai.ui.components.SessionRow
import com.penguiniq.ai.ui.components.TopBarCenter
import com.penguiniq.ai.ui.components.ToolCard
import com.penguiniq.ai.ui.components.UserBubble
import com.penguiniq.ai.ui.components.WaitingWords
import com.penguiniq.ai.ui.theme.CaveatTitle
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.PillShape
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.CardGap
import com.penguiniq.ai.ui.theme.HeroGap
import com.penguiniq.ai.ui.theme.LocalPenguinColors
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.S4
import com.penguiniq.ai.ui.theme.S5
import com.penguiniq.ai.ui.theme.S6
import com.penguiniq.ai.ui.theme.ScreenPadding
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.GateTextMaxWidth
import com.penguiniq.ai.ui.theme.MistGrey
import com.penguiniq.ai.ui.theme.ReaderMaxWidthDp
import com.penguiniq.ai.ui.theme.SplashBackdrop
import com.penguiniq.ai.ui.theme.homeMascotSizeDp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(full: Boolean, onSplashDone: () -> Unit) {
    val context = LocalContext.current

    // UI-13: splash.lottie is the whole scene — dark backdrop, glow, penguin
    // and discovery sparkles. It replaces the old AVL mascot completely.
    val compositionResult = rememberLottieComposition(LottieCompositionSpec.Asset(SPLASH_ASSET))
    val composition = compositionResult.value
    val failed = compositionResult.isFailure

    // Splash is short, so one read is enough here (the shared hero stage keeps
    // a live observer for long-lived empty states). Reduced motion shows the
    // assembled poster instead of the intro, which is the meaningful frame.
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
    // Warm starts animate too: the old 0.65 s still poster read as a flash.
    val animate = !reduceMotion && !failed

    // Fade only after the composition exists, so a cold frame cannot expose
    // an empty background for the duration of the asset decode.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(composition != null, failed) {
        if (composition != null || failed) ready = true
    }
    val entered by animateFloatAsState(
        targetValue = if (ready) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else SPLASH_ENTRY_FADE_MS,
            easing = FastOutSlowInEasing,
        ),
        label = "splash-entry",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Exactly the colour inside the artwork frame, so Fit letterboxing
            // on tablets / landscape / 0.75-aspect screens has no visible seam.
            .background(SplashBackdrop),
        contentAlignment = Alignment.Center,
    ) {
        // The 1080x1920 scene is mostly empty margin: fitting the whole frame
        // made the penguin ~66 % of the screen width. Cap both axes so the
        // character lands near one third of the display and the tagline sits
        // just under the scene instead of at the far bottom edge.
        val artWidth = minOf(
            maxWidth * SPLASH_ART_WIDTH_FRACTION,
            maxHeight * SPLASH_ART_HEIGHT_FRACTION * SPLASH_ART_ASPECT,
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when {
                composition != null -> SplashArt(
                    composition = composition,
                    animate = animate,
                    speed = if (full) 1f else 1.15f,
                    modifier = Modifier
                        .width(artWidth)
                        .aspectRatio(SPLASH_ART_ASPECT)
                        .graphicsLayer { alpha = entered }
                        .clearAndSetSemantics {}, // decorative; no text to announce
                )
                failed -> Image(
                    painter = painterResource(R.drawable.penguin_nobg),
                    contentDescription = null, // decorative
                    modifier = Modifier
                        .size(160.dp)
                        .graphicsLayer { alpha = entered },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(com.penguiniq.ai.R.string.pg_splash_tagline),
                style = CaveatTitle,
                color = MistGrey,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .graphicsLayer { alpha = entered },
            )
        }
    }

    val done by rememberUpdatedState(onSplashDone)
    val startedAt = remember { SystemClock.uptimeMillis() }
    // Absolute deadline: a slow decode delays the start but never stretches
    // the splash indefinitely. 1.5 s is only the no-result escape hatch.
    LaunchedEffect(full, reduceMotion, compositionResult.isSuccess, failed) {
        if (!compositionResult.isSuccess && !failed) {
            delay(SPLASH_LOAD_TIMEOUT_MS)
        } else {
            val hold = when {
                !full -> SPLASH_WARM_HOLD_MS
                reduceMotion || failed -> SPLASH_STILL_HOLD_MS
                else -> SPLASH_FULL_HOLD_MS
            }
            val remaining = hold - (SystemClock.uptimeMillis() - startedAt)
            if (remaining > 0L) delay(remaining)
        }
        done()
    }
}

/** One-pass splash Lottie: plays the story unless motion is reduced. */
@Composable
private fun SplashArt(
    composition: LottieComposition,
    animate: Boolean,
    speed: Float,
    modifier: Modifier = Modifier,
) {
    if (animate) {
        val progress by animateLottieCompositionAsState(
            composition = composition,
            // Cold start plays at 1x; warm starts speed up just enough to fit
            // the shorter hold while still showing the blink and sparkle.
            speed = speed,
            iterations = 1,
        )
        LottieAnimation(
            composition = composition,
            progress = { progress },
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    } else {
        LottieAnimation(
            composition = composition,
            // Fully assembled, eyes-open poster; used when motion is reduced.
            progress = { SPLASH_POSTER_PROGRESS },
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    }
}

private const val SPLASH_ASSET = "splash.lottie"

/** Cold start: one full 3.2 s clip plus a short settle. */
private const val SPLASH_FULL_HOLD_MS = 3_600L

/** Warm start: full story at 1.15x, never the old 0.65 s flash. */
private const val SPLASH_WARM_HOLD_MS = 2_900L

/** Reduced motion / decode failure: enough to read the still, not a 3 s stall. */
private const val SPLASH_STILL_HOLD_MS = 1_500L

/** Escape hatch if Lottie never reports success or failure. */
private const val SPLASH_LOAD_TIMEOUT_MS = 1_500L

private const val SPLASH_ENTRY_FADE_MS = 450

/** Frame 65/192: penguin landed, eyes open — before the blink and sparkles. */
private const val SPLASH_POSTER_PROGRESS = 0.34f

/** Native 1080x1920 scene ratio. */
private const val SPLASH_ART_ASPECT = 1080f / 1920f

/**
 * The scene's character is ~66 % of the art width. 0.50 keeps the penguin near
 * one third of the display instead of dominating it; the height cap protects
 * landscape from overflowing into the tagline.
 */
private const val SPLASH_ART_WIDTH_FRACTION = 0.50f
private const val SPLASH_ART_HEIGHT_FRACTION = 0.72f

@Composable
fun HomeScreen(
    showWelcome: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickTool: (Tool) -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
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
                    .padding(horizontal = ScreenPadding, vertical = S4),
                horizontalAlignment = Alignment.Start,
            ) {
                if (showWelcome) {
                    WelcomeHome(
                        onOpenSettings = onOpenSettings,
                        onSkip = onSkip,
                    )
                } else {
                    ReadyHome(onPickTool = onPickTool)
                }
            }
        }
    }
}

@Composable
private fun WelcomeHome(onOpenSettings: () -> Unit, onSkip: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = S2),
            contentAlignment = Alignment.Center,
        ) {
            val mascotSize = homeMascotSizeDp(maxWidth.value).dp
            PenguinHomeMascot(size = mascotSize)
        }
    }
    Spacer(Modifier.height(HeroGap))
    Surface(
        shape = PillShape,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            text = stringResource(com.penguiniq.ai.R.string.pg_home_klass_pill),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
    Spacer(Modifier.height(S3))
    Text(
        text = stringResource(com.penguiniq.ai.R.string.pg_home_welcome_heading),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(S2))
    Text(
        text = stringResource(com.penguiniq.ai.R.string.pg_home_welcome_body),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.widthIn(max = 480.dp),
    )
    Spacer(Modifier.height(S5))
    PenguinPrimaryButton(
        text = stringResource(com.penguiniq.ai.R.string.pg_home_setup_cta),
        onClick = onOpenSettings,
        leadingIcon = PenguinIcons.Sparkle,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(S3))
    Text(
        text = stringResource(com.penguiniq.ai.R.string.pg_home_setup_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.widthIn(max = 420.dp),
    )
    Spacer(Modifier.height(S2))
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(com.penguiniq.ai.R.string.pg_home_skip),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onSkip)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}

@Composable
private fun ReadyHome(onPickTool: (Tool) -> Unit) {
    Text(
        text = stringResource(com.penguiniq.ai.R.string.pg_home_ready_heading),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(S3))
    Surface(
        shape = PillShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
    ) {
        Text(
            text = stringResource(com.penguiniq.ai.R.string.pg_home_klass_pill),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
    Spacer(Modifier.height(S6))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(com.penguiniq.ai.R.string.pg_home_tools_label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(S3))
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(S3))
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        ToolCard(tool = Tool.ANSWER, onClick = { onPickTool(Tool.ANSWER) })
        ToolCard(tool = Tool.EXERCISE, onClick = { onPickTool(Tool.EXERCISE) })
        ToolCard(tool = Tool.BUDDY, onClick = { onPickTool(Tool.BUDDY) })
    }
    Spacer(Modifier.height(S5))
    Text(
        text = stringResource(com.penguiniq.ai.R.string.pg_home_ready_footnote),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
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
    // F: one-time first-answer card state + close event.
    firstAnswerCardSeen: Boolean = true,
    onDismissFirstAnswerCard: () -> Unit = {},
    // H: one-time Buddy reply-language coach mark.
    coachBuddySeen: Boolean = true,
    onDismissCoachBuddy: () -> Unit = {},
    // H: one-time subject-filter coach mark (both chat tools).
    coachFilterSeen: Boolean = true,
    onDismissCoachFilter: () -> Unit = {},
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
    val scope = rememberCoroutineScope()
    val pickMedia = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            // F-04: image import does decode/EXIF/compress/file I/O. It must
            // never run on the main thread (jank/ANR), so launch it and let
            // ImageStore switch to Dispatchers.IO internally.
            scope.launch {
                val copied = ImageStore.copyImageToInternal(context, uri)
                if (copied != null) onAttach(copied)
                else onAttachFailed()
            }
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
            leftContentDescription = stringResource(com.penguiniq.ai.R.string.pg_msg_back),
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
            // H: one-time coach mark under the filter pills.
            coachText = if (!coachFilterSeen) {
                stringResource(com.penguiniq.ai.R.string.pg_coach_filter)
            } else {
                null
            },
            onCoachDismiss = onDismissCoachFilter,
        )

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
            ChatEmptyState(
                subjectSelected = subject != null,
                caption = when {
                    subject == null -> stringResource(com.penguiniq.ai.R.string.pg_chat_caption_no_subject)
                    !isBuddy -> stringResource(com.penguiniq.ai.R.string.pg_chat_caption_ready_answer)
                    else -> stringResource(com.penguiniq.ai.R.string.pg_chat_caption_ready_buddy)
                },
                text = when {
                    subject == null && !isBuddy ->
                        stringResource(com.penguiniq.ai.R.string.pg_chat_empty_subject)
                    subject == null ->
                        stringResource(com.penguiniq.ai.R.string.pg_chat_empty_buddy_subject)
                    !isBuddy ->
                        stringResource(com.penguiniq.ai.R.string.pg_chat_empty_answer)
                    else ->
                        stringResource(com.penguiniq.ai.R.string.pg_chat_empty_buddy)
                },
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = ReaderMaxWidthDp)
                    .fillMaxWidth(),
            )
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 20.dp),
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
                            else AiMessageCard(badge = toolLabel(tool.id)) {
                                // Phase 9: partial text (if any chunks arrived) stays
                                // readable above the error + Retry.
                                if (m.text.isNotEmpty()) AiText(
                                    text = m.text,
                                    selectable = !m.pending && m.error == null && !isLive,
                                    rich = true,
                                    streaming = isLive,
                                )
                                if (m.error != null) {
                                    if (m.text.isNotEmpty()) Spacer(Modifier.height(S2))
                                    AiError(error = m.error, onRetry = onRetry)
                                    if (m.text.isNotEmpty()) AiMessageMetaRow(
                                        rawText = m.text,
                                        status = com.penguiniq.ai.data.MessageStatus.ERROR,
                                        onCopied = onCopied,
                                        modelId = m.modelId,
                                    )
                                } else if (!m.pending && m.text.isNotEmpty() && !isLive) {
                                    val isTrailing = i == messages.lastIndex
                                    AiMessageMetaRow(
                                        rawText = m.text,
                                        status = m.status,
                                        onCopied = onCopied,
                                        onRegenerate = if (isTrailing) onRegenerate else null,
                                        citations = m.citations,
                                        onCitationClick = onCitationClick,
                                        modelId = m.modelId,
                                    )
                                    if (!firstAnswerCardSeen) {
                                        FirstAnswerCard(
                                            onClose = onDismissFirstAnswerCard,
                                            modifier = Modifier.padding(top = 10.dp),
                                        )
                                    }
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
                subject == null -> stringResource(com.penguiniq.ai.R.string.pg_send_placeholder_no_subject)
                isBuddy -> stringResource(com.penguiniq.ai.R.string.pg_send_placeholder_buddy)
                else -> stringResource(com.penguiniq.ai.R.string.pg_send_placeholder_answer)
            },
            sendBlockedReason = if (subject == null && !streaming && messages.isNotEmpty()) {
                // Owner QA (2026-12-09): with an empty chat the empty state,
                // the placeholder and this caption all said the same thing.
                // The caption now appears only when history is on screen.
                stringResource(com.penguiniq.ai.R.string.pg_send_blocked_reason)
            } else {
                null
            },
            replyModeHinglish = if (isBuddy) {
                buddyMode == com.penguiniq.ai.data.BuddyMode.HINGLISH
            } else {
                null
            },
            onToggleReplyMode = {
                onSetMode(
                    if (buddyMode == com.penguiniq.ai.data.BuddyMode.HINGLISH) {
                        com.penguiniq.ai.data.BuddyMode.SIMPLE
                    } else {
                        com.penguiniq.ai.data.BuddyMode.HINGLISH
                    },
                )
            },
            coachText = if (isBuddy && !coachBuddySeen) {
                stringResource(com.penguiniq.ai.R.string.pg_coach_buddy)
            } else {
                null
            },
            onCoachDismiss = onDismissCoachBuddy,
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
    exerciseModelId: String? = null,
    streaming: Boolean,
    exerciseError: String? = null,
    // Batch 5A B3: contextual generation status (null = generic words).
    activePhase: com.penguiniq.ai.net.PhaseContext? = null,
    onBack: () -> Unit,
    onOpenPicker: (com.penguiniq.ai.ui.state.PickerKind) -> Unit,
    onGenerate: () -> Unit,
    onCopied: () -> Unit,
    onOpenSettings: () -> Unit,
    // H: one-time coach mark above the generate button.
    coachExerciseSeen: Boolean = true,
    onDismissCoachExercise: () -> Unit = {},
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
            leftContentDescription = stringResource(com.penguiniq.ai.R.string.pg_msg_back),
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth()
                .padding(horizontal = ScreenPadding, vertical = S2),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = toolIcon(Tool.EXERCISE),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(S3))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(com.penguiniq.ai.R.string.pg_exercise_screen_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(com.penguiniq.ai.R.string.pg_exercise_headline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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
        // A weighted Box gives the empty hero the body's real finite height;
        // the inner Column still owns scrolling, so long generated content is
        // unaffected. The 24 dp matches the Column's 8 dp top + 16 dp bottom
        // padding and is removed from the hero's height budget.
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth(),
        ) {
            val bodyHeightDp = (maxHeight - 24.dp).value
            Column(
                modifier = Modifier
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
                        Surface(
                            shape = SurfaceShape,
                            color = LocalPenguinColors.current.aiCard,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 8.dp)) {
                                AiText(
                                    text = exercise,
                                    selectable = !streaming,
                                    rich = true,
                                    streaming = streaming,
                                )
                                if (exerciseError != null) {
                                    if (exercise.isNotEmpty()) Spacer(Modifier.height(S2))
                                    AiError(error = exerciseError, onRetry = onGenerate)
                                } else if (!streaming) AiMessageMetaRow(
                                    rawText = exercise,
                                    status = exerciseStatus,
                                    onCopied = onCopied,
                                    modelId = exerciseModelId,
                                )
                            }
                        }
                    }
                    streaming -> PendingWaitingWords(
                        words = com.penguiniq.ai.data.MockAi.waitWordsFor(Tool.EXERCISE, hasImage = false),
                        // B3: exercise phases only (same cross-tool guard as chat).
                        phase = activePhase?.takeIf { it.tool == Tool.EXERCISE },
                    )
                    exerciseError != null -> AiError(error = exerciseError, onRetry = onGenerate)
                    else -> ExerciseEmptyState(
                        subjectSelected = subject != null,
                        caption = if (subject == null || chapter != null) {
                            stringResource(com.penguiniq.ai.R.string.pg_exercise_caption_no_subject)
                        } else {
                            stringResource(com.penguiniq.ai.R.string.pg_exercise_caption_need_chapter)
                        },
                        text = when {
                            subject == null ->
                                stringResource(com.penguiniq.ai.R.string.pg_exercise_empty_no_subject)
                            chapter == null ->
                                stringResource(com.penguiniq.ai.R.string.pg_exercise_empty_need_chapter)
                            else -> stringResource(com.penguiniq.ai.R.string.pg_exercise_empty_ready)
                        },
                        availableHeightDp = bodyHeightDp,
                    )
                }
            }
        }

        // H: one-time coach mark — pick class, subject and chapter in the
        // pills above, then generate. Shows once, tap anywhere to dismiss.
        if (!coachExerciseSeen) {
            CoachBubble(
                text = stringResource(com.penguiniq.ai.R.string.pg_coach_exercise),
                onDismiss = onDismissCoachExercise,
                modifier = Modifier
                    .widthIn(max = ReaderMaxWidthDp)
                    .fillMaxWidth()
                    .padding(start = ScreenPadding, top = 0.dp, end = ScreenPadding, bottom = 8.dp),
            )
        }
        PenguinTertiaryButton(
            text = stringResource(
                if (hasExercise) {
                    com.penguiniq.ai.R.string.pg_exercise_replace
                } else {
                    com.penguiniq.ai.R.string.pg_exercise_generate
                },
            ),
            onClick = requestGenerate,
            enabled = subject != null && chapter != null && !streaming,
            busy = streaming,
            leadingIcon = PenguinIcons.Sparkle,
            modifier = Modifier
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth()
                .padding(start = ScreenPadding, top = 0.dp, end = ScreenPadding, bottom = ScreenPadding),
        )
    }
    if (confirmReplace) {
        PenguinAlertDialog(
            title = stringResource(com.penguiniq.ai.R.string.pg_exercise_replace_title),
            body = stringResource(com.penguiniq.ai.R.string.pg_exercise_replace_body),
            confirmLabel = stringResource(com.penguiniq.ai.R.string.pg_exercise_replace_confirm),
            dismissLabel = stringResource(com.penguiniq.ai.R.string.pg_delete_cancel),
            onConfirm = {
                confirmReplace = false
                onGenerate()
            },
            onDismiss = { confirmReplace = false },
            icon = PenguinIcons.Sparkle,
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
            leftContentDescription = stringResource(com.penguiniq.ai.R.string.pg_msg_back),
            center = TopBarCenter.TITLE,
            title = stringResource(com.penguiniq.ai.R.string.pg_history_title),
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
                // Owner decision: the title is "History"; the tool shows as its
                // own small label right below the top bar so both stay honest.
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    Text(
                        text = toolLabel(tool.id),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                EmptyState(
                    caption = stringResource(com.penguiniq.ai.R.string.pg_drawer_no_sessions),
                    text = stringResource(com.penguiniq.ai.R.string.pg_history_empty),
                )
                Spacer(Modifier.height(16.dp))
                PenguinOutlineButton(
                    text = stringResource(com.penguiniq.ai.R.string.pg_history_go_back),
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
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = ReaderMaxWidthDp)
                        .fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = ScreenPadding,
                        top = S2,
                        end = ScreenPadding,
                        bottom = S5,
                    ),
                    verticalArrangement = Arrangement.spacedBy(CardGap),
                ) {
                    item {
                        Text(
                            text = stringResource(com.penguiniq.ai.R.string.pg_history_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    items(ordered.size, key = { i -> ordered[i].id }) { i ->
                        val session = ordered[i]
                        SessionRow(
                            session = session,
                            onClick = { onResume(session.id) },
                            onDelete = { onDelete(session) },
                            flat = false,
                        )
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
            showWelcome = !isSetup,
            onOpenDrawer = {},
            onOpenSettings = {},
            onPickTool = {},
            onSkip = {},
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
