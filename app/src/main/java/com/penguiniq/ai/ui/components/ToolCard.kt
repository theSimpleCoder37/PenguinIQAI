package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.IconSize
import com.penguiniq.ai.ui.theme.IconSizeSm

/*
 * ToolCard — a tappable tool destination card (Phase 1).
 */
@Composable
fun ToolCard(
    tool: Tool,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val descriptor = stringResource(
        when (tool) {
            Tool.ANSWER -> R.string.pg_tool_answer_card
            Tool.EXERCISE -> R.string.pg_tool_exercise_card
            Tool.BUDDY -> R.string.pg_tool_buddy_card
        },
    )

    Surface(
        onClick = onClick,
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = E1,
        modifier = modifier.heightIn(min = 80.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = S3, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = toolIcon(tool),
                        contentDescription = null, // title names the destination
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(IconSize),
                    )
                }
            }
            Spacer(Modifier.width(S3))
            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = toolLabel(tool.id),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = descriptor,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(S2))
            Icon(
                imageVector = PenguinIcons.ArrowFwd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(IconSizeSm),
            )
        }
    }
}

@Preview(name = "ToolCard — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ToolCardDarkPreview() {
    PenguinIQTheme(themePref = com.penguiniq.ai.ui.theme.ThemePref.DARK) {
        Column(
            modifier = Modifier.padding(S3),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(S3),
        ) {
            ToolCard(tool = Tool.ANSWER, onClick = {})
            ToolCard(tool = Tool.EXERCISE, onClick = {})
            ToolCard(tool = Tool.BUDDY, onClick = {})
        }
    }
}

@Preview(name = "ToolCard — Light (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ToolCardLightPreview() {
    PenguinIQTheme(themePref = com.penguiniq.ai.ui.theme.ThemePref.LIGHT) {
        Column(
            modifier = Modifier.padding(S3),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(S3),
        ) {
            ToolCard(tool = Tool.ANSWER, onClick = {})
            ToolCard(tool = Tool.EXERCISE, onClick = {})
            ToolCard(tool = Tool.BUDDY, onClick = {})
        }
    }
}
