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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.penguiniq.ai.data.searchChapters
import com.penguiniq.ai.data.searchSubjects
import com.penguiniq.ai.net.isValidApiKeyFormat
import com.penguiniq.ai.ui.state.ApiKeySaveState
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.PillShape
import com.penguiniq.ai.ui.theme.SheetTopShape
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * Bottom sheets (frontend.md §3.7–3.9; roadmap 7.2–7.4).
 * Shared geometry: handle 36×4 r-full, max-h 78%, top shared surface radius, e2, 250 ms slide;
 * persist-on-change (no save button). Body column: gap 16, padding 12/24/32.
 */

/**
 * Batch 4B (#17): made `internal` so CitationDetailSheet can reuse the same
 * geometry (78% cap, top shape, drag handle, tablet centering) without
 * duplicating the layout. No behavior change for existing callers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetScaffold(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Batch 5A fix: when true, the sheet body scrolls vertically inside the
     * 78 % viewport cap. Default true so SettingsSheet / InfoSheet /
     * CitationDetailSheet — whose content can exceed the cap on landscape
     * tablets — keep every row reachable. PickerSheet passes false because
     * its list owns its own verticalScroll and the nested-scroll crash
     * guard (see SheetBody comment) must stay intact.
     */
    scrollable: Boolean = true,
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
                shape = PillShape,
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
                    // Batch 5A fix: scrollable is opt-in. Default true so tall
                    // content (Settings + usage card on a landscape tablet,
                    // extra-long Info / Citation) is always fully reachable.
                    // PickerSheet passes false — its list owns verticalScroll
                    // and nested same-direction scroll crashes Compose. Order
                    // matters: heightIn caps the outer container at 78 %, then
                    // verticalScroll turns that capped area into a viewport;
                    // children still measure unbounded so scrolling works.
                    .heightIn(
                        max = (LocalConfiguration.current.screenHeightDp *
                            com.penguiniq.ai.ui.theme.SheetMaxHeightFraction).dp,
                    )
                    .then(
                        if (scrollable) {
                            Modifier.verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                        },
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

/*
 * Batch 5A — daily usage section (below Test Connection in the Settings
 * sheet). Two rounded progress bars, one per model. Whole section hides
 * when usage is null (Flow hasn't emitted yet) or when a limit is bogus.
 * Counts show with thousands separators so "1,000" doesn't read as "1000"
 * in a cramped line; the bar clamps to 100 % but the LABEL stays honest
 * when a burst of retries pushes the count past the daily limit.
 */

@Composable
private fun UsageBar(
    count: Int,
    limit: Int,
    modifier: Modifier = Modifier,
) {
    val safeLimit = limit.coerceAtLeast(1)
    val fraction = (count.toFloat() / safeLimit).coerceIn(0f, 1f)
    val fillColor = if (fraction >= 0.80f) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, PillShape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(8.dp)
                .background(fillColor, PillShape),
        )
    }
}

@Composable
private fun UsageRowEnhanced(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String,
    count: Int,
    limit: Int,
    leftText: String,
) {
    val safeLimit = limit.coerceAtLeast(1)
    val fraction = (count.toFloat() / safeLimit).coerceIn(0f, 1f)
    val percentage = (fraction * 100).toInt()
    val fillColor = if (fraction >= 0.80f) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fillColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "$percentage%",
                style = MaterialTheme.typography.labelLarge,
                color = fillColor,
            )
        }
        UsageBar(count = count, limit = limit)
        Text(
            text = "%,d of %,d · $leftText".format(count, limit),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Usage warning severity — drives both banner color and copy. */
private enum class WarnLevel { NORMAL, LOW, CRITICAL, FULL }

private fun warnLevelFor(percentage: Int): WarnLevel = when {
    percentage >= 100 -> WarnLevel.FULL
    percentage >= 95 -> WarnLevel.CRITICAL
    percentage >= 80 -> WarnLevel.LOW
    else -> WarnLevel.NORMAL
}

/**
 * Batch 5A: contextual warning banner shown above the usage card when either
 * counter crosses 80%. Color:
 *   LOW      -> secondaryContainer (amber); informational "Heads up"
 *   CRITICAL -> errorContainer (red);      "Almost out"
 *   FULL     -> errorContainer (red);      "Daily limit reached"
 * Copy names the specific counter(s) running low so the user knows what to do.
 */
@Composable
private fun UsageWarningBanner(
    genLevel: WarnLevel,
    embLevel: WarnLevel,
    genLeft: Int,
    embLeft: Int,
    resetLabel: String,
) {
    val maxLevel = if (genLevel.ordinal >= embLevel.ordinal) genLevel else embLevel
    if (maxLevel == WarnLevel.NORMAL) return

    val isLow = maxLevel == WarnLevel.LOW
    val container = if (isLow) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.errorContainer
    val onContainer = if (isLow) MaterialTheme.colorScheme.onSecondaryContainer
                      else MaterialTheme.colorScheme.onErrorContainer
    val resetSuffix = if (resetLabel.isNotEmpty()) " $resetLabel." else ""

    val (title, body) = when {
        genLevel == WarnLevel.FULL && embLevel == WarnLevel.FULL ->
            "Daily limit reached" to
                "Both Generation and Embedding quotas are used up.$resetSuffix"
        genLevel == WarnLevel.FULL ->
            "Generation limit reached" to
                "Answer and Exercise generation will fail until reset.$resetSuffix"
        embLevel == WarnLevel.FULL ->
            "Embedding limit reached" to
                "New questions can't retrieve textbook sources until reset.$resetSuffix"
        maxLevel == WarnLevel.CRITICAL -> {
            val which = when {
                genLevel == WarnLevel.CRITICAL && embLevel == WarnLevel.CRITICAL ->
                    "both quotas"
                genLevel == WarnLevel.CRITICAL -> "Generation ($genLeft left)"
                else -> "Embedding ($embLeft left)"
            }
            "Almost out" to "Only $which remaining.$resetSuffix"
        }
        else -> {
            val which = when {
                genLevel == WarnLevel.LOW && embLevel == WarnLevel.LOW ->
                    "Both quotas are running low"
                genLevel == WarnLevel.LOW -> "Generation is running low ($genLeft left)"
                else -> "Embedding is running low ($embLeft left)"
            }
            "Heads up" to "$which.$resetSuffix"
        }
    }

    Surface(
        shape = SurfaceShape,
        color = container,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            androidx.compose.material3.Icon(
                imageVector = PenguinIcons.Warning,
                contentDescription = null,
                tint = onContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = onContainer,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.labelSmall,
                    color = onContainer,
                )
            }
        }
    }
}

@Composable
private fun UsageSection(
    usage: com.penguiniq.ai.net.DailyUsage?,
    generationLimit: Int,
    embeddingLimit: Int,
) {
    if (usage == null) return
    if (generationLimit <= 0 || embeddingLimit <= 0) return

    // Batch 5A: initialise reset label synchronously so there is no flash of
    // empty text on first frame; LaunchedEffect refreshes once per minute.
    var resetLabel by remember {
        mutableStateOf(
            com.penguiniq.ai.net.UsageCalculator.formatResetLabel(
                com.penguiniq.ai.net.UsageCalculator().secondsUntilReset(),
            ),
        )
    }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            resetLabel = com.penguiniq.ai.net.UsageCalculator.formatResetLabel(
                com.penguiniq.ai.net.UsageCalculator().secondsUntilReset(),
            )
        }
    }

    val genLeft = (generationLimit - usage.generationCount).coerceAtLeast(0)
    val embLeft = (embeddingLimit - usage.embeddingCount).coerceAtLeast(0)
    // Batch 5A fix: the honest "questions remaining today" is whichever quota
    // exhausts FIRST, not embed-only math. Generation = 1 call/question.
    // Embedding = worst-case 2 calls/question (standalone query embed, plus
    // the anchor-assist embed for a follow-up). Reporting only embLeft/2
    // over-reported the budget whenever Generation was the real bottleneck
    // (e.g. 47/500 gen + 12/1000 emb used: embed math said "~494 left" but
    // Generation actually caps at 453). Compute both, take the min, and name
    // the binding limit so the user understands WHY they're limited.
    val questionsByGen = genLeft
    val questionsByEmb = embLeft / 2
    val questionsLeft = minOf(questionsByGen, questionsByEmb)
    val limitedByGeneration = questionsByGen <= questionsByEmb
    val genPct = (usage.generationCount.toFloat() / generationLimit * 100).toInt()
    val embPct = (usage.embeddingCount.toFloat() / embeddingLimit * 100).toInt()
    val genLevel = warnLevelFor(genPct)
    val embLevel = warnLevelFor(embPct)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Warning banner (auto-hides at NORMAL)
        UsageWarningBanner(
            genLevel = genLevel,
            embLevel = embLevel,
            genLeft = genLeft,
            embLeft = embLeft,
            resetLabel = resetLabel,
        )

        // Main usage card — subtle surfaceContainer so it reads as a group
        Surface(
            shape = SurfaceShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                // Header: title + reset countdown
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Today's Gemini usage",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = resetLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Hairline divider under the header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
                UsageRowEnhanced(
                    icon = PenguinIcons.Bolt,
                    label = "Generation",
                    subtitle = "flash-lite",
                    count = usage.generationCount,
                    limit = generationLimit,
                    leftText = "%,d left".format(genLeft),
                )
                UsageRowEnhanced(
                    icon = PenguinIcons.MenuBook,
                    label = "Embedding",
                    subtitle = "textbook retrieval",
                    count = usage.embeddingCount,
                    limit = embeddingLimit,
                    // Honest raw embed count. The combined "questions today"
                    // figure is reported once below, not double-counted here.
                    leftText = "%,d left".format(embLeft),
                )
                // Batch 5A fix: honest combined budget — whichever limit
                // binds, named explicitly, so the user sees the real answer
                // to "how many more questions can I ask today?" instead of a
                // misleading embed-only figure.
                Text(
                    text = "≈ %,d more questions today · limited by %s".format(
                        questionsLeft,
                        if (limitedByGeneration) "Generation" else "Embedding",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Daily limit resets around 1 PM IST",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * §3.7 SettingsSheet — Class dd (anchored dropdown inside the sheet; Class 12th
 * disabled + "coming soon"), API key box (mask/eye, focus border primary),
 * Theme segment, key link. Persists (debounced) via the passed callbacks.
 * When !isSetup, shows "Welcome" framing instead of usage/theme options.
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
    welcome: Boolean = false,
    keySaveState: ApiKeySaveState = ApiKeySaveState.Idle,
    connectionTest: com.penguiniq.ai.ui.state.ConnectionTestState? = null,
    onTestConnection: () -> Unit = {},
    // Batch 5A: per-model daily usage. All three default so every existing
    // call site (previews, tests) keeps compiling; only RootShell passes real
    // values. Section auto-hides when usage is null (Flow not yet emitted).
    dailyUsage: com.penguiniq.ai.net.DailyUsage? = null,
    generationLimit: Int = 500,
    embeddingLimit: Int = 1000,
) {
    var focused by remember { mutableStateOf(false) }

    val uriHandler = LocalUriHandler.current

    SheetScaffold(
        title = if (welcome) "Welcome to PenguinIQ AI" else "Settings",
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        // First-run welcome: explain the promise before asking for credentials.
        if (welcome) {
            Text(
                text = "Clear, exam-ready help for Class 11 Science — grounded in your HSC textbook.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Ask a question, build a practice set, or talk an idea through with Learner Buddy.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (!isSetup) {
            Text(
                text = "Add a valid key and choose your class to start studying.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Class field — dd-btn opens the CLASS dropdown anchored inside the sheet
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FieldLabel("Class")
            Box {
                PenguinDropdownButton(
                    label = klass ?: "Choose class",
                    onClick = onOpenClassMenu,
                    contentDescription = "Class: " + (klass ?: "not selected"),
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
                                PenguinMenuItem(
                                    "Class 11",
                                    note = "HSC Science",
                                    enabled = true,
                                ) { onPickClass("Class 11") },
                                PenguinMenuItem(
                                    "Class 12",
                                    note = "Coming soon",
                                    enabled = false,
                                ) {},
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
                shape = SurfaceShape,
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
                        .onFocusChanged { focused = it.isFocused },
                    )
                    PenguinIconButton(
                        icon = if (showKey) PenguinIcons.Eye else PenguinIcons.EyeOff,
                        contentDescription = if (showKey) "Hide key" else "Show key",
                        onClick = onToggleEye,
                    )
                }
            }
            Text(
                text = "Encrypted on this device. It is sent only to Google's Gemini API to generate your answers.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (apiKey.isNotBlank() || keySaveState == ApiKeySaveState.Failed) {
                val statusText = when (keySaveState) {
                    ApiKeySaveState.Saving -> "Saving…"
                    ApiKeySaveState.Saved -> "Saved on this device"
                    ApiKeySaveState.Failed -> "Couldn't update the saved key. Try again."
                    ApiKeySaveState.Idle -> ""
                }
                if (statusText.isNotEmpty()) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (keySaveState == ApiKeySaveState.Failed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .testTag("api_key_save_status")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            // Phase 7: Test Connection — secondary button exactly below the key
            // field (existing outline style + tokens; no new design). Disabled
            // while the field is blank or a test is already running.
            val testing = connectionTest?.running == true
            PenguinOutlineButton(
                text = if (testing) "Testing…" else "Test connection",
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

        // Batch 5A: daily usage section — only rendered once setup completes
        // (no key = no usage = nothing to show). Sits between the API-key
        // section and Theme, grouped with the key that owns the quota.
        if (isSetup && !welcome) {
            UsageSection(
                usage = dailyUsage,
                generationLimit = generationLimit,
                embeddingLimit = embeddingLimit,
            )
        }

        if (!welcome) {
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
        }

        // External key help stays a full-width 48 dp target, not a tiny link.
        PenguinOutlineButton(
            text = "Get a free Gemini API key",
            onClick = { uriHandler.openUri("https://aistudio.google.com/app/apikey") },
            modifier = Modifier.fillMaxWidth(),
        )

        if (welcome) {
            Text(
                text = "Your chat and exercise history is stored in the app's local database. If Android backup is on, it may be included in your device backup.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "You can change your class, key and theme later from Settings.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PenguinPrimaryButton(
                text = "Start studying",
                onClick = onDismiss,
                enabled = isSetup,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!isSetup) {
                val keyReady = isValidApiKeyFormat(apiKey.trim())
                Text(
                    text = when {
                        klass == null && !keyReady -> "Choose a class and add your key to continue."
                        klass == null -> "Choose a class to continue."
                        else -> "Add a valid Gemini API key to continue."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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

    // UI-14: one matcher for both sheets. Chapters accept both title text and
    // the visible chapter number ("4", "chapter 4", "ch-4"), with number hits
    // ranked first; subjects keep plain text matching.
    val items: List<Pair<Int?, String>> = if (isSubject) {
        searchSubjects(Syllabus.SUBJECTS.keys, query).map { null to it }
    } else {
        searchChapters(Syllabus.SUBJECTS[subject] ?: emptyList(), query)
            .map { it.number to it.title }
    }

    // Batch 5A fix: scrollable = false — this sheet's inner list owns
    // verticalScroll and a second same-direction scroll would crash Compose.
    SheetScaffold(
        title = title,
        onDismiss = onDismiss,
        modifier = modifier,
        scrollable = false,
    ) {
        // Phase 11-Step 3: native search-dialog behavior — keyboard rises with
        // search focused on open. Only behavior change allowed in this step.
        val searchFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { searchFocus.requestFocus() }

        // search→list tightens to 12 dp; title→search keeps the scaffold's 16 dp.
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Search box — leading Search icon, trailing Clear when query non-empty
        Surface(
            shape = SurfaceShape,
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
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                this.selected = selected
                role = Role.RadioButton
            },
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
                    contentDescription = null,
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

/*
 * Batch 5A fix: regression guard for the landscape-tablet sheet. On a
 * 1280×800 tablet the sheet caps at ~624 dp; with the usage card the tall
 * Settings content overflows that cap. These previews must show a SCROLLED
 * body — every row visible / reachable — not a clipped Theme + key link.
 * The warning-states preview additionally pins the amber/red banner layout
 * at a glance, without needing 400+ real API calls on device.
 */

@Composable
private fun PreviewSettingsTabletLandscape(
    themePref: ThemePref,
    generationCount: Int,
    embeddingCount: Int,
) {
    PenguinIQTheme(themePref = themePref) {
        SettingsSheet(
            isSetup = true,
            klass = "Class 11",
            apiKey = "AIza-placeholder-key",
            themePref = themePref,
            showKey = false,
            onDismiss = {},
            onPickClass = {},
            onApiKeyChange = {},
            onToggleEye = {},
            onThemeChange = {},
            onOpenClassMenu = {},
            onDismissClassMenu = {},
            classMenuOpen = false,
            dailyUsage = com.penguiniq.ai.net.DailyUsage(
                datePt = "2026-11-14",
                generationCount = generationCount,
                embeddingCount = embeddingCount,
            ),
            generationLimit = 500,
            embeddingLimit = 1000,
        )
    }
}

@Preview(
    name = "Settings — tablet landscape (1280×800) Dark · normal",
    showBackground = true, widthDp = 1280, heightDp = 800,
)
@Composable
private fun SettingsLandscapeNormalDarkPreview() {
    PreviewSettingsTabletLandscape(
        themePref = ThemePref.DARK,
        generationCount = 47,
        embeddingCount = 120,
    )
}

@Preview(
    name = "Settings — tablet landscape (1280×800) Light · warning",
    showBackground = true, widthDp = 1280, heightDp = 800,
)
@Composable
private fun SettingsLandscapeWarningLightPreview() {
    // 430/500 = 86% → LOW (amber); 960/1000 = 96% → CRITICAL (red). Both
    // banner states visible in one preview.
    PreviewSettingsTabletLandscape(
        themePref = ThemePref.LIGHT,
        generationCount = 430,
        embeddingCount = 960,
    )
}
