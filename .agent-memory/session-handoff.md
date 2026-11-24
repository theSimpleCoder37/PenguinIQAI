# Session Handoff — PenguinIQ AI

> **Purpose:** let a fresh agent continue with zero ambiguity. Keep it short; history belongs in
> `changelog.md`. Update this file at the end of every meaningful session.
>
> **Last session:** 2026-11-24 · **Branch:** `test-branch` · **HEAD:** `ec484a8`

---

## Last completed task

Built the persistent project-knowledge system: `AGENTS.md`, `docs/project-context.md`,
`.agent-memory/*`, `scripts/validate-memory.py`, and an optional local git hook. No application
code changed in this task.

Before that (same day): streaming polish P1–P4 + codebase audit cleanup, committed and pushed as
`ec484a8` (author `theSimpleCoder37`).

## Current focus

Waiting on the user's manual QA of build `ec484a8`, then the open product decisions listed in
`current-state.md` (version gate, dev-only files, test-only seams).

## Incomplete work

**None.** The tree compiles, 503 JVM tests pass (12 skipped), and the debug APK is installed on
device `TB336FU`.

## Files most relevant now

| Path | Why |
|---|---|
| `docs/project-context.md` | full technical map (read first) |
| `.agent-memory/current-state.md` | status + `NEXT ACTION` |
| `.agent-memory/known-issues.md` | KI-01 … KI-09 |
| `.agent-memory/decisions.md` | D-001 … D-015 (D-013/D-014 are open) |
| `ui/state/AppViewModel.kt` | the orchestrator (boot/send/stream/generate/stop) |
| `ui/state/PhaseQueue.kt` | phase dwell queue |
| `ui/markdown/StreamRender.kt`, `AiRichText.kt` | streaming + math rendering |
| `net/RealFacade.kt` | pipeline order and phase emission |

## Tests performed

- `./gradlew :app:testDebugUnitTest :app:assembleDebug` → 503 tests, 0 failures, 0 errors,
  12 skipped; BUILD SUCCESSFUL.
- `./gradlew :app:installDebug` + force-stop/start → app running on `TB336FU`.
- `python3 scripts/validate-memory.py` → see the report printed by the documentation task.

## Tests remaining

- `./gradlew :app:connectedDebugAndroidTest` (migration 4→5 and 5→6 runtime tests + golden path) —
  needs the device; not run this session.
- Any manual QA of streaming edge cases the user reports (ask for a recording, verify frame-level).

## Important discoveries this session

- `.brud/` is Brud Code's managed workspace history (21 MB) — **do not modify or delete**.
- `ROADMAP.md` (833 lines) is the UI/feature roadmap; `DATABASE_MIGRATION_GUIDE.md` (257 lines) is
  the migration contract. Both are read-only references.
- `DiagnosticLog` is debug-only; several `TEMP DIAGNOSTIC` log lines remain in `RealFacade.kt` and
  `AppViewModel.kt` by design for field diagnosis (harmless in release).
- Release build currently has `optimization { enable = false }` (KI-02).

## Blockers

None.

## Exact next action

Ask the user which of these they want:

1. **QA feedback** on build `ec484a8` (then fix only what the recording proves), or
2. Start KI-01: enforce or remove the app-version gate.
   - Files: `net/RemoteConfig.kt`, `net/RemoteConfigManager.kt`, `ui/state/AppViewModel.kt` (~133),
     `app/src/test/java/com/penguiniq/ai/Phase3RemoteConfigTest.kt`.
   - Verify: `./gradlew :app:testDebugUnitTest :app:assembleDebug` + device smoke test.

Do not commit or push unless the user asks.
