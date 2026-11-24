# Changelog — PenguinIQ AI

> Meaningful, chronological history. Trivial edits are omitted. Verification is stated only
> where it was actually performed (source: git history + `current-state.md`).
> A commit hash is given where it helps locate the change.

---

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

## 2026-11-23 — Phase 12: persistence, citations, tables, usage (`2f23627`)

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
