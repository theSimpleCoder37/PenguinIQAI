package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.ui.theme.IconSizeSm
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.SmallCardShape

/** One-time teaching card shown under the first settled answer. */
@Composable
fun FirstAnswerCard(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardDescription = stringResource(R.string.pg_first_answer_title) + ". " +
        stringResource(R.string.pg_first_answer_body)
    Surface(
        shape = SmallCardShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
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
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.size(32.dp),
            ) {
                androidx.compose.foundation.layout.Box(
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = PenguinIcons.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(IconSizeSm),
                    )
                }
            }
            Spacer(Modifier.width(S2))
            Text(
                text = stringResource(R.string.pg_first_answer_title) + ". " +
                    stringResource(R.string.pg_first_answer_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            PenguinIconButton(
                icon = PenguinIcons.Close,
                contentDescription = stringResource(R.string.pg_first_answer_dismiss),
                onClick = onClose,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                small = true,
            )
        }
    }
}
