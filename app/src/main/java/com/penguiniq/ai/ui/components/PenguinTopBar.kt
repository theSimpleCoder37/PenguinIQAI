package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.theme.IconButtonSize
import com.penguiniq.ai.ui.theme.IconSize
import com.penguiniq.ai.ui.theme.IconSizeSm
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.ToolPillHeight
import com.penguiniq.ai.ui.theme.ToolPillMinWidth
import com.penguiniq.ai.ui.theme.TopBarHeight

/*
 * TopBar + ToolPill + IconButton variants (frontend.md §4, §5; roadmap 6.1–6.3).
 *
 * Geometry: height 64, horizontal padding 8, gap 4. Left: Menu | Back | 48 spacer.
 * Center: tool pill (min-w 88, h 40, r full, border outline) | title | empty.
 * Right: optional NewChat then Settings; else spacer. IconButtons 48×48 r-full,
 * pressed fill = surface-variant (ripple), disabled opacity .38.
 */

/** §5 IconButton — 48×48, radius full, icon 24 (or 18 `.sm`), disabled opacity .38. */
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

/** §5 `.pill-select` — min-w 88, h 40, radius full, border outline, ArrowDropDown 18. */
@Composable
fun ToolPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pillMinWidth: androidx.compose.ui.unit.Dp = ToolPillMinWidth,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(100),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .height(ToolPillHeight)
            .widthIn(min = pillMinWidth),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // NO weight here: the label must hug its content. A weight(1f)
                // stretched the pill to fill the whole center slot (tablet
                // report: oversized pill). The center Box still centers the pill.
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = PenguinIcons.DropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(IconSizeSm),
            )
        }
    }
}

/**
 * §4 PenguinTopBar — 64 dp, padding 8, gap 4.
 * @param center pass [TopBarCenter.ToolPill], [TopBarCenter.Title] or [TopBarCenter.None].
 */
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
    newChatEnabled: Boolean = true, // 14.1: blank screen par New Chat disabled (default true = purane call-sites untouched)
    onNewChatClick: () -> Unit = {},
    showHistory: Boolean = false,
    onHistoryClick: () -> Unit = {},
    showSettings: Boolean = true,
    onSettingsClick: () -> Unit = {},
    // Phase 11-Step 2: overlay composed around the pill (pill-anchored Box)
    // so a Popup coincides with the pill's position and centers on it.
    centerOverlay: (@Composable () -> Unit)? = null,
    pillMinWidth: androidx.compose.ui.unit.Dp = ToolPillMinWidth,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxWidth(),
    ) {
        // F5b: status-bar inset lives OUTSIDE the 64 dp Row so edge-to-edge
        // shows the app background behind the status bar while the TopBar row
        // stays exactly 64 dp (pixel parity preserved; no more icon overlap).
        Column(modifier = Modifier.statusBarsPadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(TopBarHeight)
                .padding(horizontal = 8.dp),
        ) {
            // Left: Menu / Back / 48 dp spacer
            if (leftIcon != PenguinIcons.Menu && leftIcon != PenguinIcons.Back) {
                Spacer(Modifier.width(IconButtonSize))
            } else {
                PenguinIconButton(
                    icon = leftIcon,
                    contentDescription = leftContentDescription,
                    onClick = onMenuClick,
                )
            }

            // Center: pill | title | empty
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                // Phase 11-Step 2 small-screen guard: on <360 dp wide screens
                // (e.g. 320 dp multi-window) the NewChat+History+Settings cluster
                // leaves ~112 dp for the pill — below the 88 dp min + longest
                // label (~150 dp for "Exercise Maker"). The pill shrinks to 72 dp
                // min there instead of clipping; wider screens are untouched.
                val effectivePillMin = if (LocalConfiguration.current.screenWidthDp < 360) 72.dp else pillMinWidth
                when (center) {
                    // The overlay anchor Box wraps ONLY the pill (not the whole
                    // center slot), so a Popup with alignment TopCenter centers
                    // exactly on the pill, whatever the slot width is.
                    TopBarCenter.TOOL_PILL -> Box {
                        ToolPill(
                            label = tool?.let { toolLabel(it.id) }.orEmpty().ifEmpty { title },
                            onClick = onToolPillClick,
                            pillMinWidth = effectivePillMin,
                        )
                        centerOverlay?.invoke()
                    }
                    TopBarCenter.TITLE -> Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TopBarCenter.NONE -> {}
                }
            }

            // Right: optional NewChat, History, then Settings; else spacer
            if (showNewChat) {
                PenguinIconButton(
                    icon = PenguinIcons.NewChat,
                    contentDescription = "New chat",
                    onClick = onNewChatClick,
                    enabled = newChatEnabled, // N2: pehle enabled param hi nahi tha → hamesha true
                )
            }
            if (showHistory) {
                PenguinIconButton(
                    icon = PenguinIcons.History,
                    contentDescription = "History",
                    onClick = onHistoryClick,
                )
            }
            if (showSettings) {
                PenguinIconButton(
                    icon = PenguinIcons.Settings,
                    contentDescription = "Settings",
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
        // Phase 11-Step 2.5 small-screen guard: full Chat cluster
        // (NewChat+History+Settings + longest "Exercise Maker" pill) at 320 dp.
        // Decision: pill min 72 dp below 360 dp width — no clipping, no code
        // beyond the TopBar-internal guard above.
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

@Preview(name = "TopBar compact — Light (320×568)", showBackground = true, widthDp = 320, heightDp = 568)
@Composable
private fun TopBarCompactLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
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
            title = "History — Answer Maker (a very long title here)",
            showSettings = false,
        )
    }
}
