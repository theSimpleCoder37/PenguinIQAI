# Session Handoff — PenguinIQ AI

> **Purpose:** let a fresh agent continue with zero ambiguity. Keep it short; history belongs in
> `changelog.md`. Update this file at the end of every meaningful session.
>
> **Last session:** 2026-11-29 · **Branch:** `test-branch` · **Code HEAD:** `ff6e909`
> **Working tree:** **32 uncommitted files** (22 app source, 5 tests, project-context, 4 memory) —
> approved UI/UX refresh + tablet width/top-bar fix + citation source index. Build, JVM tests and
> lint are green. The latest APK is **installed on TB336FU** (2026-11-29 08:51); device QA is
> owner-controlled and structured visual QA is still pending. Do not commit until the owner asks.

---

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

**UI refresh + UI-2 are in the working tree, uncommitted.** JVM tests, debug builds and lint are
green. The newest APK **is installed** on TB336FU (2026-11-29 08:51); visual and instrumented QA
are **UNVERIFIED** because the owner explicitly handles screenshots/testing. HEAD is `ff6e909`,
the last committed performance/docs state. Do not commit until the owner asks.

### Latest follow-up (2026-11-29)

- **Chat width:** `ReaderMaxWidthDp` is now 1000 dp (was 760); filters, messages and composer
  share it. User bubbles cap at 82 % of that column.
- **Top bar:** ≥600 dp gets a leading spacer of `(trailingSlots − 1) × 48 dp`, so the 48 dp Back
  and the 144 dp NewChat/History/Settings cluster reserve equal width. The pill is truly centred;
  compact phones keep the old layout.
- **Citations:** filled 48 dp pills with truncated titles are gone. A muted `Source/Sources` label
  and text-only `S1…S6` links (40 × 48 dp, full TalkBack title) open the existing detail sheet.
  On ≥600 dp citations and copy/regenerate share one footer row; on phones they stack.
- **Window width:** bubble cap uses `LocalWindowInfo.containerSize`, not `screenWidthDp`.
- **Installed:** latest debug APK installed on TB336FU at 2026-11-29 08:51; no screenshots or taps
  were performed by the agent.
- **Deliberately not changed:** prompt contract (the model still prints `Sources:`); no new
  routes, dependencies, Room schema or migration.

## Incomplete work / open items

1. **Owner-controlled:** when asked, install the latest APK and check 360 dp + 1280 × 800
   landscape: one-row source footer, centred top-bar pill, ~1000 dp chat column, first-run flow,
   key save status, history delete/undo and reduced-motion splash. Do not tap around unasked.
2. **Pending:** run `connectedDebugAndroidTest` on a **USB** serial to exercise `GoldenPathTest`.
3. **Pending:** if approved, commit the **32-file** diff and update this file with the commit hash.
4. The Lottie dependency still has **no animation asset**; the splash uses a static mascot and a
   reduced-motion branch. Adding a one-shot Lottie splash requires an approved asset (≤100 KB).
5. If a *new* freeze appears, use low-overhead evidence: reset `dumpsys gfxinfo`, capture
   `framestats`, or add one-shot timing around diagram parse/draw. Do **not** run
   `am profile --sampling 1000` again — it caused an ANR (KI-T2). Known remaining bounded cost:
   active-tail `splitForStreaming`/`activeTailRenderMode` scans within 6k/12k (KI-09).

## Files most relevant now

| Path | Why |
|---|---|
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

- `./gradlew :app:testDebugUnitTest` → **630 tests, 0 failures, 0 errors, 12 skipped** (51 files).
  A timing-only `RendererPerformanceTest.split_for_streaming_is_linear_in_input_size` failure
  occurred once earlier and passed isolated; latest full runs are green.
- `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL, APK 34,184,000 bytes.
- `./gradlew :app:lintDebug` → 0 errors, 42 warnings, 3 hints (no warning in the changed
  citation/top-bar/bubble files).
- Device `DiagramRenderTest` → **8/8, XML failures=0** (measured draw: main first 1.92 ms, later
  1.65 ms; prewarm 173.87 ms off-main). Gradle still exits 1 because of the wireless-ADB bug (KI-T1).
- `adb install -r app/build/outputs/apk/debug/app-debug.apk` → **Success** on 2026-11-29 08:51
  (latest UI-2 build, TB336FU). No app launch/taps/screenshots were performed.
- `python3 scripts/validate-memory.py` → **PASS, 39 checks**. Stale/equal-date and stale-AGENTS
  branches tested directly; hook tested with a temporary git index (blocks without docs, passes
  with docs).
- `.githooks/pre-commit` → `bash -n` clean; installed copy updated after the change.

## Tests remaining

- **Device visual QA** for the UI refresh + UI-2 (owner): 360 dp and 1280 × 800 landscape,
  one-row source footer, centred pill, dark mode, large font.
- **Instrumented smoke** on a USB serial: `./gradlew :app:connectedDebugAndroidTest`; wireless ADB
  can report a false failure (Google Issue 556780790, KI-T1). Inspect XML
  `failures="0" errors="0"` before trusting the exit code.
- Optional performance check: `adb shell dumpsys gfxinfo com.penguiniq.ai`.

## Exact next action

The latest UI-2 APK is installed; ask the owner to review it, fix only issues the owner finds,
then commit the **32-file** diff **only after explicit approval**. HEAD is
`ff6e909`; do not disturb the existing performance work. No new performance investigation is
needed. Do not take screenshots or tap through the app unasked.

## Previous work context (still true)

SVG diagrams render in all three tools; prompts are v2; M0–P1c are committed through `9bdfa64`,
and all P1d/P0/SVG/docs work is now in `test-branch` at `1978f25`.
Diagram QA list from M5 (card appears while streaming, sharp/no stretch, full-screen zoom, broken
diagram card, exercise stimulus diagram, dark-theme paper) is still owner-owned.
