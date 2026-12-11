# Known Issues — PenguinIQ AI

> Only issues that were verified in code or on device are listed as **CONFIRMED**.
> Unverified reports/suspicions are kept separate. Do not leave resolved items here — move them
> to `changelog.md`.

Severity: **HIGH** (data loss / broken core flow) · **MEDIUM** (degraded feature) · **LOW** (polish/debt).

---

## Resolved traps worth remembering

### KI-R1 · Manrope default `liga` renders "(c)" as "©" — CONFIRMED, FIXED 2026-12-08
- **Where:** every bundled `res/font/manrope_*.ttf`; renderer surfaces in `ui/markdown/AiRichText.kt`, `ui/markdown/RichTable.kt`.
- **Root cause (verified by dumping the GSUB tables):** lookup 10 under the default-on OpenType
  feature `liga` substitutes `parenleft + c + parenright` with a copyright-shape ligature glyph
  (also `(>)`, `<3 `, and f-f-l). NOT Markdown auto-conversion — the parse tree preserves `(c)`.
- **Fix:** `fontFeatureSettings = "-liga"` on every study-content text style via `contentStyle()`;
  the separate `frac` feature (1/2 → ½) is untouched.
- **Trap:** if a future style is added to the content renderer without `contentStyle()`, bare
  Manrope reintroduces the bug silently. `PromptContractTest.renderer_disables_manrope_liga_for_study_content`
  greps for bare `style = MaterialTheme.typography.*` in `AiRichText.kt` — keep it green.

---

## CONFIRMED — Open


### KI-08 · Debug→release signature change forces uninstall (app data reset) — INFO

Debug and release builds use different signing keys, so Android refuses installing the
release APK over the debug app. Switching a device from debug to signed release requires
uninstall first, which wipes app data (API key, history, prefs). Expected behaviour, hit
during the v1.0 install test 2026-12-11; warn the owner before doing it on a daily-use device.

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

### KI-09 · Active-tail scan/split is still linear in active length — LOW
- **Where:** `ui/markdown/StreamingRenderCache.kt` (`splitForStreaming`/`activeTailRenderMode`),
  `ui/markdown/AiRichText.kt` (frame sampler).
- **Symptom:** every state patch still builds `activeBody + delta` and scans/splits that active
  suffix to detect open fences/math/tables; it is not a fully incremental lexer.
- **Impact:** bounded, not unbounded: 6,000 chars for heavy open fence/`$$`/table tails and
  12,000 chars for any live tail, then plain/monospace fallback. Settled blocks are frozen and
  the caret no longer invalidates them. At normal token rates this is small; a single enormous
  paragraph/fence can still do bounded per-patch work.
- **Status:** MITIGATED (2026-11-27, P0-stream). Optional next step: carry `StreamLexer` state
  across deltas so only the new suffix is scanned; do not remove the caps without a replacement.

---

## CONFIRMED — Resolved (kept here only until the next changelog sync)

None outstanding. Recent fixes (dropped exercise text, fence-split regressions, phase coalescing,
ghost text, scroll judder, dangling `**`, SVG-diagram scroll freeze on 2026-11-28) are recorded in
`changelog.md`.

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


### KI-P2 · Lottie content JSON requires `ty` first — VERIFIED (asset-export trap)
**Symptom:** the subject-selected Chat/Exercise heroes showed only the Compose glow; the supplied dotLottie
parsed successfully (500×500, 14 layers, 144 frames) but rasterised **0** visible pixels.
**Cause:** all 246 objects with `"ty"` in that export — including every shape/content object — had
`"ty"` last (for example `{"it":[…],"nm":…,"ty":"gr"}`). Lottie 6.6 `ContentModelParser` stops at `"ty"` without rewinding,
so every field before it — including the whole `it` child list — was skipped and every shape group
was empty. Parse-only tests cannot detect this.
**Fix / rule:** every object that has `ty` must put it **first** in the JSON object; all other keys,
artwork and timing stay unchanged. `LottieAssetTest.shape_content_starts_with_ty_for_lottie_parser`
guards key order in all four Chat/Exercise archives; the render tests rasterise them and assert nonzero
visible/character pixels. Do not treat `composition != null` or layer counts as proof of visibility.
**Applies to:** future LottieFiles/After Effects exports and any hand-edited animation JSON.

### KI-P3 · Lottie hero state switches flash the static fallback — FIXED (2026-12-02, UI-12)
**Symptom:** changing the subject made the empty-state hero blink to the static penguin and restart
the animation at frame 0; choosing an Exercise chapter visibly remounted an identical animation.
**Cause:** `rememberLottieComposition` exposes a null composition while the new asset loads, and the
screens selected the hero through separate `if/else`/`when` branches, which recreated the stage.
**Fix / rule:** one state-driven hero call site per screen plus composition retention and a 220 ms
crossfade inside `PenguinLottieStage` (D-042). Do **not** add a second `PenguinLottieStage` branch
for another state of the same screen; pass the asset through the existing call site instead.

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
(not adopted — alpha). The task also **uninstalls the app and test APK** when it finishes, so reinstall
`app-debug.apk` afterwards and confirm `lastUpdateTime`; otherwise the device has no app to QA.
**Do not** treat this as a test failure when triaging.

### KI-T2 · 1 ms ART sampling trace causes ANR on debug build — VERIFIED (tooling hazard)
**Symptom:** while diagnosing the SVG scroll freeze, `adb shell am profile start --sampling 1000
com.penguiniq.ai /data/local/tmp/pq-scroll2.trace` ran during a scroll; the app stopped responding
(`Input dispatching timed out ... Waited 5000ms for MotionEvent`), the process was killed/restarted,
and the trace file was 0 bytes. No product crash, DB migration or data loss occurred.
**Cause:** 1 ms method sampling is very high overhead on a debug build; the profiler competes with
the UI thread it is measuring. The ANR appeared only while the profiler was active.
**Workaround / rule:** never use 1 ms sampling for UI-freeze diagnosis here. Use
`dumpsys gfxinfo ... framestats`, `atrace`/Perfetto slices, or short one-shot timing around the
suspect function. Stop any profiler immediately if input stalls; `am profile stop com.penguiniq.ai`.
**Do not** treat the ANR as evidence of a product-code regression.
