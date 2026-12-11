# README screenshots

The six PNGs in this folder are embedded in the root `README.md`.
They were captured by the owner on the TB336FU tablet from the latest
build on 2026-12-10 (portrait, settled screens, no real key visible —
the Settings shot shows only masked dots).

| # | File | Screen |
|---|---|---|
| 1 | `01-home.png` | Home with the three tool cards |
| 2 | `02-answer.png` | Answer Maker with diagram answer and source chips |
| 3 | `03-buddy.png` | Learner Buddy, Hinglish reply with diagram |
| 4 | `04-exercise.png` | Exercise Maker practice paper |
| 5 | `05-settings.png` | Settings sheet with usage card |
| 6 | `06-about.png` | About screen |

## Recapture rules (next time)

- **Never use stale captures.** A screenshot from an older build can be
  misleading (removed screens, old layout). Capture fresh after the
  build you are documenting is installed, and name files with the same
  `NN-slug.png` pattern so the README links keep working.
- **Orientation:** portrait. The app's reading column is centred on
  tablets, so portrait keeps content large and clean, like a phone page.
- **Full screen, status bar visible** is fine. Keep the top bar (tool
  name) in frame; it identifies the screen.
- **Clean sample data:** use a real, already-generated answer rather
  than a throwaway question on camera. No readable API key, no real
  student name, no notifications in frame (masked dots are fine).
- **One shot per state** below; skip animations, capture settled screens.

## After capturing

1. Check each PNG: no keys, no account emails, no notification shade.
2. The root `README.md` already embeds these file names — replacing the
   files is enough, no README edit needed unless the set changes.
3. Commit the PNGs with the docs change.
