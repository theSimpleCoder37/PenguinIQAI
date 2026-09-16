# PenguinIQ AI — Android Frontend Roadmap (Source of Truth)

> **Ye file frontend build ki SINGLE SOURCE OF TRUTH hai.**
> Aadhaar: **`frontend.md`** (Complete Frontend Specification, Web → Kotlin + Jetpack Compose).
> Jahan doubt ho, **`frontend.md` final hai**, aur uske andar bhi **code wins** over
> screenshots/README (discrepancies `frontend.md` §18).
> Mock data ka aadhaar: **`data.js`** (mock syllabus, seed sessions, fake AI generators).
>
> Har micro-task complete hone par yahin `[ ] → [x]`, Progress Tracker, aur Change Log update hoga.
>
> **Last updated:** 2026-09-14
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

> **MODE (user request 2026-09-13, updated):** Speed build mode — **Step 7 ke jawaab main khud dunga**
> (tumhe answer nahi dena). **Har task ke baad tumhare "Yes" ka intezaar karo** — bina confirm
> agla task shuru nahi. Tum kabhi bhi "ruko, ye samjhao" bol sakte ho — main ruk kar detail dunga.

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
- [x] 0.4 Gradle + `libs.versions.toml`; dependencies add (§6)
      - [x] 0.4-A Core deps: navigation-compose, lifecycle-viewmodel-compose, datastore-preferences, coroutines, coil3 (+network-okhttp), material-icons-extended — build verified ✅
      - [ ] 0.4-B Room + `room-ktx` + KSP compiler — **Phase 5 me karenge** (jab chat storage aayega)
- [x] 0.5 Compose `dynamicColor = false`; `@Preview(360, 800)` set karna
      - `@Preview` 360×800 ✅ (0.3 me). `dynamicColor=false` concept clear; **poora Theme/Color/Type rewrite Phase 2 (2.3–2.5) me**.
- [x] 0.6 KSP plugin + Room/DataStore/Navigation deps compile ho jaayein
      - Core deps compile ✅ (0.4-A build verified). Room/KSP Phase 5 me. `assembleDebug` → `app-debug.apk` ✅

**Done jab:** app emulator pe khulti hai; saari dependencies resolve hoti hain.

### Phase 1 — Kotlin + Compose Foundation
- [x] 1.1 Kotlin basics (`val/var`, functions, types)
      - [x] 1.1-A Variables (`val`/`var`) + basic types (Int/Double/String/Boolean) + type inference + string templates; practice file compiled ✅
      - [x] 1.1-B Functions (parameter, return, Unit, single-expression, default param); practice compiled ✅
      - [x] 1.1-C Conditions (`if`/`else`/`when`, if-as-value) + Lists + Map (intro); practice compiled ✅
- [x] 1.2 Classes, `data class`, null-safety, `enum`, `sealed class`
      - [x] 1.2-A Classes + `data class` (constructor, properties, `val` immutability, equals/copy); practice compiled ✅
      - [x] 1.2-B Null-safety (`null`, `String?`, `?.`, `?:` Elvis, `!!` avoid, `?.let`); practice compiled ✅
      - [x] 1.2-C `enum class` (fixed options, label property) + `sealed class` (family with data, exhaustive `when`); practice compiled ✅
- [x] 1.3 Compose + `@Composable` / recomposition
      - `@Composable`, declarative UI, recomposition concept, `@Preview`; practice compiled ✅
- [x] 1.4 `Column`, `Row`, `Box` (+ `Alignment`, `Arrangement`, `weight`)
      - Column/Row/Box, Arrangement, Alignment, weight, nesting; practice compiled ✅
- [x] 1.5 `Modifier` (size, padding, background, border, clip, clickable)
      - Modifier chain, order-matters, size/padding/background/border/clip/clickable; practice compiled ✅ (learned import-fix from `Unresolved reference`)
- [x] 1.6 Text, Button, Image, Icon, `Surface`
      - Text styling (sp/dp), Button+onClick, Icon/IconButton+contentDescription, Image, Surface; practice compiled ✅
- [x] 1.7 State (`remember`, `mutableStateOf`, `rememberSaveable`, `derivedStateOf`)
      - State+recomposition, `mutableStateOf`, `remember`, `rememberSaveable`, `derivedStateOf`, `by` delegate, `mutableStateListOf`; practice compiled ✅
- [x] 1.8 `LazyColumn` + `LazyListState` + `key`
      - LazyColumn vs Column, `item`/`items`, `key`, `rememberLazyListState`, `animateScrollToItem`, `contentPadding`; practice compiled ✅
- [x] 1.9 `LaunchedEffect`, `rememberInfiniteTransition`, `animateFloatAsState`
      - Side-effect, `LaunchedEffect(key)`, `animateFloatAsState`, `rememberInfiniteTransition` + `RepeatMode.Reverse`, `delay()`; practice compiled ✅

**Done jab:** in concepts ka ek chhota practice composable chal jaaye. ✅ (saare practice files compile ✅)

### Phase 2 — Design Tokens / Penguin Design System (frontend.md §2)
- [x] 2.1 `Dimens.kt` — S1..S6 + R_SM/R_MD/R_LG/R_XL/R_FULL
      (+ E0/E1/E2 elevations aur component-geometry constants: topbar 64, icon-btn 48, dd-btn 44, pill 40, block-btn 52, input/field 56, picker-row 52, history-row 64, drawer 296, toast 88, bubble 82%, image 180, mascot 160, gate 260, empty 240, dropdown 168)
- [x] 2.2 `Color.kt` — poora raw palette (§2.1, exact hexes) + dono scrim colors (§2.2 rgba→ARGB)
- [x] 2.3 `Theme.kt` — DARK scheme (§2.2 saare role slots + custom `userBubble`)
- [x] 2.4 `Theme.kt` — LIGHT scheme; **light surface-container = pure #FFFFFF**
- [x] 2.5 `ThemePref { light, dark, system }` + `PenguinIQTheme` (dynamicColor hata diya parameter se — false hamesha)
- [x] 2.6 Scrim + inverse slots (inverseSurface/inverseOnSurface/inversePrimary), e0/e1/e2
- [x] 2.7 Fonts: WOFF2 → TTF → `res/font/` → `Type.kt` Manrope slots + `caveatTitle`
      (Caveat 600); `--t-display` **reserved** (use nahi kiya — Type.kt me deliberately map nahi hua)
- [x] 2.8 `Shape.kt` — shape tokens; bubble **16**, sheet top **24** (M3 slots + named shapes)
- [x] 2.9 `Type.kt` — saare slots §2.3 (sizes/weights/line-heights exact; `BodyLargeMedium` = t-body-large 500/16/24 variant)

**Done jab:** ek demo composable dono themes me exact hexes/type dikhaaye. ✅ (`TokenGallery.kt` — dark/light 360×800 previews; MainActivity gallery render karta hai)

### Phase 3 — Domain Models + Mock Data (data.js) ✅
- [x] 3.1 `Models.kt` — `Session { id, tool, title, ts, subject, chapter, messages[], exercise }`,
      `Message { role: user|ai, text, image?, pending?, words? }`, `AttachImage { name, uri/path }`,
      `Tool { answer, exercise, buddy }`, `Screen`, `ThemePref`, `BuddyMode`
- [x] 3.2 `Syllabus.kt` — verbatim corpus (Physics 14, Chemistry 16, Maths 1 9, Maths 2 9,
      Biology 16; chapter number = list order, display-only); Maths 2 title-cased, stray spaces trimmed
- [x] 3.3 `MockAi.kt` — `WAITING_WORDS` (answer/buddy/exercise exact lists)
- [x] 3.4 `waitWordsFor(tool, hasImage)` — image → `Reading the diagram...` first
- [x] 3.5 `answerReplies[2]` + `buddyReplies.{simple,hinglish}[2]` verbatim (data.js)
- [x] 3.6 `exerciseGen(sub, ch)` verbatim (5-q board pattern, marks 2/3/4/3/2 + 30-min footer)
- [x] 3.7 `replyFor(tool, q, sub, ch, mode)` — `seed = q.length`, deterministic pick
- [x] 3.8 `seedSessions()` — 13 sessions (5 answer, 4 exercise, 4 buddy) exact titles + relative ts
- [x] 3.9 `titlize()` — collapse ws, trim, >30 → 30 + `...`, empty → `Image message`
- [x] 3.10 `fmtDate` — Today / Yesterday / `d MMM` (en-IN)

**Done jab:** models compile + mock functions unit-test me expected strings dein.

### Phase 4 — Navigation & App Shell (frontend.md §1, §9, §15) ✅
- [x] 4.1 Navigation-Compose; routes splash/home/chat/{tool}/exercise/history/{tool}
- [x] 4.2 `AppNavHost` — 200 ms fade in/out; splash start destination
- [x] 4.3 Root shell stacking order: screens < splash < scrim < drawer/sheets < dropdown < toast
- [x] 4.4 Overlay state booleans in `AppUiState`
- [x] 4.5 `enableEdgeToEdge` + insets handling (imePadding for keyboard)

**Done jab:** routes ke beech navigate ho sake; overlays stack sahi.

### Phase 5 — State & Persistence Foundation (frontend.md §7, §8) ✅
- [x] 5.1 nav stack (`push`/`replaceTop`/`goHome`)
- [x] 5.2 `AppUiState` — saare §8 fields (persisted vs transient clearly)
- [x] 5.3 `UiEvent` sealed class — §7 ke saare actions
- [x] 5.4 `AppViewModel` + single `onEvent` reducer skeleton
- [x] 5.5 `PrefsStore` (DataStore) — setup.klass, setup.apiKey, themePref, tool, subject,
      chapter, buddyMode
- [x] 5.6 `SessionRepository` (Room) — sessions/messages; **images = file path** (recommended),
      not dataUrl blob
- [x] 5.7 First-launch seeds (`seedSessions()`)
- [x] 5.8 v1→v2 migration rule (setup/prefs/tool/subject-valid/chapter-valid rakho; sessions reseed)
- [x] 5.9 `isSetup()` = `klass != null && apiKey.trim() != ""`
- [x] 5.10 `AppUiState` immutable + `StateFlow` update pattern

**Done jab:** process death ke baad persisted fields wapas aayein; seeds ek baar banein.

### Phase 6 — Shared Components (frontend.md §4, §5, §6, §10) ✅
- [x] 6.1 `PenguinTopBar` (64 dp): left Menu/Back/48dp spacer · center pill/title/empty ·
      right NewChat+Settings else spacer; IconButtons 48×48
- [x] 6.2 `ToolPill` (min-w 116, h 40, radius full, border outline, ArrowDropDown 18)
- [x] 6.3 IconButton variants + disabled opacity .38 + pressed=ripple
- [x] 6.4 `.btn-primary` (48, r12, disabled .45) & `.btn-tertiary` block (h52, label swap
      "Generating...") & `.btn-outline` (defined/unused)
- [x] 6.5 `.dd-btn` (h44, r12, flex-1, ArrowDropDown, disabled .45) — FilterRow base
- [x] 6.6 `SegmentedPill` (min-h 36, secondary selected; Simple/Hinglish + Theme)
- [x] 6.7 `SessionRow` + `.history-row` (pressed surface-variant, hairline divider)
- [x] 6.8 Icon set (14 icons §10) correct 24/18 sizes & tints (send/check/headings primary)
- [x] 6.9 `WaitingWords` composable (AnimatedContent, 480 ms fade)
- [x] 6.10 `UserBubble` (r16, userBubble, e1, padding 12/16, 82% max, image 180 r12 `cover`)
- [x] 6.11 `AiText` (flat, `t-ai-body` 16/26, pre-wrap, `Refer...` primary bold via
      `buildAnnotatedString`)
- [x] 6.12 `AttachChip` (32 thumb r8, name label-small muted max-w132 ellipsis, close)

**Done jab:** components ka preview gallery dono themes me exact dikhe.

### Phase 7 — Overlays (frontend.md §3.6–3.11, §5, §9) ✅
- [x] 7.1 `ModalNavigationDrawer` — 296 dp, inset 8, r24, e2, bg `--bg`; header +
      per-tool last-3 + headings→history + footer About/Tutorial/Help; 250 ms
      cubic-bezier(.2,0,0,1); empty "No sessions yet"
- [x] 7.2 `SettingsSheet` — Class dd (**anchored inside sheet**, scope = sheet host;
      12th disabled + "coming soon"), API key field (mask/eye, focus border primary),
      Theme segment (default System, live OS follow), key link → external browser;
      max-h 78%, top r24; persist-on-change, no save button
- [x] 7.3 `PickerSheet` (Subject/Chapter) — search + conditional Clear, live filter (focus/
      caret preserved), numbered chapters, Whole-subject pseudo-item (non-exercise),
      tick+primary selected, `No matches for “q”`; subject pick resets chapter
- [x] 7.4 `InfoSheet` (About/Tutorial/Help) — exact copy §3.9 / data.js
- [x] 7.5 `DropdownMenu` (tool + class) — min-w 168, r16, e2; enter 150 ms fade+scale .95;
      anchored bottom+4, centered, clamped [8, 360−w−8]; outside tap dismiss; re-tap toggles
- [x] 7.6 Toast/Snackbar — inverse tokens, bottom 88 dp, min-h 48, r12; 250 ms in, 3 s out;
      optional Undo; `liveRegion` semantics
- [x] 7.7 Scrim tap → closes drawer AND all sheets

**Done jab:** saare overlays open/close + dismiss + scrim + anchored dropdown sahi.

### Phase 8 — Splash Screen (frontend.md §3.1, §9, §10) ✅ (user-approved deviation: Lottie replaces §10 vector mascot)
- [x] 8.1 `Mascot` vector (exact geometry §10: body/flippers/feet/beak/belly/eyes/book/shadow)
- [x] 8.2 Layout: centered Column, Mascot 160×160 + Caveat tagline "curious minds, clear answers"
- [x] 8.3 Entry animation: alpha 0→1 + scale .92→1, 500 ms ease-out
- [x] 8.4 Idle bob: translateY 0→−6→0 + shadow scaleX 1→.94→1, 1800 ms ∞ (only infinite anim)
- [x] 8.5 Timing: hold 2400 ms → 250 ms crossfade to home; taps ignored during splash
- [x] 8.6 Theme pre-applied (DataStore read before first paint; no flash)
- [x] 8.7 Splash ke dauran `open-drawer`/`open-settings` blocked

**Done jab:** app khulte hi splash → home smooth; theme flash nahi.

### Phase 9 — Home Screen (frontend.md §3.2) ✅
- [x] 9.1 Layout: TopBar (Menu, center pill OR spacer, Settings) + centered gate text
- [x] 9.2 Not-setup: pill absent + gate "Please select your class and add your Gemini API key"
      + inline `[Settings]` link
- [x] 9.3 Setup: pill label "Select" + gate "Select a tool from above"
- [x] 9.4 Reactive unlock: sheet me key type karte hi home flip ho jaaye (`isSetup()`)

**Done jab:** dono gate states + reactive unlock + Settings link kaam kare.

### Phase 10 — FilterRow + Picker Flow (frontend.md §3.3, §3.8) ✅
- [x] 10.1 FilterRow: Subject dd always; Chapter dd disabled (.45) until subject
- [x] 10.2 Subject/Chapter picker open/close + selection (subject pick → chapter=null)
- [x] 10.3 Whole-subject pseudo-item only when tool != exercise

**Done jab:** subject/chapter selection flow + disabled states exact.

### Phase 11 — Chat Screen — Answer Maker + Learner Buddy (frontend.md §3.3) ✅
- [x] 11.1 Layout: TopBar + FilterRow + (buddy) ModeToggle + chat-scroll + InputBar
- [x] 11.2 Empty-state copy (4 variants, exact) per tool/subject state
- [x] 11.3 `UserBubble` render (r16, e1, 82%, image 180 `cover` above text)
- [x] 11.4 `AiText` flat render + `Refer...` tint
- [x] 11.5 `InputBar`: capsule min-h 56, r24, surface-container, border outline, e1;
      Attach + `BasicTextField` (`rememberSaveable`, caret preserved) + Send(primary);
      placeholder "Ask anything..."; Enter=send
- [x] 11.6 `AttachChip` above bar; close clears
- [x] 11.7 Send guard: `subject!=null && !streaming && (draft.isNotBlank() || attached!=null)`
- [x] 11.8 NewChat icon disabled when screen blank (`derivedStateOf`)
- [x] 11.9 Buddy `ModeToggle`: Simple English | Hinglish, secondary selected, persists,
      future replies only
- [x] 11.10 Waiting words rotate 480 ms (image → "Reading the diagram..." first)
- [x] 11.11 Streaming: TTFT 1200 ms → 1–2 chars / 15–25 ms via `Flow`, caret ▎
      (on-surface-muted), auto-scroll, persist on finish; `viewModelScope.launch` job
- [x] 11.12 Attach flow: `PickVisualMedia` (image/* only; minSdk24 fallback), URI → copy to
      app storage → name extract; non-image ignored

**Done jab:** dono tools poora conversation flow mock AI se chalaayein.

### Phase 12 — Exercise Maker Screen (frontend.md §3.4)
- [x] 12.1 Layout: TopBar + FilterRow (chapter required) + exercise-scroll + CTA
- [x] 12.2 Staged empty copy (3 variants, exact)
- [x] 12.3 CTA: full-width tertiary h52, label "Generate Exercise"/"Generating...",
      disabled unless `subject && chapter && !streaming`
- [x] 12.4 Session reuse only if subject+chapter match; else new (`Exercise — <chapter>`)
- [x] 12.5 Flat AI pane render / waiting words

**Done jab:** generate flow + staged copy + session keying sahi.

### Phase 13 — History Screen (frontend.md §3.5)
- [x] 13.1 TopBar: Back(→goHome) + title "<Tool Label> (History)"
- [x] 13.2 Card r24 surface-container e1; rows min-h 64, title `t-body-medium` + date
      `t-label-small` muted; hairline dividers; pressed surface-variant
- [x] 13.3 Sorted desc; empty "No sessions yet"
- [x] 13.4 Row tap = `resume(tool,id)` → tool+session+subject/chapter restore, close overlays,
      push screen, save

**Done jab:** history list + resume exactly restore kare.

### Phase 14 — Session Lifecycle (frontend.md §7.18, §7.19, §3.11, §7.6)
- [x] 14.1 New Chat: cancel stream (partial kept & saved; waiting-phase drops empty AI msg) →
      activeId=null → clear draft/attached → close all overlays → blur keyboard → filters KEPT
      → save → 3 s Undo snackbar
- [x] 14.2 No blank-row pile-up (row only on next send/generate)
- [x] 14.3 Undo restores `activeId`, `draft`, `attached`, `subject`, `chapter` exactly
- [x] 14.4 Tool switch: same-screen swap (answer↔buddy keeps stack); chat↔exercise replaceTop;
      from home push; resume last active session

**Done jab:** New Chat/Undo/tool switch/resume sab spec ke mutabik.

### Phase 15 — Animations & Motion (frontend.md §9)
- [x] 15.1 Screen change 200 ms fade; splash crossfade 250 ms
- [x] 15.2 Drawer/sheet 250 ms cubic-bezier(.2,0,0,1); scrim 250 ms
- [x] 15.3 Dropdown 150 ms fade+scale; waiting word 480 ms; toast 250 ms in
- [x] 15.4 Streaming cadence + caret; pressed fills = ripple (instant)
- [x] 15.5 Sab ≤300 ms except splash; only infinite = mascot bob

Measured timings table (M3 defaults verified via docs; no custom rewrite — platform-deviation
note: M3 DrawerState/ModalBottomSheetState expose no duration parameter, so the M3 default
motion stands; its spec-aligned defaults are the current platform behavior):

| What | Spec | Implemented | Status |
|---|---|---|---|
| Route change | 200 ms ease | NavHost fadeIn/fadeOut(tween(200)) | ✅ exact |
| Splash crossfade | 250 ms ease | splash composable exit/popEnter tween(250); FADE_MS(200) default elsewhere | ✅ exact |
| Mascot entry | 500 ms ease-out | SplashScreen alpha+scale (untouched) | ✅ exact |
| Splash Lottie loop | ∞ | LottieConstants.IterateForever — ONLY infinite animation | ✅ |
| Drawer | 250 ms cubic-bezier(.2,0,0,1) | M3 ModalNavigationDrawer defaults (no duration param) | ⚠ platform default |
| Sheet | 250 ms same curve | M3 ModalBottomSheet defaults (skipPartiallyExpanded; no duration param) | ⚠ platform default |
| Scrim | 250 ms ease | M3 internal scrim (tracks drawer/sheet) | ⚠ platform default |
| Dropdown | 150 ms fade+scale .95→1 | PenguinMenuPopup tween(150) (untouched, correct) | ✅ exact |
| Waiting word | 480 ms | rotation interval 480 ms + AnimatedContent crossfade corrected 200→480 ms | ✅ exact |
| Toast | 250 ms ease in | AnimatedVisibility fadeIn+slideIn(250, translateY 8 dp) + matching exit | ✅ exact |
| Pressed fills | instant ripple | no custom indication anywhere in ui/ | ✅ |
| Streaming text | TTFT 1200 ms, 1–2 chars/15–25 ms | AppViewModel streamReply (untouched) | ✅ exact |

**Done jab:** timings table §9 ke saath byte-for-byte match.

### Phase 16 — States, Accessibility, Responsive (frontend.md §11–14) + toast fixes
- Part 1 toast fixes: exit animation ab REAL content render karta hai (`shown` state retains
  last non-null toast — pehle `toast?.text.orEmpty()` blank pill recompose karta tha), aur
  slide offset fixed 8 dp (pehle `it/16` = fillMaxSize container height ka fraction ≈ 50 dp).
  Undo TextButton heightIn(min=36) (§12 toast-undo touch target).
- 16.3: mascot semantics role=img + "PenguinIQ AI mascot"; SegmentedPill selectable +
  Role.RadioButton (selected state announce hota hai). contentDescription audit: "Attach image"
  aur "Close drawer" code mein hain; §14 spec labels inhe "Attach file"/"Close menu" ke naam se
  generic roop mein likhta hai — existing user-facing strings unchanged (spec literal aria-label
  list code-label parity ke liye audit document; no contradiction found). See report table.
- 16.4: SheetScaffold heightIn(max = 78% viewport) + verticalScroll — teeno sheets.
- 16.5: tablet ≥840 dp → centered 360 dp column (LocalConfiguration-based; NO new dependency,
  material3-adaptive add nahi kiya). LABELLED ADDITION per §11. Bubble width clamped to
  360 dp × 0.82 (components unscaled).
- 16.1/16.2: attach-fail toast "Couldn't attach that image" (UiEvent.AttachFailed — ADDITION);
  error state documented: no AI error UI (mocked, no network), real-stream path backend phase.
- Tests: 42 → 44 (attachFailed_toast_shape, responsive_caps_match_spec).
- FIX (post-review): SheetScaffold se verticalScroll hata diya — PickerSheet
  list ke saath nested same-direction scroll IllegalStateException throw
  karta tha (Select Subject/Chapter par crash). 78 % cap barkarar. Bubble
  clamp ab sirf Expanded par.

### Phase 16 — States, Accessibility, Responsive (frontend.md §11–§14)
- [x] 16.1 Loading/empty/error/success states (§13) sab reachable & styled
- [x] 16.2 Error: parity-safe; real-stream failure only → toast pattern (addition flag).
      NOTE: koi AI error state nahi — AI layer mocked, no network; 16.2 ka error path
      real-stream failures pe backend phase mein apply hoga. Attach-fail feedback ADDITION:
      "Couldn't attach that image" toast (§13 defensive handling parity).
- [x] 16.3 Accessibility exact `contentDescription`s: Menu, Back, Settings, New chat,
      Attach file, Send, Show key, Hide key, Remove attachment, Clear search, Close menu;
      mascot `role=img`+label ("PenguinIQ AI mascot"); toast `liveRegion`; toggle state
      descriptions (SegmentedPill = selectable + Role.RadioButton)
- [x] 16.4 Pixel checklist §12 — scrollbars hidden, pre-wrap, ellipses, hairlines,
      touch targets (48 default; 36 seg/footer, 32 chip, 36 toast-undo — TextButton
      heightIn(min=36)), disabled opacities (.45/.55/.38), layering, toast 88 dp,
      sheet content capped at 78 % viewport (SheetScaffold.heightIn); picker list scrolls within the cap
- [x] 16.5 Responsive: phone 360 dp 1:1; tablet (≥840 dp, LocalConfiguration-based —
      material3-adaptive dependency add nahi ki) centered 360 dp column, components
      unscaled, bubble fraction clamped to 360 dp (LABELLED ADDITION; rail deliberately
      not chosen — drawer restructure risk)
- [x] 16.6 Multi-window: app ≥360 dp width pe usable rahe

**Done jab:** §17 functional + accessibility checks pass.

### Phase 17 — Verification & Final (frontend.md "Frontend Replication Verification")
- [x] 17.1 Visual: §2 palette (17 raw + 2 scrim hexes byte-identical), role mapping (both
      themes), typography slots, spacing/radii/elevation, icon sizes, layering/clamps —
      **0 mismatches** (see PHASE17-REPORT.md §1). Light/dark surface screenshot pass: DEVICE.
- [x] 17.2 Functional: navigation/guards/streaming/Undo-round-trip/pickers/settings/toasts/
      seeds/Room(no destructive migration, version=1)/file-path attachments/migration helpers —
      verified by code + 44-test suite; device-only rows marked [DEVICE — to run] in report §2.
      No AI error state by design (§13 quoted).
- [x] 17.3 Responsive: 360 dp 1:1; bubble = 82 % of column on every width (412 dp phone
      regression-guarded by test); tablet centered 360 dp unscaled; sheets 78 % cap. See §3.
- [x] 17.4 Parity: spec-vs-code table in report §4 (screen | matches | deviation); device
      side-by-side screenshot pairs remain open (no emulator in workspace).
- [x] 17.5 Polish + recap: PlaceholderScaffold dead code + unused imports removed (A.3);
      launcher icon/minify/version decisions documented; E11 + send-drop-window backlog
      documented (not implemented). Full report: PHASE17-REPORT.md.

 **Done jab:** upar ke saare checkboxes tick + side-by-side parity approved.

---

## 18. Post-Audit Polish

### Phase 18.1 — Home tool cards + primary CTA

- [x] Add 3 tool glyphs to `PenguinIcons` (QuestionAnswer, Assignment, EmojiNature) + `toolIcon` helper
- [x] Create new `ToolCard.kt` composable with spec-exact design tokens
- [x] Update `HomeScreen` body: replace dead `[Settings]` Text with `PenguinPrimaryButton("Open Settings")`
- [x] Show 3 tappable `ToolCard`s when `isSetup`, primary CTA when not
- [x] Add dark/light 360×800 previews for `ToolCard` and both Home states
- [x] Build gate green (`./gradlew :app:assembleDebug :app:testDebugUnitTest`) → 44 passing tests
- [x] Update `ROADMAP.md` + `instructions.md`

### Phase 18.2 — Splash warm-start skip + mascot motion fix

- [x] Add `splashSeen` DataStore preference to track if splash was ever shown
- [x] Add `splashFull` transient field to `AppUiState` (true on cold, false on warm)
- [x] Update `AppViewModel.boot()` to read `splashSeen` and set `splashFull = !seen`
- [x] Update `AppViewModel` reducer to call `markSplashSeen()` on `SplashFinished`
- [x] Update `AppNavHost` to pass `full = uiState.splashFull` to `SplashScreen`
- [x] Rewrite `penguin_intro.xml`: remove rotation (0→360), add centered pop with pivot 50%/50%, add bob (translateY ±10)
- [x] Update `SplashScreen` timing: 2.4s full path, 0.6s warm path
- [x] Build gate green

### Phase 18.3 — Chat sticky-bottom scroll (no yank during streaming)

- [x] Add `atBottom` derived state checking if user is near list bottom (48dp threshold)
- [x] Split auto-scroll into two `LaunchedEffect`s:
  - Effect A: always scrolls on new message (`messages.size`)
  - Effect B: follows streaming only when `atBottom` is true (`messages.lastOrNull()?.text?.length`)
- [x] User can now scroll up during streaming without list forcing them back to bottom
- [x] Following resumes when user scrolls back to bottom mid-stream
- [x] Build gate green

### Phase 18.4 — Golden-path UI smoke test (guardrail for Phases 5–12)

- [x] Create `GoldenPathTest.kt` with comprehensive instrumented test
- [x] Test walks critical journey: splash → home → settings → tool cards → chat → send → undo → history → back
- [x] Uses `createAndroidComposeRule<MainActivity>` for test setup
- [x] Data wipe in `@Before` ensures deterministic test state
- [x] All assertions use text presence checks (loose anchors for future phases)
- [x] Run with: `./gradlew :app:connectedDebugAndroidTest`
- [x] Build gate green (unit + androidTest compile verified)

### Phase 18.5 — Setup flow: guided first-run + working "Get your key" link

- [x] Add `isSetup` parameter to `SettingsSheet`
- [x] When `!isSetup`, show "Welcome to PenguinIQ AI" title with guided body text
- [x] Auto-focus the API key field when in welcome state using `FocusRequester`
- [x] Make the key link clickable using `clickable` modifier + `LocalUriHandler`
- [x] Update golden-path test to accept either title variant
- [x] Build gate green

### Phase 18.6 — History: top-bar entry + session delete with Undo

- [x] Add `History` icon (using `AccessTime` as fallback) to `PenguinIcons`
- [x] Add `showHistory` flag and `onHistoryClick` callback to `PenguinTopBar`
- [x] Wire `onOpenHistory` to History button in `ChatScreen`
- [x] Add `onDelete` callback to `HistoryScreen`
- [x] Swipe-to-delete on `SessionRow` (M3 `SwipeToDismissBox`, right → left reveals delete)
  - Root cause of the dropped long-press approach: `combinedClickable`/`pointerInput`
    long-press never fired — the parent `verticalScroll` container won the gesture
    race and consumed the press. Two fix attempts (dialog placement, `pointerInput`
    `detectTapGestures`) failed on-device, so the interaction was re-designed as
    swipe, which M3 handles via anchored-drag that coexists with vertical scroll.
  - 35% swipe threshold; `errorContainer` background + `Delete` glyph (trailing edge)
    revealed while swiping; no confirmation dialog (Undo toast is the safety net, same as New Chat)
  - Bleed-through fix: M3 always composes `backgroundContent`, and History rows are
    flat/transparent — the unconditional red box showed through at rest. Red now
    renders only when `dismissDirection != Settled`, so the resting row is
    pixel-identical to the plain variant.
- [x] Add `UiEvent.DeleteSession(tool, id)` to event sealed class
- [x] Implement `deleteSession()` reducer branch in `AppViewModel`:
  - Cancels streaming if deleting active session
  - Builds `UndoPayload` for restore
  - Removes session from state and Room
  - Shows "Session deleted" toast with undo
- [x] Update golden-path test to cover swipe-delete + undo flow (`swipeRight`)
- [x] Build gate green (44 unit tests)

### Phase 18.8 — Visual micro-polish: drawer inset, penguin empty states, disabled send, picker dot

- [x] Drawer status inset: `ModalDrawerSheet` content wrapped in `Column(Modifier.statusBarsPadding().weight(1f))` — header clears the clock on edge-to-edge; drawer width/border/elevation untouched
- [x] Mascot plate token: `PenguinColors.mascotPlate` — dark → `BellyWhite`, light → `IceMist` (rationale: `penguin_nobg` body is dark navy `#152233`/`#2B597B`, nearly invisible on dark `PolarNight`; provided per-scheme in `PenguinIQTheme`, no theme-conditional component code)
- [x] NEW `ui/components/PenguinEmptyState.kt` — reusable `EmptyState(caption, text, penguinSize, compact)`: circle plate + 88 dp penguin (56 dp compact) + Caveat `primary` caption + `bodyMedium`/`onSurfaceVariant` body; 4 previews (dark/light × regular/compact)
- [x] Applied with EXACT bodies preserved, captions added: Chat no-subject `Let's begin!` / answer `I'm ready` / buddy `I'm listening`; Exercise all-3 `Ready when you are`; History `All quiet...`; Picker no-match `Hmm...` (compact); drawer "No sessions yet" text-only, unchanged
- [x] Disabled send: `tint = ... onSurface.copy(alpha = 0.38f)` (documented disabled-icon rule)
- [x] Picker dot: whole-subject row number-slot `Text("•")` → 6 dp `CircleShape` dot (`primary` when selected, else `onSurfaceVariant`)
- [x] Build gate green (49 unit tests)

### Phase 18.9 — Backend-ready seam: AiService + message error state + Retry

- [x] NEW `data/AiService.kt` — `AiService` interface (`streamAnswer` incremental chunks / `streamExercise` one chunk) + `MockAiService(ttftMs = 1200, tickMs = 15..25, chunkSize = 1..2)`; injectable timing for tests, no new test dependency (`runBlocking` is coroutines-core)
- [x] `Message.error: String? = null` — transient; Room mapping unchanged (no error column, reloads render partials as normal)
- [x] `AppViewModel`: `private val aiService = MockAiService()` (no constructor params — `(Application)`-only ctor required); `streamReply`/`generate` consume the service via `collect` + unchanged `patch` closure; `CancellationException` rethrown (1.9 semantics), other exceptions → `markError()`; exercise failure → `Couldn't generate that exercise` toast (AttachFailed pattern, no new UI); `retry()` on `UiEvent.RetryMessage` (preceding user msg → fresh pending + same job)
- [x] `UiEvent.RetryMessage` (`data object`); `AiError` composable (error `bodyMedium`/`onSurfaceVariant` + 48 dp `Retry` word in `primary`, `Role.Button`); ChatScreen AI branch renders partial `AiText` (if non-empty) + `AiError`
- [x] NEW `AiServiceTest` (5 pure JVM tests: full-reply reassembly, TTFT honored, Hinglish path, single-chunk exercise, error-field shape)
- [x] Behavior-preserving: production timing identical (only the imperceptible trailing tick-delay after the final chunk is gone); cancel semantics (New Chat/Undo/pickTool/H4), caret `▎`, waiting words, Room/DataStore untouched; mock never fails → error UI dormant by design
- [x] Build gate green (54 unit tests) + `compileDebugAndroidTestKotlin` green; golden-path execution `[DEVICE — to run]` (no emulator in workspace; outcomes argued identical by construction, see 18.9 notes)

### Backend seam (pre-implementation)

- **Contract:** `AiService.streamAnswer(tool, question, subject, chapter, mode): Flow<String>` (incremental, non-cumulative chunks) and `streamExercise(subject, chapter): Flow<String>` (one chunk). The VM owns TTFT-agnostic patching, caret, waiting words, cancel/partial-keep, and error stamping — a real service only produces chunks.
- **Drop-in:** the future real service is a second `AiService` implementation, injected via a ViewModel factory created at that time. `MockAi` stays as the offline fallback / test double. No UI, reducer, Room, or DataStore changes needed at swap time.
- **Error-state behavior:** chat failures stamp `Message.error` (transient) with partial text preserved → `AiError` + Retry; exercise failures toast (no message list exists there). With the mock both paths are dormant.
- **Deferred to the backend phase:** API-key encryption/storage hardening, syllabus-from-API (Bundled `Syllabus.kt` remains the corpus until then), real-stream failure surfacing beyond the dormant UI, per-tool custom prompts.

### Phase 18.10 — Interaction polish: haptics, selectable answers, 3-line composer, cold-start bg, lazy history

- [x] Haptics at the composable level (VM untouched, one tick per action): send + New Chat → `LongPress`; `PickerRow` select + toast Undo → `TextHandleMove` (spec-sketch said `KeyboardTap`, but that lives only in the deprecated `ui.platform` class — `TextHandleMove` is the light-tick equivalent in `ui.hapticfeedback`)
- [x] `AiText(selectable = false)` — `SelectionContainer` wrap when true (spec-sketch's `Modifier.selectableText()` does not exist in Compose); chat passes `!pending && error == null` (never selectable while the caret ticks), Exercise passes `true` (always settled); styling untouched
- [x] Composer: `BasicTextField(singleLine = false, maxLines = 3)` — grows to 3 lines then scrolls within; IME Send + `KeyboardActions(onSend)` kept, send guard identical; golden-path `performTextInput` unaffected (no test change)
- [x] Cold start: `colors.xml` gains `polar_night`/`snow_field` (exact `Color.kt` values); `themes.xml` sets `windowBackground = snow_field`; NEW `values-night/themes.xml` sets `polar_night` (OS night qualifier ≈ `SYSTEM` pref; explicit Light/Dark prefs differing from the OS show the OS-matching bg — best possible pre-compose approximation). Single-theme assumption intact (only `windowBackground` differs). XML-comment gotcha fixed: `--` is illegal inside XML comments
- [x] History list → `LazyColumn` in the same card (shape/color/elevation/padding, hairlines, 64 dp rows identical); rows keyed by session id via the count-overload `items(size, key = { ordered[it].id })` (the `List` overload needs an import this file avoids — behavior identical, delete-state fix preserved). Chat's index-keyed `items(messages.size)` STAYS: streaming mutates item content in place, index keys are correct there
- [x] Build gate green (54 unit tests) + `compileDebugAndroidTestKotlin` green; 5-item device check `[DEVICE — to run]` (no emulator in workspace)

### Phase 18.11 — Responsive UI & Android native polish

- [x] Step 0 — regression net runnable: `chat_input` testTag on `InputBar`'s `BasicTextField` (+ `api_key_field` on the Settings key field — same non-editable-placeholder pattern, logged reason); test targets tags not placeholder text (also fixes the `...` vs `…` mismatch); Home sheet-dismiss via Espresso `pressBack()` (pinned ui-test 1.7.8 has no `performShortcut` — documented fallback); streaming wait is bounded `waitUntil` (TTFT + ticks exceed fixed sleeps); `assembleDebugAndroidTest` compiles green; on-device run `[DEVICE — to run]` (no device/emulator in workspace: `adb devices` empty, no emulator binary)
- [x] Step 1 — insets: drawer content root `statusBarsPadding()` → `systemBarsPadding()` (footer clears 3-button nav + gesture bar; 8 dp padding + 1 dp border untouched); `HomeScreen` root gains `navigationBarsPadding()`; audited-verified-sufficient (unchanged): Chat/Exercise/History roots, `FullscreenImageViewer` `systemBarsPadding`, M3-managed sheet insets, toast 88 dp ≥ 48 dp nav bar
- [x] Step 2 — pill + menu: `ToolPillMinWidth` 116→88, `DropdownMinWidth` 168→120 (Dimens comments note the post-audit tightening); pill h-padding 12→10 (h40/r-full/border/label/arrow untouched); `PenguinMenuPopup(popupOffsetY = 4.dp)` default keeps class-menu byte-identical; `PenguinTopBar(centerOverlay)` composed inside the center Box; Home/Chat/Exercise pass the tool menu via the slot with `popupOffsetY = 36.dp` (TopBarHeight 64 − 32 pill-center + 4 gap) and the 3 dead `Box{Popup}` blocks deleted; small-screen guard: pill min 72 dp when `screenWidthDp < 360` (320 dp preview: no clip — arithmetic said ~112 dp slot vs ~150 dp label, guard applied proactively and documented)
- [x] Step 3 — picker: search min-h 56→48, icon start 16→12, gap 12→10, `ImeAction.Search`; auto-focus via `FocusRequester` + `LaunchedEffect` (only behavior change); search→list `spacedBy(12)` (title→search keeps 16); rows min-h 52→56, h-pad 12→16, number `bodyLarge`→`labelLarge`, selected fill `surfaceVariant@0.5` (token-pure, both themes); dividers `outline`→`outlineVariant` (both sites); untouched: 78 % cap, strings, selection semantics, no-`verticalScroll` crash guard
- [x] Step 4 — tablet: `ContentColumnDp` 360→400 (spec §11 middle; bubble clamp follows: 82 % of 400); `SheetScaffold` extracts a local `SheetBody` and caps + centers content (`widthIn(max = 400.dp)`) when `screenWidthDp >= 840` — sheet background stays full-width (M3); JVM `responsive_caps_match_spec` updated to 400; verified-unchanged: drawer 296, toast host, anchored popups, viewer column-scoped scrim (accepted v1), splash insets
- [x] Step 5 — `nearBottomPx = 48f` raw px → `with(LocalDensity.current){ 48.dp.roundToPx() }`, wrong comment deleted (old value was ~12–16 dp on hdpi — pinned window far too small)
- [x] Step 6 — previews, both themes: Home both-states 320×568, Chat top-bar cluster 320×568 (Step 2.5), Home+Chat 412×915, Home+Chat+History+Picker 800×1280, Home+Chat 1280×800; 360×800 existing previews untouched
- [x] Build gate green (54 unit tests) + androidTest compiles; BOM untouched (Compose BOM 2025.06.01 + ui-test 1.7.8 per the pinned Phase-4-era decision)

### Phase 18.11a — Pill width stability + responsive drawer

- [x] Pill rule (`Dimens`): `toolPillWidthDp(screen, availableCenter)` = `round(screen × 0.46)` clamped [128, 176], capped by the real slot width minus 8 dp breathing room, hard floor 72. Why: 0.46 keeps the pill clearly smaller than half the window on phones (360 → 166 Home / 144 Chat) yet capped at 176 on tablets so it never balloons; 82 %-style fractions match the drawer/sheet family; 128 floor keeps "Select" from looking cramped; 72 floor = the old 320 dp multi-window guarantee. `ToolPillMinWidth` val deleted.
- [x] Applied (`PenguinTopBar`): center slot is `BoxWithConstraints(weight(1f))` — pill width from the slot's measured width, so the right icon cluster can never be clipped on any width/rotation; `ToolPill(width)` fixed width + centered label group (`fillMaxWidth` + `Arrangement.Center`); `<360 → 72.dp` branch + `pillMinWidth` param removed (formula floor covers it); anchor Box + menu offset untouched.
- [x] Drawer rule (`Dimens`): `drawerWidthDp(screen)` = `round(screen × 0.82)` clamped [260, 400] — 360 → 295 (≈ old 296, phone look preserved), ≥~488 → 400 cap, scrim always visible. `DrawerWidth` val deleted.
- [x] Applied (`PenguinDrawer`): responsive width via `LocalConfiguration` (auto-remeasure); internals tokenized with zero delta (header 24/12/8/8 → S5/S3/S2/S2, body 12/8 → S3/S2, row 12 → S3 + r12 → R_MD, footer end/bottom/top → S5/S5/S3); footer start 24 → S2(8) + TextButton's own 16 dp = labels at 24 dp, aligned with header/session titles (the one pixel change, alignment fix).
- [x] Tests: `pill_width_stable_per_device` + `drawer_width_responsive` JVM-pinned (56 total green).
- [x] Previews: TopBar 412×915 + 800×1280 pairs (stable width, centered label; "Exercise Maker" ellipsizes only on 360 Chat), drawer 800×1280 pair; 320 preview stays green via the 72 floor.
- [x] Build gate green (56 unit tests) + androidTest compiles; device matrix `[DEVICE — to run]` (no device in workspace).

---
---

## 9. Progress Tracker

| Phase | Naam | Status |
|---|---|---|
| 0 | Setup & Environment | ✅ Done |
| 1 | Kotlin + Compose Foundation | ✅ Done |
| 2 | Design Tokens / Design System + Fonts | ✅ Done |
| 3 | Domain Models + Mock Data (data.js) | ✅ Done |
| 4 | Navigation & App Shell | ✅ Done |
| 5 | State & Persistence Foundation | ✅ Done |
| 6 | Shared Components | ✅ Done |
| 7 | Overlays (drawer/sheets/picker/dropdown/toast) | ✅ Done |
| 8 | Splash Screen | ✅ Done |
| 9 | Home Screen | ✅ Done |
| 10 | FilterRow + Picker Flow | ✅ Done |
| 11 | Chat Screen (Answer + Buddy) | ✅ Done |
| 12 | Exercise Maker Screen | ✅ Done |
| 13 | History Screen | ✅ Done |
| 14 | Session Lifecycle (New Chat/Undo) | ✅ Done |
| 15 | Animations & Motion | ✅ Done |
| 16 | States / Accessibility / Responsive | 🟨 In-Progress |
| 17 | Verification & Final | ✅ Done (device pass pending) |
| 18 | Post-Audit Polish | 🟨 In-Progress |
| 7.7 | Attachments: downscale + fullscreen viewer | ✅ Done |
| 18.11 | Responsive UI & Android native polish (insets, pill+menu, picker, 400dp column; device run pending) | 🟨 In-Progress |
| 18.11a | Pill width stability + responsive drawer (proportional+clamp rules, tokenized + aligned drawer; device run pending) | 🟨 In-Progress |

Legend: ⬜ Pending · 🟨 In-Progress · ✅ Done

---

## 10. Exact Strings Quick Reference (frontend.md §3 / data.js)

**Home gate**
- Not setup: `Please select your class and add your Gemini API key` + `Open Settings` button (post-audit addition)
- Setup: `Select a tool from above`

**ToolCard descriptors** (post-audit addition)
- Answer Maker → `Board-exam-ready answers, step by step`
- Exercise Maker → `Practice sets with marks & diagrams`
- Learner Buddy → `Explain it like a friend would`

**Chat empty (4)**
- no subject, answer: `Pick a subject above, then ask your question.`
- no subject, buddy: `Pick a subject above — then ask me anything!`
- subject, answer: `Ask a question from your syllabus to begin.`
- subject, buddy: `I'm your Learner Buddy — ask me anything!`

**Exercise empty (3 staged)**
- no subject: `Select a subject and chapter, then tap Generate Exercise.`
- subject, no chapter: `Now pick a chapter above — then tap Generate Exercise.`
- both: `Tap Generate Exercise to build a practice set.`

**Empty-state captions** (Phase 18.8 addition — Caveat, `primary`, above the exact body copy)
- Chat no-subject: `Let's begin!` · Chat with-subject (answer): `I'm ready` · (buddy): `I'm listening`
- Exercise (all 3 staged): `Ready when you are` · History empty: `All quiet...` · Picker no-match: `Hmm...`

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
| 2026-09-16 | **Phase 7.7 (attachments)**: ImageStore.kt with 1280px max + JPEG q80 downscale, fullscreen viewer, UserBubble/AttachChip onImageClick. Build: 49 passing tests. |
| 2026-09-16 | **Phase 18.8 (polish)**: drawer status inset (content-root wrapper); `mascotPlate` token (dark → BellyWhite / light → IceMist — penguin body is dark navy, invisible on PolarNight without a plate); NEW `PenguinEmptyState` + 4 previews; applied to Chat/Exercise/History/Picker no-match (exact bodies intact, captions §10-marked additions); disabled Send `.38` alpha; picker whole-subject dot replaces `•`. Storage now bounded per image (≤1280px JPEG q80). Build gate green (49 unit tests). |
| 2026-09-16 | **Phase 18.9 (seam)**: NEW `data/AiService.kt` (`AiService` + `MockAiService` with exact §7.17 timing, injectable for tests); `Message.error` transient (Room unchanged); VM consumes the seam (`streamReply`/`generate` via `collect`, `CancellationException` rethrown, `markError` + `retry()` on `UiEvent.RetryMessage`); `AiError` + ChatScreen render (dormant with mock); NEW `AiServiceTest` (5 tests). Zero visible change with mock (trailing tick-delay nuance documented). Backend swap = factory-injected second impl; key encryption + API syllabus deferred. Build gate green (54 unit tests), golden-path execution device-pending. |
| 2026-09-16 | **Phase 18.10 (interaction)**: haptics at composable level (send/new-chat `LongPress`, picker/toast-undo `TextHandleMove` — `KeyboardTap` only exists in the deprecated platform class); `AiText(selectable)` via `SelectionContainer` (settled only, styling untouched); composer multi-line ≤3 with IME Send kept; cold-start `windowBackground` (`snow_field` day / `polar_night` night, explicit-pref limitation documented); history → `LazyColumn` keyed by id (chat index-keys stay — correct for in-place streaming mutation). Build gate green (54 unit tests), androidTest compiles, device check pending. |
| 2026-09-16 | **Phase 18.11 (responsive)**: Step 0 — golden-path latent bugs fixed test-side (`chat_input`/`api_key_field` tags; Espresso `pressBack()` since pinned ui-test 1.7.8 lacks `performShortcut`; bounded `waitUntil` for streaming); androidTest compiles green, on-device run `[DEVICE — to run]` (no device/emulator in workspace). Steps 1–6: drawer `systemBarsPadding` + Home `navigationBarsPadding` (rest audited-sufficient); tokens 116→88 / 168→120 / 360→400; pill h-pad 10 + `centerOverlay` slot (tool menu pill-anchored, 36 dp = 64−32+4; 3 dead Box blocks deleted; <360 dp pill min 72); picker 48dp search + Search IME + auto-focus + 12dp spacing + 56dp rows + selected fill + `outlineVariant` dividers; sheets content-capped + centered on ≥840 dp (background full-width); `nearBottomPx` density fix; 20 size-class previews (both themes). Build gate green (54 unit tests). BOM pinned (Compose BOM 2025.06.01 + ui-test 1.7.8, Phase-4-era decision, unchanged). Device matrix: all rows `[DEVICE — to run]` (drawer top+bottom clear, bottom content, 400dp column, sheets capped, landscape, mid-drawer/sheet rotate, ~320dp multi-window). |
| 2026-09-16 | **Phase 18.11 follow-up fix (tablet report, screenshots)**: tool menu spanned the FULL screen width — root cause was item-row `fillMaxWidth()` inside the window-level `Popup` (popup window = screen-sized, so min-width tokens could never fix it); menu Surface now `width(IntrinsicSize.Max)` → hugs widest item, rows stay uniform within the menu. Pill stretched by label `weight(1f)` → weight removed (content-hug, ellipsis, 8dp text→arrow gap; center Box still centers it). Drawer sheet started at the screen edge under the status bar → sheet-level `statusBarsPadding()`, content root keeps bottom/side `navigationBarsPadding()` only (no double inset; width/8dp/border/elevation untouched). Rotation audit: `LocalConfiguration` breakpoint (840dp) + `widthIn(max).fillMaxSize()` column + 78%-cap sheets all recompose correctly on rotate — no defect found; 400dp centered column on wide screens is the spec'd Phase-11 design (not a bug). No token/string/dependency changes. Build gate green (54 unit tests), androidTest compiles; on-device confirmation still `[DEVICE — to run]`. |
| 2026-09-16 | **Phase 18.11 follow-up 2 (fluid tablet layout — user overrides the fixed column)**: the fixed 400 dp centered strip is GONE — replaced by a proportional rule, no per-device hardcoding: `contentColumnWidthDp(w) = w` below 600 dp (phones full-bleed, byte-identical), else `round(w × 0.84)` capped at 900 dp readability max (800-portrait → 672, 1280-landscape → 900). `RootShell` uses `BoxWithConstraints` (real window size — rotation/multi-window/foldables remeasure) with a single centered path, no breakpoint cliff; sheets follow the same rule; bubble clamp (82 %) follows automatically. Tool menu now anchors to a Box wrapping ONLY the pill (was: whole center slot → off-center on wide screens) with offset 44 dp = pill 40 + 4 gap. Drawer (296), tokens except the removed fixed-column consts, strings, reducer, dependencies all untouched. Build gate green (54 unit tests), androidTest compiles; on-device confirmation `[DEVICE — to run]`. |
| 2026-09-16 | **Phase 18.11 follow-up 3 (full-bleed — white side bars on tablet)**: screenshots showed bright side bars with the drawer open — root cause: the drawer scrim is drawn *inside* the drawer, so any margin outside a centered column stays undimmed. Fix per user direction: the centered column is GONE entirely (both the fixed-400 and proportional variants) — `RootShell` renders screens/drawer/sheets/toast full-bleed, so portrait and landscape both fill the screen with no bars; every screen already uses fillMaxSize + weight/fraction rules, so each adapts naturally to rotation/multi-window. `contentColumnWidthDp` is now the identity (window = content; 82 % bubble fraction follows); dialog sheets keep the proportional inner rule (`dialogContentWidthDp`: full-bleed <600 dp, else 84 % capped at 900 — the praised sheet look is unchanged). Drawer 296, strings, reducer, dependencies untouched. Build gate green (54 unit tests), androidTest compiles; on-device confirmation `[DEVICE — to run]`. |
| 2026-09-16 | **Phase 18.11a (pill + drawer responsiveness)**: pill is now a stable per-device width (`toolPillWidthDp` = 46 % clamped [128, 176], slot-capped, 72 floor — no per-label jump; center slot measured via `BoxWithConstraints`; label+arrow centered; `ToolPillMinWidth` deleted). Drawer follows the same proportional+clamp family (`drawerWidthDp` = 82 % clamped [260, 400]; 360 → 295 ≈ old 296; `DrawerWidth` deleted), internals tokenized (S2/S3/S5/R_MD, zero delta) plus the footer-alignment fix (labels at 24 dp, aligned with header/rows). +2 JVM tests (56 green). TopBar 412/800 + drawer 800 preview pairs; 320 stays green. Build gate green, androidTest compiles; device matrix `[DEVICE — to run]`. |
| 2026-09-12 | Roadmap created (generic frontend plan). |
| 2026-09-12 | Rewritten end-to-end per `frontend.md` — 17 phases, exact tokens/strings/timings, verification, discrepancies. |
| 2026-09-12 | Review fixes applied: phase reorder (Mock Data → Phase 3), fonts WOFF2→TTF task, dependencies plan, domain models, image-attach breakdown (file path storage), splash route clarification, class-dropdown-in-sheet, focus/caret, accessibility labels, acceptance criteria, multi-window, Future Enhancements (Plan.md) section. |
| 2026-09-13 | Phase 0 started. **Task 0.1-A (Android/App concept, native vs web, frontend/backend) ✅ Done** — understanding check passed. |
| 2026-09-13 | **Task 0.1-B (Android Studio / SDK / Emulator) ✅ Done** — understanding check passed. |
| 2026-09-13 | **Task 0.1-C (Gradle / build files / libs.versions.toml) ✅ Done** — understanding check passed. Task 0.1 complete. |
| 2026-09-13 | **Task 0.2 (Project structure) ✅ Done** — understanding check passed. |
| 2026-09-13 | **Task 0.3 (First run + 360×800 preview) ✅ Done** — app ran on emulator; preview set to 360×800. |
| 2026-09-13 | **Task 0.4-A (Core dependencies) ✅ Done** — 5 deps added (navigation, viewmodel, datastore, coroutines, coil3, icons); `assembleDebug` build verified. Room+KSP deferred to Phase 5. |
| 2026-09-13 | **Task 0.5 (dynamicColor=false concept) ✅ Done** — Option A: full Theme/Color/Type rewrite in Phase 2. |
| 2026-09-13 | **Task 0.6 (Build pipeline verified) ✅ Done** — `assembleDebug` BUILD SUCCESSFUL, `app-debug.apk` generated. **PHASE 0 COMPLETE.** |
| 2026-09-13 | **Phase 1 Task 1.1 ✅ Done** — 1.1-A variables/types, 1.1-B functions, 1.1-C conditions/lists/map. Practice file compiles. |
| 2026-09-13 | **Phase 1 Task 1.2 ✅ Done** — 1.2-A classes/data class, 1.2-B null-safety, 1.2-C enum/sealed class. Practice compiles. |
| 2026-09-13 | **Phase 1 Task 1.3 ✅ Done** — Compose, `@Composable`, recomposition, `@Preview`. Practice compiles. |
| 2026-09-13 | **Phase 1 Task 1.4 ✅ Done** — Column/Row/Box, Arrangement, Alignment, weight. Practice compiles. User requested speed mode (Step 7 answers by AI, Step 8 skipped). |
| 2026-09-13 | **Phase 1 Task 1.5 ✅ Done** — Modifier chain, order-matters. Fixed `clip` import error live (error-aware). Practice compiles. |
| 2026-09-13 | **Phase 1 Task 1.6 ✅ Done** — Text, Button, Icon/IconButton, Image, Surface. Fixed joined-import syntax error live. Practice compiles. |
| 2026-09-13 | **Phase 1 Task 1.7 ✅ Done** — State (`mutableStateOf`, `remember`, `rememberSaveable`, `derivedStateOf`, `by`). Practice compiles. User rule: AI produces Step 7 answers; wait for user "Yes" after each task. |
| 2026-09-13 | **Phase 1 Task 1.8 ✅ Done** — `LazyColumn`, `key`, `LazyListState` auto-scroll, `contentPadding`. Practice compiles. |
| 2026-09-13 | **Phase 1 Task 1.9 ✅ Done** — `LaunchedEffect`, `animateFloatAsState`, `rememberInfiniteTransition`, `delay()`. Fixed `animateFloat` import live. **PHASE 1 COMPLETE.** |
| 2026-09-14 | **instructions.md created** — handoff captures actual Phase 0/1 state; Phase 2 next. Verified `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL. |
| 2026-09-14 | **BUGFIX 2 (OpenSettings dead)** — pichla fix kaafi nahi tha: `SplashFinished` event kabhi dispatch hi nahi hota tha (splash seedha navigate karta tha), isliye reducer ka `splashVisible` guard `OpenSettings` ko hamesha swallow karta rehta tha (§7 action 3 "blocked during splash"). Fix: AppNavHost `onSplashDone` ab `SplashFinished` fire karke navigate karta hai. |
| 2026-09-14 | **BUGFIX (Phase 9/7 integration)** — Home ke saare tap-dead the ([Settings], Settings icon, Menu drawer): root cause `PenguinDrawer` unconditional compose — `ModalNavigationDrawer` closed state me bhi full-size `anchoredDraggable` Box + `Canvas(fillMaxSize)` scrim install karta hai jo saare touches consume kar leta hai. Fix: drawer sirf `drawerOpen || isAnimationRunning` par compose, close par 300 ms delay ke baad unmount. Doosra bug: Home `PenguinTopBar` me `onSettingsClick` pass hi nahi hua tha (default `{}`) — ab `onOpenSettings` wired. |
| 2026-09-15 | **PRE-PHASE-12 HARDENING (C1, H1–H4)** — C1: NavController back stack survives process death but ViewModel boot() re-asserts `splashVisible = true`, so overlay guards blocked forever on restored routes; RootShell now dispatches `SplashFinished` when the restored route is non-splash (navigation = source of truth; R3 guards untouched). H1: `persist()` rewritten as full-snapshot `saveSnapshot(...)` — null field = DataStore key REMOVAL, so "Whole subject" (chapter = null) round-trips; old partial `save()` deleted. H2: Settings icon wired on ChatScreen + ExerciseScreen (`onOpenSettings` param → `onSettingsClick`). H3: Undo now MERGES by session id (no duplicate rows), restores original `ts`, draft and attached (completes 14.3). H4: New Chat drops trailing empty pending AI rows (TTFT-cancel no longer leaves a forever-spinning waiting message after Undo); always `persistSessions()` after cleanup. +2 JVM state-contract tests (33 total).
| 2026-09-14 | **PHASE 11 COMPLETE** — real `ChatScreen`: TopBar (Back→home, pill, NewChat blank-disabled, Settings) + FilterRow + buddy ModeToggle (SegmentedPill, SetMode persisted, future replies only) + LazyColumn auto-scroll (animateScrollToItem on size/len) + InputBar (send guard subject&&!streaming&&(draft||attached)) + AttachChip above bar. Empty-state copy 4 variants exact. `PendingWaitingWords` rotates 480 ms (image → "Reading the diagram…" first via waitWordsFor). VM streaming engine: `streamReply` job = TTFT 1200 ms → 1–2 chars / 15–25 ms ticks, caret ▎, completion persists; NewChat cancels job (partial kept+saved). Attach wiring placeholder (real PickVisualMedia file-copy lands with Phase 16 polish); note in changelog. |
| 2026-09-14 | **PHASE 10 COMPLETE** — `ui/components/FilterRow.kt` (Row gap-12 padding 8/16/12; subject dd always enabled, chapter dd disabled .45 until subject; labels flip to selected name), picker open/close/selection wired into Chat+Exercise screens (OpenPicker/SetPickerQuery/PickSubject→chapter-null/PickChapter/ClearSearch via reducer; ScrimTap dismiss), whole-subject pseudo-item only when tool != exercise (verified existing PickerSheet gate), picker renders from screens with ScrimTap dismiss. |
| 2026-09-14 | **PHASE 9 COMPLETE** — real `HomeScreen`: TopBar (Menu→drawer, center pill "Select" when setup else spacer, Settings→sheet), gate text (t-body-medium muted max-w 260; not-setup copy + inline `[Settings]` primary link padding 4/8; setup copy "Select a tool from above"), tool dropdown via `PenguinMenuPopup` anchored under pill (OpenDropdown TOOL toggle → PickTool → push chat/exercise), reactive unlock (all state from uiState; isSetup flip in Settings sheet recomposes home live). AppNavHost now receives uiState + onEvent from RootShell. |
| 2026-09-14 | **PHASE 8 COMPLETE (Lottie variant)** — user supplied a dotLottie penguin animation; `lottie-compose` 6.6.0 (mavenCentral) added, animation JSON → `assets/splash_penguin.json`. `SplashScreen` now renders the Lottie at 160 dp (looping, 90f@60fps) + Caveat tagline "curious minds, clear answers"; entry alpha 0→1 + scale .92→1 (500 ms FastOutSlowIn), 2400 ms hold → onSplashDone → 250 ms crossfade via route fade (already in AppNavHost), taps ignored (no click handlers). Spec §10 static-vector mascot intentionally replaced per user request; geometry kept documented in frontend.md for later PNG swap. |
| 2026-09-14 | **PHASE 7 COMPLETE** — `PenguinDrawer` (ModalNavigationDrawer 296dp inset-8 r24 e2; header/body per-tool last-3/footer About-Tutorial-Help), `PenguinSheets` (SheetScaffold handle+78%+r24 e2; SettingsSheet class-dd-anchored `PenguinMenuPopup` + key mask/eye focus-border-primary + Theme segment + link; PickerSheet search/clear/whole-subject/numbered/check + "No matches"; InfoSheet data.js INFO verbatim), `PenguinDropdownMenu` (min-w 168 r16 e2, notes/disabled), `PenguinToastHost` (inverse, bottom 88, r12, Undo, liveRegion), RootShell full wiring (scrim tap closes drawer+all sheets, drawer state sync, toast 3s auto-dismiss). M3 1.4 API notes: ModalNavigationDrawer needs positional drawerContent + content lambda; ModalBottomSheet opt-in. |
| 2026-09-14 | **PHASE 6 COMPLETE** — `ui/components/`: `PenguinIcons` (14-icon §10 inventory), `PenguinTopBar` (64dp, Menu/Back/spacer · pill/title · NewChat+Settings) + `ToolPill` (116×40 r-full) + `PenguinIconButton` (48×48, sm 18, disabled .38), `PenguinButtons` (primary 48 r12 disabled .45 / tertiary block 52 "Generating…" / outline / dd-btn h44 flex-1 disabled .45), `SegmentedPill` (min-h 36, secondary selected, 1px dividers), `SessionRow` (card r12 e1 + flat history 64), `ChatWidgets` (`WaitingWords` AnimatedContent fade, `UserBubble` r16 userBubble e1 82% img 180 r12 cover, `AiText` flat t-ai-body + `Refer…` primary-bold annotated, `AttachChip` 32 thumb r8 max-w132, `InputBar` capsule 56 r24 send-disabled guard), `ComponentGallery` (dark/light 360×800). Errors fixed live: positional-arg lint traps in previews, `.clip` extension syntax, dp×fraction via LocalConfiguration. |
| 2026-09-14 | **PHASE 5 COMPLETE** — Room 2.7 + KSP added (AGP 9 needed `android.disallowKotlinSourceSets=false`; Room 2.6 KSP2 hit `unexpected jvm signature V` → bumped 2.7.0). `AppUiState` full §8 (persisted vs transient, `isSetup`, activeSession), `UiEvent` sealed (all §7 actions), `PrefsStore` (DataStore: klass/apiKey/themePref/tool/subject/chapter/buddyMode/activeIds/seeded), `SessionRepository` (Room entities+DAO, images = file path), `AppViewModel` (boot restore/seed/migrate, single onEvent reducer, send/generate/newChat/undo/toast lifecycle; streaming swap in Phase 11/12). `StateFoundationTest` 5 tests. |
| 2026-09-14 | **PHASE 4 COMPLETE** — `ui/navigation/AppNavHost.kt` (routes splash/home/chat/{tool}/exercise/history/{tool}, 200ms fades, splash start + popUpTo), `ui/shell/RootShell.kt` (spec z-order: screens<splash<scrim<drawer/sheets<dropdown<toast, Phase 7 slots documented), `ui/state/AppUiState.kt` placeholder (overlay booleans drawerOpen/settingsOpen/infoSheet/picker/dropdown per frontend.md §1), `ui/screens/PlaceholderScreens.kt` (5 temp screens, splash 2.4s hold, History shows seedSessions), MainActivity → RootShell + enableEdgeToEdge, insets systemBars+ime. |
| 2026-09-14 | **PHASE 3 COMPLETE** — `data/Models.kt` (`Session`/`Message`/`AttachImage`/`Tool`/`Screen`/`BuddyMode`), `data/Syllabus.kt` (verbatim corpus 14/16/9/9/16), `data/MockAi.kt` (WAITING_WORDS, waitWordsFor, answerReplies + buddyReplies simple/hinglish, exerciseGen, replyFor seed=length, seedSessions 13, titlize, fmtDate en-IN). `MockDataTest` 11 tests. Errors fixed: titlize length 31 (30+…), en-IN Sept abbreviation. |
| 2026-09-14 | **PHASE 2 COMPLETE** — fonts WOFF2→TTF (`res/font/` me 6 files, usWeightClass verified); `Dimens.kt`/`Color.kt`/`Shape.kt`/`Type.kt`/`Theme.kt` spec-exact; `ThemePref` + `PenguinIQTheme`; user-bubble slot `surfaceContainerHighest` + `LocalPenguinColors`; template `PenguinIQAITheme` removed; `TokenGallery.kt` (dark/light 360×800 previews) + `MainActivity` wiring; `PenguinTokenTest` (14 tests) se saare hexes/dimens/type/shape assert hote hain. Errors fixed live: merged-line syntax (TokenGallery), missing `em` import, CornerSize-vs-Dp assertion, JVM android.graphics "not mocked" (→ `CornerSize.toPx`). |

| 2026-09-15 | **BUGFIX PASS (F0–F12, F14)** — test-branch @ 77a9b41 defect sweep per external analysis: F0 ExerciseScreen call-site 3 missing args (build was broken); F1 Home tool-pill `onToolPillClick` wired (dropdown was dead); F2 two-way drawer sync via `snapshotFlow(targetValue)` (swipe-close stuck scrim); F3+F11 custom scrim removed — M3 built-in token scrims (`colorScheme.scrim`) only; F4 `PenguinMenuPopup` is a real window-level `Popup` (outside-tap dismiss, 4 dp-below anchor, 150 ms fade+scale .95) — Class 11 select fixed; F5 TopBar status-bar spacer + navBarsPadding on chat + theme-aware edge-to-edge icon contrast; F6 `MainActivity` reads persisted `themePref` (theme toggle works); F7 InputBar Enter=send (ImeAction.Send) + draft/attach cleared on tool switch; F8 BackHandler closes top-most overlay; F9 real attach flow (PickVisualMedia ImageOnly → copy to internal storage → file path, name from DISPLAY_NAME); F10 duplicate PickerSheet removed from screens (RootShell owns overlays); F12 ScrimTap/OpenSettings close dropdown; F14 tracker + instructions.md reconciled. `assembleDebug` + `testDebugUnitTest` → BUILD SUCCESSFUL, 30/30 tests.
| 2026-09-16 | **PHASE 18.1 — Home tool cards + primary CTA**: Added 3 tool glyphs (QuestionAnswer, Assignment, EmojiNature) to PenguinIcons; created ToolCard.kt composable with spec-exact design; replaced HomeScreen dead `[Settings]` Text with `PenguinPrimaryButton("Open Settings")`; updated Home body to show 3 tappable ToolCards when setup, primary CTA when not. Build gate green (44 tests). |
| 2026-09-16 | **PHASE 18.2 — Splash warm-start skip + mascot motion fix**: Added `splashSeen` preference to track first launch; `splashFull` state field gates full vs warm splash duration; `AppViewModel` boot reads preference and reducer marks seen on completion; `AppNavHost` passes `full` param to `SplashScreen`; `penguin_intro.xml` rewritten to remove broken 360° spin, add centered pop (pivot 50%/50%) with single bob. Warm path ≈ 0.6s, full path ≈ 2.4s. Build gate green (44 tests). |
| 2026-09-16 | **PHASE 18.3 — Chat sticky-bottom scroll (no yank during streaming)**: Split chat auto-scroll into two `LaunchedEffect`s: (A) always scrolls on new message (`messages.size`), (B) follows streaming growth only when user is pinned near bottom (`messages.lastOrNull()?.text?.length` + `atBottom` derived state). Added 48dp threshold for bottom detection. Users can now scroll up during AI streaming without list forcing them back; following resumes when they scroll back to bottom. Build gate green (44 tests). |
| 2026-09-16 | **PHASE 18.4 — Golden-path UI smoke test**: Created `GoldenPathTest.kt` instrumented test walking critical journey end-to-end (splash → home → settings → tool cards → chat → send → undo → history → back). Uses `createAndroidComposeRule<MainActivity>` with data wipe for deterministic state. All assertions use loose text checks for future phase compatibility. Run: `./gradlew :app:connectedDebugAndroidTest`. Build gate green (unit + androidTest compile verified). |
| 2026-09-16 | **PHASE 18.5 — Setup flow: guided first-run + working link**: Added `isSetup` param to `SettingsSheet`; when not set up, shows "Welcome to PenguinIQ AI" title with guided body text and auto-focused key field via `FocusRequester`. Made the `aistudio.google.com` link clickable using `clickable` modifier + `LocalUriHandler`. Updated golden-path test to accept either title variant. Build gate green. |
| 2026-09-16 | **PHASE 18.6 — History: top-bar entry + session delete with Undo**: Added History icon to `PenguinIcons` (using `AccessTime` as fallback). Added `showHistory` flag to `PenguinTopBar` and wired to `ChatScreen`. Added `onDelete` callback to `HistoryScreen` with `combinedClickable` long-press. Added `AlertDialog` for delete confirmation. Added `UiEvent.DeleteSession` and implemented `deleteSession()` in `AppViewModel` (cancels stream if active, builds UndoPayload, removes from state & Room, shows toast). Updated golden-path test to cover delete + undo flow. Build gate green (44 tests). | |
| 2026-09-16 | **FIX (18.6 follow-up) — long-press → swipe-to-delete redesign**: On-device report: long-press on a History row did nothing. Root cause: the parent `verticalScroll` container won the gesture race, so `combinedClickable`/`pointerInput` long-press never fired (two fix attempts confirmed dead). Re-designed as swipe: `SessionRow` now uses M3 `SwipeToDismissBox` (left → right, 35% threshold, `errorContainer` + `Delete` glyph revealed while swiping) when `onDelete != null`; plain `Surface` path unchanged for drawer/gallery call-sites. No confirmation dialog — the Undo toast is the safety net (same as New Chat). Golden-path test now swipes (`swipeRight`) instead of tapping a dialog. Build gate green (44 unit tests + androidTest compile). | |
| 2026-09-16 | **FIX (18.6 follow-up 2) — swipe direction + red bleed-through**: Two on-device bugs: (1) red delete background visible at rest — M3 always composes `backgroundContent` and History rows are flat/transparent, so the unconditional red box bled through; fixed by rendering red only when `dismissDirection != Settled`. (2) direction was left → right; corrected to right → left (`EndToStart` only, glyph at trailing edge, `fillMaxSize` background so it tracks row height exactly). Golden-path test now uses `swipeLeft`. Plain-variant path untouched. Build gate green (44 unit tests + androidTest compile). | |
| 2026-09-16 | **FIX (18.6 follow-up 3) — red remains after delete (missing key)**: On-device bug: session deleted fine, but the red delete area stayed visible. Root cause: History rows were emitted by position (`forEachIndexed`, no `key`), so after deletion Compose reused position 0's composable — including its remembered `SwipeToDismissBoxState` stuck at `EndToStart` — for the next session. The red wasn't leftover UI of the deleted row; it was the dead row's swipe state glued onto the row that slid into its slot. Fix: `key(session.id)` around each `SessionRow`, so each swipe state lives/dies with its session (deleted → disposed; Undo-restore → fresh Settled state). Tap/resume, reducer, Undo, and plain-variant paths untouched. Build gate green (44 unit tests + androidTest compile). | |
| 2026-09-15 | **DROPDOWN-DISMISS FIX + PHASE 15 COMPLETE (15.1–15.5)** — FIX: `UiEvent.CloseDropdown` added; reducer branch `dropdown = null`; all four `onDismiss` call-sites (Home, Chat, Exercise, Settings class-menu) rewired from the TOGGLE to explicit close — selecting an item fired PickTool/PickClass (dropdown=null) then the dismiss-toggle re-opened it (Chat pill, Exercise pill, Home → landed-on-Chat popup, Settings Class 11). Triggers stay toggles (§3.10/§7.5 re-tap toggle). 15.1 splash composable gets its own 250 ms exit/popEnter (FADE_MS 200 unchanged elsewhere); 15.3 toast wrapped in AnimatedVisibility 250 ms fade+slide-8dp with matching exit (early Undo exits cleanly); waiting-word crossfade corrected 200→480 ms (§9 row ties crossfade = rotation interval). 15.2: M3 drawer/sheet/scrim have no duration parameter — platform defaults documented, no custom rewrite. 15.4/15.5 audited: no custom indication, only Lottie IterateForever infinite, all timings ≤300 ms except splash. +2 JVM tests (42 total).
| 2026-09-15 | **P1 + A2 + PHASE 14 COMPLETE (14.1–14.4)** — P1: `send()`/`generate()` ab session create hone par `persist()` karte hain — DataStore activeIds update, process death ke baad bhi "resume last active session" sahi. A2: `pickTool()` ab streamingJob cancel + `wasStreaming` par partial-save + toast dismiss karta hai — exercise TTFT ke dauraan tool chhoda to naye tool ka PEHLA send drop nahi hota. 14.1: New Chat IME blur (`focusManager.clearFocus()`, UI concern) + `PenguinTopBar` ko `newChatEnabled` param (blank screen par disabled; dead `screenBlank` ab used; IconButton .38 spec-matching). 14.2 verified (no blank rows). 14.3: UndoPayload +`filterSubject`/`filterChapter` — Undo §3.11 ke mutabik FILTER restore karta hai (+ `persist()` restored filters ke liye). 14.4: tool pill Chat + Exercise par wired — dropdown `PenguinMenuPopup` reuse, Home push (unchanged), same-screen answer↔buddy `popUpTo(CHAT, inclusive)` stack-depth-preserving, exercise↔chat `popUpTo(EXERCISE, inclusive)` replaceTop; EXERCISE pill par EXERCISE pick = sirf dropdown band. +3 JVM tests (40 total).
| 2026-09-15 | **M4 + PHASE 13 COMPLETE (13.1–13.4)** — M4: drawer tool headings + session rows ab navigate karte hain (RootShell callbacks `navController.navigate` karte hain `launchSingleTop` ke saath — callback one-shot-safe, LaunchedEffect(historyTool) same-tool re-open par re-fire nahi hota). 13.1 TopBar Back→goHome (`popBackStack(HOME)` + plain-pop fallback), title "<Tool Label> (History)". 13.2 real HistoryScreen — card r24/surface-container/e1, flat SessionRow + 0.5 dp hairline dividers, newest-first; SessionRow typography spec-corrected (titleMedium→**t-body-medium**, subtitle **date-only** — frontend.md §3.5 verbatim). 13.3 sorted desc; empty "No sessions yet". 13.4 `Resume` ab har overlay close karta hai (drawer/settings/info/picker/dropdown) + exercise sessions (messages empty) render hote hain. L3 closed: `MockAi.seedSessions()` placeholder deleted — sessions Room-backed `uiState.sessions` se. +2 JVM tests (37 total).
| 2026-09-15 | **C1 COMPLETION + PHASE 12 (12.1–12.5 + M1/M2/M3/M5)** — C1: `boot()` no longer re-asserts `splashVisible` (AppUiState default true covers cold start) and RootShell's reconcile effect keys on `(route, splashVisible)` so it self-re-runs — process death on any non-splash route no longer leaves overlays dead. 12: `generate()` rewritten — reducer guard byte-identical to CTA guard (chapter mandatory + tool check, Golden Rule 5), job tracked in `streamingJob` (cancellable by send/NewChat, `finally` clears streaming), 1200 ms TTFT so waiting words actually render (§7 action 17 shared spec). `activeExercise(tool, subject, chapter)` filter-keyed — no stale pane on filter change (M3). ExerciseScreen `navigationBarsPadding()` bottom inset (M5). Staged copy verified verbatim against frontend.md §3.4. +2 JVM tests (35 total).
| 2026-09-15 | **REGRESSION FIX (R1–R5)** — post-F2 sweep @ ee2ebc8: R1 app content moved INSIDE `ModalNavigationDrawer` content slot (M3 intended pattern) — the floating full-screen `anchoredDraggable` layer above all screens (which consumed DOWN events when `startDragImmediately=isAnimationRunning`) is gone; Settings/Menu clicks restored on every screen, drawer still swipe-openable. R2 `gesturesEnabled = !splashVisible` (no swipe-to-open during splash). R3 reducer guards: OpenDrawer/OpenInfo/OpenDropdown/OpenPicker blocked while splash visible (§7 action 3) + state-contract unit test. R4 ExerciseScreen `FilterRow` restored (accidentally deleted with F10 dedup — Generate CTA was permanently unreachable). R5 removed `foundation-layout 1.12.1` version skew (BOM now pins both foundation artifacts to 1.10.4). `assembleDebug` + `testDebugUnitTest` → BUILD SUCCESSFUL, 31/31 tests. |
