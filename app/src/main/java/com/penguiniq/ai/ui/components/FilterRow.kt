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
import androidx.compose.ui.res.stringResource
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
 * Compact selector row — Phase 2.
 *
 * Still two independent chips in one row, still capped at 45% on phones, but
 * a selected value now carries the primary tonal fill while an unselected
 * chip sits on a raised neutral surface. That makes the active subject and
 * chapter readable at a glance without adding another line of labels.
 */
@Composable
fun FilterRow(
    subject: String?,
    chapter: String?,
    onOpenSubjectPicker: () -> Unit,
    onOpenChapterPicker: () -> Unit,
    modifier: Modifier = Modifier,
    chapterOptional: Boolean = true,
    coachText: String? = null,
    onCoachDismiss: () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth()
                .padding(start = S4, top = S2, end = S4, bottom = S2),
        ) {
            val compact = LocalConfiguration.current.screenWidthDp < CompactMaxWidthDp
            val maxChipWidth = selectorChipMaxWidthDp(maxWidth.value.roundToInt(), compact).dp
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
                        hasValue = subject != null,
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
                        hasValue = chapter != null,
                        enabled = subject != null,
                        onOpen = onOpenChapterPicker,
                    )
                }
            }
        }
        if (coachText != null) {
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
    hasValue: Boolean,
    onOpen: () -> Unit,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainer
            hasValue -> MaterialTheme.colorScheme.primaryContainer
            pressed -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        label = "selector-chip-container",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.outlineVariant
            hasValue || pressed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "selector-chip-border",
    )
    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        hasValue -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val caretColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        hasValue || pressed -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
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
                modifier = Modifier.padding(horizontal = S3, vertical = 7.dp),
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

@Preview(name = "FilterRow — selected (360×800)", showBackground = true, widthDp = 360, heightDp = 160)
@Composable
private fun FilterRowSelectedPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        FilterRow(
            subject = "Chemistry",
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
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        FilterRow(
            subject = "Physics",
            chapter = null,
            onOpenSubjectPicker = {},
            onOpenChapterPicker = {},
            chapterOptional = false,
        )
    }
}
