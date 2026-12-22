# Changelog — PenguinIQ AI

> Meaningful, chronological history. Trivial edits are omitted. Verification is stated only
> where it was actually performed (source: git history + `current-state.md`).
> A commit hash is given where it helps locate the change.

---

## 2026-12-22 — v1.1.0 production release published from main (test-branch intact)

**WHAT:** version bumped to versionCode 2 / versionName "1.1.0" (`app/build.gradle.kts`, bundled `updateLatestVersionCode = 2`, generator default 2, README current-version/whats-new + Gemini-only key correction). `main` advanced by exactly ONE consolidated commit `2b97eab` (`release: v1.1.0`) on top of unchanged first commit `f3fb86b` via the D-061 allowlist transfer in a temp worktree — no merge/fast-forward/rebase, no internal paths (`.agent-memory/`, `docs/`, `AGENTS.md`, hooks, fonts sources), no secrets (`key.properties`, `local.properties`, `app/google-services.json` stay ignored). Tag `v1.1.0` -> `2b97eab`; GitHub Release published from `main` with signed `PenguinIQAI-v1.1.0.apk` (5,920,570 B). `test-branch` untouched (still `4441344` + pre-existing Phase 2 working-tree changes).
**VERIFICATION:** main-worktree `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` BUILD SUCCESSFUL; JVM **722 / 0 failures / 0 errors / 12 skipped** (one `RendererPerformanceTest` timing flake 3.17x vs 3.0x in first main run, passed isolated + full rerun — threshold flake, no source change); lint **0 errors** (51 warnings / 3 hints, all pre-existing classes); `apksigner` v2 verified, cert SHA-256 `6578aa9e…` matches RECOVERY.txt. Release APK installed fresh on TB336FU (debug uninstall first, owner-approved; API key reset on device) and launched (pid alive, no fatal check needed — manual device test is owner's). Remote Config: Step 1 schema2 `rc-v4-announce` **published by owner** for `penguiniq_config_v1` on 2026-12-22 (v1.0 installs announce v1.1.0); schema3 `rc-v4` payload prepared under `~/PenguinIQAI-signing/release-v1.1.0/` for Step 2 after most users update.

## 2026-12-22 — About logo frame matched to badge artwork (uncommitted, owner review gate)

**WHAT:** `AboutIdentity` frame in `ui/screens/AboutScreen.kt` changed from `CircleShape` to `RoundedCornerShape(AppLogoFrameRadius)` with `AppLogoFrameRadius = 26.dp`. The badge PNG (`penguin_logo_badge.png`, 1024×1024) plate corner was measured at ~175 px (≈17% of canvas, all four corners); at the displayed 96 dp the plate radius is ~16.4 dp, and the 112 dp frame sits ~9.6 dp outside the plate on every side, so 26 dp keeps the gap uniform (concentric) instead of pinching at corners. Frame/logo sizes (112/96 dp), `primaryContainer` colour, centred `Box`, and null content description unchanged; social badges stay circular.
**VERIFICATION:** `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` BUILD SUCCESSFUL; JVM **722 / 0 failures / 0 errors / 12 skipped** (60 files); lint **0 errors / 52 warnings / 3 hints**. Debug APK `30,540,583 bytes`, SHA-256 `df24d32920c0dc5cd5f1700a4cb787f320d43cf96ab0ec46f006c9224b5ab3c5`. No screenshots/device install; owner visual QA pending. **Uncommitted/unpushed with the Phase 2 tree.**

## 2026-12-21 — Phase 2 "Ink & Ice" app-wide visual redesign (uncommitted, owner review gate)

**WHAT:** real visual redesign of the whole app on `test-branch`: new Ink & Ice palette with explicit surface-container roles in dark/light (`Color.kt`, `Theme.kt`), editorial Manrope/Caveat scale (`Type.kt`), deliberate shape family (8/12/16/20/28, 24 dialog, 6dp bubble tail, 28dp sheet top; `Shape.kt`), and page/card/section rhythm tokens in `Dimens.kt`. Redesigned every screen — Home welcome + ready, Chat (AI cards, composer, attachments, message spacing), Exercise (paper header/card/dialog), History (individual session cards), Splash, About (brand hero + editorial cards + larger social badges), Help (hero, numbered FAQ cards, community CTA) — and all shared components: buttons, top bar, tool cards, filter chips, drawer, settings/picker sheets, usage card, delete/alert dialogs, toast, dropdown, citation chips/sheet, empty states, coach/first-answer cards, Lottie ring. Added reusable `AiMessageCard` and `PenguinAlertDialog`; fixed misaligned primary label and blank attach thumbnail from the audit; refreshed stale copy and moved usage-left formatting into strings. Business logic, navigation, ViewModels, Room v7, DataStore, API/auth/persistence, dynamic placeholders and test tags are preserved.
**VERIFICATION:** `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` BUILD SUCCESSFUL; JVM **722 / 0 failures / 0 errors / 12 skipped** (60 files); lint **0 errors / 52 warnings / 3 hints**. Debug APK `30,540,583 bytes`, SHA-256 `dd9b0182e0fdb485962507861b8e1abf7d5eb2897df6a3cd3653e4fa4e908bec`. No screenshots; no device install. Instrumented tests not run (they would install on the owner's device). **Uncommitted and unpushed; STOP for owner approval.**

## 2026-12-21 — Premium polish pass: typography scale, resources, 48dp targets, headings

**WHAT:** application-wide low-risk polish on `test-branch` (no screenshots taken; owner visual
verification pending). Completed the M3 typography scale (display/headline/title/body/label all
explicit Manrope), added shared motion/border/handle/toast tokens, fixed sub-48dp interactive
targets (toast Undo, CoachBubble, AttachChip thumbnail wrapper), moved hardcoded UI copy to
`strings.xml` (Generating, top-bar/drawer/filter/diagram/citation/delete/toast strings), added
TalkBack `heading()` semantics to Home/About/Help/sheet/TopBar titles, gave dialogs the shared
`SurfaceShape`, and resource-ised delete/citation page labels. Business logic, navigation,
persistence and the Gemini waterfall are unchanged.
**VERIFICATION:** skills read (official Android edge-to-edge/adaptive/performance/testing,
Mobile-UI-UX, Android design layout skills, Chris Banes Compose skills, Guillem Android UI/
accessibility/performance). JVM **722 / 0 failures / 0 errors / 12 skipped** (60 files);
`lintDebug` BUILD SUCCESSFUL; signed release APK `c15fe7f0...` built. No screenshots or
emulator visual inspection performed.

## 2026-12-21 — Error copy: Gemini server wording (not PenguinIQ server)

**WHAT:** replaced misleading student-facing Unknown-error copy
(`PenguinIQ AI's server didn't respond` / `PenguinIQ AI didn't send an answer`) with accurate
Gemini wording (`Gemini's server is busy right now` / `Gemini didn't send an answer`) in
`FriendlyErrors` and the ViewModel fallbacks; pinned tests updated. No behaviour change: 5xx
still maps to `Unknown(httpStatus)`, mid-stream partial text is still preserved.
**VERIFICATION:** targeted friendly/facade tests pass; full JVM suite **722 / 0 failures /
0 errors / 12 skipped** (60 files). Committed and pushed on `test-branch` only.

## 2026-12-21 — Honest per-model counting and tiny answering-model label

**WHAT:** owner reported the new Settings quota card showing impossible pairs such as
"11 of 500 · 569 left". Root cause: the legacy aggregate Answers row still used total attempts
against the 500 Flash-Lite floor limit while the combined remaining already summed waterfall
pools. Settings waterfall mode now hides the aggregate row and shows only per-model RPD rows;
combined remaining is the sum of positive per-pool remainders. Counting itself was already
per-attempt (every real HTTP call increments its candidate pool; health-skipped models count
nothing). Each completed AI reply now carries `GenerationResult.modelId` through the tool
engines/facade/ViewModel into Room v7 (`messages.modelId`, `MIGRATION_6_7`) and exercises into
`sessions.exerciseModelId`; the existing footer meta row shows the display name inline with no
extra height (diagram-retry model captured honestly too). Legacy replies read null (no label).
**VERIFICATION:** JVM suite green (722 tests) after fixes; `Migration6To7Test` compile-gated
(owner device run pending); signed release APK `56a70bb1...` installed on TB336FU over the
existing install and launched (history/keys preserved). Committed on `test-branch` only.

## 2026-12-21 — Gemini waterfall on test-branch (thinking OFF, IST reset)

**WHAT:** `test-branch` generation now tries Helium first, then Hydrogen, 3.8 Flash, 3.6 Flash, with
3.5 Flash-Lite as the proven floor. Thinking is forced OFF on every generation call with the
per-model live-verified format (Helium/3.6/Flash-Lite `MINIMAL`; Hydrogen/3.8 `thinkingBudget=0`;
Gemma titles keep lowercase `minimal`). Failover happens only before the first streamed token
(15s first-token deadline); after a delta the model never changes. Persisted key-scoped health
(`ModelHealth.kt`, hash-only scope): RPD 429 exhausts to PT midnight, short 429 burst retries
once then cools down, 503 cools down 10 minutes, 404 skips 24h; auth/network/validation never
switch. Embeddings stay fixed to `gemini-embedding-2`. Remote Config schema 2 -> 3
(`fallbackModels`, per-model limits 20 for top models) mirrors the Firebase script. Settings
shows the active Gemini model, per-model counts and an IST (Asia/Kolkata) reset label instead of
fixed "1 PM IST" copy. Buddy variables gained the whole-reply language guard (top + after units).
**VERIFICATION:** Phase 0 live matrix on the owner's key (formats/TTFT above; Helium long-prompt,
Hinglish-with-units, SVG and vision probes were 503-blocked at test time and remain device-check
items). JVM **722 / 0 failures / 0 errors / 12 skipped** (60 files, +10 waterfall tests);
`RendererPerformanceTest` flaked once under parallel load and passed in isolation and in the
full rerun. Signed release APK rebuilt, installed on TB336FU over the existing install
(history/keys preserved) and launched. Committed on `test-branch` only; FreeAI branch untouched,
nothing pushed or merged.

## 2026-12-11 — Firebase generator fix: gemma provider added to DEFAULT_PROVIDERS

**WHAT:** found while preparing the owner's rc-v5 payload paste: `scripts/generate_firebase_config.py`
carried only the `gemini` provider despite its "must match defaultProviders()" comment, so a
generated payload would have activated schema-2-valid but dropped `gemma` on fetching installs
(live console payload is still rc-v1/schema 1/v1 prompts, rejected by validation → bundled
kept, so users were unaffected). Added the `gemma` entry mirroring Kotlin `defaultProviders()`;
regenerated rc-v5 payload verified: schema 2, providers `[gemini, gemma]`, prompt SHA-256s equal
to bundled assets, update fields blank/latest=1. Fix is on `test-branch`; the copy on `main`
updates with the next release transfer.

## 2026-12-11 — v1.0 official release published (signed APK, public repo)

**WHAT:** website integrated (`OFFICIAL_WEBSITE_URL` = `https://penguiniq.pages.dev`) and the
full production-polish pass committed on `test-branch` (`9c69b7e`, pushed). Production
signing configured: keystore generated outside the repo at `~/PenguinIQAI-signing/` (backup
with `RECOVERY.txt`), repo-root `key.properties` gitignored and pointing at it (D-060).
Verified: JVM **712 / 0 / 0 / 12 skipped**, lintDebug pass, signed release APK **5,875,870 B**
(SHA-256 `73aa7096…`), apksigner v2 + certificate fingerprint matches backup; installed on
TB336FU (debug uninstalled first — signature change resets app data), launched clean, About
website row verified opening the site in the browser. `main` rebuilt as a single orphan
commit `f3fb86b` (227 files, allowlist only — no `docs/`, `.agent-memory/`, `AGENTS.md`,
`ROADMAP.md`, `instructions.md`, migration guide, `fonts/`, hooks or validator scripts) and
force-pushed; GitHub Release **v1.0** created with `PenguinIQAI-v1.0.apk`; repo made PUBLIC
so students can download (D-061). Release page and APK URL verified HTTP 200 unauthenticated.
**RESULT:** first official publication complete; owner release-build QA pending on device.

## 2026-12-11 — Launcher icon at 0.8× after second owner QA round

**WHAT:** owner still found the 1.0× icon over-zoomed on the home screen. Foreground + legacy
mipmaps regenerated at 0.8× centred on `#D6E2EC`; installed and the third-party launcher
(`ginlemon.flowerfree`) force-stopped to bust its icon cache, then HOME shown.
**RESULT:** debug APK **30,787,007 B** (`578419b6…`), icon bytes verified in APK; owner
verdict pending. No release APK built or published.

## 2026-12-11 — Launcher icon back to native scale (1.0×)

**WHAT:** owner device QA: the D-057 1.12× plate scale read as over-zoomed on the home screen
(face felt cropped; About badge at native scale looked correct). Adaptive foreground + legacy
mipmaps + round crops regenerated at 1.0× — artwork exactly as designed, plate inset on the
`#D6E2EC` backdrop; full face verified inside even a circle mask. Installed on TB336FU and
launched for owner re-check.
**RESULT:** build + lint green (asset-only change; JVM suite unchanged), debug APK
**30,787,007 B** (`c6c2c20e…`), icon bytes inside the APK verified against source PNGs.
No release APK built or published.

## 2026-12-10 — Official logo applied (launcher icon + About badge)

**WHAT:** owner's `penguin-logo-new.svg` analysed (2048², 135 paths, 11 gradients, plate-style
icon artwork) and applied: new adaptive launcher foreground (432px PNG, artwork scaled 1.12× so
the plate is near full-bleed, backdrop `#D6E2EC`, no monochrome layer), legacy PNG mipmaps +
circle-cropped rounds, old Android-template icon (green grid) deleted. About header now shows
the new badge (`penguin_logo_badge.png`); the transparent `penguin_nobg.xml` cutout remains for
empty-state and Lottie/splash fallbacks. Clean source SVG kept at `docs/assets/penguin-logo.svg`.
**RESULT:** build + lint green, JVM 712 tests unchanged/green, debug APK **30,787,007 B**
(`c85de865…`). Circle-mask simulation verified (eye/beak/tuft stay in safe zone). Tablet
install pending (device disconnected); no release APK built or published.

## 2026-12-10 — Update dialog rework (website + 7-day snooze), key tutorial, README + screenshots

**WHAT:** (1) Update announcement destination is now the official website: payload `updateUrl`
falls back to the single `OFFICIAL_WEBSITE_URL` constant in `net/RemoteConfig.kt` (empty until
the site is live); `AboutLinks.website` derives from the same constant. (2) "Later" snoozes the
same version for 7 days (`updateSnoozedVersionCode`/`updateSnoozeUntilMs` prefs, legacy
seen-marker migrated on read) instead of dismissing forever; newer versionCodes always show.
Dialog button now reads "Open download page". Bundled + generator `updateUrl` defaults emptied.
(3) Settings/welcome sheet: three numbered API-key steps above "Get a free key" plus a
"Watch the video tutorial" button (YouTube Short, `KEY_TUTORIAL_VIDEO_URL` in PenguinSheets).
(4) Root README rewritten in simpler language with the six fresh owner screenshots embedded
(copied into `docs/screenshots/`); capture guide updated — fresh captures only, because stale
screenshots earlier the same day proved a menu-popup "bug" that does not exist in current
code (menu code was NOT touched). (5) Two stale "Tutorial/InfoSheet" drawer comments fixed.
Also verified from the fresh screenshots: pills centred in all three tools.

**RESULT:** JVM **712 tests** (0 failures, 0 errors, 12 skipped; update-decision tests 4 → 6),
lint **0 errors / 41 warnings**, debug APK **30,209,103 B** (`be5579c3…761b19f`). Tablet
install pending: wireless ADB stopped advertising on 2026-12-10 evening (owner to re-enable
Wireless debugging on TB336FU). No release APK built or published.

**WHY:** owner review of fresh screenshots: website as the single update destination (URL
configurable in one place), reminders must not disappear forever after one tap, and first-run
students need guided API-key help. README must be beginner-readable with real screenshots.

## 2026-12-10 — Release-ready pass: centred pills, update announcements, cleanup, docs

**WHAT:** (1) Subject/Chapter pills are now centred as a group in `FilterRow` (Box centred
around the horizontally-scrollable Row; still capped/scrollable when they do not fit).
(2) Update announcement system: `WirePayload` gains optional
`updateLatestVersionCode`/`updateTitle`/`updateBody`/`updateUrl` (defaults off, old payloads
still decode), pure decision `updateAnnouncementFor(...)` in `net/RemoteConfig.kt`, shown once
per version from `RootShell` after splash with Download/Later; seen-marker
`updateSeenVersionCode` in prefs survives restarts; rechecked after every Remote Config
activation. `scripts/generate_firebase_config.py` gained matching CLI flags.
(3) Cleanup: 20 dead strings, 2 dead colors, old `penguin*` drawable/animator removed
(grep-verified zero references), 2 unused imports, stale Learn-screen string section header;
lint warnings 68 → 41, still 0 errors. (4) `AboutLinks.website` placeholder (null) with a
conditional About row — one-line change when the owner shares the site URL.
(5) Repo docs: root `README.md`, `LICENSE` (MIT), `docs/RELEASE_WORKFLOW.md`,
`docs/screenshots/README.md` capture list. NO release APK was built or published, per owner
instruction; debug build only, installed on TB336FU for QA.

**WHY:** owner asked for centred pills, a real What's-New mechanism coordinated with the
GitHub-Releases download flow, code cleanup, and open-source documentation before finalizing.

**RESULT:** JVM **710/710** (0 failures, 12 skipped; +4 announcement-decision tests),
`assembleDebug` green (APK **30,207,719 B**, SHA-256 `cf6f48d98ade4cc724c2024191f687fc…`),
lint **0 errors / 41 warnings / 3 hints**. Installed on TB336FU 15:40 and launched; owner QA
of the centred pills pending. Nothing committed.

## 2026-12-09 — Flag/report UI removed entirely (owner request, uncommitted)

**WHAT:** at the owner's explicit request, the flag-a-answer feature was removed end to end:
the flag icon in the answer action row (`PenguinIcons.Flag`), every `onReport` plumbing line
through `AiMessageMetaRow`/`MetaActionRow`/`MetaActionIcons`, `ChatScreen.onReportProblem`,
the `OpenFeedback`/`CloseFeedback`/`SubmitFeedback` events and their ViewModel branches, the
`feedbackDialogOpen` UI-state field, `PrefsStore.saveFeedback` and its two keys (last-reason /
last-note), the `FeedbackDialog.kt` component, and all ten `pg_feedback_*` strings. The Help
screen does not reference the feature, so no Help text depended on it.

**WHY:** owner instruction — "woh jo flag feature hai na, woh UI me se nikal de, humein nahi
chahiye kuch flag answer feature. Ensure kuch break na ho." The discussion about backend
delivery (Supabase RPC options) produced no code change before this removal.

**RESULT:** JVM **706/706** (0 failures, 12 skipped), `assembleDebug` green (APK **30,215,701 B**,
SHA-256 `f92d5d209ba4fdc0…`). Lint **0 errors / 68 warnings / 3 hints** (re-verified after
the removal). Install at 2026-12-09 evening
FAILED — TB336FU unreachable (wireless ADB `<lan-ip>` refused); APK is ready to
install when the device re-appears. Nothing committed.

## 2026-12-09 — Owner device-QA UI/UX fixes (uncommitted)

**WHAT:** after the owner's device session, eight UI/UX issues were fixed: (1) the filter-coach
bubble was a Box sibling of the selector pills and COVERED them — FilterRow is a Column now and
the pills stay visible; (2) source chips reverted to the original design (visible text = the
citation id, S1…Sn in Answer Maker; Learner Buddy citations now labelled B1…Bn to match the
B-labels its prompt already used, and the Buddy prompt's Sources line updated accordingly);
(3) the Learn screen was removed entirely (route, drawer link, data, tests, strings) at the
owner's request; (4) Help no longer claims a "Found a wrong answer?" flow — the flag icon now
genuinely exists in the answer action row and opens the local-only FeedbackDialog; (5) the
Help community CTA is a filled button with the WhatsApp glyph and a trailing arrow;
(6) coach marks and the first-answer card were made compact, tappable guidance bubbles
(one leading icon, one sentence, tap anywhere to dismiss, no separate close icon); (7) Learner
Buddy defaults to Hinglish (`BuddyMode.HINGLISH` in prefs + UI state defaults); (8) audit fix:
the duplicate "choose a subject" caption above the composer now only appears when history is
on screen (empty state + placeholder no longer triple-say the same thing).

**WHY:** owner device QA found oversized guidance banners hiding controls, chip design drift
(page labels instead of ids), a misleading Help section, and unclear first-time guidance.

**HOW:** compact `CoachBubble` (secondaryContainer, pointer icon, `onClickLabel = "Dismiss"`,
polite live region); `FirstAnswerCard` is one compact row; `FilterRow` fixed to Column;
Buddy citation ids relabelled in `ToolsEngine.LearnerBuddy` via `copy(citationId = "B${i+1}")`;
defaults changed in `PrefsStore`/`PersistedPrefs`/`AppUiState`.

**RESULT:** JVM **706/706** (0 failures, 12 skipped; −3 removed LearnModulesTest, +1 updated
default-mode assertion), `assembleDebug` green (APK **30,219,809 B**, SHA-256
`8856b34442b829b256daeb471683dc124ade1a4d62bb17effac018d83c0e8292`), lint **0 errors / 68
warnings / 3 hints**. Installed on TB336FU (`lastUpdateTime 2026-12-09 19:55:11`) and launched;
owner visual QA pending. Nothing committed.

## 2026-12-09 — Production-polish pass: Help + Learn + UX flags complete (uncommitted)

**WHAT:** implemented the remaining owner-approved production-polish items. New routes
`Routes.HELP` (`HelpScreen.kt`) and `Routes.LEARN` (`LearnScreen.kt` + pure-data
`LearnModules.kt`); the InfoSheet system retired end to end (composable, `MockAi.INFO`,
`InfoSheetKind`, `OpenInfo`, the `infoSheet` field and its test); the one-time first-answer card
under the first settled answer; the local-only feedback dialog with `PrefsStore.saveFeedback`;
and three inline one-time coach marks (`CoachBubble`) on the filter row, Exercise generate and
the Buddy reply-language chip. Learn CTAs follow the approved sample-state rule (empty draft
only; Exercise opens the subject picker when unset).

**WHY:** completing the production-polish plan the owner approved; Help/Learn as full-screen
routes per D-047-class decision (sheets cap at 78% and read cramped).

**HOW:** routes fade in via the existing 200 ms pattern in `AppNavHost`; drawer links navigate
directly; one-time flags live in `penguiniq` DataStore (`firstAnswerCardSeen`,
`coachFilterSeen`, `coachExerciseSeen`, `coachBuddySeen`) and restore on boot; feedback is
written only to `feedbackLastReason`/`feedbackLastNote` (local, capped, no logging).

**RESULT:** JVM **709/709** (0 failures, 12 skipped; +3 `LearnModulesTest`,
−1 retired `infoCopy` test); `assembleDebug` green — APK **30,230,161 B**, SHA-256
`3656f05764bbc0052eae27b70040e97b8655bdcb42e18083faf156d5baad7096`; lint **0 errors / 68
warnings / 3 hints**. TB336FU unreachable at session end — install pending.

**Verification:** commands `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:lintDebug` all run; results above.

## 2026-12-09 — Production-polish pass: About route + Font Awesome brand icons (uncommitted)

**Request:** ship the four official brand icons (WhatsApp, Instagram, GitHub, LinkedIn) inside a
real About screen, at a consistent 24 dp, with untouched geometry, content descriptions and no new
dependencies.

**Changes:**
- Four new VectorDrawables `res/drawable/ic_{whatsapp,instagram,github,linkedin}.xml`, produced by
  copying the `<path d>` from the official `@fortawesome/fontawesome-free@6` SVGs verbatim into a
  square 512 viewport (`translateX` 32 / 8) so each 448- or 496-wide mark keeps its proportions.
- New `ui/screens/AboutScreen.kt` and `Routes.ABOUT`; `DrawerLink.ABOUT` now navigates instead of
  opening the generic `InfoSheet` (HELP/LEARN keep the sheet for now).
- Social destinations collected in the private `AboutLinks` object. WhatsApp group, Instagram,
  LinkedIn and GitHub are all wired to the owner's supplied links.
- External opens go through a guarded `openUri`; if no browser/intent handler exists, one short
  toast (`pg_link_open_failed`) appears instead of a silent failure.
- CC BY 4.0 attribution line plus an accessible `License details` link (Font Awesome Free 6.7.2).
- Three new strings; `docs/project-context.md` §4 rows and review stamp.

**Verification:** JVM **707 / 0 / 0 / 12 skipped**; `:app:assembleDebug` and `:app:lintDebug` BUILD
SUCCESSFUL (lint 0 errors / 118 warnings / 3 hints, none in the new files). Debug APK installed
on TB336FU and launched; owner visual/TalkBack/link check **UNVERIFIED**.

---

## 2026-12-04 — Prompt v3 redesign for all three tools (uncommitted)

**Request:** deep redesign of Answer Maker, Learner Buddy and Exercise Maker; simple exam English,
PCMB step-by-step answers, Hinglish memory tricks, absolute-basics teaching, four-section HSC
exercises, scientifically accurate SVG diagrams, and a 30,000-token ceiling for every tool.

**Changes:**
- Added `assets/prompts/{answer_maker,buddy_prompt,exercise_prompt}_v3.txt`; removed the v2 assets.
- Shared `## Diagrams (SVG)` contract is byte-identical across all three (24,616 chars) and now
  covers maths/physics/chemistry/biology accuracy, geometry, labels, budgets and three worked
  examples (convex lens, tetrahedral methane, five-stage reflex arc).
- Answer Maker: marks as a signal, mandatory PCMB working, answer-specific Hinglish memory trick,
  one minimal Sources line at the very end, adaptive answer shapes.
- Learner Buddy: absolute-basics build-up, visual-first explanations, complete derivations,
  balanced humour, explicit no-invented-memory rule.
- Exercise Maker: four HSC sections, coverage matrix, subject adaptation, progression, stimulus
  diagrams before their questions, no answers/hints/explanations/sources.
- `ToolsEngine` defaults 30000 for all three; transport READ 60 s / CALL 600 s; diagram retry 8192.
- Tests updated for v3 assets, four HSC sections, SVG examples, Hinglish memory trick, cross-tool
  boundaries and the 30K budget.

**Verification:** JVM **684 / 0 / 0 / 12 skipped** (58 files); debug + optimized release builds
green; lint **0 errors / 47 warnings / 3 hints**; `rc-v3` payload hashes match. No commit/push;
owner device QA pending.

---
## 2026-12-08 — Option/subpart line-break fix: `normalizeOptionLines` (uncommitted)

**Request:** owner device QA of the refreshed build showed MCQ options and D3 `(i)/(ii)` subparts
on one line although the raw markdown printed them on separate lines; asked for root cause, a
plan, and approval before implementation (approved with conditions).

**Root cause (verified with the real org.intellij parser):** not the model — CommonMark soft
breaks. Consecutive lines inside one paragraph are joined with a space on render; the parser tree
shows the options as `Markdown:EOL` nodes inside a single `Markdown:PARAGRAPH`. A global
soft-break conversion would shatter wrapped prose, so the fix is targeted.

**Changes:**
- `StreamRender.kt`: `normalizeOptionLines()` — hard break (two trailing spaces, probe-verified
  to yield `Markdown:BR`) at the end of the paragraph line above any line starting with
  `(a)`–`(e)` / `(i)`–`(iv)` (leading whitespace + bold labels tolerated). Same gating shape as
  `normalizeMathDelimiters` (length-aware StreamLexer fences, table rows, `$$` display blocks);
  blank/heading/list predecessors skipped; idempotent duplicate-break avoidance. Render-layer
  only — raw text untouched, no prompt change, no Remote Config bump.
- `StreamingRenderCache.kt`: wired for settled AND live Text blocks, so old saved sessions
  re-separate on reload and streaming options separate as soon as their lines exist.
- `OptionLinesNormalizerTest`: 18 tests — MCQ options (+ inline math), bold labels, indented
  lines, D3 subparts, blank/heading/list guards, duplicate/idempotency, prose untouched,
  non-option parentheticals untouched, fences/tables/display-math untouched, streaming +
  settled wiring, old-session reload.

**Verification:** JVM **707 / 0 failures / 0 errors / 12 skipped** (59 files);
`:app:assembleDebug` green (30,240,537 bytes, SHA-256 `f103b66c…e685ba8`); lint **0 errors / 47
warnings / 3 hints**; installed on TB336FU (`adb install -r -t`, Success, launch verified,
`lastUpdateTime 2026-12-08 19:26`). No commit/push.

---
## 2026-12-08 — Device-QA refinement: citations, answer shape, section marks, © bug (uncommitted)

**Request:** after installing the v3 debug build on two owner devices, the owner reported: (1)
[S1]/[S2] tokens scattered inline in Answer Maker and Learner Buddy output, (2) the Answer Maker
response missing the restated question and the `**Answer:**` label, (3) exercise marks `[n]`
printed after every question instead of once per section, and (4) MCQ option "(c)" rendering as
"©".

**Changes:**
- `answer_maker_v3.txt` / `buddy_prompt_v3.txt`: inline `[Sx]` tokens banned outright (body must
  contain **zero** citation tokens; labels only on one final `**Sources:**` line, never repeated
  in brackets); Answer Maker output shape pinned to restated question → `**Answer:**` →
  `**Memory Trick:**` → `**Sources:**` (single and multi-question templates); Buddy gained the
  **Basics-first rule** (define every dependent term before use; prerequisites taught, never
  assumed).
- `exercise_prompt_v3.txt`: marks moved into the section headings —
  `Section A — Objective & Very Short Answer (1 mark each)` … `(5 marks each)` — and removed from
  every question line; instructions now say "Marks are shown in the section headings".
- Renderer root cause for the © bug (evidence: dumping the GSUB table of every bundled
  `manrope_*.ttf`): Manrope's default-on OpenType `liga` lookup 10 substitutes
  `parenleft + c + parenright` with a copyright-shape ligature glyph (also `(>)`, `<3 `,
  f-f-l). NOT a Markdown conversion. Fix: `ui/markdown/AiRichText.kt` introduces
  `NO_FONT_LIGATURES = "-liga"` + `contentStyle()` and applies it to every content Text style
  (paragraphs, headings, lists, quotes, code, tables, Refer lines, math raw fallbacks);
  `RichTable.kt` applies the same feature setting to table cells. The separate `frac` feature
  (1/2 → ½) stays enabled.
- `PromptContractTest`: +5 pinning tests (`answer_sources_live_only_on_the_final_line`,
  `answer_output_starts_with_restated_question_and_answer_label`,
  `buddy_basics_first_and_no_inline_citations`, `exercise_marks_live_in_section_headings_only`,
  `renderer_disables_manrope_liga_for_study_content`).

**Verification:** JVM **689 / 0 failures / 0 errors / 12 skipped** (58 files);
`:app:assembleDebug` (30,239,990 bytes, final SHA-256 `d5215c1b…62b1f79` after one wording tweak
so the ban also covers `[B2]`-style buddy labels) and optimized
`:app:assembleRelease` (5,476,548 bytes, SHA-256 `3b240a03…171ec`) green; lint **0 errors / 47
warnings / 3 hints**; regenerated `rc-v3` payload hashes match all three v3 assets. No commit/push;
owner device QA pending.

---
## 2026-12-04 — FIX: production audit F-01…F-07 (uncommitted)

**Request:** start FIX for the audit findings F-01…F-07 in order, with source/JVM evidence and no
device UI driving.

**Changes:**
- **F-01:** `RemoteConfigManager` rejects cached/fetched payloads above the installed app version
  (cache falls back to bundled; refresh keeps current). `RealStreamingFacade` rejects missing or
  `enabled=false` providers and blocks Answer/Exercise when `retrievalEnabled=false`, all before
  HTTP. Friendly copy distinguishes retrieval/generation.
- **F-02:** `ui/state/LatestWriteGate.kt` serialises prefs/session snapshot writes and drops
  superseded tickets; SetDraft re-checks its captured text; deletes invalidate old tickets and
  queue through `runSerialized()`; Room writes use `writeMutex` + `withTransaction`.
- **F-03:** release `optimization { enable = true }`; R8/resource shrinking verified.
- **F-04:** `ImageStore.copyImageToInternal()` is `suspend` on `Dispatchers.IO`; non-decodable
  fallback capped at 3 MiB with partial-file cleanup.
- **F-05:** removed generated-title content, orphan filename and cleanup-exception logs.
- **F-06:** lifecycle-aware `collectAsStateWithLifecycle()` with explicit lifecycle-compose dep.
- **F-07:** 40 dp pill inside a 48 dp clickable wrapper; token test pins 48 dp.

**Tests added:** min-version cache/fetch rejection, disabled-provider and retrieval-disabled zero
network, stale/overlapping write ordering, serialized delete ordering, capped copy, pill token.
JVM **677 / 0 failures / 0 errors / 12 skipped** (58 files).

**Verification:** `:app:assembleDebug` and `:app:assembleRelease` SUCCESSFUL; lint **0 errors / 47
warnings / 3 hints**; debug APK 29,707,808 B (`b1cfcd71…3145eb`), unsigned release APK 5,455,956 B
(`a67862ce…d3ee4d`). No commit/push; owner device QA and release signing remain.

---
## 2026-12-02 — UI-14: chapter search accepts chapter numbers (committed)

**Request:** in all three tools, typing only a chapter number (`1`, `2`, `4`, …) in the chapter
picker returned no results; numbers had to find their chapter, relevant first, with no UI change
and no text-search regression. Then commit/push all pending UI work.

**Root cause:** `PickerSheet` matched chapters with `title.contains(query, ignoreCase = true)`;
the row number was display-only, so numeric queries could never match.

**Fix:** new `data/ChapterSearch.kt` (Compose-free) and `PickerSheet` wiring. Numeric queries
(`4`, `#4`, `04`, `chapter 4`, `ch-4`, `unit 12`, `4th chapter`, `4 chapter`) are
chapter-number-only: exact number rank 0, prefix rank 1 (so `1` lists 1 then 10–14), otherwise no
match. Text queries keep substring matching, now ranked exact title > whole word > mid-word. Query
normalization folds Latin diacritics and uses `Locale.ROOT`; a blank query returns the whole
syllabus in order. New `ChapterSearchTest` covers 14 cases.

**Verification:** JVM **667 / 0 failures / 0 errors / 12 skipped** (57 files);
`assembleDebug` BUILD SUCCESSFUL; lint **0 errors / 48 warnings / 3 hints**. APK **34,184,464
bytes**, SHA-256 `de8b39777b75359d27c9938138bf6e03a10eba9bff2cb7ef3391248d4624bb12`; installed on
TB336FU. Owner confirmed the basic numeric search interactively; edge cases remain owner-verified.

---
## 2026-12-02 — UI-13: splash replaced with the supplied Lottie scene (committed in UI-14)

**Request:** remove the current splash animation and use `new-splash-screen.lottie` with proper
placement and edge-case handling; after the first build, the owner reported the penguin was too
large and the splash too fast, so both were corrected.

**Asset:** `app/src/main/assets/splash.lottie`, 7,549 bytes, valid dotLottie (`manifest.json` +
`a/animation.json`), 1080×1920, 192 frames at 60 fps, 11 root layers. The old
`penguin_animation.xml` AnimatedVectorDrawable is no longer referenced by the splash.

**Implementation:**
- Full-screen `SplashBackdrop` (`#090B0F`, same as the artwork interior) with `LottieAnimation`;
  `android:windowBackground` is `@color/splash_background` in day and night themes, so the launch
  window and any Fit letterbox are seamless.
- The art scales to half the window width (height-capped at 72 %), with the tagline in a column
  directly below. This fixed the first patch where the character filled ~58 % of the screen;
  the corrected character is ~33 % of the width.
- Cold start: 1× playback (3.2 s) + hold to 3.6 s. Warm start: 1.15× playback + hold to 2.9 s
  (replaces the previous 0.65 s still, which looked like a flash). Reduced motion or parse failure:
  assembled poster for 1.5 s. Absolute deadline prevents a slow decode extending the splash;
  `onSplashDone` fires once; artwork is decorative; failure falls back to `penguin_nobg`.
- `MainActivity` keeps status/nav icons light while the dark splash is visible, then restores the
  theme-resolved contrast.
- Tests: new `SplashLottieAssetTest` (ZIP/timeline/layer/`ty`/size guard) and
  `SplashLottieRenderTest` (540×960 frames 0/48/96/136/191, opaque frame + character pixels);
  temporary capture test deleted.

**Verification:** JVM **653 / 0 / 0 / 12 skipped** (56 files); splash device render **OK (1 test)**;
`assembleDebug` SUCCESSFUL; lint **0 errors / 48 warnings / 3 hints**. APK **34,184,464 bytes**,
SHA-256 `092c7f93196a1c36aa44db95e1313e7373925db0793d8a1dc171467b1adaf844`; installed and launched
on TB336FU with no crash. Screenshots of the corrected build show the character at ≈33 % of the
width centred with the tagline just below, and the 0.6/1.6/2.6 s sequence stays inside the Android
splash window. Owner visual QA of the final motion **UNVERIFIED**.

---
## 2026-12-02 — UI-12: animation audit, retained-composition transitions (committed in UI-14)

**Request:** keep the UI-11 `exercise-subject-selected.lottie` for both Exercise steps (do **not**
integrate `exercise-subject-chapter-selected.lottie`); analyse every animation, handle the remaining
edge cases, make state/animation transitions smooth, and install the latest working app.

**Asset audit:** all five dotLottie archives are valid, contain only `manifest.json` +
`a/animation.json`, are 500×500 (Home 1024×1024), 144 frames at 24 fps, and have every shape/content
`"ty"` first. Three archives still put `ddd` before `ty` on layer objects only (36/40/40); Lottie's
layer parser tolerates that and render tests prove visible pixels, so no asset was rewritten. The
rejected chapter-selected asset stays absent.

**Root causes fixed:**
- `rememberLottieComposition` reports null while an asset changes, so the stage briefly showed the
  static penguin and the new animation restarted at frame 0.
- Chat used separate if/else hero branches and Exercise used three `when` branches, so a subject or
  chapter change disposed and recreated `PenguinLottieStage` even when the artwork was unchanged.

**Change:**
- `PenguinLottieStage` retains the last successful composition while the next asset loads and
  crossfades 220 ms into it; first load fades from the static penguin, a failed load ends on the
  static penguin. Only inner artwork crossfades; glow and measured stage stay fixed.
- `ChatEmptyState(subjectSelected, …)` and `ExerciseEmptyState(subjectSelected, …)` are single hero
  call sites; screen passes step-specific copy. Chat subject on/off crossfades, Exercise subject
  change crossfades and chapter pick keeps the same library animation running.
- `ANIMATOR_DURATION_SCALE` is observed live via a `ContentObserver` (unregistered on dispose) and
  stored with `mutableFloatStateOf`; toggling "Remove animations" applies without a restart.
- No new dependency, state, prompt or persistence change. Decorative semantics and all sizing
  rules are unchanged.

**Verification:** JVM **650 / 0 failures / 0 errors / 12 skipped** (55 files); on-device
`ExerciseLottieRenderTest` XML **1 / 0** with unchanged pixel counts; `:app:assembleDebug`
SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**. APK **34,184,398 bytes**,
SHA-256 `336309ebc635415652ec7a8e4dc4ac90dcb5e81b57001d5fa88cd3a6d46e0ec0`; packaged
`exercise-subject-selected.lottie` hash still `76135d69…`. Installed on TB336FU at 2026-12-02
16:26 (`adb install -r -t` → Success), launched and left at the first-run setup/Home state, with no
crash or Lottie error in logcat. Owner visual QA
of the transitions is **UNVERIFIED**; no screenshots.

---

## 2026-12-02 — UI-11: Exercise subject-selected Lottie hero (uncommitted)

**Request:** integrate the supplied `exercise-subject-selected.lottie` into Exercise's
subject-selected state without a blank or left-pinned stage, and handle every edge case.

**Asset repair:** original 12,355 bytes, SHA-256 `e540455e…6d132397`, 500×500, 26 root layers
(+ `__thorvg_overscan`) and a 24-layer penguin precomp, 144 frames / 24 fps. The archive was already
`manifest.json` + `a/animation.json` (no state machine), but **394/394** `ty` keys were last, so
Lottie would have drawn empty shape groups. Rebuilt with `ty` recursively first: **11,798 bytes**,
SHA-256 `76135d69…2de45a`; original kept at `/tmp/exercise-subject-selected.original.lottie`. Art and
timing unchanged. Device raster: **70,168 / 71,493 / 71,714 / 71,482** visible pixels at frames
0/30/60/120, character region **48,336 / 49,661 / 49,820 / 49,650**.

**Change:**
- The measured Exercise hero body was extracted into a private `ExerciseHeroEmptyState`; public
  `ExerciseNoSubjectEmptyState` and new `ExerciseSubjectSelectedEmptyState` delegate to it, so the
  stage size, 24 dp gap, 480 dp copy cap, 104 dp reserve, 120 dp floor and explicit centred
  `BoxWithConstraints` cannot drift apart.
- Exercise now shows the library hero for both post-subject steps: chapter missing
  ("One more step" + "Choose a chapter above…") and ready to generate ("Ready when you are" +
  "Generate a practice set for this chapter.").
- State precedence is unchanged: live exercise text > streaming > error > no subject >
  subject selected. Generate stays in its own row below the measured body. Reduced motion and a
  failed asset load still fall back to the static penguin; no new state, dependency, prompt or
  persistence change.
- No left-pin regression: the shared shell already centres the stage; both states were checked on
  device (captions `[693,1702][907,1757]` and `[651,1702][949,1757]`, body `[352,1773][1248,1811]`
  on a 1600 px screen).

**Tests:** `LottieAssetTest` guards four Chat/Exercise archives (new: 26 layers and the
`library_ladder`/`shelf_books`/`chapter_tab`/`falling_book` layers); `ExerciseLottieRenderTest`
loops over both Exercise assets with per-asset character crops.

**Verification:** JVM **650 / 0 failures / 0 errors / 12 skipped** (55 files); device
`ExerciseLottieRenderTest` XML **1 / 0** (Gradle exit 1 is the known wireless-ADB bug);
`:app:assembleDebug` BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**.
APK **34,184,398 bytes**, SHA-256
`7f3334d5cc4e880b78b52363e43a25b48ccb4472e14d5817e43aea942ba90d70`; packaged asset hash matches
source. Installed on TB336FU (`adb install -r -t` → Success) and launched with Exercise on the ready
state. Owner visual QA is **UNVERIFIED**; no screenshots.

---

## 2026-12-01 — UI-10: Exercise no-subject Lottie hero + centring (uncommitted)

**Request:** integrate `exercise-no-subject.lottie` only into Exercise's no-subject state, matching
the Home/Chat Lottie treatment and handling edge cases. Follow-up: the character was pinned left;
centre it and keep the copy below.

**Asset repair:** original 11,298 bytes, SHA-256 `d1bc53a9…6c2148`, 500×500, 18 root layers + a
22-layer precomp, 144 frames. It contained the state-machine `s/penguin_clipboard_toggle.json`;
**279/279** `ty` keys were last, including **231/231** shape/content objects, so Lottie parsed empty
shapes. Rebuilt with only `manifest.json` + `a/animation.json` and `ty` first: **10,125 bytes**,
SHA-256 `ebed2032…4b6f4c`; original kept at `/tmp/exercise-no-subject.original.lottie`. Art and
timing unchanged. Device raster: **61,098 / 60,462 / 60,023 / 64,421** visible pixels at frames
0/30/60/120; character region **50,556+**.

**Change:**
- New `ExerciseNoSubjectEmptyState`: transparent Lottie + circular glow via `PenguinLottieStage`,
  72 % width, 24 dp gap, Caveat caption and 480 dp body copy, all centred.
- Exercise's scrolling body is wrapped in a weighted `BoxWithConstraints`. `exerciseHeroSizeDp()`
  reserves 104 dp for copy and keeps a 120 dp stage floor; the component uses
  `heightIn(min = availableHeightDp)` + centred arrangement, so spare height is balanced and
  short landscape/split-screen scrolls instead of shrinking the art to a sliver.
- The first pass used the default `TopStart` inside `BoxWithConstraints`, so the stage sat at the
  left edge while the text was centred. Fixed with `contentAlignment = Alignment.Center`.
- The hero is selected only when the Exercise body is empty, not streaming, has no error and
  `subject == null`; chapter-null/ready-to-generate keep the static `EmptyState`. Generate stays
  uncovered.

**Tests:** renamed `LottieAssetTest` covers all three hero archives (dimensions, 18/21/14 layers,
144 frames, one composition JSON, `ty`-first content keys); `ExerciseLottieRenderTest` rasterises
frames 0/30/60/120; `LottieHeroSizingTest` adds the exercise matrix (259.2 at 360×600, 120 floor,
156 at 320×260, 80 narrow width).

**Verification:** JVM **650 / 0 failures / 0 errors / 12 skipped** (55 files); device
`ExerciseLottieRenderTest` XML **1 / 0** (Gradle exit 1 is the known wireless-ADB bug);
`:app:assembleDebug` BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**.
APK **34,184,313 bytes**, SHA-256 `22b31a57…4897431`; installed on TB336FU (`adb install -r` →
Success). Owner visual QA, especially horizontal centring, is **UNVERIFIED**; no screenshots.

---

## 2026-12-01 — UI-9: subject-selected Chat Lottie hero + blank-render fix (uncommitted)

**Request:** integrate `chat-answer-subject-selected.lottie` into Answer/Chat once a subject is
selected, matching the Home/no-subject treatment.

**Asset / root cause:** original 8,754 bytes, SHA-256 `96c0e6ee…1cfe40d2`; one composition,
500×500, 14 layers, 144 frames at 24 fps, no state machine; desk is bounded art, not a page plate.
It parsed but rendered **0** visible pixels on device — only the Compose glow appeared. All 246
objects with `"ty"` — including all 208 shape/content objects — had it **after** their data; Lottie
6.6 `ContentModelParser` stops at `"ty"` and skips everything before it, so every shape group was
empty. Repaired by moving `"ty"` to the first key of every object that has it (246/246), preserving
all art/timing. Rebuilt with
`manifest.json` + `a/animation.json` only: **8,336 bytes**, SHA-256 `f6ced3f9…39fa01`; original
backup at `/tmp/chat-answer-subject-selected.original.lottie`.

**Change:**
- Added `ChatSubjectEmptyState`; both Chat wrappers now delegate to one private
  `ChatHeroEmptyState`, so 200–360 dp sizing, 24 dp copy gap, body width and circular theme glow
  cannot drift.
- `ChatScreen` selects it only when `messages.isEmpty() && subject != null`; no-subject and
  message-list branches are unchanged, and shared `EmptyState` remains for other screens.
- Kept decorative semantics and the existing reduced-motion/load-failure fallback; no new
  dependency.
- Extended `ChatLottieAssetTest` to validate both archives, dimensions, 21/14 layers, 144-frame
  timeline and `ty`-first content key order; `ChatLottieParseTest` parses both on-device.
- New `ChatLottieRenderTest` rasterises both assets at frames 0/30/60/120 and asserts >20,000 total
  opaque pixels and >5,000 in the subject's character region, so a parse-only pass cannot hide a
  blank render again. Temporary probe test was removed.

**Verification:** JVM **649 / 0 failures / 0 errors / 12 skipped** (55 files; one
`RendererPerformanceTest` timing flake failed the first combined run, passed isolated and in the
clean full rerun); device `ChatLottieParseTest` XML **2 / 0** and `ChatLottieRenderTest` XML
**1 / 0** (Gradle exit 1 is the known wireless-ADB bug); `:app:assembleDebug` BUILD SUCCESSFUL;
`:app:lintDebug` **0 errors / 43 warnings / 3 hints**. Post-repair probe: 51,315 / 51,299 / 51,499 /
51,755 visible pixels at frames 0/30/60/120 (character region 29,151+). APK **34,184,234 bytes**,
SHA-256 `b2100295…429e8856`; installed on TB336FU at **2026-12-01 20:03 IST** (`adb install -r` →
Success), old process force-stopped. Owner visual QA **UNVERIFIED**; no screenshots.

---

## 2026-12-01 — UI-8: make the glow visible in light mode (uncommitted)

**Problem:** dark mode showed a glow, light mode looked like there was none.

**Cause:** the light token `rgba(200,200,220,.30)` on SnowField `#EFF5F9` composites to
`#E3E8F0`, only ~12/255 RGB away from the page. The old gradient also dropped to 55 % alpha by
58 % radius, so the exposed rim was ~4/255 — below perception. The circle was drawn but invisible.

**Change:**
- `LottieGlowLight` → `Color(0x739FD6E8)` = `rgba(159,214,232,.45)`; center composite
  `#CBE7F1`, ~39/255 away from SnowField. Still a soft ice-blue, not a solid plate.
- Gradient middle stop → **0.60 radius at 65 % alpha** (was 0.58/55 %), lifting the visible ring to
  ~25/255 at 60 % radius. Last stop alpha 0, so there is still no edge or square.
- Dark token unchanged. Added a JVM regression test for the light composite separation.
- No asset, dependency, route, Room, prompt, streaming or chat-state change.

**Verification:** JVM **648 / 0 failures / 0 errors / 12 skipped** (55 files); `:app:assembleDebug`
BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**. APK **34,184,146 bytes**,
SHA-256 `e437494f…63263c26`; installed on TB336FU at **2026-12-01 19:07 IST** (`adb install -r` →
Success), old process force-stopped. Owner light-theme QA remains **UNVERIFIED**; no screenshots.

---

## 2026-12-01 — UI-7: remove square shadow, circular glow, responsive heroes (uncommitted)

**Problem:** owner still saw a square "dabba" behind both Lottie heroes; Answer's penguin was too
large and touched "Let's begin!"; small phones were cramped and tablets looked cornered/undersized.

**Root cause:** the stage's rectangular `GraphicsLayer` + `BlurEffect` shadow covered the radial
glow and exposed its layer bounds after edge-clamped blur (especially light theme's black 15 %).
The Lottie assets themselves have no full-frame rectangle. Answer's 94 % / 300–380 dp stage and
fixed 96 dp copy reserve left the hero against the text on short screens.

**Change:**
- `PenguinLottieStage` is now glow-only: one `drawCircle` with a 3-stop radial gradient, radius
  `minDimension / 2`, last stop alpha 0. Removed `GraphicsLayer`, `BlurEffect`, `ColorFilter`,
  `drawRect`, `lottieShadow`, `LottieShadowDark/Light`. No rectangle/corner/border remains.
- `homeMascotSizeDp()`: 72 % width, cap 240 → 320 dp (320 dp phone → 196, 360 → 225, tablet →
  320). Old fixed 220–280 dp cap removed.
- `chatHeroSizeDp()`: 72 % width, cap 280 → 360 dp (320 → 230, 360 → 259, 412 → 280, tablet →
  320/360). Answer is ~80 dp smaller on a normal phone.
- Answer layout: weighted `BoxWithConstraints` measures copy first, hero gets real leftover
  height, 24 dp top gap before "Let's begin!", body capped at 480 dp. Fixed text reserve removed.
- New `LottieHeroSizingTest` locks phone/tablet/short-height values. No asset, dependency,
  route, Room, prompt, streaming or chat-state change.

**Verification:** JVM **647 / 0 failures / 0 errors / 12 skipped** (55 files); `:app:assembleDebug`
BUILD SUCCESSFUL. Final APK **34,184,146 bytes**, SHA-256 `fffb832f…1d4d24b`; installed on TB336FU
at **2026-12-01 18:53 IST** (`adb install -r` → Success), old process force-stopped.
`:app:lintDebug` **0 errors / 43 warnings / 3 hints**. Owner visual QA remains **UNVERIFIED**; no
screenshots per owner instruction.

---

## 2026-12-01 — Lottie UI refinement: no plates, glow/shadow, larger heroes (uncommitted)

**Problem:** both Lottie heroes sat on solid plates (white circle Home, grey rounded square
Answer), so they looked pasted on and the navy penguin did not integrate with the dark page.
The Answer character was also too small and the dark composer blended into the background.

**Change:**
- `PenguinLottieStage` draws the transparent Lottie directly on the page: no `Surface`, no
  plate. A theme-aware `Brush.radialGradient` adds the requested halo — dark
  `rgba(173,216,230,.15)`, light `rgba(200,200,220,.30)` — and fades to transparent.
- Real alpha drop shadow: record the Lottie into a `GraphicsLayer`, tint it, `BlurEffect(12.dp)`,
  offset 8 dp, draw behind. Dark `rgba(255,255,255,.05)`, light `rgba(0,0,0,.15)`. API <31
  skips blur/shadow (no hard duplicate).
- Home stage **220–280 dp** (80 % width, +10–15 %); Chat stage **300–380 dp** (94 % width,
  height-capped, +40–50 %) and vertically centred as the empty-screen anchor.
- Composer uses `inputSurface` (`FeatherMid` in dark, white in light) plus the existing grey
  outline, so the field is obvious in dark mode.
- No asset change was needed: both `.lottie` archives were already transparent; the animation
  JSON stays byte-identical. No dependency or chat behaviour changed.

**Verification:** JVM **644 / 0 failures / 0 errors / 12 skipped** (54 files);
`:app:assembleDebug` BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**.
Final APK **34,184,146 bytes**, SHA-256 `62d36ac1…4a674d22`; installed on TB336FU at
**2026-12-01 18:26 IST** (`adb install -r` → Success). Owner manual light/dark QA remains
**UNVERIFIED**.

---

## 2026-12-01 — Chat no-subject desk Lottie + blank-plate fix (uncommitted)

**Problem:** Chat/Answer had no subject-specific empty state; a blank slate did not guide the
student to the Subject chip. The supplied `chat-answer-no-subject.lottie` first rendered as a
**blank rounded plate** after integration.

**Root cause:** Lottie 6.6.0's dotLottie loader parses **every** non-manifest `.json` entry and
keeps the last one. The supplied archive contained the LottieFiles state-machine JSON after the
real animation. Lottie does not support that state machine, parsed it as an empty 0×0 composition,
and replaced the desk scene. The non-null empty composition also bypassed the static fallback.

**Change:**
- Repacked `assets/chat-answer-no-subject.lottie` with `manifest.json` (stateMachines removed) and
  `a/animation.json` only. Animation JSON is byte-identical; **9,041 bytes**, SHA-256
  `4b9f286d…0af628`. No interactive feature lost because Compose owns looping and Lottie 6.6.0 has
  no state-machine runtime.
- New shared `ui/components/PenguinLottieStage.kt` (plate, asset load, `ContentScale.Fit`, loop,
  reduced-motion/static fallback, cleared semantics). `PenguinHomeMascot` is now a thin circular
  wrapper; Home behaviour is unchanged.
- New `ui/components/PenguinChatEmptyState.kt`: 16 dp rounded plate (not a circle, so the desk legs
  are not clipped), stage = 66% of available width clamped to **188–260 dp**, also capped by
  available height; existing caption/body typography.
- `ChatScreen` uses it only when `messages.isEmpty() && subject == null`; selecting a subject
  restores the original static `EmptyState`; clearing the subject brings it back. Subject/chapter
  pickers, draft, attachments, send and answer generation are untouched.
- Copy “Let's begin!” + “Pick a subject above…” points at the same Subject chip as the final
  pencil gesture.

**Files:** `app/src/main/assets/chat-answer-no-subject.lottie` (new);
`ui/components/PenguinLottieStage.kt` (new); `ui/components/PenguinChatEmptyState.kt` (new);
`ui/components/PenguinHomeMascot.kt`; `ui/screens/PlaceholderScreens.kt`;
`ChatLottieAssetTest.kt` (new); `ChatLottieParseTest.kt` (new, androidTest).

**Verification:** JVM **644 / 0 failures / 0 errors / 12 skipped** (54 files), including the
two asset cases that assert exactly one composition JSON. On-device `ChatLottieParseTest`
parsed the real asset to **21 layers / 144 frames**; XML 1 test / 0 failures (Gradle task reports
the known wireless-ADB false failure). `:app:assembleDebug` green; `:app:lintDebug` 0 errors /
43 warnings / 3 hints (no changed-file warning); final APK installed on TB336FU. Owner visual QA
remains **UNVERIFIED**; no screenshots were taken (owner request).

---

## 2026-11-30 — First-run Home keykeeper Lottie hero (uncommitted)

**Problem:** the product had a complete, brand-matched `home.lottie` (a 6 s transparent dotLottie
of the penguin trying a brass key against a floating keyhole above a book stack), but the existing
Home welcome screen still showed a 120 dp static penguin and the Lottie dependency had no runtime
asset. The animation's 1024 square includes generous artist padding; dropping it in at an
arbitrary size would either look tiny or clip the key/books.

**Change:**
- Copied the supplied **dotLottie ZIP unchanged** to `app/src/main/assets/home.lottie` (13,704
  bytes); Lottie 6.6.0 auto-detects ZIP assets, so no raw-JSON conversion or dependency change.
- New `ui/components/PenguinHomeMascot.kt` loads it with
  `LottieCompositionSpec.Asset("home.lottie")`, loops with
  `animateLottieCompositionAsState(IterateForever)` and draws with `ContentScale.Fit` on the
  existing circular `mascotPlate`, preserving dark-theme penguin contrast.
- `WelcomeHome` uses `BoxWithConstraints`; stage = 70 % of content width clamped to **196–248 dp**
  (new `HomeMascotSizeMin/Max` tokens). The fixed stage prevents a layout jump while loading.
- Static `penguin_nobg` fallback while loading, on failure, and when
  `ANIMATOR_DURATION_SCALE == 0`; the whole stage clears semantics because it is decorative.
- No change to `ReadyHome`, other screens, routes, Room, prompts or streaming.

**Files:** `app/src/main/assets/home.lottie` (new); `ui/components/PenguinHomeMascot.kt` (new);
`ui/screens/PlaceholderScreens.kt`; `ui/theme/Dimens.kt`; `HomeLottieAssetTest.kt` (new).

**Verification:** JVM **642 / 0 failures / 0 errors / 12 skipped** (53 files); the two new
`HomeLottieAssetTest` cases pass. `:app:assembleDebug` green; APK 34,184,064 bytes and contains
`assets/home.lottie` byte-identical to source (SHA-256 `aa8a827b…befe75`). `lintDebug` is
**0 errors / 43 warnings / 3 hints** (no warning in changed files). Frames 0/20/48/72/96/
120/143 were rendered offscreen to sanity-check transparency, circle bounds and the blink/key
lift; this is not app runtime evidence. No device/emulator is connected, so first-run layout,
theme switching, playback and reduced motion on hardware remain **UNVERIFIED**. Phase 18.12 was
committed as `874c804`; the Home hero is uncommitted and no commit/push was performed.
`python3 scripts/validate-memory.py` → **PASS, 39 checks, 0 failures**, with the known
changelog/handoff duplicate-paragraph warning.

---

## 2026-11-29 — Phase 18.12b adaptive width + selector-chip refinement (committed `874c804`)

**Problem:** after the first install the owner saw two regressions. The new 800 dp reading cap made
1280 × 800 landscape look like a centred portrait box with 240 dp gutters. The Subject/Chapter
chips still looked like the full tool pill, and tapping one flashed a rectangular ripple around
the invisible 48 dp hit box.

**Change:**
- **Adaptive width:** `ReaderMaxWidthDp` restored **1000 dp** (78% at 1280, follows the window
  below that). The prior tablet behaviour is back; D-027a is superseded by D-031.
- **Distinct selectors:** chips now use a dedicated `SelectorChipShape` (**12 dp**), a neutral
  `surfaceVariant` fill and a 1 dp outline. The tool pill remains a 40 dp transparent full pill;
  surfaces remain 16 dp. Value-only labels, 32 dp visual and 48 dp touch are unchanged.
- **No rectangle flash:** outer `clickable` uses `indication = null`; press feedback is an
  animated inside-chip fill/border color (primary border + caret) clipped to the visible chip.
- **Tests/docs:** bubble-width expectations now use the 1000 dp cap; token tests assert the 12 dp
  selector role and 1000 dp width.

**Verification:** JVM **640 / 0 failures / 0 errors / 12 skipped** (52 files);
`:app:assembleDebug` green; installed on TB336FU **2026-11-29 16:47** (34,184,000 bytes; SHA-256
`473f77fd…158ed2`). Owner visual QA remains **UNVERIFIED**. Committed with the Phase 18.12
follow-up as `874c804`.

## 2026-11-29 — Phase 18.12 compact selectors, Buddy mode footer, two shape roles (committed `874c804`)

**Problem:** the chat header spent 263 dp on two labelled filter rows and a Buddy language
segmented control; at 1280 × 800 that left only 450 dp (56.3%) for the answer. The app also mixed
8/12/16/24/100 dp radii, so sheets, composer and drawer looked like different materials.

**Change:**
- **Selectors:** Subject and Chapter remain **two independent, always-visible chips** (the owner
  rejected merging them). One 48 dp row; 32 dp visual pill + 48 dp tap box; value-only labels
  `Subject`, `All chapters`, `Chapter`; transparent + 1 dp outline; single-line ellipsis; the
  existing `PickerSheet` is the menu. Chapter is disabled until a subject exists and keeps AA text.
- **Widths:** compact cap 45% (148/130 dp at 328/288 rows), wide 55%; reading column 1000 → **800 dp**
  (768 dp content at 1280).
- **Buddy mode:** removed the header segmented pill; a 28 dp visual / 48 dp touch
  `⇄ Hinglish` / `⇄ English` chip sits below the composer and toggles the persisted mode directly;
  absent on Answer/Exercise.
- **Shapes:** new `SurfaceShape = 16 dp` is the only rounded-rectangle role; `PillShape = full`
  is the only pill. All M3 slots map to 16; sheets/composer/drawer/toast/cards/dropdown/buttons/
  citation panels use it. Segmented selection is quiet `secondaryContainer`.
- **A11y:** full chip/mode descriptions and action labels; picker rows expose selected + radio
  role; decorative check icon excluded.

**Files:** `Dimens.kt`, `Shape.kt`, `SelectorChipModel.kt` (new), `FilterRow.kt`,
`ChatWidgets.kt`, `PenguinSheets.kt`, `PenguinButtons.kt`, `PenguinTopBar.kt`,
`PenguinDrawer.kt`, `PenguinDropdownMenu.kt`, `PenguinToast.kt`, `CitationSheet.kt`,
`ToolCard.kt`, `PlaceholderScreens.kt`, `TokenGallery.kt`; tests
`Phase18_12SelectorChipTest.kt` (new), `PenguinTokenTest.kt`, `StateFoundationTest.kt`.

**Verification:** JVM **640 tests / 0 failures / 0 errors / 12 skipped** (52 files);
`:app:assembleDebug` **BUILD SUCCESSFUL**; latest APK **installed** on TB336FU 2026-11-29 16:25.
Lint was not re-run after the shape sweep. Owner visual QA remains **UNVERIFIED**. Committed as
`874c804` after the follow-up.

## 2026-11-29 — Tablet chat width, centred top bar, calm citation footer (committed `874c804`)

**Problem:** a 1280 × 800 landscape tablet still rendered chat in a narrow 760 dp strip; the
tool-selection pill sat 48 dp left of the window centre because the top bar balanced one leading
Back against three trailing actions; and six filled citation pills with truncated 140 dp titles
outweighed short answers, wrapped S6 onto a lonely second row and repeated the same references.

**Change:**
- **Reading column:** `ReaderMaxWidthDp` 760 → **1000 dp**; filters, messages and composer stay
  aligned. User bubbles cap at 82 % of the reading column.
- **Top bar:** on ≥600 dp a leading spacer equal to `(trailingSlots − 1) × 48 dp` balances the
  action cluster, making the weighted centre slot and pill truly centred; compact phones unchanged.
- **Citations:** removed the filled, truncated pills. A muted `Source/Sources` label plus
  text-only `S1…S6` links (40 × 48 dp hit area) now opens the existing `CitationDetailSheet`;
  full titles live in the TalkBack label. On ≥600 dp the index shares one 48 dp row with
  copy/regenerate; on phones the actions sit below.
- **Window width:** bubble cap now reads `LocalWindowInfo.current.containerSize` instead of the
  lint-flagged `Configuration.screenWidthDp`.

**Files:** `Dimens.kt`, `PenguinTopBar.kt`, `CitationChips.kt`, `ChatWidgets.kt`,
`PlaceholderScreens.kt`, `StateFoundationTest.kt`, `docs/project-context.md`, memory files.

**Verification:** JVM **630 tests / 0 failures / 0 errors / 12 skipped** (51 files);
`:app:assembleDebug` **BUILD SUCCESSFUL**; `:app:lintDebug` **0 errors / 42 warnings / 3 hints**
(no warning in the changed files). The latest APK was **installed** on TB336FU on 2026-11-29 at
08:51; the owner controls visual QA, which remains **UNVERIFIED**. Committed later as `874c804`.

---

## 2026-11-28 — UI/UX refresh: clearer first run, controls, history and copy (committed `874c804`)

**Problem:** first-run users landed on a tool picker with no explanation and a key field that
auto-focused; the Home screen repeated the class selector; filter labels were only placeholders;
History's empty CTA implied a chooser; exercise regeneration replaced attempts without warning;
several targets were 32–36 dp and the outline role was below AA for UI text.

**Change:**
- **First run:** Home now renders a welcome state when `isSetup` is false. "Set up PenguinIQ"
  opens the existing Settings sheet in welcome mode (`settingsWelcome`), with a plain-language
  promise, the class/key fields, privacy copy and "Start studying". No route was added.
- **Home:** removed the duplicate tool pill; 40 dp tool icon plates, clearer descriptors, full-row
  targets, static class context and an honest Class 12 "Coming soon" line.
- **Settings:** Class 12 is disabled; 48 dp class/theme/link/test controls; no auto-focus; live
  `Saving…/Saved/Failed` status for the debounced Keystore write; dynamic missing-field message;
  corrected backup and privacy wording.
- **State:** `SetApiKey` debounces saves by 300 ms, clears immediately on blank, ignores stale
  completions and rethrows cancellation. `isSetup` uses `isValidApiKeyFormat`, so the app never
  promises setup with an unusable key.
- **Chat/exercise:** visible Subject and Chapter labels, dynamic composer placeholder and
  blocked-send reason, 760 dp centered reading column; replacing an exercise requires confirmation.
- **History/drawer:** "Go back" empty state, single `popBackStack()`, visible tool/subject/chapter
  metadata and 48 dp delete; drawer shows the class context.
- **A11y/theme:** stronger `outline` token for AA UI contrast; 48 dp citations/segments/dropdowns;
  decorative mascot removed from semantics; reduced-motion splash shows a static mascot.
- **Copy:** corrected About/Tutorial/Help to Class 11 MSBSHSE/HSC, local-history and Android-backup
  facts, image-upload disclosure and quota errors that no longer suggest another account.

**Files:** 31 modified (21 app source, 5 tests, `docs/project-context.md`, 4 memory files); no new
files, dependencies, prompts, routes or Room changes.

**Verification:** `testDebugUnitTest` **630 tests, 0 failures, 0 errors, 12 skipped** (51 files);
`assembleDebug` and `assembleDebugAndroidTest` **BUILD SUCCESSFUL**; `lintDebug` **0 errors, 42
warnings, 3 hints** (same pre-existing advice). The debug APK was installed on **TB336FU**;
structured visual QA and the instrumented `GoldenPathTest` are still **UNVERIFIED**. Not
committed; HEAD remains `ff6e909`.

---

## 2026-11-28 — Performance work merged into `test-branch`

**Result:** the complete P1d + P0-stream + SVG-P0 + SVG-DRAW + docs-freshness guard work was
committed as `1978f25`, fast-forward merged into `test-branch`, and pushed to
`origin/test-branch`. The temporary `svg-test` branch was deleted; the working tree is clean.

**Verification:** commit `1978f25` (27 files, 1,880 insertions, 389 deletions); pre-commit memory
validator passed **39/39** before commit; `git rev-list --left-right --count
origin/test-branch...test-branch` = `0 0`; final validator **39/39**.

---

## 2026-11-28 — Docs freshness guard for `project-context.md`

**Problem:** `AGENTS.md` required `docs/project-context.md` updates, but the validator only checked
document structure, links and toolchain versions. It did not catch the header still saying
`Last verified against source: 2026-11-24` while `.agent-memory/current-state.md` was already at
2026-11-28. The pre-commit hook only reminded about `.agent-memory/`.

**Change:**
- `docs/project-context.md`: refreshed the review stamp to 2026-11-28 and removed the stale
  "device frame timing is still owner QA" sentence.
- `scripts/validate-memory.py`: requires the `Last verified against source: YYYY-MM-DD` stamp and
  fails when it is older than `current-state.md`; its existing toolchain check now also verifies the
  Kotlin/AGP/Compose baseline repeated in `AGENTS.md`.
- `.githooks/pre-commit`: blocks when deterministic stable-fact paths (build files, manifest,
  Room schemas, prompts, `net/`, `data/`) are staged without `docs/project-context.md`; keeps a
  warning for other app source. Bypass remains `git commit --no-verify`.
- `AGENTS.md` §13/§15: documents the reviewer rule, validator failure and hook behaviour, and
  fixes the stale Kotlin/AGP/Compose versions in §7.

**Verification:** `python3 scripts/validate-memory.py` → **39 passed, 0 warnings, 0 failures**;
stale-date branch FAIL, equal-date PASS, stale-AGENTS baseline FAIL; hook tested with a temporary
git index — stable file without docs blocks (`exit 1`), with docs passes (`exit 0`); `bash -n` clean.

---

## 2026-11-28 — SVG-DRAW: stop rebuilding the KSVG render tree on every scroll frame

**Reported by the owner:** after SVG-P0, streaming is smooth but scrolling still freezes near SVG
diagrams. A 17.35 s screen recording had frame gaps of 0.3–1.471 s; the largest gaps coincide with
diagram cards entering the viewport.

**Root cause (proven from KSVG source + device timing):** `KsvgDiagramRenderer.draw()` called
`SVG.renderToCanvas(canvas)`. In KSVG 1.0.0-beta03, `SVGImpl.renderToCanvas()` has no scene cache:
it calls `RenderScene.build(...)` on every invocation. Every scroll frame therefore rebuilt the
complete SVG render tree. A dense fixture measured `first=42.15 ms`, `later=2.47 ms`; with several
cards visible, the main thread missed frames repeatedly.

**Fix:**
- `ParsedDiagram` owns one `KSVGDrawable`; `draw()` sets its bounds and calls `drawable.draw()`.
  The drawable caches the `RenderScene`; card/fullscreen changes only apply a new viewport.
- During `parse()` on `Dispatchers.Default`, prewarm the scene by drawing once into a discarded
  512 px software `Picture`. Main-thread first draw dropped to **1.92 ms** (later **1.65 ms**);
  parse incl. prewarm is **173.87 ms** off-main. The 1.2 s timeout now covers XML parsing only, so
  a slow prewarm cannot reject a valid document; prewarm failure falls back to lazy drawing.
- Added `SvgParseTest` drawable-reuse guard and `DiagramRenderTest.diagram_letterboxes_instead_of_stretching`;
  fixed the streaming-pending test to use a manual clock (the frame sampler intentionally never idles).

**Unchanged:** vector output, fullscreen zoom, aspect letterboxing, 24-entry cache, sanitizer,
fallbacks and visual content. **Owner QA passed (2026-11-28):** long-chat scrolling now feels
smooth around SVG diagrams; no hard freeze observed.

**Verification:** 629 JVM tests / 0 failures / 0 errors / 12 skipped (51 files); device
`DiagramRenderTest` 8/8 (XML `failures="0"`); `:app:assembleDebug` green (APK 34,184,000 bytes);
`:app:lintDebug` 0 errors / 42 warnings / 3 hints; `adb install -r` succeeded. Owner then confirmed
smooth scrolling on the installed debug build.

---

## 2026-11-28 — SVG-P0: move diagram preparation off the UI thread

**Reported by the owner:** after the P0 build, scrolling is much smoother and streaming is smooth,
but an occasional hard freeze remains; the owner noticed it around SVG diagrams.

**Diagnosis (device `framestats` + code):** the worst 37 unique frames were 1.4–2.9 s. In the worst
frame the traversal phase (`PerformTraversalsStart → DrawStart`) was 1.25 s, draw-record 0.1 ms and
GPU 5.5 ms; other severe frames had traversal 1.0–1.25 s and draw-record 40–96 ms, with GPU 2–6 ms.
This is a **main-thread measure/layout** stall, not GPU or draw submission.

**Root cause (code path):** `KsvgDiagramRenderer.parse()` switched to `Dispatchers.Default` only
around `SVG.getFromString`. Before that switch, `SvgSanitizer.check`, `SvgQuality.polishSvg`,
SHA-256 cache-key calculation and cache lookup all ran on the caller (main) thread. The first
diagram entering the viewport could therefore block a scroll frame.

**Fix:** move the complete pipeline (sanitise → quality polish → cache key/lookup → parse) inside
`withContext(Dispatchers.Default)`; only the finished `ParsedDiagram` or null returns to the UI.
Cache size, timeout, sanitiser rules, visual output and fallbacks are unchanged.

**Diagnostic incident:** a 1 ms ART sampling trace (`am profile --sampling 1000`) triggered an ANR
(`Input dispatching timed out ... MotionEvent`) on the debug build and produced a 0-byte trace.
The profiler was stopped immediately; this was diagnostic overhead, not a product regression. Do
not use 1 ms sampling for this UI-freeze class; see `known-issues.md` KI-T2.

**Verification:** 628 JVM tests / 0 failures / 0 errors / 12 skipped (51 files);
`:app:assembleDebug` green (APK 34,184,000 bytes); `:app:lintDebug` 0 errors / 42 warnings / 3
hints; `adb install -r` succeeded. Device feel after SVG-P0 is **owner QA pending**.

---

## 2026-11-27 — P0-stream: remove O(N²) streaming work, stabilise scroll follow

**Reported by the owner:** scrolling any chat felt jittery, sometimes froze for a moment; asked
whether LaTeX was the cause. P1d fixed settled-message re-parsing, but the live path still did
work proportional to the **whole answer** on every delta/frame.

**Diagnosis (code path, verified):**
1. `streamReply` rebuilt `full + caret` for every Gemini delta *before* the 33 ms throttle could
   reject it — allocation and copying grew with answer length (`O(N²)` over a stream).
2. The renderer sampled every 45 ms and `buildRenderBlocks(full)` re-ran SVG extraction, math
   normalisation, dangling-emphasis repair and markdown splitting over the entire document.
3. Blocks were keyed by index (`blk-$i`), so inserted diagrams/segments remounted later blocks;
   the live tail also moved index every patch.
4. The list followed the **top** of the last item, which jumps once a tall item grows past the
   viewport; a tall last item also looked like "not at bottom".

**Fix:**
- new `StreamingPatchGate`: 16 ms latest-wins gate checked **before** the visible string is
  built; stream accumulates in a `StringBuilder`; terminal path converts once; separate exercise
  gate.
- new `StreamingRenderCache`: settled blocks are frozen, only the active suffix is rebuilt;
  caret-only movement does not invalidate; replacement/CR reseeds; stable content-based keys
  keep diagram identity and stop live-tail remounts.
- `AiRichText` samples the latest snapshot with `withFrameNanos` instead of a fixed 45 ms timer.
- `activeTailRenderMode` caps heavy open fence/math/table tails at 6,000 chars and any live tail
  at 12,000 chars, falling back to plain/monospace text without dropping content or exposing raw
  SVG. Open SVG stays in the diagram pipeline.
- `ScrollFollow` anchors the last item's **bottom**, uses `!canScrollForward` for a real list end,
  distinguishes user drags from programmatic follow, and force-follows new messages.
- fixed an open ` ```svg ` fence at EOF throwing `StringIndexOutOfBoundsException`.

**Trade-off / limitation:** active-tail split/scan is still linear in active length (bounded by
the caps), not a fully incremental lexer; oversized live heavy blocks temporarily show literal
markdown until they settle. Device smoothness is not yet measured (owner QA).

**Verification:** 628 JVM tests / 0 failures / 0 errors / 12 skipped (51 files); `assembleDebug`
green (APK 34,184,000 bytes); `lintDebug` 0 errors / 42 warnings / 3 hints. One timing-only
`RendererPerformanceTest` ratio assertion failed once in the full run and passed isolated; note
as a flake unless it repeats. Device `gfxinfo` after P0 is **not measured**.

---

## 2026-11-27 — P1d: long-chat scroll jank (markdown/LaTeX work on the main thread)

**Reported by the owner:** "chat mein upar/neeche scroll karte waqt noticeable jitter, kabhi screen
momentarily freeze" — and asked whether LaTeX rendering was the cause.

**Diagnosis (verified):** GPU time was low (p90 9 ms, p99 21 ms) while the UI thread was slow
(`Number Slow UI thread: 36` vs `Slow issue draw commands: 11`; p99 frame 800 ms). Code path:
1. `settledRenderBlocks` split a finished answer at every blank line → one `Markdown` parse tree
   per paragraph;
2. LazyColumn disposed off-screen items, so scrolling back rebuilt every tree and re-parsed the
   document (Loading → content height change per segment);
3. LaTeX measurement ran synchronously on the main thread and its per-node layout cache was lost;
4. `MathInlineRun`/`DisplayMathBlock` unconditionally bumped their settle tick on every
   composition, remounting math and doubling parse/measure work on each re-entry;
5. table cells measured every token through `TextMeasurer` on every recomposition;
6. `isRenderableLatex` re-ran `LatexParser().parseWithDiagnostics` in composition.

**Fix:**
- settled messages are **one** markdown document (`StreamRender.kt`); streaming segmentation is
  unchanged;
- new `MarkdownParseCache.kt`: bounded LRU (24) of the library's own `State.Success`, exposed as
  `MarkdownState`, so a re-entry renders without re-parsing;
- `ChatScreen` uses `LazyLayoutCacheWindow(ahead = 800.dp, behind = 800.dp)`, keeping a screen of
  messages composed on both sides;
- removed the unconditional settle remounts (conditional retry after a failed measurement stays);
- bounded width caches for table text (512, keyed by text/style/density) and LaTeX renderability
  (256); `LatexTheme` remembered per `ColorScheme` instead of allocated per composition.

**Trade-off / limitation:** cache window trades memory for smoothness (bounded); the active-tail
re-parse remains the known streaming CPU cost (KI-09).

**Verification:** 609 JVM tests / 0 failures / 0 errors / 12 skipped (49 files); `assembleDebug`
green (APK 34,184,000 bytes); `lintDebug` 0 errors / 42 warnings / 3 hints. Device scroll smoothness
is **not yet measured** — owner QA pending.
## 2026-11-24 — Streaming polish + codebase audit cleanup (`ec484a8`)

**Streaming / UX**
- Exercise streaming no longer drops characters: deltas accumulate independently of the UI
  throttle; `Completed` falls back to the full buffer.
- Settled streaming blocks are split fence-aware, so fenced code blocks survive the settle
  transition.
- Math annotator advances its cursor only for cleanable nodes (node/job alignment fix).
- New `PhaseQueue` (650 ms minimum dwell + non-blocking pump) so consecutive phase labels are
  each rasterised; `DRAFTING` moved into the real TTFT window.
- Jitter removal: no per-segment alpha fade, stable ordinal segment keys, instant scroll
  instead of animated re-targeting, bottom-follow for Exercise output.
- Ordered-list numbering preserved across streaming segment splits.
- Phase label announced politely to TalkBack.

**Audit cleanup (no behaviour change)**
- Removed 44 unused imports + 4 duplicate imports.
- Removed 7 unused color resources and 7 unused theme tokens.
- Deleted 8 zero-reference declarations (`phaseKeyOf`, `isImageBranchFailure`, `NoRemoteFetcher`,
  `firebaseProjectIdOrNull`, `ToolRequest`, `GenerationRequest`, `RetrievalRequest`,
  `RetrievalResult`).
- Corrected 14 outdated comments (LatexAutoWrap → Latex+scroll, 10 Hz → ~30 Hz, Firebase phase
  now wired, exercise streams deltas).

**Verification:** 503 JVM tests, 0 failures (12 skipped); `assembleDebug` green; installed and
smoke-tested on device `TB336FU`.

---

## 2026-11-23 — Phase 12: persistence, citations, tables, usage (`2f23628`)

- Room schema v5 (`messages.error`) and v6 (`messages.citationsJson`) with non-destructive
  migrations + runtime migration tests (`Migration4To5Test`, `Migration5To6Test`).
- Citation UI: tappable chips below AI answers + detail sheet; payload persisted.
- Rich markdown tables (`RichTable.kt`).
- Daily Gemini usage tracking (PT-day reset, 500 RPD generation / 1000 embedding), Settings bars
  with reset countdown; AI session titles moved to the Gemma provider.
- Session titles, image GC on boot, trailing-pending row pruning (Phase 25 resurrection fix).

**Verification:** unit suite green; debug build green (recorded in later session).

---

## 2026-09-23 — Renderer-safe LaTeX canonicalization

- Prompt-side canonicalization and standalone display-math routing so `\displaystyle` blocks
  render without blank gaps; `splitMathParagraphRuns` + `DisplayMathBlock` introduced.

## 2026-09-22 — Phase 11R (remediation)

- Segmented streaming render (settled prefix + active tail), measured math routing
  (inline vs promoted display line), copy + completion-status UX (COMPLETE/INTERRUPTED/ERROR),
  swipe/regenerate flows. Triaged device-reported defects fixed.

## 2026-09-21 — Rich rendering follow-ups

- Node-based inline math interception with measured-or-raw fallback (no blank formulas).
- In-place block math, tall display-math lifted to top-level blocks to stop overlap.
- Theme-aware inline math styling.

## 2026-09-20 — Phase 11 (rich rendering) and Phase 11 follow-up

- Markdown pipeline: `com.mikepenz` renderer + compose-latex math, streaming-safe segmentation,
  GFM completeness tests, table layout tests.
- In-house LaTeX simplifier follow-up for readable formulas/grids.

## 2026-09-20 — Backend phases 6–10

- **Phase 10 (Buddy continuity):** streaming turns, per-session `BuddyState` snapshot persisted
  in Room, delete confirmation.
- **Phase 9 (image):** real vision description → grounded retrieval/answer; capability gate.
- **Phase 8 (multi-question):** parse → per-question retrieval → one combined generation;
  question caps + toast.
- **Phase 7 (wiring):** production `RealStreamingFacade` wired into the ViewModel, friendly
  errors, Test Connection, Firebase config fetch, Class-12 guard.
- **Phase 6 (tools):** exact-asset orchestration of Answer/Buddy/Exercise over real
  retrieval + generation; prompt variable builders.

## 2026-09-20 — Backend phases 4–5

- **Phase 5 (retrieval):** live Supabase reads + `match_units` RPC, exact Kotlin port of the lab
  ranker (weights 0.70/0.20/0.05/0.10, concept mix, exercise round-robin).
- **Phase 4 (transport):** real Gemini HTTP seam (embed/generate/SSE/vision), retries,
  timeout/cap policy, typed failure mapping.

## 2026-09-19 — Backend phases 1–3

- **Phase 3 (remote config):** typed, validated prompt/catalog/flag layer with bundled defaults,
  LKG disk cache, secret/URL validation.
- **Phase 2 (credentials):** Keystore-backed key store + safe legacy-plaintext migration.
- **Phase 1 (contracts):** provider-neutral `Retrieval`/`Tools`/`Generation` domain layer,
  `StreamingFacade`, `NetworkFailure` hierarchy.

## 2026-09-16 — Frontend phases 1–11.5 (Compose UI)

- Splash (warm-start skip), Home tool cards, chat with sticky-bottom streaming scroll,
  attachments with downscale + fullscreen viewer, history with swipe-to-delete + Undo,
  setup/settings sheets, drawer, penguin empty states, haptics, responsive tablet layout
  (400 dp column), system-bar insets, and design-token alignment (360×800 frame, 1 px = 1 dp).
- Golden-path instrumented UI smoke test added as the regression net.

## 2026-09-15 — Component/state foundation

- Initial component library, navigation shell, state/reducer foundation, and test scaffolding.

## 2026-09-13 — Initial commit

- Android app skeleton: Gradle/Compose setup, theme, placeholder screens.

---

## 2026-11-24 — Fix: diagrams appeared cut inside the card

**Reported by the owner:** "kabhi kabhi diagrams cut ho jate hai card me".

**Root cause (verified):** SVG clips to its viewport, and KSVG implements that
(`Canvas.clipRect` in `Renderer.renderDocument`). The prompt asks for an 8-unit margin, but models
sometimes place a label baseline at `y="4"`, a label starting at `x=W-10`, or a shape past the
declared edge. Those pixels were clipped by the viewBox — not by the card. The card itself never
crops: a height clamp letterboxes through `preserveAspectRatio`.

**Fix:** `SvgQuality.fitViewBox()`, part of the normal polish pass:
- measures text extents (estimated width from `font-size` × characters, honouring
  `text-anchor` start/middle/end, top from the baseline) and rect/circle/ellipse/line/
  polyline/polygon geometry;
- grows the root `viewBox` to include anything outside it, plus an 8-unit margin;
- **only expands**, never shrinks; byte-identical when everything already fits;
- documents containing any `transform` are skipped (painted position not derivable → a wrong
  expansion would shrink a correct figure);
- growth capped at 2× per axis so a wild coordinate cannot shrink the figure to a dot;
- `SvgQuality.Result.viewBoxFit` exposes the change for tests/diagnostics.

**Verification:** +7 tests (interior unchanged, top label, right-edge shape, wide label,
transform skip, growth cap, idempotence+parse) → **607 tests / 0 failures / 12 skipped**;
`assembleDebug` green.

## 2026-11-24 — P1(a): diagram-request retry + jitter/robustness fixes + prompt de-duplication

Owner approved P1(a) (auto re-ask) and asked for prompt-size sanity, bug hunting and zero scroll
jitter. Class 12 stays out of scope by decision.

**Diagram-request retry (P1a)**
- `ui/markdown/DiagramRequest.kt` (pure, JVM-tested): `needs(query, answer)` detects an explicit
  visual request (draw / diagram / label / graph / plot / circuit / structure of / mechanism /
  chitra …, Hinglish included), requires an answer ≥ 160 chars, and requires that the answer has
  no renderable `Diagram` block. `firstDiagramFence(reply)` normalises a diagram-only reply into a
  ```svg fence (fenced, `xml`-fenced or bare).
- `RealFacade.diagramOnlyRetry(snapshot)`: one bounded non-streaming call that reuses the tool's
  own system prompt (no duplicated diagram rules, no new prompt asset), asks for exactly one SVG,
  3072 output tokens. Never throws; returns null on any failure.
- `AppViewModel` (Answer + Buddy, never Exercise): on a positive gate it appends the fence to the
  settled text, patches the UI, then persists via the normal `settle()`. Silent on failure; no
  terminal-status change; cancellation still propagates.

**Bugs found and fixed**
- `SvgQuality` rewrote `<path …></path>` into `<path …/></path>`, leaving an orphan closing tag →
  KSVG rejected the whole figure. The rewrite now preserves the original closing form.
- Full-screen viewer allowed unbounded pan, so a zoomed figure could be dragged off-screen; the
  offset is now clamped to the hidden area on both axes.
- Three lint issues in the new UI code fixed (`LocalWindowInfo` instead of `LocalConfiguration`,
  `Modifier` as the first optional parameter).

**Scroll jitter (all tools)**
- A diagram used to reflow when its parse landed and again when an open fence closed. The card now
  reserves its final height from the `viewBox` before parsing (`svgViewBoxAspect`), and
  `DiagramOpen` carries the same hint, so `Loading`/`Pending`/`Ready` are the same height.

**Prompt hygiene**
- Removed exact duplication: Answer §14 and Buddy §7 listed the same "when to draw" items as the
  shared contract (single source of truth is now the contract).
- Fixed two wording conflicts: Buddy's "use an SVG diagram **only** for…" (contradicted
  "default to drawing") and Answer's "never the same information twice" (contradicted "mention the
  diagram in the text").
- Current sizes: Answer 28.8k chars (~7.2k tokens), Buddy 21.3k (~5.3k), Exercise 22.1k (~5.5k).
  Well inside the 1M-token context; the risk was contradiction, not length.

**Verification:** 600 JVM tests / 0 failures / 12 skipped (49 files); `assembleDebug` green;
lint 0 errors / 42 warnings (0 in the diagram files); memory validator 37/37.

## 2026-11-24 — P0: SVG spec doc, quality polish, subject answer shapes, subject fixtures

Owner asked for the P0 slice of the master brief (subject accuracy + diagram quality).

**Docs** — new `docs/svg-diagram-spec.md`: verified KSVG capability matrix (read from the packaged
AAR), sanitiser/repair/polish rule tables, authoring contract mirror, subject expectations, a
"why didn't my diagram render" triage list, and the change procedure. Linked from
`docs/project-context.md` (§4/§5.8/§19) and from `AGENTS.md` (session-start + hard rules), so a
diagram task cannot start without it.

**Quality pass** — `SvgQuality.polish()`, applied at extraction *and* inside
`KsvgDiagramRenderer.parse` (idempotent): drops empty/self-closing `<text>`, `<text>` without
`x`/`y` (it would paint at the origin), NaN/Infinity attributes and negative width/height/r, and
clamps `font-size` < 8 → 12 and > 48 → 24. It never rejects and never rewrites a clean document;
if every discrete element is dropped it returns the original so the figure is still attempted.

**Prompts** — subject-specific answer shapes added: Answer Maker §8 (Physics Given→Required→Formula→
Substitution→Calculation→unit; Chemistry equation+states+conditions→structure/mechanism→explanation;
Mathematics Given→Required→theorem→stepwise→answer; Biology definition→process→labelled diagram→
functions→terminology), Buddy §5 (one-line shape per subject), Exercise §13 (per-subject diagram
question examples: circuit/ray/FBD, apparatus/ring/scheme, curve/construction, organ/cycle).

**Tests (+13)** — `SvgQualityTest` (9: clean untouched, empty text, missing x/y, self-closing,
font clamp, NaN/negative, last-shape guard, idempotence, extraction wiring) and
`DiagramSubjectFixturesTest` (4: Physics circuit with marker+dasharray, Chemistry benzene ring with
`tspan`, Mathematics parabola with axis arrowheads, Biology plant cell with leader lines — all must
sanitise, polish byte-identically, and parse in KSVG; plus palette/title/desc checks).

**Verification:** 589 JVM tests / 0 failures / 12 skipped (48 files); `assembleDebug` green
(APK 34.3 MB); lint 0 errors / 43 warnings; `assembleDebugAndroidTest` green; memory validator 37/37.

## 2026-11-24 — M6: diagrams become the default, richer figures, polished viewer

**Problem reported by the owner:** the model drew diagrams too rarely and exercise sets had no
diagram-based questions, even though KSVG can render rich figures.

**Prompts (contract v3, still byte-identical in all three assets)**
- Framing flipped from "only when useful" to **"default to drawing"**: visual learning is the
  primary teaching tool; draw for structures, processes/cycles, circuits/ray/force diagrams,
  graphs, comparisons, and box-and-arrow sequences.
- Budget raised: up to **3 diagrams** per response (was 2), **90 drawn elements** (was 40) and
  **14000 chars** (was 8000) per diagram; simple ideas stay simple ("4–6 shapes").
- New layout rules: plan bands before drawing, no overlapping labels/arrows, leader lines for
  small parts, number parts for busy figures, `<pattern>` hatching and `stroke-dasharray` for
  broken construction lines, at most three colours plus white.
- Allow-list extended to `symbol` + `use`, `mask`, `pattern`, `textPath` (all supported by KSVG
  and now tested); `<filter>` stays banned for cost reasons.
- Per tool: Answer draws for every visual topic and still tells the student to practise the
  textbook diagram; Buddy reaches for a picture early when the student is confused (1–3);
  Exercise now **requires** 1–3 diagram questions on visual chapters using two styles —
  "study the figure, name the parts marked A/B/C" (preferred) and "draw a neat labelled diagram"
  without leaking the labels.

**Extraction (more real figures reach the renderer)**
- Fences with `xml` / `html` / `svg+xml` info strings are accepted when the body validates as SVG.
- A bare `<svg>…</svg>` in prose is extracted too (160-char floor + code-region guard so a mention
  inside a code block or indented example stays code).
- `SvgSanitizer.repair()` rescues documents that only over-decorate (`<style>`, `<filter>` defs,
  `<image>`, `animate*`, `filter="…"`): the markup is deleted, the result is re-validated with the
  same allow-list, and a repair that removes every drawable shape is rejected.

**UI polish**
- Diagram card: 16 dp rounded corners, soft paper (`#FBFCFE`), 1 dp themed border, 1 dp shadow,
  12 dp padding, corner "enlarge" badge, skeleton-bars loading state, icon + copy for failures.
- Card height now derives from the aspect ratio clamped to 130 dp … 52 % of screen height.
- Full-screen viewer is vector with **pinch-zoom (1–4×), pan, double-tap to fit**, a caption from
  `<title>`, a zoom hint, and a floating close button.
- Invalid-reason copy is specific: incomplete, unsupported content, or generic failure.

**Output budget:** Answer 12288, Buddy 8192, Exercise 12288 (model ceiling verified at 65,536).

**Verification:** 576 JVM tests / 0 failures / 12 skipped (+8: repair, inline SVG, xml fence,
symbol/pattern/mask/textPath); `assembleDebug` green; lint 0 errors / 43 warnings.

## 2026-11-24 — docs/project-context.md brought back in sync + validator guard

**Miss (mine):** M0–M4 changed the toolchain (Kotlin 2.4.20, AGP 9.4.1, KSP 2.3.14, Compose BOM
2026.06.01, minSdk 26), added three renderer files, a new prompt contract and new output caps, but
only `.agent-memory/` was updated. `docs/project-context.md` still advertised Kotlin 2.2.10,
AGP 9.4.0, Compose BOM 2025.06.01 and minSdk 24 — i.e. the stable knowledge base was wrong.

**Fix:**
- §1 platform floor; §2.2/2.3/2.4 diagram output; §2.11 diagram cards in the streaming UX.
- §3.1 architecture diagram + "rendering is local" rule; §4 repo map and key-file table.
- §5.8 new "SVG pipeline" paragraph (block ordering, sanitiser, parse, sizing, no fade).
- §7 full version table refresh; §9.3 v2 prompt keys; §12 sanitiser in the trust boundary;
  §14 SVG cost control; §15 test inventory (46 files / 568 tests / 5 instrumented);
  §17 four new constraints; §18 five new glossary terms.
- **Guard:** `scripts/validate-memory.py` gained `toolchain consistency (docs vs. build)` — it
  compares the §7 table rows against `gradle/libs.versions.toml` and the `minSdk` in
  `app/build.gradle.kts`, and fails on a stale value (negative-tested by reverting the Kotlin row).
  `AGENTS.md` §13.6 now lists the exact triggers that make a project-context update mandatory.

## 2026-11-24 — M1–M4: SVG diagrams end-to-end on `svg-test` (uncommitted)

**M1 — extraction + sanitising (pure JVM logic).** `ui/markdown/SvgBlocks.kt` adds a
CommonMark-compatible fence scanner (`RenderBlock`, `extractSvgBlocks(text, streaming, startOrdinal)`,
`SvgExtraction`), a strict allowlist sanitiser (`MAX_CHARS 64k`, `MAX_ELEMENTS 300`, `MAX_DEPTH 16`,
`SvgRejectReason` for 10 failure classes) and `svgAccessibilityLabel`. Sanitiser now also rejects
`data:` URIs anywhere and two root documents in one fence.

**M2 — KSVG renderer.** `ui/markdown/DiagramRenderer.kt` (`DiagramRenderer` interface +
`KsvgDiagramRenderer`) parses off the main thread with a 1.2 s timeout, `parseAnimations = false`,
`SilentLogger`, `externalFileResolver = null`, `isInternalEntitiesEnabled = false`, and an
SHA-256 keyed LRU of 24 parsed documents.

**M3 — UI.** `ui/markdown/DiagramBlock.kt` renders a paper-background card (Loading / Ready /
Failed), a full-screen vector dialog on tap, and TalkBack labels from `<title>`/`<desc>`. `AiRichText`
now builds `List<RenderBlock>` and dispatches text vs `DiagramBlock` (math normalisation applies to
text blocks only). No per-block fade — diagrams appear at full opacity, preserving the streaming
polish invariant.

**M4 — prompts v2 + output budget.** Assets renamed to `*_v2.txt` with keys `*_prompt_v2` and
bundled `configVersion = "bundled-v2"`. The shared OUTPUT CONTRACT gained a full `## Diagrams (SVG)`
spec (block format, strict XML rules, element allowlist, geometry/readability rules, colour palette,
accessibility, budgets, placement, forbidden alternatives) plus one worked, renderer-validated
example. Each tool got its own diagram policy: Answer draws for structures/processes/circuits/graphs
and still tells the student to practise the textbook diagram; Buddy draws at most 1–2 to teach;
Exercise uses diagrams only as question stimuli (max 2 per set, never an answer). `maxOutputTokens`
raised to 8192 (Answer), 6144 (Buddy), 8192 (Exercise) against the verified 65,536 ceiling of
`gemini-3.5-flash-lite`.

**M4b — coverage + test wiring.** The contract now lists the diagrams each HSC subject needs
(Physics circuits/ray/force/graphs, Chemistry structures/apparatus/curves, Biology organs/cycles,
Mathematics graphs/constructions) and tells the model to pick the one diagram the text cannot
convey. `app/build.gradle.kts` declares `src/main/assets/prompts` as an input of every `Test`
task: the contract tests read the assets from disk, so without this an asset-only prompt edit
left the suite UP-TO-DATE and the contract silently stayed "green" on stale text.

**Verification:** 568 JVM tests / 0 failures / 12 skipped (46 files, +65 tests over M0);
`assembleDebug` green (APK 34.2 MB); lint 0 errors / 42 warnings; `assembleDebugAndroidTest` green
(7 `DiagramRenderTest` cases, not executed — device QA is the owner's). Prompt contract: 11 checks;
prompt example validated through sanitizer + KSVG parse (`PromptDiagramTest`).

**Tooling note:** `connectedDebugAndroidTest` reports a spurious failure on wireless ADB —
Google Issue 556780790 (AGP 9.4.x), fixed only in AGP 9.5.0-alpha06. Raw `am instrument` reports
`OK (6 tests)`; the HTML/XML report shows 0 failures.

## 2026-11-24 — M0: SVG toolchain gate on `svg-test` (branch only)

Toolchain migration required by KSVG (`hu.oandras.ksvg:ksvg:1.0.0-beta03`, Kotlin 2.4 metadata):

- AGP 9.4.0 → **9.4.1**; KGP **2.2.10 → 2.4.20** (via `kotlin-android` alias `apply false` on the
  buildscript classpath — AGP 9.4.x pins KGP 2.2.10); KSP **2.2.10-2.0.2 → 2.3.14** (standalone
  KSP2 line, supports KGP 2.3.20–2.4.x).
- `minSdk 24 → 26` (KSVG hard requirement).
- AndroidX/Compose alignment forced by KSVG's graph: Compose BOM **2025.06.01 → 2026.06.01**
  (ui 1.11.4, material3 1.4.0), activity-compose **1.13.0**, core-ktx **1.19.1**,
  lifecycle **2.11.0**, coroutines **1.11.0**.
- Added `ksvg` dependency only (no feature code yet).

**Verification:** `:app:assembleDebug` green; **503 tests, 0 failures, 12 skipped**; lint 0 errors
and 0 `NewApi`; KSVG native lib LOAD segments are 16 KB aligned (`p_align = 0x4000`);
installed and launched on TB336FU with no FATAL/NoSuchMethod in logcat; debug APK 27.6 MB.
