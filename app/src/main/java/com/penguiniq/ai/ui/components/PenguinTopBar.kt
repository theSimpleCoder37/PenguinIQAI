package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.theme.CompactMaxWidthDp
import com.penguiniq.ai.ui.theme.IconButtonSize
import com.penguiniq.ai.ui.theme.IconSize
import com.penguiniq.ai.ui.theme.IconSizeSm
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.PillShape
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.ToolPillHeight
import com.penguiniq.ai.ui.theme.ToolPillTouchHeight
import com.penguiniq.ai.ui.theme.TopBarHeight
import com.penguiniq.ai.ui.theme.toolPillWidthDp

/*
 * Top bar + tool switcher pill — Phase 2.
 *
 * The tool pill is now a tonal filled control instead of a transparent outline,
 * so the current tool reads as a real selector. The bar keeps the 64 dp row and
 * the balanced tablet centring from Phase 1; the right-side icon cluster stays
 * 48 dp per action.
 */

@Composable
fun PenguinIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: androidx.compose.ui.graphics.Color? = null,
    small: Boolean = false,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(IconButtonSize),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(if (small) IconSizeSm else IconSize),
            tint = tint ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun ToolPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = modifier
            .height(ToolPillTouchHeight)
            .width(width)
            .clip(PillShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = PillShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(ToolPillHeight),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = PenguinIcons.DropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(IconSizeSm),
                )
            }
        }
    }
}

enum class TopBarCenter { TOOL_PILL, TITLE, NONE }

@Composable
fun PenguinTopBar(
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    leftIcon: ImageVector = PenguinIcons.Menu,
    leftContentDescription: String = "Menu",
    center: TopBarCenter = TopBarCenter.TOOL_PILL,
    title: String = "",
    tool: Tool? = null,
    onToolPillClick: () -> Unit = {},
    showNewChat: Boolean = false,
    newChatEnabled: Boolean = true,
    onNewChatClick: () -> Unit = {},
    showHistory: Boolean = false,
    onHistoryClick: () -> Unit = {},
    showSettings: Boolean = true,
    onSettingsClick: () -> Unit = {},
    centerOverlay: (@Composable () -> Unit)? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            val windowWidthDp = with(LocalDensity.current) {
                LocalWindowInfo.current.containerSize.width.toDp().value.toInt()
            }
            val isWide = windowWidthDp >= CompactMaxWidthDp
            val trailingSlots = (if (showNewChat) 1 else 0) +
                (if (showHistory) 1 else 0) +
                (if (showSettings) 1 else 1)
            val leadingBalance = if (isWide) {
                IconButtonSize * (trailingSlots - 1).coerceAtLeast(0).toFloat()
            } else {
                0.dp
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(TopBarHeight)
                    .padding(horizontal = 8.dp),
            ) {
                if (leftIcon != PenguinIcons.Menu && leftIcon != PenguinIcons.Back) {
                    Spacer(Modifier.width(IconButtonSize))
                } else {
                    PenguinIconButton(
                        icon = leftIcon,
                        contentDescription = leftContentDescription,
                        onClick = onMenuClick,
                    )
                }
                if (leadingBalance > 0.dp) Spacer(Modifier.width(leadingBalance))

                BoxWithConstraints(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val pillWidth = toolPillWidthDp(
                        windowWidthDp,
                        maxWidth.value.toInt(),
                    ).dp
                    when (center) {
                        TopBarCenter.TOOL_PILL -> Box {
                            ToolPill(
                                label = tool?.let { toolLabel(it.id) }.orEmpty().ifEmpty { title },
                                onClick = onToolPillClick,
                                width = pillWidth,
                            )
                            centerOverlay?.invoke()
                        }
                        TopBarCenter.TITLE -> Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        TopBarCenter.NONE -> {}
                    }
                }

                if (showNewChat) {
                    PenguinIconButton(
                        icon = PenguinIcons.NewChat,
                        contentDescription = stringResource(R.string.pg_top_new_chat),
                        onClick = onNewChatClick,
                        enabled = newChatEnabled,
                    )
                }
                if (showHistory) {
                    PenguinIconButton(
                        icon = PenguinIcons.History,
                        contentDescription = stringResource(R.string.pg_top_history),
                        onClick = onHistoryClick,
                    )
                }
                if (showSettings) {
                    PenguinIconButton(
                        icon = PenguinIcons.Settings,
                        contentDescription = stringResource(R.string.pg_top_settings),
                        onClick = onSettingsClick,
                    )
                } else {
                    Spacer(Modifier.width(IconButtonSize))
                }
            }
        }
    }
}

@Preview(name = "TopBar — Dark (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun TopBarDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        PenguinTopBar(
            onMenuClick = {},
            center = TopBarCenter.TOOL_PILL,
            tool = Tool.ANSWER,
            showNewChat = true,
        )
    }
}

@Preview(name = "TopBar compact — Dark (320×568)", showBackground = true, widthDp = 320, heightDp = 568)
@Composable
private fun TopBarCompactDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        PenguinTopBar(
            onMenuClick = {},
            leftIcon = PenguinIcons.Back,
            leftContentDescription = "Back",
            center = TopBarCenter.TOOL_PILL,
            tool = Tool.EXERCISE,
            showNewChat = true,
            showHistory = true,
        )
    }
}

@Preview(name = "TopBar — Light (360×800)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun TopBarLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        PenguinTopBar(
            onMenuClick = {},
            leftIcon = PenguinIcons.Back,
            leftContentDescription = "Back",
            center = TopBarCenter.TITLE,
            title = "History",
            showSettings = false,
        )
    }
}
