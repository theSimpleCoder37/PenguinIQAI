# PenguinIQ AI — Project Context

> **Purpose of this file:** standalone technical knowledge base. A brand-new AI agent must
> be able to understand *what this project is, how it works, where everything lives, and what
> to be careful about* by reading only this document. It is the stable-technical source of
> truth; changing status lives in `.agent-memory/`.
>
> **Last verified against source:** 2026-12-22 (branch `test-branch`; v1.0 published —
> production-polish pass committed (`9c69b7e`), public `main` is a single clean commit,
> signed release APK on GitHub Releases. New `about` and `help` routes (`AboutScreen.kt`, `HelpScreen.kt`) with four Font Awesome
> brand VectorDrawables, the InfoSheet system retired (`InfoSheet`, `MockAi.INFO`,
> `InfoSheetKind`, `UiEvent.OpenInfo` all removed; the Learn screen was requested and removed the
> same day), plus the compact first-answer card and three
> one-time coach marks (the flag/report UI was briefly present, fully removed
the same day at the owner's request) — on top of the v3 prompt refinement
> and F-01…F-07 fixes: fail-closed Remote Config/provider/retrieval gates, newest-wins persistence
> through `LatestWriteGate`, R8 release optimization, bounded image I/O off the main thread,
> lifecycle-aware state collection in the shell, and a 48 dp tool-pill touch target. Lottie heroes,
> compact selectors, adaptive 1000 dp width, three shape roles and number-aware chapter picker
> search are unchanged).
> **Verification state:** every claim below was read from the actual files listed in §4.
> Anything marked UNKNOWN/UNVERIFIED was not confirmed.

---

## 1. Project Identity

| Field | Value |
|---|---|
| Name | **PenguinIQ AI** |
| Kind | Native Android application (single module `:app`), not a backend service |
| Package / applicationId | `com.penguiniq.ai` |
| What it is | A RAG (retrieval-augmented generation) **study companion** for MSBSHSE (Maharashtra State Board) **HSC Class 11 Science** students |
| Problem solved | A student photographs/types a question and gets an exam-ready answer, an explanation, or a chapter exercise set — **grounded in the actual state-board textbook**, not generic web knowledge |
| Why it exists | LLM answers are frequently off-syllabus and unverifiable. PenguinIQ forces every generation through textbook retrieval and shows **citations** (chapter/section/pages) so the student can trust and revise from the source |
| Intended users | Class 11 Science students (Physics, Chemistry, Maths 1, Maths 2, Biology), Hindi/English-comfortable, mid-range Android phones |
| Expected outcome | A polished, production-grade assistant with three tools, offline-tolerant history, exact textbook grounding, and safe handling of a student-supplied API key |
| Languages of the product UI | English UI copy; student may ask in English or Hinglish (Buddy has a Hinglish mode) |
| Platform floor | Android 8.0 / API 26 (raised from 24 by KSVG; 16 KB page-size compatible) |

**Core product principles (derived from code + prompt assets):**
1. **Grounded, not generative-bragging** — answers must use retrieved textbook units; citations are surfaced as a compact source index.
2. **Exam-oriented** — the Answer Maker prompt optimises for *marks, correctness, clarity, learnability*, not length.
3. **Never lie about state** — no fake progress; phase labels describe real pipeline steps.
4. **User data is sacred** — Room migrations are strictly non-destructive; chat history and citations survive upgrades.
5. **The user pays for their own key** — a bring-your-own Gemini API key stored in the Android Keystore.

---

## 2. Complete Functional Overview

### 2.1 Setup / onboarding
- **What:** a state-driven first-run Home (no new route) opens `SettingsSheet` in welcome mode. The student picks `Class 11` and pastes a Gemini API key.
- **Why:** generation is billed to the student's own Google account; the app ships no secret.
- **How:** `SettingsSheet` in `ui/components/PenguinSheets.kt` writes through `AppViewModel.onEvent(UiEvent…)`. `SetApiKey` updates the in-memory value immediately and debounces the Keystore write by 300 ms; the sheet shows `Saving…` / `Saved on this device` / a retryable failure. Clearing the field clears the stored key immediately. The key is validated by `isValidApiKeyFormat` (`net/Credentials.kt`) and saved through `net/KeystoreCredentialStore.kt`. Only a *memory* copy is exposed to the UI (`AppUiState.apiKey`), and it is force-hidden on load.
- **Gate:** `AppUiState.isSetup` = `klass != null && isValidApiKeyFormat(apiKey.trim())`.
- **Limitation:** `Class 12` is visible but disabled with "Coming soon"; `classNumberOf()` maps only `"Class 11"` → `11`.
- **First-run hero:** `WelcomeHome` renders `PenguinHomeMascot` directly on the page background — there is **no solid plate**. It loads the transparent **dotLottie** `assets/home.lottie` (1024×1024, 24 fps, 144 frames = 6 s) through `LottieCompositionSpec.Asset`, loops it, and sizes the stage with `homeMascotSizeDp()`: 72 % of the content width, **190–320 dp** (196 dp on a 320 dp phone, 225 dp on 360 dp, 320 dp at the tablet column cap). The full composition is fitted (`ContentScale.Fit`), so the artist's padding is preserved and the key/books are not cropped. A fixed stage prevents layout jumps; missing/error assets and `ANIMATOR_DURATION_SCALE == 0` use the static `penguin_nobg` with the same treatment. The shared stage adds only a theme-aware **circular** radial glow (no rectangular layer/shadow): dark `rgba(173,216,230,.15)`, light `rgba(159,214,232,.45)` (the old light value was only ~12/255 from SnowField and looked absent); semantics are cleared because the heading/copy carry the meaning. No new dependency was added (Lottie 6.6.0 was already declared).

### 2.2 Tool: Answer Maker (`Tool.ANSWER`)
- **What:** answer a question (or up to 10 numbered questions) with a structured, exam-ready answer plus citations.
- **Inputs:** question text, optional image, current subject + chapter filter, last 6 USER→AI turns as context.
- **Output:** streamed markdown+LaTeX answer, optionally with up to 3 rendered **SVG diagrams**; the response **always** begins with the restated question, then an explicit `**Answer:**` label, then the body, then `**Memory Trick:**`, and citation labels appear **only** on one final `**Sources:**` line (never inline — `PromptContractTest.answer_sources_live_only_on_the_final_line`); the app renders the actual citation chips/detail sheet.
- **Implementation:** `net/RealFacade.kt::streamAnswer` → `MultiQuestion.parseQuestions` → `RetrievalEngine.retrieve` per question → `ToolsEngine.AnswerMaker.streamCombined`.
- **Empty state:** when Answer has **no messages**, `ChatEmptyState(subjectSelected = subject != null)` is the **single** hero call site. With no subject it shows the supplied `chat-answer-no-subject.lottie` desk scene; with a subject it shows `chat-answer-subject-selected.lottie` (500×500, 14 layers, 144 frames). Both use the same `ChatHeroEmptyState` shell and `PenguinLottieStage`, so the 72 % width rule, `chatHeroSizeDp()` (**200–360 dp**; 230 dp on a 320 dp phone, 259 dp on 360 dp, 280 dp on 412 dp, 320–360 dp on tablets), height cap, 24 dp copy gap and circular glow cannot change between states. Selecting or clearing a subject crossfades between the two compositions inside the same stage; the last loaded scene stays visible while the next asset loads, so there is no static flash or frame-zero restart. The animations are decorative, loop, and fall back to the static penguin on first-load failure or when system animations are off (the reduced-motion setting is observed live).
- **Limitations:** 10-question cap (toast `Only the first N questions were sent.`), 2000 chars/question, 12000 chars total.

### 2.3 Tool: Learner Buddy (`Tool.BUDDY`)
- **What:** a tutor-style conversational turn that explains, detects confusion, and remembers the topic.
- **Inputs:** question, optional image, `BuddyMode` (`SIMPLE` / `HINGLISH`), persisted `BuddyState`.
- **Output:** streamed explanation (basics-first: every dependent term is defined before use; prerequisites taught, never assumed — `PromptContractTest.buddy_basics_first_and_no_inline_citations`) + one final `**Sources:**` line with citation labels only (never inline), optionally with 1–3 rendered **SVG diagrams**; updated topic state persisted to Room (`sessions.buddyState`).
- **Implementation:** `net/ToolsEngine.kt::LearnerBuddy.streamTurn`, state types `BuddyState`/`BuddyTurn`, JSON snapshot via `toSnapshotJson`/`buddyStateFromJson`, history rebuild `rebuildBuddyHistory`.
- **Limitations:** state is per-session and restored from a JSON snapshot; a corrupt snapshot falls back to rebuilt history (query-only turn). `PhaseKey.RECALLING` (anchor-assist) is declared but **not emitted**.

### 2.4 Tool: Exercise Maker (`Tool.EXERCISE`)
- **What:** generate a complete HSC-style question set for a chapter, using chapter sources as grounding.
- **Inputs:** subject + chapter only (no free-text question).
- **Output:** streamed question set (markdown) that includes 1–3 **SVG stimulus diagrams** whenever the chapter is visual (parts marked `A`, `B`, `C`, never the answers), a compact citation source index, persisted as `Session.exercise` with `exerciseStatus`. Marks appear **once per section heading** — `Section A … (1 mark each)` … `(5 marks each)` — never after an individual question (`PromptContractTest.exercise_marks_live_in_section_headings_only`).
- **Implementation:** `RealFacade.streamExercise` → `RetrievalEngine.selectChapterUnits` (**no embeddings**) → `ExerciseMaker.streamExercise`.
- **Selection algorithm:** deterministic per-section round-robin over type-prioritised units, budget `min(eligible, max(25, floor(sections × 0.90)))`.
- **Empty state:** when the body is empty, not streaming and has no error, `ExerciseEmptyState(subjectSelected = subject != null)` is the **single** hero call site for no subject, chapter missing and ready to generate. It shows `exercise-no-subject.lottie` (500×500, 18 root layers + a 22-layer penguin precomp, 144 frames) before a subject and `exercise-subject-selected.lottie` (26 root layers, 144 frames) after one. Both use the same measured shell, `PenguinLottieStage` transparent art + circular glow, 72 % width rule and 24 dp copy gap. The stage is horizontally centred and the caption/body sit below it. Exercise cannot use Chat's weight layout because its body scrolls, so the weighted body height is passed in; `exerciseHeroSizeDp()` reserves 104 dp for copy and keeps a 120 dp floor, then centres the group in spare height and lets the body scroll when art + copy are taller. Changing subject crossfades the stage; picking a chapter only changes the step-specific copy, so the same library animation keeps playing without remounting. Only the History empty list uses the shared static `EmptyState`.
- **Limitations:** requires a chapter; failure keeps the partial text and shows an inline error + retry.

### 2.5 Chat, history, sessions (Room)
- Every tool has its own session list (`sessions` table keyed by `tool`), latest-first.
- The drawer groups recent sessions by tool; the History screen shows the selected tool's sessions. History supports delete (visible button or swipe) with confirmation and **Undo** (`ToastData.undoPayload` restores exact ts/filters/draft/attachment/Buddy snapshot).
- Resume-last-active-session per tool (`PrefsStore.activeIds`).
- Images are stored as **file paths**, never blobs (§8).

### 2.6 Attachments / images
- Picker → copy into app storage with downscale, ≤1280 px (`data/ImageStore.kt`); tap-to-fullscreen viewer; EXIF orientation parsed manually (`net/Vision.kt::parseExifOrientation`).
- On send, exactly **one** vision analysis runs per request; its description is reused across all questions.
- Hard limits: `MAX_IMAGE_BYTES = 3 MB`, `MAX_DESCRIPTION_CHARS = 4000`.
- Vision is gated by provider capability (`ProviderCapability.VISION`); unsupported → typed failure, zero network.

### 2.7 Citations
- Each retrieved unit → `Citation` (id, title, unit type, source path, pages, full text).
- Rendered as a compact footnote-style source index (`ui/components/CitationChips.kt`):
  a muted "Sources" label plus text-only `S1…S6` links, with no filled pill and no
  truncated title. Each link has a 40 × 48 dp hit area and opens `CitationDetailSheet`;
  the full title is exposed to TalkBack. On ≥600 dp the index shares one 48 dp footer row
  with copy/regenerate; on phones the action row sits below it.
- Persisted as JSON in `messages.citationsJson` (schema v6) so source links survive process death / restart.

### 2.8 Remote configuration (prompts, providers, flags, quotas)
- Firebase Remote Config parameter **`penguiniq_config_v1`** holds one JSON document (`WirePayload`).
- It supplies: prompt texts + SHA-256, provider catalog (base URL, model id, protocol, capabilities), feature flags, quota numbers, `configVersion`, `minAppVersionCode`, and optional update-announcement fields (`updateLatestVersionCode`, `updateTitle`, `updateBody`, `updateUrl`; all default off).
- Sources are layered: **bundled exact defaults → last-known-good disk snapshot (≤24 h) → fetched**. Activation is atomic: validate everything, then swap once (`net/RemoteConfigManager.kt`).
- The same JSON is generated for the console by `scripts/generate_firebase_config.py`.
- Update announcements: pure `updateAnnouncementFor(...)` decision in `net/RemoteConfig.kt`, shown from `ui/shell/RootShell.kt` after splash. Destination = payload `updateUrl` when set, else the `OFFICIAL_WEBSITE_URL` constant (the single configurable website URL, set to `https://penguiniq.pages.dev` in v1.0; the same constant drives the About website row). "Later" snoozes the same versionCode for 7 days (`UPDATE_SNOOZE_DURATION_MS`); a higher payload version always shows. See D-055.

### 2.9 Usage tracking
- Counts real HTTP calls per PT day in a separate DataStore (`penguiniq_usage`): generation (500 RPD free tier) and embeddings (1000 RPD), resetting at **America/Los_Angeles** midnight.
- Displayed in Settings as progress bars with a reset countdown; Kelvinated by `UsageCalculator` (pure, DST-safe).
- Session-title generation runs on a separate `gemma` provider and is **deliberately not counted**.

### 2.10 Connection test
- Settings "Test connection" runs a real minimal call with the typed key, with its own gate/cooldown (`net/ConnectionTest.kt`), and reports a friendly result.

### 2.11 Streaming UX
- Waiting words → contextual **phase labels** (`net/Phase.kt`) → token stream with caret (`▎`) → settled rich render.
- Phase labels are queued with a 650 ms minimum dwell (`ui/state/PhaseQueue.kt`) so steps are actually readable.
- Markdown + `$…$` / `$$…$$` LaTeX render progressively; settled prefixes are frozen and only the active tail re-parses (`ui/markdown/StreamRender.kt`, `AiRichText.kt`).
- **Font-ligature guard:** the bundled Manrope weights ship a default-on OpenType `liga` lookup that substitutes the literal `(c)` with a copyright-shape ligature glyph (plus `(>)`, `<3 `, f-f-l) — MCQ option labels rendered as "©". Every study-content text style (AiRichText paragraphs/headings/lists/quotes/code/tables, RichTable cells, math raw fallbacks) therefore applies `fontFeatureSettings = "-liga"` via `contentStyle()` / `NO_FONT_LIGATURES`; the separate `frac` feature (1/2 → ½) is untouched. `PromptContractTest.renderer_disables_manrope_liga_for_study_content` pins the guard.
- **Option/subpart hard breaks (`normalizeOptionLines`):** the model already prints each MCQ option and `(i)/(ii)` subpart on its own line, but consecutive lines inside ONE paragraph are CommonMark soft breaks that the renderer joins with a space — every option collapsed onto the question line (verified against the real org.intellij parser: `Markdown:EOL` nodes inside one `Markdown:PARAGRAPH`). The render-layer pass inserts a hard break (two trailing spaces → `Markdown:BR`) at the end of the paragraph line above any line that starts with `(a)`–`(e)` / `(i)`–`(iv)` (leading whitespace and bold markers tolerated). Never global — wrapped prose is untouched; fences, table rows, `$$` display blocks and blank/heading/list predecessors are skipped; idempotent (no duplicate breaks); runs on settled AND live blocks via `StreamingRenderCache`, so old saved sessions re-separate on reload. Render-layer only: `Message.text` / `Session.exercise` stay untouched. Pinned by `OptionLinesNormalizerTest`.
- ` ```svg ` fences become **diagram cards**: while the fence is open the card shows a quiet skeleton and "Drawing diagram…", once closed the SVG is sanitised and parsed off the main thread, and a malformed/truncated document settles into a friendly card. Raw SVG XML is never shown to the student. Tapping a card opens a vector viewer with pinch-zoom, pan (clamped so the figure cannot be dragged off-screen), and double-tap-to-fit. If the student explicitly asked for a diagram and the answer contains none, one bounded diagram-only retry appends the figure (`DiagramRequest` + `RealFacade.diagramOnlyRetry`).

---

## 3. Complete System Architecture

### 3.1 Layering (strict, one direction)

```mermaid
graph TD
    A[MainActivity] --> B[RootShell / AppNavHost]
    B --> C[Compose Screens & Components]
    C --> C2[ui/markdown<br/>markdown + LaTeX + SVG]
    C2 --> C3[KSVG parser/renderer<br/>local, offline]
    C --> D[AppViewModel<br/>single reducer + coroutines]
    D --> E[PrefsStore<br/>DataStore]
    D --> F[SessionRepository<br/>Room v6]
    D --> G[RealStreamingFacade]
    G --> H[Tool engines<br/>AnswerMaker / LearnerBuddy / ExerciseMaker]
    H --> I[RetrievalEngine]
    I --> J[GeminiClient]
    I --> K[SupabaseClient]
    G --> L[RemoteConfigManager]
    L --> M[Firebase Remote Config]
    L --> N[Bundled prompt assets]
    J --> O[(Gemini API)]
    K --> P[(Supabase Postgres + RPC)]
```

Rules that the code actually enforces:
- **`net/` is UI-free**: no Compose, no Android UI types. Domain/ranking/engine logic is JVM-testable; the Android-bound exceptions are the Keystore store, the DataStore-backed usage tracker, and the Remote Config disk/asset readers (all injectable, with fake-backed tests).
- **`data/` is domain-only** (models + syllabus + image storage + the legacy `AiService` seam).
- **Screens never touch the network, keys, or Room** — only `AppViewModel` state and `UiEvent`s.
- **Provider identity is configuration, never UI input**: UI supplies only an API key.
- **Rendering is local**: markdown, LaTeX and SVG are parsed/rendered on-device; no diagram or formula ever leaves the phone.

### 3.2 State management
- One `AppViewModel` (`ui/state/AppViewModel.kt`, ~1.6k lines) owns `MutableStateFlow<AppUiState>`.
- All mutations go through `_uiState.update { … copy(...) }`; the state class is immutable (`ui/state/AppUiState.kt`).
- Inputs are a sealed `UiEvent` (`ui/state/UiEvent.kt`); outputs are calling `viewModel.xxx()` directly.
- Persistence is split: **Room** for sessions/messages, **DataStore** for prefs + usage + draft; both are written explicitly (no global autosave except debounced draft).

### 3.3 Navigation
- Navigation-Compose with routes `splash`, `home`, `chat/{tool}`, `exercise`, `history/{tool}` (`ui/navigation/AppNavHost.kt`), 200 ms fades.
- Overlays (drawer, sheets, dropdowns, pickers) are **not routes** — they are state booleans in `AppUiState` rendered by `RootShell`.

### 3.4 Concurrency model
- One `viewModelScope` per operation; `streamingJob` is the active generation (cancellable).
- `SendCooldown` (1 s) prevents double-send.
- Phase labels use a `Channel(UNLIMITED)` + a parked pump coroutine, so the delta path never suspends.
- Remote-config refresh, image GC, and session-title generation are fire-and-forget on boot/send.

---

## 4. Complete Repository Map

```
PenguinIQAI/
├── AGENTS.md                     # AI operating manual (how to work here)
├── instructions.md               # original user-provided master instructions (preserved)
├── docs/project-context.md       # ← this file (technical knowledge base)
├── docs/svg-diagram-spec.md      # SVG pipeline, KSVG compatibility matrix, validation rules
├── .agent-memory/                # changing status: state, decisions, changelog, issues, handoff
├── .githooks/pre-commit          # optional memory guard (installed by scripts/install-git-hooks.sh)
├── DATABASE_MIGRATION_GUIDE.md   # mandatory Room migration procedure
├── ROADMAP.md                    # Android frontend roadmap (UI/UX source of truth, 833 lines)
├── scripts/
│   ├── generate_firebase_config.py   # builds the Remote Config JSON from prompt assets
│   ├── install-git-hooks.sh          # copies .githooks/* into .git/hooks/
│   └── validate-memory.py            # validates the memory system
├── fonts/                        # WOFF2 Manrope/Caveat (design reference, not compiled)
├── app/
│   ├── build.gradle.kts          # module config: SDKs, BuildConfig fields, deps
│   ├── schemas/…/AppDatabase/    # committed Room schema JSONs (2,4,5,6)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── assets/prompts/   # 3 versioned prompt files (v3, byte-exact defaults)
│       │   ├── java/com/penguiniq/ai/
│       │   │   ├── MainActivity.kt
│       │   │   ├── data/         # domain models, syllabus, image store, legacy AiService
│       │   │   ├── net/          # transport, retrieval, engines, config, errors (UI-free)
│       │   │   ├── ui/           # compose: shell, navigation, screens, components, markdown, theme
│       │   │   └── practice/     # preview-only sandbox (unreferenced by app)
│       │   └── res/              # theme, drawables (penguin art), xml backup rules
│       ├── test/java/…           # 58 JVM test files (684 tests)
│       └── androidTest/java/…    # 8 instrumented test classes (golden path, migrations 4→5, 5→6, diagrams, Lottie parse, Lottie pixel render)
```

### Key file responsibilities

| File | Responsibility | Change here when… |
|---|---|---|
| `ui/state/AppViewModel.kt` | The only reducer/orchestrator: boot, send, retry, stop, delete/undo, settings, persistence | any user-visible behaviour changes |
| `ui/state/AppUiState.kt` | Single immutable UI state + derived helpers | adding UI-visible fields |
| `ui/state/SessionRepository.kt` | Room entities, DAO, migrations, row↔domain mapping; writes serialised with `writeMutex` + `withTransaction` | schema or persistence changes |
| `ui/state/LatestWriteGate.kt` | Newest-wins ticket + mutex for prefs/session snapshot writers; `runSerialized()` for deletes | persistence ordering changes |
| `ui/state/PrefsStore.kt` | DataStore prefs (setup, filters, draft, active ids) | new persisted preference |
| `ui/state/PhaseQueue.kt` | Phase-label ordering + 650 ms dwell | phase display behaviour |
| `net/RealFacade.kt` | `StreamingFacade` implementation; phase emission; per-request client construction | pipeline order, tool routing, phases |
| `net/ToolsEngine.kt` | Prompt builders/variables + the three engines + Buddy state | prompt assembly, answer/buddy/exercise semantics |
| `net/RetrievalEngine.kt` | Embed → RPC → dedupe → rank → concept mix; exercise selection | ranking weights, retrieval rules |
| `net/GeminiClient.kt` | Gemini HTTP: embed, generate, vision, SSE stream, retries, error mapping | provider protocol changes |
| `net/GeminiTransport.kt` | Shared OkHttp client, timeouts, capped reads, status→failure mapping | transport limits |
| `net/SupabaseClient.kt` | PostgREST reads via anon key, `match_units` RPC | data source changes |
| `net/RemoteConfig*.kt` | Payload schema, validation, defaults, LKG cache, Firebase fetch | config schema/flags |
| `net/Errors.kt` / `FriendlyErrors.kt` | Typed `NetworkFailure` + student-facing copy | new failure modes / wording |
| `ui/markdown/StreamRender.kt` | Streaming segmentation, math routing, delimiter normalisation, caret | streaming correctness |
| `ui/markdown/AiRichText.kt` | Ordered `RenderBlock` pipeline: SVG extraction first, then markdown + measured LaTeX | rendering behaviour |
| `ui/markdown/SvgBlocks.kt` | Fence scanner, `extractSvgBlocks`, strict `SvgSanitizer`, a11y label | diagram detection / safety rules |
| `ui/markdown/DiagramRenderer.kt` | `DiagramRenderer` seam + KSVG parse/draw, LRU cache, timeouts | renderer swap or parse policy |
| `ui/markdown/DiagramBlock.kt` | Diagram card, aspect-ratio sizing, full-screen view | diagram appearance/interaction |
| `ui/screens/PlaceholderScreens.kt` | Splash, Home, Chat, Exercise, History screens | screen layout/behaviour |
| `ui/screens/AboutScreen.kt` | About route (`Routes.ABOUT`): identity, what it is/is not, why, author, four social marks, open-source row, CC BY attribution. Links live in the internal `AboutLinks` object, shared with Help | About copy, social URLs or the icon row |
| `ui/screens/HelpScreen.kt` | Help route (`Routes.HELP`): why answers look different, five FAQs, wrong-answer path, WhatsApp community with public-group pre-flight dialog | Help copy or the FAQ set |
| `ui/components/FirstAnswerCard.kt` | One-time compact card under the first settled answer; dismissed on close or the student's first citation tap (`firstAnswerCardSeen`) | Card copy or dismissal rules |
| `ui/components/CoachMark.kt` | `CoachBubble` compact, tappable one-time coach marks (filter row, Exercise generate, Buddy language chip); seen flags in prefs; never overlay an interactive row | Copy, placement or flags |
| `res/drawable/ic_{whatsapp,instagram,github,linkedin}.xml` | Font Awesome Free 6.7.2 brand SVGs converted 1:1 to VectorDrawables (24 dp, square 512 viewport with the original 448/496-wide art centred) | brand icon geometry (**do not redraw**) |
| `ui/components/PenguinLottieStage.kt` | Shared decorative dotLottie stage: no plate, theme **circular** radial glow, Fit, retained composition + 220 ms crossfade on asset switch, live reduced-motion observation, error fallback, cleared semantics | Lottie playback, glow, transition or fallback behaviour |
| `ui/components/PenguinHomeMascot.kt` | First-run Home hero wrapper: transparent stage, 190–320 dp via `homeMascotSizeDp()` | Home hero animation or size |
| `ui/components/PenguinChatEmptyState.kt` | Chat no-subject + subject-selected wrappers over one shared shell: transparent 200–360 dp via `chatHeroSizeDp()` + 24 dp caption gap | Chat empty-state animation or sizing |
| `ui/components/PenguinSheets.kt` | Settings/Setup/Info sheets + usage UI | settings & onboarding |
| `ui/theme/` | Colors, type, shapes, dimens tokens (360×800 design frame, 1 px = 1 dp) | design tokens |
| `app/src/main/assets/prompts/*.txt` | Product behaviour of the three tools (prompt contracts) | assistant behaviour — **pin versions, update SHA-256** |

---

## 5. Component-Level Technical Explanations

### 5.1 `net/RealFacade.kt` — `RealStreamingFacade`
- **What:** production implementation of `StreamingFacade` (`net/Compat.kt`), building clients per request from `RemoteConfigManager.current`.
- **Why:** one place to enforce flags, class/chapter guards, phase emission, and terminal-event guarantees.
- **How (`streamAnswer`):** `Started` → `gateTool` → resolve client+retrieval → tool-specific validation → `UNDERSTANDING` → optional `READING_IMAGE` + `gateVision` → parse questions → `SEARCHING_TEXTBOOK` → `AnswerMaker.streamCombined` → `DRAFTING` on engine `Started` → forward `Delta` → `Completed`/`Failed`/`Cancelled`.
- **How (`streamExercise`):** `Started` → gate/validate → `UNDERSTANDING` → `SEARCHING_TEXTBOOK` → `DRAFTING` → `ExerciseMaker.streamExercise` with real deltas.
- **Buddy:** validates *before* emitting `UNDERSTANDING` (empty-turn edge case), swaps `buddyState` per session, persists only on `Completed`.
- **Constraints:** every path must end in exactly one terminal event; uncaught exceptions become `NetworkFailure.Unknown` (never a silent success). `IllegalStateException` → `RemoteConfigInvalid` (missing prompt).

### 5.2 `net/ToolsEngine.kt`
- **Prompt variable builders:** `answerVariables`, `combinedAnswerVariables`, `buddyVariables`, `exerciseVariables` — produce the `@@…@@` placeholder payload passed to Gemini; unit blocks are built by `unitBlock`/`answerUnitBlock`/`exerciseUnitBlock`.
- **`AnswerMaker.streamCombined`:** multi-question aware; emits `Started` (after retrieval), `Delta`s, `Completed(AnsweredQuestion)`; tracks citations per question; `hasSourcesSection` checks a sources block exists.
- **`LearnerBuddy.streamTurn`:** retrieves (unless a topic switch makes it query-only), builds variables with conversation state, streams deltas, commits `BuddyState` only on `Completed`.
- **`ExerciseMaker.streamExercise`:** chapter-source-grounded generation, emits deltas + `Completed(ExerciseSet)`.
- **Buddy memory:** `BuddyState` (topic, anchors, recent turns) ⇄ JSON; `restoreBuddyState` prefers the snapshot and falls back to `rebuildBuddyHistory(messages)`.

### 5.3 `net/RetrievalEngine.kt` — the RAG core
- Constants: `RETRIEVAL_CANDIDATE_COUNT = 30`, `RETRIEVAL_FINAL_K = 6`, `RETRIEVAL_MIN_CONCEPT = 2`.
- Score = `0.70 × cosine + 0.20 × keyword + 0.05 × typeSignal + 0.10 × chapterSignal`; sort by `(score, cosine, unitId)` descending.
- `keywordScore` uses `[a-z]{4,}` tokens; `typeBoost` rewards example/diagram-ish intent.
- `chapterFromUnit` fallback chain: explicit `chapter_no` → `_CHnn_` in unit id → `Ch n` in section path.
- Chapter is a **ranking boost, never an RPC filter** (`filter_chapter` is always null).
- `ensureConceptMix`: if fewer than 2 CONCEPT units in the top-K, replace from the end backwards with the best non-selected concepts, then re-sort.
- Dedupe is **first-wins** in candidate order; citations are numbered `u1…uK`.
- Exercise path: `selectChapterUnits` reads `units` by class/subject/chapter, groups by `section_ordinal`, sorts each section by type priority → quality signals → id, then round-robins one unit per section until budget is met.

### 5.4 `net/GeminiClient.kt` + `GeminiTransport.kt`
- Endpoints are built from config: `{baseUrl}/v1beta/models/{model}:generateContent|streamGenerateContent?alt=sse|embedContent`.
- Auth header `x-goog-api-key` (key from `CredentialStore`, never logged).
- Embedding model is a **compile-time constant** `gemini-embedding-2` — not configurable by UI, provider, or Remote Config.
- Timeouts: connect 10 s, read 30 s, write 15 s, whole call 120 s; responses capped at 2 MiB; max 3 redirects.
- Retries only for *retryable pre-delta* failures, with delay-from-`Retry-After` handling.
- Usage counters are incremented **at the real HTTP call site**, so retries count and missing-key requests do not.

### 5.5 `net/RemoteConfig.kt` + `RemoteConfigManager.kt`
- `WirePayload` (schema version 2) → validated by `validateWirePayload`: schema version, required prompt keys, prompt size limit (200 000 chars), provider URL safety, protocol/auth allow-lists, flags, version monotonicity, and a **secret-material scan** (`containsSecretMaterial`).
- Provider URLs must be HTTPS, non-private/local (`isPrivateOrLocalHost`), and protocol must be in `INSTALLED_PROTOCOLS`.
- `RemoteConfigManager` keeps `RemoteConfigState(source, payload, error)`, a disk LKG (`filesDir/remote_config/lkg.json`), 24 h max cache age, 8 s fetch timeout, 3 attempts.
- Bundled defaults are built from the three prompt assets + `defaultProviders()`/`defaultFlags()` with SHA-256 hashes, so the app works fully offline on first run.

### 5.6 `net/Errors.kt` + `FriendlyErrors.kt`
- `NetworkFailure` is a sealed hierarchy with `code`, `stage`, `providerId` (never message bodies): `Validation`, `MissingApiKey`, `Offline`, `Timeout`, `Dns`, `Tls`, `Unauthorized`, `Forbidden`, `RateLimited`, `QuotaExceeded`, `SupabaseRlsDenied`, `MalformedResponse`, `EmptyContext`, `EmptyGeneration`, `UnsupportedImage`, `UnsupportedProviderCapability`, `RemoteConfigUnavailable`, `RemoteConfigInvalid`, `Cancelled`, `Unknown`.
- `friendlyMessage(failure)` maps them to short student-facing strings (e.g. Class 12 → "coming soon"); `null` means "silent" (e.g. user cancellation).

### 5.7 `ui/state/AppViewModel.kt` — orchestration details
- **Boot (`boot()`)**: read prefs → migrate legacy plaintext key into Keystore (`migrateLegacyKey`) → validate/repair subject+chapter → save prefs snapshot → load sessions → image-file GC → restore Buddy states → emit state → background remote-config refresh.
- **`send()`**: guards (streaming/tool/subject/empty) → 1 s cooldown → ensure session + truncation title → append USER + pending AI message (`status = INTERRUPTED`) → persist → `streamReply` job → fire-and-forget Gemma title for new sessions.
- **`streamReply()`**: builds `RequestSnapshot` (with last 6 turns) → collects events → `Delta` appends to a `StringBuilder`; `StreamingPatchGate` admits at most one snapshot per **16 ms** and checks **before** building the visible string → `Completed` stores citations → `settle()` marks COMPLETE and persists → `Failed` records the failure and calls `markError` **after** the flow ends (Flow exception-transparency rule) → restores the draft on failure so the student can retry/edit.
- **`generate()`**: same shape for Exercise (no session title; keeps partial as INTERRUPTED on failure).
- **`stopGeneration()`**: cancels the job, clears phase, persists the partial.
- **`newChat()` / `undo()` / `performDelete()`**: state-only mutations that are then persisted; trailing pending-and-empty AI rows are dropped.

### 5.8 `ui/markdown/` — the streaming renderer
- While streaming, `StreamingRenderCache` freezes settled `RenderBlock`s and rebuilds only the active suffix; `splitForStreaming` remains **fence-aware** (never inside ``` / ~~~) and keeps tables/`$$` blocks intact. `AiRichText` samples the latest snapshot on every display frame via `withFrameNanos`, replacing the old 45 ms `delay`.
- `activeTailRenderMode` detects an open fence / odd `$$` / open table. Heavy active content above **6,000** chars, or any active tail above **12,000** chars, is painted as plain/monospace text until it settles; open SVG stays in the diagram pipeline. No text is dropped and raw SVG XML is never shown.
- Block keys are stable and content-based (diagram ordinal for diagrams, content hash/occurrence for settled text, one stable key for the live tail), so inserting a diagram above does not remount later blocks.
- When streaming ends, `settledRenderBlocks(text)` returns **one** trimmed markdown document, not one tree per blank-line paragraph. A bounded process cache (`MarkdownParseCache`, 24 entries) keeps the library's parsed `State.Success`, so a LazyColumn item that was disposed and scrolled back into view renders immediately instead of re-parsing and changing height. `ChatScreen` also keeps `LazyLayoutCacheWindow(ahead = 800.dp, behind = 800.dp)` composed on both sides of the viewport.
- The scroll path is kept free of repeat measurement: `isRenderableLatex` (256 entries), table text widths (512, keyed by text/style/density), and `LatexTheme` (remembered per `ColorScheme`) are cached; math settle remounts happen only on a real retry, not on every re-entry.
- Math routing: measure with the render config; fits → inline `Latex`; too wide/tall → promoted full-width display line (`PromotedMathLine`, horizontally scrollable); measurement failure → visible raw fallback. Nothing is ever blank.
- `normalizeMathDelimiters` converts `\( \)`, `\[ \]`, and stray single `$` usages to the `$`/`$$` forms the renderer understands.
- `hideUnmatchedEmphasis` removes **all** dangling `**` markers during streaming but never `_` or single `*` (source ids/bullets stay safe).
- `orderedListMarker` preserves source numbering across segment splits; the caret `▎` is stripped from copies (`stripCaretForCopy`).

Diagram details (compatibility matrix, sanitiser/repair/polish rules, subject expectations) live in
[`svg-diagram-spec.md`](svg-diagram-spec.md).

**SVG pipeline (M1–M3, widened in M6).** `StreamingRenderCache.buildRenderBlocks(text, streaming)` runs `extractSvgBlocks` on each already-split segment and emits an ordered `List<RenderBlock>` (`Text`, `Diagram`, `DiagramOpen`, `DiagramInvalid`) with per-message ordinals. Ordering is deliberate: extraction happens **before** `normalizeMathDelimiters`/`hideUnmatchedEmphasis`, which apply to `Text` blocks only, so an SVG's literal `$` is never rewritten.

Detection is deliberately permissive so a real figure is not lost: a fence whose info string is `svg` (strict) is always treated as a diagram, while `xml`/`html`/`svg+xml` fences are consumed only when the body actually validates as SVG; a bare `<svg>…</svg>` in prose is also extracted (guarded by a 160-character floor and a code-region check so a `<svg>` mention inside a code block stays code). Documents that only add decorative markup (`<style>`, `<filter>` defs, `<image>`, an animation element, `filter="…"`) go through `SvgSanitizer.repair()`, which deletes that markup and re-validates — a rescued figure renders instead of being dropped, and the repair must still contain a drawable shape. `SvgQuality.polish()` then drops unusable leaves (empty `<text>`, `<text>` with no `x`/`y`, NaN or negative geometry), clamps out-of-range `font-size` values, and expands the `viewBox` to cover content drawn outside it (KSVG clips to the viewport, which is why edge labels used to appear cut); a clean document is returned byte-identical.

Every document passes `SvgSanitizer` (allowlist incl. `symbol`/`use`, `clipPath`, `mask`, `pattern`, `textPath`; 64 KB, 300 elements, depth 16, no DOCTYPE/ENTITY/`on*=`/external href/`data:`/second root) and is then parsed by `KsvgDiagramRenderer` on `Dispatchers.Default` with a 1.2 s timeout and an SHA-256 keyed LRU (24 entries). The parsed document owns one `KSVGDrawable`; KSVG's render scene is built once during parsing (a 512 px software `Picture` prewarm, still off the UI thread), so card and fullscreen draws only update the viewport and replay the cached tree. The card size comes from the document aspect ratio, clamped to 130 dp–52 % of screen height; KSVG honours `preserveAspectRatio`, so a clamped card letterboxes instead of stretching (regression test: `diagram_letterboxes_instead_of_stretching`). The full-screen view is vector and zoomable (pinch 1–4×, pan, double-tap to fit). Content appears at **full opacity immediately** — no fade, matching the streaming invariant.

### 5.9 UI shell and screens
- `RootShell` stacks: bottom nav pill, drawer scrim, sheets, dropdowns, toasts — all driven by `AppUiState` booleans; uses system-bar insets and caps the drawer at 400 dp. Chat/exercise use a 1000 dp adaptive reading-column cap (78% at 1280 landscape); Subject and Chapter are two independent filled form chips in one row, and Buddy's reply-language toggle sits below the composer. The top bar balances its leading/trailing slots on ≥600 dp so the centre pill is on the true window centre.
- `PlaceholderScreens.kt` contains the real screens (name is historical): `SplashScreen`, `HomeScreen`, `ChatScreen`, `ExerciseScreen`, `HistoryScreen`. `SplashScreen` is a full-screen dark stage (`SplashBackdrop`, matching the window background in both themes) showing `assets/splash.lottie`: a 1080×1920, 192-frame/60 fps scene played once on cold and warm starts, sized to half the window width with the tagline directly below. Cold runs at 1× for 3.6 s; warm runs at 1.15× for 2.9 s; reduced motion and asset failure hold a static poster for 1.5 s. Status/nav icons stay light while the splash is visible. The first-run Home (`WelcomeHome`) shows `PenguinHomeMascot`: transparent dotLottie `assets/home.lottie`, 190–320 dp responsive stage via `homeMascotSizeDp()`, static penguin when animations are disabled or the asset cannot load. `ReadyHome` is unchanged and has no animation. Chat/Answer with no messages uses one `ChatEmptyState(subjectSelected)` call: no plate, 200–360 dp stage via `chatHeroSizeDp()` (also capped by the real height after copy), a 24 dp caption gap, then the existing caption/body copy; selecting or clearing a subject swaps the animation inside the same stage with a crossfade. Exercise uses one `ExerciseEmptyState(subjectSelected)` call for no subject, chapter missing and ready; the no-subject clipboard scene changes to the library scene on subject selection, while chapter selection keeps that scene playing and only changes the copy. Both Exercise states are centred in the measured scrolling body with responsive stage size and copy below. The splash artwork is decorative (`clearAndSetSemantics`), never starts twice, and falls back to `penguin_nobg` only if parsing fails. The composer uses the `inputSurface` role (lighter slate in dark, white in light) plus the grey outline, so it no longer disappears into the dark page.
- **dotLottie parsing constraints (Lottie 6.6.0):** (1) `LottieCompositionFactory` parses **every** non-manifest `.json` entry in a dotLottie ZIP and keeps the last one. A LottieFiles state-machine JSON therefore replaces the real animation with an empty composition (a blank stage). Ship exactly one animation JSON (plus optional images/fonts); `LottieAssetTest` enforces this for the four Chat/Exercise heroes, `HomeLottieAssetTest` for Home and `SplashLottieAssetTest` for the full-bleed splash. (2) `ContentModelParser` stops reading a shape/content object at `"ty"` and does not rewind, so `"ty"` must be the **first** JSON key; a file with `"ty"` last parses to empty shape groups and draws nothing. `LottieAssetTest` checks key order; `ChatLottieRenderTest` rasterises both Chat assets, `ExerciseLottieRenderTest` both Exercise assets (frames 0/30/60/120), and `SplashLottieRenderTest` frames 0/48/96/136/191 at 540×960 to prove the full-bleed scene is opaque and the centred character is visible. `ChatLottieParseTest` additionally checks bounds/layers/timeline on-device; parse success alone is **not** proof of visibility.
- Chat and Exercise use **instant** scroll following (no animated re-targeting during streams). The list anchors the **bottom** of the last item, follows only when the user is at the real list end (`!canScrollForward`), and a real user drag releases follow; a newly added message force-follows once.
- `ChatWidgets.kt`: waiting words, bubbles, `AiText` (rich render), `AiError` + Retry, copy/regenerate meta row, attachment chip, fullscreen viewer, composer input bar.
- `PenguinSheets.kt`: setup/settings sheet (class, key, theme, usage bars, test connection), info sheets, pickers. `PickerSheet` (opened from Home, Chat and Exercise) filters through `data/ChapterSearch.kt`: the chapter sheet matches **both** title text and the visible chapter number, so `4`, `12`, `#4`, `chapter 4`, `ch-4`, `unit 12` and `4th chapter` find that chapter; a numeric query is chapter-number-only (exact number first, then numbers starting with the typed digits, syllabus order) and never scans titles for digits, while text queries keep whole-word-before-substring ranking, root-locale lower-casing and diacritic folding. The subject sheet keeps plain substring matching. An unmatched query shows the same "No matches" empty state.
- Branding assets: the official penguin logo (cleaned 2048 source at `docs/assets/penguin-logo.svg`) is rasterised into the adaptive launcher foreground (`drawable-xxxhdpi/ic_launcher_foreground.png`, artwork at 0.8× scale centred, backdrop `#D6E2EC`, no monochrome layer), legacy PNG mipmaps with circle-cropped rounds, and the About header badge (`penguin_logo_badge.png`, shown at 96 dp inside a 112 dp `RoundedCornerShape(26.dp)` frame — concentric with the artwork plate's ~17% corner radius; `AppLogoFrameRadius` in `AboutScreen.kt`). The transparent `penguin_nobg.xml` cutout remains the fallback inside `PenguinEmptyState`'s circle plate and the Lottie stages (D-057).

---

## 6. End-to-End Data Flows

### 6.1 Answer request
```
ChatScreen (draft + Send)
  → AppViewModel.onEvent(Send) / send()
  → guards + cooldown → ensureSession() → Room-backed sessions state
  → streamReply(): RequestSnapshot{tool=ANSWER, query, subject, chapter, image, last 6 turns}
  → RealStreamingFacade.streamAnswer
      gateTool → providerConfig (Remote Config) → GeminiClient + RetrievalEngine
      validateToolRequest → Phase(UNDERSTANDING)
      [image] gateVision → describeImage (Gemini vision, 1×) → Phase(READING_IMAGE)
      parseQuestions (≤10, caps) → Phase(SEARCHING_TEXTBOOK)
      for each question: RetrievalEngine.retrieve
          GeminiClient.embedQuery → normalize → SupabaseClient.matchUnits (RPC match_units)
          → dedupe → rank → ensureConceptMix → citations u1…uK
      AnswerMaker.streamCombined → GeminiClient.streamText (SSE)
      Phase(DRAFTING) → Delta* → Completed(answeredText + citations)
  → ViewModel: StringBuilder + 16 ms allocation-safe gate → settle(COMPLETE, citations) → Room save
  → UI: AiRichText renders markdown+LaTeX, source-index links tappable
```

### 6.2 Exercise request
```
ExerciseScreen (Generate)
  → AppViewModel.generate() → facade.streamExercise
  → validate (chapter required) → Phase(UNDERSTANDING) → Phase(SEARCHING_TEXTBOOK)
  → RetrievalEngine.selectChapterUnits (PostgREST units read, deterministic round-robin)
  → Phase(DRAFTING) → ExerciseMaker.streamExercise → Delta* → Completed
  → settle text → persist exercise + exerciseStatus
```

### 6.3 Buddy turn
```
ChatScreen(tool=BUDDY) → send() → streamReply()
  → realFacade.setBuddyState(buddyStateFor(sessionId))
  → facade.streamTurn: validate → Phase(UNDERSTANDING) → [vision] → Phase(SEARCHING_TEXTBOOK)
  → LearnerBuddy.streamTurn: retrieval (or query-only on topic switch) → Phase(DRAFTING)
  → Delta* → Completed → facade.buddyState updated → ViewModel persists toSnapshotJson()
```

### 6.4 Boot
```
MainActivity → AppViewModel.init → boot()
  PrefsStore.snapshot → key migration (Keystore) → validate filters
  → SessionRepository.sessionsByTool().first() → ImageStore GC (IO)
  → restore BuddyState per buddy session → emit AppUiState
  → launch remoteConfig.refresh(FirebaseRemoteFetcher)
  → usageTracker.usage.collect → AppUiState.dailyUsage
```

### 6.5 Settings / key save
```
SettingsSheet input → UiEvent.SetApiKey
  → AppUiState.apiKey + keySaveState=Saving (memory)
  → 300 ms debounce → CredentialStore.saveKey (Keystore, AES via androidx.security)
  → keySaveState=Saved/Failed; blank input clears immediately and resets Idle
  → showKey forced false on load
```

---

## 7. Technology Stack

| Area | Choice | Version |
|---|---|---|
| Language | Kotlin | 2.4.20 (AGP 9.4.1 pins 2.2.10; the newer KGP is added on the buildscript classpath) |
| Build | Gradle / AGP / KSP | 9.6.0 / 9.4.1 / 2.3.14 |
| JDK | OpenJDK | 17 (source/target compatibility 11 + core library desugaring) |
| UI | Jetpack Compose + Material 3 | Compose BOM 2026.06.01 (ui 1.11.4, material3 1.4.0) |
| Navigation | navigation-compose | 2.8.5 |
| State | ViewModel + StateFlow | lifecycle 2.11.0 (runtime-compose explicit; coroutines 1.11.0, activity-compose 1.13.0, core-ktx 1.19.1) |
| Persistence | Room (KSP) | 2.7.0, schema v6 |
| Prefs | DataStore Preferences | 1.1.1 |
| HTTP | OkHttp | 4.12.0 |
| JSON | kotlinx-serialization-json | 1.9.0 |
| Images | Coil 3 | 3.0.4 |
| Secrets | androidx.security-crypto | 1.0.0 |
| Remote config | Firebase Remote Config (BOM) | 33.7.0 |
| Markdown | `com.mikepenz:multiplatform-markdown-renderer-m3-android` | 0.40.2 |
| LaTeX | `io.github.huarangmeng:latex-{base,parser,renderer}` | 1.5.5-kt2.1.0 |
| SVG | `hu.oandras.ksvg:ksvg` + `filtering` + `compose` | 1.0.0-beta03 |
| Animation | Lottie (Home + Chat no-subject + Chat subject-selected + Exercise no-subject + Exercise subject-selected + splash dotLottie) | 6.6.0 |
| Tests | JUnit4 (+ Room migration testing, Compose UI test) | junit 4.13.2 |
| SDK | minSdk 26, target/compile 37 | — |
| Version | versionCode 2, versionName "1.1.0" | — |

**External services:** Google Gemini API (generation + vision + embeddings; user's own key) and Supabase (Postgres + PostgREST + RPC; public anon key from `local.properties`).

---

## 8. Database and Data Architecture

**Room database:** file `penguiniq.db`, `AppDatabase` version **7**, `exportSchema = true`, schemas committed in `app/schemas/com.penguiniq.ai.ui.state.AppDatabase/`.

### Tables

`sessions`
| Column | Type | Notes |
|---|---|---|
| `id` | TEXT PK | session id |
| `tool` | TEXT | `answer` / `exercise` / `buddy` |
| `title` | TEXT | truncation title or AI title |
| `ts` | INTEGER | epoch ms, sort key |
| `subject` | TEXT | subject name |
| `chapter` | TEXT? | null = All chapters |
| `exercise` | TEXT | exercise content (own column, not a message) |
| `buddyState` | TEXT? | JSON snapshot (v2) |
| `exerciseStatus` | INTEGER | `MessageStatus` ordinal (v4) |

`messages` (composite PK `sessionId` + `idx`)
| Column | Type | Notes |
|---|---|---|
| `sessionId`, `idx` | PK | order within session |
| `role` | TEXT | `user` / `ai` |
| `text` | TEXT | markdown+LaTeX body |
| `imageName`, `imageUri` | TEXT? | **file paths**, never blobs |
| `status` | INTEGER | 0 COMPLETE, 1 INTERRUPTED, 2 ERROR (v3) |
| `error` | TEXT? | persisted failure string (v5) |
| `citationsJson` | TEXT? | JSON `List<Citation>` (v6) |

### Migration history (all non-destructive)
| Ver | Migration | Change |
|---|---|---|
| 1→2 | `MIGRATION_1_2` | `sessions.buddyState` |
| 2→3 | `MIGRATION_2_3` | `messages.status` |
| 3→4 | `MIGRATION_3_4` | `sessions.exerciseStatus` |
| 4→5 | `MIGRATION_4_5` | `messages.error` |
| 5→6 | `MIGRATION_5_6` | `messages.citationsJson` |

**Hard rule:** `fallbackToDestructiveMigration()` is forbidden — it wipes student history. Procedure: `DATABASE_MIGRATION_GUIDE.md`. Runtime migration tests exist for 4→5 and 5→6 (`app/src/androidTest/`), and schema JSONs 1 and 3 are intentionally absent (documented in `SessionRepository.kt`, never fabricated).

### DataStore
- `penguiniq` (via `PrefsStore`): class, theme, tool, subject, chapter, buddy mode, active ids, `splashSeen`, draft, provider id, `keyMigrated`, legacy key (only until migrated), `setupSkipped`, one-time UX flags (`firstAnswerCardSeen`, `coachFilterSeen`, `coachExerciseSeen`, `coachBuddySeen`), update-announcement markers (`updateSeenVersionCode` legacy + compatibility-written, `updateSnoozedVersionCode`, `updateSnoozeUntilMs`).
- `penguiniq_usage`: PT date + generation/embedding counters.
- App-private files: attached images (`filesDir/attachments`) and `remote_config/lkg.json`.

---

## 9. API and External Integrations

### 9.1 Gemini (direct REST, user key)
| Action | Endpoint | Notes |
|---|---|---|
| Embed query | `POST {baseUrl}/v1beta/models/gemini-embedding-2:embedContent` | normalize to unit length; fixed model |
| Generate (non-stream) | `POST {baseUrl}/v1beta/models/{model}:generateContent` | titles, vision |
| Generate (stream) | `POST {baseUrl}/v1beta/models/{model}:streamGenerateContent?alt=sse` | SSE deltas; usage is counted once per real call at the call site |
| Vision | `:generateContent` with inline image part | one call per request |

Requests send `x-goog-api-key`. Generation runs through the Gemini waterfall (`net/GeminiClient.kt`): primary `gemini-helium`, then `gemini-4-hydrogen`, `gemini-3.8-flash`, `gemini-3.6-flash`, floor `gemini-3.5-flash-lite` (Remote Config `fallbackModels`, schema v3). Failover is pre-first-token only; embeddings never waterfall. Thinking is forced OFF per model (Helium/3.6/Flash-Lite `thinkingLevel=MINIMAL`; Hydrogen/3.8 `thinkingBudget=0`; Gemma keeps lowercase `minimal` for titles). Errors map to typed failures; `Retry-After` is honoured. Vision (`analyzeImage`) uses the same generation chain. Usage counts every real HTTP attempt against the candidate pool that made it (retries/failovers included; health-skipped models make no request and count nothing). Settings waterfall mode shows only per-model RPD rows and sums positive remainders for the combined budget (the legacy aggregate row is single-model only). Each settled AI reply stores its answering model (`messages.modelId`, Room v7) and each exercise stores `sessions.exerciseModelId`; the footer meta row shows it as a tiny inline label in the existing row, never as an extra block.
- Buddy output language is guarded in code (`buddyResponseLanguageRule` in `net/ToolsEngine.kt`): the selected language is stated as a whole-reply requirement in `buddyVariables` right after the `language:` line and again after the textbook units, forbidding verbatim copying of unit wording (prompt assets unchanged; provider-neutral).

### 9.2 Supabase (public anon key, read-only)
| Call | Shape |
|---|---|
| `chapters` read | `GET /rest/v1/chapters?select=class,subject_code,chapter_no,chapter_title,n_units&…` |
| `match_units` RPC | `POST /rest/v1/rpc/match_units` with `{query_embedding, match_count, filter_class, filter_subject, filter_chapter:null}` |
| `units` read (exercise) | `GET /rest/v1/units?select=…&class=eq.11&subject_code=eq.…&chapter_no=eq.…` |

Config comes from `BuildConfig.SUPABASE_URL` / `SUPABASE_ANON_KEY` (generated from gitignored `local.properties`). Missing config → typed `MissingConfig`/validation failure; the client refuses to send. RLS denial maps to `SupabaseRlsDenied`. There is deliberately **no** Supabase auth, no writes, no service-role key.

### 9.3 Firebase Remote Config
- Parameter: `penguiniq_config_v1`; fetch timeout 8 s, 3 attempts, LKG cache ≤24 h.
- Payload schema v3 (`WirePayload`, Gemini waterfall `fallbackModels` + per-model quota) validated before activation; secret material, private hosts, and unknown protocols are rejected.
- Prompt keys are versioned and required: `answer_prompt_v3`, `buddy_prompt_v3`, `exercise_prompt_v3` (bundled `configVersion = "bundled-v3"`). A payload still carrying the v2 keys fails validation, so the app safely falls back to the bundled v3 prompts until the config is regenerated with `scripts/generate_firebase_config.py`.

### 9.4 Rate limits / quotas (as encoded)
- Free-tier display limits: waterfall top models 20 RPD each (owner AI Studio dashboard, 2026-12-21), Flash-Lite floor 500 generation RPD, embeddings 1000 RPD; all reset at Pacific midnight and are shown to students in Indian Standard Time (IST, Asia/Kolkata). Per-model health (`net/ModelHealth.kt`) skips exhausted (429 RPD, until PT midnight), busy (503, 10-min cooldown) and missing (404, 24h) models, scoped by API-key hash. Streaming first-token deadline is 15s per candidate; no model switch ever happens after a delta.
- App-side: 1 s send cooldown, 10-question cap, 3 MB image cap, 600 s total call timeout (30K-token streams).

---

## 10. Business Logic and Important Algorithms

1. **Question parsing** (`net/MultiQuestion.kt`): detects `1.` / `1)` / `Q1` markers; requires ≥2 marked lines or a question signal to split; caps 10 questions / 2000 chars each / 12000 total; short intros (<40 chars) are treated as preamble; produces `ParseNote.LimitApplied`.
2. **Chapter mapping** (`net/ChapterMapping.kt`): UI stores the chapter *title*; the engine takes 1-based index (`Syllabus` list order). Chapter is a **boost only** — retrieval is never hard-filtered by chapter, so a wrongly-picked chapter still finds the right unit.
3. **Hybrid ranking**: weights 0.70/0.20/0.05/0.10 (cosine/keyword/type/chapter), deterministic tie-breaks, concept-mix guarantee of ≥2 concepts in the final 6.
4. **Exercise selection**: no embeddings; type priority concept>example>table>diagram>note; quality signals (definition/formula/derivation/numbers/theorem); round-robin across sections; budget `min(eligible, max(25, floor(sections × 0.90)))`.
5. **Streaming renderer**: freeze settled blocks, rebuild only the active suffix, fence/table/`$$`-aware splitting, measured math routing, instant full-opacity appearance (no fade-in), 16 ms allocation-safe ViewModel gate / per-vsync sampling with bounded tail fallback.
6. **Phase display**: FIFO queue, adjacent duplicates collapsed, 650 ms minimum dwell, cleared on first delta/terminal; TalkBack-announced politely.
7. **Usage accounting**: pure `UsageCalculator` state machine; PT rollover and clock-backwards safe; increment only at real HTTP call sites.
8. **Buddy continuity**: topic + anchors + recent turns; topic switch or stale anchor → query-only turn; state committed only on success.

---

## 11. Configuration and Environment

**Secrets (never committed, never logged):** `local.properties` holds `SUPABASE_URL` and `SUPABASE_ANON_KEY` (injected as BuildConfig fields). `app/google-services.json` is gitignored. The *user's* Gemini key is entered in-app and stored in the Keystore; it is not part of the build.

**Commands (from repo root):**
```bash
./gradlew :app:assembleDebug          # build debug APK
./gradlew :app:testDebugUnitTest      # 58 JVM test files, 684 tests
./gradlew :app:connectedDebugAndroidTest   # instrumented (needs device/emulator)
./gradlew :app:installDebug           # install on connected device
./gradlew :app:assembleRelease        # release (R8-optimized, unsigned output)
python3 scripts/generate_firebase_config.py   # regenerate Remote Config JSON
python3 scripts/validate-memory.py            # validate memory docs
```
- Gradle configuration cache is enabled (`gradle.properties`); `android.disallowKotlinSourceSets=false` is required for KSP under AGP 9.
- Unit tests run on JVM (no device). Instrumented tests require a device (wireless ADB is used in practice).
- `app/src/main/keepRules/rules.keep` exists but no custom R8 rules are defined yet.

**Runtime requirements:** Android 8.0+ (minSdk 26), internet, a valid Gemini API key, and (for grounded answers) reachable Supabase + Remote Config. Without them the app still boots and shows typed, friendly errors.

---

## 12. Security Architecture

- **Secret management:** the user's API key lives in `EncryptedSharedPreferences`-style Keystore storage (`KeystoreCredentialStore`); the legacy plaintext value is migrated with a safe non-destructive path (`migrateLegacyKey`) and only cleared after a verified secure write. Format validation: `isValidApiKeyFormat` (length ≤ 512, shape check).
- **Key exposure:** `AppUiState.apiKey` is a memory-only display value; `showKey` is forced false on load; the UI masks it by default.
- **No secrets in config:** `WirePayload` validation rejects payloads containing secret material; provider URLs must be HTTPS and non-private/local hosts.
- **Logging:** `DiagnosticLog` compiles to nothing in release (`BuildConfig.DEBUG`); messages are redacted (codes/stages/status only — no keys, prompts, bodies, or images).
- **Untrusted input:** image bytes are MIME-detected and size-capped; EXIF orientation is parsed defensively; JSON decoding is lenient-on-unknown but strict on shape, with corrupt → null fallbacks (citations, Buddy snapshot).
- **Data scope:** Supabase uses a public anon key with RLS and read-only access; there is no user authentication, no user content upload, and no analytics dependency is declared in `app/build.gradle.kts` (only `firebase-config`).
- **Backup:** `allowBackup=true` with explicit `backup_rules.xml` / `data_extraction_rules.xml`; chat history is in Room and may be included by those rules — review before storing anything sensitive.
- **Trust boundary:** the model provider is untrusted output. Generated markdown is rendered as text/content (no HTML/JS execution), math is rendered by a local parser, and SVG documents pass a strict allowlist sanitiser **twice** (extraction + inside the renderer) with `isInternalEntitiesEnabled = false`, `externalFileResolver = null`, and a logger that discards output. Unsupported or hostile documents degrade to a friendly card — never a crash, a network fetch, or a logcat leak.

---

## 13. Error Handling and Reliability

- **Single typed error language** (`NetworkFailure`) across transport → engines → facade → ViewModel → UI.
- **Terminal guarantee:** every stream path emits exactly one of Completed/Failed/Cancelled; missing terminal becomes `EmptyGeneration`.
- **Flow exception transparency:** the ViewModel never throws inside `collect` on a terminal event; it records the failure and calls `markError` after the flow closes.
- **Draft preservation:** any non-cancelled failure restores the composer text + attachment so the student can retry or edit.
- **Partial results:** interrupted streams persist as `MessageStatus.INTERRUPTED` (kill/New Chat/Stop) and stay visible.
- **Persistence safety:** error text and citations are persisted; abrupt-death pending bubbles are pruned on save.
- **Remote config degradation:** bundled defaults → LKG cache → fetch; any failure keeps the previous payload (never blocks first render).
- **Fail-closed gates (F-01):** a cached/fetched payload whose `minAppVersionCode` exceeds the installed app never activates; a missing or `enabled=false` provider fails before any HTTP call; `retrievalEnabled=false` blocks Answer/Exercise with `UnsupportedProviderCapability` instead of generating without textbook context.
- **Images:** unreadable/oversized/unsupported → typed failures with friendly copy; orphaned files are garbage-collected on boot.
- **Retry policy:** only pre-delta retryable failures retry; after the first token, retrying would duplicate output, so it is not attempted.

---

## 14. Performance and Resource Management

- **Streaming cost control:** 16 ms latest-wins state gate (checked before allocation), per-vsync render sampling, append-only settled-block cache, bounded active-tail fallback (6k heavy / 12k plain), stable keys, no layout animation, bottom-anchored follow that releases on a real manual drag.
- **Allocation discipline:** `StringBuilder` accumulation for chat + exercise, indexed list mutation in the patch path (one copy per layer), terminal text converted once.
- **Network:** 2 MiB response cap, 30 s read timeout, single shared OkHttp client, no per-token network calls (SSE stream only).
- **Memory:** attached images downscaled to ≤1280 px and stored as files; copies run on `Dispatchers.IO` and the non-decodable fallback is capped at 3 MiB; math measurement results are cached per settled block.
- **Battery/background:** no workers, no polling; the only background work is the one-shot Remote Config refresh, image GC, and the optional title call.
- **Quota awareness:** usage counters visible to the student; title generation is off the main quota.
- **SVG cost control:** diagrams are extracted inline (one pass over each segment); the entire preparation pipeline (sanitise, quality polish, SHA-256 cache key, KSVG parse and a one-time scene prewarm) runs on `Dispatchers.Default` with a 1.2 s XML-parse timeout, and parsed documents are cached by SHA-256 (24 entries). Only the finished result returns to the UI. Each document owns a `KSVGDrawable` whose scene is built once, so every scroll/fullscreen frame only updates the viewport and replays the cached tree. Debug-device measurement (TB336FU): old per-frame `renderToCanvas` first draw **42.15 ms**; after the drawable/prewarm fix main-thread first draw **1.92 ms**, later **1.65 ms** (parse incl. prewarm **173.87 ms**, off-main).
- **Known bottleneck:** active-tail scan/split remains linear in active length within the 6k/12k caps; it is not a fully incremental lexer yet (KI-09). Owner QA confirmed smooth scrolling around SVG diagrams on 2026-11-28.

---

## 15. Testing Architecture

- **JVM unit tests (60 files, 722 tests at last run, 12 skipped)** in `app/src/test/java/com/penguiniq/ai/`, organised by development phase (`Phase3RemoteConfigTest`, `Phase5RetrievalTest`, `Phase11RRoutingTest`, …) plus focused suites for streaming/scroll (`StreamingPatchGateTest`, `StreamingRenderCacheTest`, `RendererPerformanceTest`), rendering (`StreamingRenderPolishTest`, `MarkdownStreamingLexerTest`, `MathMeasureTest`), diagrams (`SvgBlocksTest`, `SvgQualityTest`, `SvgParseTest`, `DiagramSubjectFixturesTest`, `PromptDiagramTest`, `DiagramRequestTest`), state (`StateFoundationTest`, `PhaseQueueTest`), and pure logic (`UsageCalculatorTest`, `PromptContractTest`, `MultiQuestion` cases).
- **Contract tests:** `PromptContractTest` verifies the shared prompt contract section is present and byte-identical across the three assets; `PromptDiagramTest` runs every worked SVG example through the real sanitiser + KSVG parser (so the prompts can never teach a format the app cannot draw); prompt integrity is additionally enforced at runtime by SHA-256 comparison in `validateWirePayload`. The prompt directory is declared as a `Test` task input so an asset-only edit re-runs the suite. `Phase1ContractsTest` pins domain contracts; `PenguinTokenTest` pins design tokens.
- **Live tests are opt-in/skipped** by default (`Phase4LiveTransportTest`, `Phase5LiveRetrievalTest`, `Phase6LiveToolsTest`) — they need real keys and are excluded from the normal green run.
- **Instrumented tests (9 classes):** `GoldenPathTest` (smoke), `Migration4To5Test`, `Migration5To6Test`, `Migration6To7Test` (Room `MigrationTestHelper` with committed schema JSONs), `ExampleInstrumentedTest`, `DiagramRenderTest` (8 cases: ink is actually drawn, dense gradient/clipPath/`<use>` document, aspect-ratio letterboxing, ordering, pending/invalid cards, full-screen tap), `ChatLottieParseTest` (repacked dotLottie parses to 21/14 layers and the expected timeline), `ChatLottieRenderTest` (rasterises both Chat assets at frames 0/30/60/120; asserts >20,000 visible pixels and >5,000 in the subject character region), and `ExerciseLottieRenderTest` (rasterises both Exercise assets at the same frames; asserts >20,000 visible pixels and >20,000 in the character region).
- **Known coverage gaps:** no Compose screenshot tests, no end-to-end test through the real Gemini/Supabase stack in CI, no automated performance regression test.

---

## 16. Development Guidelines (project-specific conventions)

- **Layering:** `ui` → `state` → `net`/`data`. Never let `net/` import UI or Compose. Never call network from a composable.
- **State:** mutate only via `_uiState.update { copy(...) }`; add derived helpers to `AppUiState` rather than recomputing in composables.
- **Comments:** the codebase documents *why* using phase/batch markers (e.g. `Phase 11R`, `Batch 5A (#17)`). Keep this convention — it links code to decisions.
- **Prompts are assets, not strings:** never inline prompt text in Kotlin; edit `assets/prompts/*.txt`, bump the version key, regenerate SHA-256/config JSON.
- **Provider details are config, not code:** base URLs/model ids come from `WireProvider`; only the embedding model is a constant.
- **Terminal events:** any new `Flow<GenerationEvent>` path must terminate exactly once, and the ViewModel must not throw inside `collect`.
- **Errors:** always produce a `NetworkFailure` subtype + `friendlyMessage` branch; never surface raw provider text.
- **Design tokens (Phase 2 "Ink & Ice"):** use `ui/theme/Dimens.kt` / `Color.kt` / `Type.kt` / `Shape.kt`; do not hardcode dp/colors (360×800 frame, 1 px = 1 dp). Dark page `#080D14`, card `#101923`, raised control `#16212E`; light page `#F4F7FA`, card white, high container `#EDF3F7`; primary glacier cyan, secondary warm amber, tertiary aurora violet, with explicit surface-container roles in both schemes. Typography slots are all Manrope-explicit (headings 26/32 Bold, body 16/27, labels tracked; Caveat accent 24/30). Shapes: 8/12/16/20/28 family, 16 buttons/fields/cards-small, 20 surfaces, 24 dialogs, 28 sheet top, 6 dp user-bubble bottom-end, pill 999. Rhythm: `ScreenPadding=20dp`, `CardPadding=20dp`, `CardGap=12dp`, `SectionGap=28dp`, `ButtonHeight=52dp`, `FieldMinHeight=56dp`. Shared motion constants live in `Dimens.kt` (`MotionFastMs`/`MotionStandardMs`/`MotionSwapMs`). Interactive targets are 48dp minimum; visual glyphs may stay smaller inside a 48dp hit area.
- **Naming:** `Penguin*` for shared UI components, `Phase*`/`Batch*` markers for historical notes, `Wire*` for config payload models, `*Entity`/`*Row` for persistence/wire shapes.
- **Tests:** pure logic goes in `net/` so it can be JVM-tested; new behaviour needs a test in the matching phase file.

---

## 17. Technical Constraints and Limitations

| Constraint | Detail |
|---|---|
| Platform | Android only, **minSdk 26** (KSVG requirement) with core-library desugaring for `java.time` |
| Class support | **Class 11 only**; Class 12 is visible but disabled ("Coming soon") |
| Language | Product copy is English; prompts support Hinglish for Buddy explanations and Answer Maker memory tricks |
| Retrieval | Depends on Supabase availability; chapter is a boost, not a filter |
| Embedding model | Fixed at `gemini-embedding-2`; changing it invalidates stored vectors |
| Quotas | Generation waterfall: top models 20 RPD each (dashboard-verified), Flash-Lite floor 500 RPD, embeddings 1000 RPD per PT day; reset shown in IST |
| Key required | Generation cannot run without a valid user key |
| Room | Version 7; destructive migration forbidden; schemas 1 and 3 are legitimately absent |
| Config | Remote Config is a *single* JSON parameter; schema is versioned and validated |
| Release build | `optimization { enable = true }` in `app/build.gradle.kts` — R8/resource shrinking run; signed via the gitignored root `key.properties`, which points at the production keystore kept outside the repo (`~/PenguinIQAI-signing/` with backup copies and `RECOVERY.txt`; alias `penguiniq-release`); without that file the output is unsigned `app-release-unsigned.apk` (D-060) |
| Version gate | Enforced in `RemoteConfigManager`: cached and fetched payloads whose `minAppVersionCode` exceeds the installed app never activate; the previous state is kept |
| Unemitted phases | `PhaseKey.RECALLING` and `FINALIZING` are declared but never emitted |
| SVG renderer | `hu.oandras.ksvg:ksvg:1.0.0-beta03` requires Kotlin 2.4 metadata and minSdk 26; a renderer swap must go through the `DiagramRenderer` interface |
| Diagram contract | Format is owned by the shared prompt contract (identical across all three assets, up to 3 diagrams per answered question and 1–4 stimuli per exercise set, 90 elements and 14000 chars each); the sanitiser allowlist must match it |
| Model output ceiling | `gemini-3.5-flash-lite` allows 65,536 output tokens; app caps are 30000 (Answer), 30000 (Buddy), 30000 (Exercise) |
| Diagram retry cost | at most one extra generation per answer, only when the student explicitly asked for a visual and none appeared; failure is silent |
| Dev-only code | `practice/PracticeBasics.kt`, `ui/components/ComponentGallery.kt`, `ui/theme/TokenGallery.kt` are preview-only sandboxes |
| Automation | No CI workflows, no ktlint/detekt; the local memory validator checks docs freshness/toolchain, and the optional pre-commit hook blocks stable-fact changes without `project-context.md` |

---

## 18. Glossary

| Term | Meaning |
|---|---|
| **RAG** | Retrieval-Augmented Generation: look up textbook units first, then generate from them |
| **Unit** | One chunk of textbook content (concept/example/table/diagram/note) with section + page metadata |
| **Citation** | The reference to a retrieved unit shown as a compact `[S1]` source-index link and opened in a detail sheet |
| **Facade** | `StreamingFacade` / `RealStreamingFacade`: the boundary between UI layer and network engines |
| **Snapshot (`RequestSnapshot`)** | Immutable per-send copy of everything a request needs, so later UI edits cannot alter it |
| **Phase** | A real pipeline step shown to the student ("Searching chapter 7 textbook…") |
| **Settled / active tail** | Streaming text is split into a frozen, already-parsed prefix and the still-changing tail |
| **Promoted math** | Inline formula that is too wide/tall, rendered as its own full-width scrollable line |
| **Concept mix** | Guarantee that at least 2 retrieved units are the `concept` type |
| **LKG** | Last Known Good: the cached Remote Config payload used when a fetch fails |
| **PT day** | Pacific Time calendar day; the reset boundary for Google's free-tier quotas |
| **Buddy state** | Per-session topic memory (topic, anchors, recent turns) stored as JSON |
| **RPD** | Requests Per Day (quota unit) |
| **INTERRUPTED / ERROR** | Persisted message states for abruptly-ended and failed AI replies |
| **SVG diagram** | A ```svg fenced block in model output, sanitised and rendered on-device as a vector card |
| **KSVG** | `hu.oandras.ksvg`: the Kotlin SVG parser/renderer used on-device (no network, no WebView) |
| **RenderBlock** | One ordered piece of a message: `Text`, `Diagram`, `DiagramOpen` (still streaming) or `DiagramInvalid` |
| **Diagram ordinal** | Per-message index of a diagram, used for stable Compose keys, test tags and TalkBack fallback labels |
| **Sanitiser** | Allowlist validator that rejects unsupported elements, scripts, external refs, `data:` URIs and oversized documents before parsing |

---

## 19. Related Documentation

| Document | Use it for |
|---|---|
| [`../AGENTS.md`](../AGENTS.md) | How an AI agent must work in this repo (operating manual, mandatory reading) |
| [`../instructions.md`](../instructions.md) | Original user-provided engineering requirements (preserved verbatim) |
| [`../.agent-memory/current-state.md`](../.agent-memory/current-state.md) | What is done / in progress / next |
| [`../.agent-memory/decisions.md`](../.agent-memory/decisions.md) | Why the architecture is the way it is |
| [`../.agent-memory/changelog.md`](../.agent-memory/changelog.md) | Chronological history of meaningful changes |
| [`../.agent-memory/known-issues.md`](../.agent-memory/known-issues.md) | Confirmed bugs and limitations |
| [`../.agent-memory/session-handoff.md`](../.agent-memory/session-handoff.md) | Exact continuation info for a new session |
| [`svg-diagram-spec.md`](svg-diagram-spec.md) | SVG pipeline, KSVG compatibility, sanitiser/quality rules, subject diagram expectations |
| [`../DATABASE_MIGRATION_GUIDE.md`](../DATABASE_MIGRATION_GUIDE.md) | Mandatory Room migration procedure |
| [`../ROADMAP.md`](../ROADMAP.md) | Android frontend roadmap / UI spec progress |
