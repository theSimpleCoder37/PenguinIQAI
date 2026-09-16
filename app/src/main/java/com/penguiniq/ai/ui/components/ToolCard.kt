package com.penguiniq.ai.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.S1
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.R_LG
import com.penguiniq.ai.ui.theme.R_MD
import com.penguiniq.ai.ui.theme.IconSize

/*
 * ToolCard — a tappable tool destination card (Phase 1).
 */
@Composable
fun ToolCard(
    tool: Tool,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val descriptor = when (tool) {
        Tool.ANSWER -> "Board-exam-ready answers, step by step"
        Tool.EXERCISE -> "Practice sets with marks & diagrams"
        Tool.BUDDY -> "Explain it like a friend would"
    }

    Surface(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(R_LG),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = E1,
        modifier = modifier.heightIn(min = 72.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(S3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .padding(S2),
            ) {
                Icon(
                    imageVector = toolIcon(tool),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(IconSize),
                )
            }
            Spacer(Modifier.width(S3))
            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = toolLabel(tool.id),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(S2))
                Text(
                    text = descriptor,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
