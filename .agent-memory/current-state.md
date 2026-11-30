# Current State — PenguinIQ AI

> **Last updated:** 2026-11-29 · **Branch:** `test-branch` · **Code HEAD:** `7e3b8e8`
> **Working tree:** **23 files, uncommitted** (15 app source, 2 tests, 1 docs, 5 memory) —
> Phase 18.12 compact selector redesign on top of the approved UI refresh.
> **Last verified:** JVM tests `640 / 0 failures / 0 errors / 12 skipped` (52 test files);
> `:app:assembleDebug` BUILD SUCCESSFUL; latest APK installed on **TB336FU** at 2026-11-29 16:47.
> Lint was not re-run after the shape sweep. The owner controls visual QA, so device visual QA
> and the instrumented run remain **UNVERIFIED**.
> **Previous owner QA (2026-11-28):** SVG/scroll work committed at `1978f25` and included in HEAD
> `ff6e909`; long-chat scrolling was confirmed smooth.
> Status vocabulary: **VERIFIED / IN PROGRESS / PLANNED / UNVERIFIED / BLOCKED**.

---

## Status

| Field | Value |
|---|---|
| Development phase | M0–P1c and SVG performance committed at `1978f25`/`ff6e909`; **UI/UX refresh in working tree** |
| Overall | SVG diagrams render in all three tools; streaming/scroll path hardened; first-run Home + welcome Settings; Phase 18.12 compact Subject/Chapter chips, Buddy reply-language footer and a two-role 16 dp/full shape system are implemented |
| Class support | Class 11 only; Class 12 visible but **disabled** with "Coming soon" (`VERIFIED`) |
| Release readiness | Not ready: release optimization disabled, version gate not enforced, no CI (`VERIFIED`) |
| Working tree | `test-branch` at `7e3b8e8`; **23 uncommitted files** (15 app source, 2 tests, 1 docs, 5 memory); JVM tests and debug build green; latest APK installed on TB336FU (2026-11-29 16:47); owner visual review pending |

---

## Milestones

| Phase | Scope | State |
|---|---|---|
| M0 | Toolchain gate: Kotlin 2.4.20, AGP 9.4.1, KSP 2.3.14, minSdk 26, Compose 1.11.4 | **VERIFIED**, committed `fa39df4` |
| M1–M4 | SVG extraction/sanitiser, KSVG renderer, diagram card + viewer, prompts v2 | **VERIFIED**, committed `87b7b9f`/`17da5ec` |
| M5 | Hardening + merge to `test-branch` + device QA | **VERIFIED** — device QA passed; fast-forward merge pushed (`1978f25`); `svg-test` deleted |
| M6 | Diagram-first prompts, repair pass, polished card + zoom viewer | **VERIFIED**, committed `28e11cd` |
| P0 (SVG) | SVG spec, quality polish, subject fixtures | **VERIFIED**, committed `61b4585` |
| P1a | Explicit-diagram retry, jitter fixes, prompt de-duplication | **VERIFIED**, committed `222ffc8` |
| P1c | `SvgQuality.fitViewBox()` — stop diagrams being clipped at the viewBox edge | **VERIFIED**, committed `9bdfa64` |
| P1d | Long-chat scroll jank: one document per settled message, parsed-state LRU, lazy-list cache window, no settle remounts, measurement caches | **VERIFIED** in JVM/build/lint; owner confirms current long-chat scroll smooth |
| P0-stream | Streaming/scroll P0: allocation-before-gate fix, frame-driven sampler, incremental settled-block cache, tail fallback, bottom-anchored follow | **VERIFIED** in JVM/build/lint; owner confirms current streaming/scroll smooth |
| SVG-P0 | Residual scroll freeze near diagrams: move sanitise/polish/hash off the UI thread | **VERIFIED** in JVM/build/lint/install; superseded by SVG-DRAW on device |
| SVG-DRAW | Remaining freeze: cache the KSVG render scene in one drawable per document, prewarm it off-main, keep vector/fullscreen/aspect | **VERIFIED** by JVM 629/629, device pixel/aspect 8/8, build/lint/install and **owner scroll QA** |
| UI-1 | Approved UI/UX refresh: first-run Home, welcome Settings, readable width, filter/history clarity, contrast, 48 dp targets, accurate copy | **VERIFIED** by JVM 630/630 + builds + lint; **UNVERIFIED** on a device visually |
| UI-2 | Tablet follow-up: 1000 dp adaptive reading column, true-centre top bar, compact footnote-style citation source index | **VERIFIED** by JVM/build/lint + install; superseded visually by UI-3 width |
| UI-3 | Phase 18.12: two independent compact selector chips, Buddy reply-language footer, adaptive 1000 dp reading width, 16 dp surface + 12 dp control + pill shape roles, quieter segmented selection | **IN PROGRESS** — JVM 640/640, debug build + install green; owner visual QA pending |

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

## P1d changes (committed in `1978f25`)

| File | Change |
|---|---|
| `ui/markdown/StreamRender.kt` | `settledRenderBlocks` returns **one** trimmed document (streaming still segments). |
| `ui/markdown/MarkdownParseCache.kt` (new) | Bounded LRU (24) of the library's own `State.Success`; `CachedMarkdownState` exposes it as `MarkdownState`. |
| `ui/markdown/AiRichText.kt` | Settled blocks reuse the cached state; removed unconditional settle remounts; `isRenderableLatex` memoised (256); `LatexTheme` reused per colour scheme. |
| `ui/markdown/RichTable.kt` | Text-width LRU (512) keyed by text/style/density (not `TextMeasurer` identity, which changes on re-entry). |
| `ui/screens/PlaceholderScreens.kt` | `rememberLazyListState(cacheWindow = LazyLayoutCacheWindow(ahead = 800.dp, behind = 800.dp))`. |
| tests | Updated settled-block contract; cache reuse/bound tests; now extended by P0-stream suites. |

## P0-stream changes (committed in `1978f25`)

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

## SVG-P0 residual freeze (2026-11-28, committed `1978f25`)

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

## SVG-DRAW residual freeze fix (2026-11-28, committed `1978f25`)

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

## Docs freshness guard (2026-11-28, committed `1978f25`)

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

## UI/UX refresh (2026-11-28, uncommitted)

**Scope:** the approved design audit, implemented without adding routes, dependencies, prompts,
Room schema changes or destructive migrations. The existing five-route graph is unchanged.

| Area | Change |
|---|---|
| First run | Home shows a welcome card + "Set up PenguinIQ"; opening Settings sets `settingsWelcome`, which hides theme/usage and shows "Welcome to PenguinIQ AI", the class/key fields, privacy wording and "Start studying". |
| Home | Removed the duplicate tool-selector pill; tool cards use a 40 dp icon plate, clear descriptor, arrow and 48 dp+ row; static "Class 11 · HSC Science" context; honest Class 12 "coming soon" line. |
| Settings | Class 12 visible but disabled ("Coming soon"); 48 dp class/dropdown/link/test targets; no auto-focus; live-region `Saving…/Saved/Failed` state; clearer missing-field message; accurate backup/privacy copy. |
| API key | `SetApiKey` updates memory immediately, debounces the Keystore write by 300 ms, and clears immediately on blank; `isSetup` now requires a format-valid key. |
| Chat / Exercise | Visible "Subject" and "Chapter · optional" labels; dynamic composer placeholder plus a blocked-send reason; centered 1000 dp reading column; exercise replace now asks for confirmation and distinguishes Generate/Replace. |
| History / drawer | "Tool history" title, real Back (single pop), visible metadata + 48 dp delete button, empty-state "Go back"; drawer shows class context and 48 dp headings/footer rows. |
| Accessibility / theme | Stronger outline roles for AA UI contrast; 48 dp segmented/dropdown targets; 40 × 48 dp citation links with full TalkBack titles; decorative images cleared from the accessibility tree; reduced-motion splash uses a static mascot. |

**Copy corrections:** no "Class 11/12" or "NCERT" claims; MSBSHSE/HSC wording; quota errors no
longer suggest another account; Help explains local history, Android backup and image upload.

**Files:** theme tokens (`Color.kt`, `Theme.kt`, `Type.kt`, `Dimens.kt`); state
(`AppUiState.kt`, `AppViewModel.kt`, `UiEvent.kt`); shell/screens/overlays
(`RootShell.kt`, `AppNavHost.kt`, `PlaceholderScreens.kt`, `PenguinSheets.kt`,
`PenguinDrawer.kt`, `ToolCard.kt`, `FilterRow.kt`, `PenguinButtons.kt`,
`ChatWidgets.kt`, `CitationChips.kt`, `PenguinEmptyState.kt`); copy (`MockAi.kt`,
`FriendlyErrors.kt`, `ConnectionTest.kt`); tests (`GoldenPathTest.kt`,
`PenguinTokenTest.kt`, `Phase7WiringTest.kt`, `StateFoundationTest.kt`,
`MockDataTest.kt`).

**Verification:** JVM **630/0/0**, `assembleDebug` + `assembleDebugAndroidTest` green,
`lintDebug` 0 errors (42 warnings/3 hints). Device visual QA and instrumented `GoldenPathTest`
are **UNVERIFIED**; the owner controls device testing. No commit/push.

## UI-2 — tablet chat + citation hierarchy (2026-11-29, uncommitted)

| Area | Change |
|---|---|
| Reading column | `ReaderMaxWidthDp` **760 → 1000 dp**. At 1280 dp landscape the column is ~78 % of the window (was 59 %); at 800 dp it follows the window. User bubbles are 82 % of the capped column, not the unbounded window. |
| Top bar | On ≥600 dp the leading slot gets a spacer equal to `(trailingSlots - 1) × 48 dp`, balancing a 48 dp Back against the NewChat/History/Settings cluster. The weighted centre slot (and pill) now sits on the true window centre; compact phones keep the old layout so the pill is not squeezed. |
| Citations | Replaced six 48 dp filled pills (140 dp truncated titles) with a muted `Source/Sources` label and text-only `S1…S6` links. Each link is 40 × 48 dp; no fill, no truncation; full title is in the TalkBack label and `CitationDetailSheet`. On ≥600 dp the index and copy/regenerate share one 48 dp row; on phones the action row sits below. |
| Bubble width | `maxWidthFractionDp()` now derives the actual window width from `LocalWindowInfo.containerSize` instead of the deprecated `Configuration.screenWidthDp` read, clearing a lint warning. |

**Files:** `ui/theme/Dimens.kt`, `ui/components/PenguinTopBar.kt`,
`ui/components/CitationChips.kt`, `ui/components/ChatWidgets.kt`,
`ui/screens/PlaceholderScreens.kt`, `StateFoundationTest.kt`, `docs/project-context.md`,
memory files.

**Verification:** JVM **630 / 0 failures / 0 errors / 12 skipped** (51 files); `assembleDebug` +
`assembleDebugAndroidTest` BUILD SUCCESSFUL; `lintDebug` **0 errors / 42 warnings / 3 hints**
(no warning in changed files). The latest APK was **installed** on TB336FU (2026-11-29 08:51);
owner visual QA is pending and remains **UNVERIFIED**.

## Phase 18.12 — compact selector redesign (2026-11-29, uncommitted)

**Scope:** owner-approved compact selectors. Subject and Chapter remain two independent,
always-visible selectors; the owner explicitly rejected merging them. No route, dependency,
Room schema, migration, prompt or streaming/scroll change.

| Area | Change |
|---|---|
| Selector chips | New pure `SelectorChipModel.kt`; `FilterRow` is one 48 dp row with a 32 dp filled 12 dp control per chip (not a full nav pill). Value-only labels: `Subject`, `All chapters`, `Chapter`. `surfaceVariant` fill + 1 dp outline, no elevation, single-line ellipsis; the whole 48 dp box opens the existing `PickerSheet`. Press feedback is a color change inside the visible chip with `indication = null`, so the 48 dp rectangle never flashes. |
| Chapter state | Disabled until a subject exists; disabled state keeps AA text (onSurfaceVariant on surfaceContainer, 5.48:1 light) instead of alpha-fading the label. Required Exercise chapter omits "All chapters" (existing sheet behavior). |
| Widths | Compact cap 45% (`148 dp` at 328 row, `130 dp` at 288), wide cap 55%; two caps + 8 dp gap fit 320/360 phones. Reading column `ReaderMaxWidthDp` **1000 dp** (restored after the 800 dp version read as a portrait box), 78% at 1280 landscape. |
| Buddy mode | Header `SegmentedPill` removed. A 28 dp visual / 48 dp touch chip sits below the composer: `⇄ Hinglish` / `⇄ English`, direct toggle through the existing persisted `buddyMode`; absent on Answer and Exercise. No sheet. |
| Shape roles | Three roles: `SurfaceShape = 16 dp` for surfaces, `SelectorChipShape = 12 dp` only for compact form chips, `PillShape = full` for nav/action pills. M3 slots map to 16; sheets, composer, drawer, toast, cards, dropdown, buttons and citation panels use the surface role. Segmented selected fill changed to quiet `secondaryContainer` / `onSecondaryContainer`. |
| Accessibility | Chips and mode toggle expose full descriptions and `onClick(label = "Change"/"Switch")`; picker rows expose `selected` + `Role.RadioButton`; decorative check icon no longer repeats "Selected". |

**Projected geometry:** header 39 status + 64 top bar + 64 filter row = **167 dp** (old 263);
footer grows 48 dp; reading viewport height **~498 dp = 62.3%** (old 450 = 56.3%). Width is
**1000/1280 = 78%**, not the 800 dp portrait-looking column. Exact device
measurement remains owner/screenshot-verified.

**Files:** `ui/theme/Dimens.kt`, `ui/theme/Shape.kt`, `ui/components/SelectorChipModel.kt` (new),
`FilterRow.kt`, `ChatWidgets.kt`, `PenguinSheets.kt`, `PenguinButtons.kt`,
`PenguinTopBar.kt`, `PenguinDrawer.kt`, `PenguinDropdownMenu.kt`, `PenguinToast.kt`,
`CitationSheet.kt`, `ToolCard.kt`, `ui/screens/PlaceholderScreens.kt`, `TokenGallery.kt`;
tests `Phase18_12SelectorChipTest.kt` (new), `PenguinTokenTest.kt`, `StateFoundationTest.kt`;
audit `.agent-memory/selector-redesign-audit.md`.

**Verification:** JVM **640 / 0 failures / 0 errors / 12 skipped** (52 files);
`:app:assembleDebug` BUILD SUCCESSFUL; latest APK installed on TB336FU at **2026-11-29 16:47**
(34,184,000 bytes; SHA-256 `473f77fd…158ed2`). No screenshots/taps/instrumented tests were performed.

## In progress

**Owner visual review of Phase 18.12** on the installed APK is the only pending step before the
commit. Docs/memory are synced; the code is uncommitted; HEAD is `7e3b8e8`.

**M5 complete** — fast-forward merged into `test-branch` and pushed as `1978f25`.

## Open decisions (owner: user)

1. **Version gate** — `minAppVersionCode` is validated but never enforced; decide enforce / banner / delete.
2. **Dev-only code** — `practice/PracticeBasics.kt`, `ui/components/ComponentGallery.kt`,
   `ui/theme/TokenGallery.kt`. Keep as sandboxes or delete?
3. **Test-only production API** — `AiServiceGraph`, `MockAiService`, `LegacyAiServiceBridge`,
   `isTallMath`. Remove (requires test refactor) or keep?
4. **Diagram look on device** — fixed white paper card in dark theme: acceptable or dark variant?

---

## NEXT ACTION

**Owner visual QA of Phase 18.12 is the only pending step.** The latest APK is installed. Ask the
owner to check Buddy landscape: two separate filled 12 dp chips (32 dp visible / 48 dp touch) in
one row, no rectangle flash on tap, Chapter disabled until a subject, long chapter ellipsis, no
header mode pill, `⇄ Hinglish/English` footer toggle, 1000 dp adaptive reading column and 16 dp
surface shapes; also check Exercise required Chapter and Answer without
the mode toggle. Do **not** take screenshots or tap through the app unless the owner asks. After
sign-off, fix any findings, update `docs/project-context.md` to **52 files / 640 tests** and the
review stamp, run `python3 scripts/validate-memory.py`, commit the **23-file** diff and only then
push. Do **not** commit before the owner asks.

1. If a *new* freeze appears later: use **low-overhead** evidence — reset `dumpsys gfxinfo`,
   capture `framestats`, or add one-shot timing around Markdown/LaTeX/table/diagram draw. **Do
   not** run `am profile --sampling 1000` again; it caused an ANR on this debug build (KI-T2).
   Remaining known bounded cost: active-tail scan/split is linear within the 6k/12k caps (KI-09).

### P0-stream evidence (earlier reference)

| Check | Result |
|---|---|
| JVM unit tests | **640 / 0 failures / 0 errors / 12 skipped** (52 files) |
| `:app:assembleDebug` | SUCCESSFUL, APK 34,184,000 bytes (2026-11-29); `adb install -r` **Success** 2026-11-29 08:51 |
| `:app:lintDebug` | 0 errors, 43 warnings, 3 hints; only changed-file warning is the existing
`Configuration.screenWidthDp` note in `FilterRow.kt` |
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
| JVM unit | `./gradlew :app:testDebugUnitTest` | green, 640 tests / 52 files (12 skipped live-tests) |
| Instrumented | `./gradlew :app:connectedDebugAndroidTest` | compiles; needs a USB device (spurious FAILED, see above) |
| Build | `./gradlew :app:assembleDebug` | green |
| Memory | `python3 scripts/validate-memory.py` | PASS, 39 checks (includes project-context freshness) |

## Blockers

None.
