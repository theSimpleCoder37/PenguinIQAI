# Release workflow — PenguinIQ AI

How a new version reaches students. Follow in order; do not skip the device check.

## 1. Bump the version

In `app/build.gradle.kts`:

- `versionCode` — increase by 1 every public release (1, 2, 3, …). This number
  drives both the Remote Config minimum-version gate and the in-app
  "What's new" announcement.
- `versionName` — human version, e.g. `1.1`, `1.1.1`.

## 2. Write the announcement copy

The app shows the announcement from Remote Config fields (no app update needed
to change the wording):

| Field | Meaning |
|---|---|
| `updateLatestVersionCode` | Newest published `versionCode` |
| `updateTitle` | Short headline, plain English, sentence case |
| `updateBody` | 2–5 short lines: new features, improvements, fixes |
| `updateUrl` | HTTPS download page. Leave empty and the app falls back to `OFFICIAL_WEBSITE_URL` (the official website, set once in `net/RemoteConfig.kt`) |

Generate the payload with them, e.g.:

```bash
python3 scripts/generate_firebase_config.py \
  --config-version rc-v4 \
  --update-latest-version-code 2 \
  --update-title "Version 1.1 is ready" \
  --update-body "New: ... Fixed: ..." \
  --compact --out /tmp/payload.json
```

The button in the dialog opens `updateUrl` when set, otherwise the official
website (`OFFICIAL_WEBSITE_URL` in `net/RemoteConfig.kt`, currently
`https://penguiniq.pages.dev`). If the domain ever changes, update that one
constant and ship an app update so installed builds pick it up; no Remote
Config change is needed for the destination.

Paste the JSON into the Firebase Remote Config parameter
(`penguiniq_config_v1`) and publish. Old builds with blank fields simply
never announce.

## 3. Build the release artifact

```bash
./gradlew :app:testDebugUnitTest   # must be green
./gradlew :app:lintDebug           # 0 errors
./gradlew :app:assembleRelease     # signed APK (keystore stays outside git)
```

Signing setup (done once, v1.0):

- The production keystore lives **outside** the repo at
  `~/PenguinIQAI-signing/penguiniq-release.keystore`, with a `key.properties`
  (passwords, alias `penguiniq-release`) and `RECOVERY.txt` beside it.
  That folder is the backup — keep it private, permissions 600.
- The repo root also has a gitignored `key.properties` whose `storeFile`
  points at the keystore by absolute path. Gradle signs `assembleRelease`
  automatically when that file exists; without it the release APK is
  unsigned (contributor clones).
- Before publishing, verify: `apksigner verify --print-certs` on the APK
  must show the release SHA-256 fingerprint recorded in the backup's
  `RECOVERY.txt`.
- Never commit the keystore, `key.properties`, or passwords anywhere.

## 4. Tag and publish on GitHub

1. Tag the commit: `v1.1` (matches `versionName`).
2. Create a GitHub Release from that tag with the same notes as the
   announcement body.
3. Attach the APK named `PenguinIQAI-v1.1.apk`.
4. The website download button points at the release page above, so it always
   serves the latest build without a website redeploy. The in-app
   announcement button opens the website (see step 2), from where students
   reach the same download.

## 5. Verify on a real device

1. Install the new APK over the previous version (`adb install -r`).
2. Confirm the "What's new" dialog appears with the right copy.
3. Tap **Later** → dialog gone; relaunch → still gone. The reminder is
   snoozed for 7 days, then shows again automatically (students who miss
   the first sight of it still learn about the update). To test the
   reminder without waiting, clear app data — a fresh install sees the
   dialog again, exactly like a first-time student.
4. Tap **Open download page** → browser opens the website; relaunch →
   dialog gone for 7 days.
5. Reinstall an older build and confirm the announcement returns (the
   snooze marker is per versionCode, so a newer payload always wins).

## Branch layout

- `test-branch` — all development happens here. It carries the internal
  files: `.agent-memory/`, `docs/`, `AGENTS.md`, `ROADMAP.md`,
  `instructions.md`, `DATABASE_MIGRATION_GUIDE.md`, validator scripts,
  git hooks.
- `main` — the public branch. It must never contain the internal files
  above. The v1.0 publication created `main` as a single clean initial
  commit (orphan branch built from the `test-branch` tree minus the
  excluded paths). For later releases, bring changes over deliberately
  (same exclusion list) instead of a blind merge, then tag and release
  from `main`.

## Notes

- The announcement never blocks the app: dismissal is one tap, and there is no
  forced-update flow in this design. `minAppVersionCode` remains the hard gate
  for builds that must stop working.
- "Later" snoozes that version for 7 days (`UPDATE_SNOOZE_DURATION_MS`);
  a higher `updateLatestVersionCode` always shows immediately.
- Copy rules for announcements: plain simple English, sentence case, no hype,
  no exclamation marks, no emojis. Say what changed, not why it is amazing.
