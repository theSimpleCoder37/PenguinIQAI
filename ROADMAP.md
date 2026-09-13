# PenguinIQ AI — Android Frontend Roadmap (Source of Truth)

> **Ye file frontend build ki SINGLE SOURCE OF TRUTH hai.**
> Aadhaar: **`frontend.md`** (Complete Frontend Specification, Web → Kotlin + Jetpack Compose).
> Jahan doubt ho, **`frontend.md` final hai**, aur uske andar bhi **code wins** over
> screenshots/README (discrepancies `frontend.md` §18).
> Mock data ka aadhaar: **`data.js`** (mock syllabus, seed sessions, fake AI generators).
>
> Har micro-task complete hone par yahin `[ ] → [x]`, Progress Tracker, aur Change Log update hoga.
>
> **Last updated:** 2026-09-12
> **Spec version:** `frontend.md` + `data.js` (web prototype `penguiniq/` ka replication)

---

## 0. Project Snapshot

| Field | Value |
|---|---|
| App name | PenguinIQ AI |
| Audience | MSBSHSE (HSC) Class 11/12 Science students |
| Platform | Android, **Kotlin + Jetpack Compose**, Material3 |
| Package | `com.penguiniq.ai` |
| minSdk / targetSdk | 24 / 37 |
| Design base | Fixed **360×800** web frame; **1 px = 1 dp** |
| Aesthetics | Minimal, clean, premium — penguin theme, cold-navy neutrals |

---

## 1. Scope — FRONTEND ONLY (this pass)

**Abhi poora frontend/UI + saari UI-level functionality aur interactions banayenge.**
Koi real backend, Supabase, retrieval, ya Gemini API call NAHI hogi.

| IN scope (abhi) | OUT of scope (baad me) |
|---|---|
| Saare screens + navigation | Supabase integration |
| Design tokens (color/type/shape/dimens/fonts) | `match_units` retrieval |
| Overlays: drawer, sheets, pickers, dropdown, toast | Gemini embedding/generation |
| State machine + reducer + ViewModel | Real network / error surfacing |
| Persistence: DataStore + Room (device par) | Backend pipeline |
| **Mock AI** (data.js ke fake generators + streaming) | — |
| Exact copy strings, animations, timings | — |

**Principle:** Mock AI aur repository ko aise banayenge ki baad me real backend
**plug-and-play** ho jaaye — sirf repository/generator replace hoga, UI same rahega.

**Important:** Ye ek **existing web prototype ka 1:1 native rebuild** hai — hum kuch "design"
nahi kar rahe, **replicate** kar rahe hain (same UI + same behavior + same flow). Lekin jahan
web se better polish possible ho (spacing consistency, touch feel, ripple, accessibility),
wo karenge **bina visual parity tode**.

---

## 2. Golden Rules (build se pehle yaad rakho)

1. **Code wins** over any screenshot/README. `frontend.md` §18 discrepancies resolved —
   AI reply **flat** (no bubble), send button **code ka disabled logic**, storage `v2` +
   migration, fonts **bundled**, `--t-display` reserved (use mat karo), bubble radius **16**
   (spec 18 → token 16), sheet top **24** (spec 28 → token 24), koi hover nahi (sirf ripple).
2. **1 px = 1 dp**. Tokens: `S1..S6 = 4,8,12,16,24,32`, `R_SM..R_FULL = 8,12,16,24,999`.
3. **Theme = pure token swap.** Koi component theme-conditional nahi. `dynamicColor = false`.
4. **One reducer.** Saare events `sealed class UiEvent` → `fun onEvent(e)`. State ek
   `AppViewModel.uiState: StateFlow`.
5. **UI aur guard kabhi disagree na karein** — jo enabled flag UI dikhata hai, wahi handler
   mein guard bhi ho.
6. **Page chrome port NA karo** — bezel/shadow/stage/`palette.html`/`.devtest` app ka hissa
   nahi.
7. Chat history **device par** store hogi (Room). Ye backend nahi hai.
8. **Tabular/code exactness** — copy strings, hexes, timings, sizes `frontend.md`/`data.js`
   se **verbatim**.

---

## 3. Teaching Workflow (har micro-task par mandatory)

Har task ke liye 8 steps, isi order me, bina skip:

1. **Goal & What We'll Learn** — kya karenge, kya seekhenge, app me kaise help karega
2. **Concept Explanation** — What/Why/When/Where/How, simple Hindi + real-life analogy, NO CODE
3. **Syntax & Tools** — code ka line-by-line matlab (keyword, bracket, tag, property)
4. **Mini Practice** — chhota standalone dummy example pehle
5. **Implementation in Our App** — exact file path + code + block-by-block explanation
6. **Recap** — 3-4 lines: aaj kya samjha + kya banaya
7. **Understanding Check** — 1-3 sawaal + "apne shabdon me batao"
8. **Confirmation** — "Kya samajh aa gaya aur next par chalna hai? (Yes/No)"

### Rules
- Ye roadmap **task-level** hai. Jab kisi task par pahunchenge, usse **5–15 min ke
  micro-tasks** me todenge, aur har micro-task par 8-step workflow chalega.
- Ek baar me **sirf 1 micro-task**; explicit confirm se pehle next par nahi.
- **Zero assumption** — har technical term pehle simple Hindi me.
- **Teach first, code baad me.** Koi badi code dump nahi.
- **Why religiously** — har decision ka kaaran.
- **Error-aware** — error aaye to padhna/debug karna sikhao, sirf fix na karo.
- Learning > Speed. Progress har task ke baad isi file me update.

---

## 4. Target Architecture (frontend.md §16)

```
ui/
├── theme/        Color.kt · Theme.kt (PenguinDark/PenguinLight/ThemePref/PenguinIQTheme)
│                 Type.kt (Manrope/Caveat + caveatTitle slot) · Shape.kt · Dimens.kt
├── navigation/   AppNavHost.kt (routes + 200 ms fades)
├── components/   PenguinTopBar · ToolPill · FilterRow · SegmentedPill · UserBubble · AiText
│                 WaitingWords · InputBar · AttachChip · SessionRow · PickerSheet
│                 SettingsSheet · InfoSheet · Mascot
├── screens/      Splash · Home · Chat · Exercise · History
├── state/        AppViewModel · AppUiState · UiEvent · SessionRepository(Room) · PrefsStore(DataStore)
└── data/         Syllabus.kt (verbatim corpus) · MockAi.kt (waiting words + fake generators)
                  Models.kt (Session/Message/AttachImage/Tool/Screen enums)
```

- **Shared:** TopBar, FilterRow, pickers/sheets, bubbles, InputBar, SessionRow, WaitingWords, Toast.
- **Screen-local:** Home gate, Exercise pane/CTA, History card.

### Web → Compose mapping (frontend.md §15)
`.phone`→Scaffold/Preview 360×800 · `.screen`+nav→NavHost · TopBar→custom 64dp · `State.app`→
`AppViewModel.uiState` · `renderAll()`→recomposition · `onAction`→`onEvent` · localStorage v2→
DataStore+Room · theme swap→`MaterialTheme(colorScheme=…)` · pre-paint script→DataStore read in
splash VM · DropdownLayer→DropdownMenu+catcher · sheets→ModalBottomSheet · Drawer→
ModalNavigationDrawer · chat-scroll→LazyColumn+auto-scroll · UserBubble→`Row(End){Surface}` ·
AiMessage→flat `Text(annotated)` · InputBar→`Surface(24dp){Row{IconButton,BasicTextField,IconButton}}` ·
seg→SingleChoiceSegmentedButtonRow · Toast→SnackbarHost+Undo · Mascot→`Image(painterResource)` ·
patchStream→`Flow.collect`.

---

## 5. Screen & Navigation Map (frontend.md §1)

| Route | Web screen | Purpose | Chapter rule |
|---|---|---|---|
| `splash` | `#screen-splash` | Brand splash, 2.4 s + 250 ms fade | — |
| `home` | `#screen-home` | Gate / tool entry | — |
| `chat/{tool}` | `#screen-chat` | Answer Maker (`answer`) + Learner Buddy (`buddy`) | OPTIONAL (Whole-subject pseudo-item) |
| `exercise` | `#screen-exercise` | Exercise Maker | **MANDATORY** (no pseudo-item) |
| `history/{tool}` | `#screen-history` | Session list for one tool | — |

Overlays = **state booleans, routes nahi**: `drawerOpen`, `settingsOpen`,
`infoSheet ∈ {about,tutorial,help}`, `picker ∈ {subject,chapter}`, `dropdown ∈ {tool,class}`.
Nav model = screen-name stack (`push`, `replaceTop`, `goHome`).
Layer order (z): screens 0 < splash 5 < scrim 45 < drawer/sheets 50 < dropdown 60 < toast 70.

> **Splash clarification:** `frontend.md` splash ko route bhi kehta hai aur overlay (z5) bhi.
> **Decision:** Splash ko NavHost ka ek route (`splash`) banayenge jo default start destination
> hai aur 2.4 s baad `home` se replace hota hai. "Overlay" ka matlab sirf ye hai ki fade-out ke
> dauran home cross-fade ke liye compose ho chuka ho. Koi alag boolean overlay nahi.

---

## 6. Dependencies Plan (`gradle/libs.versions.toml`)

| Dependency | Kyun | Notes |
|---|---|---|
| `androidx.navigation:navigation-compose` | NavHost | routes + fade transitions |
| `androidx.datastore:datastore-preferences` | setup/theme/prefs | async, no ANR |
| `androidx.room:room-runtime` + `room-ktx` + **KSP compiler** | sessions/messages | KSP plugin chahiye |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | Flow/streaming | (compose me aata hai, explicit rakho) |
| `io.coil-kt:coil-compose` (ya `coil3`) | attached image render | content URI + file |
| `androidx.activity:activity-compose` | back handling, `enableEdgeToEdge` | already hai |
| `androidx.lifecycle:lifecycle-viewmodel-compose` | ViewModel in Compose | add |
| `androidx.compose.material:material-icons-extended` | AddComment/Search/Check etc. | add (agar needed) |
| Compose BOM / material3 / ui-tooling | base | already hai |

**KSP plugin** Kotlin version (`2.2.10`) se match karna zaroori.

---

## 7. Assets & Fonts

**Fonts workspace me:** `/home/rehan/AndroidStudioProjects/PenguinIQAI/fonts/`
(`manrope-400/500/600/700/800.woff2`, `caveat-600.woff2`).

⚠️ **Android `res/font/` only TTF/OTF support karta hai — WOFF2 nahi.** Steps:
1. WOFF2 → TTF convert (fontTools se). (Verified: sab valid TrueType hain.)
2. `app/src/main/res/font/` me lowercase names: `manrope_400.ttf` … `manrope_800.ttf`,
   `caveat_600.ttf`.
3. `Type.kt` me `FontFamily(Font(R.font.manrope_*, weight))`; fallback = system sans.
4. Optional: Downloadable Fonts (Google) as backup, par **bundled preferred** (offline).

**Icons:** 14 Material glyphs (frontend.md §10). `Mascot`: pehle vector (exact geometry §10),
baad me official PNG `R.drawable.penguin_iq` se swap.

**NOT port:** `palette.html`, `.devtest/`, page bezel/stage/shadow.

---

## 8. Phase-Wise Roadmap

> Har phase ke aakhir me **"Done jab:"** = acceptance criteria. Har task par pahunchke
> 5–15 min micro-tasks me todenge.

### Phase 0 — Setup & Environment
- [x] 0.1 Android Studio / SDK / Emulator concept (kya, kyun)
- [x] 0.2 Project structure samajhna (`app/`, `build.gradle.kts`, `AndroidManifest.xml`)
- [x] 0.3 App pehli baar Run karna (emulator/phone); 360×800 target yaad rakho
- [ ] 0.4 Gradle + `libs.versions.toml`; dependencies add (§6)
- [ ] 0.5 Compose `dynamicColor = false`; `@Preview(360, 800)` set karna
- [ ] 0.6 KSP plugin + Room/DataStore/Navigation deps compile ho jaayein

**Done jab:** app emulator pe khulti hai; saari dependencies resolve hoti hain.

### Phase 1 — Kotlin + Compose Foundation
- [ ] 1.1 Kotlin basics (`val/var`, functions, types)
- [ ] 1.2 Classes, `data class`, null-safety, `enum`, `sealed class`
- [ ] 1.3 Compose + `@Composable` / recomposition
- [ ] 1.4 `Column`, `Row`, `Box` (+ `Alignment`, `Arrangement`, `weight`)
- [ ] 1.5 `Modifier` (size, padding, background, border, clip, clickable)
- [ ] 1.6 Text, Button, Image, Icon, `Surface`
- [ ] 1.7 State (`remember`, `mutableStateOf`, `rememberSaveable`, `derivedStateOf`)
- [ ] 1.8 `LazyColumn` + `LazyListState` + `key`
- [ ] 1.9 `LaunchedEffect`, `rememberInfiniteTransition`, `animateFloatAsState`

**Done jab:** in concepts ka ek chhota practice composable chal jaaye.

### Phase 2 — Design Tokens / Penguin Design System (frontend.md §2)
- [ ] 2.1 `Dimens.kt` — S1..S6 + R_SM/R_MD/R_LG/R_XL/R_FULL
- [ ] 2.2 `Color.kt` — poora raw palette (§2.1, exact hexes)
- [ ] 2.3 `Theme.kt` — DARK scheme (§2.2 saare role slots + custom `userBubble`)
- [ ] 2.4 `Theme.kt` — LIGHT scheme; **light surface-container = pure #FFFFFF**
- [ ] 2.5 `ThemePref { light, dark, system }` + `PenguinIQTheme` (dynamicColor=false)
- [ ] 2.6 Scrim + inverse slots (inverseSurface/inverseOnSurface/inversePrimary), e0/e1/e2
- [ ] 2.7 Fonts: WOFF2 → TTF → `res/font/` → `Type.kt` Manrope slots + `caveatTitle`
      (Caveat 600); `--t-display` **reserved** (use nahi karna)
- [ ] 2.8 `Shape.kt` — shape tokens; bubble **16**, sheet top **24**
- [ ] 2.9 `Type.kt` — saare slots §2.3 (sizes/weights/line-heights exact)

**Done jab:** ek demo composable dono themes me exact hexes/type dikhaaye.

### Phase 3 — Domain Models + Mock Data (data.js)
- [ ] 3.1 `Models.kt` — `Session { id, tool, title, ts, subject, chapter, messages[], exercise }`,
      `Message { role: user|ai, text, image?, pending?, words? }`, `AttachImage { name, uri/path }`,
      `Tool { answer, exercise, buddy }`, `Screen`, `ThemePref`, `BuddyMode`
- [ ] 3.2 `Syllabus.kt` — verbatim corpus (Physics 14, Chemistry 16, Maths 1 9, Maths 2 9,
      Biology 16; chapter number = list order, display-only); Maths 2 title-cased, stray spaces trimmed
- [ ] 3.3 `MockAi.kt` — `WAITING_WORDS` (answer/buddy/exercise exact lists)
- [ ] 3.4 `waitWordsFor(tool, hasImage)` — image → `Reading the diagram...` first
- [ ] 3.5 `answerReplies[2]` + `buddyReplies.{simple,hinglish}[2]` verbatim (data.js)
- [ ] 3.6 `exerciseGen(sub, ch)` verbatim (5-q board pattern, marks 2/3/4/3/2 + 30-min footer)
- [ ] 3.7 `replyFor(tool, q, sub, ch, mode)` — `seed = q.length`, deterministic pick
- [ ] 3.8 `seedSessions()` — 13 sessions (5 answer, 4 exercise, 4 buddy) exact titles + relative ts
- [ ] 3.9 `titlize()` — collapse ws, trim, >30 → 30 + `...`, empty → `Image message`
- [ ] 3.10 `fmtDate` — Today / Yesterday / `d MMM` (en-IN)

**Done jab:** models compile + mock functions unit-test me expected strings dein.

### Phase 4 — Navigation & App Shell (frontend.md §1, §9, §15)
- [ ] 4.1 Navigation-Compose; routes splash/home/chat/{tool}/exercise/history/{tool}
- [ ] 4.2 `AppNavHost` — 200 ms fade in/out; splash start destination
- [ ] 4.3 Root shell stacking order: screens < splash < scrim < drawer/sheets < dropdown < toast
- [ ] 4.4 Overlay state booleans in `AppUiState`
- [ ] 4.5 `enableEdgeToEdge` + insets handling (imePadding for keyboard)

**Done jab:** routes ke beech navigate ho sake; overlays stack sahi.

### Phase 5 — State & Persistence Foundation (frontend.md §7, §8)
- [ ] 5.1 nav stack (`push`/`replaceTop`/`goHome`)
- [ ] 5.2 `AppUiState` — saare §8 fields (persisted vs transient clearly)
- [ ] 5.3 `UiEvent` sealed class — §7 ke saare actions
- [ ] 5.4 `AppViewModel` + single `onEvent` reducer skeleton
- [ ] 5.5 `PrefsStore` (DataStore) — setup.klass, setup.apiKey, themePref, tool, subject,
      chapter, buddyMode
- [ ] 5.6 `SessionRepository` (Room) — sessions/messages; **images = file path** (recommended),
      not dataUrl blob
- [ ] 5.7 First-launch seeds (`seedSessions()`)
- [ ] 5.8 v1→v2 migration rule (setup/prefs/tool/subject-valid/chapter-valid rakho; sessions reseed)
- [ ] 5.9 `isSetup()` = `klass != null && apiKey.trim() != ""`
- [ ] 5.10 `AppUiState` immutable + `StateFlow` update pattern

**Done jab:** process death ke baad persisted fields wapas aayein; seeds ek baar banein.

### Phase 6 — Shared Components (frontend.md §4, §5, §6, §10)
- [ ] 6.1 `PenguinTopBar` (64 dp): left Menu/Back/48dp spacer · center pill/title/empty ·
      right NewChat+Settings else spacer; IconButtons 48×48
- [ ] 6.2 `ToolPill` (min-w 116, h 40, radius full, border outline, ArrowDropDown 18)
- [ ] 6.3 IconButton variants + disabled opacity .38 + pressed=ripple
- [ ] 6.4 `.btn-primary` (48, r12, disabled .45) & `.btn-tertiary` block (h52, label swap
      "Generating...") & `.btn-outline` (defined/unused)
- [ ] 6.5 `.dd-btn` (h44, r12, flex-1, ArrowDropDown, disabled .45) — FilterRow base
- [ ] 6.6 `SegmentedPill` (min-h 36, secondary selected; Simple/Hinglish + Theme)
- [ ] 6.7 `SessionRow` + `.history-row` (pressed surface-variant, hairline divider)
- [ ] 6.8 Icon set (14 icons §10) correct 24/18 sizes & tints (send/check/headings primary)
- [ ] 6.9 `WaitingWords` composable (AnimatedContent, 480 ms fade)
- [ ] 6.10 `UserBubble` (r16, userBubble, e1, padding 12/16, 82% max, image 180 r12 `cover`)
- [ ] 6.11 `AiText` (flat, `t-ai-body` 16/26, pre-wrap, `Refer...` primary bold via
      `buildAnnotatedString`)
- [ ] 6.12 `AttachChip` (32 thumb r8, name label-small muted max-w132 ellipsis, close)

**Done jab:** components ka preview gallery dono themes me exact dikhe.

### Phase 7 — Overlays (frontend.md §3.6–3.11, §5, §9)
- [ ] 7.1 `ModalNavigationDrawer` — 296 dp, inset 8, r24, e2, bg `--bg`; header +
      per-tool last-3 + headings→history + footer About/Tutorial/Help; 250 ms
      cubic-bezier(.2,0,0,1); empty "No sessions yet"
- [ ] 7.2 `SettingsSheet` — Class dd (**anchored inside sheet**, scope = sheet host;
      12th disabled + "coming soon"), API key field (mask/eye, focus border primary),
      Theme segment (default System, live OS follow), key link → external browser;
      max-h 78%, top r24; persist-on-change, no save button
- [ ] 7.3 `PickerSheet` (Subject/Chapter) — search + conditional Clear, live filter (focus/
      caret preserved), numbered chapters, Whole-subject pseudo-item (non-exercise),
      tick+primary selected, `No matches for “q”`; subject pick resets chapter
- [ ] 7.4 `InfoSheet` (About/Tutorial/Help) — exact copy §3.9 / data.js
- [ ] 7.5 `DropdownMenu` (tool + class) — min-w 168, r16, e2; enter 150 ms fade+scale .95;
      anchored bottom+4, centered, clamped [8, 360−w−8]; outside tap dismiss; re-tap toggles
- [ ] 7.6 Toast/Snackbar — inverse tokens, bottom 88 dp, min-h 48, r12; 250 ms in, 3 s out;
      optional Undo; `liveRegion` semantics
- [ ] 7.7 Scrim tap → closes drawer AND all sheets

**Done jab:** saare overlays open/close + dismiss + scrim + anchored dropdown sahi.

### Phase 8 — Splash Screen (frontend.md §3.1, §9, §10)
- [ ] 8.1 `Mascot` vector (exact geometry §10: body/flippers/feet/beak/belly/eyes/book/shadow)
- [ ] 8.2 Layout: centered Column, Mascot 160×160 + Caveat tagline "curious minds, clear answers"
- [ ] 8.3 Entry animation: alpha 0→1 + scale .92→1, 500 ms ease-out
- [ ] 8.4 Idle bob: translateY 0→−6→0 + shadow scaleX 1→.94→1, 1800 ms ∞ (only infinite anim)
- [ ] 8.5 Timing: hold 2400 ms → 250 ms crossfade to home; taps ignored during splash
- [ ] 8.6 Theme pre-applied (DataStore read before first paint; no flash)
- [ ] 8.7 Splash ke dauran `open-drawer`/`open-settings` blocked

**Done jab:** app khulte hi splash → home smooth; theme flash nahi.

### Phase 9 — Home Screen (frontend.md §3.2)
- [ ] 9.1 Layout: TopBar (Menu, center pill OR spacer, Settings) + centered gate text
- [ ] 9.2 Not-setup: pill absent + gate "Please select your class and add your Gemini API key"
      + inline `[Settings]` link
- [ ] 9.3 Setup: pill label "Select" + gate "Select a tool from above"
- [ ] 9.4 Reactive unlock: sheet me key type karte hi home flip ho jaaye (`isSetup()`)

**Done jab:** dono gate states + reactive unlock + Settings link kaam kare.

### Phase 10 — FilterRow + Picker Flow (frontend.md §3.3, §3.8)
- [ ] 10.1 FilterRow: Subject dd always; Chapter dd disabled (.45) until subject
- [ ] 10.2 Subject/Chapter picker open/close + selection (subject pick → chapter=null)
- [ ] 10.3 Whole-subject pseudo-item only when tool != exercise

**Done jab:** subject/chapter selection flow + disabled states exact.

### Phase 11 — Chat Screen — Answer Maker + Learner Buddy (frontend.md §3.3)
- [ ] 11.1 Layout: TopBar + FilterRow + (buddy) ModeToggle + chat-scroll + InputBar
- [ ] 11.2 Empty-state copy (4 variants, exact) per tool/subject state
- [ ] 11.3 `UserBubble` render (r16, e1, 82%, image 180 `cover` above text)
- [ ] 11.4 `AiText` flat render + `Refer...` tint
- [ ] 11.5 `InputBar`: capsule min-h 56, r24, surface-container, border outline, e1;
      Attach + `BasicTextField` (`rememberSaveable`, caret preserved) + Send(primary);
      placeholder "Ask anything..."; Enter=send
- [ ] 11.6 `AttachChip` above bar; close clears
- [ ] 11.7 Send guard: `subject!=null && !streaming && (draft.isNotBlank() || attached!=null)`
- [ ] 11.8 NewChat icon disabled when screen blank (`derivedStateOf`)
- [ ] 11.9 Buddy `ModeToggle`: Simple English | Hinglish, secondary selected, persists,
      future replies only
- [ ] 11.10 Waiting words rotate 480 ms (image → "Reading the diagram..." first)
- [ ] 11.11 Streaming: TTFT 1200 ms → 1–2 chars / 15–25 ms via `Flow`, caret ▎
      (on-surface-muted), auto-scroll, persist on finish; `viewModelScope.launch` job
- [ ] 11.12 Attach flow: `PickVisualMedia` (image/* only; minSdk24 fallback), URI → copy to
      app storage → name extract; non-image ignored

**Done jab:** dono tools poora conversation flow mock AI se chalaayein.

### Phase 12 — Exercise Maker Screen (frontend.md §3.4)
- [ ] 12.1 Layout: TopBar + FilterRow (chapter required) + exercise-scroll + CTA
- [ ] 12.2 Staged empty copy (3 variants, exact)
- [ ] 12.3 CTA: full-width tertiary h52, label "Generate Exercise"/"Generating...",
      disabled unless `subject && chapter && !streaming`
- [ ] 12.4 Session reuse only if subject+chapter match; else new (`Exercise — <chapter>`)
- [ ] 12.5 Flat AI pane render / waiting words

**Done jab:** generate flow + staged copy + session keying sahi.

### Phase 13 — History Screen (frontend.md §3.5)
- [ ] 13.1 TopBar: Back(→goHome) + title "<Tool Label> (History)"
- [ ] 13.2 Card r24 surface-container e1; rows min-h 64, title `t-body-medium` + date
      `t-label-small` muted; hairline dividers; pressed surface-variant
- [ ] 13.3 Sorted desc; empty "No sessions yet"
- [ ] 13.4 Row tap = `resume(tool,id)` → tool+session+subject/chapter restore, close overlays,
      push screen, save

**Done jab:** history list + resume exactly restore kare.

### Phase 14 — Session Lifecycle (frontend.md §7.18, §7.19, §3.11, §7.6)
- [ ] 14.1 New Chat: cancel stream (partial kept & saved; waiting-phase drops empty AI msg) →
      activeId=null → clear draft/attached → close all overlays → blur keyboard → filters KEPT
      → save → 3 s Undo snackbar
- [ ] 14.2 No blank-row pile-up (row only on next send/generate)
- [ ] 14.3 Undo restores `activeId`, `draft`, `attached`, `subject`, `chapter` exactly
- [ ] 14.4 Tool switch: same-screen swap (answer↔buddy keeps stack); chat↔exercise replaceTop;
      from home push; resume last active session

**Done jab:** New Chat/Undo/tool switch/resume sab spec ke mutabik.

### Phase 15 — Animations & Motion (frontend.md §9)
- [ ] 15.1 Screen change 200 ms fade; splash crossfade 250 ms
- [ ] 15.2 Drawer/sheet 250 ms cubic-bezier(.2,0,0,1); scrim 250 ms
- [ ] 15.3 Dropdown 150 ms fade+scale; waiting word 480 ms; toast 250 ms in
- [ ] 15.4 Streaming cadence + caret; pressed fills = ripple (instant)
- [ ] 15.5 Sab ≤300 ms except splash; only infinite = mascot bob

**Done jab:** timings table §9 ke saath byte-for-byte match.

### Phase 16 — States, Accessibility, Responsive (frontend.md §11–§14)
- [ ] 16.1 Loading/empty/error/success states (§13) sab reachable & styled
- [ ] 16.2 Error: parity-safe; real-stream failure only → toast pattern (addition flag)
- [ ] 16.3 Accessibility exact `contentDescription`s: Menu, Back, Settings, New chat,
      Attach file, Send, Show key, Hide key, Remove attachment, Clear search, Close menu;
      mascot `role=img`+label; toast `liveRegion`; toggle state descriptions
- [ ] 16.4 Pixel checklist §12 — scrollbars hidden, pre-wrap, ellipses, hairlines,
      touch targets (48 default; 36 seg/footer, 32 chip, 36 toast-undo), disabled opacities
      (.45/.55/.38), layering, toast 88 dp, sheet 78%
- [ ] 16.5 Responsive: phone 360 dp 1:1; tablet (Expanded ≥840 dp) centered column OR
      permanent rail 296 dp — components unscaled, max-widths honored (label as addition)
- [ ] 16.6 Multi-window: app ≥360 dp width pe usable rahe

**Done jab:** §17 functional + accessibility checks pass.

### Phase 17 — Verification & Final (frontend.md "Frontend Replication Verification")
- [ ] 17.1 Visual: both themes hexes, typography slots, spacing/dimens, mascot 1:1,
      icons 24/18, layering/clamps, light/dark surfaces
- [ ] 17.2 Functional: navigation push/replaceTop/back, guards, streaming timings,
      New Chat+Undo round-trip, pickers, settings, toasts, persistence+migration+seeds,
      loading/empty/error reachable
- [ ] 17.3 Responsive: 360 dp 1:1; tablet adaptation keeps components unscaled
- [ ] 17.4 Final parity: side-by-side with running web prototype — same screens, copy strings,
      motion timings, interaction flow
- [ ] 17.5 Final polish + full recap + ROADMAP update

**Done jab:** upar ke saare checkboxes tick + side-by-side parity approved.

---

## 9. Progress Tracker

| Phase | Naam | Status |
|---|---|---|
| 0 | Setup & Environment | 🟨 In-Progress (0.1 ✅, 0.2 ✅, 0.3 ✅, 0.4 🟨) |
| 1 | Kotlin + Compose Foundation | ⬜ Pending |
| 2 | Design Tokens / Design System + Fonts | ⬜ Pending |
| 3 | Domain Models + Mock Data (data.js) | ⬜ Pending |
| 4 | Navigation & App Shell | ⬜ Pending |
| 5 | State & Persistence Foundation | ⬜ Pending |
| 6 | Shared Components | ⬜ Pending |
| 7 | Overlays (drawer/sheets/picker/dropdown/toast) | ⬜ Pending |
| 8 | Splash Screen | ⬜ Pending |
| 9 | Home Screen | ⬜ Pending |
| 10 | FilterRow + Picker Flow | ⬜ Pending |
| 11 | Chat Screen (Answer + Buddy) | ⬜ Pending |
| 12 | Exercise Maker Screen | ⬜ Pending |
| 13 | History Screen | ⬜ Pending |
| 14 | Session Lifecycle (New Chat/Undo) | ⬜ Pending |
| 15 | Animations & Motion | ⬜ Pending |
| 16 | States / Accessibility / Responsive | ⬜ Pending |
| 17 | Verification & Final | ⬜ Pending |

Legend: ⬜ Pending · 🟨 In-Progress · ✅ Done

---

## 10. Exact Strings Quick Reference (frontend.md §3 / data.js)

**Home gate**
- Not setup: `Please select your class and add your Gemini API key` + `[Settings]`
- Setup: `Select a tool from above`

**Chat empty (4)**
- no subject, answer: `Pick a subject above, then ask your question.`
- no subject, buddy: `Pick a subject above — then ask me anything!`
- subject, answer: `Ask a question from your syllabus to begin.`
- subject, buddy: `I'm your Learner Buddy — ask me anything!`

**Exercise empty (3 staged)**
- no subject: `Select a subject and chapter, then tap Generate Exercise.`
- subject, no chapter: `Now pick a chapter above — then tap Generate Exercise.`
- both: `Tap Generate Exercise to build a practice set.`

**Info sheets** (data.js `INFO`)
- About: `PenguinIQ AI is an RAG-based study companion for HSC Class 11/12 Science students. It answers, drills and explains — straight from your own syllabus and textbooks.`
- Tutorial: `1) Add your Gemini API key in Settings. 2) Pick a tool from the top. 3) Choose a subject (and chapter). 4) Ask, attach a photo of your question, or generate an exercise. That's it!`
- Help: `Get a free Gemini key at aistudio.google.com. Your key and chats stay on this device. Stuck somewhere? Close and reopen the tool, or re-check the key in Settings.`

**Picker**
- Titles: `Select Subject` / `Select Chapter`
- Search placeholders: `Search subjects...` / `Search chapters...`
- Empty: `No matches for “<query>”` · Pseudo-item: `•  Whole subject (all chapters)`
- Drawer/history empty: `No sessions yet`

**Toast / New Chat**
- chat: `New chat — the previous chat is in History`
- exercise: `New session — the previous one is in History`
- Action: `Undo` · Placeholders: `Ask anything...` / `Paste your key`
- Settings class fallback: `Class 11 / 12th` · note: `coming soon`
- Key link: `Get your key → aistudio.google.com`

**Waiting words** (data.js `WAITING_WORDS`; image → `Reading the diagram...` prepend)
- answer: `Thinking... Pondering... Reasoning... Recalling... Turning pages... Scanning NCERT... Connecting the dots... Almost there...`
- buddy: `Thinking... Warming up... Breaking it down... Finding easy words... Pondering... Sipping chai... Almost there...`
- exercise: `Preparing... Composing... Checking marks... Sharpening pencils... Balancing marks... Framing Q1... Almost done...`

---

## 11. State Model Summary (frontend.md §8)

Persisted: `setup.klass`, `setup.apiKey`, `themePref`, `tool`, `subject`, `chapter`,
`buddyMode`, `sessions`, `activeId`.
Transient: `nav`, splash, `drawerOpen`, `settingsOpen`, `infoSheet`, `dropdown`, `picker`,
`pickerQuery`, `setup.showKey`(forced false on load), `historyTool`, `draft`(rememberSaveable),
`attached`, `streaming`, `waitWords`, `toast`.

`Session = { id, tool, title, ts, subject, chapter, messages[], exercise }`
`Message = { role: user|ai, text, image?, pending?, words? }`
`AppViewModel.uiState: StateFlow<AppUiState>` · `onEvent(UiEvent)` reducer ·
streaming job = `viewModelScope.launch` (cancel = New Chat).

---

## 12. Known Source Discrepancies (code wins — frontend.md §18)

1. AI reply **flat** (screenshots me bubble purana hai).
2. Send button **disabled logic** code se (README "always enabled" galat).
3. Storage key `penguiniq.v2` + v1 migration (README `v1` galat).
4. Fonts **bundled** (self-hosted WOFF2 → TTF); README "Google Fonts" galat.
5. `--t-display` token defined but UNUSED — reserve.
6. Bubble radius **16** (spec 18) · sheet top **24** (spec 28) — tokens pe snapped.
7. Koi hover nahi; `:active` = ripple.

---

## 13. Future Enhancements (post-parity — Plan.md features NOT in prototype)

Ye features `Plan.md` me hain par `frontend.md` ke web prototype me nahi. Abhi **parity pehle**;
inhe baad me "frontend enhancements" ke roop me add karenge (backend-ready hone ke saath):

- [ ] Answer Maker **marks selector** (2/3/4/5/6) + prompt-length control
- [ ] **Multi-question** input (per-question marks + chapter) + per-question retrieval
- [ ] **Markdown render** (headings/lists/bold/code)
- [ ] **LaTeX/math render** (MathJax-equivalent; Compose me library ya custom)
- [ ] **Citation chips** (Ch/Section/Page) tap → info
- [ ] Splash **pine tree + book** full scene (agar chahiye)
- [ ] Real Gemini streaming + error surfacing (network/quota/invalid key)
- [ ] Supabase `match_units` retrieval + chapters fetch
- [ ] Learner Buddy memory (anchor/last_units) + score-based retrieval
- [ ] Per-tool **custom prompts** (Supabase-stored, per Plan.md)

---

## 14. Change Log (roadmap)

| Date | Change |
|---|---|
| 2026-09-12 | Roadmap created (generic frontend plan). |
| 2026-09-12 | Rewritten end-to-end per `frontend.md` — 17 phases, exact tokens/strings/timings, verification, discrepancies. |
| 2026-09-12 | Review fixes applied: phase reorder (Mock Data → Phase 3), fonts WOFF2→TTF task, dependencies plan, domain models, image-attach breakdown (file path storage), splash route clarification, class-dropdown-in-sheet, focus/caret, accessibility labels, acceptance criteria, multi-window, Future Enhancements (Plan.md) section. |
| 2026-09-13 | Phase 0 started. **Task 0.1-A (Android/App concept, native vs web, frontend/backend) ✅ Done** — understanding check passed. |
| 2026-09-13 | **Task 0.1-B (Android Studio / SDK / Emulator) ✅ Done** — understanding check passed. |
| 2026-09-13 | **Task 0.1-C (Gradle / build files / libs.versions.toml) ✅ Done** — understanding check passed. Task 0.1 complete. |
| 2026-09-13 | **Task 0.2 (Project structure) ✅ Done** — understanding check passed. |
| 2026-09-13 | **Task 0.3 (First run + 360×800 preview) ✅ Done** — app ran on emulator; preview set to 360×800. |
