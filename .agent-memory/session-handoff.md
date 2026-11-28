# Session Handoff — PenguinIQ AI

> **Purpose:** let a fresh agent continue with zero ambiguity. Keep it short; history belongs in
> `changelog.md`. Update this file at the end of every meaningful session.
>
> **Last session:** 2026-11-28 · **Branch:** `test-branch` · **Code HEAD:** `1978f25`
> **Working tree:** clean; P1d + P0-streaming/scroll + SVG-P0 + SVG-DRAW + docs guard committed and
> pushed to `origin/test-branch`.

---

## Last completed task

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

**Merged and pushed.** JVM tests + build + lint are green, device diagram tests are 8/8, and the
owner confirmed smooth scrolling. `svg-test` was fast-forwarded into `test-branch`, pushed as
`1978f25`, and deleted. Stay on `test-branch`; no commit approval is pending.

## Incomplete work / open items

1. **Done:** owner confirmed long-chat scrolling feels smooth around SVG diagrams.
2. **Done:** committed all fixes + docs guard as `1978f25`; fast-forward merged into `test-branch`,
   pushed to `origin/test-branch`, and deleted the local `svg-test` branch.
3. If a *new* freeze appears, use low-overhead evidence: reset `dumpsys gfxinfo`, capture
   `framestats`, or add one-shot timing around diagram parse/draw. Do **not** run
   `am profile --sampling 1000` again — it caused an ANR (KI-T2). Known remaining bounded cost:
   active-tail `splitForStreaming`/`activeTailRenderMode` scans within 6k/12k (KI-09).
4. **M5 complete** — merge is done; remaining diagram-look decisions are owner decisions in
   `current-state.md`.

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

- `./gradlew :app:testDebugUnitTest` → **629 tests, 0 failures, 0 errors, 12 skipped** (51 files).
  A timing-only `RendererPerformanceTest.split_for_streaming_is_linear_in_input_size` failure
  occurred once earlier and passed isolated; latest full runs are green.
- `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL, APK 34,184,000 bytes.
- `./gradlew :app:lintDebug` → 0 errors, 42 warnings, 3 hints.
- Device `DiagramRenderTest` → **8/8, XML failures=0** (measured draw: main first 1.92 ms, later
  1.65 ms; prewarm 173.87 ms off-main). Gradle still exits 1 because of the wireless-ADB bug (KI-T1).
- `adb install -r app/build/outputs/apk/debug/app-debug.apk` → **Success** (SVG-DRAW build).
- `python3 scripts/validate-memory.py` → **PASS, 39 checks**. Stale/equal-date and stale-AGENTS
  branches tested directly; hook tested with a temporary git index (blocks without docs, passes
  with docs).
- `.githooks/pre-commit` → `bash -n` clean; installed copy updated after the change.

## Tests remaining

- None for this fix: owner scroll QA passed (2026-11-28).
- Optional future check: `adb shell dumpsys gfxinfo com.penguiniq.ai`.
- `./gradlew :app:connectedDebugAndroidTest` only for DB/UI smoke, on a **USB** serial; wireless
  ADB triggers Google Issue 556780790 (KI-T1).

## Exact next action

No code action pending. Stay on `test-branch` at `1978f25` (clean, synced with origin); owner
confirmed smooth scrolling. Start a new task only on explicit request. No further performance
investigation is needed for this report.

## Previous work context (still true)

SVG diagrams render in all three tools; prompts are v2; M0–P1c are committed through `9bdfa64`,
and all P1d/P0/SVG/docs work is now in `test-branch` at `1978f25`.
Diagram QA list from M5 (card appears while streaming, sharp/no stretch, full-screen zoom, broken
diagram card, exercise stimulus diagram, dark-theme paper) is still owner-owned.
