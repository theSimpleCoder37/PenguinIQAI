package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.ui.res.stringResource
import com.penguiniq.ai.R
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.fmtDate
import com.penguiniq.ai.ui.theme.BlockButtonHeight
import com.penguiniq.ai.ui.theme.DdButtonHeight
import com.penguiniq.ai.ui.theme.HistoryRowMinHeight
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.PillShape
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.SegmentedMinHeight
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.IconSizeSm

/*
 * Buttons + segmented + session row (frontend.md §5; roadmap 6.4–6.7).
 * Custom composables with exact shapes/colors — not default M3 paddings.
 * Ripple for every :active comes free from clickable()/Surface(onClick).
 */

/** §5 `.btn-primary` — min-h 48, padding 0/16, shared surface radius, t-label-large, disabled .45. */
@Composable
fun PenguinPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = SurfaceShape,
        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

/** §5 `.btn-tertiary` block — width 100 %, h 52, label swaps to "Generating…" when busy. */
@Composable
fun PenguinTertiaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    Surface(
        onClick = onClick,
        enabled = enabled && !busy,
        shape = SurfaceShape,
        color = if (enabled && !busy) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .height(BlockButtonHeight),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = if (busy) stringResource(R.string.pg_action_generating) else text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onTertiary,
            )
        }
    }
}

/** §5 `.btn-outline` — transparent, border 1 outline, on-surface (defined; unused). */
@Composable
fun PenguinOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = SurfaceShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

/**
 * §5 `.dd-btn` — flex-1 (settings), h 48, padding 0/12, shared surface radius, border outline,
 * bg surface-container, trailing ArrowDropDown 18; disabled opacity .45.
 */
@Composable
fun PenguinDropdownButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = SurfaceShape,
        color = if (enabled) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .height(DdButtonHeight)
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = PenguinIcons.DropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(IconSizeSm),
            )
        }
    }
}

/**
 * §5 `.seg` segmented pill — min-h 48, group border 1 outline r-full, divider 1px;
 * selected: quiet secondary-container / on-secondary-container; unselected: transparent / muted.
 */
@Composable
fun SegmentedPill(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = PillShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.heightIn(min = SegmentedMinHeight),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            options.forEachIndexed { i, option ->
                if (i > 0) {
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(SegmentedMinHeight)
                            .background(MaterialTheme.colorScheme.outline),
                    )
                }
                val selected = i == selectedIndex
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SegmentedMinHeight)
                        .background(
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                            shape = PillShape,
                        )
                        // 16.3: selectable + Role.RadioButton — screen reader ko SELECTED state
                        // announce hota hai (§14 "state descriptions for toggles"); plain clickable
                        // sirf "button" bolta tha, selected/unselected nahi.
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onSelect(i) },
                        ),
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Row content shared by both plain and swipeable variants — single source of
 * truth so tap behavior/typography never diverge.
 */
@Composable
private fun SessionRowContent(
    session: Session,
    onClick: () -> Unit,
    flat: Boolean,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HistoryRowMinHeight),
        shape = SurfaceShape,
        color = if (flat) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = if (flat) 0.dp else com.penguiniq.ai.ui.theme.E1,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = if (onDelete != null) 4.dp else 16.dp, bottom = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val context = listOfNotNull(session.subject, session.chapter)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (context.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = context,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = fmtDate(session.ts),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = PenguinIcons.Delete,
                        contentDescription = stringResource(R.string.pg_delete_session_desc, session.title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionRow(
    session: Session,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    flat: Boolean = false,
    onDelete: (() -> Unit)? = null,
) {
    // Plain variant (drawer, gallery, previews): zero behavior change —
    // identical modifier chain + Surface as before the swipe work.
    if (onDelete == null) {
        SessionRowContent(
            session = session,
            onClick = onClick,
            flat = flat,
            modifier = modifier,
        )
        return
    }
    // Swipeable variant (History only): right→left swipe reveals the delete
    // affordance and, past threshold, requests the Phase 10 confirmation
    // dialog (the actual delete happens only on dialog confirm). Returning
    // false snaps the row back so Cancel restores it exactly. M3
    // SwipeToDismissBox owns the gesture (anchored-drag, coexists with the
    // parent verticalScroll — this is why the hand-rolled
    // combinedClickable/pointerInput long-press never fired: vertical scroll
    // won the gesture race).
    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.35f },
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
            }
            false
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HistoryRowMinHeight),
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true, // right → left reveals delete
        backgroundContent = {
            // The red affordance renders ONLY while a swipe is in progress.
            // (M3 always composes backgroundContent — and History rows are
            // flat/transparent, so an unconditional red box bled through at
            // rest. Gating on Settled keeps the resting row pixel-identical
            // to the plain variant.)
            if (dismissState.dismissDirection != SwipeToDismissBoxValue.Settled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = SurfaceShape,
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        imageVector = PenguinIcons.Delete,
                        contentDescription = stringResource(R.string.pg_delete_desc),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
    ) {
        SessionRowContent(
            session = session,
            onClick = onClick,
            flat = flat,
            onDelete = onDelete,
        )
    }
}

@Preview(name = "Buttons — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ButtonsDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            PenguinPrimaryButton("Get Started", onClick = {})
            PenguinPrimaryButton("Disabled", onClick = {}, enabled = false)
            PenguinTertiaryButton("Generate Exercise", onClick = {}, enabled = false)
            PenguinTertiaryButton("Generate Exercise", onClick = {}, busy = true)
            PenguinOutlineButton("Outline", onClick = {})
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PenguinDropdownButton("Select Subject", onClick = {}, modifier = Modifier.weight(1f))
                PenguinDropdownButton("Select Chapter", onClick = {}, enabled = false, modifier = Modifier.weight(1f))
            }
            SegmentedPill(listOf("English", "Hinglish"), 0, {})
            SessionRow(
                session = Session("s1", Tool.ANSWER, "Explain Ohm's law with derivation", System.currentTimeMillis(), "Physics", "Optics"),
                onClick = {},
            )
        }
    }
}

@Preview(name = "Buttons — Light (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ButtonsLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            PenguinPrimaryButton("Get Started", onClick = {})
            PenguinTertiaryButton("Generate Exercise", onClick = {}, busy = true)
            SegmentedPill(listOf("Light", "Dark", "System"), 2, {})
        }
    }
}
