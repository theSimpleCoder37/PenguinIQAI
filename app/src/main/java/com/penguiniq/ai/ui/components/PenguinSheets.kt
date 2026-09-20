package com.penguiniq.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.data.Syllabus
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.R_MD
import com.penguiniq.ai.ui.theme.SheetTopShape
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * Bottom sheets (frontend.md §3.7–3.9; roadmap 7.2–7.4).
 * Shared geometry: handle 36×4 r-full, max-h 78%, top r24, e2, 250 ms slide;
 * persist-on-change (no save button). Body column: gap 16, padding 12/24/32.
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetScaffold(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Explicit: skip the partial-expand stop for these compact sheets (F3d).
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // Token-based scrim — ScrimDark/ScrimLight via the theme (F11); the
        // hard-coded Color.Black.copy(0.5f) double-scrim in RootShell is gone.
        scrimColor = MaterialTheme.colorScheme.scrim,
        shape = SheetTopShape,
        containerColor = MaterialTheme.colorScheme.background,
        tonalElevation = com.penguiniq.ai.ui.theme.E2,
        dragHandle = {
            Surface(
                color = MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(100),
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .width(36.dp)
                    .height(4.dp),
            ) {}
        },
        modifier = modifier.fillMaxWidth(),
    ) {
        // Local body: the content Column as a scope-agnostic unit so the
        // tablet path can cap + center it without touching the sheet scope.
        @Composable
        fun SheetBody(bodyModifier: Modifier) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = bodyModifier
                    // 16.4: sheet content 78% viewport se cap (§12 "sheet max-h 78 %").
                    // NOTE: yahaan verticalScroll() bilkul NAHI lagana — PickerSheet ki
                    // list apna khud ka verticalScroll rakhti hai aur
                    // same-direction nested scroll karne se Compose
                    // IllegalStateException throw karta hai (app crash). Non-scrolling
                    // Column apne children ko BOUNDED height deta hai, isliye andar wala
                    // scroll legal rehta hai. 78% cap yahin enforce hota hai.
                    .heightIn(
                        max = (LocalConfiguration.current.screenHeightDp *
                            com.penguiniq.ai.ui.theme.SheetMaxHeightFraction).dp,
                    )
                    .padding(start = 24.dp, top = 12.dp, end = 24.dp, bottom = 32.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                content()
            }
        }
        // Fluid tablet rule: ModalBottomSheet renders in its own window → the
        // sheet background spans the full width (M3 design, kept); only the
        // inner content follows the proportional dialog rule, centered.
        // Phone path is byte-identical (fillMaxWidth, no wrapper).
        val screenWidth = LocalConfiguration.current.screenWidthDp
        if (screenWidth >= com.penguiniq.ai.ui.theme.CompactMaxWidthDp) {
            val fluidCap = com.penguiniq.ai.ui.theme.dialogContentWidthDp(screenWidth)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                SheetBody(Modifier.widthIn(max = fluidCap.dp))
            }
        } else {
            SheetBody(Modifier.fillMaxWidth())
        }
    }
}

/** Field label (t-label-small muted). */
@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * §3.7 SettingsSheet — Class dd (anchored dropdown inside the sheet; Class 12th
 * disabled + "coming soon"), API key box (mask/eye, focus border primary),
 * Theme segment, key link. Persists on change via the passed callbacks.
 * When !isSetup, shows "Welcome" framing with auto-focused key field.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    isSetup: Boolean,
    klass: String?,
    apiKey: String,
    themePref: ThemePref,
    showKey: Boolean,
    onDismiss: () -> Unit,
    onPickClass: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onToggleEye: () -> Unit,
    onThemeChange: (ThemePref) -> Unit,
    onOpenClassMenu: () -> Unit,
    onDismissClassMenu: () -> Unit, // P1: dismiss = explicit close (toggle re-open bug)
    classMenuOpen: Boolean,
    modifier: Modifier = Modifier,
    connectionTest: com.penguiniq.ai.ui.state.ConnectionTestState? = null,
    onTestConnection: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    // Auto-focus key field when in guided welcome state (!isSetup && apiKey empty)
    LaunchedEffect(isSetup, apiKey.isEmpty()) {
        if (!isSetup && apiKey.isEmpty()) {
            focusRequester.requestFocus()
        }
    }

    val uriHandler = LocalUriHandler.current

    SheetScaffold(title = if (isSetup) "Settings" else "Welcome to PenguinIQ AI", onDismiss = onDismiss, modifier = modifier) {
        // Guided header when !isSetup
        if (!isSetup) {
            Text(
                text = "Add your free Gemini API key and pick your class — done in a minute.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Class field — dd-btn opens the CLASS dropdown anchored inside the sheet
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FieldLabel("Class")
            Box {
                PenguinDropdownButton(
                    label = klass ?: "Class 11 / 12th",
                    onClick = onOpenClassMenu,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (classMenuOpen) {
                    // F4: Popup is window-level; anchor it BELOW the button by
                    // wrapping the trigger in a Box and aligning the popup to the
                    // bottom edge (Alignment.TopCenter overlapped the trigger and
                    // was clipped by the sheet's shape).
                    Column {
                        PenguinMenuPopup(
                            items = listOf(
                                PenguinMenuItem("Class 11", note = null, enabled = true) { onPickClass("Class 11") },
                                PenguinMenuItem("Class 12th", note = "coming soon", enabled = false) {},
                            ),
                            onDismiss = onDismissClassMenu, // P1: close, toggle nahi
                        )
                    }
                }
            }
        }

        // API key field — min-h 56, r12, focus border primary, eye toggle
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FieldLabel("Gemini API key")
            Surface(
                shape = RoundedCornerShape(R_MD),
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = apiKey,
                        onValueChange = onApiKeyChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        visualTransformation =
                            if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { inner ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    if (apiKey.isEmpty()) {
                                        Text(
                                            text = "Paste your key",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    inner()
                                }
                            }
                        },
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp)
                        .testTag("api_key_field") // Phase 11-Step 0: placeholder is a plain Text — tests target this tag (same pattern as chat_input)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused },
                    )
                    PenguinIconButton(
                        icon = if (showKey) PenguinIcons.Eye else PenguinIcons.EyeOff,
                        contentDescription = if (showKey) "Hide key" else "Show key",
                        onClick = onToggleEye,
                    )
                }
            }
            // Phase 7: Test Connection — secondary button exactly below the key
            // field (existing outline style + tokens; no new design). Disabled
            // while the field is blank or a test is already running.
            val testing = connectionTest?.running == true
            PenguinOutlineButton(
                text = if (testing) "Testing…" else "Test Connection",
                onClick = onTestConnection,
                enabled = apiKey.isNotBlank() && !testing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_connection_button"),
            )
            connectionTest?.message?.let { status ->
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = when (connectionTest.success) {
                        true -> MaterialTheme.colorScheme.primary
                        false -> MaterialTheme.colorScheme.error
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("test_connection_status"),
                )
            }
        }

        // Theme segment
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FieldLabel("Theme")
            SegmentedPill(
                options = listOf("Light", "Dark", "System"),
                selectedIndex = when (themePref) {
                    ThemePref.LIGHT -> 0
                    ThemePref.DARK -> 1
                    ThemePref.SYSTEM -> 2
                },
                onSelect = { i ->
                    onThemeChange(
                        when (i) {
                            0 -> ThemePref.LIGHT
                            1 -> ThemePref.DARK
                            else -> ThemePref.SYSTEM
                        },
                    )
                },
            )
        }

        // Key link (clickable)
        val url = "https://aistudio.google.com/app/apikey"
        val text = "Get your key → aistudio.google.com"
        Text(
            text = text,
            modifier = Modifier
                .clickable(onClick = { uriHandler.openUri(url) })
                .padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * §3.8 PickerSheet — search + conditional Clear, live filter, whole-subject
 * pseudo-item (non-exercise), numbered chapters, tick + primary selected.
 */
@Composable
fun PickerSheet(
    kind: com.penguiniq.ai.ui.state.PickerKind,
    query: String,
    tool: com.penguiniq.ai.data.Tool?,
    subject: String?,
    chapter: String?,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onPickSubject: (String) -> Unit,
    onPickChapter: (String?) -> Unit,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSubject = kind == com.penguiniq.ai.ui.state.PickerKind.SUBJECT
    val title = if (isSubject) "Select Subject" else "Select Chapter"
    val placeholder = if (isSubject) "Search subjects…" else "Search chapters…"

    val items: List<Pair<Int?, String>> = if (isSubject) {
        Syllabus.SUBJECTS.keys.filter {
            it.contains(query, ignoreCase = true)
        }.map { null to it }
    } else {
        (Syllabus.SUBJECTS[subject] ?: emptyList())
            .withIndex()
            .filter { it.value.contains(query, ignoreCase = true) }
            .map { it.index + 1 to it.value }
    }

    SheetScaffold(title = title, onDismiss = onDismiss, modifier = modifier) {
        // Phase 11-Step 3: native search-dialog behavior — keyboard rises with
        // search focused on open. Only behavior change allowed in this step.
        val searchFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { searchFocus.requestFocus() }

        // search→list tightens to 12 dp; title→search keeps the scaffold's 16 dp.
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Search box — leading Search icon, trailing Clear when query non-empty
        Surface(
            shape = RoundedCornerShape(R_MD),
            color = Color.Transparent,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(
                    imageVector = PenguinIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp).size(24.dp),
                )
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp).focusRequester(searchFocus),
                )
                if (query.isNotEmpty()) {
                    PenguinIconButton(
                        icon = PenguinIcons.Close,
                        contentDescription = "Clear search",
                        onClick = onClearSearch,
                        small = true,
                    )
                }
            }
        }

        // List
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            if (items.isEmpty()) {
                EmptyState(
                    caption = "Hmm...",
                    text = "No matches for \u201C$query\u201D",
                    penguinSize = 56.dp,
                    compact = true,
                )
            } else {
                // Whole-subject pseudo-item (chapter sheet, non-exercise)
                if (!isSubject && tool != com.penguiniq.ai.data.Tool.EXERCISE) {
                    PickerRow(
                        number = null,
                        name = "•  Whole subject (all chapters)",
                        selected = chapter == null,
                        onClick = { onPickChapter(null) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                }
                items.forEachIndexed { i, (number, name) ->
                    val selected = if (isSubject) name == subject else name == chapter
                    PickerRow(
                        number = number,
                        name = name,
                        selected = selected,
                        onClick = {
                            if (isSubject) onPickSubject(name) else onPickChapter(name)
                        },
                    )
                    if (i < items.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun PickerRow(
    number: Int?,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        // Phase 11-Step 3: selected row reads at a glance — subtle fill +
        // primary text + check. surfaceVariant resolves per theme (token-pure).
        color = if (selected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                else Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // 32 dp number slot (chapters) or dot slot
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(32.dp),
            ) {
                if (number != null) {
                    Text(
                        text = number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = name,
                style = if (selected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                androidx.compose.material3.Icon(
                    imageVector = PenguinIcons.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

/** §3.9 InfoSheet — About/Tutorial/Help, exact copy from data.js INFO. */
@Composable
fun InfoSheet(
    kind: com.penguiniq.ai.ui.state.InfoSheetKind,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = com.penguiniq.ai.data.MockAi.INFO[kind.name.lowercase()]
        ?: com.penguiniq.ai.data.MockAi.INFO.getValue("about")
    SheetScaffold(title = info.title, onDismiss = onDismiss, modifier = modifier) {
        Text(
            text = info.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Phase 10 — Delete confirmation dialog (History swipe-to-delete).
 * Exact copy: title "Delete this session?", body "This action cannot be
 * undone.", Cancel (dismiss) / Delete (destructive error tint). M3
 * AlertDialog on theme tokens; no new design language. State lives in
 * AppUiState.pendingDelete (survives rotation; process death dismisses
 * safely with the session intact).
 */
@Composable
fun DeleteSessionDialog(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Text(
                text = "Delete this session?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = "This action cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("delete_confirm"),
            ) {
                Text(
                    text = "Delete",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("delete_cancel"),
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.testTag("delete_dialog"),
    )
}

/*
 * Phase 11-Step 6 regression previews — picker open on a 10" tablet portrait,
 * both themes (sheet content must stay capped + centered, never edge-to-edge).
 */
@Composable
private fun PreviewPickerTablet(themePref: ThemePref) {
    PenguinIQTheme(themePref = themePref) {
        PickerSheet(
            kind = com.penguiniq.ai.ui.state.PickerKind.CHAPTER,
            query = "",
            tool = com.penguiniq.ai.data.Tool.ANSWER,
            subject = "Physics",
            chapter = null,
            onDismiss = {},
            onQueryChange = {},
            onPickSubject = {},
            onPickChapter = {},
            onClearSearch = {},
        )
    }
}

@Preview(name = "Picker — tablet (800×1280) Dark", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun PickerTabletDarkPreview() { PreviewPickerTablet(themePref = ThemePref.DARK) }

@Preview(name = "Picker — tablet (800×1280) Light", showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
private fun PickerTabletLightPreview() { PreviewPickerTablet(themePref = ThemePref.LIGHT) }
