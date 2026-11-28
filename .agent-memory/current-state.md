# Current State — PenguinIQ AI

> **Last updated:** 2026-11-28 · **Branch:** `svg-test` · **HEAD:** `9bdfa64`
> **Working tree:** P1d + P0-streaming/scroll + SVG-P0 + SVG-DRAW + docs-freshness guard, **uncommitted**.
> **Last verified:** JVM tests `629 / 0 failures / 0 errors / 12 skipped` (51 test files);
> `:app:assembleDebug` BUILD SUCCESSFUL (APK 34,184,000 bytes);
> `:app:lintDebug` 0 errors / 42 warnings / 3 hints;
> `DiagramRenderTest` **8/8 passed** on TB336FU; SVG-DRAW build installed;
> memory validator **39/39**, including new project-context freshness guard.
> **Owner QA (2026-11-28):** long-chat scrolling now feels smooth around SVG diagrams; no hard
> freeze observed after SVG-DRAW.
> Status vocabulary: **VERIFIED / IN PROGRESS / PLANNED / UNVERIFIED / BLOCKED**.

---

## Status

| Field | Value |
|---|---|
| Development phase | M0–P1c **committed**; P1d + P0-stream + SVG-P0 + SVG-DRAW **in working tree** |
| Overall | SVG diagrams render in all three tools; prompts v2 live; streaming/scroll path rebuilt; diagram scene work removed from scroll frames; owner confirms smooth scrolling |
| Class support | Class 11 only (Class 12 intentionally gated — `VERIFIED`) |
| Release readiness | Not ready: release optimization disabled, version gate not enforced, no CI (`VERIFIED`) |
| Working tree | `svg-test`; four fixes + docs-freshness guard uncommitted; code compiles, JVM/device tests green, owner QA passed |

---

## Milestones

| Phase | Scope | State |
|---|---|---|
| M0 | Toolchain gate: Kotlin 2.4.20, AGP 9.4.1, KSP 2.3.14, minSdk 26, Compose 1.11.4 | **VERIFIED**, committed `fa39df4` |
| M1–M4 | SVG extraction/sanitiser, KSVG renderer, diagram card + viewer, prompts v2 | **VERIFIED**, committed `87b7b9f`/`17da5ec` |
| M5 | Hardening + merge to `test-branch` + device QA | **IN PROGRESS** — device QA passed; merge remains |
| M6 | Diagram-first prompts, repair pass, polished card + zoom viewer | **VERIFIED**, committed `28e11cd` |
| P0 (SVG) | SVG spec, quality polish, subject fixtures | **VERIFIED**, committed `61b4585` |
| P1a | Explicit-diagram retry, jitter fixes, prompt de-duplication | **VERIFIED**, committed `222ffc8` |
| P1c | `SvgQuality.fitViewBox()` — stop diagrams being clipped at the viewBox edge | **VERIFIED**, committed `9bdfa64` |
| P1d | Long-chat scroll jank: one document per settled message, parsed-state LRU, lazy-list cache window, no settle remounts, measurement caches | **VERIFIED** in JVM/build/lint; owner confirms current long-chat scroll smooth |
| P0-stream | Streaming/scroll P0: allocation-before-gate fix, frame-driven sampler, incremental settled-block cache, tail fallback, bottom-anchored follow | **VERIFIED** in JVM/build/lint; owner confirms current streaming/scroll smooth |
| SVG-P0 | Residual scroll freeze near diagrams: move sanitise/polish/hash off the UI thread | **VERIFIED** in JVM/build/lint/install; superseded by SVG-DRAW on device |
| SVG-DRAW | Remaining freeze: cache the KSVG render scene in one drawable per document, prewarm it off-main, keep vector/fullscreen/aspect | **VERIFIED** by JVM 629/629, device pixel/aspect 8/8, build/lint/install and **owner scroll QA** |

### Verified facts that must not be re-litigated

- **Model output ceiling:** `gemini-3.5-flash-lite` allows **65,536** output tokens (Google model
  page + Vertex docs, checked 2026-11). Caps: Answer 12288, Buddy 8192, Exercise 12288.
- **KSVG preserves aspect ratio** — `KSVGDrawable` sets `RenderOptions.viewPort(0,0,w,h)` from its
  bounds and `RenderScene.applyViewport` honours `preserveAspectRatio` (default `xMidYMid meet`),
  so a clamped card letterboxes instead of stretching. Re-verified by the new device test
  `diagram_letterboxes_instead_of_stretching` (2:1 document in a square canvas).
- **Prompt assets are v2** (`answer_maker_v2.txt`, `buddy_prompt_v2.txt`, `exercise_prompt_v2.txt`)
  with keys `answer_prompt_v2` / `buddy_prompt_v2` / `exercise_prompt_v2` and bundled
  `configVersion = "bundled-v2"`.
- **Remote Config consequence:** a published payload carrying only `*_prompt_v1` fails
  `validateWirePayload`, so the app falls back to bundled v2. Re-publish with
  `python3 scripts/generate_firebase_config.py` before shipping.
- **P1d root cause (code + device evidence):** settled messages were split at blank lines into
  one Markdown tree per paragraph; LazyColumn disposal destroyed each tree; scrolling back
  re-parsed and re-measured LaTeX synchronously on the main thread. Baseline `dumpsys gfxinfo`
  on the **pre-P1d installed build**: 1,975 frames, 37 janky (1.87%), p50 12 ms, p90 34 ms,
  p95 61 ms, p99 800 ms, `Number Slow UI thread: 36`, `Number Slow issue draw commands: 11`.
  GPU p50 4 ms / p90 9 ms / p99 21 ms → main/UI-thread CPU, not GPU.

## P1d changes (uncommitted, still present)

| File | Change |
|---|---|
| `ui/markdown/StreamRender.kt` | `settledRenderBlocks` returns **one** trimmed document (streaming still segments). |
| `ui/markdown/MarkdownParseCache.kt` (new) | Bounded LRU (24) of the library's own `State.Success`; `CachedMarkdownState` exposes it as `MarkdownState`. |
| `ui/markdown/AiRichText.kt` | Settled blocks reuse the cached state; removed unconditional settle remounts; `isRenderableLatex` memoised (256); `LatexTheme` reused per colour scheme. |
| `ui/markdown/RichTable.kt` | Text-width LRU (512) keyed by text/style/density (not `TextMeasurer` identity, which changes on re-entry). |
| `ui/screens/PlaceholderScreens.kt` | `rememberLazyListState(cacheWindow = LazyLayoutCacheWindow(ahead = 800.dp, behind = 800.dp))`. |
| tests | Updated settled-block contract; cache reuse/bound tests; now extended by P0-stream suites. |

## P0-stream changes (uncommitted)

| File | Change |
|---|---|
| `ui/state/StreamingPatchGate.kt` (new) | 16 ms latest-wins gate; `tryEmit()` runs **before** `buildStreamingPatch()` so rejected deltas allocate nothing. |
| `ui/state/AppViewModel.kt` | `streamReply` accumulates in `StringBuilder`; terminal path converts once; separate exercise gate; `settle()` stamps the gate. |
| `ui/markdown/StreamingRenderCache.kt` (new) | Append-only render cache: settled blocks are frozen, only the active suffix is rebuilt; caret-only changes do not invalidate settled blocks; non-append replaces/reseeds. |
| `ui/markdown/AiRichText.kt` | `withFrameNanos` latest-value sampler replaces the 45 ms `delay`; stable block keys; plain-text/monospace fallback branch; per-colour-scheme `LatexTheme`. |
| `ui/markdown/StreamRender.kt` | `activeTailRenderMode()` detects open fence / odd `$$` / open table; 6,000-char heavy and 12,000-char plain tail ceilings; fixed trailing-newline table detection. |
| `ui/markdown/SvgBlocks.kt` | `RenderBlock.Text` gains `plain`/`monospace`; open ` ```svg ` fence at EOF no longer throws (`coerceAtMost`). |
| `ui/screens/ScrollFollow.kt` (new) + `PlaceholderScreens.kt` | Bottom-anchored follow: calculate the last item's **bottom** gap, respect real list end (`!canScrollForward`), distinguish user drag from programmatic follow, keep new-message follow. |
| tests | `StreamingPatchGateTest`, `StreamingRenderCacheTest` (+19 tests), plus existing performance/polish coverage. |

## SVG-P0 residual freeze (2026-11-28, uncommitted)

**Owner report after P0 install:** scroll jitter is much better and streaming is smooth, but an
occasional **hard freeze** remains during scrolling; owner suspects places containing SVG diagrams.

**Device evidence (pre-fix, `dumpsys gfxinfo ... framestats`):** 37 unique frames over 300 ms;
worst frames **1.4–2.9 s**. Breakdown of the worst frame: input 1.45 s, traversal
`PerformTraversalsStart → DrawStart` **1.25 s**, draw-record 0.1 ms, GPU 5.5 ms. Other severe
frames had traversal **1.0–1.25 s** and draw-record 40–96 ms; GPU stayed 2–6 ms. This proves the
stall is **main-thread measure/layout**, not GPU or draw-command submission.

**Code finding:** `KsvgDiagramRenderer.parse()` switched to `Dispatchers.Default` only around
`SVG.getFromString`. Sanitising, `SvgQuality.polishSvg()`, SHA-256 cache key and cache lookup ran
on the caller (main) thread first, so the first diagram entering the viewport could block a frame.

**Fix:** the whole preparation pipeline now runs inside `withContext(Dispatchers.Default)`;
only the finished `ParsedDiagram` (or null) returns to the UI. No rendering semantics, cache size,
timeout, sanitiser rules or diagram look changed.

**Incident during diagnosis:** a 1 ms ART sampling trace (`am profile start --sampling 1000`) was
run on the debug build and triggered an ANR (`Input dispatching timed out ... MotionEvent`). The
profiler was stopped immediately; this was diagnostic overhead, **not** a product-code regression,
and no code/data migration happened. Do not use that profiler for this class of UI freeze again
(see `known-issues.md` KI-T2).

## SVG-DRAW residual freeze fix (2026-11-28, uncommitted)

**Owner report + recording:** after SVG-P0, the remaining jitter/freeze still happens around SVG
diagram cards; the 17.35 s recording has 0.3–1.47 s frame gaps that coincide with diagram cards
entering the viewport (largest gap 365→366, 1.471 s).

**Root cause (code + device measurement):** `KsvgDiagramRenderer.draw()` called
`parsed.svg.renderToCanvas(canvas)`. In KSVG 1.0.0-beta03 that method has no scene ownership:
it calls `RenderScene.build(...)` on **every** invocation, so every scroll frame rebuilt the
complete SVG render tree. A dense fixture measured `first=42.15 ms`, `later=2.47 ms` before the
fix. The first draw after a card enters the viewport therefore still spent 42 ms+ on the main
thread, and several visible cards multiplied it.

**Fix:**

| File | Change |
|---|---|
| `ui/markdown/DiagramRenderer.kt` | `ParsedDiagram` now holds one `KSVGDrawable`; `draw()` sets its bounds and calls `drawable.draw()` (scene reused, viewport updated in place). `parse()` builds the drawable on `Dispatchers.Default` and **prewarms** its scene there by drawing once into a discarded 512 px `Picture`; the 1.2 s timeout now covers XML parsing only, so a slow prewarm can never reject a valid diagram. |
| `SvgParseTest` | New test asserts two cache hits return the same drawable (scene ownership survives cache reuse). |
| `DiagramRenderTest` | New `diagram_letterboxes_instead_of_stretching` proves the drawable preserves 2:1 aspect in a square canvas; streaming-pending test now uses a manual clock because the frame sampler intentionally never idles while streaming. |

**Measured on TB336FU debug build (1.92 ms main first draw):**

| Stage | Before | After |
|---|---|---|
| Parse (background) | ~30 ms | **173.87 ms** incl. prewarm |
| Main-thread first draw | **42.15 ms** | **1.92 ms** |
| Main-thread later draw | 2.47 ms | **1.65 ms** |

Prewarming moves the one-time render-tree build to the background, so it can delay the card's
`Ready` state (skeleton stays visible) but cannot block a scroll frame. If prewarm fails, the
first normal draw builds the scene as before; it is a performance step, not a correctness
dependency. Vector crispness, fullscreen zoom, aspect letterboxing, cache size (24), sanitizer,
fallbacks and visual output are unchanged.

**Verification:** JVM `629 / 0 failures / 0 errors / 12 skipped`; `DiagramRenderTest` 8/8 (XML
`failures="0"`, including pixel, dense, aspect, ordering, pending/invalid and fullscreen cases);
`:app:assembleDebug` green; `:app:lintDebug` 0 errors / 42 warnings / 3 hints; `adb install -r`
succeeded. **Owner QA passed (2026-11-28):** long-chat scrolling now feels smooth around SVG
diagrams; no hard freeze observed.

## Docs freshness guard (2026-11-28, uncommitted)

**Trigger:** the owner noticed `project-context.md` can silently go stale. The validator checked
its structure/toolchain but not freshness; the header was still 2026-11-24 while current-state was
2026-11-28.

**Changes:**
- `docs/project-context.md` review stamp refreshed to 2026-11-28; stale "device timing owner QA"
  sentence replaced with the confirmed result.
- `scripts/validate-memory.py` now requires the `Last verified against source` stamp and **fails**
  when it is older than `current-state.md`; its toolchain check also verifies the AGENTS §7
  Kotlin/AGP/Compose baseline (39 checks total).
- `.githooks/pre-commit` blocks build/manifest/schema/prompt/`net`/`data` changes staged without
  `docs/project-context.md`, and warns for other app source. Bypass: `git commit --no-verify`.
- `AGENTS.md` §13/§15 explains the rule; §7 stale Kotlin/AGP/Compose versions corrected.

**Verification:** validator 39/39; stale-date branch FAIL and equal-date PASS; AGENTS stale
baseline FAIL; hook temp-index test blocks without docs and passes with docs; `bash -n` clean;
updated hook installed and smoke-tested (`exit 0`).

## In progress

**Commit approval** — P1d + P0-stream + SVG-P0 + SVG-DRAW are complete and owner-confirmed; the
docs-freshness guard is implemented. All changes remain uncommitted. Do not commit until the user
explicitly asks.

**M5** — merge `svg-test` → `test-branch` still open.

## Open decisions (owner: user)

1. **Version gate** — `minAppVersionCode` is validated but never enforced; decide enforce / banner / delete.
2. **Dev-only code** — `practice/PracticeBasics.kt`, `ui/components/ComponentGallery.kt`,
   `ui/theme/TokenGallery.kt`. Keep as sandboxes or delete?
3. **Test-only production API** — `AiServiceGraph`, `MockAiService`, `LegacyAiServiceBridge`,
   `isTallMath`. Remove (requires test refactor) or keep?
4. **Diagram look on device** — fixed white paper card in dark theme: acceptable or dark variant?

---

## NEXT ACTION

**Owner has confirmed smooth scrolling; wait for explicit commit approval, then commit P1d +
P0-stream + SVG-P0 + SVG-DRAW + the docs-freshness guard.** No further performance work is needed.

1. On the user's explicit "commit" instruction, stage the four fixes + tests + docs, review the
   final diff, and commit (no push without permission). Author/committer when asked:
   `theSimpleCoder37 <thesimplecoder37@gmail.com>`.
2. If a *new* freeze appears later: use **low-overhead** evidence — reset `dumpsys gfxinfo`,
   capture `framestats`, or add one-shot timing around Markdown/LaTeX/table/diagram draw. **Do
   not** run `am profile --sampling 1000` again; it caused an ANR on this debug build (KI-T2).
   Remaining known bounded cost: active-tail scan/split is linear within the 6k/12k caps (KI-09).

### P0-stream evidence (this session)

| Check | Result |
|---|---|
| JVM unit tests | **629 / 0 failures / 0 errors / 12 skipped** (51 files) |
| `:app:assembleDebug` | SUCCESSFUL, APK 34,184,000 bytes; `adb install -r` **Success** |
| `:app:lintDebug` | 0 errors, 42 warnings, 3 hints |
| Focused P0 suites | `StreamingPatchGateTest` + `StreamingRenderCacheTest` green |
| SVG-P0 fix | `KsvgDiagramRenderer.parse()` runs sanitise + polish + hash + KSVG parse on `Dispatchers.Default` |
| SVG-DRAW fix | one `KSVGDrawable` per parsed document; scene prewarmed off-main; `draw()` no longer rebuilds the tree |
| Device draw benchmark | before: first **42.15 ms**, later 2.47 ms; after: main first **1.92 ms**, later **1.65 ms**, prewarm **173.87 ms** off-main |
| Device `DiagramRenderTest` | **8/8 passed** (XML `failures="0"`; Gradle exit 1 is the wireless-ADB bug) |
| Device feel after SVG-DRAW | **Owner confirmed smooth** around SVG diagrams (2026-11-28); no hard freeze reported |
| Remaining freeze evidence | Pre-fix: 37 frames over 300 ms, worst 1.4–2.9 s; traversal 1.0–1.25 s, GPU 2–6 ms; recording gaps up to 1.471 s at diagram cards |
| Flake note | `RendererPerformanceTest.split_for_streaming_is_linear_in_input_size` failed once earlier; passed isolated and in the latest full runs; timing gate, not a deterministic regression. |

### Known tooling defect (not our code)

`./gradlew :app:connectedDebugAndroidTest` reports "There were failing tests" on this machine
even when every test passes. Cause: **Google Issue 556780790** — AGP 9.4.x percent-encodes the
device id, and any wireless-ADB serial containing a colon (`192.168.0.103:40193`) misses the
per-device pass/fail lookup; only `test-result-exit-code.txt` contains `1`. The HTML/XML report
says 0 failures, and raw `am instrument` prints `OK`. Fixed in AGP 9.5.0-alpha06 (not adopted).
Workaround: read the XML/report, or use a USB serial.

---

## Test health

| Suite | Command | State |
|---|---|---|
| JVM unit | `./gradlew :app:testDebugUnitTest` | green, 629 tests (12 skipped live-tests) |
| Instrumented | `./gradlew :app:connectedDebugAndroidTest` | compiles; needs a USB device (spurious FAILED, see above) |
| Build | `./gradlew :app:assembleDebug` | green |
| Memory | `python3 scripts/validate-memory.py` | PASS, 39 checks (includes project-context freshness) |

## Blockers

None.
