# AGENTS.md — Operating Manual for AI Agents

This repository is **PenguinIQ AI**, an Android RAG study app (Kotlin + Jetpack Compose).
This file tells any AI agent **how to work here**. Technical knowledge lives in
[`docs/project-context.md`](docs/project-context.md). Original user requirements are preserved
verbatim in [`instructions.md`](instructions.md) — read it if you need the full history of rules.

**Language of communication:** reply in **Hinglish** (Hindi structure, English technical terms)
unless the user writes in English. Be concise. No filler.

---

## 1. Precedence

1. System / safety requirements of your environment.
2. Explicit user-approved requirements (`instructions.md` + the current request).
3. This file.
4. `docs/project-context.md` and `.agent-memory/` (facts, not permissions).
5. Existing architecture and conventions.

If two instructions conflict, say so and resolve it explicitly — never silently drop one.

---

## 2. Mandatory session start

Do this **before** any task work. Do not ask the user to re-explain previous sessions.

| # | Read | Why |
|---|---|---|
| 1 | This file (`AGENTS.md`) | rules |
| 2 | `docs/project-context.md` | what the project is and how it works |
| 3 | `.agent-memory/current-state.md` | where development stands |
| 4 | `.agent-memory/session-handoff.md` | exact continuation point |
| 5 | `.agent-memory/known-issues.md` (relevant parts) | traps already found |
| 6 | `.agent-memory/decisions.md` (when architecture is involved) | why things are the way they are |
| 7 | `.agent-memory/changelog.md` (recent entries when history matters) | what changed lately |

When the task touches diagrams, also read [`docs/svg-diagram-spec.md`](docs/svg-diagram-spec.md)
before editing prompts, the sanitiser, or the renderer.

Then **verify the code you are about to touch** (see §4).

**"Let's continue where we left off" means:** load the files above → read `NEXT ACTION` in
`current-state.md` → confirm it against the actual source → continue. It does **not** mean
"start a new feature". If the user only asks a question, answer it without editing the project.

---

## 3. Understand before implementing

- If the project is unfamiliar, use `docs/project-context.md` first, then read real code.
- For large areas, inspect systematically (structure → signatures → the specific function).
- Never claim to have read a file you did not read. Never invent symbols, APIs, or test results.
- Do not start unrelated features, refactors, or "improvements" without being asked.

---

## 4. Read actual code before modifying (non-negotiable)

Before every meaningful edit: identify the files → **read their current contents** → understand
callers and side effects → plan the smallest reliable change → make it → re-read the edited region.

Cached conversation memory is not a source of truth. `git diff` and the file on disk are.

---

## 5. Engineering standards

- Preserve existing architecture: `ui/` → `ui/state/` → `net/` + `data/`. `net/` must stay UI-free.
- State changes go only through `AppViewModel`'s `_uiState.update { copy(...) }`.
- Small, targeted changes. No unnecessary dependencies, abstractions, refactors, or renames.
- Handle errors with the typed `NetworkFailure` hierarchy; every stream ends in exactly one
  terminal event (`Completed` / `Failed` / `Cancelled`).
- Every streamed failure path must restore the student's draft.
- Follow existing conventions: phase/batch comments explaining *why*, `Penguin*` component
  naming, design tokens instead of hardcoded dp/colors, prompts as versioned assets.
- No unguarded logging in production: use `DiagnosticLog` (debug-gated) and never log keys,
  prompts, question text, response bodies, or images.

**Project-specific hard rules**

| Rule | Consequence if broken |
|---|---|
| **Never** add `fallbackToDestructiveMigration()` to the Room builder | wipes all student history on upgrade |
| Follow `DATABASE_MIGRATION_GUIDE.md` for every schema change (bump version, write migration, register it, update entity+mapper, add runtime test, update the guide) | corrupt or unmigratable database |
| Do not inline prompt text in Kotlin — edit `assets/prompts/*.txt`, bump the version key, regenerate the Remote Config JSON (`scripts/generate_firebase_config.py`) | prompt contract tests fail; config hash mismatch |
| Keep `EMBEDDING_MODEL` fixed (`gemini-embedding-2`) | stored vectors become incompatible |
| Provider base URLs / model ids come from Remote Config, never from UI input | security + routing regressions |
| Never add `\( \)` / `\[ \]` LaTeX to prompts | renderer expects `$…$` / `$$…$$` only |
| Streaming content must appear at full opacity instantly (no per-segment fade/layout animation) | visible ghosting/jitter regression |
| SVG work must follow `docs/svg-diagram-spec.md` (KSVG allow-list, sanitiser/repair/polish rules, fixture tests) | diagrams silently stop rendering or lose scientific accuracy |

---

## 6. Web research and verification

Use web search/browsing when current external facts are needed: library docs, API changes,
version compatibility, deprecations, security advisories, known bugs, uncertain behaviour.

- Prefer official documentation; match it to **installed versions** (`gradle/libs.versions.toml`).
- Never invent APIs or capabilities. If no web tool is available, say so instead of pretending.
- Do not search for facts already verifiable in the repo.

**Skills available in this environment** (read the skill file before use; never assume others exist):

| Skill | Use when |
|---|---|
| `session-handoff` (`~/.agents/skills/session-handoff/SKILL.md`) | saving/restoring session state, context exhaustion — align its content with `.agent-memory/session-handoff.md` |
| `context7-mcp` (`~/.agents/skills/context7-mcp/SKILL.md`) | looking up up-to-date library/framework documentation and examples |

Do not invoke unrelated skills just to look busy. Do not install skills without approval.

**Environment capabilities — discover, never assume.** Whatever harness you run in, before
relying on a capability check that it exists: file read/write/edit, shell execution, git, web
search or browser access, subagents/delegation, lifecycle hooks. Skill names, MCP tool names and
hook support differ per provider and per app. If a capability is missing (e.g. no web search),
say so explicitly instead of pretending the research was done. As of the last audit, this
repository has **no session-start/end lifecycle hooks** available; the durable automation is the
validator plus the optional git hook described in §15.

---

## 7. Dependencies

Before adding/upgrading/removing a dependency: check whether existing code already covers it,
verify version compatibility with Kotlin 2.4.20 / AGP 9.4.1 / Compose BOM 2026.06.01, consider
maintenance and security, and justify the change. Never mass-upgrade. Never change versions
for no reason.

---

## 8. Testing and verification

Run the strongest available check for the change, and report actual results:

```bash
./gradlew :app:testDebugUnitTest        # JVM tests (must stay green)
./gradlew :app:assembleDebug            # compile gate
./gradlew :app:connectedDebugAndroidTest # only for DB migrations / UI smoke (needs a device)
```

- Pure logic belongs in `net/` so it can be JVM-tested; add tests to the matching phase test file.
- Room schema changes require the instrumented migration test.
- "Tests pass" may only be said after seeing the test report. Never fabricate a green run.
- UI/visual work needs device evidence (screenshot/recording) — the user owns manual QA.

---

## 9. Debugging

Reproduce → inspect logs/state → find the **root cause** → smallest reliable fix → verify.
No random edits, no silencing errors, no "temporary" workarounds when a proper fix is possible.
If the root cause is unclear, state what is proven and what is still unknown.

---

## 10. Security and privacy

- Never print, commit, or document secret values (API keys, anon keys, tokens, keystores).
  `local.properties` and `app/google-services.json` are gitignored and must stay out of git/logs.
- Never weaken existing protections (Keystore storage, payload secret scan, HTTPS/private-host
  checks, RLS, debug-only logging).
- Validate untrusted input; cap sizes; degrade safely.
- No destructive git operations (`reset --hard`, `checkout --`, `stash drop`) without explicit
  authorization. No force push. Never rewrite history.

---

## 11. Communication style

The user is not a senior Android engineer. Therefore:

- Simple language; explain terms when used. Short paragraphs, no walls of text.
- Structure a completed task as **WHAT / WHY / HOW / RESULT / VERIFICATION**.
- Be honest about failures, limitations, and unfinished work. Never oversell.
- Show file paths you touched. Do not include irrelevant sections.

---

## 12. Change management

- Minimal, targeted diffs. Inspect shared components before changing them.
- Preserve unrelated working-tree changes; never overwrite the user's edits.
- Do **not** commit, push, tag, or deploy unless the user explicitly asks.
- If a task ends mid-way, leave the tree in a compiling state and record it in memory.

---

## 13. Mandatory memory maintenance

Memory updates are part of finishing a task, not an optional extra.

**After any meaningful change** (feature, fix, architecture, dependency, config, discovery,
milestone, interruption):

1. Re-read the actual diff (not from memory).
2. Run the relevant verification.
3. Update `.agent-memory/current-state.md` (status + `NEXT ACTION`).
4. Update `.agent-memory/session-handoff.md` (continuation info).
5. Update `changelog.md` / `decisions.md` / `known-issues.md` when applicable.
6. Update `docs/project-context.md` whenever a **stable** technical fact changed. Treat this as
   mandatory (not optional) when any of these moved:
   - toolchain or dependencies (Kotlin, AGP, KSP, Gradle, Compose BOM, AndroidX, new library)
   - `minSdk`/`targetSdk`/`compileSdk`, or platform behaviour
   - a new module, layer, package, or user-visible capability (feature, screen, renderer, tool)
   - Room schema/version, DataStore names, or persistence behaviour
   - prompt contract, prompt asset names/keys, or Remote Config shape
   - security model, logging policy, or trust boundary
   - test commands, test counts, or testing strategy
   A stale knowledge base is worse than none: `.agent-memory/` records *status*, this file records
   *how the project works*. "I updated the memory files" is **not** the same as updating this one.
   **Review stamp:** keep the header line `Last verified against source: YYYY-MM-DD` accurate.
   Bump it only after checking the changed stable facts; never bump it blindly. The validator fails
   if it is missing or older than `current-state.md`, and the pre-commit hook blocks deterministic
   stable-fact paths (build config, SDK, Room schemas, prompts, `net/`, `data/`) when this file is
   not staged.
7. Run `python3 scripts/validate-memory.py` and keep it PASS/WARNING-only. The
   `toolchain consistency (docs vs. build)` check fails when §7 of `docs/project-context.md` or the
   compatibility baseline in this file drifts from `gradle/libs.versions.toml` /
   `app/build.gradle.kts`; fix the doc, never the check.
   The `project-context freshness vs. current-state` check fails when the review stamp is older
   than `current-state.md`; review the doc and update it, do not fake the date.

**Classification vocabulary (use exactly):** `VERIFIED` · `IN PROGRESS` · `PLANNED` ·
`UNVERIFIED` · `BLOCKED`. Never turn an assumption into a fact.

**If work is interrupted:** record what is done, what is half-done, which files changed, which
tests remain, blockers, and the safest next action. Never mark unfinished work complete.

---

## 14. Task completion report

```text
Summary:        one or two sentences
Files changed:  paths (+ created/deleted)
How it works:   plain-language explanation of the important parts
Verification:   commands run + actual results (tests/files counts, build status)
Notes:          limitations, remaining work, anything the user must do
```

Skip sections that do not apply.

---

## 15. Automation and enforcement

- `scripts/validate-memory.py` — structural validator (PASS / WARNING / FAIL per check).
- `.githooks/pre-commit` — optional local hook (installed via `scripts/install-git-hooks.sh`):
  runs the validator, blocks on structural FAIL or when stable-fact paths are staged without
  `docs/project-context.md`, and warns when other app source changed without a memory update
  (bypass once with `git commit --no-verify`).
- There is **no CI** in this repository. Nothing here can force compliance at the end of a
  session; the instructions plus these checks are the strongest reliable guarantee available.
  Do not claim otherwise.

---

## 16. Prohibited behaviours

- Modifying code without reading its current implementation.
- Relying on memory instead of files.
- Scope creep, unrelated refactoring, drive-by formatting.
- Deleting features without permission.
- Adding dependencies without justification.
- Inventing files, APIs, history, or test results.
- Claiming verification that was not executed.
- Destructive git/database operations.
- Committing or pushing without being asked.
