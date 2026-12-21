package com.penguiniq.ai.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.penguiniq.ai.R
import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.ui.theme.AttachChipNameMaxWidth
import com.penguiniq.ai.ui.theme.AttachThumbSize
import com.penguiniq.ai.ui.theme.BubbleShape
import com.penguiniq.ai.ui.theme.CaveatTitle
import com.penguiniq.ai.ui.theme.CompactMaxWidthDp
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.InputBarMinHeight
import com.penguiniq.ai.ui.theme.MotionFastMs
import com.penguiniq.ai.ui.theme.MotionSwapMs
import com.penguiniq.ai.ui.theme.LocalPenguinColors
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.PillShape
import com.penguiniq.ai.ui.theme.ReplyModeChipHeight
import com.penguiniq.ai.ui.theme.R_SM
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.AttachedImageSize
import kotlin.math.roundToInt

/*
 * Chat widgets (frontend.md §5/§6 chat section; roadmap 6.9–6.12 + InputBar).
 */

/** §6.9 WaitingWords — Caveat line, AnimatedContent swap + a slow alpha breath. */
@Composable
fun WaitingWords(
    words: List<String>,
    modifier: Modifier = Modifier,
    // Phase labels carry real progress, so TalkBack should announce them.
    // The rotating generic words must NOT be announced (they change every
    // 480 ms and would flood the screen reader).
    announce: Boolean = false,
) {
    // Caller (Phase 11 screen) drives rotation with LaunchedEffect(480 ms);
    // this composable just crossfades between successive single words.
    if (words.isEmpty()) return
    // Minimal live-status cue: alpha-only pulse (no scale/layout changes, so
    // nothing jitters). It uses the theme's primary colour at reduced alpha,
    // which reads correctly in both light and dark mode. The transition is
    // hoisted above AnimatedContent so a word swap does not restart the
    // breath and create a visible brightness reset.
    val pulse = rememberInfiniteTransition(label = "waiting-pulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 0.62f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "waiting-alpha",
    )
    AnimatedContent(
        targetState = words,
        // Slide the outgoing line up and the incoming line in from below.
        // A pure crossfade drew both strings on top of each other (verified
        // on device: "Drafting your answer" over "Searching chapter 3").
        // One line is always fully legible during the swap.
        transitionSpec = {
            (slideInVertically(tween(MotionSwapMs)) { it } + fadeIn(tween(MotionSwapMs))) togetherWith
                (slideOutVertically(tween(MotionSwapMs)) { -it } + fadeOut(tween(MotionSwapMs)))
        },
        label = "waiting-words",
        modifier = modifier,
    ) { w ->
        Text(
            text = w.last(),
            style = CaveatTitle,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .graphicsLayer { alpha = pulseAlpha }
                .then(
                    if (announce) {
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    } else {
                        Modifier
                    }
                ),
        )
    }
}

/**
 * §6.10 UserBubble — right-aligned Surface(r16, userBubble, e1), padding 12/16,
 * t-body-large, pre-wrap, max-width 82 %. Image: 180 dp, r12, margin-bottom 8,
 * cover semantics, above text inside the same bubble.
 */
@Composable
fun UserBubble(
    text: String,
    modifier: Modifier = Modifier,
    image: AttachImage? = null,
    onImageClick: (() -> Unit)? = null,
) {
    val imageDescription = stringResource(R.string.pg_msg_image_view)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
    ) {
        Surface(
            shape = BubbleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shadowElevation = E1,
            modifier = Modifier.widthIn(max = maxWidthFractionDp()),
        ) {
            Column(Modifier.padding(12.dp)) {
                if (image != null) {
                    val clickableModifier = if (onImageClick != null) {
                        Modifier
                            .padding(bottom = 8.dp)
                            .size(AttachedImageSize)
                            .clip(RoundedCornerShape(R_SM))
                            .clickable(onClick = onImageClick)
                            .semantics {
                                contentDescription = imageDescription
                            }
                    } else {
                        Modifier
                            .padding(bottom = 8.dp)
                            .size(AttachedImageSize)
                            .clip(RoundedCornerShape(R_SM))
                    }
                    AsyncImage(
                        model = image.uri,
                        contentDescription = stringResource(R.string.pg_attach_image_alt),
                        contentScale = ContentScale.Crop,
                        modifier = clickableModifier,
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/**
 * §6.11 AiText — flat full-width Text on bg (NO Surface), t-ai-body 16/26, pre-wrap;
 * lines matching ^Refer… are primary + bold via buildAnnotatedString.
 * Phase 10: `selectable` wraps the Text in a SelectionContainer (opt-in per
 * call site — settled answers only, never while the caret ticks).
 * Phase 11: `rich = true` renders through AiRichText (mikepenz markdown +
 * compose-latex math); `streaming` retains parser state across deltas.
 * Non-rich path is byte-identical to before.
 */
@Composable
fun AiText(
    text: String,
    modifier: Modifier = Modifier,
    selectable: Boolean = false,
    rich: Boolean = false,
    streaming: Boolean = false,
) {
    val content: @Composable () -> Unit = {
        if (rich) {
            com.penguiniq.ai.ui.markdown.AiRichText(
                text = text,
                streaming = streaming,
                selectable = selectable,
                modifier = modifier,
            )
        } else {
            Text(
                text = annotateReferLines(text, MaterialTheme.colorScheme.primary),
                style = MaterialTheme.typography.bodyLarge, // --t-ai-body maps to bodyLarge 16/26
                color = MaterialTheme.colorScheme.onSurface,
                modifier = modifier.fillMaxWidth(),
            )
        }
    }
    if (!rich && selectable) {
        androidx.compose.foundation.text.selection.SelectionContainer(content = content)
    } else {
        content()
    }
}

/**
 * Phase 9 — AiError: first-class generation-failure state. Dormant with the mock
 * (it never fails); a real backend surfaces its message here with a 48 dp Retry.
 * Tokens only; the Retry word announces as a button (16.3 pattern).
 */
@Composable
fun AiError(
    error: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.pg_msg_action_retry),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .clickable(onClick = onRetry)
                .semantics { role = Role.Button },
        )
    }
}

/**
 * Phase 11R — per-response meta row (all three tools' AI content).
 *
 * - COMPLETE ⇒ copy icon only (clean, ChatGPT-like).
 * - INTERRUPTED ⇒ caption "Stopped — partial answer" + copy icon.
 * - ERROR ⇒ rendered next to the existing AiError Retry block; copy shown
 *   only when partial text exists.
 * - Never rendered while streaming (caller hides the row until settled).
 *
 * Copies RAW Message.text — never the rendered representation, never the
 * streaming caret (stripped defensively). Feedback uses the existing
 * toast channel via onCopied. Tokens only: 24dp glyph, 48dp touch target,
 * onSurfaceVariant tint, bodySmall caption.
 *
 * Citations are a compact footnote-style source index, not pills. On
 * medium+ windows the index and the actions share one 48 dp footer row; on
 * compact phones the action row sits below so the links keep their width.
 */
@Composable
fun AiMessageMetaRow(
    rawText: String,
    status: com.penguiniq.ai.data.MessageStatus,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier,
    showCopy: Boolean = true,
    // Batch 4 (#12): Regenerate affordance (only rendered for COMPLETE/INTERRUPTED,
    // never for ERROR — that path has its own Retry button).
    onRegenerate: (() -> Unit)? = null,
    // Batch 4B (#17): secondary source index rendered with the footer. Null
    // or empty hides it (no visual change for messages without retrieval).
    citations: List<com.penguiniq.ai.net.Citation>? = null,
    onCitationClick: ((com.penguiniq.ai.net.Citation) -> Unit)? = null,
    // Waterfall transparency: model that wrote this reply, shown as a tiny
    // inline footer label (no extra row, no extra height).
    modelId: String? = null,
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val copyText: () -> Unit = {
        val payload = com.penguiniq.ai.ui.markdown.stripCaretForCopy(rawText)
        clipboard.setText(AnnotatedString(payload))
        onCopied()
    }
    val citationList = citations.orEmpty()

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wide = maxWidth >= CompactMaxWidthDp.dp
        Column(modifier = Modifier.fillMaxWidth()) {
            if (citationList.isNotEmpty() && onCitationClick != null) {
                if (wide) {
                    // One footer row on medium+ windows: the source index and the
                    // two actions share 48 dp instead of stacking another block
                    // under the answer.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (status == com.penguiniq.ai.data.MessageStatus.INTERRUPTED) {
                            Text(
                                text = stringResource(R.string.pg_msg_stopped_caption),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = S2),
                            )
                        }
                        CitationChips(
                            citations = citationList,
                            onCitationClick = onCitationClick,
                            modifier = Modifier.weight(1f),
                        )
                        if (modelId != null) {
                            Text(
                                text = com.penguiniq.ai.net.geminiModelDisplayName(modelId),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = S2),
                            )
                        }
                        MetaActionIcons(
                            showCopy = showCopy,
                            onRegenerate = onRegenerate,
                            onCopy = copyText,
                        )
                    }
                } else {
                    // Compact phones keep the source line and the action row
                    // separate so six links are never squeezed by the icons.
                    CitationChips(
                        citations = citationList,
                        onCitationClick = onCitationClick,
                    )
                    MetaActionRow(
                        status = status,
                        showCopy = showCopy,
                        onRegenerate = onRegenerate,
                        onCopy = copyText,
                        modelId = modelId,
                    )
                }
            } else {
                MetaActionRow(
                    status = status,
                    showCopy = showCopy,
                    onRegenerate = onRegenerate,
                    onCopy = copyText,
                    modelId = modelId,
                )
            }
        }
    }
}

@Composable
private fun MetaActionRow(
    status: com.penguiniq.ai.data.MessageStatus,
    showCopy: Boolean,
    onRegenerate: (() -> Unit)?,
    onCopy: () -> Unit,
    modelId: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (status == com.penguiniq.ai.data.MessageStatus.INTERRUPTED) {
            Text(
                text = stringResource(R.string.pg_msg_stopped_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        } else if (modelId != null) {
            // Tiny answering-model label: same footer row, no extra height.
            Text(
                text = com.penguiniq.ai.net.geminiModelDisplayName(modelId),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        MetaActionIcons(
            showCopy = showCopy,
            onRegenerate = onRegenerate,
            onCopy = onCopy,
        )
    }
}

@Composable
private fun MetaActionIcons(
    showCopy: Boolean,
    onRegenerate: (() -> Unit)?,
    onCopy: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onRegenerate != null) {
            PenguinIconButton(
                icon = PenguinIcons.Regenerate,
                contentDescription = stringResource(R.string.pg_msg_action_new),
                onClick = onRegenerate,
            )
        }
        if (showCopy) {
            PenguinIconButton(
                icon = PenguinIcons.Copy,
                contentDescription = stringResource(R.string.pg_msg_action_copy),
                onClick = onCopy,
            )
        }
    }
}

/** Refer-line styling: every line starting with "Refer" gets primary + bold. */
internal fun annotateReferLines(text: String, primary: Color): AnnotatedString = buildAnnotatedString {
    var index = 0
    text.split('\n').forEachIndexed { i, line ->
        if (i > 0) append('\n')
        val start = index + if (i > 0) 1 else 0
        append(line)
        if (line.startsWith("Refer")) {
            addStyle(
                SpanStyle(color = primary, fontWeight = FontWeight.Bold),
                start,
                start + line.length,
            )
        }
        index += line.length
    }
}

/**
 * 82 % of the reading column (§6 user bubble max-width), capped by
 * [com.penguiniq.ai.ui.theme.ReaderMaxWidthDp] on tablets. Phones stay
 * full-window, so the 412 dp regression guard still applies there.
 */
@Composable
private fun maxWidthFractionDp(): Dp {
    val widthDp = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.width.toDp().value.roundToInt()
    }
    return com.penguiniq.ai.ui.theme.userBubbleMaxWidthDp(widthDp).dp
}

/**
 * §6.12 AttachChip — 32 thumb r8, name label-small muted max-w 132 ellipsis, close 32×32.
 */
@Composable
fun AttachChip(
    image: AttachImage,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onImageClick: (() -> Unit)? = null,
) {
    val imageDescription = stringResource(R.string.pg_msg_image_view)
    Surface(
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(4.dp),
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .then(
                        if (onImageClick != null) {
                            Modifier
                                .clickable(onClick = onImageClick)
                                .semantics {
                                    contentDescription = imageDescription
                                }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(AttachThumbSize)
                        .clip(RoundedCornerShape(R_SM)),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = image.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = AttachChipNameMaxWidth),
            )
            PenguinIconButton(
                icon = PenguinIcons.Close,
                contentDescription = stringResource(R.string.pg_attach_remove),
                onClick = onRemove,
                small = true,
            )
        }
    }
}

/**
 * Fullscreen image viewer (Phase 7): scrim background, image FITS (never
 * cropped), dismiss by tap-anywhere, back, or X. Entry = 200 ms fade +
 * scale 0.96→1; exit = instant dismiss.
 */
@Composable
fun FullscreenImageViewer(
    image: AttachImage,
    onDismiss: () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    // Single 0→1 progress drives both fade and scale (one 200 ms tween).
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = MotionFastMs),
        label = "viewer-entry",
    )
    LaunchedEffect(Unit) { visible = true }
    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim)
            .clickable(onClick = onDismiss)
            .systemBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = image.uri,
            contentDescription = stringResource(R.string.pg_msg_image_close),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = progress
                    val s = 0.96f + 0.04f * progress
                    scaleX = s
                    scaleY = s
                },
        )
        PenguinIconButton(
            icon = PenguinIcons.Close,
            contentDescription = stringResource(R.string.pg_msg_image_close),
            onClick = onDismiss,
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}
@Composable
fun InputBar(
    draft: String,
    onDraftChange: (String) -> Unit,
    sendEnabled: Boolean,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Ask a question…",
    streaming: Boolean = false,
    onStop: () -> Unit = {},
    sendBlockedReason: String? = null,
    // Phase 18.12: Buddy-only reply-language footer. Null hides it entirely (Answer/Exercise).
    replyModeHinglish: Boolean? = null,
    onToggleReplyMode: () -> Unit = {},
    // H: one-time coach mark shown just above the reply-language chip.
    coachText: String? = null,
    onCoachDismiss: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        if (sendBlockedReason != null) {
            Text(
                text = sendBlockedReason,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = 8.dp, bottom = 6.dp)
                    .testTag("send_blocked_reason"),
            )
        }
        // The composer sits on the page background, so a plain
        // surfaceContainer fill disappeared in dark mode. inputSurface is a
        // slightly lighter slate (dark) / white (light), paired with the
        // existing grey outline to keep the field obvious as an input area.
        Surface(
            shape = SurfaceShape,
            color = LocalPenguinColors.current.inputSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = E1,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InputBarMinHeight),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(4.dp),
            ) {
                PenguinIconButton(
                    icon = PenguinIcons.Attach,
                    contentDescription = stringResource(R.string.pg_msg_attach_image),
                    onClick = onAttach,
                )
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    // Phase 10: multi-line composer, max 3 lines, then scrolls within.
                    // IME Send still sends (keyboard offers newline + send — standard
                    // chat behavior). Capsule grows via heightIn(min) — send guard unchanged.
                    singleLine = false,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Send,
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onSend = { if (sendEnabled) onSend() },
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        Box {
                            if (draft.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input") // Phase 11-Step 0: placeholder is a plain Text, not the editable node — tests target this tag
                        .padding(vertical = 8.dp),
                )
                if (streaming) {
                    // Batch 2 (#6): while a response is streaming, Send becomes Stop.
                    // Same slot, same size, primary tint — one-tap cancel that keeps
                    // any partial text (ViewModel's stopGeneration handles the rest).
                    PenguinIconButton(
                        icon = PenguinIcons.Stop,
                        contentDescription = stringResource(R.string.pg_msg_stop),
                        onClick = onStop,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    PenguinIconButton(
                        icon = PenguinIcons.Send,
                        contentDescription = stringResource(R.string.pg_msg_send),
                        onClick = onSend,
                        enabled = sendEnabled,
                        tint = if (sendEnabled) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    )
                }
            }
        }
        if (coachText != null) {
            CoachBubble(
                text = coachText,
                onDismiss = onCoachDismiss,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        if (replyModeHinglish != null) {
            ReplyModeChip(
                hinglish = replyModeHinglish,
                onToggle = onToggleReplyMode,
            )
        }
    }
}

/**
 * Phase 18.12 — quiet Buddy reply-language control.
 *
 * Lives below the composer, not in the header. The visible pill is 28 dp (labelSmall,
 * transparent + outline, no accent fill); the outer 48 dp box keeps the tap target
 * comfortable. A tap toggles directly (no sheet) through the existing persisted
 * buddyMode state. It is absent on Answer and Exercise because their InputBar call
 * leaves replyModeHinglish null.
 */
@Composable
private fun ReplyModeChip(
    hinglish: Boolean,
    onToggle: () -> Unit,
) {
    val description = replyModeDescription(hinglish)
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick(label = "Switch") {
                    onToggle()
                    true
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            shape = PillShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.heightIn(min = ReplyModeChipHeight),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = replyModeLabel(hinglish),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Preview(name = "Chat widgets — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ChatWidgetsDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            WaitingWords(listOf("Thinking…"))
            UserBubble("Why does myopia happen?")
            AiText("Here's the short board-exam version:\n\n1. Definition first, with correct units.\n2. Then the derivation in labelled steps.\n\nRefer Fig 4.2 in your textbook for the diagram.")
            AttachChip(AttachImage("physics-diagram.jpg", "content://demo"), onRemove = {})
        }
    }
}

@Preview(name = "Chat widgets — Light (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ChatWidgetsLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            UserBubble("Explain Ohm's law with derivation")
            AiText("Refer Fig 4.2 in your textbook — the labelled diagram carries 1 mark.")
            InputBar("draft text", {}, sendEnabled = true, onSend = {}, onAttach = {})
        }
    }
}
