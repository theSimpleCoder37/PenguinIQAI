# Session Handoff — PenguinIQ AI

> **Purpose:** let a fresh agent continue with zero ambiguity. Keep it short; history belongs in
> `changelog.md`. Update this file at the end of every meaningful session.
>
> **Last session:** 2026-11-29 · **Branch:** `test-branch` · **Code HEAD:** `7e3b8e8`
> **Working tree:** **23 uncommitted files** (15 app source, 2 tests, 1 docs, 5 memory) — Phase 18.12
> compact selector redesign on top of the approved UI refresh. JVM **640/640** (52 files) and the
> debug build are green. The latest APK is **installed on TB336FU** (2026-11-29 16:47); device QA
> is owner-controlled and still pending. Do not commit until the owner asks.

---

## Latest task — Phase 18.12 compact selectors (uncommitted)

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
Lint not re-run after the shape sweep. No screenshots/taps/instrumented tests by the agent.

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

Vector crispness, fullscreen zoom, aspect ratio, cache size (24), sanitizer and fallbacks are
unchanged. Device `DiagramRenderTest` is **8/8**, and the owner confirmed on 2026-11-28 that
long-chat scrolling now feels smooth around SVG diagrams.

## Current focus

**Phase 18.12 is in the working tree, uncommitted.** JVM tests and debug builds are green; the
latest APK is installed on TB336FU (2026-11-29 16:47). Visual and instrumented QA are
**UNVERIFIED** because the owner handles screenshots/testing. HEAD is `7e3b8e8`; do not commit
until the owner asks.

### Prior context (still true)

- UI refresh + UI-2 remain uncommitted in the same working tree. UI-2's 1000 dp reading column is
  restored by Phase 18.12's adaptive **1000 dp** after the 800 dp box failed visual QA; its top-bar
centring and citation footer are unchanged.
- The model still prints `Sources:`; prompt contract untouched. No new route, dependency, Room
  schema or migration.

## Incomplete work / open items

1. **Owner-controlled:** check Phase 18.12 landscape Buddy: two separate filled 12 dp chips
   (32 dp visible / 48 dp touch) with no rectangle flash, disabled Chapter until subject,
   long-chapter ellipsis, no header mode pill, footer `⇄ Hinglish/English`, 1000 dp adaptive reading
   column and 16 dp surfaces; then Exercise required Chapter and Answer without mode.
   Do not tap around unasked.
2. **Pending:** run `connectedDebugAndroidTest` on a **USB** serial to exercise `GoldenPathTest`.
3. **Pending:** after sign-off, update `docs/project-context.md` (52 files / 640 tests, review
   stamp), run the validator, commit the **23-file** diff and update this file with the hash.
4. The Lottie dependency still has **no animation asset**; the splash uses a static mascot and a
   reduced-motion branch. Adding a one-shot Lottie splash requires an approved asset (≤100 KB).
5. If a *new* freeze appears, use low-overhead evidence: reset `dumpsys gfxinfo`, capture
   `framestats`, or add one-shot timing around diagram parse/draw. Do **not** run
   `am profile --sampling 1000` again — it caused an ANR (KI-T2). Known remaining bounded cost:
   active-tail `splitForStreaming`/`activeTailRenderMode` scans within 6k/12k (KI-09).

## Files most relevant now

| Path | Why |
|---|---|
| `ui/components/FilterRow.kt` + `SelectorChipModel.kt` | two compact chips, labels/caps/a11y |
| `ui/components/ChatWidgets.kt` | composer shape + Buddy reply-mode footer |
| `ui/theme/Shape.kt` + `Dimens.kt` | 16/12/full shape roles, 1000 dp width, chip tokens |
| `ui/components/PenguinSheets.kt` | picker rows with selected/radio semantics + 16 dp surfaces |
| `ui/state/StreamingPatchGate.kt` | gate + caret patch builder |
| `ui/state/AppViewModel.kt` | `streamReply`/exercise accumulation, terminal settle |
| `ui/markdown/StreamingRenderCache.kt` | freeze/incremental contract, tail fallback, keys |
| `ui/markdown/AiRichText.kt` | frame sampler, plain fallback, block dispatch |
| `ui/markdown/StreamRender.kt` | segmented vs one-document split, tail mode |
| `ui/screens/ScrollFollow.kt` + `PlaceholderScreens.kt` | bottom-anchored follow |
| `ui/markdown/DiagramRenderer.kt` | cached `KSVGDrawable` + off-main scene prewarm |
| `SvgParseTest` + `DiagramRenderTest` | drawable reuse and aspect/letterbox guards |
| `scripts/validate-memory.py` + `.githooks/pre-commit` | project-context review stamp/freshness gate |
| `AGENTS.md` + `docs/project-context.md` | operating rule + stable facts; keep the stamp current |
| `.agent-memory/current-state.md` | status + `NEXT ACTION` |

## Tests performed

- `./gradlew :app:testDebugUnitTest` → **640 tests, 0 failures, 0 errors, 12 skipped** (52 files).
  A timing-only `RendererPerformanceTest.split_for_streaming_is_linear_in_input_size` failure
  occurred once earlier and passed isolated; latest full runs are green.
- `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL, APK 34,184,000 bytes.
- `./gradlew :app:lintDebug` → 0 errors, 43 warnings, 3 hints; the only changed-file warning is
  the pre-existing `Configuration.screenWidthDp` note in `FilterRow.kt` (no new error).
- Device `DiagramRenderTest` → **8/8, XML failures=0** (measured draw: main first 1.92 ms, later
  1.65 ms; prewarm 173.87 ms off-main). Gradle still exits 1 because of the wireless-ADB bug (KI-T1).
- `:app:installDebug` → **Success** on 2026-11-29 16:47 (latest Phase 18.12 follow-up build, TB336FU).
  No app launch/taps/screenshots were performed.
- `python3 scripts/validate-memory.py` → **PASS, 39 checks**. Stale/equal-date and stale-AGENTS
  branches tested directly; hook tested with a temporary git index (blocks without docs, passes
  with docs).
- `.githooks/pre-commit` → `bash -n` clean; installed copy updated after the change.

## Tests remaining

- **Device visual QA** for Phase 18.12 (owner): landscape Buddy selectors/mode footer/width,
  disabled Chapter, Exercise required Chapter, Answer no mode, dark mode and large font.
- **Instrumented smoke** on a USB serial: `./gradlew :app:connectedDebugAndroidTest`; wireless ADB
  can report a false failure (Google Issue 556780790, KI-T1). Inspect XML
  `failures="0" errors="0"` before trusting the exit code.
- Optional performance check: `adb shell dumpsys gfxinfo com.penguiniq.ai`.

## Exact next action

The latest Phase 18.12 APK is installed; ask the owner to review it, fix only issues the owner
finds, then update docs/memory and commit the **23-file** diff **only after explicit approval**.
HEAD is `7e3b8e8`; do not disturb existing performance work. Do not take screenshots or tap
through the app unasked.

## Previous work context (still true)

SVG diagrams render in all three tools; prompts are v2; M0–P1c are committed through `9bdfa64`,
and all P1d/P0/SVG/docs work is now in `test-branch` at `1978f25`.
Diagram QA list from M5 (card appears while streaming, sharp/no stretch, full-screen zoom, broken
diagram card, exercise stimulus diagram, dark-theme paper) is still owner-owned.
