# Changelog — PenguinIQ AI

> Meaningful, chronological history. Trivial edits are omitted. Verification is stated only
> where it was actually performed (source: git history + `current-state.md`).
> A commit hash is given where it helps locate the change.

---

## 2026-11-29 — Phase 18.12b adaptive width + selector-chip refinement (uncommitted)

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
`473f77fd…158ed2`). Owner visual QA remains **UNVERIFIED**. No commit/push; HEAD stays `7e3b8e8`.

## 2026-11-29 — Phase 18.12 compact selectors, Buddy mode footer, two shape roles (uncommitted)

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
Lint was not re-run after the shape sweep. Owner visual QA remains **UNVERIFIED**. No commit/push;
HEAD stays `7e3b8e8`.

## 2026-11-29 — Tablet chat width, centred top bar, calm citation footer (uncommitted)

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
08:51; the owner controls visual QA, which remains **UNVERIFIED**. No commit/push; HEAD stays
`ff6e909`.

---

## 2026-11-28 — UI/UX refresh: clearer first run, controls, history and copy (uncommitted)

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
