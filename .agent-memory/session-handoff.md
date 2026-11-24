# Session Handoff — PenguinIQ AI

> **Purpose:** let a fresh agent continue with zero ambiguity. Keep it short; history belongs in
> `changelog.md`. Update this file at the end of every meaningful session.
>
> **Last session:** 2026-11-24 · **Branch:** `svg-test` · **HEAD:** `fa39df4` (M0 committed;
> M1–M4 in the working tree, uncommitted)

---

## Last completed task

Implemented the **SVG diagram feature** end-to-end on `svg-test`, one phase at a time:

- **M1** `ui/markdown/SvgBlocks.kt` — fence scanner, `extractSvgBlocks`, strict `SvgSanitizer`,
  accessibility label.
- **M2** `ui/markdown/DiagramRenderer.kt` — `DiagramRenderer` interface + `KsvgDiagramRenderer`
  (off-main-thread parse, 1.2 s timeout, LRU 24, silent logger, entities/external refs disabled).
- **M3** `ui/markdown/DiagramBlock.kt` + `AiRichText` block pipeline — paper card, full-screen
  dialog, TalkBack labels, no fade.
- **M4** prompts v2 (contract + per-tool policy + validated example) and raised `maxOutputTokens`.
- **P0/P1** (owner master brief): `docs/svg-diagram-spec.md`, `SvgQuality` quality pass, subject
  answer shapes, subject fixtures, one bounded diagram-only retry when an explicit visual request
  produced no figure (`DiagramRequest` + `RealFacade.diagramOnlyRetry`), scroll-jitter fixes
  (viewBox height reservation + clamped pan) and prompt de-duplication.
- **M6** (after owner feedback "diagrams bahut kam bana raha hai"): contract v3 makes drawing the
  default (up to 3 diagrams, 90 elements, 14000 chars), Exercise requires 1–3 diagram questions
  with parts marked A/B/C, extraction accepts `xml`/`html` fences and bare `<svg>` plus a
  repair pass for over-decorated documents, card height/paper polished, and the full-screen
  viewer gained pinch-zoom/pan/double-tap. Caps: Answer 12288, Buddy 8192, Exercise 12288.

## Current focus

**M5**: user device QA of diagrams in all three tools, then merge `svg-test` → `test-branch`.
Do **not** install or drive the device from the agent side — the owner does device QA.

## Incomplete work

M1–M4 are verified by tests but **not committed**. Nothing is half-written; the tree compiles and
all JVM tests pass.

Known device-side checks still open (owner):

1. Diagram card appears while streaming and settles without layout jump.
2. Diagram is sharp, not stretched; tap opens the full-screen view.
3. Broken/truncated diagram shows "This diagram couldn't be drawn." / "Diagram incomplete".
4. Exercise Maker renders a stimulus diagram under its question.
5. Dark-theme appearance of the fixed white paper card (open decision 4 in `current-state.md`).

## Files most relevant now

| Path | Why |
|---|---|
| `ui/markdown/SvgBlocks.kt` | extraction, sanitiser, a11y label (pure logic, JVM-tested) |
| `ui/markdown/DiagramRenderer.kt` | KSVG parse + draw, cache, timeouts, security flags |
| `ui/markdown/DiagramBlock.kt` | card, sizing, full-screen dialog |
| `ui/markdown/AiRichText.kt` | `buildRenderBlocks` — text vs diagram dispatch |
| `assets/prompts/*_v2.txt` | contract v3: drawing is the default; exercise diagram questions |
| `net/ToolsEngine.kt` | per-tool `GenerationParams` (maxOutputTokens) |
| `net/RemoteConfig.kt`, `net/RemoteConfigManager.kt` | v2 prompt keys, bundled payload |
| `scripts/generate_firebase_config.py` | re-generate the Remote Config JSON for v2 keys |
| `.agent-memory/current-state.md` | status + `NEXT ACTION` |

## Tests performed

- `./gradlew :app:testDebugUnitTest` → **576 tests, 0 failures, 0 errors, 12 skipped** (46 files).
- `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL, debug APK 34.2 MB.
- `./gradlew :app:lintDebug` → 0 errors, 42 warnings, 0 `NewApi`.
- `./gradlew :app:assembleDebugAndroidTest` → BUILD SUCCESSFUL (7 `DiagramRenderTest` cases).
- `python3 scripts/validate-memory.py` → 36/36 PASS.

## Tests remaining

- `./gradlew :app:connectedDebugAndroidTest` on a **USB** serial (wireless ADB triggers
  Google Issue 556780790 → spurious task failure; see `known-issues.md` KI-T1).
- Device QA list above (owner).

## Exact next action

Ask the owner for device QA results on the `svg-test` build. Do not touch the device yourself.

Then, in order:

1. Fix anything the owner reports; re-run `:app:testDebugUnitTest` + `:app:assembleDebug`.
2. Commit M1–M4 with author/committer `theSimpleCoder37 <thesimplecoder37@gmail.com>`.
3. Merge to `test-branch` (no force push), then re-publish Remote Config with v2 prompt keys
   (`python3 scripts/generate_firebase_config.py`).
4. Only then start a new feature.
