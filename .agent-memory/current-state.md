# Current State — PenguinIQ AI

> **Last updated:** 2026-11-24 · **Branch:** `svg-test` · **HEAD:** `fa39df4` (M0 only; M1–M4 uncommitted)
> **Last verified:** unit tests `568 tests / 0 failures / 12 skipped` (46 test files);
> `:app:assembleDebug` BUILD SUCCESSFUL (APK 34.2 MB); `:app:lintDebug` 0 errors / 42 warnings;
> `:app:assembleDebugAndroidTest` BUILD SUCCESSFUL (7 diagram UI tests, **not executed** on device).
> Status vocabulary: **VERIFIED / IN PROGRESS / PLANNED / UNVERIFIED / BLOCKED**.

---

## Status

| Field | Value |
|---|---|
| Development phase | **M0–M4 COMPLETE**, M5 (hardening + merge) in progress — all on `svg-test` |
| Overall | SVG diagrams render in all three tools; prompts v2 live |
| Class support | Class 11 only (Class 12 intentionally gated — `VERIFIED`) |
| Release readiness | Not ready: release optimization disabled, version gate not enforced, no CI (`VERIFIED`) |
| Working tree | `svg-test`, M1–M4 changes uncommitted (device QA pending, owner: user) |

---

## SVG feature milestones

| Phase | Scope | State |
|---|---|---|
| M0 | Toolchain gate: Kotlin 2.4.20, AGP 9.4.1, KSP 2.3.14, minSdk 26, Compose 1.11.4 | **VERIFIED**, committed `fa39df4` |
| M1 | `SvgBlocks.kt` — fence scanner, `extractSvgBlocks`, `SvgSanitizer`, a11y label | **VERIFIED** (JVM tests) |
| M2 | `DiagramRenderer.kt` — KSVG parse off-main-thread, LRU cache, timeout, silent logger | **VERIFIED** (JVM tests) |
| M3 | `DiagramBlock.kt` + `AiRichText` block pipeline, card, full-screen dialog, a11y | **VERIFIED** (JVM tests + compiled UI tests) |
| M4 | Prompts v2 (contract + per-tool sections + validated example), `maxOutputTokens` | **VERIFIED** (contract + example tests) |
| M5 | Hardening, memory, merge to `test-branch`, device QA | **IN PROGRESS** |
| M6 | Diagram-first prompts (3 diagrams, 90 elements, exercise diagram questions), permissive extraction + repair pass, polished card + zoom viewer | **VERIFIED** (JVM tests; UI compiled, device QA pending) |
| P0 | `docs/svg-diagram-spec.md`, `SvgQuality.polish()` quality pass, subject answer shapes, 4 subject diagram fixtures | **VERIFIED** (589 tests) |
| P1a | Explicit diagram request + no figure → one bounded diagram-only retry (Answer/Buddy) | **VERIFIED** (JVM gate + facade; device QA pending) |
| P1b | Scroll-jitter fixes (viewBox height reservation, clamped pan), quality-bug fix, prompt de-duplication | **VERIFIED** (600 tests, lint clean) |
| P1c | Diagram clipping fix: `SvgQuality.fitViewBox()` expands the viewBox to the figure's own geometry (KSVG clips to the viewport) | **VERIFIED** (607 tests) |

### Verified facts that must not be re-litigated

- **Model output ceiling:** `gemini-3.5-flash-lite` allows **65,536** output tokens (Google model
  page + Vertex docs, checked 2026-11). Caps chosen: Answer 12288, Buddy 8192, Exercise 12288
  (three diagrams at ~2,500 tokens each plus a full exam answer).
- **KSVG preserves aspect ratio** — `renderToCanvas` builds `RenderOptions.viewPort(0,0,w,h)` and
  `RenderScene.applyViewport` honours the document `preserveAspectRatio` (default `xMidYMid meet`),
  so a clamped card letterboxes instead of stretching. Confirmed by reading `SVGImpl` bytecode.
- **Prompt assets are now v2** (`answer_maker_v2.txt`, `buddy_prompt_v2.txt`,
  `exercise_prompt_v2.txt`) with keys `answer_prompt_v2` / `buddy_prompt_v2` / `exercise_prompt_v2`
  and bundled `configVersion = "bundled-v2"`.
- **Operational consequence:** a published Remote Config payload that still carries `*_prompt_v1`
  keys now fails `validateWirePayload` (missing required prompt), so the app falls back to the
  bundled v2 prompts. Re-publish with `python3 scripts/generate_firebase_config.py` before shipping.

## In progress

**M5** — remaining work is (a) user device QA of diagrams in all three tools, (b) merge
`svg-test` → `test-branch` after QA, (c) decide the three open product questions below.

## Open decisions (owner: user)

1. **Version gate** — `minAppVersionCode` is validated but never enforced; the
   `RemoteConfigManager.appVersionCode` constructor property is therefore unused. Decide:
   enforce the gate (block unsupported builds) **or** remove the parameter.
2. **Dev-only code** — `practice/PracticeBasics.kt`, `ui/components/ComponentGallery.kt`,
   `ui/theme/TokenGallery.kt` are reachable only via previews. Keep as sandboxes or delete?
3. **Test-only production API** — `AiServiceGraph`, `MockAiService`, `LegacyAiServiceBridge`
   (`asAiService`), `isTallMath` exist only for tests (R8 strips them in release). Remove
   (requires test refactor) or keep?
4. **Diagram look on device** — is the fixed white "paper" card acceptable in dark theme, or
   should dark mode get a dark paper + light ink variant? (needs user QA input)

---

## NEXT ACTION

**User device QA, then merge.** Do not run device tests from the agent side (owner rule).

1. User installs the `svg-test` debug build and asks one diagram-worthy question in each tool
   (Answer Maker, Learner Buddy, Exercise Maker); check: card appears while streaming, diagram
   is sharp, no stretch, tap opens full screen, broken diagrams show the friendly card.
2. If QA passes: merge `svg-test` → `test-branch` (no force push), then update memory.
3. Re-publish Remote Config with v2 prompt keys.

### M5 evidence (this session)

| Check | Result |
|---|---|
| JVM unit tests | **607 / 0 failures / 0 errors / 12 skipped** (49 files) |
| `:app:assembleDebug` | SUCCESSFUL, debug APK 34.2 MB |
| `:app:lintDebug` | 0 errors, 42 warnings, 0 `NewApi` |
| `:app:assembleDebugAndroidTest` | SUCCESSFUL (7 `DiagramRenderTest` cases compile) |
| Instrumented run | **NOT run** (owner rule: user owns device QA) |
| Prompt contract | 11 checks green; example SVG validates through sanitizer + KSVG |
| Memory validator | see `scripts/validate-memory.py` run below |

### Known tooling defect (not our code)

`./gradlew :app:connectedDebugAndroidTest` reports "There were failing tests" on this machine
even when every test passes. Cause: **Google Issue 556780790** — AGP 9.4.x percent-encodes the
device id, and any wireless-ADB serial containing a colon (`192.168.0.101:38467`) misses the
per-device pass/fail lookup; only `test-result-exit-code.txt` contains `1`. The HTML report and
the XML say 0 failures, and raw `am instrument` prints `OK (6 tests)`. Fixed in AGP 9.5.0-alpha06
(not adopted: alpha). Workaround for verification: read the XML/report, or use a USB serial.

---

## Test health

| Suite | Command | State |
|---|---|---|
| JVM unit | `./gradlew :app:testDebugUnitTest` | green, 568 tests (12 skipped live-tests) |
| Instrumented | `./gradlew :app:connectedDebugAndroidTest` | compiles; run needs device (spurious FAILED, see above) |
| Build | `./gradlew :app:assembleDebug` | green |
| Memory | `python3 scripts/validate-memory.py` | PASS |

## Blockers

None.
