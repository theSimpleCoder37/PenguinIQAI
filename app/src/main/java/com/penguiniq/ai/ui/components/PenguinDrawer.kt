package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.R
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.fmtDate
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.theme.IconSizeSm
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.S1
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.S4
import com.penguiniq.ai.ui.theme.S5
import com.penguiniq.ai.ui.theme.SmallCardShape
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.drawerWidthDp

/*
 * Navigation drawer — Phase 2.
 *
 * A flush-left raised panel with 28 dp right corners, the app badge, tonal
 * tool icons, compact session cards and two clear footer destinations. Width
 * limits and the swipe/back behaviour are unchanged.
 */
@Composable
fun PenguinDrawer(
    sessionsByTool: Map<Tool, List<Session>>,
    klass: String? = null,
    onOpenHistory: (Tool) -> Unit,
    onResume: (Tool, String) -> Unit,
    onOpenInfo: (DrawerLink) -> Unit,
    onClose: () -> Unit,
    drawerState: androidx.compose.material3.DrawerState,
    gesturesEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    ModalNavigationDrawer(
        drawerContent = {
            ModalDrawerSheet(
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                drawerTonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier
                    .statusBarsPadding()
                    .width(drawerWidthDp(LocalConfiguration.current.screenWidthDp).dp)
                    .fillMaxHeight()
                    .padding(top = 8.dp, bottom = 8.dp),
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .weight(1f),
                ) {
                    DrawerHeader(klass = klass, onClose = onClose)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DrawerBody(
                        sessionsByTool = sessionsByTool,
                        onOpenHistory = onOpenHistory,
                        onResume = onResume,
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = S4),
                    )
                    DrawerFooter(onOpenInfo = onOpenInfo)
                }
            }
        },
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        scrimColor = MaterialTheme.colorScheme.scrim,
        modifier = modifier,
    ) {
        content()
    }
}

enum class DrawerLink { ABOUT, HELP }

@Composable
private fun DrawerHeader(klass: String?, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = S5, top = S4, end = S2, bottom = S4),
    ) {
        Image(
            painter = painterResource(R.drawable.penguin_logo_badge),
            contentDescription = null,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.width(S3))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (klass != null) {
                    (if (klass.startsWith("Class")) klass else "Class $klass") + " · HSC Science"
                } else {
                    stringResource(R.string.pg_drawer_setup_pending)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        PenguinIconButton(
            icon = PenguinIcons.ChevronLeft,
            contentDescription = stringResource(R.string.pg_drawer_close),
            onClick = onClose,
        )
    }
}

@Composable
private fun ColumnScope.DrawerBody(
    sessionsByTool: Map<Tool, List<Session>>,
    onOpenHistory: (Tool) -> Unit,
    onResume: (Tool, String) -> Unit,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = S3, vertical = S3),
        verticalArrangement = Arrangement.spacedBy(S2),
    ) {
        Tool.entries.forEach { tool ->
            DrawerHeading(tool, onClick = { onOpenHistory(tool) })
            val recent = (sessionsByTool[tool] ?: emptyList())
                .sortedByDescending { it.ts }
                .take(3)
            if (recent.isEmpty()) {
                Text(
                    text = stringResource(R.string.pg_drawer_no_sessions),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = S2, bottom = S2),
                )
            } else {
                recent.forEach { session ->
                    DrawerSessionRow(session, onClick = { onResume(tool, session.id) })
                }
            }
            Spacer(Modifier.height(S2))
        }
    }
}

@Composable
private fun DrawerFooter(onOpenInfo: (DrawerLink) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(S2),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = S4, vertical = S3),
    ) {
        PenguinOutlineButton(
            text = stringResource(R.string.pg_drawer_about),
            onClick = { onOpenInfo(DrawerLink.ABOUT) },
            leadingIcon = PenguinIcons.Sparkle,
            modifier = Modifier.weight(1f),
        )
        PenguinOutlineButton(
            text = stringResource(R.string.pg_drawer_help),
            onClick = { onOpenInfo(DrawerLink.HELP) },
            leadingIcon = PenguinIcons.Answer,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DrawerHeading(tool: Tool, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = SmallCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { contentDescription = toolLabel(tool.id) + " history" },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = S2, vertical = S1),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = toolIcon(tool),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.width(S2))
            Text(
                text = toolLabel(tool.id),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = PenguinIcons.ArrowFwd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(IconSizeSm),
            )
        }
    }
}

@Composable
private fun DrawerSessionRow(session: Session, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = SmallCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = S3, vertical = 11.dp)) {
            Text(
                text = session.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = fmtDate(session.ts),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(name = "Drawer — tablet (800×1280) Dark", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun DrawerTabletDarkPreview() {
    PenguinIQTheme(themePref = ThemePref.DARK) {
        PenguinDrawer(
            sessionsByTool = emptyMap(),
            onOpenHistory = {},
            onResume = { _, _ -> },
            onOpenInfo = {},
            onClose = {},
            drawerState = rememberDrawerState(initialValue = DrawerValue.Open),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {}
        }
    }
}

@Preview(name = "Drawer — tablet (800×1280) Light", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun DrawerTabletLightPreview() {
    PenguinIQTheme(themePref = ThemePref.LIGHT) {
        PenguinDrawer(
            sessionsByTool = emptyMap(),
            onOpenHistory = {},
            onResume = { _, _ -> },
            onOpenInfo = {},
            onClose = {},
            drawerState = rememberDrawerState(initialValue = DrawerValue.Open),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {}
        }
    }
}
