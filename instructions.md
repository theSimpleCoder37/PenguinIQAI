# instructions.md — PenguinIQ AI Android frontend handoff

Last updated: 2026-09-14
Last verified build/tests: 2026-09-15 — `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL (30 unit tests pass). Branch: test-branch.

## 1. Purpose of this file

This file lets a new AI agent continue this project without reading the old conversation.

If you are a new agent:

1. Read this file first.
2. Then read `ROADMAP.md`.
3. Then inspect the actual repository files before assuming anything.
4. Treat `frontend.md` as the final frontend specification.
5. Use `data.js` for screenshots/mock content only, and `Plan.md` only for product/backend context.

Do not invent missing code, specs, screenshots, versions, or assets. When a required source is absent, stop and ask for it.

## 2. What we are building

We are rebuilding an existing HTML/CSS/vanilla-JS PenguinIQ AI prototype natively in Kotlin + Jetpack Compose.

Product:

- MSBSHSE/HSC Class 11/12 Science study app.
- Three tools: Answer Maker, Exercise Maker, Learner Buddy.
- Fixed phone composition: 360 × 800.
- 1 px in the web prototype = 1 dp in Compose.
- Minimal, clean, premium penguin UI.

Current scope is frontend only:

- Complete UI and interactions.
- Mock data and fake streaming.
- Local device persistence when its phase arrives.
- No Supabase retrieval.
- No real Gemini embedding/generation.
- No backend processing.

Repository root:

- `/home/rehan/AndroidStudioProjects/PenguinIQAI`
- Android app module: `app/`
- Application/package ID: `com.penguiniq.ai`
- `minSdk = 24`
- `targetSdk = 37`
- Compose UI with Material3.
- Navigation, DataStore, Lifecycle ViewModel, Coroutines, Coil 3, and Material extended icons are already available as dependencies.
- Room and KSP are intentionally not added yet. Add them in Phase 5 when `SessionRepository` is implemented.

Important specs and sources:

- `ROADMAP.md` — project progress, phases, acceptance rules, strings, verification checklist.
- `/home/rehan/Downloads/frontend.md` — authoritative frontend specification.
- `/home/rehan/Downloads/data.js` — authoritative mock syllabus, seed sessions, fake AI generators, wording source.
- `/home/rehan/Downloads/Plan.md` — whole-system documentation and backend/product context. Do not use it to override frontend parity decisions.
- `/home/rehan/AndroidStudioProjects/PenguinIQAI/fonts/` — six WOFF2 font files.

## 3. Actual current implementation

### Phase 0 — completed

Completed:

- Android/Studio/SDK/emulator concepts.
- Project-structure understanding.
- First successful emulator run.
- Gradle and version-catalog understanding.
- Core dependencies added and build verified.
- Preview standardized at 360 × 800.
- Debug APK successfully generated.

### Phase 1 — completed

Phase 1 only taught and demonstrated Kotlin and Compose fundamentals.

Completed learning/demo areas:

- Variables and types.
- Functions.
- Conditions, lists, maps.
- Classes, data classes, null safety, enums, sealed classes.
- Compose basics and recomposition.
- Column/Row/Box layouts.
- Modifier chains and ordering.
- Text, Button, Image, Icon, Surface.
- State, `remember`, `rememberSaveable`, derived state.
- LazyColumn, keys, auto-scroll.
- `LaunchedEffect`, delayed work, animations.

Demonstration implementation:

- `app/src/main/java/com/penguiniq/ai/practice/PracticeBasics.kt`
- Currently 487 lines.
- Contains Variables, Functions, Conditions, Classes, Null Safety, Enum/Sealed, Layout, Modifier, Elements, State, LazyList, and Effects examples.
- These are practice/demo composables, not final product screens.
- They compile and should continue to compile while they remain present.

Temporary runtime entry:

- `app/src/main/java/com/penguiniq/ai/MainActivity.kt`
- `MainActivity` currently renders `EffectsPractice()` inside the template theme.
- This is only a Phase 1 runtime/preview convenience, not Splash/Home/Chat.
- Replace it with navigation/screens when those phases arrive.
- It retains the template `Greeting` and 360 × 800 preview.

Template files not yet replaced:

- `app/src/main/java/com/penguiniq/ai/ui/theme/Color.kt` — DONE in Phase 2 (Penguin palette).
- `app/src/main/java/com/penguiniq/ai/ui/theme/Theme.kt` — DONE in Phase 2 (`PenguinIQTheme`).
- `app/src/main/java/com/penguiniq/ai/ui/theme/Type.kt` — DONE in Phase 2 (Manrope/Caveat + `caveatTitle`).

Fonts:

- Six WOFF2 files exist at project-root `fonts/`.
- DONE in Phase 2: converted to TTF with fontTools and placed in `app/src/main/res/font/`
  (`manrope_400.ttf`…`manrope_800.ttf`, `caveat_600.ttf`); usWeightClass verified per file.
- `Type.kt` wires them via `ManropeFamily` / `CaveatFamily`.
- The temporary `.fonts-venv/` conversion venv remains at project root; delete it if unwanted.

### Repository progress right now

- Phase 0: done.
- Phase 1: done.
- Phase 2: done — `Dimens.kt`, `Color.kt`, `Shape.kt`, `Type.kt` (Manrope/Caveat wired from
  `app/src/main/res/font/` TTFs converted from `fonts/*.woff2`), `Theme.kt`
  (`PenguinDarkColors`/`PenguinLightColors`, `ThemePref`, `PenguinIQTheme`,
  `LocalPenguinColors.userBubble`), `TokenGallery.kt` demo (dark/light 360×800 previews),
  `PenguinTokenTest` (token-exactness unit tests). Template `PenguinIQAITheme` removed.
- Phases 3–11 done (Models, data.js corpus, mock AI, seed sessions, nav shell, DataStore+Room state,
  shared components, overlays, Lottie splash, Home gate, FilterRow/pickers, Chat screen).
- Phase 18.1 done (Home tool cards + primary CTA, dead `[Settings]` link removed).
- Phase 18.2 done (Splash warm-start skip via splashSeen preference; pop/bob replaces 360° spin).
- Phase 18.3 done (Chat sticky-bottom scroll: two-effect split, no force-scroll during streaming).
- Phase 18.4 done (Golden-path UI smoke test: `GoldenPathTest.kt` for regression testing; run with `connectedDebugAndroidTest`).
- Phase 18.5 done (Setup flow: guided "Welcome" sheet for first-run, auto-focus key field, clickable `aistudio.google.com` link).
- Phase 18.6 done (History: top-bar history entry; delete + undo reusing UndoPayload).
- Phase 18.6 fix: long-press never fired on-device (parent verticalScroll won the gesture race) → re-designed as right→left swipe-to-delete via M3 `SwipeToDismissBox` (35% threshold, errorContainer + Delete glyph, Undo toast as safety net); red renders only mid-swipe (transparent flat rows bled through at rest); rows keyed by `session.id` (stale dismissed state otherwise survived deletion on the reused positional slot); plain SessionRow path unchanged.
- Next implementation checkpoint is Phase 12 — Exercise Maker Screen (staged empty copy, Generate CTA, pane).

## 4. Locked project/architecture decisions

### UI parity rules

- The web prototype and exact `frontend.md` values/rules win.
- Use exact hexes, spacing, radii, timings, and copy strings copied from the specs.
- Use 1 px = 1 dp.
- Do not port browser bezel, page shadow, `palette.html`, test harness chrome, or unrelated dev files.
- AI assistant replies are flat, full-width text, not bubbles.
- Send is disabled unless subject is selected, no streaming is active, and draft/attachment exists.
- Storage follows the versioned web model and migration rule from the roadmap.
- Fonts are bundled, not treated as optional remote fonts.
- `--t-display` remains reserved/unused.
- Bubble radius currently follows the token value from `frontend.md`, not the older 18 dp value.
- Sheet-top radius follows the token value from `frontend.md`, not the older 28 dp value.
- Touch feedback uses ripples, not hover states.

### State and architecture direction

Future implementation must use:

- One `AppViewModel`.
- One `uiState: StateFlow<AppUiState>`.
- One `UiEvent` sealed class.
- One `fun onEvent(...)` reducer.
- Immutable `AppUiState`.
- Compose recomposition rather than manual view mutation.
- `StateFlow` instead of exposing mutable state.
- `Flow` collection for streaming.
- DataStore for preferences/setup.
- Room for sessions/messages when Phase 5 arrives.
- File-path image references, not large image blobs in the database.

### Product/backend boundaries

- Frontend now, backend later.
- The mock repository must be architected so the real backend can replace it without rewriting UI.
- Do not implement Plan.md-only deferred features during parity work, including:
  - Marks selector.
  - Multi-question input.
  - Markdown/LaTeX rich rendering.
  - Citation chips.
  - Full splash scenery.
  - Real Gemini calls.
  - Supabase retrieval.
  - Custom backend-stored prompts.

## 5. Upcoming phases

Use `ROADMAP.md` as the working task list. In brief:

- Phase 2: `Dimens.kt`, palette, dark/light schemes, `ThemePref`, inverse/scrim/elevation tokens, fonts, shapes, typography.
- Phase 3: `Models.kt`, syllabus corpus, waiting words, mock fake AI, reply selection, seed sessions, title/date formatting.
- Phase 4: navigation routes, `AppNavHost`, shell layering, overlay state, edge-to-edge/keyboard behavior.
- Phase 5: `AppUiState`, `UiEvent`, ViewModel reducer, DataStore, Room, seeds, migration, setup predicate.
- Phase 6: TopBar, tool pill, buttons, filter button, segmented pill, session rows, icons, chat text widgets, attach chip.
- Phase 7: drawer, settings/picker/info sheets, dropdown menu, snackbar/toast, scrim behavior.
- Phase 8: Splash mascot, entry/bob animation, timings, theme-before-paint behavior.
- Phase 9: Home gate states and reactive settings unlock.
- Phase 10: subject/chapter filter flow and picker behavior.
- Phase 11: Answer Maker/Learner Buddy chat UI, guards, input, attach, waiting words, streaming, language mode.
- Phase 12: Exercise Maker staged empty states, CTA behavior, session selection.
- Phase 13: History sorting, rendering, resume behavior.
- Phase 14: New Chat/cancel/Undo/session reuse/tool switching.
- Phase 15: Exact motion durations and interaction timing.
- Phase 16: Loading/empty/error/success, accessibility, pixel checklist, tablet/multi-window behavior.
- Phase 17: Visual, functional, responsive, and prototype-parity verification.

## 6. How to work on future phases

### Phase-level operating rule

- Complete the entire assigned phase end to end.
- Do not stop after every individual micro-task/task.
- Do not wait for the user between micro-tasks inside one phase.
- Build supporting composables, wiring, previews, tests/checks, and docs updates for that phase together.
- Update `ROADMAP.md` checkboxes, progress tracker, and changelog when the whole phase is complete.
- Only then explain the finished phase to the user.
- Ask for `Yes` before starting the next phase.
- If the user says `ruko, ye samjhao`, pause immediately and explain in more depth.

### Research and file-work rules

- Read the relevant file before editing it.
- Prefer editing existing files over creating new files.
- Keep changes scoped and explainable line by line later.
- Use existing package naming and project conventions.
- Inspect strings, tokens, routes, and models directly rather than relying on memory.
- Prefer parallel independent reads, but do not use guessed parameters for dependent calls.
- Do not use shell output or code comments as the teaching conversation.

### Communication rules

- Use simple Hinglish for explanations.
- Use English only where the technical terminology is clearer or more natural.
- Keep implementation code clean and formatted.
- Avoid huge undifferentiated code dumps.
- For each meaningful file change, record:
  - Full file path.
  - Whether it was added, modified, or deleted.
  - What changed.
  - Why it changed.
  - How it supports the phase goal.

## 7. Mandatory phase completion checks

A phase is not complete merely because code was written.

Every finished phase must have:

1. Successful `./gradlew :app:assembleDebug`.
2. Successful `./gradlew :app:testDebugUnitTest`.
3. Successful phase-specific behavior checks.
4. Supported `@Preview` checks where applicable.
5. Updated roadmap status.

Relevant Gradle commands:

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Notes:

- Run commands from `/home/rehan/AndroidStudioProjects/PenguinIQAI`.
- Do not use `cd <directory> && <command>`; use the tool’s working-directory option.
- Instrumented tests need a connected emulator/device and are not part of routine local completion unless one is available.
- If any command fails, fix it and rerun it. Do not mark the phase complete based on intent.

## 8. Error-handling protocol

If a build, test, preview, or behavior check fails:

1. Find the exact error, file, and line.
2. Explain what the error means in very simple Hinglish.
3. Explain why it likely happened in this project.
4. Explain how you fixed it, file by file.
5. Rerun the failed command/check.
6. Report both failures and successful reruns.
7. Do not hide generated warnings or partial fixes.

For Compose/Kotlin issues especially explain:

- Missing imports.
- Nullable-state misuse.
- Modifier ordering.
- Recomposition behavior.
- Incorrect state scope.
- Non-exhaustive `when`.
- Missing preview parameters.
- Resource naming/resource-path errors.

## 9. Post-phase explanation format

After each completed phase, explain it in simple Hinglish with these eight headings:

1. What was the main goal of the phase?
2. What exactly did we implement?
3. Why did we implement it this way?
4. What important concepts were introduced?
5. How does the complete flow work?
6. Why did we choose this architecture/approach instead of alternatives?
7. What changed in the existing project?
8. What did we achieve after completing this phase?

Then include:

- Verification commands run.
- Pass/fail results.
- Any errors encountered and how they were fixed.
- Updated `ROADMAP.md`.
- The current phase position and exact next phase.

End with a clear request for `Yes` before continuing.

## 10. Immediate continuation point

The next new agent should start with:

- Phase 12 — Exercise Maker Screen (12.1–12.5). Phases 3–11 are complete.
- Rule added (2026-09-15): a phase is ✅ only when `assembleDebug` passes at that commit;
  if a later phase breaks an earlier one, mark BOTH 🟨 until fixed.
- Keep the final output visually and behaviorally aligned with `frontend.md`.

Before Phase 3 implementation, verify the presence and usability of:

- `/home/rehan/Downloads/frontend.md`
- `/home/rehan/Downloads/data.js`

If these are unavailable, ask the user rather than fabricating specs or mock data.

---

## Phase 7 (attachments): attachments done

Completed 2026-09-16:
- Added ImageStore.kt with downscale pipeline (max 1280px, JPEG quality 80, fallback copy)
- ChatScreen: uses ImageStore.copyImageToInternal, fullscreen viewer state
- ChatWidgets: FullscreenImageViewer, UserBubble/AttachChip with onImageClick callbacks
- Tests: calcInSampleSize tests pass
- Build: 49 passing tests (44 baseline + 5 ImageStore)

---

## Phase 8 (polish): drawer inset, penguin empty states, send .38, picker dot — done

Completed 2026-09-16:
- Drawer content wrapped in statusBarsPadding column (header clears clock)
- mascotPlate token (BellyWhite dark / IceMist light) + reusable EmptyState + 4 previews
- Applied to Chat/Exercise/History/Picker no-match (exact bodies intact)
- Disabled Send uses onSurface .38 alpha; picker whole-subject bullet is now a 6dp dot
- Restored Phase 7 ChatScreen wiring (ImageStore, viewer, onImageClick) that a mid-session checkout had reverted
- Build: 49 passing tests

---

## Phase 9 (seam): AiService + Message.error + Retry — done

Completed 2026-09-16:
- NEW `data/AiService.kt`: `AiService` interface + `MockAiService` (TTFT 1200ms, 1–2 chars/15–25ms; injectable timing for tests). `MockAi` unchanged.
- `Message.error: String? = null` (transient; Room has no error column). `UiEvent.RetryMessage` + VM `markError()`/`retry()`; exercise failure → toast (no new UI).
- `AiError` composable (tokens, 48dp Retry, Role.Button) rendered in ChatScreen AI branch; dormant with mock (zero visible change).
- NEW `AiServiceTest` (5 pure JVM tests). Reducer `retry()` is Android-bound — manual/device verification only.
- Architecture note: ALL generation now flows through `aiService` (plain VM property; no ctor params — `(Application)`-only ctor required). Future real backend = second impl + ViewModel factory; no UI/reducer/Room changes at swap. Key encryption + API syllabus deferred to backend phase.
- Build: 54 passing tests. Golden-path execution device-pending (compiles; no emulator in workspace).

---

## Phase 11 (responsive): system-bar insets, compact tool pill+menu, picker polish, 400dp tablet column — done

Completed 2026-09-16:
- Drawer content `systemBarsPadding()` (footer clears 3-button/gesture nav) + Home `navigationBarsPadding()`; rest audited-sufficient (unchanged).
- Tokens tightened: `ToolPillMinWidth` 116→88, `DropdownMinWidth` 168→120, `ContentColumnDp` 360→400; tool menu moved into new `PenguinTopBar.centerOverlay` slot (pill-anchored, 36dp offset; <360dp pill min 72).
- Picker: 48dp search + Search IME + auto-focus, 12dp search→list, 56dp rows + selected fill, `outlineVariant` dividers; sheets content-capped + centered on tablets (background full-width).
- `nearBottomPx` raw-px → density-converted; 20 size-class previews (both themes); golden-path latent bugs fixed (`chat_input`/`api_key_field` tags, Espresso `pressBack`, bounded streaming wait) — androidTest compiles, on-device run pending (no device in workspace).
- Build: 54 passing tests. BOM still pinned (Compose BOM 2025.06.01 + ui-test 1.7.8).

---

## Phase 11 follow-up fix (tablet screenshots) — done

Completed 2026-09-16:
- Tool menu full-width root cause fixed: menu Surface `width(IntrinsicSize.Max)` (hugs widest item; rows uniform); pill label `weight(1f)` removed (content-hug + ellipsis).
- Drawer sheet starts below the status bar (sheet-level `statusBarsPadding`); content keeps bottom/side insets only.
- Rotation audit: breakpoint + column + sheets all recompose correctly; 400dp centered column on wide screens is by design.
- Build: 54 passing tests + androidTest compiles. Nothing else changed.

---

## Phase 11 follow-up 2 (fluid tablet layout) — done

Completed 2026-09-16 (user override: no fixed-width strip on tablets):
- `contentColumnWidthDp` is now proportional: full-bleed below 600dp (phones identical), `round(w × 0.84)` capped at 900dp above (800→672, 1280→900); fixed 400dp consts removed.
- `RootShell` measures with `BoxWithConstraints` (rotation/multi-window/foldables remeasure), single centered path; sheets + bubble clamp follow the same rule.
- Tool menu anchors to the pill itself (centered), offset 44dp = pill 40 + 4 gap.
- Build: 54 passing tests + androidTest compiles. Drawer/tokens/strings/reducer/dependencies untouched.

---

## Phase 11 follow-up 3 (full-bleed, no side bars) — done

Completed 2026-09-16 (user: white bars portrait + landscape with drawer open):
- Root cause: drawer scrim draws inside the drawer — any column margin stays undimmed. Removed the centered column entirely; shell is full-bleed, screens fill via fillMaxSize/weight/fractions.
- `contentColumnWidthDp` = identity (bubble 82 % follows); sheets keep proportional inner rule (`dialogContentWidthDp`) — praised sheet look unchanged.
- Build: 54 passing tests + androidTest compiles. Nothing else changed.

---

## Phase 11a (pill + drawer responsiveness) — done

Completed 2026-09-16:
- Pill: stable per-device width (`toolPillWidthDp` = 46 % clamped [128, 176], slot-capped, 72 floor); slot measured via `BoxWithConstraints`; label+arrow centered; `ToolPillMinWidth` deleted.
- Drawer: responsive width (`drawerWidthDp` = 82 % clamped [260, 400], phone look preserved); internals tokenized; footer labels aligned at 24 dp.
- Build: 56 passing tests (2 new) + androidTest compiles. Full-bleed shell, menu, sheets, reducer untouched.

---

## Phase 10 (interaction): haptics, selectable answers, 3-line composer, cold-start bg, lazy history — done

Completed 2026-09-16:
- Haptics (composable level, VM untouched): send/new-chat LongPress; PickerRow + toast Undo TextHandleMove (KeyboardTap is deprecated-platform-only).
- `AiText(selectable)` via SelectionContainer — chat settled-only (`!pending && error == null`), exercise always; styling untouched.
- Composer: `singleLine = false, maxLines = 3`; IME Send + send guard unchanged; golden-path text input unaffected.
- Cold start: `polar_night`/`snow_field` colors (exact Color.kt values) + `windowBackground` in `themes.xml` and NEW `values-night/themes.xml`.
- History list is now `LazyColumn` keyed by session id (same card/dividers/rows); chat keeps index keys (correct for streaming mutation).
- Build: 54 passing tests + androidTest compiles. Device check pending (no emulator in workspace).
