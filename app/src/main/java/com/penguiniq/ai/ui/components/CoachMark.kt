package com.penguiniq.ai.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.IconButtonSize
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.SurfaceShape

/*
 * Production pass H (redesigned after owner device QA, 2026-12-09).
 *
 * The first version was a full-width banner with its own close button; on
 * device it read as a system notice, pushed real content down, and (in the
 * filter row) even covered the selector pills. This version is a compact,
 * tappable bubble:
 *
 *  - one short line of guidance, wraps to two lines at most on narrow phones;
 *  - the whole bubble dismisses on tap (no separate close icon to hunt for);
 *  - a small pointer icon signals "this is guidance, not content";
 *  - TalkBack gets a polite live region and an explicit dismiss action.
 *
 * Exactly three exist: subject chips (filter row), Exercise generate button,
 * Buddy reply-language chip. Each shows once per install; the seen flag
 * persists in prefs.
 */

/** Compact one-time guidance bubble. Tap anywhere to dismiss. */
@Composable
fun CoachBubble(
    text: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dismissLabel = stringResource(R.string.pg_coach_dismiss)
    Surface(
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        shadowElevation = E1,
        modifier = modifier
            .widthIn(max = 360.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = IconButtonSize)
                .clickable(
                    role = Role.Button,
                    onClickLabel = dismissLabel,
                    onClick = onDismiss,
                )
                .padding(start = S3, end = S3, top = 8.dp, bottom = 8.dp),
        ) {
            Icon(
                imageVector = PenguinIcons.Sparkle,
                contentDescription = null, // decorative; the text carries the meaning
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .size(16.dp)
                    .clearAndSetSemantics { },
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(start = S2),
            )
        }
    }
}
