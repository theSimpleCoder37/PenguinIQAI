package com.penguiniq.ai.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.fmtDate
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.state.InfoSheetKind
import com.penguiniq.ai.ui.theme.DrawerWidth
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.E2
import com.penguiniq.ai.ui.theme.IconSizeSm
import com.penguiniq.ai.ui.theme.R_XL

/*
 * Drawer (frontend.md §3.6; roadmap 7.1) — 296 dp, inset 8, r24, e2, bg --bg.
 * Header "PenguinIQ AI" + ChevronLeft close; per-tool heading (→ history) +
 * last-3 session rows (→ resume); footer About/Tutorial/Help (→ InfoSheet).
 */
@Composable
fun PenguinDrawer(
    sessionsByTool: Map<Tool, List<Session>>,
    onOpenHistory: (Tool) -> Unit,
    onResume: (Tool, String) -> Unit,
    onOpenInfo: (InfoSheetKind) -> Unit,
    onClose: () -> Unit,
    drawerState: androidx.compose.material3.DrawerState,
    gesturesEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    ModalNavigationDrawer(
        drawerContent = {
            ModalDrawerSheet(
                drawerShape = RoundedCornerShape(R_XL),
                drawerContainerColor = MaterialTheme.colorScheme.background,
                drawerTonalElevation = E2,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier
                    // FIX (tablet report): the sheet container itself started at
                    // the screen edge, sliding under the status bar. The sheet
                    // now starts below the status bar; width / 8 dp padding /
                    // 1 dp border / elevation untouched.
                    .statusBarsPadding()
                    .width(DrawerWidth)
                    .fillMaxHeight()
                    .padding(8.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(R_XL)),
            ) {
                // Content root: bottom (+ gesture sides) inset only — the top
                // inset lives on the sheet above, so no double top padding.
                // Footer (About/Tutorial/Help) clears the 3-button nav bar.
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .weight(1f),
                ) {
                    DrawerHeader(onClose = onClose)
                    DrawerBody(
                        sessionsByTool = sessionsByTool,
                        onOpenHistory = onOpenHistory,
                        onResume = onResume,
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

@Composable
private fun DrawerHeader(onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, top = 12.dp, end = 8.dp, bottom = 8.dp),
    ) {
        Text(
            text = "PenguinIQ AI",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        PenguinIconButton(
            icon = PenguinIcons.ChevronLeft,
            contentDescription = "Close drawer",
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
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Tool.entries.forEach { tool ->
            DrawerHeading(tool, onClick = { onOpenHistory(tool) })
            val recent = (sessionsByTool[tool] ?: emptyList())
                .sortedByDescending { it.ts }
                .take(3)
            if (recent.isEmpty()) {
                Text(
                    text = "No sessions yet",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            } else {
                recent.forEach { session ->
                    DrawerSessionRow(session, onClick = { onResume(tool, session.id) })
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DrawerFooter(onOpenInfo: (InfoSheetKind) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp, top = 12.dp),
    ) {
        listOf(
            "About" to InfoSheetKind.ABOUT,
            "Tutorial" to InfoSheetKind.TUTORIAL,
            "Help" to InfoSheetKind.HELP,
        ).forEach { (label, kind) ->
            TextButton(
                onClick = { onOpenInfo(kind) },
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DrawerHeading(tool: Tool, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = toolLabel(tool.id),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = PenguinIcons.ArrowFwd,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(IconSizeSm),
        )
    }
}

@Composable
private fun DrawerSessionRow(session: Session, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = E1,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = session.title,
                style = MaterialTheme.typography.bodyMedium,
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
