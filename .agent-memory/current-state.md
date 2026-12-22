# Current State — PenguinIQ AI

> **Last updated:** 2026-12-22 (v1.1.0 production release published from main; Phase 2 tree released, test-branch intact) · **Branch:** `test-branch` · **Code HEAD:** `4441344` + uncommitted Phase 2 working-tree changes
> **Status:** IN PROGRESS — Phase 2 "Ink & Ice" visual redesign is complete at source/JVM/build level and **uncommitted / unpushed** for owner device review. No Git approval yet.
> **NEW (2026-12-22, v1.1.0 RELEASED):** production release published from `main`: exactly one new consolidated commit `2b97eab` (`release: v1.1.0`, versionCode 2 / versionName 1.1.0) on unchanged `f3fb86b`; tag `v1.1.0`; GitHub Release https://github.com/theSimpleCoder37/PenguinIQAI/releases/tag/v1.1.0 with signed `PenguinIQAI-v1.1.0.apk` (5,920,570 B, cert SHA-256 `6578aa9e…` = RECOVERY.txt). Transfer via D-061 allowlist temp worktree (54 files, no internal paths/secrets); `test-branch` untouched at `4441344` + Phase 2 working tree (now released content, still uncommitted there). Main-worktree JVM 722 green (1 timing flake rerun-passed), lint 0 errors, R8 release green; release APK fresh-installed on TB336FU after owner-approved debug uninstall (device data reset; manual device QA pending). **NEXT ACTION:** Step 1 Remote Config DONE (owner pasted+published schema2 `rc-v4-announce` for `penguiniq_config_v1` on 2026-12-22; v1.0 installs now announce v1.1.0 within the fetch interval). Remaining: (2) after most users updated, publish schema3 `rc-v4` (`~/PenguinIQAI-signing/release-v1.1.0/penguiniq_config_v1_schema3_rc-v4.json`); both `updateLatestVersionCode=2`, `minAppVersionCode=1`, empty `updateUrl` (website fallback). Then manual device QA of v1.1.0.
> **NEW (2026-12-22, About logo frame):** the About identity badge frame changed from `CircleShape` to `RoundedCornerShape(26.dp)` in `AboutScreen.kt` (`AppLogoFrameRadius`), concentric with the `penguin_logo_badge.png` plate corner (~175/1024 ≈ 17%; logo plate ~16.4 dp at 96 dp + ~9.6 dp uniform gap = 26 dp outer). Size (112 dp frame / 96 dp logo), colour, content and semantics unchanged. JVM **722 / 0 failures / 0 errors / 12 skipped** (60 files); `:app:assembleDebug` + `:app:lintDebug` BUILD SUCCESSFUL (lint 0 errors / 52 warnings / 3 hints); debug APK `30,540,583 B`, SHA-256 `df24d329…`. Owner device visual QA **UNVERIFIED**; all Phase 2 changes remain uncommitted/unpushed pending review.
> **NEW (2026-12-21, Phase 2 — OWNER REVIEW GATE):** full app-wide visual redesign on `test-branch`: new "Ink & Ice" palette and explicit surface roles, editorial typography (26/32 Bold headings, 16/27 body, 24/30 Caveat), shape family (8/12/16/20/28 + 24 dialog + 6dp bubble tail + 28dp sheet top), 20dp screen padding / 12dp card gap / 28dp section gap / 52dp buttons. Redesigned every screen (Home welcome/ready, Chat with `AiMessageCard`, Exercise paper card, History individual cards, About, Help, Splash) and all shared components (buttons, top bar, tool cards, filter chips, drawer, sheets, picker rows, usage card, dialogs, toast, dropdown, citation chips/sheet, empty states, coach/first-answer cards, composer, Lottie ring). Added `AiMessageCard` and `PenguinAlertDialog`; fixed stale "source chip" / coach copy. Preserved all navigation, ViewModels, Room v7, DataStore, API/auth/persistence, tags and dynamic placeholders. **JVM 722 / 0 failures / 0 errors / 12 skipped (60 files); `:app:assembleDebug` and `:app:lintDebug` BUILD SUCCESSFUL (0 lint errors / 52 warnings / 3 hints); debug APK 30,540,583 B, SHA-256 `dd9b0182…`.** No screenshots; owner device visual QA pending. No commit, no push, no install.
> **PREVIOUS (2026-12-21):** Gemini waterfall implemented on `test-branch` only (FreeAI branch frozen/untouched, nothing merged or pushed). Generation chain Helium -> Hydrogen -> 3.8 -> 3.6 -> 3.5 Flash-Lite with thinking forced OFF per model (MINIMAL for Helium/3.6/Flash-Lite, budget0 for Hydrogen/3.8, Gemma title `minimal` unchanged), pre-first-token failover only, 15s first-token deadline, persisted key-scoped model health (429-RPD exhausted to PT midnight, 503 10-min cooldown, 404 24h skip), per-model usage counts and IST reset labels. Embeddings (`gemini-embedding-2`) never waterfall. Buddy whole-reply language guard added in `buddyVariables` (same block for every provider). JVM **722 / 0 failures / 0 errors / 12 skipped** (60 files); signed release APK `8f30e726...` installed on TB336FU and launched, history/keys preserved. Counting/label fix (2026-12-21): Settings waterfall mode no longer shows the misleading aggregate row (`11 of 500 · 569 left`); it shows only per-model RPD pools with remaining = sum of positive remainders. Every settled AI reply/exercise now persists its answering model (Room v7 `messages.modelId` / `sessions.exerciseModelId`, non-destructive `MIGRATION_6_7`) and shows it as a tiny inline footer label (incl. diagram-retry model). Signed release APK `56a70bb1...` installed and launched on TB336FU. Premium polish pass (2026-12-21): complete M3 typography scale, shared motion/border/handle/toast tokens, 48dp touch-target fixes (toast Undo, CoachBubble, AttachChip thumb wrapper), hardcoded UI copy moved to resources (Generating, top-bar/drawer/filter/diagram/citation/delete/toast strings), heading semantics on Home/About/Help/sheet/TopBar titles, shared SurfaceShape on dialogs. JVM **722 green**, `lintDebug` and signed release APK `c15fe7f0...` verified; owner visual verification pending (no screenshots taken).
> **Latest work — v1.0 published 2026-12-11:** Help (`Routes.HELP` →
> `ui/screens/HelpScreen.kt`, five FAQs + why-answers-look-different + wrong-answer path + WhatsApp
> community with its pre-flight dialog) and Learn (`Routes.LEARN` → `ui/screens/LearnScreen.kt`,
> six Lottie-poster module cards with sample-state CTAs) are now real routes. The `InfoSheet`
> system is retired (composable, `MockAi.INFO`, `InfoSheetKind`, `UiEvent.OpenInfo` all removed).
> First-answer card (`ui/components/FirstAnswerCard.kt`), local-only feedback dialog
> (`ui/components/FeedbackDialog.kt` → `PrefsStore.saveFeedback`), and exactly three coach marks
> (`ui/components/CoachMark.kt`: filter row, Exercise generate, Buddy language chip) are wired. Four official Font Awesome Free 6.7.2 brand SVGs were
> converted 1:1 into `res/drawable/ic_{whatsapp,instagram,github,linkedin}.xml` (24 dp, original
> geometry untouched) and rendered in a 24 dp glyph / 48 dp target row with merged TalkBack labels.
> Social URLs live in the private `AboutLinks` object — **all four are live** from the owner's
> 2026-12-09 links (WhatsApp group, Instagram, LinkedIn, GitHub). A failed external open shows a
> short toast instead of failing silently. JVM **707/707**, debug build green, lint **0 errors /
> 118 warnings / 3 hints**; debug APK installed on the connected TB336FU and launched. Owner visual
> and TalkBack check is pending.
> **Working tree:** clean — prompt v3 + F-01…F-07 + all 2026-12-08 refinements committed and pushed as `33ea790` on `test-branch`
> **Latest:** all three prompts rewritten as v3 (30,000-token ceilings, byte-identical shared SVG
> contract, four-section HSC exercises) and v2 assets retired; the owner's device QA feedback is
> applied — inline `[Sx]` citation tokens banned (final Sources line only), Answer Maker output
> starts with the restated question + `**Answer:**`, exercise marks once per section heading, and
> the Manrope default `liga` feature (which rendered "(c)" as "©") is disabled in the study
> content renderer. JVM **689/689**, debug + release builds green, lint 0 errors; owner device QA
> of the refinement **UNVERIFIED**.
> **Committed:** five Chat/Exercise/Home Lottie heroes, the UI-13 splash Lottie, shared stage,
> one state-driven hero call site per screen, responsive sizing helpers and 8 Lottie test files;
> UI-14 number-aware chapter picker search (`data/ChapterSearch.kt` + `ChapterSearchTest`). Chat
> subject and both Exercise assets were repaired so every shape/content object has `"ty"` first;
> Exercise no-subject also had its unsupported state-machine JSON removed. UI-12 adds composition
> retention + a 220 ms asset crossfade in `PenguinLottieStage` and observes
> `ANIMATOR_DURATION_SCALE` live.
> **UI-13 (splash):** the AVL mascot splash is replaced by `assets/splash.lottie` (1080×1920,
> 192 frames @ 60 fps, dark scene) with a matching window background, half-width art, cold 1× /
> warm 1.15× playback and a 3.6 s / 2.9 s hold; reduced motion and failure hold a 1.5 s poster.
> **Last verified (2026-12-08):** JVM **707 / 0 failures / 0 errors / 12 skipped** (59 files);
> `:app:assembleDebug` and optimized `:app:assembleRelease` BUILD SUCCESSFUL; release APK
> **5,476,548 bytes**, SHA-256 `3b240a03326aa182e80e5f4433c9b0ba3776cdf2b42011b36f279127ae3171ec`;
> debug APK **30,235,846 bytes**, SHA-256 `b0b3189816c0ba1711a7d30b401ff165efacc1327f90b7d423178891b47cc096` (About polish: icon-only badges, license block removed, name bold+italic + role line)
> (final; includes the option/subpart hard-break renderer fix and was installed on TB336FU).
> `:app:lintDebug` is verified below; the earlier wireless-ADB Gradle exit-1 quirk still applies to
> instrumented runs (`ExerciseLottieRenderTest` XML **1 / 0**, `ChatLottieParseTest` **2 / 0**,
> `ChatLottieRenderTest` **1 / 0**). Owner visual QA of all five Lottie heroes, the new state
> transitions, the provider/retrieval gate errors and the release build remains **UNVERIFIED**.
> No screenshots were taken (owner request).
> **Previous owner QA (2026-11-28):** SVG/scroll work committed at `1978f25` and included in HEAD
> `f904598`; long-chat scrolling was confirmed smooth.
> Status vocabulary: **VERIFIED / IN PROGRESS / PLANNED / UNVERIFIED / BLOCKED**.

---

## Status

| Field | Value |
|---|---|
| Development phase | M0–P1c and SVG performance committed at `1978f25`/`ff6e909`; Phase 18.12 committed at `874c804`; five Lottie heroes, the UI-12 one-call-site transitions, the UI-13 splash and the UI-14 number-aware chapter search are in the UI-14 commit |
| Overall | SVG diagrams render in all three tools; streaming/scroll path hardened; first-run Home keykeeper animation plus Chat/Exercise empty-state heroes; UI-12 keeps the last composition and crossfades asset changes so selecting subject/chapter does not flash or restart the animation; the Exercise heroes are measured inside the scrolling body and horizontally centred with their copy below; Phase 18.12 compact Subject/Chapter chips, Buddy reply-language footer and a 16/12/full shape system are implemented |
| Class support | Class 11 only; Class 12 visible but **disabled** with "Coming soon" (`VERIFIED`) |
| Release readiness | Source-level audit fixed: F-01…F-07; release is R8-optimized, version gate enforced, disabled providers/retrieval fail closed; no CI remains (`VERIFIED` for source/build, runtime QA pending) |
| Working tree | `test-branch`: UI-7…UI-14 committed at `f904598`, prompt v3 + F-01…F-07 committed at `28366a9`; production-polish pass committed at `9c69b7e`; **v1.0 published** — signed release APK on GitHub Releases (`PenguinIQAI-v1.0.apk`), repo public, `main` rebuilt as one clean commit `f3fb86b` (D-060/D-061). JVM **712**, release install + launch verified on TB336FU. Owner release QA pending (API key must be re-entered — debug uninstall reset device data) |
| About screen | Route + `AboutScreen.kt` + four brand VectorDrawables **VERIFIED** by JVM/build/lint; all four social destinations **VERIFIED** (owner-supplied live URLs); APK installed on TB336FU; on-device visual/TalkBack **UNVERIFIED** (owner checking) |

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
| UI-3 | Phase 18.12: two independent compact selector chips, Buddy reply-language footer, adaptive 1000 dp reading width, 16 dp surface + 12 dp control + pill shape roles, quieter segmented selection | **VERIFIED** in JVM/build; **UNVERIFIED** visually; committed `874c804` |
| UI-4 | Initial first-run Home hero: `home.lottie` on the mascot plate, 196–248 dp stage; **styling superseded by UI-6** | **VERIFIED** by JVM 642/642, asset integrity test and build; **UNVERIFIED** on device |
| UI-5 | Initial Chat no-subject empty state: desk scene on a 16 dp plate, 188–260 dp; blank-plate root cause fixed by removing the unsupported state-machine JSON; **styling superseded by UI-6** | **VERIFIED** by JVM 644/644, asset/parse guards and build; owner visual QA **UNVERIFIED** |
| UI-6 | Initial Lottie visual refinement: no plate, glow + layer shadow, Home 220–280 dp, Chat 300–380 dp, composer contrast; **shadow/size parts superseded by UI-7** | **VERIFIED** by JVM 644/644, build, lint and install; owner visual QA **UNVERIFIED** |
| UI-7 | Fix the square "dabba": remove the blur-layer shadow, use a true circular glow; rebalance Answer to 200–360 dp with 24 dp copy gap; responsive 190–320 dp Home; weighted Chat height | **VERIFIED** by JVM 647/647, debug build and install; light-glow legibility superseded by UI-8 |
| UI-8 | Light-theme glow legibility: deeper ice-blue at .45 alpha + broader plateau; regression test over SnowField | **VERIFIED** by JVM 648/648, debug build, lint and install; owner visual QA **UNVERIFIED** |
| UI-9 | Subject-selected Chat Lottie hero: repaired asset, shared responsive shell/glow, JVM archive/key-order guards + on-device parse and pixel render | **VERIFIED** by JVM 649/649, device parse 2/2 and render 1/1, build, lint and install; owner visual QA **UNVERIFIED** |
| UI-10 | Exercise no-subject Lottie hero: repaired `exercise-no-subject.lottie`, measured/centred stage inside the scrolling body, copy below, JVM guards + on-device pixel render | **VERIFIED** by JVM 650/650, Exercise render XML 1/0, build, lint and install; owner visual QA **UNVERIFIED**; first pass had the stage pinned left via the default `BoxWithConstraints` alignment, fixed with `contentAlignment = Alignment.Center` |
| UI-11 | Exercise subject-selected Lottie hero: repaired `exercise-subject-selected.lottie`, shared measured shell with no-subject hero, both chapter-missing and ready states, asset guard + two-asset pixel render | **VERIFIED** by JVM 650/650, Exercise render XML 1/0, build, lint, install and on-device state open; owner visual QA **UNVERIFIED** |
| UI-12 | Animation edge cases + smooth transitions: one state-driven hero call site per screen, retained last composition + 220 ms crossfade on asset change, live reduced-motion observation, stale/composition audit of all five assets | **VERIFIED** by JVM 650/650, Exercise render XML 1/0, build, lint (0 errors / 43 warnings / 3 hints), APK hash and install; owner visual QA of the transitions **UNVERIFIED** |
| UI-13 | Splash replacement: `assets/splash.lottie` full-bleed scene, dark window/backdrop colours in both themes, light bar icons while splash is visible, half-width art with tagline below, cold 1×/warm 1.15× playback, reduced-motion poster, asset guard + device pixel test; old AVL splash removed | **VERIFIED** by JVM 653/653, `SplashLottieRenderTest` XML 1/0, build, lint (0 errors / 48 warnings / 3 hints) and install; owner visual QA **UNVERIFIED** (the first patch was too large/fast and was corrected) |
| P2-prompts | Answer Maker / Learner Buddy / Exercise Maker rewritten as v3: simple exam English, Hinglish memory tricks, absolute-basics teaching, four-section HSC exercises, 30K output ceilings, shared SVG contract with three worked examples | **VERIFIED** by JVM 684/684 + debug/release + lint; owner device QA **UNVERIFIED** |
| UI-14 | Chapter picker search accepts chapter numbers: `data/ChapterSearch.kt` (normalise, number tokens `4` / `#4` / `chapter 4` / `ch-4` / `unit 12` / `4th chapter`, exact-then-prefix ranking, chapter-number-only for numeric queries, whole-word-before-substring for text, root-locale + diacritic folding), wired into `PickerSheet` for all three tools with no UI change; `ChapterSearchTest` 14 cases | **VERIFIED** by JVM 667/667, build and lint (0 errors); APK installed; owner interactive check **UNVERIFIED** (owner reported it working before this record) |

### Verified facts that must not be re-litigated

- **Model output ceiling:** `gemini-3.5-flash-lite` allows **65,536** output tokens (Google model
  page + Vertex docs, checked 2026-11). Caps: Answer **30000**, Buddy **30000**, Exercise **30000**;
  the one-shot diagram retry stays at 8192.
- **KSVG preserves aspect ratio** — `KSVGDrawable` sets `RenderOptions.viewPort(0,0,w,h)` from its
  bounds and `RenderScene.applyViewport` honours `preserveAspectRatio` (default `xMidYMid meet`),
  so a clamped card letterboxes instead of stretching. Re-verified by the new device test
  `diagram_letterboxes_instead_of_stretching` (2:1 document in a square canvas).
- **Prompt assets are v3** (`answer_maker_v3.txt`, `buddy_prompt_v3.txt`, `exercise_prompt_v3.txt`)
  with keys `answer_prompt_v3` / `buddy_prompt_v3` / `exercise_prompt_v3` and bundled
  `configVersion = "bundled-v3"`; v2 assets were retired from `assets/prompts/`.
- **Remote Config consequence:** a published payload carrying only `*_prompt_v2` fails
  `validateWirePayload`, so the app falls back to bundled v3. Re-publish with
  `python3 scripts/generate_firebase_config.py --config-version rc-v3` before shipping.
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

## Phase 18.12 — compact selector redesign (2026-11-29, committed `874c804`)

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
(34,184,000 bytes; SHA-256 `473f77fd…158ed2`). No screenshots/taps/instrumented tests were
performed. The change was committed as `874c804` after the working-tree review.

## Home Lottie hero (2026-11-30, uncommitted)

**Request:** integrate the supplied `home.lottie` into the existing Home screen without changing
unrelated UI, adding arbitrary dimensions, or disrupting playback/performance.

| Area | Decision / change |
|---|---|
| Asset | Copied the supplied **dotLottie ZIP** unchanged to `app/src/main/assets/home.lottie` (13,704 bytes). Lottie 6.6.0 detects the ZIP and parses `a/animation.json` (1024×1024, 24 fps, 0–144 = 6 s); no raw-JSON conversion, no new dependency. |
| Component | New `ui/components/PenguinHomeMascot.kt`: `rememberLottieComposition(LottieCompositionSpec.Asset("home.lottie"))`, `animateLottieCompositionAsState(..., IterateForever)`, `LottieAnimation(ContentScale.Fit)`, on the existing circular `LocalPenguinColors.mascotPlate`. |
| Fallback | Static `penguin_nobg` on the same plate while loading, on load failure, and for `Settings.Global.ANIMATOR_DURATION_SCALE == 0`. The plate is fixed-size, so no layout jump. |
| Size / fit | `WelcomeHome` uses `BoxWithConstraints`; stage = **70% of content width**, clamped **196–248 dp** (`HomeMascotSizeMin/Max` in `Dimens.kt`). The 1024 square is fitted whole, preserving the artist's padding; the key/books are not cropped. |
| Lifecycle / perf | Composition load is cached by Lottie and disposed with the composition; drawing uses the Compose frame clock rather than a separate animator. Home's animation does not recompose the screen per frame because the progress lambda is draw-time only. The hero exists only in `WelcomeHome`; `ReadyHome` is untouched. |
| Accessibility | Whole stage `clearAndSetSemantics { }`; the animation is decorative and the heading/copy carry meaning. |

**Verification:** JVM **642 / 0 failures / 0 errors / 12 skipped** (53 files), including two new
`HomeLottieAssetTest` guards (valid dotLottie archive + expected keykeeper layers);
`:app:assembleDebug` **BUILD SUCCESSFUL**; APK contains `assets/home.lottie` byte-identical to the
source (SHA-256 `aa8a827b…befe75`). `:app:lintDebug` is **0 errors / 43 warnings / 3 hints**;
no warning points at the changed files. The animation was rendered offscreen at frames 0/20/48/72/
96/120/143 for a visual sanity check: transparent background, readable navy/cream/gold art,
key/books inside the circle bounds, blink at frame 20, sparkle/key lift around frame 120. This is
**not** app runtime evidence. No device/emulator is connected (`adb devices -l` empty), so the
Home screen itself, theme switching, reduced-motion and first-run layout remain **UNVERIFIED**.

## Chat no-subject Lottie empty state (2026-12-01, uncommitted)

**Request:** integrate the supplied `chat-answer-no-subject.lottie` into Chat/Answer only when no
subject is selected, making the final pencil gesture point toward the real Subject chip without
arbitrary sizing, overlap or unrelated redesign.

**Owner QA bug:** the first installed version showed a **blank rounded square**: the plate
rendered, but no animation. The fallback was not shown because Lottie had returned a non-null
(but empty) composition.

**Root cause (proved from Lottie 6.6.0 bytecode):** `fromZipStreamSyncInternal` parses **every**
non-manifest `.json` entry in a dotLottie ZIP and assigns each result to the same composition
variable, so the **last** entry wins. The supplied archive contained `a/animation.json` followed
by the LottieFiles state-machine `s/penguin_button.json`. Lottie does not support that state
machine; it parsed the tiny JSON as a 0×0, zero-layer composition, replacing the desk scene.

**Fix:** repacked the asset with `manifest.json` (stateMachines removed) and `a/animation.json`
only. Animation JSON is byte-identical; no feature is lost because Android Lottie never consumed
the state machine and Compose already owns looping. The repacked dotLottie is **9,041 bytes**,
SHA-256 `4b9f286d…0af628`.

**Integration:**
- New shared `ui/components/PenguinLottieStage.kt` owns plate, load, `ContentScale.Fit`,
  `IterateForever`, reduced-motion/static fallback and cleared semantics. Home's
  `PenguinHomeMascot` is now a thin wrapper around it; its existing 196–248 dp behaviour is
  unchanged.
- New `ui/components/PenguinChatEmptyState.kt`: `BoxWithConstraints` stage = 66 % of available
  width clamped to **188–260 dp**, also capped by `height - 104 dp` (min 132 dp), then the
  existing caption/body typography. Uses `SurfaceShape` (16 dp), not a circle, because the desk
  legs reach the square's bottom corners.
- `ChatScreen` shows it only when `messages.isEmpty() && subject == null`; selecting a subject
  swaps to the original static `EmptyState`, and clearing the subject with no messages brings it
  back. Existing subject/chapter pickers, draft, attachments and answer generation are untouched.
- Copy stays “Let's begin!” plus “Pick a subject above…” so the pencil gesture is not the only
  cue. The stage is decorative and clears semantics.

**Files:** `app/src/main/assets/chat-answer-no-subject.lottie` (new, repacked);
`ui/components/PenguinLottieStage.kt` (new); `ui/components/PenguinChatEmptyState.kt` (new);
`ui/components/PenguinHomeMascot.kt` (rewritten as wrapper); `ui/screens/PlaceholderScreens.kt`;
`LottieAssetTest.kt` (new); `ChatLottieParseTest.kt` (new, androidTest).

**Verification:** JVM **644 / 0 failures / 0 errors / 12 skipped** (54 files), including two
`LottieAssetTest` cases that also assert there is exactly one composition JSON. On-device
`ChatLottieParseTest` parsed the real asset to **21 layers** and a **144-frame** timeline; XML
`1 test / 0 failures` (Gradle task exits 1 on this wireless-ADB serial — known AGP bug, see below).
Debug build and lint green; final APK installed on TB336FU. Owner visual QA is the only
remaining acceptance step. Per owner instruction, **no screenshots** were taken for this task.

## UI-6 Lottie visual refinement (2026-12-01, uncommitted)

**Request:** remove all solid Lottie plates, add a theme-aware radial glow and soft drop
shadow, enlarge both characters (Home +10–15 %, Answer +40–50 %), centre the Answer hero
between the filters and composer, and lift the dark-mode composer out of the page background.

| Area | Change |
|---|---|
| No plate | `PenguinLottieStage` no longer uses `Surface`/`mascotPlate`. The Lottie is drawn directly on the page background; the only background is the radial halo. The assets themselves were already transparent (verified layer list; `penguin-nobg` is a layer, no full-frame white rectangle). |
| Glow | `PenguinColors.lottieGlow`: dark `Color(0x26ADD8E6)` = rgba(173,216,230,.15); light `Color(0x4DC8C8DC)` = rgba(200,200,220,.30). A `Brush.radialGradient` fades to the same colour at alpha 0 across 64 % of the stage. |
| Drop shadow | Real alpha silhouette: `rememberGraphicsLayer`, record the Lottie/static child, tint with `lottieShadow`, `BlurEffect(12.dp)`, translate Y 8 dp, draw behind. Dark `Color(0x0DFFFFFF)` = rgba(255,255,255,.05); light `Color(0x26000000)` = rgba(0,0,0,.15). API <31 skips the blur/shadow rather than drawing a hard duplicate. |
| Home size/spacing | `HomeMascotSizeMin/Max` = **220/280 dp**, stage = 80 % of content width. 320 dp content → 220, 360 → 250, tablet → 280 (~10–15 % over the old 196/218/248). Existing 24 dp stage/heading rhythm is unchanged so the larger hero does not crowd the CTA. |
| Chat size/position | `ChatNoSubjectEmptyState` stage = 94 % of column width clamped **300–380 dp**, height = `maxHeight - 96 dp`; group vertically centred by the existing `Column` (`Arrangement.Center`). 320 → 300, 360 → 338, 412/tablet → 380 (~40–50 % over 188–260). |
| Composer | `InputBar` now uses the new `PenguinColors.inputSurface`: `FeatherMid` (#1B2634) in dark, white in light, with the existing grey `outline` border. It is visibly a field in dark mode without changing the other screens' layout. |
| Accessibility/lifecycle | Stage still clears semantics; reduced-motion and load failure use `penguin_nobg` at 72 % on the same glow/shadow; playback loop unchanged. |

**Files:** `ui/components/PenguinLottieStage.kt`, `ui/components/PenguinChatEmptyState.kt`,
`ui/components/PenguinHomeMascot.kt`, `ui/components/ChatWidgets.kt`, `ui/theme/Color.kt`,
`ui/theme/Theme.kt`, `ui/theme/Dimens.kt`, `ui/screens/PlaceholderScreens.kt`.

**Verification:** JVM **644 / 0 failures / 0 errors / 12 skipped** (54 files);
`:app:assembleDebug` BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints** (no
changed-file warning). Final APK **34,184,146 bytes**, SHA-256 `62d36ac1…4a674d22`, installed on
TB336FU at **2026-12-01 18:26 IST** (`adb install -r` → Success; `lastUpdateTime` confirmed). The
old process was force-stopped so the next launch uses UI-6. Owner visual QA (light/dark, Home +
Answer) remains **UNVERIFIED**. Per owner instruction no screenshots were taken.

## UI-7 Circular glow + responsive rebalance (2026-12-01, uncommitted)

**Request:** the owner still saw a square "dabba" behind both Lottie heroes; Answer's penguin was
too large and touched "Let's begin!"; small phones were cramped and tablets showed a cornered /
undersized character.

**Root cause (proven from code):** the stage drew only a rectangular `GraphicsLayer` + `BlurEffect`
drop shadow behind the glow. Its layer bounds and edge-clamped blur produce a visible square,
especially on light theme (`black` at 15 %). The Lottie assets themselves have no full-frame
rectangle (already transparent). Answer's 94 % / 300–380 dp stage plus a fixed 96 dp text reserve
also left the hero touching the copy on short screens.

| Area | Change |
|---|---|
| Glow only | `PenguinLottieStage` now draws one true `drawCircle` with a 3-stop radial gradient, radius = `minDimension / 2`, last stop alpha 0. No `GraphicsLayer`, `BlurEffect`, `ColorFilter` or `drawRect`; no corners or border. |
| Shadow token removed | `lottieShadow` + `LottieShadowDark/Light` deleted from `PenguinColors`, `Theme.kt` and `Color.kt`; glow-only is the settled design. |
| Home sizing | `homeMascotSizeDp()`: 72 % width, cap grows 240 → 320 dp; 320 dp phone → 196, 360 → 225, tablet column → 320. Old 220–280 dp cap removed. |
| Answer sizing | `chatHeroSizeDp()`: 72 % width, cap 280 → 360 dp; 320 → 230, 360 → 259, 412 → 280, tablet → 320/360. |
| Answer layout | Fixed 96 dp text reserve replaced by a `weight(1f, fill = false)` hero + `BoxWithConstraints`; copy is measured first and receives 24 dp top gap. Caption/body capped at 480 dp. |
| Small/short screens | Hero height is `min(width rule, real leftover height)`; Home stays in its vertical scroll; no text/CTA overlap and no clipping. |
| Tests | New `LottieHeroSizingTest` (3 tests) locks 320/360/412/552/640/800/1000 dp and short-height values. |

**Files:** `ui/theme/Dimens.kt`, `ui/theme/Theme.kt`, `ui/theme/Color.kt`,
`ui/components/PenguinLottieStage.kt`, `ui/components/PenguinChatEmptyState.kt`,
`ui/screens/PlaceholderScreens.kt`, new `test/.../LottieHeroSizingTest.kt`, docs/memory.

**Verification:** JVM **647 / 0 failures / 0 errors / 12 skipped** (55 files; focused sizing suite
green); `:app:assembleDebug` BUILD SUCCESSFUL. Final APK **34,184,146 bytes**, SHA-256
`fffb832f…1d4d24b`, installed on TB336FU at **2026-12-01 18:53 IST** (`adb install -r` →
Success; `lastUpdateTime` confirmed); old process force-stopped. `:app:lintDebug` re-run for UI-7:
**0 errors / 43 warnings / 3 hints**. Owner visual QA remains **UNVERIFIED**; no screenshots were
taken per owner instruction.

## UI-8 Light-theme glow legibility (2026-12-01, uncommitted)

**Request:** dark mode showed the glow, but light mode looked like there was no glow at all.

**Root cause (measured, not guessed):** the light token was `rgba(200,200,220,.30)`; composited
over SnowField `#EFF5F9` it becomes `#E3E8F0`, only ~12/255 RGB away from the page. The old
gradient also dropped to 55 % alpha at 58 % radius, so the visible ring outside the character was
~4/255 — below perception. The circle was being drawn, but it was effectively invisible.

| Area | Change |
|---|---|
| Light token | `LottieGlowLight` = `Color(0x739FD6E8)` — deeper ice-blue `rgba(159,214,232,.45)` instead of near-white lavender at .30. Center composite `#CBE7F1`, ~39/255 separation. |
| Curve | Middle stop now **0.60 radius at 65 % alpha** (was 0.58 at 55 %), keeping the exposed ring around 25/255 at 60 % radius. Edge still fades to alpha 0. |
| Dark | Unchanged `rgba(173,216,230,.15)`; the broader plateau only adds a little rim strength. |
| Regression guard | `LottieHeroSizingTest.light_glow_has_visible_separation_from_snowfield` asserts center > 12/255 and the 60 % stop > 8/255 over SnowField. |

**Files:** `ui/theme/Color.kt`, `ui/components/PenguinLottieStage.kt`,
`test/.../LottieHeroSizingTest.kt`, docs/memory.

**Verification:** JVM **648 / 0 failures / 0 errors / 12 skipped** (55 files); `:app:assembleDebug`
BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**. APK **34,184,146 bytes**,
SHA-256 `e437494f…63263c26`; installed on TB336FU at **2026-12-01 19:07 IST** (`adb install -r` →
Success; `lastUpdateTime` confirmed); old process force-stopped. Owner visual QA remains
**UNVERIFIED**; no screenshots taken.

## UI-14 Chapter search by number (2026-12-02)

**Request:** in all three tools, typing a chapter number in the chapter picker (e.g. `1`, `2`, `4`)
returned "No matches" — only title/text search worked. Numbers must find their chapter, relevant
results first, with no UI change and no regression in text search.

**Root cause:** `PickerSheet` filtered chapters with a single
`title.contains(query, ignoreCase = true)` lambda; the row number is only a display value, so no
numeric query could ever match.

**Fix:** new Compose-free `data/ChapterSearch.kt` owns the match contract; `PickerSheet` now calls
`searchChapters(...)` for chapters and `searchSubjects(...)` for subjects. Rules:
- Queries are normalised (NFD diacritic fold, `Locale.ROOT` lower case, whitespace collapsed).
- A numeric query (`4`, `#4`, `04`, `chapter 4`, `ch. 4`, `ch-4`, `ch_4`, `unit 4`, `4th chapter`,
  `4 chapter`) is chapter-number-only: **rank 0** exact number, **rank 1** numbers that start with
  the typed digits (`1` → 1, 10–14), otherwise no match — a typed number never matches inside a
  title (chemistry `4` must not pull in "Elements of Groups 13, 14 and 15").
- Text queries keep the old substring behaviour but now rank: **2** exact title, **3** whole words,
  **4** mid-word substring; a stable sort keeps syllabus order inside a rank.
- Blank query returns the whole syllabus unchanged; `0`, `99`, `-4`, `4.5` return the existing
  "No matches" empty state.

**Files:** `data/ChapterSearch.kt` (new), `ui/components/PenguinSheets.kt` (two filter lambdas +
imports), `test/.../ChapterSearchTest.kt` (new, 14 cases incl. Turkish-locale I and no-mutation).

**Verification:** JVM **667 / 0 failures / 0 errors / 12 skipped** (57 files); `assembleDebug`
BUILD SUCCESSFUL; lint **0 errors / 48 warnings / 3 hints** (none in the changed files). APK
**34,184,464 bytes**, SHA-256 `de8b3977…24bb12`, installed on TB336FU (`Success`).
## UI-13 Splash replacement — new Lottie scene (2026-12-02)

**Request:** remove the current splash animation and use the supplied `new-splash-screen.lottie`
with correct placement, proper implementation and all edge cases handled; then the follow-up
"penguin too big / too fast" fix.

**Asset:** stored as `app/src/main/assets/splash.lottie` (7,549 bytes, SHA-256
`4328386a…20c54f`); valid dotLottie ZIP (`manifest.json` + `a/animation.json`), 1080×1920,
`ip` 0 / `op` 192 at 60 fps, 11 root layers with a 24-layer penguin precomp, background fill
`#0A0C0F` (rasterises to `#090B0F`). 35 layer objects carry `ddd` before `ty` (parser-safe);
all 151 shape/content objects already start with `ty`.

**Implementation:**
- `SplashScreen` no longer uses `AndroidView` + `penguin_animation.xml`; it draws the asset with
  `LottieAnimation` on a `SplashBackdrop` full-screen background (`#090B0F`), which is also the
  window background in both themes (`splash_background`), so the launch frame and letterboxing on
  tablets/landscape are seamless.
- **Size/placement fix (owner feedback):** the scene is mostly empty margin, so fitting the whole
  1080×1920 frame made the penguin ~66 % of the screen width. The art box is now
  `min(0.50 × window width, 0.72 × window height × 9:16)` and the tagline sits directly below it
  (8 dp gap, centred) instead of at the far bottom edge. Penguin ≈ 33 % of window width.
- **Speed fix (owner feedback):** cold start plays at **1×** (3.2 s) and holds 3.6 s; warm starts
  play the same story at **1.15×** and hold 2.9 s (previously the warm splash was a 0.65 s still,
  which read as a flash). Reduced motion and parse failure hold the assembled poster 1.5 s.
- Entry fade starts only after the composition exists; absolute `uptimeMillis` deadline with a
  1.5 s escape hatch; `onSplashDone` fires once; art is decorative (`clearAndSetSemantics`);
  failure falls back to `penguin_nobg` on the same dark backdrop.
- `MainActivity` forces light status/nav icons while `uiState.splashVisible` (the splash is dark
  even in light theme) and restores the theme-resolved bars afterwards.

**Tests:** new JVM `SplashLottieAssetTest` (ZIP shape, 1080×1920, 192-frame timeline, layer
names, `ty`-first, <100 KB) and device `SplashLottieRenderTest` (raster at 540×960, frames
0/48/96/136/191: frame 0 fully opaque with no character, later frames 118k–130k central character
pixels spanning y≈293–731). The temporary `SplashLottieCaptureTest` was deleted.

**Verification:** JVM **653 / 0 failures / 0 errors / 12 skipped** (56 files); `SplashLottieRenderTest`
XML **1 / 0** (OK 1 test); `assembleDebug` SUCCESSFUL; lint **0 errors / 48 warnings / 3 hints**
(the +5 warnings are pre-existing unused `polar_night`/`snow_field` style items, none in the
changed files). APK **34,184,464 bytes**, SHA-256 `092c7f93…adaf844`, installed on TB336FU; launch
clean, no crash/Lottie error. Screenshots of the corrected build (mid-splash + a 0.6/1.6/2.6 s
sequence) show the penguin at ≈33 % of the width centred with the tagline just below and the
sub‑2 s frames still inside the Android splash window, so the Lottie is never cut short. Owner
visual QA of the final motion is **UNVERIFIED**.

## UI-12 Animation transitions + edge cases (2026-12-02, uncommitted)

**Request:** do **not** integrate `exercise-subject-chapter-selected.lottie` (keep the UI-11 library
animation for both Exercise steps); analyse every animation, handle the remaining edge cases and
make state/animation transitions smooth, then install the latest working app.

**Assets audited (all five):** each is a valid dotLottie with exactly `manifest.json` +
`a/animation.json`, 500×500 (Home 1024×1024), 144 frames at 24 fps, and every shape/content object
has `"ty"` first. `chat-answer-no-subject`, `exercise-no-subject` and `home` still carry `ddd`
before `ty` on **layer** objects only (36/40/40) — the Lottie layer parser tolerates that and every
render test proves visible pixels, so no asset was rewritten. No state-machine entry remains in any
archive.

**Edge cases found and fixed:**
1. **Static-flash / frame-zero restart on subject change.** `rememberLottieComposition` returns null
   while a new asset loads, so the stage briefly drew `penguin_nobg` and then restarted the new
   animation. The stage now keeps the last successfully loaded composition while the next one loads
   and crossfades (220 ms) into it; on a first load it fades in from the static penguin. A failure
   still ends on the static penguin (no stale art).
2. **Hero remounts on state change.** Chat used two `if/else` hero branches and Exercise used three
   `when` branches, so every subject/chapter change disposed the stage. Both screens now have one
   call site — `ChatEmptyState(subjectSelected, …)` and `ExerciseEmptyState(subjectSelected, …)` —
   and the screen passes the step-specific caption/text. Choosing a chapter on Exercise now keeps the
   same library animation running; choosing/clearing a subject crossfades inside the same stage.
3. **Reduced motion was sampled once.** `ANIMATOR_DURATION_SCALE` is now observed with a
   `ContentObserver` (unregistered in `onDispose`), so enabling "Remove animations" mid-session
   switches to the static penguin immediately instead of after an app restart.
4. **Glow/stage jump avoided:** only the inner artwork sits inside `Crossfade`; the circular glow and
   the measured stage box keep their identity, so nothing re-lays-out or flickers.
5. **Formatting guard:** `ChatEmptyState`/`ExerciseEmptyState` keep both heroes decorative
   (`clearAndSetSemantics`), same `Fit` framing and the same 72 %/sizing rules, so TalkBack output and
   layout are identical before and after a subject change.

**Verification:** JVM **650 / 0 failures / 0 errors / 12 skipped** (55 files); on-device
`ExerciseLottieRenderTest` XML **1 / 0** (both Exercise assets, unchanged pixel counts); build
SUCCESSFUL; lint **0 errors / 43 warnings / 3 hints** (the new AutoboxingStateCreation hint was fixed
by `mutableFloatStateOf`). APK **34,184,398 bytes**, SHA-256
`336309ebc635415652ec7a8e4dc4ac90dcb5e81b57001d5fa88cd3a6d46e0ec0`; packaged
`exercise-subject-selected.lottie` hash still `76135d69…`. Installed on TB336FU at 2026-12-02
16:26 (`Success`), launched and left at the first-run setup/Home state; no crash or Lottie error
in logcat.

## UI-11 Exercise subject-selected Lottie hero (2026-12-02, uncommitted)

**Request:** integrate the supplied `exercise-subject-selected.lottie` into the Exercise screen's
subject-selected state, without a blank or left-pinned stage.

**Asset audit and repair:** original 12,355 bytes, SHA-256 `e540455e…6d132397`; 500×500, 26 root
layers (including `__thorvg_overscan`) + a 24-layer penguin precomp, 144 frames at 24 fps. Archive
already had only `manifest.json` + `a/animation.json` (no state machine), but **394/394** objects
with `ty` had it last. Recursively moved `ty` first and rebuilt the archive: **11,798 bytes**,
SHA-256 `76135d69…2de45a`; original at `/tmp/exercise-subject-selected.original.lottie`. On-device
raster proof: visible pixels **70,168 / 71,493 / 71,714 / 71,482** at
frames 0/30/60/120; character-region pixels **48,336 / 49,661 / 49,820 / 49,650**.

**Wiring and layout:**
- Extracted the measured Exercise hero body into private `ExerciseHeroEmptyState(asset, caption,
  text, availableHeightDp)`; public `ExerciseNoSubjectEmptyState` and new
  `ExerciseSubjectSelectedEmptyState` delegate to it. Both use the same 72 % stage, 24 dp gap,
  480 dp body cap, 104 dp copy reserve, 120 dp floor and explicit `contentAlignment = Center`.
  **Wiring superseded by UI-12:** both public wrappers were replaced by one
  `ExerciseEmptyState(subjectSelected, …)` call site.
- Exercise now shows the new hero whenever the body is empty, not streaming, no error and
  `subject != null`: chapter missing shows "One more step" + "Choose a chapter above…"; chapter
  selected shows "Ready when you are" + "Generate a practice set for this chapter."
- Precedence is unchanged: live exercise text > streaming > error > no subject > subject selected.
  The Generate button stays below in its own row; the hero only receives the measured body height.

**Tests:** `LottieAssetTest` now covers four Chat/Exercise archives (the new one: 26 layers,
`penguin-nobg`, `library_ladder`, `shelf_books`, `chapter_tab`, `falling_book`);
`ExerciseLottieRenderTest` loops over both Exercise assets with per-asset character crops.
Captions were confirmed centred on-device in both states via UI dump (1600 px wide):
- chapter missing: caption `[693,1702][907,1757]`, body `[352,1773][1248,1811]`
- chapter selected: caption `[651,1702][949,1757]`, body `[352,1773][1248,1811]`

**Verification:** JVM **650 / 0 failures / 0 errors / 12 skipped** (55 files);
`:app:assembleDebug` BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**;
on-device `ExerciseLottieRenderTest` XML **1 / 0** (Gradle exit 1 is the known wireless-ADB bug).
Final APK **34,184,398 bytes**, SHA-256
`7f3334d5…ba90d70`; packaged asset hash matches source. `adb install -r -t` → **Success**; app
launched, Exercise opened, both step states rendered without a crash. Owner visual QA **UNVERIFIED**.

## UI-10 Exercise no-subject Lottie hero (2026-12-01, uncommitted)

**Request:** integrate the supplied `exercise-no-subject.lottie` only into the Exercise screen's
no-subject state, matching the Home/Chat Lottie treatment, and handle every edge case. Follow-up:
the first build pinned the character to the left; centre it and keep the copy below.

**Asset audit and repair:** original 11,298 bytes, SHA-256 `d1bc53a9…6c2148`; 500×500, 18 root
layers + a 22-layer precomp, 144 frames at 24 fps. It also carried the state-machine
`s/penguin_clipboard_toggle.json`. **279/279** objects with `ty` (including **231/231** shape/content
objects) had it last, and Lottie parses every non-manifest JSON in a dotLottie. Rebuilt with only
`manifest.json` + `a/animation.json`, recursively moving `ty` first: **10,125 bytes**, SHA-256
`ebed2032…4b6f4c`; original kept at `/tmp/exercise-no-subject.original.lottie`. Artwork/timing
unchanged. On-device raster proof: visible pixels **61,098 / 60,462 / 60,023 / 64,421** at frames
0/30/60/120; character region **50,556+**.

**Wiring and layout:**
- `ExerciseNoSubjectEmptyState(caption, text, availableHeightDp)` uses `PenguinLottieStage` with the
  same transparent art, circular theme glow, 72 % width rule, 24 dp copy gap, 480 dp body cap and
  centred Caveat/body copy as Chat.
- Exercise has a scrolling `Column`, so Chat's `weight` measurement cannot be reused. The body is
  wrapped in a weighted `BoxWithConstraints`; `exerciseHeroSizeDp()` reserves 104 dp for gap +
  caption + copy and keeps a 120 dp floor. The component takes `heightIn(min = availableHeightDp)`
  and `Arrangement.Center`, so it is centred in spare body height and scrolls when art + copy do
  not fit. Short landscape/split-screen gets a readable 120 dp floor instead of a 16 dp sliver.
- **Centring bug:** the first pass used `BoxWithConstraints(Modifier.fillMaxWidth())` with its
  default `TopStart` alignment, so the stage sat at the left edge even though the text was centred.
  Fixed with `contentAlignment = Alignment.Center`; the stage now shares the screen centre with the
  caption/body (UI dump: caption `[651,1702][949,1757]`, body `[352,1773][1248,1811]` on 1600 px).
- `subject == null` selects the hero only when not streaming, no error and no exercise text;
  chapter-null/ready-to-generate keep the shared static `EmptyState`. The Generate button is never
  covered, and orientation/large-font changes re-measure the body.

**Tests:** The renamed `LottieAssetTest` (formerly `ChatLottieAssetTest`) guards all three hero archives,
dimensions, 18/21/14 layers, 144 frames and `ty`-first shape order; `ExerciseLottieRenderTest`
rasterises frames 0/30/60/120; `LottieHeroSizingTest` locks the exercise size matrix (259.2 at
360×600, 120 floor, 156 at 320×260, 80 narrow width).

**Files:** `ui/components/PenguinExerciseEmptyState.kt` (new), `ui/screens/PlaceholderScreens.kt`,
`ui/theme/Dimens.kt`, `assets/exercise-no-subject.lottie` (new), `test/.../LottieAssetTest.kt`
(new),`test/.../LottieHeroSizingTest.kt`, `androidTest/.../ExerciseLottieRenderTest.kt` (new),
docs/memory.

**Verification:** JVM **650 / 0 failures / 0 errors / 12 skipped** (55 files);
`:app:assembleDebug` BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 43 warnings / 3 hints**;
on-device `ExerciseLottieRenderTest` XML **1 / 0**. Final APK **34,184,313 bytes**, SHA-256
`22b31a57…4897431`, installed on TB336FU (`adb install -r` → Success). Owner visual QA of the
centred Exercise hero remains **UNVERIFIED**; no screenshots taken.

## UI-9 Subject-selected Chat Lottie hero (2026-12-01, uncommitted)

**Request:** use the supplied `chat-answer-subject-selected.lottie` for Answer/Chat once a subject is
selected, with the same treatment as the Home and no-subject heroes.

**Asset audit and blank-render fix:** original 8,754 bytes, SHA-256 `96c0e6ee…1cfe40d2`; valid
dotLottie with one `a/animation.json`, 500×500, 14 layers, 144 frames at 24 fps, no state machine.
But all 246 objects with `"ty"` — including all 208 shape/content objects — had it **after** their
data (e.g. `{"it":[…],"ty":"gr"}`). Lottie 6.6 `ContentModelParser` stops reading at `"ty"` and does not rewind, so every shape group
was empty and the device showed only the Compose glow. Repaired by recursively moving `"ty"` to
the first key of every object that has it (246/246), preserving all art/animation values; the
archive was rebuilt with only `manifest.json` + `a/animation.json`. New **8,336 bytes**, SHA-256
`f6ced3f9…39fa01`. Original backup at `/tmp/chat-answer-subject-selected.original.lottie`.

**Change:**
- `ChatSubjectEmptyState` and `ChatNoSubjectEmptyState` are now thin wrappers over one private
  `ChatHeroEmptyState`; the responsive stage size, 200–360 dp cap, 24 dp caption gap, body width and
  circular theme glow are shared. The new state cannot drift from the old one.
- `PlaceholderScreens` selects the new wrapper when `messages.isEmpty() && subject != null`; the
  no-subject branch is unchanged. The shared static `EmptyState` remains for other screens.
- Animation is decorative (stage semantics cleared); caption/body still carry the message. The
  existing reduced-motion/load-failure fallback still shows the static penguin at the same stage
  size. No new dependency or sizing rule.
- `LottieAssetTest` validates the Chat archives, dimensions, 21/14 layer counts, 144-frame
  timeline, and that every shape content object starts with `ty`. `ChatLottieParseTest` parses both
  through Lottie on-device; `ChatLottieRenderTest` rasterises both at frames 0/30/60/120 and
  asserts >20,000 opaque pixels, plus >5,000 in the subject's character region.

**Files:** `ui/components/PenguinChatEmptyState.kt`, `ui/screens/PlaceholderScreens.kt`, repaired
`assets/chat-answer-subject-selected.lottie`, `test/.../LottieAssetTest.kt`,
`androidTest/.../ChatLottieParseTest.kt`, new `androidTest/.../ChatLottieRenderTest.kt`,
docs/memory.

**Device evidence (no screenshot):** before repair the full subject composition drew **0** visible
pixels at frames 0/30/60/120. After repair the same probe drew **51,315 / 51,299 / 51,499 /
51,755** pixels (bbox ≈38,143–487,446); the character region alone had 29,151+ pixels. Desk, book
and sharpener were also present.

## Production audit fixes F-01…F-07 (2026-12-04, uncommitted)

**Request:** start the FIX phase for the audit findings F-01…F-07, in the recommended order,
with source/JVM evidence and no device UI driving.

**What changed:**
- **F-01 — fail-closed config gates.** `RemoteConfigManager.loadInitial()` only accepts a cached
  payload when it is valid *and* `isAppSupported()`; `refresh()` returns
  `InvalidKeptCurrent(RemoteConfigInvalid)` and keeps the previous state when the fetched
  `minAppVersionCode` is above the installed app. `RealStreamingFacade.providerConfig()` rejects a
  missing **or disabled** provider before building a client, and `gateRetrieval()` rejects
  answer/exercise when `retrievalEnabled` is false, with zero retrieval/network calls.
  `FriendlyErrors` now distinguishes retrieval vs generation copy.
- **F-02 — newest-wins persistence.** New `ui/state/LatestWriteGate.kt` (AtomicLong ticket +
  Mutex) serialises prefs and session writers and drops superseded snapshots. SetDraft
  re-checks the captured text after the 500 ms debounce; persist() cancels the debounce before a
  full write; session delete invalidates older snapshots and queues through `runSerialized()` so
  it cannot be overtaken by an in-flight save. `SessionRepository` writes/removes inside
  `writeMutex` + Room `withTransaction`.
- **F-03 — release optimization.** `app/build.gradle.kts` release now uses
  `optimization { enable = true }`; R8 and resource shrinking run.
- **F-04 — bounded image I/O.** `ImageStore.copyImageToInternal()` is a `suspend` function running
  on `Dispatchers.IO`; non-decodable fallback copies at most 3 MiB via `copyAtMost()` and deletes
  partial files on failure/cancellation. The picker launches the copy from a coroutine scope.
- **F-05 — logging hygiene.** Removed generated-title text (`rawOneLine`/`cleaned`), orphaned
  filename logs and cleanup exception text; title failure logs use failure type/code only.
- **F-06 — lifecycle-aware state.** RootShell and MainActivity collect the ViewModel `uiState`
  with `collectAsStateWithLifecycle()`; `lifecycle-runtime-compose` is explicitly declared.
- **F-07 — touch target.** The 40 dp tool pill keeps its visual size inside a 48 dp clickable
  wrapper (`ToolPillTouchHeight`, button role); a JVM token test pins the minimum.

**Tests added:** min-version cached/fetched rejection, disabled-provider zero network,
retrieval-disabled zero network, stale/overlapping write ordering + serialized delete ordering,
capped fallback copy, and the 48 dp pill token. JVM **677 / 0 failures / 0 errors / 12 skipped**
(58 files).

**Files:** `net/RemoteConfigManager.kt`, `net/RealFacade.kt`, `net/FriendlyErrors.kt`,
`ui/state/AppViewModel.kt`, `ui/state/SessionRepository.kt`, `ui/state/LatestWriteGate.kt`,
`data/ImageStore.kt`, `ui/screens/PlaceholderScreens.kt`, `ui/shell/RootShell.kt`,
`MainActivity.kt`, `ui/components/PenguinTopBar.kt`, `ui/theme/Dimens.kt`,
`app/build.gradle.kts`, `gradle/libs.versions.toml` + 5 test files.

**Verification:** JVM **677 / 0 / 0 / 12** (58 files); `:app:assembleDebug` and
`:app:assembleRelease` BUILD SUCCESSFUL; `:app:lintDebug` **0 errors / 47 warnings / 3 hints**
(the two new `ConfigurationScreenWidthHeight` warnings were removed by using
`LocalWindowInfo.containerSize`). No commit or push. Device UI QA is the owner's.

## Phase 2 visual redesign — awaiting owner approval (uncommitted)

- Working tree holds 28 modified tracked files, 0 untracked files; HEAD `4441344` matches `origin/test-branch`.
- Verification: `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` BUILD SUCCESSFUL; JVM 722/0/0/12 (60 files); lint 0 errors / 52 warnings / 3 hints.
- APK: `app/build/outputs/apk/debug/app-debug.apk` (30,540,583 bytes, SHA-256 `dd9b0182e0fdb485962507861b8e1abf7d5eb2897df6a3cd3653e4fa4e908bec`). Not installed on the owner's device.
- Manual verification is the owner's: install the APK, check all screens in light/dark, chat/dialog/sheet/IME/font-scale behavior. Do not commit or push until the owner sends exactly: `Phase 2 approved. Commit and push to test-branch.`
- Instrumented/Compose UI tests were not run (they install on the connected device, which the owner reserved for manual checking); document this limitation in the final report.

## In progress

**F-01…F-07 are implemented and verified at source/JVM/build level; owner device QA is pending.**
UI-9…UI-14 are committed at `f904598`; TB336FU has the earlier UI-14 APK, not this fix build.
**UI-14 owner check:** the owner typed a chapter number in the picker and reported it working;
the remaining edge cases (`1`, `12`, `chapter 4`, `unit 12`, out-of-range, title search) are
covered by JVM tests but not by an interactive pass.

**M5 complete** — fast-forward merged into `test-branch` and pushed as `1978f25`.

## Open decisions (owner: user)

1. **F-01 enforcement UX** — the gate now blocks activation/streams, but there is no update
   screen. Decide later whether to show a block screen, a banner, or keep the typed error copy.
2. **Release signing** — `assembleRelease` produces `app-release-unsigned.apk`; decide the
   production keystore/signing approach before distribution.
3. **Dev-only code** — `practice/PracticeBasics.kt`, `ui/components/ComponentGallery.kt`,
   `ui/theme/TokenGallery.kt`. Keep as sandboxes or delete?
4. **Test-only production API** — `AiServiceGraph`, `MockAiService`, `LegacyAiServiceBridge`,
   `isTallMath`. Remove (requires test refactor) or keep?
5. **Diagram look on device** — fixed white paper card in dark theme: acceptable or dark variant?
6. **CI** — no workflow or ktlint/detekt yet; decide whether to add it.

---

## NEXT ACTION

**v1.0 release published 2026-12-11.** Fresh owner screenshots verified (pills centred everywhere;
chips-vs-cited-sources mismatch in Answer is an open owner decision, behavior unchanged).
Update dialog now destinations to the official website (`OFFICIAL_WEBSITE_URL` const in
`net/RemoteConfig.kt`, set to `https://penguiniq.pages.dev` for v1.0; payload `updateUrl` overrides;
`AboutLinks.website` derives from the same const) and "Later" snoozes 7 days (D-055).
Settings/welcome sheet gained 3 API-key steps + YouTube tutorial button (D-056).
README simplified and embeds the 6 fresh screenshots. Official logo applied same evening:
adaptive launcher icon + legacy PNGs + About badge (D-057; old template icon deleted, cutout
kept for fallbacks). JVM **712** tests green, lint 0 errors / 41 warnings, debug APK
`578419b6…` (30,787,007 B) built and installed on TB336FU 2026-12-11 (icon at 0.8× per
D-059 after owner found 1.0× still over-zoomed; launcher cache busted via force-stop;
owner verdict pending).
**Signed release APK published:** GitHub Release v1.0 (`PenguinIQAI-v1.0.apk`, 5,875,870 B, SHA-256 `73aa7096…`); installed and launched on TB336FU (debug build uninstalled first — signature change resets app data).
**Waterfall owner next (2026-12-21):** on TB336FU verify one Answer, one Buddy Hinglish turn and one photo question; confirm Settings shows the active Gemini model + IST reset; report any 503-heavy model behaviour before any push/merge decision.

**Owner next:** (1) release-build QA on TB336FU — re-enter the free API key in Settings,
run one question per tool, check diagram rendering; (2) verdict on the 0.8× launcher icon;
(3) decide the S-chips-vs-cited-sources question; (4) optionally move `test-branch` internals
to a private repo (currently public, scrubbed of device serial/LAN IPs, no secrets);
(5) for the next release, set the Remote Config announcement fields and device-test the
dialog per `docs/RELEASE_WORKFLOW.md` §5.


## Blockers

None. TB336FU wireless ADB port rotates every session (last seen `<old-ip>:34455`, also
visible as an mDNS TLS device) — if `adb devices` is empty, run `adb reconnect offline` and wait.
