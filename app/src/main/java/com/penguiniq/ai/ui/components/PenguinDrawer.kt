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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import androidx.compose.ui.res.stringResource
import com.penguiniq.ai.R
import com.penguiniq.ai.data.fmtDate
import com.penguiniq.ai.data.toolLabel
import com.penguiniq.ai.ui.theme.E1
import com.penguiniq.ai.ui.theme.E2
import com.penguiniq.ai.ui.theme.IconSizeSm
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.S5
import com.penguiniq.ai.ui.theme.ThemePref
import com.penguiniq.ai.ui.theme.drawerWidthDp

/*
 * Drawer (frontend.md §3.6; roadmap 7.1) — responsive width (~82 % of window,
 * clamped 260–400 dp; phone look ≈ old 296 preserved), inset 8, shared surface radius, e2, bg --bg.
 * Header "PenguinIQ AI" + ChevronLeft close; per-tool heading (→ history) +
 * last-3 session rows (→ resume); footer About/Help (→ About and Help screens).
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
                drawerShape = SurfaceShape,
                drawerContainerColor = MaterialTheme.colorScheme.background,
                drawerTonalElevation = E2,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier
                    // Sheet starts below the status bar (tablet report fix);
                    // width is responsive (~82 % clamped 260–400), remeasured
                    // on rotation/multi-window via LocalConfiguration.
                    // 8 dp padding / 1 dp border / elevation untouched.
                    .statusBarsPadding()
                    .width(drawerWidthDp(LocalConfiguration.current.screenWidthDp).dp)
                    .fillMaxHeight()
                    .padding(8.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, SurfaceShape),
            ) {
                // Content root: bottom (+ gesture sides) inset only — the top
                // inset lives on the sheet above, so no double top padding.
                // Footer (About/Help) clears the 3-button nav bar.
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .weight(1f),
                ) {
                    DrawerHeader(klass = klass, onClose = onClose)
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

/** Drawer footer destinations (About / Help / Learn real screens). */
enum class DrawerLink { ABOUT, HELP }

@Composable
private fun DrawerHeader(klass: String?, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = S5, top = S3, end = S2, bottom = S2),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (klass != null) {
                    (if (klass.startsWith("Class")) klass else "Class " + klass) + " · HSC Science"
                } else {
                    stringResource(R.string.pg_drawer_setup_pending)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            .padding(horizontal = S3, vertical = S2),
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
private fun DrawerFooter(onOpenInfo: (DrawerLink) -> Unit) {
    // Alignment fix: footer start is S2 (8 dp) + TextButton's own 16 dp
    // content padding = labels at 24 dp — exactly aligned with the header
    // title and the session-row titles (12 body margin + 12 row padding).
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = S2, end = S5, bottom = S5, top = S3),
    ) {
        listOf(
            stringResource(R.string.pg_drawer_about) to DrawerLink.ABOUT,
            stringResource(R.string.pg_drawer_help) to DrawerLink.HELP,
        ).forEach { (label, kind) ->
            TextButton(
                onClick = { onOpenInfo(kind) },
                modifier = Modifier.heightIn(min = 48.dp),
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
            .heightIn(min = 48.dp)
            .semantics { contentDescription = toolLabel(tool.id) + " history" }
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
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = E1,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(Modifier.padding(S3)) {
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
