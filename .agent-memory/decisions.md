# Decisions — PenguinIQ AI

> Architectural and technical decisions with their reasoning. Preserve history: when a decision
> changes, mark the old one **SUPERSEDED** and add the replacement. Never invent rationale —
> every entry below is evidenced by code comments, `DATABASE_MIGRATION_GUIDE.md`, `ROADMAP.md`,
> or the git history.
>
> Status values: **ACCEPTED / SUPERSEDED / PROPOSED / OPEN**.

---

## D-001 — Bring-your-own Gemini API key, stored in the Android Keystore
**Date:** 2026-09-19 (Phase 2) · **Status:** ACCEPTED
**Context:** generation costs money and the app must ship no secret.
**Decision:** the student pastes their own key; it is validated (`isValidApiKeyFormat`), stored
via `androidx.security-crypto` (`KeystoreCredentialStore`), and only a masked memory copy reaches
the UI. A legacy plaintext key is migrated with a non-destructive path (`migrateLegacyKey`).
**Alternatives:** a backend proxy (rejected: server cost + secret custody + no student control).
**Consequences:** no key in the repo; per-user quota limits apply; a missing key is a first-class
typed failure (`MissingApiKey`).

## D-002 — Remote Config as the single source of prompts, providers, flags, quotas
**Date:** 2026-09-19 (Phase 3) · **Status:** ACCEPTED
**Context:** prompt/model changes must not require app releases, but must never silently break.
**Decision:** one versioned JSON parameter (`penguiniq_config_v1`, `WirePayload` schema v2),
validated atomically before activation, layered bundled-exact → LKG disk cache (≤24 h) → fetch.
**Consequences:** offline first-run works from bundled prompts; invalid payloads keep the previous
state; a new prompt requires bumping the key, regenerating SHA-256, and updating the console.

## D-003 — Fixed embedding model, provider details from configuration
**Date:** 2026-09-19 (Phase 1) · **Status:** ACCEPTED
**Context:** vectors are stored server-side; a changing embedding model would silently corrupt
retrieval quality.
**Decision:** `EMBEDDING_MODEL = "gemini-embedding-2"` is a compile-time constant and is not part
of provider config; generation base URL/model id/protocol are config (`WireProvider`).
**Consequences:** switching embeddings is a migration project, not a config change.

## D-004 — Typed `NetworkFailure` instead of strings
**Date:** 2026-09-19 (Phase 1) · **Status:** ACCEPTED
**Decision:** every failure is a sealed subtype carrying `code`, `stage`, `providerId` (never
message bodies); the UI maps to short student-facing copy via `friendlyMessage`, where `null`
means "silent" (cancellation).
**Consequences:** no raw provider text reaches users; new failure modes must add a copy branch.

## D-005 — Chapter is a ranking boost, never a hard filter
**Date:** 2026-09-20 (Phase 5) · **Status:** ACCEPTED
**Context:** the RPC accepts `filter_chapter`, but a wrong chapter pick would return nothing.
**Decision:** `filter_chapter` is always null; the chapter contributes a 0.10 score weight.
**Consequences:** broad recall; the ranker (and concept mix) must do the narrowing.

## D-006 — Deterministic exercise source selection (no embeddings)
**Date:** 2026-09-20 (Phase 5/6) · **Status:** ACCEPTED
**Decision:** `selectChapterUnits` reads chapter units, prioritises types
(concept > example > table > diagram > note), sorts within a section by quality signals then id,
and round-robins sections up to `min(eligible, max(25, floor(sections × 0.90)))`.
**Consequences:** reproducible, quota-free, explainable selection; no semantic matching for exercises.

## D-007 — Room migrations are strictly non-destructive; destructive fallback forbidden
**Date:** ongoing (documented in `DATABASE_MIGRATION_GUIDE.md`) · **Status:** ACCEPTED
**Decision:** every schema change gets a real `Migration`, a registered migration, updated
entity+mapper, a runtime migration test, and a guide update. `fallbackToDestructiveMigration()`
must be rejected in review.
**Consequences:** student history survives upgrades; schema JSONs 1 and 3 are legitimately missing
and must never be fabricated.

## D-008 — Citations are persisted, not recomputed
**Date:** 2026-11-23 (Phase 12 / Batch 4B #17) · **Status:** ACCEPTED
**Decision:** `messages.citationsJson` stores the full citation payload so `[S1]` chips stay
tappable after process death; corrupt JSON decodes to null instead of crashing.
**Consequences:** schema v6; no re-retrieval for old messages.

## D-009 — Error text is persisted on the message
**Date:** 2026-11-23 (Batch 1 / P0-fix #1) · **Status:** ACCEPTED
**Decision:** `messages.error` (schema v5) so a failed reply's message and Retry affordance
survive process death. Pending-and-empty bubbles are pruned on save instead of persisted.
**Consequences:** users no longer see a stuck "waiting" bubble after a kill.

## D-010 — Streaming must be jitter-free: freeze settled text, no animation
**Date:** 2026-09-22 → 2026-11-24 (Phase 11R → polish) · **Status:** SUPERSEDED by D-021
**Original decision:** settled segments parse once with stable ordinal keys; only the active tail
re-parses (≤45 ms sampling); no per-segment opacity/layout animation; scrolling is instant and
never re-targets an in-flight animation; full-opacity appearance on first frame.
**Alternatives considered (at the time):** per-token animated fade (rejected: visible ghosting,
remounts); plain-text tail during streaming (deferred, later implemented as a bounded fallback in
D-021).
**Why superseded:** 45 ms sampling was not vsync-aligned, and recomputing the full document per
sample still did work proportional to total answer length. D-021 keeps the no-animation/full-
opacity rules but moves to a frame-driven, append-only pipeline.

## D-011 — Phase labels are queued with a minimum dwell
**Date:** 2026-11-24 (streaming polish) · **Status:** ACCEPTED
**Context:** `UNDERSTANDING` and `SEARCHING_TEXTBOOK` can be emitted in the same frame, so the
first label was never rasterised; `DRAFTING` was emitted lazily on the first delta and therefore
never readable.
**Decision:** `PhaseQueue` (FIFO, adjacent duplicates collapsed, `MIN_PHASE_DWELL_MS = 650`,
non-blocking pump); `DRAFTING` moved into the real TTFT window in the facade; queue cleared on
first delta and on any terminal.
**Consequences:** every step is visible and TalkBack-announced; phase display is decoupled from
the token path.

## D-012 — Throttling must never drop content
**Date:** 2026-11-24 · **Status:** ACCEPTED
**Decision:** exercise deltas accumulate into a `StringBuilder` regardless of the UI throttle;
patches are snapshots of the full text. The throttle only reduces UI writes.
**Consequences:** no lost characters at high token rates; slightly more memory per stream.

## D-013 — Test-only seams stay in `main` and rely on R8
**Date:** 2026-11-23 · **Status:** OPEN (user decision pending)
**Decision (current behaviour):** `AiServiceGraph`, `MockAiService`, `LegacyAiServiceBridge`/
`asAiService` and `isTallMath` remain in `main` because tests use them; release R8 strips them.
**Open question:** move to a test source set (cleaner) or keep the seam documented?

## D-014 — App-version gate: validated but not enforced
**Date:** 2026-11-23 · **Status:** OPEN
**Current behaviour:** `minAppVersionCode` is validated (`RemoteConfig.kt`) and `isAppSupported`
exists, but nothing calls it in production; `RemoteConfigManager.appVersionCode` is unused.
**Options:** (a) enforce with a blocking update screen, (b) enforce with a persistent banner,
(c) delete the parameter and the helper.
**Consequence until decided:** remote config cannot force an update; one dead constructor property.

## D-015 — Versioned prompt assets are the product behaviour
**Date:** 2026-09-20 · **Status:** ACCEPTED
**Decision:** the three prompts live as immutable assets
(`answer_maker_v1.txt`, `buddy_prompt_v1.txt`, `exercise_prompt_v1.txt`); the bundled payload
embeds their SHA-256 and `validateWirePayload` rejects a payload whose declared hash does not
match its prompt text. `PromptContractTest` ensures the shared contract section stays identical
across the three assets. Prompts mandate `$…$` inline and `$$…$$` display math
(no `\( \)` / `\[ \]`), because the renderer only understands dollar delimiters.
**Consequences:** prompt changes are versioned releases, not code edits; a hash mismatch in a
remote payload is rejected (previous config stays active); `PromptContractTest` guards structural
regressions in the shared contract body.

## D-016 — KSVG is the renderer, behind a one-method seam
**Date:** 2026-11-24 · **Status:** ACCEPTED
**Decision:** diagrams render with `hu.oandras.ksvg:ksvg:1.0.0-beta03` through
`DiagramRenderer` (`parse` + `draw`). The interface exists so a fallback renderer can be swapped
without touching UI, but the user explicitly chose KSVG and rejected alternatives.
**Cost accepted:** Kotlin 2.4.20, minSdk 26, Compose 1.11.4 alignment (see D-017).
**Consequences:** KSVG's Kotlin 2.4 metadata is why the toolchain moved; a future KSVG beta may
require re-aligning again. Verified: KSVG honours `preserveAspectRatio`, so a height-clamped card
letterboxes rather than stretching (read from `SVGImpl` bytecode).

## D-017 — `minSdk 24 → 26` for KSVG
**Date:** 2026-11-24 · **Status:** ACCEPTED
**Decision:** raise `minSdk` to 26 (Android 8.0) because KSVG requires it. Android 7.x users are
dropped (~1 % of the install base, user pre-approved the trade-off).

## D-018 — SVG sanitiser is defence-in-depth, not the only defence
**Date:** 2026-11-24 · **Status:** ACCEPTED
**Decision:** every document passes `SvgSanitizer` **twice** (extraction and again inside
`KsvgDiagramRenderer.parse`) and the parser is configured with
`isInternalEntitiesEnabled = false`, `externalFileResolver = null`, and a logger that discards
output. Allowlist only, no CSS, no `data:`, no external href, size/element/depth caps.
**Reason:** model output is untrusted input; a malformed or hostile document must degrade to a
friendly card, never to a crash, a network fetch, or logcat leakage of student content.

## D-019 — Prompt contract owns the diagram format
**Date:** 2026-11-24 · **Status:** ACCEPTED
**Decision:** the exact SVG format lives in the shared OUTPUT CONTRACT block (identical in all
three assets), and each tool's own section states *when* to draw. The contract includes one
worked example, and `PromptDiagramTest` runs that example through the real sanitizer and parser,
so the prompts can never teach a format the app cannot draw.
**Consequences:** editing the format means editing all three assets identically (the contract test
fails otherwise) and bumping the prompt keys.

## D-020 — Settled messages are one parsed document, cached outside composition
**Date:** 2026-11-27 · **Status:** ACCEPTED
**Context:** long-chat scrolling re-parsed a finished answer at every blank-line paragraph whenever
LazyColumn re-created the item. Parsing and LaTeX measurement ran on the main thread, producing
jitter and occasional frame freezes; `dumpsys gfxinfo` showed a UI-thread bottleneck (36 slow UI
frames vs 11 slow draw frames).
**Decision:** `settledRenderBlocks` returns one trimmed markdown document; a bounded LRU
(`MarkdownParseCache`, 24 entries) keeps the library's `State.Success` so a disposed item reuses the
parse instead of rebuilding it. `ChatScreen` additionally uses a `LazyLayoutCacheWindow` of 800 dp
on each side. Streaming still segments the frozen prefix and active tail.
**Alternatives rejected:** splitting only at top-level blocks (still one tree per paragraph);
plain-text streaming tail (D-010) — it would remove rich rendering during live output; unbounded
per-message caches (memory growth with conversation length).
**Consequences:** a settled message renders immediately on re-entry and keeps one stable height;
memory is bounded (~24 parsed documents, plus 512 table-width and 256 renderability entries).
`MarkdownState.links` is empty for cached states, but reference links render through the retained
`State.Success` handler; `Markdown` only reads `state.state`.

## D-021 — P0-stream: gate before allocation, append-only render cache, bounded fallback
**Date:** 2026-11-27 · **Status:** ACCEPTED
**Context:** the live path was `O(N²)`: each delta built a full visible String before the throttle
could reject it, and each render tick ran SVG extraction, math normalisation, emphasis repair and
blank-line splitting over the whole answer. Index-based keys remounted blocks when a diagram or
the moving live tail changed the block list.
**Decision:**
1. `StreamingPatchGate` checks a 16 ms latest-wins interval **before** `buildStreamingPatch()`;
   `streamReply` accumulates in a `StringBuilder`, converts once at the terminal event, and the
   exercise stream uses the same gate pattern.
2. `StreamingRenderCache` freezes settled `RenderBlock` objects and rebuilds only the active
   suffix. Caret-only changes leave settled blocks untouched; a non-append replacement or `\r`
   reseeds.
3. `AiRichText` samples the latest snapshot on every `withFrameNanos`, instead of a fixed 45 ms
   `delay`; stable content-based keys keep diagram identity and avoid live-tail remounts.
4. `activeTailRenderMode` detects an open fence, odd `$$`, or open table. Above 6,000 chars of
   heavy active content (or 12,000 chars of any active tail), the tail falls back to plain or
   monospace text; open SVG stays in the diagram pipeline. No content is dropped and raw SVG XML
   is never shown.
5. Scroll follow anchors the **bottom** of the last item (`viewportEnd - (offset + size)`), uses
   `!canScrollForward` to distinguish the real end from a tall last item, and only cancels follow
   on a real user drag. New messages force follow once.
**Alternatives rejected:** keeping the 33 ms timer (not frame-aligned); rebuilding the full
document but on a background thread (would race the visible stream and still copy everything);
removing rich rendering from the live tail entirely (loses diagrams/math while they stream).
**Consequences:** per-frame work is proportional to newly arrived characters and the bounded active
tail, not total answer length. Settled blocks are immutable, so reordering/inserting a diagram
above them does not remount their composables. The active tail still scans/splits linearly within
the caps (KI-09); device frame timing is still owner QA.

## D-022 — SVG preparation is entirely off the UI thread
**Date:** 2026-11-28 · **Status:** ACCEPTED
**Context:** `dumpsys gfxinfo` showed 1.4–2.9 s scroll frames whose 1.0–1.25 s was the traversal
(measure/layout) phase; GPU and draw-record were small. `KsvgDiagramRenderer.parse()` had a
`withContext(Dispatchers.Default)` around `SVG.getFromString` only, while sanitising, quality
polishing, SHA-256 keying and cache lookup still ran on the caller (main) thread. A diagram
entering the viewport could therefore block a frame.
**Decision:** run the whole diagram-preparation pipeline inside `withContext(Dispatchers.Default)`.
Only the completed `ParsedDiagram` (or null) crosses back to the UI. Sanitiser rules, cache size,
parse timeout, visual output, fallbacks and the `DiagramRenderer` seam are unchanged.
**Alternatives rejected:** leaving preprocessing on main (the measured bottleneck); rendering SVG
to a bitmap (would change vector quality/fullscreen zoom and is not justified by the frame phase);
using a 1 ms ART sampling trace to locate it (caused an ANR; diagnostic overhead).
**Consequences:** the UI thread waits only for the dispatcher hand-off and the final result; every
diagram entry, including a cache hit, now costs one background dispatch. If a freeze remains, the
next suspect is the KSVG `renderToCanvas` draw path, which must be measured with low-overhead
`framestats`/one-shot timing rather than a sampling profiler.

## D-023 — One cached `KSVGDrawable` per diagram, prewarmed off-main
**Date:** 2026-11-28 · **Status:** ACCEPTED
**Context:** SVG-P0 moved XML/sanitise work off the UI thread, but scrolling near diagrams still
froze. `KsvgDiagramRenderer.draw()` was calling `parsed.svg.renderToCanvas(canvas)`. In KSVG
1.0.0-beta03, `SVGImpl.renderToCanvas()` owns no scene: it calls `RenderScene.build(...)` on every
invocation. Every scroll frame therefore rebuilt the complete SVG render tree. A dense fixture
measured `first=42.15 ms` and `later=2.47 ms` with the old path.
**Decision:** keep one `KSVGDrawable` in `ParsedDiagram` and draw through it. The drawable caches
the `RenderScene`; changing bounds (card ↔ fullscreen) only applies a new viewport. During parse
on `Dispatchers.Default`, force the one-time scene build by drawing into a discarded 512 px
software `Picture`; the 1.2 s timeout covers XML parsing only, and prewarm failure is ignored so a
valid document still renders. Main-thread first draw after prewarm measured **1.92 ms**, later
**1.65 ms**; parse incl. prewarm **173.87 ms** off-main.
**Alternatives rejected:** prewarming on the main thread (still blocks a frame); rasterising to a
bitmap (blurry zoom, loses vector fullscreen); leaving the drawable lazy (42 ms+ first draw and
per-frame rebuilds); caching by canvas size (scene cache already keys content, not viewport).
**Consequences:** a diagram can show its skeleton ~150 ms longer while the scene warms on
background CPU; scroll frames stay free of render-tree work. Vector crispness, fullscreen zoom,
aspect letterboxing, cache size, sanitizer and fallbacks are unchanged. `KSVGDrawable` is
single-thread-affine: construction/prewarm happen on the Default coroutine, all later draws
sequentially on main, never concurrently.
**Outcome (2026-11-28):** owner confirmed long-chat scrolling is smooth around SVG diagrams on the
installed debug build; no further renderer work is open from this report.
