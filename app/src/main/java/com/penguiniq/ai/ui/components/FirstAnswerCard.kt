package com.penguiniq.ai.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.IconSizeSm
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.SurfaceShape

/*
 * Production pass F — the first-answer moment (redesigned after owner device
 * QA, 2026-12-09).
 *
 * The original card was a two-line banner with its own heading; on device it
 * sat between the answer footer and the composer like a system notice and
 * crowded the composer. This version is a single compact row: a small book
 * glyph, one sentence, and a dismiss icon. It still appears once, directly
 * below the first settled answer and above its source row, and still teaches
 * the tap-a-source action — it just takes one line to do it.
 *
 * Dismissal: the close icon or the student's first citation tap — either
 * persists the seen flag forever.
 */

@Composable
fun FirstAnswerCard(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardDescription = stringResource(R.string.pg_first_answer_title) + ". " +
        stringResource(R.string.pg_first_answer_body)
    Surface(
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = E1,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = cardDescription
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = S3, top = S2, end = S2, bottom = S2),
        ) {
            Icon(
                imageVector = PenguinIcons.MenuBook,
                contentDescription = null, // decorative; the text carries the meaning
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(IconSizeSm),
            )
            Spacer(Modifier.width(S2))
            Text(
                text = stringResource(R.string.pg_first_answer_title) + ". " +
                    stringResource(R.string.pg_first_answer_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            PenguinIconButton(
                icon = PenguinIcons.Close,
                contentDescription = stringResource(R.string.pg_first_answer_dismiss),
                onClick = onClose,
                small = true,
            )
        }
    }
}
