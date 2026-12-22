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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.theme.CardPadding
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * ToolCard — Phase 2 destination card.
 *
 * Each tool keeps its own brand accent (ice cyan for Answer, aurora violet
 * for Exercise, beak amber for Buddy). The card is taller, uses a 52 dp icon
 * tile, a two-line hierarchy and a circular arrow affordance so the three
 * destinations scan as deliberate choices rather than repeated list rows.
 */
private data class ToolAccent(
    val container: Color,
    val content: Color,
)

@Composable
private fun accentFor(tool: Tool): ToolAccent = when (tool) {
    Tool.ANSWER -> ToolAccent(
        container = MaterialTheme.colorScheme.primaryContainer,
        content = MaterialTheme.colorScheme.onPrimaryContainer,
    )
    Tool.EXERCISE -> ToolAccent(
        container = MaterialTheme.colorScheme.tertiaryContainer,
        content = MaterialTheme.colorScheme.onTertiaryContainer,
    )
    Tool.BUDDY -> ToolAccent(
        container = MaterialTheme.colorScheme.secondaryContainer,
        content = MaterialTheme.colorScheme.onSecondaryContainer,
    )
}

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
    val accent = accentFor(tool)

    Surface(
        onClick = onClick,
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = E1,
        modifier = modifier.heightIn(min = 108.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CardPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = accent.container,
                modifier = Modifier.size(52.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = toolIcon(tool),
                        contentDescription = null,
                        tint = accent.content,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = toolLabel(tool.id),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = descriptor,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(S3))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(36.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = PenguinIcons.ArrowFwd,
                        contentDescription = null,
                        tint = accent.content,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Preview(name = "ToolCard — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ToolCardDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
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
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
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
