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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
 * TopBar + ToolPill + IconButton variants (frontend.md §4, §5; roadmap 6.1–6.3).
 *
 * Geometry: height 64, horizontal padding 8, gap 4. Left: Menu | Back | 48 spacer.
 * Center: tool pill (stable device width 128–176, h 40, r full, border outline) | title | empty.
 * Right: optional NewChat, History, then Settings; else spacer. IconButtons 48×48 r-full,
 * pressed fill = surface-variant (ripple), disabled opacity .38.
 * On medium+ windows an extra leading inset balances the wider trailing action cluster, so
 * the pill/title sits on the window's true centre instead of the centre of the remaining slot.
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

/** §5 `.pill-select` — stable per-device width, h 40, radius full, border outline, ArrowDropDown 18. */
@Composable
fun ToolPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: androidx.compose.ui.unit.Dp,
) {
    // F-07: the visual pill remains 40 dp, but the clickable wrapper owns a
    // 48 dp tall hit area (Material minimum) so taps are not lost on the
    // transparent 4 dp above/below the border.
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
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // Centered label group: the pill keeps its stable device width
                    // (no per-label jump); short labels center instead of packing
                    // left, and only genuinely-too-long labels ellipsize.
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
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxWidth(),
    ) {
        // F5b: status-bar inset lives OUTSIDE the 64 dp Row so edge-to-edge
        // shows the app background behind the status bar while the TopBar row
        // stays exactly 64 dp (pixel parity preserved; no more icon overlap).
        Column(modifier = Modifier.statusBarsPadding()) {
        // The right cluster can be three 48 dp buttons while the left is one
        // Back. Without balancing, the weighted centre slot starts after the
        // 48 dp Back but ends before 144 dp of actions, so the pill renders
        // 48 dp left of the window centre (visible in the tablet landscape
        // screenshot). On medium+ windows, add the difference on the leading
        // side so both clusters reserve the same width; a 600 dp floor keeps
        // the compact phone pill from being squeezed to its hard minimum.
        val windowWidthDp = with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width.toDp().value.toInt()
        }
        val isWide = windowWidthDp >= CompactMaxWidthDp
        val trailingSlots = (if (showNewChat) 1 else 0) +
            (if (showHistory) 1 else 0) +
            (if (showSettings) 1 else 1) // else spacer keeps the edge stable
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
            if (leadingBalance > 0.dp) Spacer(Modifier.width(leadingBalance))

            // Center: pill | title | empty. BoxWithConstraints measures the
            // slot's REAL available width (left/right icons already placed),
            // so the pill formula respects the space actually left in the bar —
            // it can never clip the icon cluster, on any width or rotation.
            BoxWithConstraints(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                val pillWidth = toolPillWidthDp(
                    windowWidthDp,
                    maxWidth.value.toInt(),
                ).dp
                when (center) {
                    // The overlay anchor Box wraps ONLY the pill (not the whole
                    // center slot), so a Popup with alignment TopCenter centers
                    // exactly on the pill, whatever the slot width is.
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

            // Right: optional NewChat, History, then Settings; else spacer
            if (showNewChat) {
                PenguinIconButton(
                    icon = PenguinIcons.NewChat,
                    contentDescription = stringResource(R.string.pg_top_new_chat),
                    onClick = onNewChatClick,
                    enabled = newChatEnabled, // N2: pehle enabled param hi nahi tha → hamesha true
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
        // 320 dp multi-window: full Chat cluster (Back + 3 right icons).
        // The pill formula floors at 72 dp and caps by the real slot width —
        // no clipping, no special branch.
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

@Preview(name = "TopBar — large phone (412×915) Dark", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun TopBarLargeDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        // Longest label + full Chat cluster: pill stays at the 176 cap with
        // the label+arrow group centered, no ellipsis at this width.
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

@Preview(name = "TopBar — large phone (412×915) Light", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun TopBarLargeLightPreview() {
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

@Preview(name = "TopBar — tablet (800×1280) Dark", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun TopBarTabletDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        // Home config on tablet: pill at the 176 cap, "Select" centered.
        PenguinTopBar(
            onMenuClick = {},
            center = TopBarCenter.TOOL_PILL,
            tool = null,
            title = "Select",
        )
    }
}

@Preview(name = "TopBar — tablet (800×1280) Light", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun TopBarTabletLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        PenguinTopBar(
            onMenuClick = {},
            center = TopBarCenter.TOOL_PILL,
            tool = null,
            title = "Select",
        )
    }
}
