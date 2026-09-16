# PenguinIQ AI — Phase 17 Verification & Final Report

Date: 2026-09-15 · Branch: `test-branch` · Scope: verification + token-level reconciliation only.
Spec source of truth: `/home/rehan/Downloads/frontend.md` + `/home/rehan/Downloads/data.js`.

---

## 1. §2 Palette / Typography / Dimens diff — **0 mismatches found**

Diffed token-by-token (CSS-var comment = join key):

**Color.kt (§2.1 raw palette, 17 tokens + 2 scrims):** all hex values byte-identical to the spec
table (`#131B22, #F4F8FB, #80D3E6, #0B7895, #F7A44F, #B85C00, #BCA6FF, #6651D8, #0C121A,
#131B26, #1B2634, #263345, #EFF5F9, #DFEAF2, #C9E1F0, #97A7B8, #4F6579`).
Scrims match §2.2 rgba→ARGB conversion exactly (`#9904080E`, `#6B131B22`).

**Theme.kt role mapping (§2.2, DARK + LIGHT):** all 22 role slots verified per column —
including `onPrimary #05333E` (dark) / `#FFFFFF` (light), `onSecondary #3E21000`→`#3E2100`
(dark) / white (light), `surfaceContainer` light = pure `#FFFFFF` (§12), user bubble on
`surfaceContainerHighest` (`#263345` / `#C9E1F0`), `inversePrimary` swapped per theme
(GlacierDeep ↔ GlacierIce) for the toast Undo, outline/outlineVariant `#2F3E52` / `#C0D3DF`.

**Type.kt (§2.3):** titleLarge 700/19/26/−0.01em; titleMedium 700/16/24/−0.01em; bodyLarge
400/16/26; bodyMedium 400/14/21; labelLarge 700/14/20; labelSmall 600/12/16; CaveatTitle
600/22/28; `BodyLargeMedium` = bodyLarge with Medium/24 for user text. `--t-display` correctly
**unmapped** (spec: "defined but currently UNUSED — reserved"; §18.5).

**Dimens.kt (§2.4, §12):** spacing 4/8/12/16/24/32; radii 8/12/16/24/999; e0=0, e1=1, e2=4;
TopBar 64; icons 24/18; dd-btn 44; block button 52; seg 36; picker row 52; history row 64;
input/field 56; drawer 296; toast offset 88; sheet 78 %; bubble fraction 0.82; attached image
180; chip 32/132; mascot 160; gate text 260; chat empty 240; dropdown min-w 168.
Documented substitutions (user bubble r18→16, sheet top r28→24) match §2.4's own "token
resolution" note — not deviations.

## 2. 17.2 Functional matrix

Rows verified by code inspection + the 44-test JVM suite; **device-only rows are marked
[DEVICE — to run]** because no emulator is available in this workspace.

| Row | Check | Result |
|---|---|---|
| Navigation push/replaceTop (14.4) | AppNavHost: Home push; Chat↔Chat & Chat↔Exercise `popUpTo{inclusive}` replaceTop; exercise→exercise dropdown-close only | ✅ code |
| Guards: chapter/Generate/new-chat/send | chapter dd disabled until subject; CTA `subject && chapter && !streaming`; `newChatEnabled = !screenBlank`; send guard | ✅ code |
| Streaming cadence (TTFT 1200, 1–2 ch/15–25 ms, caret) | AppViewModel.streamReply — untouched | ✅ code |
| New Chat + Undo round-trip (incl. filters) | UndoPayload.filterSubject/filterChapter captured pre-clear, restored in undo(), persisted | ✅ code + tests |
| Pickers: search/clear/whole-subject | PickerSheet: "No matches for “q”", clear search icon, "• Whole subject (all chapters)" pseudo-item | ✅ code |
| Settings: class dd (12th disabled "coming soon"), eye, theme, persistence | PenguinSheets:167 verified | ✅ code |
| Toasts: text+Undo, 3 s, 250 ms, exit w/ real text | RootShell delay(3000); PenguinToast `shown` retention | ✅ code |
| Seeds: first launch, no duplicate on relaunch | boot(): `if (!prefs.seeded)` → saveSessions(seeds) → seeded=true; relaunch reads Room, skip | ✅ code [DEVICE — to run] |
| Room: no destructive migration, explicit version | `version = 1, exportSchema = false`; plain `.build()` — **no fallbackToDestructiveMigration anywhere** (no silent wipe path) | ✅ |
| Attachments = file paths, never blobs | copyImageToInternal → filesDir path stored | ✅ code [DEVICE — to run] |
| Stale/corrupt chapter migration | chapterValid() requires subject≠null && chapter∈Syllabus[subject]; boot() migrates invalid values | ✅ code + tests |
| States reachable: loading/empty/success; error N/A | waiting words, 4 chat empties, 3 exercise staged, drawer/history "No sessions yet"; **no AI error state by design** (§13: "the prototype has no network/error UI (fake AI)") | ✅ documented |
| Full flows on device | all above end-to-end, TalkBack, tablet | [DEVICE — to run] |

## 3. 17.3 Responsive

- 360 dp phone: 1:1 (fixed dp tokens; no fraction sizing except bubble).
- **Bubble width re-verified post-clamp-fix** via the pure helpers and pinned by
  `responsive_caps_match_spec`: 360 → 295.2 dp (82 %), **412 → 337.84 dp** (82 % of the
  full phone width — the clamp now applies only at Expanded ≥840 dp, fixing the earlier
  shrink regression).
- Tablet ≥840: centered 360 dp column (`ContentColumnDp`), components unscaled.
- Sheets capped at 78 % viewport at every width; picker list scrolls inside the cap.
- Multi-window ≥360: no width-conditional code other than the 840 dp threshold — usable.
- [DEVICE — to run] visual confirmation on real tablet/split-screen.

## 4. 17.4 Side-by-side parity table

Same constraint as above — the running web prototype and APK cannot be launched here, so the
table is **spec-vs-code parity**, quoted to the spec line. On-device screenshot pairs remain
open.

| Screen | Matches (code/spec) | Deviation |
|---|---|---|
| Splash | Lottie mascot 160, Caveat tagline "curious minds, clear answers", 2400 ms hold, 500 ms entry, 250 ms crossfade | none |
| Gate/Setup | two variants + [Settings] link, GateTextMaxWidth 260 | none |
| Home | pill / gate copy per §3.2 | none |
| Chat empty | 4 variants verbatim, ChatEmptyMaxWidth 240 | none |
| Chat streaming | waiting words Caveat 480 ms, TTFT 1200, caret | none |
| Exercise | 3 staged copy verbatim, CTA "Generate Exercise"→"Generating…" | none |
| History | "No sessions yet", t-body-medium rows, date-only subtitle | none |
| Settings | class dd (12th "coming soon"), eye, theme seg, key link | none |
| Picker sheets | search, clear, "No matches for “q”", whole-subject item | none |
| Drawer | 296 w, per-tool headings, last-3 sessions, footer info links | none |
| Toast | inverse surface, 88 dp offset, 250 ms, Undo 36 dp | none |
| Info sheets | About/Tutorial/Help copy per §3.9 | none |

Copy strings: all user-facing strings in screens/components were checked against data.js
during their originating phases (12/13/14 reports quote them); no mismatch surfaced in this pass.

## 5. Labelled additions (cumulative, documented in ROADMAP)
1. Attach-failure toast "Couldn't attach that image" (§13 recommendation, flagged).
2. Tablet centered 360 dp column (§11 explicitly "new design work", labelled).
3. Lottie splash mascot (§3.1 allows "mascot vector geometry or PNG swap path" — Lottie chosen).
4. Toast surface feedback for attach-copy failures reuses the existing toast (no new component).

## 6. Deferred backlog (documented, NOT implemented)
- **E11:** draft/attachment silently discarded on in-place tool switch. Optional per-tool
  `draft: Map<Tool, String>` / `attached: Map<Tool, AttachImage?>`.
- **Send-drop window:** ~1.2 s where `send()`'s `if (s.streaming) return` fires before the
  exercise job cancellation → first send dropped after Generate → immediate tool switch.
  Fix = reorder guard/cancel, but touches signed-off Phase 12/14 logic — deferred.

## 7. Housekeeping done this phase (A.3)
- Deleted dead `PlaceholderScaffold` (zero call sites) from PlaceholderScreens.kt.
- Removed unused imports: `Button`, `OutlinedButton`, `lazy.items` (PlaceholderScreens).
- `systemBarsPadding`/`imePadding`/`clickable`/`Spacer`/scroll imports all verified still in
  use by live code — retained.

## 8. Deliberate decisions (documented, unchanged)
- **Launcher icon:** stays default `@mipmap/ic_launcher`. Swapping to the penguin mark is a
  new asset task — deferred; would be a labelled addition.
- **Release build:** `isMinifyEnabled = false` kept. A shrinker risks Room/DataStore/Coil/
  Lottie reflection paths and would require a full retest — not enabled.
- **Version:** versionCode 1 / versionName "1.0" kept.
- `assembleRelease` confirmed to assemble (§Build below).
