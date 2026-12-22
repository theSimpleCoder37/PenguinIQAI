# Session Handoff — PenguinIQ AI

## Phase 2 review gate — 2026-12-21 (About logo frame fix added 2026-12-22)

**v1.1.0 SHIPPED (2026-12-22):** `main` = `f3fb86b` + one consolidated commit `2b97eab` (`release: v1.1.0`); tag `v1.1.0`; GitHub Release published with signed `PenguinIQAI-v1.1.0.apk`. `test-branch` untouched. **NEXT:** owner manual device QA on TB336FU (release APK installed there 2026-12-22 after debug uninstall; API key to re-enter) + Firebase Remote Config Step 1 PUBLISHED by owner 2026-12-22 (schema2 announce live); Step 2 schema3 rc-v4 still pending (file in `~/PenguinIQAI-signing/release-v1.1.0/`).

**Last session:** 2026-12-22 · **Branch:** `test-branch` at `4441344` (matches `origin/test-branch`).
**Last completed task:** app-wide Phase 2 "Ink & Ice" visual redesign across theme tokens, all shared components, Home/Chat/Exercise/History/Splash, About, Help and root dialogs; `PenguinTokenTest` updated deliberately for the new values. Build, JVM tests and lint pass and the debug APK exists at `app/build/outputs/apk/debug/app-debug.apk` (SHA-256 `dd9b0182…`).
**Latest fix (2026-12-22):** About identity logo frame `CircleShape` → `RoundedCornerShape(26.dp)` (`AppLogoFrameRadius` in `AboutScreen.kt`), concentric with the badge plate corner (~175/1024 ≈ 17%; 96 dp logo plate ~16.4 dp + ~9.6 dp gap). No size/colour/content/semantics change. JVM 722 green (12 skipped), `assembleDebug` + `lintDebug` successful (0 lint errors / 52 warnings / 3 hints), APK SHA-256 `df24d329…`. Included in the uncommitted Phase 2 tree; nothing committed/pushed/installed.
**Current focus:** owner device review (check the About logo frame shape in light/dark). All Phase 2 changes are **uncommitted and unpushed**; do not commit, push, merge, reset, stash or install anything.
**Incomplete work:** manual visual/functional QA on the owner's physical device (light/dark, chat, sheets, dialogs, IME, font scale, long text, TalkBack); instrumented/Compose UI tests were not run because they install on the device.
**Exact next action:** wait for the owner's device feedback. Only after the exact approval message `Phase 2 approved. Commit and push to test-branch.` recheck status/diff, stage only approved Phase 2 changes, commit, push to `origin/test-branch`, verify, and report hashes. Otherwise make requested fixes and re-verify.

> **Purpose:** let a fresh agent continue with zero ambiguity. Keep it short; history belongs in
> `changelog.md`. Update this file at the end of every meaningful session.
>
> **Last session:** 2026-12-21 (Gemini waterfall on test-branch; FreeAI branch frozen) · **Branch:** `test-branch` · **NEXT ACTION:** owner device-verifies waterfall answers (Answer/Buddy Hinglish/photo), Settings per-model counts, tiny per-answer model label, and the premium polish pass (touch targets, headings/TalkBack, dialogs/sheets) on the installed signed build; do not merge. `test-branch` push is owner-approved for these passes. ·
> **Code HEAD:** `33ea790` — "feat(prompts+render): v3 tool prompts, production hardening, content-render fixes",
> pushed to origin · **Working tree:** clean.
> **FIX session:** Remote Config/version/provider/retrieval gates are fail-closed; prefs and
> session writes are newest-wins and serialised (`LatestWriteGate`); release uses R8; image copy
> runs on IO with a 3 MiB fallback cap; title/filename logs removed; state collection is
> lifecycle-aware; tool pill has a 48 dp hit target. JVM **677/677** (58 files, 0 errors, 12
> skipped); debug + release builds green; lint **0 errors / 47 warnings / 3 hints**. APKs: debug
> `29,707,808` B (`b1cfcd71…3145eb`), release `5,455,956` B unsigned (`a67862ce…d3ee4d`). No new
> APK installed by the agent. Owner device QA remains pending.

---

## Latest task — Update dialog rework + key tutorial + README screenshots (2026-12-10, uncommitted, device install pending)

**Supersedes the release-ready pass below in `changelog.md` (centred pills, update v1,
cleanup, docs — all still valid; D-054 amended by D-055 below). No release APK built/published.**

1. **Fresh screenshots verified** (owner captures, latest build): pills centred in all three
   tools; Answer/Buddy/Exercise/Settings/About all correct. One open question for the owner:
   the Answer body may cite fewer sources (e.g. `S1, S3`) than the chips row shows (all
   retrieved `S1…S6`) — behavior deliberately unchanged, owner decides.
2. **Update dialog rework (D-055):** destination = official website — payload `updateUrl`,
   else the single `OFFICIAL_WEBSITE_URL` constant in `net/RemoteConfig.kt` (empty until the
   site is live; `AboutLinks.website` derives from it). "Later" snoozes the same version for
   7 days (`updateSnoozedVersionCode`/`updateSnoozeUntilMs`; legacy seen-marker migrated on
   read) instead of forever-dismissing. Button label now "Open download page". Bundled +
   generator `updateUrl` defaults emptied. Decision tests 4 → 6, all green.
3. **API-key tutorial (D-056):** Settings/welcome sheet shows 3 numbered steps above
   "Get a free key" + a "Watch the video tutorial" button opening the owner's YouTube Short
   (`KEY_TUTORIAL_VIDEO_URL` in `PenguinSheets.kt`).
4. **README:** rewritten in simple language, embeds the 6 fresh screenshots (copied to
   `docs/screenshots/`); capture guide now says fresh captures only — stale shots earlier the
   same day suggested a menu-popup bug that current code does not have (menu code untouched).
   Two stale drawer "Tutorial" comments fixed.
5. **Logo (same evening):** owner's penguin SVG applied as launcher icon + About badge
   (D-057, scale corrected to native 1.0× by D-058) — rasterised, no monochrome, old template icon deleted;
   cutout `penguin_nobg.xml` kept for empty-state/Lottie fallbacks. Source kept clean at
   `docs/assets/penguin-logo.svg`.

**Verification (v1.0 release):** JVM **712 / 0 failures / 0 errors / 12 skipped**; lintDebug
pass (0 errors); signed release APK **5,875,870 B**, SHA-256
`73aa70967d4fe12501f85fd0d64352d1095cfc873e7ece99e011e3e12c330047`; apksigner v2 verified and
cert SHA-256 matches the backup `RECOVERY.txt`. Release installed on TB336FU after
uninstalling debug (signature change resets app data — API key must be re-entered); launched
clean, About → Visit our website opened penguiniq.pages.dev in the browser. GitHub Release
v1.0 published with `PenguinIQAI-v1.0.apk`; repo now PUBLIC; `main` = single commit `f3fb86b`,
`test-branch` checkpoint `9c69b7e` (D-060/D-061).

**Next:** (1) owner release-build QA on TB336FU (re-enter API key first, one question per
tool, check diagrams); (2) 0.8× icon verdict; (3) S-chips decision; (4) next-version RC
announcement fields + dialog device test per `docs/RELEASE_WORKFLOW.md` §5. Development
continues on `test-branch`; `main` receives releases via the D-061 allowlist transfer —
never commit internal/agent files to `main`.

---

## Latest task — Flag/report feature removed end to end (2026-12-09, uncommitted)

**Owner order:** "woh jo flag feature hai na, woh UI me se nikal de, humein nahi chahiye kuch
flag answer feature. Ensure kuch break na ho." Done properly, verified, built — but the
install could NOT be completed: TB336FU dropped off wireless ADB (`<lan-ip>`
refused after `adb reconnect offline`).

**Removed (end to end, grep-verified clean):**
- Flag icon button in `MetaActionIcons` (was first in the row) + `PenguinIcons.Flag` + its
  import; every `onReport` parameter threaded through `AiMessageMetaRow` →
  `MetaActionRow`/`MetaActionIcons` (wide-row and narrow paths both).
- `ChatScreen.onReportProblem` + its call-site wiring in `AppNavHost`.
- `UiEvent.OpenFeedback` / `CloseFeedback` / `SubmitFeedback` + ViewModel branches.
- `AppUiState.feedbackDialogOpen`.
- `PrefsStore.saveFeedback()` + `FEEDBACK_LAST_REASON`/`FEEDBACK_LAST_NOTE` keys.
- `ui/components/FeedbackDialog.kt` (file deleted).
- All ten `pg_feedback_*` strings.
- Help never referenced the feature (the prose section was already removed in the earlier
  round), so zero Help changes were needed.
- Editing caution: one Python edit initially clipped the trailing comment on the `Copy` icon
  line; it was restored immediately and the file recompiles clean — worth re-reading that
  region if the file is touched again.

**Verification:** JVM **706 / 0 failures / 0 errors / 12 skipped**; `assembleDebug` green
(APK **30,215,701 B**, SHA-256 `f92d5d209ba4fdc0…`, prefix recorded — reinstall from disk);
lint **0 errors / 68 warnings / 3 hints**.

**Next action for the next session:**
1. `adb reconnect offline`, wait a few seconds, `adb devices` until TB336FU appears
   (the wireless port rotates every session — 44523 → 41377 → 38519).
2. `adb -s <device> install -r -t app/build/outputs/apk/debug/app-debug.apk`.
3. Launch with monkey, ask the owner to confirm: answer row shows only regenerate + copy, and
   no flag anywhere.
4. Nothing is committed; the whole production-polish pass awaits owner sign-off.

---

## Latest task — Owner device-QA round 1 fixes (2026-12-09 evening, uncommitted)

**Owner reported 8 UI/UX issues with screenshots; all fixed, tested and installed on
TB336FU (19:55, APK `8856b344…e8292`, 30,219,809 B):**
1. Instruction cards — the filter coach bubble was a Box sibling ABOVE the pills (covering
   them). `FilterRow` is now a Column with the coach below; coach bubbles and the first-answer
   card are compact tappable one-liners (leading icon, tap anywhere = dismiss, polite live
   region, no close icon).
2. Source chips reverted to the original design — visible text is the citation id (S1…).
   Learner Buddy chips read B1… now: engine relabels Buddy citations to "B{index+1}" and the
   Buddy prompt's final Sources line says B1, B2. Do not touch chip design again.
3. Learn screen removed entirely (route, drawer link, `LearnModules.kt`,
   `LearnModulesTest.kt`, strings).
4. Help no longer mentions "Found a wrong answer?" prose. The flag icon in the answer action
   row (`PenguinIcons.Flag`) opens the local-only `FeedbackDialog`; dialog strings unchanged.
5. Help community CTA: filled primary Surface with the WhatsApp glyph + trailing arrow.
6. First-time guidance polished (see 1).
7. Learner Buddy default reply language is Hinglish (prefs + uiState defaults; tests updated).
8. Plus: the "Choose a subject above to send your question." caption appears only when
   messages are on screen (no more triple nudge on the empty chat).

**Verification:** JVM **706 / 0 failures / 0 errors / 12 skipped**; `assembleDebug` green;
lint **0 errors / 68 warnings / 3 hints**; memory validator 37 PASS / 2 warnings.

**Next:** owner QA on device. Nothing committed — the whole polish pass is still uncommitted.

---

## Latest task — Production-polish pass: all planned items implemented (2026-12-09, uncommitted)

**Status:** the remaining production-polish plan items are now implemented on top of the About
screen and committed-in-place (still uncommitted): the Help route, the Learn route, the
first-answer card, the local-only feedback dialog and exactly three coach marks.

**What changed (all verified by JVM/build/lint):**
- `Routes.HELP` → `ui/screens/HelpScreen.kt`: why answers look different, five FAQs, the
  wrong-answer path, and the WhatsApp community button guarded by the existing public-group
  pre-flight dialog (owner rule: WhatsApp confirm, other socials open directly).
- `Routes.LEARN` → `ui/screens/LearnScreen.kt` + `ui/screens/LearnModules.kt` (pure data):
  six module cards use existing hero Lottie assets as still posters (progress 0.45, no new
  artwork). CTAs deep-link with sample-state rules: a sample question fills the draft only when
  the composer is empty; Exercise opens the subject picker when no subject is set.
- The InfoSheet system is fully retired: `InfoSheet` composable, `MockAi.INFO`,
  `InfoSheetKind`, `UiEvent.OpenInfo` and the `infoSheet` state field are all removed; the
  drawer now navigates `ABOUT` / `HELP` / `LEARN` routes directly.
- `ui/components/FirstAnswerCard.kt`: shows once under the first settled answer
  (`firstAnswerCardSeen` in prefs); dismissal on close OR the student's first citation tap
  (`UiEvent.OpenCitation` marks it seen).
- `ui/components/FeedbackDialog.kt` (pass G): five one-tap reasons + optional note (500-char
  cap); `PrefsStore.saveFeedback` writes `feedbackLastReason`/`feedbackLastNote` locally only —
  no backend, no analytics.
- `ui/components/CoachMark.kt` (`CoachBubble`, inline, never overlays) with exactly three marks:
  `pg_coach_filter` (FilterRow), `pg_coach_exercise` (above Exercise generate),
  `pg_coach_buddy` (above the Buddy reply-language chip). Each persists its seen flag once.
- New/updated tests: `LearnModulesTest` (3 tests). JVM **709 / 0 / 0, 12 skipped**;
  `assembleDebug` green (APK **30,230,161 B**, SHA-256 `3656f05764bbc0052eae27b70040e97b8655bdcb42e18083faf156d5baad7096`);
  lint **0 errors / 68 warnings / 3 hints**.

**Blockers / pending:**
- TB336FU was briefly unreachable, then re-appeared as `<old-ip>:41377` (the ADB port
  rotates). The final debug APK was **installed (18:50) and launched**. **Next action:** owner QA
  on device — About screen (pending from earlier), Help page, Learn cards and their CTAs,
  first-answer card (once; close or citation tap dismisses), feedback dialog (flag icon, local
  only), and the three one-time coach marks. Nothing is committed yet.
- Nothing committed; the whole polish pass (About + Help + Learn + UX components + memory/docs)
  awaits owner sign-off before any commit.

---

## Latest task — Production-polish pass: About screen + Font Awesome brand icons (2026-12-09, uncommitted)

**Delta 2 (owner device QA, same day):** captions under the social badges were removed
entirely at the owner's request (icon-only badges, centred, semantics keep the platform name for
TalkBack). Developer line convention fixed to "Developer · Computer Science Student" with the
name "Rehan Sayyed" bold + italic. Installed on TB336FU (15:42), APK `1a1e68b0…888b249`;
JVM 707/0/0/12.

**Delta (same day, owner device QA):** labels on the social badge row were ellipsised
("WhatsA…"/"Instagram" cut) because each badge had a fixed 60 dp slot. Badges now take intrinsic
width in a FlowRow (wraps on 320 dp screens, never clips). Owner also asked to drop the visible
license clutter: the separate icon-credit block and "License details" link are removed; the CC BY
4.0 attribution moved into the quiet footer line (legally required, kept). `pg_about_who_role` is
now "Developer · Computer Science student". Installed on TB336FU (15:34), APK
`b0b31898…b47cc096`; JVM 707/0/0/12, lint 0 errors.


**Request:** integrate the official WhatsApp / Instagram / GitHub / LinkedIn brand SVGs into the
About screen at a consistent 24 dp, unaltered geometry, real content descriptions, no new
dependencies, no manual redrawing, and verify with a real build.

**What changed:**
- `res/drawable/ic_{whatsapp,instagram,github,linkedin}.xml` — new. Generated from the official
  `@fortawesome/fontawesome-free@6` brand SVGs: the single `<path d>` is copied verbatim, wrapped
  in a square 512 viewport with `translateX` 32 (448-wide art) / 8 (496-wide GitHub) so the mark
  keeps its true proportions inside a 24 dp square. No node was redrawn or scaled by hand.
- `ui/screens/AboutScreen.kt` — new `about` route: identity + version, what it is / is not, why,
  author, `Find me on` row, open-source row, footer with the CC BY 4.0 attribution and a
  `License details` link. Badges are 24 dp glyphs inside 48 dp targets with
  `semantics(mergeDescendants = true)` so TalkBack reads each platform once.
- `ui/navigation/AppNavHost.kt` — `Routes.ABOUT = "about"` + composable.
- `ui/shell/RootShell.kt` — `DrawerLink.ABOUT` closes the drawer and navigates to the route;
  HELP → `InfoSheetKind.HELP`, LEARN → `InfoSheetKind.TUTORIAL` (still sheets until their screens land).
- `res/values/strings.xml` — `pg_about_whatsapp`, `pg_about_icon_credit`, `pg_about_license_details`,
  plus `pg_link_open_failed` for the external-open fallback.
- `docs/project-context.md` — §4 rows for `AboutScreen.kt` and the four drawables; review stamp bumped.

**Social URLs (owner-supplied 2026-12-09, all live):** WhatsApp group
`https://chat.whatsapp.com/D6hEVt2S6wOF2p5bdUp7Q3`, Instagram
`https://www.instagram.com/walkwithrehan`, LinkedIn
`https://www.linkedin.com/in/rehan-sayyed1102`, GitHub `https://github.com/theSimpleCoder37`; the
repository row stays `https://github.com/theSimpleCoder37/PenguinIQAI` (private today, owner will
make it public after release). External opens show `pg_link_open_failed` via a system toast if no
browser/intent handler exists, instead of failing silently.

**Verification:** `:app:compileDebugKotlin` clean; JVM **707 / 0 failures / 0 errors / 12 skipped**;
`:app:assembleDebug` BUILD SUCCESSFUL; `:app:lintDebug` BUILD SUCCESSFUL with **0 errors / 118
warnings / 3 hints** (no hit in `AboutScreen.kt` or the four new drawables). All four drawables are
packaged in the APK. Link syntax checked; Instagram 200, GitHub profile 200, Font Awesome license
200, repository 404 while private (expected), LinkedIn 999 is its bot wall (owner-supplied URL).
**On-device verification:** TB336FU connected wirelessly; APK installed (`Success`) and launched
(`MainActivity` focused, `lastUpdateTime 2026-12-09 15:17:54`). Owner visual/TalkBack/link check is
**UNVERIFIED** — they are checking now.

**Next:** Help screen, Learn screen, first-answer card, feedback dialog, coach marks, design polish.
Do not commit/push without being asked.

---
## Previous task — Option/subpart line-break renderer fix (2026-12-08, uncommitted)

**Request:** owner QA of the refreshed build: MCQ options and D3 `(i)/(ii)` subparts rendered on
ONE line although the raw markdown printed them on separate lines. Analyze, plan, get approval,
then implement (approved with conditions).

**Root cause (parser-probe verified):** CommonMark soft breaks — consecutive lines inside one
paragraph join with a space on render; the model's output is correct. A global conversion would
shatter wrapped prose, so the fix is targeted.

**What changed:**
- `StreamRender.kt`: `normalizeOptionLines()` — hard break (two trailing spaces →
  `Markdown:BR`, probe-verified) above any line starting with `(a)`–`(e)` / `(i)`–`(iv)`
  (leading whitespace + bold tolerated; idempotent, no duplicate breaks). Same fence/table/$$
  gating as `normalizeMathDelimiters`; render-layer only (raw text untouched); no prompt change,
  no Remote Config bump.
- `StreamingRenderCache.kt`: wired for settled AND live blocks (old saved sessions re-separate on
  reload; streaming options separate as lines complete).
- `OptionLinesNormalizerTest`: 18 tests (options, bold, indent, subparts, guards, idempotency,
  prose/fence/table/display-math untouched, streaming + settled wiring, old-session reload).

**Verification:** JVM **707 / 0 failures / 0 errors / 12 skipped** (59 files);
`:app:assembleDebug` green (30,240,537 B, `f103b66c…e685ba8`); lint **0 errors / 47 warnings /
3 hints**; installed on TB336FU (Success, launch verified, `lastUpdateTime 2026-12-08 19:26`).

**Next:** owner regenerates a Mathematical Methods / Motion exercise on device and verifies
options and subparts now sit on separate lines with tight spacing; then the remaining checklist
items in `current-state.md` `NEXT ACTION`. Do not commit/push without being asked. No agent
device driving.

---
## Previous task — Device-QA refinement (2026-12-08, uncommitted)

**Request:** fix the owner's device-QA findings on the v3 build: inline `[S1]`/`[S2]` tokens in
Answer/Buddy output, the missing restated question and `**Answer:**` label in Answer Maker,
per-question `[n]` marks in exercises, and MCQ option "(c)" rendering as "©".

**What changed:**
- `answer_maker_v3.txt` + `buddy_prompt_v3.txt`: inline `[Sx]` tokens banned (body has **zero**
  citation tokens; one final plain `**Sources:**` line, never bracketed, never repeated);
  Answer Maker output pinned to restated question → `**Answer:**` → body → `**Memory Trick:**`;
  Buddy gained the **Basics-first rule** (define every dependent term before use; prerequisites
  taught, never assumed).
- `exercise_prompt_v3.txt`: marks moved once into each section heading
  (`Section A — Objective & Very Short Answer (1 mark each)` … `(5 marks each)`), removed from
  every question; instructions updated.
- Renderer root cause for "©": NOT markdown — the bundled Manrope weights' default OpenType
  `liga` lookup substitutes `(c)` with a copyright ligature glyph (verified by dumping the GSUB
  table of all five `manrope_*.ttf` weights). Fix: `AiRichText.kt` `NO_FONT_LIGATURES = "-liga"`
  + `contentStyle()` applied to every content Text style (headings/paragraphs/lists/quote/code/
  tables/Refer/math fallbacks); `RichTable.kt` cells too. `frac` (1/2 → ½) stays enabled.
- `PromptContractTest` +5 pinning tests.

**Verification:** JVM **689 / 0 failures / 0 errors / 12 skipped** (58 files); debug (30,239,990 B,
`d5215c1b…62b1f79`, final build) + optimized release (5,476,548 B, `3b240a03…171ec`) builds green; lint
**0 errors / 47 warnings / 3 hints**; regenerated `rc-v3` hashes match all three assets.

**Next:** owner installs the refreshed debug APK (`adb install -r -t`) and re-runs the three
checklist items in `current-state.md` `NEXT ACTION`; then paste the regenerated `rc-v3` JSON into
Firebase Remote Config. Do not commit/push without being asked. No agent device driving.

---
## Previous task — Prompt v3 redesign (2026-12-04, uncommitted)

**Request:** redesign all three tool prompts for accuracy, instruction hierarchy, adaptive
structure, simple exam English, Hinglish memory tricks, absolute-basics teaching, four-section
Maharashtra HSC exercises, and scientifically accurate SVG diagrams; set all three tools to
30,000 output tokens.

**What changed:**
- Added `answer_maker_v3.txt`, `buddy_prompt_v3.txt`, `exercise_prompt_v3.txt`; removed the v2
  assets. Keys are `answer_prompt_v3` / `buddy_prompt_v3` / `exercise_prompt_v3`, bundled
  `configVersion = "bundled-v3"`.
- Shared `## Diagrams (SVG)` contract is byte-identical in all three (24,616 chars); three worked
  examples (convex lens, tetrahedral methane, five-stage reflex arc) pass the real sanitiser + KSVG.
- Answer Maker: marks are a signal (not a formula), PCMB step mandate, Hinglish memory trick mapped
  to the actual answer, minimal Sources line at the very end, adaptive answer shapes.
- Learner Buddy: absolute-basics arc, visual-first teaching, complete derivations, balanced humour,
  explicit "do not invent conversation memory".
- Exercise Maker: four HSC sections, chapter coverage matrix, subject adaptation, balanced
  difficulty, diagrams as stimuli before their questions, no answers/hints/sources.
- `ToolsEngine` defaults are 30000 for all three; transport READ 60 s / CALL 600 s; the one-shot
  diagram retry stays at 8192.

**Verification:** JVM **684 / 0 failures / 0 errors / 12 skipped** (58 files); `:app:assembleDebug`
and `:app:assembleRelease` SUCCESSFUL; lint **0 errors / 47 warnings / 3 hints**; generated
`rc-v3` payload hashes match all three assets. Debug APK 29,707,808 B
(`40b4dbec…dfb02e`); unsigned release 5,476,096 B (`bde90555…841b5bc0`).

**Next:** owner installs the debug APK and checks Answer/Buddy/Exercise prompts (1/2/5-mark PCMB,
absolute-basics doubt, one full four-section paper, long 30K stream), then the existing F-01…F-07
checklist. Paste the regenerated `rc-v3` JSON into Firebase Remote Config before shipping.
No commit/push.

---
## Previous task — FIX production audit F-01…F-07 (2026-12-04, uncommitted)

**Request:** start the FIX phase for audit findings F-01…F-07 in the recommended order; source/JVM evidence, debug build, no device UI driving, no commit/push unless asked.

**What changed:**
- F-01: cached/fetched payloads above the installed `minAppVersionCode` never activate; missing/disabled providers and `retrievalEnabled=false` fail before HTTP with typed `UnsupportedProviderCapability`, plus retrieval/generation-specific friendly copy.
- F-02: `ui/state/LatestWriteGate.kt`; debounced draft re-checks captured text; full prefs snapshots and session saves are newest-wins; delete invalidates old tickets and runs through `runSerialized()`; Room writes use `writeMutex` + `withTransaction`.
- F-03: release `optimization { enable = true }`; R8/resource shrinking verified.
- F-04: `copyImageToInternal()` is `suspend` on `Dispatchers.IO`; non-decodable fallback capped at 3 MiB with partial-file cleanup; caller launches from a coroutine.
- F-05: no generated-title content, orphan filenames or cleanup exception text in logs.
- F-06: `collectAsStateWithLifecycle()` in RootShell/MainActivity with explicit `lifecycle-runtime-compose`.
- F-07: 40 dp pill inside a 48 dp clickable wrapper; token test pins 48 dp.

**Tests added:** min-version cached/fetched rejection, disabled-provider zero network, retrieval-disabled zero network, write ordering + serialized delete ordering, capped fallback copy, pill token. JVM **677 / 0 failures / 0 errors / 12 skipped** (58 files).

**Verification:** `:app:assembleDebug` and `:app:assembleRelease` SUCCESSFUL; lint **0 errors / 47 warnings / 3 hints**. Hashes recorded in `current-state.md`. No commit/push.

**Next:** owner installs `app-debug.apk` and runs the checklist in `current-state.md` `NEXT ACTION` (F-01 flags/version gate, F-02 drafts, F-04 oversized image, F-06/F-07 lifecycle/touch, chapter search, splash). Do not drive the device UI for the owner.

---
## Previous task — UI-14 chapter search by number (2026-12-02, committed)

**Request:** in all three tools, typing only a chapter number in the chapter picker (e.g. `1`, `2`, `4`) must return that chapter, relevant results first, without any UI change or text-search regression; then commit and push everything.

**What changed:** new `data/ChapterSearch.kt` (pure Kotlin) owns normalization, number-token parsing and ranking; `PickerSheet` now calls `searchChapters` / `searchSubjects`. A numeric query is chapter-number-only — exact number rank 0, prefix rank 1 (typing `1` also lists 10–14) — so chemistry `4` no longer drags in "Groups 13, 14 and 15". `#4`, `04`, `chapter 4`, `unit 12`, `4th chapter` all parse. Text search keeps whole-word-before-substring ranking and root-locale/diacritic folding. New `ChapterSearchTest` has 14 cases.

**Verification:** JVM **667 / 0 failures / 0 errors / 12 skipped** (57 files); `assembleDebug` SUCCESSFUL; lint **0 errors / 48 warnings / 3 hints**. APK **34,184,464 bytes**, SHA-256 `de8b39777b75359d27c9938138bf6e03a10eba9bff2cb7ef3391248d4624bb12`, installed on TB336FU. Per the owner's rule, no further UI driving was done; the owner confirmed the basic numeric search works.

**Next:** owner checks the edge cases listed in `current-state.md`; do not modify or push without being asked.

---
## Previous task — UI-13 splash replacement (committed in UI-14, 2026-12-02)

**Request:** remove the current splash animation, use the supplied `new-splash-screen.lottie` with correct placement and edge-case handling, then fix owner feedback that the penguin was too large and the splash too fast.

**What changed:**
- `assets/splash.lottie` is a 1080×1920, 192-frame/60 fps dark scene; the old `AndroidView` + `penguin_animation.xml` path is gone.
- `SplashBackdrop` / `splash_background` match the artwork and are used as the window background in both themes, so launch and Fit letterboxing have no seam.
- The art box is `min(0.50 × width, 0.72 × height × 9:16)` with the tagline directly below; the character is ~33 % of screen width (the first patch was ~58 % and looked huge).
- Cold starts play at 1× and hold 3.6 s; warm starts play at 1.15× and hold 2.9 s (was a 0.65 s still). Reduced motion / parse failure hold the poster 1.5 s.
- Light status/nav icons are forced while `uiState.splashVisible`; theme-resolved contrast returns after.
- New `SplashLottieAssetTest` and `SplashLottieRenderTest`; temporary capture test removed.

**Verification:** JVM **653 / 0 / 0 / 12** (56 files); `SplashLottieRenderTest` **OK (1 test)**; build SUCCESSFUL; lint **0 errors / 48 warnings / 3 hints**. APK **34,184,464 bytes**, SHA-256 `092c7f93196a1c36aa44db95e1313e7373925db0793d8a1dc171467b1adaf844`; installed and launched on TB336FU without crash. Screenshots of the corrected build show the penguin at ≈33 % of the width centred with the tagline just below, and the 0.6/1.6/2.6 s sequence stays inside the Android splash window so the Lottie is never cut short. TB336FU was locked during part of the session (black `screencap`, `NotificationShade` focus) and was left unlocked.

**Next:** owner visual check against the checklist in `current-state.md`; do not commit/push.

## Previous task — UI-12 animation audit, transitions and edge cases (uncommitted, 2026-12-02)

**Request:** do **not** add `exercise-subject-chapter-selected.lottie` (keep the UI-11 library
animation for both Exercise steps); analyse every animation, handle the remaining edge cases, make
state/animation transitions smooth, then install the latest working app.

**Asset audit (all five):** valid dotLottie ZIPs with exactly `manifest.json` +
`a/animation.json`; 500×500 (Home 1024×1024); 144 frames @ 24 fps; every shape/content object has
`"ty"` first. `chat-answer-no-subject`, `exercise-no-subject` and `home` still have `ddd` before
`ty` on **layer** objects only (36/40/40) — the layer parser tolerates this and the render tests
prove visible pixels, so no asset was rewritten. The rejected chapter-selected asset stays absent.

**Change:**
- `PenguinLottieStage` keeps the **last successfully loaded** composition while the next asset
  loads and `Crossfade`s (220 ms) into it; first load fades in from the static penguin; a failed load
  still ends on the static penguin. Only the inner artwork crossfades — glow and measured box stay
  identical, so nothing re-lays-out.
- `ANIMATOR_DURATION_SCALE` is now observed live (`ContentObserver`, unregistered on dispose,
  `mutableFloatStateOf`), so "Remove animations" takes effect without a restart.
- One hero call site per screen: `ChatEmptyState(subjectSelected, caption, text, modifier)` and
  `ExerciseEmptyState(subjectSelected, caption, text, availableHeightDp, modifier)` replace
  `ChatNoSubject/SubjectEmptyState` and `ExerciseNoSubject/SubjectSelectedEmptyState`. The screen
  passes step-specific copy, so subject/chapter changes no longer remount the stage; picking a
  chapter keeps the Exercise animation running.
- No new dependency, state, prompt or persistence change. Reduced motion, failure fallback,
  decorative semantics and all sizing rules are unchanged.

**Files:** `ui/components/PenguinLottieStage.kt`, `ui/components/PenguinChatEmptyState.kt`,
`ui/components/PenguinExerciseEmptyState.kt`, `ui/screens/PlaceholderScreens.kt`, docs/memory
(`decisions.md` D-042, `current-state.md`, `changelog.md`, `project-context.md`).

**Verification:** JVM **650 / 0 failures / 0 errors / 12 skipped** (55 files); on-device
`ExerciseLottieRenderTest` XML **1 / 0** (both Exercise assets, unchanged pixel counts); build
SUCCESSFUL; lint **0 errors / 43 warnings / 3 hints**. APK **34,184,398 bytes**, SHA-256
`336309ebc635415652ec7a8e4dc4ac90dcb5e81b57001d5fa88cd3a6d46e0ec0`; packaged
`exercise-subject-selected.lottie` hash unchanged (`76135d69…`). Installed on TB336FU at
2026-12-02 16:26 (`Success`), launched; first-run Home rendered with no crash and no Lottie error.
Owner visual QA of the transitions is **UNVERIFIED**; no screenshots. Do not commit/push.

## Previous task — UI-11 Exercise subject-selected Lottie hero (uncommitted, 2026-12-02)

**Request:** integrate the supplied `exercise-subject-selected.lottie` into Exercise's
subject-selected state, with no blank/left-pinned regression, and handle every edge case.

**Asset:** original 12,355 bytes, SHA-256 `e540455e…6d132397`; 500×500, 26 root layers + 24-layer
penguin precomp, 144 frames. Archive was already manifest + `a/animation.json` (no state machine),
but **394/394** `ty` keys were last. Rebuilt with `ty` first: **11,798 bytes**, SHA-256
`76135d69…2de45a`; original at `/tmp/exercise-subject-selected.original.lottie`. Device raster:
70,168 / 71,493 / 71,714 / 71,482 visible pixels at 0/30/60/120; character region 48,336+.

**Change:**
- Extracted the private `ExerciseHeroEmptyState(asset, caption, text, availableHeightDp)` shell;
  `ExerciseNoSubjectEmptyState` and new `ExerciseSubjectSelectedEmptyState` both use it. Same
  72 % stage, 24 dp gap, 480 dp copy cap, 104 dp reserve, 120 dp floor and explicit centred
  `BoxWithConstraints`.
- Both Exercise post-subject states now show the library hero: chapter missing ("One more step")
  and chapter selected/ready ("Ready when you are"). Precedence stays live text > streaming > error
  > no subject > subject selected.
- Generate remains in its own row below the measured body. Reduced motion/asset failure fall back to
  the static penguin; no new state/dependency/prompt/persistence.
- **No left-pin bug this time:** the shared shell already has `contentAlignment = Center`; stage and
  copy were checked centred on-device in both states.

**Tests/files:** `LottieAssetTest` now guards four Chat/Exercise archives (new: 26 layers,
library/shelf/chapter layers); `ExerciseLottieRenderTest` loops both Exercise assets with per-asset
character crops. Test counts unchanged (650 JVM, 1 instrumented case).

**Verification:** JVM **650 / 0 failures / 0 errors / 12 skipped** (55 files); on-device
`ExerciseLottieRenderTest` XML **1 / 0**; build and lint green (**0 errors / 43 warnings / 3 hints**).
APK **34,184,398 bytes**, SHA-256
`7f3334d5cc4e880b78b52363e43a25b48ccb4472e14d5817e43aea942ba90d70`, installed on TB336FU
(`adb install -r -t` → Success); app launched and left on Exercise ready state. Owner visual QA,
especially the artwork's horizontal balance and both copy states, **UNVERIFIED**; no screenshots.
Do not commit/push.

## Previous task — UI-10 Exercise no-subject Lottie hero (uncommitted, 2026-12-01)


**Request:** integrate `exercise-no-subject.lottie` only into Exercise's no-subject state, like the
Home/Chat heroes. Follow-up: the character was pinned to the left; centre it and keep the text below.

**Asset:** original 11,298 bytes; 500×500, 18 root layers + 22-layer precomp, 144 frames. It carried a
state machine and **279/279** `ty` keys were last (**231/231** shape/content objects). Rebuilt with
`manifest.json` + `a/animation.json` only and `ty` first: **10,125 bytes**, SHA-256
`ebed2032…4b6f4c`; original at `/tmp/exercise-no-subject.original.lottie`. Device raster proof:
61,098 / 60,462 / 60,023 / 64,421 visible pixels at 0/30/60/120.

**Change:**
- New `ExerciseNoSubjectEmptyState` uses `PenguinLottieStage` (transparent art + glow), 72 % width,
  24 dp copy gap and the same centred Caveat/body copy as Chat.
- The scrolling Exercise body is wrapped in a weighted `BoxWithConstraints`; `exerciseHeroSizeDp()`
  reserves 104 dp for copy and keeps a 120 dp floor. The component uses `heightIn(min = availableHeightDp)`
  + centred arrangement, so spare height is balanced and overflow scrolls.
- **Centring bug:** the first pass left `BoxWithConstraints` at its default `TopStart`, so the stage
  sat at the left edge. Fixed with `contentAlignment = Alignment.Center`; text stays centred below.
- `subject == null` only when empty/not streaming/no error; chapter-null and ready states keep the
  static `EmptyState`. Generate remains uncovered.

**Tests/files:** renamed `LottieAssetTest` covers all three assets; new `ExerciseLottieRenderTest`;
`LottieHeroSizingTest` includes the exercise matrix. Asset/component/screen/theme + docs/memory.

**Verification:** JVM **650 / 0 failures / 0 errors / 12 skipped** (55 files); Exercise render XML
**1 / 0**; build and lint green (0 errors / 43 warnings / 3 hints). APK **34,184,313 bytes**, SHA-256
`22b31a57…4897431`, installed on TB336FU. Owner visual QA (especially horizontal centring) **UNVERIFIED**;
no screenshots. Do not commit/push.

## Previous task — UI-9 subject-selected Chat Lottie hero (uncommitted, 2026-12-01)

**Request:** use the supplied `chat-answer-subject-selected.lottie` once a subject is selected,
with the same treatment as Home and the no-subject hero.

**Asset:** original 8,754 bytes, SHA-256 `96c0e6ee…1cfe40d2`; one composition, 500×500,
14 layers, 144 frames / 24 fps, no state machine. Desk is bounded art, not a page plate.

**Blank-render bug and fix:** on device the hero showed only the circular glow. A software bitmap
probe drew **0** visible pixels. All **246** objects with `"ty"` — including all 208 shape/content
objects — had it last (e.g. `{"it":[…],"ty":"gr"}`); Lottie 6.6 `ContentModelParser` stops at `"ty"` without rewinding, so
every shape group was empty. Recursively moved `"ty"` to the first key of every object that has
it, preserving all other data. Rebuilt the archive with `manifest.json` + `a/animation.json` only.
Repaired: **8,336 bytes**, SHA-256 `f6ced3f9…39fa01`; original at
`/tmp/chat-answer-subject-selected.original.lottie`. Artwork/timing unchanged.

**Change:**
- `ChatSubjectEmptyState` + `ChatNoSubjectEmptyState` delegate to one private
  `ChatHeroEmptyState`; sizing (200–360 dp, height-capped), 24 dp caption gap, body width and
  circular theme glow are shared.
- `ChatScreen` uses `ChatSubjectEmptyState` when `messages.isEmpty() && subject != null`;
  no-subject and real-chat branches are untouched. Shared static `EmptyState` remains elsewhere.
- Decorative semantics, reduced-motion/load-failure fallback, and the same stage size carry over.
- `LottieAssetTest` validates both archives, dimensions, 21/14 layers, 144 frames **and**
  `ty`-first key order. `ChatLottieParseTest` parses both on-device; `ChatLottieRenderTest`
  rasterises both at frames 0/30/60/120 and asserts >20k total / >5k character pixels.

**Files:** `ui/components/PenguinChatEmptyState.kt`, `ui/screens/PlaceholderScreens.kt`,
`assets/chat-answer-subject-selected.lottie`, `test/.../LottieAssetTest.kt`,
`androidTest/.../ChatLottieParseTest.kt`, new `androidTest/.../ChatLottieRenderTest.kt`,
docs/memory.

**Verification:** JVM **649 / 0 failures / 0 errors / 12 skipped** (55 files); device
`ChatLottieParseTest` XML **2 / 0** and `ChatLottieRenderTest` XML **1 / 0** (Gradle exit 1 is
the known wireless-ADB bug); build and lint green. APK **34,184,234 bytes**, SHA-256
`b2100295…429e8856`; installed on TB336FU at **2026-12-01 20:03 IST**, old process force-stopped.
Owner visual QA **UNVERIFIED**; no screenshots.

## Previous task — UI-8 light-theme glow legibility (uncommitted, 2026-12-01)

**Problem:** owner confirmed the glow in dark mode but saw no glow at all in light mode.

**Cause:** `LottieGlowLight = rgba(200,200,220,.30)` over SnowField `#EFF5F9` composites to
`#E3E8F0` — only ~12/255 RGB away. The gradient also fell to 55 % alpha at 58 % radius, leaving the
exposed rim at ~4/255. The circle was drawn but effectively invisible; nothing was missing.

**Fix:**
- `LottieGlowLight` is now `Color(0x739FD6E8)` = `rgba(159,214,232,.45)`; center composite
  `#CBE7F1` (~39/255 away from SnowField).
- Gradient middle stop is now **0.60 radius at 65 % alpha** (was 0.58/55 %), lifting the visible
  ring to ~25/255 at 60 % radius. Last stop remains alpha 0; no edge/square.
- Dark token `rgba(173,216,230,.15)` is unchanged.
- `LottieHeroSizingTest` gained a regression test: light center > 12/255 and 60 % stop > 8/255
  over SnowField.

**Files:** `ui/theme/Color.kt`, `ui/components/PenguinLottieStage.kt`,
`test/.../LottieHeroSizingTest.kt`, docs/memory.

**Verification:** JVM **648 / 0 failures / 0 errors / 12 skipped** (55 files);
`:app:assembleDebug` BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**.
APK **34,184,146 bytes**, SHA-256 `e437494f…63263c26`; `adb -s <old-ip>:45785 install -r`
→ **Success** at **2026-12-01 19:07 IST**, old process force-stopped. Owner light-theme QA remains
**UNVERIFIED**; no screenshots were taken.

## Previous task — UI-7 circular glow + responsive rebalance (uncommitted, 2026-12-01)

Fixes the owner's "square dabba", oversized Answer hero and phone/tablet sizing feedback. No
dependency, asset, route, Room/prompt/streaming or chat-state change.

- **Square cause:** the stage's `GraphicsLayer` + `BlurEffect` shadow had rectangular layer bounds
  and edge-clamped blur, so it read as a box behind the art (strongest in light theme's black
  15 %). The Lottie assets are transparent; no repack was needed.
- **Fix:** `PenguinLottieStage` now draws only a true `drawCircle` radial gradient, radius
  `minDimension / 2`, last stop transparent. `GraphicsLayer`, `BlurEffect`, `ColorFilter`,
  `drawRect` and the `lottieShadow` token were removed. No square/corner/border remains.
- **Home sizing:** `homeMascotSizeDp()` = 72 % width, cap grows 240 → 320 dp. 320 dp content →
  196, 360 → 225, tablet column → 320. Old 220–280 fixed cap is gone.
- **Answer sizing:** `chatHeroSizeDp()` = 72 % width, cap 280 → 360 dp. 320 → 230, 360 → 259,
  412 → 280, 640 → 320, 800+ → 360. The hero is ~80 dp smaller on a normal phone.
- **Answer spacing/layout:** fixed 96 dp text reserve replaced by `weight(1f, fill = false)` +
  `BoxWithConstraints`; copy is measured first, hero gets the real leftover height, and a 24 dp
  top gap separates it from "Let's begin!". Body max width 480 dp.
- **Small/short screens:** hero yields to height; Home remains vertically scrollable; no text,
  button or composer overlap/clipping.
- **Tests:** `LottieHeroSizingTest` covers 320/360/412/552/640/800/1000 dp widths and 220/180 dp
  short-height cases.

**Files:** `ui/theme/Dimens.kt`, `ui/theme/Theme.kt`, `ui/theme/Color.kt`,
`ui/components/PenguinLottieStage.kt`, `ui/components/PenguinChatEmptyState.kt`,
`ui/screens/PlaceholderScreens.kt`, new `test/.../LottieHeroSizingTest.kt`, docs/memory.

**Verification:** JVM **647 / 0 failures / 0 errors / 12 skipped** (55 files);
`:app:assembleDebug` BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**. Final APK **34,184,146 bytes**, SHA-256
`fffb832f…1d4d24b`; `adb -s <old-ip>:45785 install -r` → **Success** at
**2026-12-01 18:53 IST**, then old process force-stopped. Owner light/dark QA remains
**UNVERIFIED**; no screenshots were taken (owner request).

**Superseded:** UI-6's layer shadow, 220–280 dp Home and 300–380 dp Answer details below/in
`changelog.md` are historical. The composer `inputSurface`, transparent assets, looping,
reduced-motion fallback and subject gating are still current.

## Previous task — Chat no-subject Lottie empty state (uncommitted, 2026-12-01)

> Historical: the plate and 188–260 dp size below were replaced by UI-6 above. The blank-plate
> root cause and single-composition-JSON rule remain current.

Integrated the supplied `chat-answer-no-subject.lottie` into Answer Maker only when no subject is
selected. No route, dependency, Room/prompt/streaming change, and no unrelated screen edits.

- **Blank-plate bug and root cause:** the first integration showed a blank rounded plate. Lottie
  6.6.0 parses **every** non-manifest `.json` in a dotLottie ZIP and keeps the last one. The
  supplied archive ended with a LottieFiles state-machine JSON; Lottie parsed it as an empty 0×0
  composition, replacing the desk scene (and bypassing the fallback because the composition was
  non-null).
- **Repack:** `assets/chat-answer-no-subject.lottie` now contains only `manifest.json` (no
  stateMachines) and `a/animation.json`; animation JSON is byte-identical. **9,041 bytes**, SHA-256
  `4b9f286d…0af628`. No feature lost: Compose owns looping and Lottie 6.6.0 has no state-machine
  runtime.
- **Shared stage:** new `ui/components/PenguinLottieStage.kt` owns the `mascotPlate`, asset load,
  `ContentScale.Fit`, loop, reduced-motion/error static fallback and cleared semantics.
  `PenguinHomeMascot` is now a thin circular wrapper; Home's 196–248 dp behaviour is unchanged.
- **Chat empty state:** new `ui/components/PenguinChatEmptyState.kt`; 16 dp rounded plate (a circle
  would clip the desk legs), stage = 66% of available width clamped to **188–260 dp**, also capped
  by available height (min 132 dp); caption/body reuse existing typography and spacing.
- **Visibility:** `ChatScreen` shows it only when `messages.isEmpty() && subject == null`. Selecting
  a subject swaps to the original static `EmptyState`; clearing the subject with no messages brings
  it back. Existing pickers, chapter, draft, attachments and send are untouched.
- **Guidance:** copy “Let's begin!” + “Pick a subject above…” repeats the target, so the final
  pencil gesture toward the Subject chip is not the only cue.

**Files:** `app/src/main/assets/chat-answer-no-subject.lottie` (new, repacked);
`ui/components/PenguinLottieStage.kt` (new); `ui/components/PenguinChatEmptyState.kt` (new);
`ui/components/PenguinHomeMascot.kt`; `ui/screens/PlaceholderScreens.kt`;
`LottieAssetTest.kt` (new); `ChatLottieParseTest.kt` (new).

**Verification:** JVM **644 / 0 failures / 0 errors / 12 skipped** (54 files);
`LottieAssetTest` 2/2 (archive/layers plus exactly one composition JSON); on-device
`ChatLottieParseTest` XML **1 test / 0 failures** (21 layers, 144 frames; Gradle task still exits 1
because of the known wireless-ADB bug). `:app:assembleDebug` green; final APK installed on
TB336FU. Owner visual QA is the only remaining acceptance step. Per owner request, no screenshots.

## Previous task — Home Lottie hero (uncommitted, 2026-11-30)

Integrated the supplied `home.lottie` into the existing first-run Home; no new route, dependency,
Room/prompt/streaming change, and no unrelated screen edits.

- **Asset:** `app/src/main/assets/home.lottie` is the supplied **dotLottie ZIP unchanged**
  (13,704 bytes; `a/animation.json` is 1024×1024, 24 fps, 144 frames = 6 s). Lottie 6.6.0 already
  detects ZIP assets, so `LottieCompositionSpec.Asset("home.lottie")` is sufficient; no raw-JSON
  conversion. Transparent background; navy penguin, cream books, brass key/halo.
- **Component:** `ui/components/PenguinHomeMascot.kt` draws the loop on the existing circular
  `LocalPenguinColors.mascotPlate`, so the dark penguin remains legible in dark theme. It uses
  `rememberLottieComposition`, `animateLottieCompositionAsState(IterateForever)` and
  `LottieAnimation(ContentScale.Fit)`.
- **Responsive size:** `WelcomeHome` uses `BoxWithConstraints`; stage = 70 % of the content width,
  clamped to **196–248 dp** (`HomeMascotSizeMin/Max` in `Dimens.kt`). The full 1024 square is
  fitted, preserving the artist's padding; key/books are not cropped. Fixed stage size avoids a
  layout jump when the asset loads.
- **Safety/accessibility:** while loading, on failure, or when
  `Settings.Global.ANIMATOR_DURATION_SCALE == 0`, the same plate shows static `penguin_nobg`.
  The whole stage clears semantics (decorative; heading/copy carry meaning).
- **Lifecycle/performance:** the composition is remembered/cached by Lottie and disposed with Home;
  drawing uses the Compose frame clock, not a separate animator, and the progress lambda is read at
  draw time so Home does not recompose every frame. The hero exists only in `WelcomeHome`;
  `ReadyHome` and all other screens are untouched.

**Files:** `app/src/main/assets/home.lottie` (new); `ui/components/PenguinHomeMascot.kt` (new);
`ui/screens/PlaceholderScreens.kt`; `ui/theme/Dimens.kt`; `HomeLottieAssetTest.kt` (new).

**Verification:** JVM **642 / 0 failures / 0 errors / 12 skipped** (53 files), including the two
asset-integrity tests; `:app:assembleDebug` green; APK contains `assets/home.lottie`
byte-identical to source (SHA-256 `aa8a827b…befe75`, 13,704 bytes). Offscreen frames 0/20/48/72/
96/120/143 were rendered for a visual sanity check (art inside circle, blink, sparkle/key lift);
this is **not** app runtime evidence. No device/emulator is connected, so first-run layout, theme
switching, playback and reduced-motion on hardware remain **UNVERIFIED**.

## Previous completed task — Phase 18.12 compact selectors (committed `874c804`)

Owner-approved compact selector redesign; **Subject and Chapter stay two separate, always-visible
selectors** (the owner explicitly rejected merging them). No route, dependency, Room, prompt or
streaming/scroll change.

- **Chips:** one 48 dp row; each chip has a 32 dp filled 12 dp control (not a nav pill) and a
  48 dp tap box. Value-only labels `Subject`, `All chapters`, `Chapter` (required Exercise chapter
  shows `Chapter`). `surfaceVariant` fill + 1 dp outline, no elevation, single line with ellipsis;
  the whole chip opens the existing `PickerSheet`. Press feedback is a color change inside the
  visible chip (`indication = null`), so the 48 dp rectangle never flashes.
- **Chapter disabled** until a subject exists. Disabled label keeps `onSurfaceVariant` on a
  `surfaceContainer` fill (5.48:1 light) instead of 0.38 alpha, which was unreadable.
- **Caps:** compact 45% (148 dp at 328, 130 dp at 288), wide 55%; two caps + 8 dp gap fit 320/360.
  Reading column is **1000 dp** again (owner rejected the 800 dp visual after QA): 78% at 1280.
- **Buddy mode:** header segmented pill removed. A 28 dp visual / 48 dp touch chip below the
  composer toggles `⇄ Hinglish` / `⇄ English` directly through persisted `buddyMode`; absent on
  Answer and Exercise. No sheet.
- **Shapes:** `SurfaceShape = 16 dp` for surfaces, `SelectorChipShape = 12 dp` only for these form
  chips, `PillShape = full` for nav/action pills. M3 slots map to 16; sheets, composer, drawer,
  toast, cards, dropdown, buttons and citation panels use the surface role; segmented selection is
  quiet `secondaryContainer`.
- **A11y:** chips/mode expose full descriptions + `onClick` labels; picker rows expose
  `selected` + radio role; decorative selected check is excluded.

**Projected geometry:** header 167 dp (39 status + 64 top bar + 64 filter row; old 263), footer
+48 dp, height ~498 dp = **62.3%** (old 450 = 56.3%); width 1000/1280 = **78%**. Exact device
measurement awaits owner screenshot.

**2026-11-29 follow-up (after first install):** the owner rejected the 800 dp width as a centred
portrait box; restored the prior **1000 dp** adaptive cap. The selector chips were refined into
filled 12 dp form controls (vs the full tool pill), and the rectangular ripple that exposed the
48 dp hit box was removed in favour of an inside-chip press color. JVM tests were re-run green.

**Files:** `Dimens.kt`, `Shape.kt`, `SelectorChipModel.kt` (new), `FilterRow.kt`,
`ChatWidgets.kt`, `PenguinSheets.kt`, `PenguinButtons.kt`, `PenguinTopBar.kt`,
`PenguinDrawer.kt`, `PenguinDropdownMenu.kt`, `PenguinToast.kt`, `CitationSheet.kt`,
`ToolCard.kt`, `PlaceholderScreens.kt`, `TokenGallery.kt`; tests
`Phase18_12SelectorChipTest.kt` (new), `PenguinTokenTest.kt`, `StateFoundationTest.kt`.

**Verification:** JVM **640 / 0 failures / 0 errors / 12 skipped** (52 files);
`:app:assembleDebug` green; installed TB336FU 2026-11-29 16:47 (SHA-256 `473f77fd…158ed2`).
Lint was not re-run after the shape sweep at that time. No screenshots/taps/instrumented tests by
the agent. Committed as `874c804`.

## Last completed task — UI/UX refresh (uncommitted)

Implemented the approved design audit as a minimal-diff Compose change. No new route, dependency,
prompt, Room schema or migration.

- **First run:** Home is a state-driven welcome (`isSetup == false`) with a setup CTA; `OpenSettings`
  sets `settingsWelcome`, so the sheet shows "Welcome to PenguinIQ AI", privacy copy, class/key
  fields and **Start studying**. It is not a new route.
- **Home:** duplicate tool pill removed; 40 dp tool icon plates, clearer descriptors and full-row
  targets; static class context; Class 12 visible/disabled with "Coming soon".
- **Settings:** no auto-focus; 48 dp controls; visible debounced save status
  (`Saving… / Saved on this device / Couldn't update…`); dynamic missing-field message; accurate
  backup/privacy copy; Class 12 disabled.
- **State:** `SetApiKey` updates memory immediately, debounces the Keystore write 300 ms, clears
  immediately on blank, guards stale events and rethrows cancellation. `isSetup` now requires
  `isValidApiKeyFormat`, matching the request gate.
- **Chat/exercise:** visible Subject/Chapter labels, dynamic composer placeholder and blocked-send
  reason, 760 dp centered reading column at the time (now 1000 dp; see Latest follow-up);
  exercise replace asks for confirmation.
- **History/drawer:** truthful "Go back" empty state, single `popBackStack()`, visible metadata,
  48 dp delete, drawer class context.
- **Accessibility/theme:** stronger outline token for AA UI contrast, 48 dp segments/dropdowns
  (citations are now 40 × 48 dp text links), decorative mascot excluded from semantics,
  reduced-motion splash fallback.
- **Copy:** MSBSHSE/HSC Class 11 only, no NCERT/11-12 claims, corrected quota/help/privacy/photo
  wording; quota errors do not suggest another account.

**Verification:** JVM `630 / 0 / 0 / 12 skipped`; `assembleDebug` +
`assembleDebugAndroidTest` success; `lintDebug` 0 errors / 42 warnings / 3 hints.
**Device:** debug APK installed on TB336FU (20:10); `GoldenPathTest` and structured visual QA remain **UNVERIFIED**.

## Previous completed task — P0 streaming/scroll

Implemented the approved **P0 streaming/scroll** slice after proving the streaming path was
`O(N²)`: every delta copied the whole answer, and every UI tick re-processed the whole document
for SVG/math/emphasis. Scrolling compounded the cost because live blocks remounted and the list
followed the top of a growing item.

Changes (committed in `1978f25`):

- `StreamingPatchGate.kt` (new): 16 ms latest-wins gate; check happens **before** the visible
  string is built, so a rejected delta allocates nothing. `buildStreamingPatch()` appends the
  caret only after acceptance.
- `AppViewModel.kt`: `streamReply` accumulates in a `StringBuilder`; terminal path converts once;
  exercise stream has its own gate; `settle()` stamps the gate.
- `StreamingRenderCache.kt` (new): append-only cache. Settled blocks are frozen; only the active
  suffix is rebuilt; caret-only movement leaves settled blocks alone; replacement/CR reseeds.
- `AiRichText.kt`: `withFrameNanos` sampler (replaces 45 ms `delay`), stable keys, plain-text
  fallback branch, theme cached per colour scheme.
- `StreamRender.kt`: `activeTailRenderMode()` (open fence / odd `$$` / open table) with 6,000-char
  heavy and 12,000-char plain ceilings; fixed trailing-newline table detection.
- `SvgBlocks.kt`: `RenderBlock.Text` gains `plain`/`monospace`; open ` ```svg ` fence at EOF no
  longer throws.
- `ScrollFollow.kt` (new) + `PlaceholderScreens.kt`: bottom-anchored follow based on the last
  item's bottom gap, real list-end check (`!canScrollForward`), user-drag vs programmatic-follow
  distinction, and a force-follow path for new messages.
- Tests: `StreamingPatchGateTest` + `StreamingRenderCacheTest`; suite now 629 tests.

## Latest addition — SVG-P0 (2026-11-28)

The owner reported that the remaining occasional scroll freeze seems to happen around **SVG
diagrams**. Pre-fix `framestats` showed 1.4–2.9 s frames whose **traversal** phase was 1.0–1.25 s
while draw-record was 0.1–100 ms and GPU 2–6 ms, so the block was main-thread measure/layout.

`KsvgDiagramRenderer.parse()` used to run `SvgSanitizer.check`, `SvgQuality.polishSvg`,
SHA-256 cache-key calculation and cache lookup on the caller (main) thread; only
`SVG.getFromString` was inside `withContext(Dispatchers.Default)`. The entire preparation pipeline
is now inside that dispatcher. No visual or cache behaviour changed.

A **1 ms ART sampling trace** was used during diagnosis and caused an ANR on the debug build. The
profiler was stopped immediately; it was diagnostic overhead, not a product regression. Do not use
that profiler again for this UI-freeze class (KI-T2).

## Latest addition — SVG-DRAW (2026-11-28)

The remaining freeze was **not** preparse anymore: `KsvgDiagramRenderer.draw()` called
`SVG.renderToCanvas()`, which in KSVG 1.0.0-beta03 calls `RenderScene.build(...)` on **every**
call. So every scroll frame rebuilt the whole SVG render tree. Measured on a dense fixture:
`first=42.15 ms`, `later=2.47 ms`.

Fix in `ui/markdown/DiagramRenderer.kt`:

- `ParsedDiagram` owns one `KSVGDrawable`; `draw()` calls `setBounds(...)` + `drawable.draw()` so
  the scene is reused and only the viewport changes (card vs. fullscreen).
- `parse()` creates the drawable on `Dispatchers.Default` and **prewarms** the scene there into a
  discarded 512 px software `Picture`. Main-thread first draw is now **1.92 ms** (later **1.65 ms**);
  parse incl. prewarm is **173.87 ms** off-main. The 1.2 s timeout covers XML parsing only, so a
  slow prewarm can never reject a valid document. If prewarm fails, normal lazy drawing still
  works.
- New tests: `SvgParseTest` proves cache hits return the same drawable; `DiagramRenderTest` adds
  `diagram_letterboxes_instead_of_stretching` and uses a manual clock for the streaming-pending
  case (the frame sampler never idles while streaming).

## Current focus

**F-01…F-07 are implemented in the working tree, uncommitted.** Source/JVM/build evidence is
complete (677 tests, debug + optimized release builds, lint 47 warnings/3 hints). The only
remaining gate is the owner's device QA; no new APK was installed this session. HEAD is
`f904598`; do not commit/push until asked.

## Incomplete work / open items

1. **Owner QA (only gate):** install the fresh debug APK and run the F-01…F-07 checklist in
   `current-state.md` `NEXT ACTION`.
2. **Release signing** is still undecided; `app-release-unsigned.apk` is not installable as-is.
3. **Rejected asset:** `exercise-subject-chapter-selected.lottie` must remain absent. The UI-11
   `exercise-subject-selected.lottie` is the single Exercise post-subject hero.
4. **After sign-off:** run `python3 scripts/validate-memory.py`, keep it PASS/WARNING-only, then
   commit only if the owner explicitly asks.
5. If a new freeze appears, use low-overhead evidence (`dumpsys gfxinfo`, `framestats`); never use
   `am profile --sampling 1000` (KI-T2).

## Files most relevant now

| Path | Why |
|---|---|
| `net/RemoteConfigManager.kt` | version gate on cache + refresh |
| `net/RealFacade.kt` | provider/retrieval fail-closed gates, title-log hygiene |
| `ui/state/LatestWriteGate.kt` | newest-wins writes + serialized deletes |
| `ui/state/AppViewModel.kt` | wiring for prefs/session gates and draft debounce |
| `ui/state/SessionRepository.kt` | Room transaction + write mutex |
| `data/ImageStore.kt` | IO-dispatched, capped image fallback |
| `app/build.gradle.kts` | R8 release optimization |
| `gradle/libs.versions.toml` | explicit `lifecycle-runtime-compose` |
| `ui/components/PenguinTopBar.kt` / `ui/theme/Dimens.kt` | 48 dp pill hit target |

## Verification performed

- `./gradlew :app:testDebugUnitTest` → **677 / 0 failures / 0 errors / 12 skipped** (58 files).
- `./gradlew :app:assembleDebug` → SUCCESSFUL; debug APK 29,707,808 B, SHA-256 `b1cfcd71…3145eb`.
- `./gradlew :app:assembleRelease` → SUCCESSFUL; unsigned 5,455,956 B, SHA-256 `a67862ce…d3ee4d`.
- `./gradlew :app:lintDebug` → **0 errors / 47 warnings / 3 hints**.
- Device APK was **not** installed this session; earlier Lottie XML evidence still applies.

## Tests remaining

- Owner device QA: F-01 flags/version gate, F-02 drafts/sessions, F-04 oversized image, F-06/F-07
  lifecycle/touch, chapter search, splash motion.
- Optional full instrumented suite on USB only; wireless reports false failure (KI-T1).

## Exact next action

Ask the owner to install and review the fresh debug build, fix only reported issues, then run the
memory validator and commit **only if explicitly approved**. Do not take screenshots or drive the
device UI.

## Previous work context (still true)

SVG diagrams render in all three tools; prompts are v2; M0–P1c are committed through `9bdfa64`, and
all P1d/P0/SVG/docs work is in `test-branch` at `1978f25`. Diagram QA (card while streaming,
sharp/no stretch, fullscreen zoom, broken card, exercise stimulus, dark paper) remains owner-owned.
