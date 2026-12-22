# PenguinIQ AI

**Answers from your Class 11 textbook, with the page number to prove it.**

PenguinIQ AI is a free Android app for Class 11 Science students
(Maharashtra board). You ask a question, and the app answers from your
textbook only. Every answer shows where it came from, so you can check
it in your book in seconds.

- **No ads. No tracking.** Your API key stays on your phone.
- Official website: <https://penguiniq.pages.dev>
- Made by [Rehan Sayyed](https://github.com/theSimpleCoder37)

## What the app does

| Tool | Simple meaning |
|---|---|
| **Answer Maker** | Ask a question, get a board-style answer with chapter and page |
| **Learner Buddy** | Ask anything in simple words, like a friend explains it. Replies can be in English, Hindi, or Hinglish |
| **Exercise Maker** | Make a practice paper from your chapter, with an answer key |

Class 12 is planned for a later version.

## Screenshots

| Home | Answer Maker | Learner Buddy |
|---|---|---|
| ![Home](screenshots/01-home.png) | ![Answer Maker](screenshots/02-answer.png) | ![Learner Buddy](screenshots/03-buddy.png) |

| Exercise Maker | Settings | About |
|---|---|---|
| ![Exercise Maker](screenshots/04-exercise.png) | ![Settings](screenshots/05-settings.png) | ![About](screenshots/06-about.png) |

## Getting started (one time)

The app is free, but answers are made by an AI model, so you need a free
personal API key. It takes about two minutes:

1. Open **Settings** in the app and tap **Get a free key**.
2. Sign in with Google, tap **Create API key**, and copy the key.
3. Paste the key in the app and tap **Check the key**.

Short video help: [How to get your free API key](https://youtube.com/shorts/evXCdiNwEiQ)

The app uses a Gemini API key. Your key is free to use within a daily
limit. The Settings screen shows how much of today's limit you have used,
model by model.

## Download

Requires Android 8.0 (API 26) or newer.

Get the app from the [official website](https://penguiniq.pages.dev)
or from the [GitHub Releases page](https://github.com/theSimpleCoder37/PenguinIQAI/releases).

When a new version comes, the app shows a short "what's new" note.
Tap **Later** and it will remind you again after a few days, so you do
not miss an update.

## How answers are made

1. You pick a subject and chapter.
2. The app finds the matching pages in your Class 11 textbook.
3. It writes the answer from those pages only, and shows the sources.

If the answer is not in the textbook, the app says so instead of guessing.

Answers can include diagrams and maths (fractions, roots, formulas)
rendered properly inside the app.

## Privacy

- Free app, **no ads, no tracking**.
- Your API key is saved only on your phone. It is sent only to your
  chosen provider to make your answers.
- Nothing is sold or shared.

## Current version

**v1.1.0** — Answer Maker, Learner Buddy, and Exercise Maker for
Class 11 Science (Maharashtra board), with a fresh new look, smarter
answers that keep working when one model is busy or finished for the
day, and clearer daily-limit counts in Settings.

What's new in v1.1.0:

- Fresh design with new colours and cleaner screens.
- If one AI model is busy or has finished for today, the app tries the
  next model automatically, so answers keep coming.
- Settings shows the used and remaining questions for each model
  separately.
- Each answer and exercise set shows which model made it.
- Clearer error messages, and buttons that are easier to tap.

## For developers

You need JDK 17+ and the Android SDK. The Gradle wrapper is included.

```bash
git clone https://github.com/theSimpleCoder37/PenguinIQAI.git
cd PenguinIQAI
# Put your own google-services.json at app/google-services.json
# (this file is private and stays out of git). In local.properties,
# set your SDK path (sdk.dir) and, if you use them, SUPABASE_URL /
# SUPABASE_ANON_KEY values.
./gradlew :app:testDebugUnitTest   # run all tests
./gradlew :app:assembleDebug       # build the debug app
./gradlew :app:lintDebug           # check code quality
```

Release builds are signed with a private keystore that is not part of
this repository. Without a `key.properties` file in the repo root the
release build comes out unsigned; debug builds work either way.

Built with Kotlin and Jetpack Compose, with Room for local storage,
Firebase Remote Config for app settings and update notes, and Supabase
for textbook search.

## Help and support

Open **Help** in the drawer (left menu, bottom) for answers to common
questions and to join the student community on WhatsApp. You can also
visit the [official website](https://penguiniq.pages.dev). There is no
support email.

## License

MIT — see [`LICENSE`](LICENSE). The social icons in the app come from
[Font Awesome Free](https://fontawesome.com/license/free) (CC BY 4.0).

---

PenguinIQ AI © 2026 Rehan Sayyed. Made for Class 11 students.
