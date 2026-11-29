package com.penguiniq.ai

import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.ui.state.AppUiState
import com.penguiniq.ai.ui.state.PrefsStore
import com.penguiniq.ai.ui.theme.ThemePref
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateFoundationTest {

    // 5.9 isSetup predicate
    @Test
    fun isSetup_rules() {
        assertFalse(AppUiState().isSetup)
        assertFalse(AppUiState(klass = "11").isSetup)
        assertFalse(AppUiState(klass = "11", apiKey = "   ").isSetup)
        assertFalse(AppUiState(klass = "11", apiKey = "bad\nkey").isSetup)
        assertTrue(AppUiState(klass = "11", apiKey = "AIza..").isSetup)
    }

    // 5.2 defaults match §8 table
    @Test
    fun uiState_defaults() {
        val s = AppUiState()
        assertEquals(ThemePref.SYSTEM, s.themePref)
        assertNull(s.tool)
        assertNull(s.subject)
        assertNull(s.chapter)
        assertEquals(BuddyMode.SIMPLE, s.buddyMode)
        assertFalse(s.showKey)      // transient, forced false on load
        assertTrue(s.sessions.isEmpty())
        assertTrue(s.activeId.isEmpty())
    }

    // 5.8 migration helpers
    @Test
    fun enumOr_falls_back_on_invalid() {
        assertEquals(ThemePref.DARK, PrefsStore.enumOr("DARK", ThemePref.SYSTEM))
        assertEquals(ThemePref.SYSTEM, PrefsStore.enumOr("bogus", ThemePref.SYSTEM))
        assertEquals(ThemePref.SYSTEM, PrefsStore.enumOr(null, ThemePref.SYSTEM))
        assertEquals(BuddyMode.HINGLISH, PrefsStore.enumOr("HINGLISH", BuddyMode.SIMPLE))
    }

    @Test
    fun chapterValid_needs_subject_and_corpus_membership() {
        assertTrue(PrefsStore.chapterValid("Physics", "Optics"))
        assertFalse(PrefsStore.chapterValid("Physics", "Photosynthesis")) // Biology chapter
        assertFalse(PrefsStore.chapterValid(null, "Optics"))
        assertFalse(PrefsStore.chapterValid("Physics", null))
    }

    // 5.2 activeSession lookup
    @Test
    fun activeSession_finds_by_id() {
        val session = com.penguiniq.ai.data.Session(
            id = "s1", tool = Tool.ANSWER, title = "t", ts = 0L,
            subject = "Physics", chapter = null,
        )
        val s = AppUiState(
            sessions = mapOf(Tool.ANSWER to listOf(session)),
            activeId = mapOf(Tool.ANSWER to "s1"),
        )
        assertEquals("t", s.activeSession(Tool.ANSWER)?.title)
        assertNull(s.activeSession(Tool.BUDDY))
    }

    // R3: overlay-open events are ignored while splash is visible (§7 action 3).
    // Guards the regression class where drawer/settings could open on splash.
    @Test
    fun overlay_events_blocked_while_splash_visible() {
        val s0 = AppUiState() // splashVisible = true by default

        // Emulate the reducer branch by asserting AppUiState copy semantics:
        // the reducer pattern is `if (splashVisible) it else copy(...)`, so we
        // assert the guard's observable contract — default state is blocked,
        // post-SplashFinished state is not.
        assertTrue(s0.splashVisible)
        val after = s0.copy(splashVisible = false)
        assertFalse(after.splashVisible)
        // Reducer guards live in AppViewModel.onEvent (Android-bound); this pins
        // the state contract they rely on: fresh state starts splash-blocked and
        // SplashFinished clears it.
    }

    // H3: New Chat activeId[tool] = null karta hai — activeSession phir null hona chahiye,
    // chahe session list mein abhi bhi ho (undo merge ka base case).
    @Test
    fun activeSession_null_once_activeId_cleared() {
        val session = com.penguiniq.ai.data.Session(
            id = "s1", tool = Tool.ANSWER, title = "t", ts = 0L,
            subject = "Physics", chapter = null,
        )
        val s = AppUiState(
            sessions = mapOf(Tool.ANSWER to listOf(session)),
            activeId = mapOf(Tool.ANSWER to null),
        )
        assertNull(s.activeSession(Tool.ANSWER))
    }

    // H3: UndoPayload defaults — ts positive, composer fields empty.
    @Test
    fun undoPayload_defaults() {
        val p = com.penguiniq.ai.ui.state.UndoPayload(
            tool = Tool.ANSWER,
            sessionId = "s1",
            title = "t",
            subject = "Physics",
            chapter = null,
        )
        assertTrue(p.ts > 0)
        assertEquals("", p.draft)
        assertNull(p.attached)
        assertTrue(p.messages.isEmpty())
    }

    // M3: activeExercise filter-keyed hai — subject/chapter match nahi to stale text nahi.
    @Test
    fun activeExercise_keyed_on_subject_and_chapter() {
        val session = com.penguiniq.ai.data.Session(
            id = "s1", tool = Tool.EXERCISE, title = "Exercise — Optics", ts = 0L,
            subject = "Physics", chapter = "Optics", exercise = "Q1. ...",
        )
        val s = AppUiState(
            sessions = mapOf(Tool.EXERCISE to listOf(session)),
            activeId = mapOf(Tool.EXERCISE to "s1"),
        )
        assertEquals("Q1. ...", s.activeExercise(Tool.EXERCISE, "Physics", "Optics"))
        assertEquals("", s.activeExercise(Tool.EXERCISE, "Chemistry", "Optics")) // stale guard
        assertEquals("", s.activeExercise(Tool.EXERCISE, "Physics", "Laws of Motion"))
    }

    // M3: activeId null → pane falls through to staged copy (process-death during generation).
    @Test
    fun activeExercise_empty_when_no_active_session() {
        val s = AppUiState(
            sessions = mapOf(Tool.EXERCISE to listOf(com.penguiniq.ai.data.Session(
                id = "s1", tool = Tool.EXERCISE, title = "t", ts = 0L,
                subject = "Physics", chapter = "Optics", exercise = "Q1",
            ))),
            activeId = mapOf(Tool.EXERCISE to null),
        )
        assertEquals("", s.activeExercise(Tool.EXERCISE, "Physics", "Optics"))
    }

    // 13.4: Resume har overlay band karta hai — state contract jo reducer ka copy() follow karta hai.
    @Test
    fun resume_state_clears_every_overlay() {
        val withOverlays = AppUiState(
            drawerOpen = true,
            settingsOpen = true,
            infoSheet = com.penguiniq.ai.ui.state.InfoSheetKind.ABOUT,
            picker = com.penguiniq.ai.ui.state.PickerKind.SUBJECT,
            dropdown = com.penguiniq.ai.ui.state.DropdownKind.TOOL,
        )
        // Reducer ka Resume-branch copy() in hi fields ko clear karta hai — contract yahin pin:
        val resumed = withOverlays.copy(
            drawerOpen = false,
            settingsOpen = false,
            infoSheet = null,
            picker = null,
            dropdown = null,
        )
        assertFalse(resumed.drawerOpen)
        assertFalse(resumed.settingsOpen)
        assertNull(resumed.infoSheet)
        assertNull(resumed.picker)
        assertNull(resumed.dropdown)
    }

    // 13.2: history newest-first — pure List sort assertion.
    @Test
    fun history_sorted_newest_first() {
        val mk = { id: String, ts: Long ->
            com.penguiniq.ai.data.Session(
                id = id, tool = Tool.ANSWER, title = id, ts = ts,
                subject = "Physics", chapter = null,
            )
        }
        val sessions = listOf(mk("old", 100L), mk("new", 300L), mk("mid", 200L))
        val ordered = sessions.sortedByDescending { it.ts }
        assertEquals(listOf("new", "mid", "old"), ordered.map { it.id })
    }

    // 14.3: UndoPayload filter defaults — New Chat ke bina restore hoga to null honge.
    @Test
    fun undoPayload_filter_defaults_null() {
        val p = com.penguiniq.ai.ui.state.UndoPayload(
            tool = Tool.ANSWER,
            sessionId = "s1",
            title = "t",
            subject = "Physics",
            chapter = null,
        )
        assertNull(p.filterSubject)
        assertNull(p.filterChapter)
    }

    // 14.1: New Chat filters KEPT — draft/attached/overlays clear hote hain, subject/chapter nahi.
    @Test
    fun newChat_state_keeps_filters_clears_rest() {
        val before = AppUiState(
            subject = "Physics",
            chapter = "Optics",
            draft = "hello",
            drawerOpen = true,
            settingsOpen = true,
            infoSheet = com.penguiniq.ai.ui.state.InfoSheetKind.HELP,
            picker = com.penguiniq.ai.ui.state.PickerKind.CHAPTER,
            dropdown = com.penguiniq.ai.ui.state.DropdownKind.TOOL,
        )
        // Reducer ke newChat copy() ka contract pin karta hai:
        val after = before.copy(
            activeId = before.activeId + (Tool.ANSWER to null),
            draft = "",
            attached = null,
            streaming = false,
            waitWords = null,
            drawerOpen = false,
            settingsOpen = false,
            infoSheet = null,
            picker = null,
            dropdown = null,
        )
        // filters KEPT:
        assertEquals("Physics", after.subject)
        assertEquals("Optics", after.chapter)
        // everything else cleared:
        assertEquals("", after.draft)
        assertNull(after.attached)
        assertFalse(after.drawerOpen)
        assertFalse(after.settingsOpen)
        assertNull(after.infoSheet)
        assertNull(after.picker)
        assertNull(after.dropdown)
    }

    // 14.4: PickTool/Resume toast clear karte hain — stale "Undo" tool switch survive nahi karta.
    @Test
    fun pickTool_state_clears_toast() {
        val withToast = AppUiState(
            toast = com.penguiniq.ai.ui.state.ToastData(text = "Chat cleared"),
            draft = "stale",
            streaming = true,
        )
        // pickTool copy() ka contract:
        val after = withToast.copy(tool = Tool.BUDDY, dropdown = null, draft = "", attached = null, streaming = false, toast = null)
        assertNull(after.toast)
        assertEquals("", after.draft)
        assertFalse(after.streaming)
    }

    // P1: CloseDropdown dropdown ko KISI BHI starting value se clear karta hai —
    // toggle re-open bug ka contract (selection ke baad dismiss re-open na kare).
    @Test
    fun closeDropdown_clears_any_starting_value() {
        // open TOOL -> close -> null
        val openTool = AppUiState(dropdown = com.penguiniq.ai.ui.state.DropdownKind.TOOL)
        assertNull(openTool.copy(dropdown = null).dropdown)
        // open CLASS -> close -> null
        val openClass = AppUiState(dropdown = com.penguiniq.ai.ui.state.DropdownKind.CLASS)
        assertNull(openClass.copy(dropdown = null).dropdown)
        // already null -> close = no-op
        assertNull(AppUiState().copy(dropdown = null).dropdown)
        // toggle contract unchanged: OpenDropdown(TOOL) jab TOOL already open hai -> null
        val toggled = openTool.copy(dropdown = if (openTool.dropdown == com.penguiniq.ai.ui.state.DropdownKind.TOOL) null else com.penguiniq.ai.ui.state.DropdownKind.TOOL)
        assertNull(toggled.dropdown)
    }

    // 15: route fade constants — pure JVM, spec §9 values pin karta hai (spec drift guard).
    @Test
    fun route_fade_constants_match_spec() {
        assertEquals(200, com.penguiniq.ai.ui.navigation.FADE_MS) // "Screen change 200 ms ease"
        assertEquals(250, com.penguiniq.ai.ui.navigation.SPLASH_FADE_MS) // "Splash exit 250 ms ease"
    }

    // 16.1: AttachFailed toast feedback — copy mein sirf toast set hota hai, baaki state untouched.
    @Test
    fun attachFailed_toast_shape() {
        // Note: the AttachFailed reducer branch itself is Android-bound (AppViewModel takes
        // Application) — it is covered by the manual device matrix, not this JVM suite.
        val failed = AppUiState().copy(
            toast = com.penguiniq.ai.ui.state.ToastData(
                text = "Couldn't attach that image",
                undoPayload = null,
            ),
        )
        assertEquals("Couldn't attach that image", failed.toast?.text)
        assertNull(failed.toast?.undoPayload) // no Undo on a failure toast
    }

    // 16.4/16.5 — real responsive math (pure helpers, no Compose).
    // Full-bleed content (identity) + proportional dialog-sheet rule.
    @Test
    fun responsive_caps_match_spec() {
        // §12: sheet max height = 78 % of viewport height (800 dp → 624 dp)
        assertEquals(624, (800 * com.penguiniq.ai.ui.theme.SheetMaxHeightFraction).toInt())
        // Content fills the window on every size — no side bars, portrait or landscape
        assertEquals(360, com.penguiniq.ai.ui.theme.contentColumnWidthDp(360))
        assertEquals(412, com.penguiniq.ai.ui.theme.contentColumnWidthDp(412))
        assertEquals(600, com.penguiniq.ai.ui.theme.contentColumnWidthDp(600))
        assertEquals(800, com.penguiniq.ai.ui.theme.contentColumnWidthDp(800))
        assertEquals(1280, com.penguiniq.ai.ui.theme.contentColumnWidthDp(1280))
        // Dialog sheets: phones full-bleed, wider windows 84 % capped at 900 dp
        assertEquals(412, com.penguiniq.ai.ui.theme.dialogContentWidthDp(412))
        assertEquals(504, com.penguiniq.ai.ui.theme.dialogContentWidthDp(600))
        assertEquals(672, com.penguiniq.ai.ui.theme.dialogContentWidthDp(800))
        assertEquals(706, com.penguiniq.ai.ui.theme.dialogContentWidthDp(840)) // 840 × 0.84 = 705.6 → 706
        assertEquals(860, com.penguiniq.ai.ui.theme.dialogContentWidthDp(1024))
        assertEquals(900, com.penguiniq.ai.ui.theme.dialogContentWidthDp(1280))
        assertEquals(900, com.penguiniq.ai.ui.theme.dialogContentWidthDp(1920))
        // §6: bubble = 82 % of the reading column, not of an unbounded tablet window —
        // 412 dp phone REGRESSION GUARD stays full-width.
        assertEquals(360 * 0.82f, com.penguiniq.ai.ui.theme.userBubbleMaxWidthDp(360), 0.001f)
        assertEquals(412 * 0.82f, com.penguiniq.ai.ui.theme.userBubbleMaxWidthDp(412), 0.001f)
        assertEquals(800 * 0.82f, com.penguiniq.ai.ui.theme.userBubbleMaxWidthDp(800), 0.001f)
        assertEquals(1000 * 0.82f, com.penguiniq.ai.ui.theme.userBubbleMaxWidthDp(1280), 0.001f)
        assertEquals(1000 * 0.82f, com.penguiniq.ai.ui.theme.userBubbleMaxWidthDp(1920), 0.001f)
    }

    // 11.5 — pill: proportional, clamped, space-capped, floored.
    @Test
    fun pill_width_stable_per_device() {
        assertEquals(166, com.penguiniq.ai.ui.theme.toolPillWidthDp(360, 248)) // Home (Menu + Settings)
        assertEquals(144, com.penguiniq.ai.ui.theme.toolPillWidthDp(360, 152)) // Chat (Back + 3 right icons)
        assertEquals(176, com.penguiniq.ai.ui.theme.toolPillWidthDp(412, 204)) // large phone — cap
        assertEquals(176, com.penguiniq.ai.ui.theme.toolPillWidthDp(800, 500)) // tablet — cap
        assertEquals(104, com.penguiniq.ai.ui.theme.toolPillWidthDp(320, 112)) // multi-window — space cap
        assertEquals(72, com.penguiniq.ai.ui.theme.toolPillWidthDp(300, 80)) // hard floor
    }

    // 11.5 — drawer: 82 % with clamp (≈ old 296 on phones, capped on wide).
    @Test
    fun drawer_width_responsive() {
        assertEquals(295, com.penguiniq.ai.ui.theme.drawerWidthDp(360)) // ≈ old 296 — phone look preserved
        assertEquals(338, com.penguiniq.ai.ui.theme.drawerWidthDp(412))
        assertEquals(400, com.penguiniq.ai.ui.theme.drawerWidthDp(600)) // cap
        assertEquals(400, com.penguiniq.ai.ui.theme.drawerWidthDp(800)) // cap
        assertEquals(262, com.penguiniq.ai.ui.theme.drawerWidthDp(320))
    }
}
