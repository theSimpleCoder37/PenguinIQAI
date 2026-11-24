# Current State — PenguinIQ AI

> **Last updated:** 2026-11-24 · **Branch:** `test-branch` · **HEAD:** `ec484a8`
> **Last verified:** unit tests `503 tests / 0 failures / 12 skipped`; `:app:assembleDebug` BUILD
> SUCCESSFUL; debug APK installed and launched on device `TB336FU` (Android 16).
> Status vocabulary: **VERIFIED / IN PROGRESS / PLANNED / UNVERIFIED / BLOCKED**.

---

## Status

| Field | Value |
|---|---|
| Development phase | **M0 (toolchain) COMPLETE** on `svg-test`; M1–M5 = SVG diagram feature |
| Overall | main flow working; SVG diagrams not implemented yet |
| Class support | Class 11 only (Class 12 intentionally gated — `VERIFIED`) |
| Release readiness | Not ready: release optimization disabled, version gate not enforced, no CI (`VERIFIED`) |
| Working tree | `svg-test` branch; M0 committed; M1 (pure logic) next |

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

**SVG diagram feature** on branch `svg-test` (target: merge to `test-branch` after M5).
M0 done; M1 next.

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

**M1 — pure SVG logic (no UI):** create `ui/markdown/SvgBlocks.kt` with `RenderBlock`,
`extractSvgBlocks(text, streaming)`, and `SvgSanitizer`, plus JVM tests in
`app/src/test/java/com/penguiniq/ai/SvgBlocksTest.kt`.

- Why next: it is the foundation for M2/M3 and is fully JVM-testable with zero UI risk.
- Gate: new tests green + existing 503 still green + `assembleDebug` green.
- Reference: `docs/project-context.md` §5.8 (streaming renderer), plan §4.2/4.3/4.4.

### M0 evidence (toolchain)

| Check | Result |
|---|---|
| Kotlin at build time | `kotlin-gradle-plugin 2.2.10 -> 2.4.20` (`buildEnvironment`) |
| AGP / KSP | 9.4.1 / 2.3.14 (KSP 2.3.x supports KGP 2.3.20–2.4.x per Kotlin docs) |
| minSdk | 24 → **26** (KSVG requirement) |
| Compose alignment | BOM 2025.06.01 → **2026.06.01** (ui 1.11.4, material3 1.4.0) |
| AndroidX alignment | activity-compose 1.13.0, core-ktx 1.19.1, lifecycle 2.11.0, coroutines 1.11.0 |
| Build | `:app:assembleDebug` SUCCESS |
| Tests | **503 / 0 failures / 12 skipped** |
| Lint | 0 errors, 0 `NewApi`, 44 warnings |
| 16 KB pages | `.so` LOAD `p_align = 0x4000` (verified with readelf) |
| Device | installed + launched on TB336FU (PID seen), no FATAL/NoSuchMethod in logcat |
| Debug APK | 27.6 MB (KSVG native ~1.5 MB across 4 ABIs + Guava) |

---

## Test health

| Suite | Command | State |
|---|---|---|
| JVM unit | `./gradlew :app:testDebugUnitTest` | green, 503 tests (12 skipped live-tests) |
| Instrumented | `./gradlew :app:connectedDebugAndroidTest` | not run this session (needs device) |
| Build | `./gradlew :app:assembleDebug` | green |

## Blockers

None.
