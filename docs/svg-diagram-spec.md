# SVG Diagram Specification — PenguinIQ AI

> **Purpose:** the single reference for how diagrams are produced, validated and rendered.
> Everything here is grounded in the shipped code, not in generic SVG documentation.
>
> **Last verified:** 2026-11-24 · branch `svg-test` · KSVG `1.0.0-beta03` · minSdk 26
> **Code of record:** `ui/markdown/SvgBlocks.kt`, `ui/markdown/DiagramRenderer.kt`,
> `ui/markdown/DiagramBlock.kt`, `assets/prompts/*_v3.txt` (§ "Diagrams (SVG)")
> **Tests of record:** `SvgBlocksTest`, `SvgQualityTest`, `SvgParseTest`,
> `DiagramSubjectFixturesTest`, `PromptDiagramTest`, `DiagramRenderTest` (device)

---

## 1. Pipeline

```
model output
   │
   ├─ 1. extractSvgBlocks()        fence (svg / xml / html / svg+xml) or bare <svg>…</svg>
   │                               → Text / Diagram / DiagramOpen / DiagramInvalid blocks
   ├─ 2. SvgSanitizer.check()      safety + budget allow-list (rejects → friendly card)
   ├─ 3. SvgSanitizer.repair()     optional: strip <style>/<filter>/<image>/animate*, re-validate
   ├─ 4. SvgQuality.polish()       optional: drop unusable leaves, clamp font sizes
   ├─ 5. KsvgDiagramRenderer       parse off-main (1.2 s timeout), LRU(24) by SHA-256
   ├─ 6. DiagramBlock              card (aspect-fit) → full-screen viewer (pinch 1–4×)
   └─ 7. DiagramRequest + retry    explicit visual request + no figure → ONE diagram-only call
```

Step order matters. Extraction runs **before** `normalizeMathDelimiters`, so an SVG's literal
`$` is never rewritten by the math pipeline. Steps 2–4 never throw and never surface raw XML to
the student.

---

## 2. Renderer capabilities (KSVG, verified)

Verified by reading the packaged `ksvg-1.0.0-beta03.aar` and by the subject fixtures test.

| Capability | Status | Notes |
|---|---|---|
| Shapes: `rect`, `circle`, `ellipse`, `line`, `polyline`, `polygon`, `path` | **Supported** | `path` supports arcs (`A`), beziers, `Z` |
| `g`, `defs`, `title`, `desc` | **Supported** | `<title>`/`<desc>` power the TalkBack label |
| `linearGradient`, `radialGradient`, `stop` | **Supported** | referenced as `fill="url(#id)"` |
| `marker` + `marker-end` | **Supported** | the only correct way to draw arrowheads |
| `use` + `symbol` | **Supported** | reusable organelle/component shapes |
| `clipPath` | **Supported** | `clip-path="url(#id)"` |
| `mask`, `pattern` | **Supported** | hatching for regions; tested |
| `text`, `tspan`, `textPath` | **Supported** | `tspan` supports `x`/`dy` line breaks |
| `transform` (`translate`, `rotate`, `scale`) | **Supported** | on `<g>` and shapes |
| `preserveAspectRatio` | **Supported** | default `xMidYMid meet` → **letterbox, never stretch** |
| `image` | Supported by KSVG, **banned here** | external/data URLs are a security and privacy risk |
| `style` element, CSS classes | Supported by KSVG, **banned here** | presentation attributes only, so the contract stays deterministic |
| `filter` / `fe*` | Supported by KSVG, **banned here** | GPU/CPU cost with no learning benefit; `repair()` strips them |
| `animate*` | Supported by KSVG, **disabled here** | `parseAnimations = false`; content must be static |
| `switch`, `foreignObject`, `a`, `iframe` | Not used | banned by the allow-list |

### Parser configuration (security — do not weaken)

```kotlin
SVG.getFromString(
    svg = document,
    parseAnimations = false,
    loggerContext = SilentLogger,        // nothing from model output reaches logcat
    externalFileResolver = null,         // no file/network access
    isInternalEntitiesEnabled = false,   // no entity expansion (billion laughs)
)
```

The sanitiser runs **twice**: at extraction and again inside `KsvgDiagramRenderer.parse`.

Drawing uses one `KSVGDrawable` per parsed document, not `SVG.renderToCanvas()`: the latter
rebuilds KSVG's complete render scene on every call. The drawable's scene is prewarmed once on
`Dispatchers.Default` (a 512 px software `Picture` whose recording is discarded), so a card or
fullscreen frame only updates the viewport and replays the cached tree. Debug-device measurement
on TB336FU: first draw **42.15 ms** before, **1.92 ms** on the main thread after prewarm; later
draws **1.65 ms**. Prewarming is best-effort: if it fails, the first normal draw still builds the
scene, so visual output and fallbacks are unchanged.

---

## 3. Sanitiser (reject) rules

`SvgSanitizer.check()` returns `null` for renderable, otherwise a `SvgRejectReason`.

| Rule | Limit / value | Reason on failure |
|---|---|---|
| Document size | ≤ 64,000 chars (contract soft budget: 14,000) | `TOO_LARGE` |
| Elements | ≤ 300 (contract soft budget: 90) | `TOO_MANY_ELEMENTS` |
| Nesting depth | ≤ 16 | `TOO_DEEP` |
| Element allow-list | see §2 | `UNSUPPORTED_TAG` |
| `on*=` attributes | forbidden | `FORBIDDEN_ATTRIBUTE` |
| `href`/`xlink:href` | local `#fragment` only | `EXTERNAL_REFERENCE` |
| `data:` anywhere | forbidden | `EXTERNAL_REFERENCE` |
| `<!DOCTYPE>`/`<!ENTITY>`/`<?xml-stylesheet?>` | forbidden | `DECLARATION` |
| Root documents | exactly one `<svg>` | `NOT_SVG` |
| Missing `</svg>` | forbidden | `INCOMPLETE` |
| Empty payload | forbidden | `EMPTY` |
| Not an SVG document | forbidden | `NOT_SVG` |

## 4. Repair rules (rescue, never weaken)

`SvgSanitizer.repair()` is tried only after a rejection. It deletes decorative markup and
re-validates with the same allow-list:

- `<style>…</style>`, `<filter>…</filter>`, `<foreignObject>…</foreignObject>`, `<script>…</script>`
- `animate*` elements
- `<image …>`, `<iframe …>`
- `filter="…"` attributes

A repair is accepted only if the result passes `check()` **and** still contains a drawable shape
(`rect|circle|ellipse|line|polyline|polygon|path|text|tspan|use`). A repair that empties the figure
is discarded, so a hostile or degenerate document still ends in the friendly card.

## 5. Quality polish rules (fix, never reject)

`SvgQuality.polish()` is additive. A clean document is returned **byte-identical**.

| Condition | Action |
|---|---|
| `<text></text>` or self-closing `<text/>` | drop that element |
| `<text>` missing `x` or `y` | drop (it would paint at the origin, over the figure) |
| `font-size` < 8 | clamp to 12 |
| `font-size` > 48 | clamp to 24 |
| `NaN`/`Infinity` in an attribute | drop that element |
| negative `width`/`height`/`r`/`rx`/`ry` | drop that element |
| every discrete element dropped | return the original document unchanged |
| element/label painted outside the declared `viewBox` | expand the `viewBox` to include it (+8 units margin, capped at 2× growth) |

### Why "diagrams get cut in the card"

SVG clips to the viewport, and KSVG honours that (`Canvas.clipRect` in `Renderer.renderDocument`).
The prompt asks for an 8-unit margin, but a model sometimes draws a label baseline at `y="4"` or a
shape past the right edge. `SvgQuality.fitViewBox()` therefore measures what it can (text extents
estimated from `font-size`/`text-anchor`, plus rect/circle/ellipse/line/polyline/polygon) and grows
the `viewBox` to include it. It only expands, never shrinks; documents containing any `transform`
are left untouched (a transformed shape's painted position cannot be derived from attributes), and
growth is capped at 2× per axis so a wild coordinate cannot shrink a figure to a dot. A card that is
too short does **not** cut content — it letterboxes it (see §8).

Shapes keep their original closing form: `<path …></path>` stays an open/close pair (rewriting it
to `<path …/></path>` would make the document ill-formed and lose the whole figure). Covered by
`SvgQualityTest.explicit_closing_tags_are_preserved`.

## 6. Authoring contract (what the model is told)

The authoritative text is the shared `## Diagrams (SVG)` section in each prompt asset, which is
**byte-identical across all three prompts** (enforced by `PromptContractTest`).

- Block: fenced code block with info string `svg`, exactly one `<svg>` element inside.
- Root: `xmlns="http://www.w3.org/2000/svg"`, `viewBox="0 0 W H"` with W/H 200–800. No `width`,
  no `height` (the app fits to screen width and keeps the aspect ratio).
- Budgets: up to **3 diagrams per answered question** (exercise sets may use **1–4 stimulus figures**), **90 drawn elements** and **14,000 chars** each.
- Palette: `#1F2A37` outline, `#2563EB` accent, `#0EA5E9` highlight, `#6B7280` muted,
  `#FFFFFF`, light accent tint `#E8F1FF`. At most three colours plus white per figure.
- Text: `font-family="sans-serif"`, `font-size` 12–16, `x`/`y` always present, ≤ 10 words per
  `<text>`, ASCII only (formulas as `CO2`, units as `m/s`, Greek as words).
- Accessibility: `<title>` (≤ 60 chars) and `<desc>` (≤ 160 chars, one sentence) first.
- Placement: in an explanation, immediately after the paragraph that introduces it (never
  before the text); in an exercise, immediately before the question it belongs to. Never in a
  list item, a table cell or a blockquote.

### Explicitly forbidden

ASCII art, box-drawing characters, mermaid/PlantUML/Graphviz, emoji pictures, "diagram in words",
LaTeX or `$` inside SVG, external fonts, CSS classes, script/style/image/foreignObject/filter,
animation, and any document the rules cannot express.

---

## 7. Subject expectations

| Subject | Required accuracy | Typical figures |
|---|---|---|
| Physics | Vector direction, circuit topology, ray geometry, axis labels and units | circuit with meters, ray diagram, free-body diagram, apparatus, v–t/x–t graph |
| Chemistry | Valence, bond order, charges, geometry, atom connectivity, electron movement | structural formula, benzene ring, apparatus, energy-level diagram, titration curve |
| Mathematics | Coordinates, scale, symmetry, correct curve shape, marked points | function graph, construction, vector triangle, 3-D figure |
| Biology | Orientation, relative position, correct labelled parts, textbook layout | organ/cell cross-section, cycle, food web, growth curve |

Regression fixtures for all four live in `DiagramSubjectFixturesTest`; they must stay green.

---

## 8. Rendering and accessibility

| Aspect | Behaviour |
|---|---|
| Card size | height = width / aspectRatio, clamped 130 dp … 52 % of screen height |
| Clamped figures | letterboxed by `preserveAspectRatio`; **never stretched** |
| Card surface | fixed light paper (`#FBFCFE`) in both themes — the contract draws dark ink on light |
| Tap | opens a vector full-screen viewer: pinch 1–4×, pan, double-tap to fit, close button |
| TalkBack | `<title>` → `<desc>` → "Diagram N"; `<title>` is also the viewer caption |
| Zoom bounds | pan is clamped to the hidden area so a zoomed figure can never be dragged off-screen |
| Layout stability | the card reserves its final height from the `viewBox` **before** parsing (`svgViewBoxAspect`), and an open fence carries the same hint, so a diagram never reflows the answer mid-stream |
| Clipping | the root `viewBox` is fitted to the figure's own geometry, so edge labels/shapes are not clipped by the viewport |
| Streaming | open fence shows a quiet skeleton + "Drawing diagram…"; raw XML is never shown |
| Failure | "Diagram incomplete — try regenerating." / "This diagram used unsupported content…" / "This diagram couldn't be drawn." |

---

## 8b. Diagram-request retry (P1)

Prompts ask for diagrams eagerly, but a model can still answer "draw a labelled diagram of X" in
prose. In that case the app makes **one** extra, bounded call and appends the result.

| Aspect | Behaviour |
|---|---|
| Detection | `DiagramRequest.needs(query, answer)` — pure, deterministic, Hinglish-aware (`diagram`, `draw`, `label`, `graph`, `plot`, `circuit`, `structure of`, `chitra`, …) |
| Preconditions | tool is Answer or Buddy; answer ≥ 160 chars; the answer contains no renderable `Diagram` block |
| Call | same tool system prompt (no duplicated diagram rules) + a user turn asking for exactly one fenced SVG; `maxOutputTokens` 3072, temperature 0.2 |
| Accept | only a document that passes sanitise → repair → polish; fence capped at 20,000 chars; first diagram only |
| Failure | silent — the original answer is kept, no error UI, no status change |
| Cost | at most one extra generation per answer, only when the student explicitly asked for a visual |

Covered by `DiagramRequestTest`.

## 9. Why a diagram may not appear

Check in this order:

1. **Detection** — was the fence info `svg`/`xml`/`html`/`svg+xml`, or a bare `<svg>…</svg>`?
   Indented (4+ spaces) or fenced code examples are intentionally ignored.
2. **Sanitiser** — `<script>`, `<image>`, `data:`, a second `<svg>`, > 300 elements, > 64 KB,
   or a non-fragment `href` produce the friendly card (see §3).
3. **Repair** — decorative markup is stripped; if nothing drawable remains the card stays invalid.
4. **Parse** — malformed XML, unsupported syntax, or a > 1.2 s parse returns "couldn't be drawn".
5. **Rendering** — a draw exception is swallowed and logged (reason + size only, never content).
6. **Retry** — if the student explicitly asked for a visual, P1 retries once (see §8b) and appends
   the figure; if that also fails, the text answer stands alone.

---

## 10. Testing

```bash
./gradlew :app:testDebugUnitTest                       # extraction, sanitiser, repair, polish, fixtures
./gradlew :app:assembleDebugAndroidTest                # compiles DiagramRenderTest (device ink tests)
./gradlew :app:connectedDebugAndroidTest               # device run; see known-issues KI-T1 (wireless ADB)
```

`DiagramRenderTest` asserts real ink is drawn for a simple figure and for a dense figure using
gradients, `clipPath`, `use` and `transform` — a placeholder card would fail those pixel checks. It
also draws a 2:1 document into a square bitmap and checks the top/bottom letterbox stays
transparent, guarding the cached-drawable path against stretching.

---

## 11. Changing this system

1. Prompt contract changes: edit all three assets identically, bump prompt keys, update
   `PromptContractTest` rule list, and re-run `PromptDiagramTest` (it validates the prompt's own
   worked example through the real sanitiser + parser).
2. Allow-list changes: extend `SvgSanitizer.ALLOWED_TAGS` **only** after adding a subject fixture
   that proves KSVG renders it, and update §2/§3 here.
3. Renderer swap (e.g. a different library): implement `DiagramRenderer` (`parse` + `draw`) and
   keep `SvgQuality`/`SvgSanitizer` unchanged; the UI depends only on the interface.
4. Never add `fallbackToDestructiveMigration()` or any other destructive shortcut as part of a
   diagram fix.
