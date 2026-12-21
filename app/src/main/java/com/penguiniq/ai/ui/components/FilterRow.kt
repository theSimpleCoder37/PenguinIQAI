package com.penguiniq.ai.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.penguiniq.ai.R
import com.penguiniq.ai.ui.theme.CompactMaxWidthDp
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.ReaderMaxWidthDp
import com.penguiniq.ai.ui.theme.S1
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.S4
import com.penguiniq.ai.ui.theme.SelectorChipHeight
import com.penguiniq.ai.ui.theme.SelectorChipShape
import com.penguiniq.ai.ui.theme.SelectorChipTouchMinHeight
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.selectorChipMaxWidthDp
import kotlin.math.roundToInt

/*
 * Phase 18.12 — compact selector row.
 *
 * Two independent chips, both always visible: Subject and Chapter. The chip shows only the
 * current value (or its empty state); the old floating captions are gone. The visible control is
 * a 32 dp filled 12 dp chip (not a nav pill), while the whole 48 dp box is tappable. Press
 * feedback is confined to the visible chip, so the 48 dp rectangle never flashes. A compact phone
 * caps each chip at 45% of the row so two caps plus the 8 dp gap always fit; a wide tablet gets
 * 55%. Long real chapter names ellipsize inside the cap, and TalkBack still receives the full value.
 *
 * The existing PickerSheet (search + scroll) remains the menu for both chips; no new popup.
 */
@Composable
fun FilterRow(
    subject: String?,
    chapter: String?,
    onOpenSubjectPicker: () -> Unit,
    onOpenChapterPicker: () -> Unit,
    modifier: Modifier = Modifier,
    chapterOptional: Boolean = true,
    // H: one-time coach mark shown below the pills.
    coachText: String? = null,
    onCoachDismiss: () -> Unit = {},
) {
    // Owner QA (2026-12-09): this was a Box with the coach bubble as a second
    // child — the bubble stacked ON TOP of the selector pills and hid them.
    // A Column keeps the pills visible with the coach mark below them.
    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth()
                .padding(start = S4, top = S2, end = S4, bottom = S2),
        ) {
            val compact = LocalConfiguration.current.screenWidthDp < CompactMaxWidthDp
            val maxChipWidth = selectorChipMaxWidthDp(maxWidth.value.roundToInt(), compact).dp
            // Owner QA (2026-12-09): the chips hug the left edge and the row
            // looks unbalanced on wide screens. Centre the row as a group:
            // when both chips fit, the Box centres their combined width; when
            // they do not fit, the Row caps at the container width and still
            // scrolls from the start edge.
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(S2),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                SelectorChip(
                    text = selectorChipLabel(subject, isChapter = false, chapterOptional = true),
                    contentDescription = selectorChipDescription(
                        value = subject,
                        isChapter = false,
                        chapterOptional = true,
                    ),
                    maxWidth = maxChipWidth,
                    onOpen = onOpenSubjectPicker,
                )
                SelectorChip(
                    text = selectorChipLabel(chapter, isChapter = true, chapterOptional = chapterOptional),
                    contentDescription = selectorChipDescription(
                        value = chapter,
                        isChapter = true,
                        chapterOptional = chapterOptional,
                        enabled = subject != null,
                    ),
                    maxWidth = maxChipWidth,
                    enabled = subject != null,
                    onOpen = onOpenChapterPicker,
                )
              }
            }
        }
        if (coachText != null) {
            // Same centring + width cap the pills row uses.
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                CoachBubble(
                    text = coachText,
                    onDismiss = onCoachDismiss,
                    modifier = Modifier
                        .widthIn(max = ReaderMaxWidthDp)
                        .padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SelectorChip(
    text: String,
    contentDescription: String,
    maxWidth: Dp,
    onOpen: () -> Unit,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val outline = MaterialTheme.colorScheme.outline

    // Filled form-control chip, not a nav pill: 12 dp shape + tinted neutral fill.
    // Press feedback is a color change INSIDE the visible chip only. A default
    // ripple would paint the outer 48 dp rectangle and expose the touch target.
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainer
            pressed -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        label = "selector-chip-container",
    )
    val borderColor = when {
        !enabled -> outline.copy(alpha = 0.45f)
        pressed -> MaterialTheme.colorScheme.primary
        else -> outline
    }
    // Disabled Chapter keeps AA text; only the fill/border recede.
    val textColor = if (enabled) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurfaceVariant
    val caretColor = if (enabled && pressed) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant
    val textMaxWidth = (maxWidth - 46.dp).coerceAtLeast(0.dp)

    val changeLabel = stringResource(R.string.pg_filter_change)
    Box(
        modifier = Modifier
            .heightIn(min = SelectorChipTouchMinHeight)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onOpen,
            )
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
                role = Role.Button
                if (enabled) {
                    onClick(label = changeLabel) {
                        onOpen()
                        true
                    }
                } else {
                    disabled()
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            shape = SelectorChipShape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .widthIn(max = maxWidth)
                .heightIn(min = SelectorChipHeight),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = S3, vertical = 6.dp),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = textMaxWidth),
                )
                Spacer(Modifier.width(S1))
                Icon(
                    imageVector = PenguinIcons.DropDown,
                    contentDescription = null,
                    tint = caretColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Preview(name = "FilterRow — empty (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun FilterRowEmptyPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        FilterRow(
            subject = null,
            chapter = null,
            onOpenSubjectPicker = {},
            onOpenChapterPicker = {},
        )
    }
}

@Preview(name = "FilterRow — long chapter (800×120)", showBackground = true, widthDp = 800, heightDp = 120)
@Composable
private fun FilterRowLongPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        FilterRow(
            subject = "Chemistry",
            chapter = "Electromagnetic Waves and Communication System",
            onOpenSubjectPicker = {},
            onOpenChapterPicker = {},
        )
    }
}

@Preview(name = "FilterRow — required chapter (360×120)", showBackground = true, widthDp = 360, heightDp = 120)
@Composable
private fun FilterRowRequiredPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        FilterRow(
            subject = "Physics",
            chapter = null,
            onOpenSubjectPicker = {},
            onOpenChapterPicker = {},
            chapterOptional = false,
        )
    }
}
