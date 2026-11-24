# Current State — PenguinIQ AI

> **Last updated:** 2026-11-24 · **Branch:** `test-branch` · **HEAD:** `ec484a8`
> **Last verified:** unit tests `503 tests / 0 failures / 12 skipped`; `:app:assembleDebug` BUILD
> SUCCESSFUL; debug APK installed and launched on device `TB336FU` (Android 16).
> Status vocabulary: **VERIFIED / IN PROGRESS / PLANNED / UNVERIFIED / BLOCKED**.

---

## Status

| Field | Value |
|---|---|
| Development phase | Post-Phase-12 hardening (feature-complete for Class 11; polish + debt phase) |
| Overall | **Working end-to-end on device**; three tools, RAG, citations, history, config all live |
| Class support | Class 11 only (Class 12 intentionally gated — `VERIFIED`) |
| Release readiness | Not ready: release optimization disabled, version gate not enforced, no CI (`VERIFIED`) |
| Working tree | Clean at `ec484a8`; memory-system files added by the documentation task |

---

## Completed (VERIFIED)

- **Phases 1–12** of the backend migration: network contracts, Keystore credentials, Remote
  Config, transport, Supabase retrieval, tool engines, real wiring, multi-question, image
  vision, Buddy continuity, rich markdown+LaTeX rendering, Room v5/v6 + citations + usage.
- **Streaming polish (P1–P4):** exercise deltas never dropped, fence-aware settled splitting,
  math-annotator cursor alignment, TalkBack phase announcement.
- **Streaming UX:** `PhaseQueue` (650 ms dwell, non-blocking pump), phase emitted in real TTFT
  window, no per-segment fade, stable segment keys, instant scroll + bottom-follow,
  ordered-list numbering preserved across splits.
- **Codebase audit cleanup:** 44 unused imports + 4 duplicates, 7 colors, 7 theme tokens,
  8 zero-reference declarations removed; 14 outdated comments corrected.
- **Verification:** 503 JVM tests green, debug build green, device smoke test passed.

## In progress

- **Nothing code-related is half-done.** The tree compiles and tests pass.

## Open decisions (owner: user)

1. **Version gate** — `minAppVersionCode` is validated but never enforced; the
   `RemoteConfigManager.appVersionCode` constructor property is therefore unused. Decide:
   enforce the gate (block unsupported builds) **or** remove the parameter.
2. **Dev-only code** — `practice/PracticeBasics.kt`, `ui/components/ComponentGallery.kt`,
   `ui/theme/TokenGallery.kt` are reachable only via previews. Keep as sandboxes or delete?
3. **Test-only production API** — `AiServiceGraph`, `MockAiService`, `LegacyAiServiceBridge`
   (`asAiService`), `isTallMath` exist only for tests (R8 strips them in release). Remove
   (requires test refactor) or keep?

---

## NEXT ACTION

**Await the user's manual QA of build `ec484a8`** (long answers, fenced code blocks, math
blocks, and Exercise **Stop** mid-stream). If a defect appears, ask for the recording and verify
frame-by-frame before changing code.

If the user prefers code work instead, the recommended next task is decision (1):

- **Task:** enforce or remove the app-version gate.
- **Why next:** it is the only half-wired product safety feature; it also removes the last
  verified-unused declaration.
- **Files:** `app/src/main/java/com/penguiniq/ai/net/RemoteConfig.kt` (`isAppSupported`),
  `net/RemoteConfigManager.kt` (constructor + `RemoteConfigState`),
  `ui/state/AppViewModel.kt` (~line 133 construction + boot path),
  `app/src/test/java/com/penguiniq/ai/Phase3RemoteConfigTest.kt`.
- **Dependencies:** none; no schema change.
- **Verification:** `./gradlew :app:testDebugUnitTest :app:assembleDebug`, then a device check
  that a normal build still reaches Home, and that a payload with a high `minAppVersionCode`
  produces the intended user-facing state (a blocking screen or a toast — the user must choose).

---

## Test health

| Suite | Command | State |
|---|---|---|
| JVM unit | `./gradlew :app:testDebugUnitTest` | green, 503 tests (12 skipped live-tests) |
| Instrumented | `./gradlew :app:connectedDebugAndroidTest` | not run this session (needs device) |
| Build | `./gradlew :app:assembleDebug` | green |

## Blockers

None.
