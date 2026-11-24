# Known Issues — PenguinIQ AI

> Only issues that were verified in code or on device are listed as **CONFIRMED**.
> Unverified reports/suspicions are kept separate. Do not leave resolved items here — move them
> to `changelog.md`.

Severity: **HIGH** (data loss / broken core flow) · **MEDIUM** (degraded feature) · **LOW** (polish/debt).

---

## CONFIRMED — Open

### KI-01 · App-version gate is half-wired — MEDIUM
- **Where:** `net/RemoteConfig.kt` (`minAppVersionCode`, `isAppSupported`),
  `net/RemoteConfigManager.kt` (constructor `appVersionCode`), `ui/state/AppViewModel.kt` (~line 133).
- **Symptom:** `minAppVersionCode` is validated on payload load, but nothing compares it with the
  installed `versionCode` in production. `RemoteConfigManager.appVersionCode` is therefore unused.
- **Reproduce:** set `minAppVersionCode` to a value above the installed version in Remote Config →
  app behaves normally (no update prompt).
- **Impact:** a deprecated client cannot be forced to update (e.g. after a breaking API change).
- **Status:** OPEN — user decision needed (enforce / banner / delete). See `decisions.md` D-014.

### KI-02 · Release build has optimization disabled — MEDIUM
- **Where:** `app/build.gradle.kts` → `buildTypes { release { optimization { enable = false } } }`.
- **Symptom:** release builds are not minified/optimized; APK is larger and `keepRules` is unused.
- **Impact:** bigger APK, no R8 stripping (relevant for the test-only seams), slower startup.
- **Status:** OPEN — likely deliberate during development; must be re-enabled before shipping.

### KI-03 · `PhaseKey.RECALLING` and `FINALIZING` are never emitted — LOW
- **Where:** `net/Phase.kt`; documented at `net/RealFacade.kt` (phase emission comment).
- **Symptom:** six `phaseMessage` branches are unreachable in practice.
- **Impact:** none at runtime (cosmetic on `Syllabus`/docs understanding); may confuse readers.
- **Status:** OPEN — intentionally reserved; annotated as "NOT emitted today".

### KI-04 · Dev-only UI files shipped in `main` — LOW
- **Where:** `practice/PracticeBasics.kt` (487 lines, 13 previews),
  `ui/components/ComponentGallery.kt`, `ui/theme/TokenGallery.kt`.
- **Symptom:** reachable only from `@Preview`; no navigation entry point.
- **Impact:** dead code in the app module; R8 strips in release.
- **Status:** OPEN — user decision (keep as design sandbox or delete).

### KI-05 · Test-only production API — LOW
- **Where:** `net/ServiceGraph.kt` (`AiServiceGraph`), `data/AiService.kt` (`MockAiService`),
  `net/Compat.kt` (`LegacyAiServiceBridge`, `asAiService`), `ui/markdown/AiRichText.kt` (`isTallMath`).
- **Symptom:** production has no caller; only tests use them.
- **Impact:** conceptual debt; requires a test refactor to remove.
- **Status:** OPEN — see `decisions.md` D-013.

### KI-06 · Room schemas 1 and 3 are absent from the repo — LOW
- **Where:** `app/schemas/com.penguiniq.ai.ui.state.AppDatabase/` contains `2, 4, 5, 6`.
- **Symptom:** full-history migration verification from v1 is not possible.
- **Impact:** cannot add a runtime test that starts at v1; upgrades still work because migrations
  exist for every step.
- **Status:** ACCEPTED (documented in `SessionRepository.kt`); **never fabricate** the missing JSONs.

### KI-07 · No CI and no static analysis — LOW
- **Where:** repository root (`.github/` absent; no ktlint/detekt/spotless in Gradle).
- **Symptom:** only local `./gradlew` runs + the memory validator enforce quality.
- **Impact:** regressions depend on the developer/agent remembering to run tests.
- **Status:** OPEN — optional future CI workflow.

### KI-08 · Class 12 is selectable but unusable — LOW (intentional)
- **Where:** `net/ChapterMapping.kt` (`classNumberOf`), `data/Syllabus.kt` (Class 11 corpus only).
- **Symptom:** choosing Class 12 blocks generation with "Class 12 is coming soon".
- **Impact:** intentional product gate; no data loss, no crash.
- **Status:** ACCEPTED.

### KI-09 · Active-tail re-parsing is the remaining streaming CPU cost — LOW
- **Where:** `ui/markdown/AiRichText.kt` (`active-tail` re-parse every ≤45 ms).
- **Symptom:** on very high token-rate streams with heavy LaTeX, the active tail still re-parses.
- **Impact:** possible frame drops on low-end devices; settled text is already frozen.
- **Status:** OPEN — optional next step: render the tail as plain text during streaming and do one
  rich parse on settle (`decisions.md` D-010 alternatives).

---

## CONFIRMED — Resolved (kept here only until the next changelog sync)

None outstanding. Recent fixes (dropped exercise text, fence-split regressions, phase coalescing,
ghost text, scroll judder, dangling `**`) are recorded in `changelog.md` under 2026-11-24.

---

## SUSPECTED / UNVERIFIED

### KI-S1 · Remote Config refresh cadence vs. config drift — UNVERIFIED
The refresh is a single attempt per boot (`FETCH_MAX_ATTEMPTS = 3`, 8 s timeout, LKG ≤24 h).
Long-running sessions may keep a stale provider/model until the next process start. Not
reproduced; no user report.

### KI-S2 · Backup rules may include chat history — UNVERIFIED
`android:allowBackup="true"` with `backup_rules.xml` / `data_extraction_rules.xml`. Whether the
Room database and attachments are included was not inspected. Verify before storing anything
sensitive; privacy decision, not a bug.

### KI-S3 · `ImageStore` orphan GC timing — UNVERIFIED
`cleanUpOrphanedAttachments` runs on boot on `Dispatchers.IO` with the set of URIs found in
sessions. A very early crash before the first save could theoretically leave a referenced file
unscanned — not reproduced.

## PROCESS

### KI-P1 · Memory files can drift from the stable knowledge base — MITIGATED
`docs/project-context.md` was left stale during the SVG toolchain migration (it still listed
Kotlin 2.2.10 / minSdk 24 after Kotlin 2.4.20 / minSdk 26 shipped). Updating `.agent-memory/*` is
not a substitute. Mitigated by the `toolchain consistency (docs vs. build)` validator check and by
`AGENTS.md` §13.6 (explicit trigger list). Non-toolchain facts (new capability, security model)
are still guarded only by that checklist, not by an automated check.

## TOOLING

### KI-T1 · `connectedDebugAndroidTest` false failure on wireless ADB — VERIFIED (external bug)
**Symptom:** Gradle task fails with "There were failing tests" while the HTML report says
"100% successful" and the JUnit XML records 0 failures; only
`build/outputs/androidTest-results/connected/debug/test-result-exit-code.txt` contains `1`.
**Cause:** Google Issue **556780790** — AGP 9.4.x percent-encodes the device id before the
per-device pass/fail lookup, so any serial containing a colon (every `adb connect host:port`
device) misses the lookup. Instrumentation itself returns `RESULT_OK`; raw
`am instrument` prints `OK (6 tests)`.
**Workaround:** trust the XML/HTML report or run over a USB serial. Fixed in AGP 9.5.0-alpha06
(not adopted — alpha).
**Do not** treat this as a test failure when triaging.

## SUSPECTED / UNVERIFIED


### KI-S1 · Remote Config refresh cadence vs. config drift — UNVERIFIED
The refresh is a single attempt per boot (`FETCH_MAX_ATTEMPTS = 3`, 8 s timeout, LKG ≤24 h).
Long-running sessions may keep a stale provider/model until the next process start. Not
reproduced; no user report.

### KI-S2 · Backup rules may include chat history — UNVERIFIED
`android:allowBackup="true"` with `backup_rules.xml` / `data_extraction_rules.xml`. Whether the
Room database and attachments are included was not inspected. Verify before storing anything
sensitive; privacy decision, not a bug.

### KI-S3 · `ImageStore` orphan GC timing — UNVERIFIED
`cleanUpOrphanedAttachments` runs on boot on `Dispatchers.IO` with the set of URIs found in
sessions. A very early crash before the first save could theoretically leave a referenced file
unscanned — not reproduced.
