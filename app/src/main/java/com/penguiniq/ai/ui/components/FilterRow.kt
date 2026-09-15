package com.penguiniq.ai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * FilterRow (frontend.md §3.3; roadmap 10.1) — Row(gap 12, padding 8/16/12):
 *   dd-btn "Select Subject" | subject name   → opens subject PickerSheet
 *   dd-btn "Select Chapter" | chapter name   → opens chapter PickerSheet,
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
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(S3),
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 12.dp),
    ) {
        PenguinDropdownButton(
            label = subject ?: "Select Subject",
            onClick = onOpenSubjectPicker,
            modifier = Modifier.weight(1f),
        )
        PenguinDropdownButton(
            label = chapter ?: "Select Chapter",
            onClick = onOpenChapterPicker,
            enabled = subject != null, // chapter disabled until subject (§3.3)
            modifier = Modifier.weight(1f),
        )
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
