package com.penguiniq.ai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.ReaderMaxWidthDp
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * FilterRow (frontend.md §3.3; roadmap 10.1) — Row(gap 12, padding 8/16/12):
 *   "Subject" label + dd-btn                 → opens subject PickerSheet
 *   "Chapter (· optional)" label + dd-btn    → opens chapter PickerSheet,
 *       disabled (opacity .45) until a subject is chosen.
 * flex-1 both (chapter takes equal width via weight).
 */
@Composable
fun FilterRow(
    subject: String?,
    chapter: String?,
    onOpenSubjectPicker: () -> Unit,
    onOpenChapterPicker: () -> Unit,
    modifier: Modifier = Modifier,
    chapterOptional: Boolean = true,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = ReaderMaxWidthDp)
                .fillMaxWidth()
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(S3)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Subject",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    PenguinDropdownButton(
                        label = subject ?: "Choose subject",
                        onClick = onOpenSubjectPicker,
                        contentDescription = "Subject: " + (subject ?: "not selected"),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (chapterOptional) "Chapter · optional" else "Chapter",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    PenguinDropdownButton(
                        label = chapter ?: "Choose chapter",
                        onClick = onOpenChapterPicker,
                        enabled = subject != null, // chapter disabled until subject (§3.3)
                        contentDescription = if (chapterOptional) {
                            "Chapter, optional: " + (chapter ?: "not selected")
                        } else {
                            "Chapter: " + (chapter ?: "not selected")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Preview(name = "FilterRow — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun FilterRowDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        FilterRow(
            subject = null,
            chapter = null,
            onOpenSubjectPicker = {},
            onOpenChapterPicker = {},
        )
    }
}

@Preview(name = "FilterRow — selected, Light", showBackground = true, widthDp = 360, heightDp = 120)
@Composable
private fun FilterRowSelectedPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        FilterRow(
            subject = "Physics",
            chapter = "Optics",
            onOpenSubjectPicker = {},
            onOpenChapterPicker = {},
        )
    }
}
