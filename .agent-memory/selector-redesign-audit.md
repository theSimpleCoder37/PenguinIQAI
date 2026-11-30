# Compact Selector Redesign — Batch 0 Audit

> **Phase:** 18.12 · **Date:** 2026-11-29 · **Branch:** `test-branch` · **HEAD:** `7e3b8e8`  
> **Scope:** Batch 0, read-only. No product code changed.  
> **Device:** TB336FU, 1280×800 dp landscape, density 320, font scale 1.0.  
> **Status:** audit complete; implementation approved and installed, then refined after owner QA.  
> **Outcome (2026-11-29):** the 800 dp recommendation was rejected visually as a centred portrait
> box and reverted to the prior **1000 dp** adaptive cap. Selector chips shipped as **filled 12 dp
> form controls** (not transparent pills) to separate them from the tool pill, with the outer ripple
> removed so the 48 dp hit box never flashes as a rectangle. The measurements below remain the
> Batch 0 record; D-031/D-032 are the final decisions.

---

## 1. How the numbers were obtained

- Device facts: `adb shell wm size` = 1600×2560, `wm density` = 320, font scale = 1.0.
- Layout facts: the owner-provided screenshot `9afb61f9-…-e0573a10-…png` (2000×1250 px) at
  1.5625 px/dp, plus the exact Compose tokens and padding in the source.
- The screenshot is a real in-app chat frame. I did **not** tap through the owner's session and
  did **not** run Layout Inspector, because that would have required operating the app. The dp
  values below are pixel-boundary measurements cross-checked against source tokens, not guesses.
- The 2000 px screenshot is a 0.78125× downscale of the 2560 px physical width; 1.5625 px = 1 dp.

---

## 2. Current vertical layout (landscape tablet)

| Band | Screenshot y (px) | Height (dp) | Source / note |
|---|---:|---:|---|
| Status bar | 0–61 | 39 | system inset |
| Top bar | 61–161 | 64 | `TopBarHeight`; status is outside the 64 dp row |
| Subject/chapter block | 161–298 | 88 | label 16 + gap 4 + field 48 + top 8 + bottom 12 |
| Buddy mode block | 298–411 | 72 | outer vertical padding 12 + pill 48 |
| First content (bubble) | 436 | — | list top padding 16 |
| Chat viewport | 411–1114 | **450** | list start → composer top |
| Composer + bottom gutter | 1114–1250 | **87** | 56 composer + 16 spacer + 15 nav inset |

**Measured header:** 39 + 64 + 88 + 72 = **263 dp from window top**.  
**Content-only header:** 64 + 88 + 72 = **224 dp** (without the status bar).  
**Answer viewport:** **450 / 800 = 56.3%** of the window.

The task brief's “~320 dp” premise is therefore **~57 dp too high**. Even if both old blocks are
removed and one 48 dp row is added, the real saving is **~96 dp**, not 190–210 dp. This is the
main reason the stated “75–80% viewport” target cannot be reached by this change alone.

---

## 3. Current horizontal layout / left edges

At 1280 dp the reading column is 1000 dp: x = 140 → 1140; 16 dp inner padding gives x = 156.

| Element | Left edge | Right edge | Alignment |
|---|---:|---:|---|
| Top-bar leading icon | 8 | 56 | screen chrome |
| Top-bar trailing icon | 1224 | 1272 | screen chrome |
| Subject/chapter fields | 156 | 1124 | 16 dp inside 1000 dp column |
| Buddy mode toggle | 500 | 780 | **centred**, 280 dp max |
| AI text / list content | 156 | 1124 | 16 dp list padding |
| Composer surface | 156 | 1124 | same column, 16 dp inset |
| Composer text | 208 | — | after 48 dp attach icon + 4 dp row padding |
| User bubble | variable | 1124 | right-aligned |

**Exact inconsistency:** the selector row and the answer/composer share x = 156, but the mode
toggle floats at x = 500. Moving mode into the composer removes that outlier. The top-bar icons
are deliberately screen-edge chrome; they are not content anchors.

---

## 4. Reading width and line length

Current text width is **968 dp** (1000 − 2×16). The screenshot's long Hinglish line held
**118 characters in 888.5 dp**. Manrope 400 at 16 sp averages **7.32 dp/character** for normal
English, so a full 968 dp line is ~128–132 characters.

| Column cap | Text width | Approx. chars/line |
|---:|---:|---:|
| 720 | 688 | ~94 |
| 760 | 728 | ~100 |
| 800 | 768 | ~105 |
| 840 | 808 | ~110 |
| 1000 (current) | 968 | ~128–132 |

**Conclusion:** 60–75 characters needs roughly **440–565 dp of text**, i.e. a 470–600 dp column.
None of the proposed 720–840 caps can meet that while keeping 16 sp body text and 16 dp padding.
The range is still worth using: it meaningfully shortens lines without making the tablet look
like a phone. **Recommendation: 800 dp** (default in the brief), which removes 200 dp of line
length and leaves 240 dp margins on the 1280 dp tablet. 720 is the stricter alternative (~94
chars); 840 is only a token reduction vs 800.

---

## 5. Corner-radius inventory

| Token / value | Current uses | Role today |
|---|---|---|
| 999 / 100 | tool pill, segmented pill, sheet handle, citation badge | pills / circles |
| 24 (`R_XL`) | composer, bottom-sheet top, drawer, exercise card | large surfaces |
| 16 (`R_LG`) | user bubble, tool cards, dropdown menu, diagram cards | medium surfaces |
| 12 (`R_MD`) | primary/tertiary/outline buttons, dropdown fields, attach chip, picker fields, menu rows, toast | controls / small surfaces |
| 8 (`R_SM`) | citation-link press background, inline code | tiny marks |

This is **five visible families**, exactly the fragmentation in the brief. `CircleShape`
(mascot plates, icon plates) is not a rounded-rectangle family and stays.

**Proposed two roles:**
1. `PillShape` (999) for interactive pills/chips (selector chips, mode chip, tool pill, segmented).
2. `SurfaceShape = RoundedCornerShape(16.dp)` for every rounded-rect surface (bubble, cards,
   sheet top, composer, drawer, exercise card, toast, fields/buttons/menu rows).

**Why 16, not 24:** 16 is already `BubbleShape`; a one-line user bubble at 24 dp becomes a
stadium (height ≈46 dp), blurring the “surface vs pill” distinction. Choosing 16 keeps the
bubble rectangular. The visible cost is that sheet/composer/drawer corners go 24 → 16. Choosing
24 is the alternative if the owner prefers softer sheets and accepts the bubble change.

Markdown/diagram internals (`8`, `4`, diagram card `16`) are out of scope and must not be
touched, per the task guardrail.

---

## 6. Filled-accent / colour audit

| Location | Current treatment | Verdict |
|---|---|---|
| Chat Buddy mode, selected segment | **filled `secondary`** (orange/brown) | **violation** — the loudest control on the answer screen |
| Send icon (enabled) | primary tint, no filled button | allowed; becomes the strongest accent after mode is quieted |
| Generate Exercise CTA | filled `tertiary` | allowed — it is that screen's single primary action |
| Primary buttons | filled `primary` | allowed — primary action |
| Home class badge | pale `primaryContainer` | informational, not a control; leave |
| Tool-card icon plate, citation badge | pale `primaryContainer` | informational/decorative; leave |
| Usage bar fill | primary/error | data visualisation, not an action; leave |

Only the chat mode segment is a real competing accent. `SegmentedPill` is still used by the
Theme setting in Settings; removing the chat call site does not remove the component.

**Proposed selector container:** transparent, **1 dp `outline` border**, no fill, no elevation,
`PillShape`. This is the safer of the two allowed options: the light-theme outline is 3.56:1 and
the dark-theme outline is 3.44:1 against their backgrounds, while a low-alpha surface fill is
only ~1.1:1 and would be nearly invisible without a border. Text is `onSurface` (15.8:1 light /
16.2:1 dark); the caret uses `onSurfaceVariant` (5.5:1 light / 7.6:1 dark).

---

## 7. What is actually wrong today

1. **Height:** the two labelled fields consume 88 dp; the mode block adds 72 dp. The header is
   263 dp including status, leaving 450 dp for reading (56.3%).
2. **Hierarchy:** two 48 dp white boxes are the strongest objects on the screen, before the answer.
3. **Mode accent:** the filled orange Hinglish segment is louder than the answer and than Send.
4. **Left edge:** the mode control floats at x = 500 while content starts at x = 156.
5. **Shape:** five radius families; selector fields (12 dp) do not match the tool pill (full) or
   the composer (24 dp).
6. **Width:** 968 dp text produces ~128 characters per line; the screenshot's measured line was
   118 characters.
7. **Docs counts:** `docs/project-context.md` line 194 says “49 files / 607 tests”, while lines
   500 and 557 correctly say “51 files / 630 tests”. Fix in Batch 6.

---

## 8. Reuse plan (no new navigation pattern)

- Keep the public `FilterRow(subject, chapter, onOpenSubjectPicker, onOpenChapterPicker,
  chapterOptional)` contract; replace only its internals.
- Keep the existing `PickerSheet` overlay. `OpenPicker(SUBJECT/CHAPTER)` already clears the
  query, and the single `picker` field guarantees only one overlay at a time. Selecting closes
  it; dismissing leaves the value unchanged.
- Do **not** use `PenguinMenuPopup` for chapters: it has no search and no scroll, and 16 chapters
  at 48 dp can exceed an 800 dp screen. `PickerSheet` already has search, scrolling, numbering
  and the whole-subject pseudo-item (correctly omitted for Exercise at line 892).
- “Anchored to the chip” will be logical anchoring (the tapped chip chooses the sheet kind), not
  a spatial popup. A spatial popup would need new search/scroll behaviour and is outside this scope.
- `PickSubject` already resets `chapter = null` and persists (AppViewModel 402–405).
- `PickChapter` already persists and allows null for “All chapters” (406–409).
- `SetMode` already persists through the existing `buddyMode` key (415–418). No new Room or
  DataStore key is needed.
- Streaming snapshot already captures `buddyMode` at send time (line 934); toggling mode during
  a stream changes the next request only, not the in-flight one.

---

## 9. Proposed compact selector geometry

| Property | Proposal |
|---|---|
| Row | one row, `heightIn(min = 48.dp)`, 8 dp top + 8 dp bottom (content header 64 dp) |
| Visual chip | `heightIn(min = 32.dp)`, `PillShape`, 12 dp horizontal / 6 dp vertical |
| Touch target | 48 dp outer `Box`, whole chip clickable; caret is not a separate target |
| Gap | 8 dp (`S2`) |
| Width | content-sized; compact max 45% of available row; wide max 55%; no weights, no fill |
| Overflow | single line, `TextOverflow.Ellipsis`; wide row has horizontal-scroll fallback only if both caps collide |
| Labels | value-only: `Subject` / `All chapters` / `Chapter` (required Exercise) and the real value |
| Captions | none; no “Subject” / “Chapter · optional” labels above the chips |
| Container | transparent + 1 dp `outline`, no elevation |
| A11y | one node per chip; full untruncated value + role + action in `contentDescription` |

**Compact cap math:** at 360 the row is 328 dp; 45% = 147.6 → **148 dp** (roundToInt); two caps + 8 dp gap = 304 dp, fits.
At 320 the row is 288 dp; 45% = 129.6 → **130 dp** (roundToInt); two caps + gap = 268 dp, fits. No wrap is ever needed.
At tablet widths the 55% cap lets the longest real chapter (44 characters,“Electromagnetic Waves
and Communication System”, ~354 dp) fit at 800 dp because 55% of 768 = 422 dp. Subject values
are short (longest real subject is “Chemistry”, 9 characters).

**Label widths at 14 sp bold (measured with the bundled Manrope 700):** Chemistry 70.7 dp,
All chapters 80.5 dp, Redox Reactions 113.9 dp, longest chapter 353.9 dp. With 24 dp padding and
an 18 dp caret + 4 dp gap, “Chemistry” needs ~117 dp and fits a 360/320 compact cap; the longest
chapter ellipsizes as intended.

**Height at large font:** `heightIn(min = 32.dp)` rather than a hard 32 dp, so a 2× font scale
grows the visual chip instead of clipping. Value changes never change the height; font-scale
changes may. This is the only way to satisfy both “fixed row” and “large font must not clip”.

---

## 10. Proposed Buddy mode control

- Only on `Tool.BUDDY`; absent on Answer and Exercise.
- Composer footer **below** the input surface, not in the header.
- Visual 28 dp `PillShape`, transparent + same 1 dp outline, `labelSmall` (12/16), text
  `⇄ Hinglish` or `⇄ English`; 48 dp touch target.
- No sheet: a tap toggles directly through `SetMode`; existing persistence writes `buddyMode`.
- A11y: “Reply language: Hinglish. Tap to switch to English.” (and the reverse).
- Because it is a footer, it does not overlap a 3-line draft or the attachment chip; `imePadding()`
  keeps it above the keyboard.

**Height impact:** moving 72 dp out of the header helps, but a 48 dp footer gives back 48 dp.
With the selector row at 64 dp, the projected header is 167 dp including status (was 263), and
the composer block grows by ~32–48 dp. Reading becomes roughly **498–530 dp (62–66%)**, depending
on the exact footer height and whether the existing 16 dp bottom spacer is reused. It will not
reach 75–80% without also shrinking the 64 dp top bar or the composer, both outside this task. I
will measure the real value after Batch 3 and report it before install.

---

## 11. Edge-case handling plan (the task's 27 cases)

| Group | Cases | Handling |
|---|---|---|
| Data states | 1–5 | Long values ellipsize; `chapter == null` → “All chapters” only when optional; `subject == null` → “Subject” and chapter disabled; Exercise uses “Chapter” + required a11y, and the sheet already omits whole-subject for Exercise |
| Picker interaction | 6–9 | One `picker` state; opening replaces the kind; dismiss leaves values; `PickSubject` resets chapter in the existing reducer |
| Lifecycle | 10, 18 | Values come from `AppUiState`/prefs; picker is transient and may close on rotation/process death; no new persisted state |
| Layout | 11–14 | `heightIn` not fixed visual height; one line + ellipsis; compact 45% / wide 55%; horizontal scroll only if both caps collide |
| Mode | 15–17 | Buddy-only; toggling does not touch the in-flight snapshot; explicit target mode avoids double-toggle ambiguity |
| Composer | 19–24 | Footer stays below a max-3-line draft; no overlap with attachment chip; `imePadding`; empty/error/streaming states do not move it |
| Theme / a11y | 25–27 | Outline 3.44:1 dark / 3.56:1 light; full value in semantics; verify TalkBack and 2× font in manual QA |

---

## 12. Owner decisions before Batch 1

1. **Reading width:** 720 / 760 / **800 (recommended)** / 840. 800 = ~105 chars; 720 = ~94.
2. **Chip meaning:** **value-only (recommended)** / small leading icon / muted inline prefix.
   Value-only is allowed by §8.2 and saves ~22 dp per chip at 360. The task's §3.1 text mentions
   icon-or-prefix but §8.2 explicitly lists value-only; I am treating §8.2 as the decision menu.
3. **Container:** **quiet outline (recommended)** / low-alpha fill.
4. **Surface radius:** **16 dp (recommended)** / 24 dp.
5. **Sheet vs spatial popup:** **existing PickerSheet (recommended)** / build an anchored popup
   (needs new search + scroll work; not recommended for 16 chapters).
6. **Height expectation:** accept the measured ~62–66% reading share, or approve additional
   top-bar/composer reduction (out of scope).

Defaults above will be used if the owner simply says “approved”.

---

## 13. Files expected to change (not yet changed)

- `ui/components/FilterRow.kt` — chip UI + pure model helpers.
- `ui/components/PenguinButtons.kt` — radius role / retain dropdown for picker/settings.
- `ui/screens/PlaceholderScreens.kt` — remove header mode block, pass mode to composer, width.
- `ui/components/ChatWidgets.kt` — composer footer + mode chip.
- `ui/theme/Dimens.kt` — `ReaderMaxWidthDp`, selector tokens.
- `ui/theme/Shape.kt` — `SurfaceShape`, `SheetTopShape` / bubble role.
- `ui/components/PenguinSheets.kt`, `PenguinDrawer.kt`, `PenguinTopBar.kt`, `ToolCard.kt`,
  `PenguinDropdownMenu.kt`, `PenguinToast.kt` — only radius-role changes in Batch 5.
- `app/src/test/...` — pure label/width tests; token test updates.
- `docs/project-context.md`, `.agent-memory/*` — Batch 6.

**Not touched:** ViewModel request flow, streaming/scroll, markdown, `StreamingPatchGate`,
`StreamingRenderCache`, `PhaseQueue`, cache window, diagrams, citation index, prompts, Room,
DataStore keys, dependencies, animations.

---

## 14. Git state at audit time

`git status --short` was clean before this file. HEAD is `7e3b8e8`; prior work is pushed.
This audit file is the only new file. No product code, tests, or docs were edited.
