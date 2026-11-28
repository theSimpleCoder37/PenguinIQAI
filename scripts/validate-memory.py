#!/usr/bin/env python3
"""
validate-memory.py — structural validator for PenguinIQ AI's project knowledge system.

Checks (Python standard library only):
  * required memory files exist
  * required section headings exist in AGENTS.md / project-context.md
  * required status fields and structures (NEXT ACTION, decisions, issues, changelog, handoff)
  * relative Markdown links resolve
  * no obvious secrets in documentation
  * no unfilled TODO placeholders
  * obvious duplication between memory files
  * documentation freshness vs. the latest git commit (if git is available)
  * toolchain facts in project-context.md/AGENTS.md match gradle/libs.versions.toml + app/build.gradle.kts
  * project-context.md carries a review stamp and is not older than current-state.md

Output: one line per check with PASS / WARNING / FAIL, then a summary.
Exit code: 0 when no FAIL, 1 when at least one FAIL.
It cannot prove factual accuracy; it proves structure and hygiene.

Usage:
    python3 scripts/validate-memory.py [--quiet] [--repo-root PATH]
"""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

PASS, WARN, FAIL = "PASS", "WARNING", "FAIL"

REQUIRED_FILES = [
    "AGENTS.md",
    "instructions.md",
    "docs/project-context.md",
    ".agent-memory/current-state.md",
    ".agent-memory/decisions.md",
    ".agent-memory/changelog.md",
    ".agent-memory/known-issues.md",
    ".agent-memory/session-handoff.md",
]

# project-context.md must contain all 19 numbered sections.
PROJECT_CONTEXT_SECTIONS = 19

AGENTS_REQUIRED_HEADINGS = [
    "Precedence",
    "Mandatory session start",
    "Read actual code before modifying",
    "Engineering standards",
    "Web research and verification",
    "Testing and verification",
    "Security and privacy",
    "Change management",
    "Mandatory memory maintenance",
    "Task completion report",
    "Automation and enforcement",
    "Prohibited behaviours",
]

CURRENT_STATE_FIELDS = ["Last updated", "Status", "NEXT ACTION", "Blockers"]
HANDOFF_FIELDS = [
    "Last session",
    "Last completed task",
    "Current focus",
    "Incomplete work",
    "Exact next action",
]
STATUS_VOCAB = ["VERIFIED", "IN PROGRESS", "PLANNED", "UNVERIFIED", "BLOCKED"]

SECRET_PATTERNS = [
    re.compile(r"AIza[0-9A-Za-z_\-]{30,}"),          # Google API key
    re.compile(r"eyJ[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}"),  # JWT
    re.compile(r"-----BEGIN [A-Z ]*PRIVATE KEY-----"),
    re.compile(r"sbp_[0-9a-f]{20,}"),                # Supabase personal token
    re.compile(r"service_role[^\n]{0,20}[:=]\s*['\"][^'\"]{8,}", re.I),
]

TODO_PATTERNS = [
    re.compile(r"\[TODO[: ]", re.I),
    re.compile(r"\bTBD\b"),
    re.compile(r"<insert ", re.I),
]

LINK_RE = re.compile(r"\[[^\]]*\]\(([^)\s]+)\)")
DATE_RE = re.compile(r"\b20\d{2}-\d{2}-\d{2}\b")
PROJECT_CONTEXT_STAMP_RE = re.compile(
    r"Last verified against source:\**\s*(\d{4}-\d{2}-\d{2})", re.I
)


class Report:
    def __init__(self, quiet: bool = False) -> None:
        self.results: list[tuple[str, str, str]] = []
        self.quiet = quiet

    def add(self, level: str, name: str, detail: str = "") -> None:
        self.results.append((level, name, detail))

    def ok(self, name: str, detail: str = "") -> None:
        self.add(PASS, name, detail)

    def warn(self, name: str, detail: str) -> None:
        self.add(WARN, name, detail)

    def fail(self, name: str, detail: str) -> None:
        self.add(FAIL, name, detail)

    def emit(self) -> int:
        counts = {PASS: 0, WARN: 0, FAIL: 0}
        for level, name, detail in self.results:
            counts[level] += 1
            if self.quiet and level == PASS:
                continue
            line = f"[{level:7}] {name}"
            if detail:
                line += f" — {detail}"
            print(line)
        total = len(self.results)
        print(
            f"\nSummary: {counts[PASS]} passed, {counts[WARN]} warning(s), "
            f"{counts[FAIL]} failure(s), {total} check(s)."
        )
        if counts[FAIL]:
            print("RESULT: FAIL — fix the failing checks above.")
            return 1
        if counts[WARN]:
            print("RESULT: WARNING — usable, but review the warnings.")
            return 0
        print("RESULT: PASS — memory system is structurally healthy.")
        return 0


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8", errors="replace")


def check_required_files(root: Path, rep: Report) -> dict[str, str]:
    texts: dict[str, str] = {}
    for rel in REQUIRED_FILES:
        p = root / rel
        if not p.is_file():
            rep.fail(f"file exists: {rel}", "missing")
            continue
        text = read(p)
        texts[rel] = text
        if len(text.strip()) < 200:
            rep.warn(f"file exists: {rel}", f"very short ({len(text.strip())} chars)")
        else:
            rep.ok(f"file exists: {rel}")
    return texts


def check_project_context(text: str, rep: Report) -> None:
    missing = [
        n for n in range(1, PROJECT_CONTEXT_SECTIONS + 1)
        if not re.search(rf"^#{{2,3}}\s+(?:Section\s+)?{n}\s*[.\u2014\u2013:-]", text, re.M)
    ]
    if missing:
        rep.fail("project-context.md: 19 numbered sections", f"missing sections: {missing}")
    else:
        rep.ok("project-context.md: 19 numbered sections")

    for needed, label in (
        ("```mermaid", "architecture diagram"),
        ("Glossary", "glossary section"),
        ("Related Documentation", "related-documentation section"),
    ):
        if needed.lower() in text.lower():
            rep.ok(f"project-context.md: {label}")
        else:
            rep.warn(f"project-context.md: {label}", f"expected to find {needed!r}")

    if re.search(r"\bUNKNOWN\b|\bUNVERIFIED\b", text):
        rep.ok("project-context.md: unknown/unverified items are marked")
    else:
        rep.warn("project-context.md: unknown/unverified marking", "none found; confirm that is intended")

    stamp = PROJECT_CONTEXT_STAMP_RE.search(text)
    if stamp:
        rep.ok("project-context.md: review stamp", stamp.group(1))
    else:
        rep.fail(
            "project-context.md: review stamp",
            "missing 'Last verified against source: YYYY-MM-DD' in the header",
        )


def _toml_version(path: Path, key: str) -> str | None:
    """Reads `key = "x.y.z"` from the [versions] block of a TOML file."""
    if not path.is_file():
        return None
    m = re.search(rf'^\s*{re.escape(key)}\s*=\s*"([^"]+)"', read(path), re.M)
    return m.group(1) if m else None


def _table_row(text: str, first_cell: str) -> str | None:
    """Returns the full `| a | b | c |` row whose first cell equals first_cell."""
    for line in text.splitlines():
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if len(cells) >= 2 and cells[0].lower() == first_cell.lower():
            return " | ".join(cells)
    return None


def check_toolchain_consistency(
    root: Path, text: str, rep: Report, agents_text: str = ""
) -> None:
    """project-context.md and AGENTS.md must not drift from the build files.

    This is the check that would have caught the 2026-11-24 miss: the KSVG
    toolchain migration changed Kotlin/AGP/KSP/minSdk, the validator passed, and
    docs/project-context.md still advertised the old versions. It compares the
    concrete §7 stack rows, so a stale leftover version anywhere in the row
    fails instead of being masked by one correct mention elsewhere.
    """
    versions = root / "gradle" / "libs.versions.toml"
    if not versions.is_file():
        rep.warn("toolchain consistency", "gradle/libs.versions.toml not found")
        return

    kotlin = _toml_version(versions, "kotlin")
    agp = _toml_version(versions, "agp")
    ksp = _toml_version(versions, "ksp")
    bom = _toml_version(versions, "composeBom")

    min_sdk = None
    app_gradle = root / "app" / "build.gradle.kts"
    if app_gradle.is_file():
        m = re.search(r"minSdk\s*=\s*(\d+)", read(app_gradle))
        min_sdk = m.group(1) if m else None

    problems: list[str] = []

    def expect_row(first_cell: str, required: list[str]) -> None:
        row = _table_row(text, first_cell)
        if row is None:
            problems.append(f"missing '{first_cell}' row")
            return
        for token in required:
            if token and token not in row:
                problems.append(f"'{first_cell}' row lacks {token}")

    if kotlin:
        expect_row("Language", [f"Kotlin", kotlin])
    if agp or ksp:
        expect_row("Build", [v for v in (agp, ksp) if v])
    if bom:
        expect_row("UI", [bom])
    if min_sdk:
        expect_row("SDK", [f"minSdk {min_sdk}"])

    # Contradictions: a stale copy of the old floor/versions must not linger.
    if min_sdk and re.search(rf"minSdk\s+{min_sdk}\b", text) is None:
        problems.append(f"minSdk {min_sdk} not stated anywhere")
    if kotlin and re.search(rf"Kotlin\s*\|\s*{re.escape(kotlin)}", text) is None:
        problems.append(f"Kotlin version row not {kotlin}")

    # AGENTS.md repeats the compatibility baseline in §7. It drifted once
    # (Kotlin 2.2.10 / Compose BOM 2025.06.01) while this validator passed; keep
    # that exact sentence in sync with the same build files.
    if agents_text and kotlin and agp and bom:
        expected = f"Kotlin {kotlin} / AGP {agp} / Compose BOM {bom}"
        if expected not in agents_text:
            problems.append(f"AGENTS.md should name '{expected}'")

    if problems:
        rep.fail("toolchain consistency (docs vs. build)", "; ".join(problems))
    else:
        rep.ok("toolchain consistency (docs vs. build)")


def check_agents(text: str, rep: Report) -> None:
    headings = [h.strip() for h in re.findall(r"^#{2,3}\s+(.+)$", text, re.M)]
    lowered = [h.lower() for h in headings]
    missing = [h for h in AGENTS_REQUIRED_HEADINGS if not any(h.lower() in x for x in lowered)]
    if missing:
        rep.fail("AGENTS.md: required sections", f"missing: {missing}")
    else:
        rep.ok("AGENTS.md: required sections")

    for phrase, label in (
        ("docs/project-context.md", "points to project-context.md"),
        (".agent-memory/current-state.md", "points to current-state.md"),
        (".agent-memory/session-handoff.md", "points to session-handoff.md"),
        ("fallbackToDestructiveMigration", "carries the DB safety rule"),
    ):
        if phrase in text:
            rep.ok(f"AGENTS.md: {label}")
        else:
            rep.fail(f"AGENTS.md: {label}", f"missing reference to {phrase!r}")


def check_current_state(text: str, rep: Report) -> None:
    missing = [f for f in CURRENT_STATE_FIELDS if f.lower() not in text.lower()]
    if missing:
        rep.fail("current-state.md: required fields", f"missing: {missing}")
    else:
        rep.ok("current-state.md: required fields")

    if "NEXT ACTION" in text and len(text.split("NEXT ACTION", 1)[1].strip()) > 80:
        rep.ok("current-state.md: NEXT ACTION has content")
    else:
        rep.fail("current-state.md: NEXT ACTION has content", "empty or too short")

    if any(v in text for v in STATUS_VOCAB):
        rep.ok("current-state.md: uses status vocabulary")
    else:
        rep.warn("current-state.md: status vocabulary", f"none of {STATUS_VOCAB} found")

    if not DATE_RE.search(text):
        rep.warn("current-state.md: last-updated date", "no YYYY-MM-DD date found")


def check_decisions(text: str, rep: Report) -> None:
    ids = re.findall(r"^##\s+(D-\d+)\b", text, re.M)
    if not ids:
        rep.fail("decisions.md: decision records", "no '## D-xxx' records found")
        return
    if len(set(ids)) != len(ids):
        dupes = sorted({i for i in ids if ids.count(i) > 1})
        rep.fail("decisions.md: unique IDs", f"duplicated: {dupes}")
    else:
        rep.ok(f"decisions.md: {len(ids)} decision record(s), IDs unique")

    blocks = re.split(r"^##\s+", text, flags=re.M)[1:]
    missing_status = []
    for block in blocks:
        if not re.match(r"D-\d+", block):
            continue
        if "**Status:**" not in block:
            missing_status.append(block.splitlines()[0].strip())
    if missing_status:
        rep.fail("decisions.md: every record has a status", f"missing: {missing_status}")
    else:
        rep.ok("decisions.md: every record has a status")


def check_known_issues(text: str, rep: Report) -> None:
    if "CONFIRMED" in text and "SUSPECTED" in text:
        rep.ok("known-issues.md: confirmed/suspected split")
    else:
        rep.fail("known-issues.md: confirmed/suspected split", "need both CONFIRMED and SUSPECTED sections")
    if re.search(r"\b(HIGH|MEDIUM|LOW)\b", text):
        rep.ok("known-issues.md: severity labels")
    else:
        rep.warn("known-issues.md: severity labels", "no HIGH/MEDIUM/LOW found")


def check_changelog(text: str, rep: Report) -> None:
    dates = DATE_RE.findall(text)
    if len(dates) >= 3:
        rep.ok(f"changelog.md: dated entries ({len(dates)} dates)")
    else:
        rep.warn("changelog.md: dated entries", f"only {len(dates)} date(s) found")
    if "Verification" in text or "VERIFIED" in text:
        rep.ok("changelog.md: verification statements present")
    else:
        rep.warn("changelog.md: verification statements", "none found")


def check_handoff(text: str, rep: Report) -> None:
    missing = [f for f in HANDOFF_FIELDS if f.lower() not in text.lower()]
    if missing:
        rep.fail("session-handoff.md: required fields", f"missing: {missing}")
    else:
        rep.ok("session-handoff.md: required fields")
    if "None" in text or len(text) > 1200:
        rep.ok("session-handoff.md: has continuation content")
    else:
        rep.fail("session-handoff.md: has continuation content", "too short to be useful")


def check_links(root: Path, texts: dict[str, str], rep: Report) -> None:
    bad: list[str] = []
    for rel, text in texts.items():
        base = (root / rel).parent
        for target in LINK_RE.findall(text):
            if target.startswith(("http://", "https://", "mailto:", "#")):
                continue
            clean = target.split("#", 1)[0]
            if not clean:
                continue
            if not (base / clean).exists():
                bad.append(f"{rel} -> {target}")
    if bad:
        rep.fail("internal links resolve", f"broken: {bad}")
    else:
        rep.ok("internal links resolve")


def check_secrets(texts: dict[str, str], rep: Report) -> None:
    hits: list[str] = []
    for rel, text in texts.items():
        for pattern in SECRET_PATTERNS:
            if pattern.search(text):
                hits.append(rel)
                break
    if hits:
        rep.fail("no secrets in documentation", f"possible secret in: {sorted(set(hits))}")
    else:
        rep.ok("no secrets in documentation")


def check_placeholders(texts: dict[str, str], rep: Report) -> None:
    hits: list[str] = []
    for rel, text in texts.items():
        for pattern in TODO_PATTERNS:
            if pattern.search(text):
                hits.append(rel)
                break
    if hits:
        rep.warn("no unfilled placeholders", f"TODO/TBD markers in: {sorted(set(hits))}")
    else:
        rep.ok("no unfilled placeholders")


def check_duplication(texts: dict[str, str], rep: Report) -> None:
    """Warn when a long paragraph is repeated across memory files."""
    seen: dict[str, str] = {}
    dupes: list[str] = []
    for rel, text in texts.items():
        if rel == "instructions.md":      # intentionally preserved verbatim
            continue
        for para in re.split(r"\n\s*\n", text):
            line = " ".join(para.split())
            if len(line) < 220 or line.startswith("|") or line.startswith("```"):
                continue
            if line in seen and seen[line] != rel:
                dupes.append(f"{seen[line]} ≈ {rel}")
            else:
                seen[line] = rel
    if dupes:
        rep.warn("no large duplicated paragraphs", f"{len(dupes)} pair(s), e.g. {dupes[:3]}")
    else:
        rep.ok("no large duplicated paragraphs")


def check_sizes(root: Path, rep: Report) -> None:
    sizes = {}
    for rel in REQUIRED_FILES:
        p = root / rel
        if p.is_file():
            sizes[rel] = p.stat().st_size
    total = sum(sizes.values())
    if total > 300_000:
        rep.warn("memory size budget", f"{total/1024:.0f} KiB total (>300 KiB)")
    else:
        rep.ok("memory size budget", f"{total/1024:.0f} KiB total")
    huge = [f"{k} ({v/1024:.0f} KiB)" for k, v in sizes.items() if v > 80_000]
    if huge:
        rep.warn("no oversized memory file", f">80 KiB: {huge}")
    else:
        rep.ok("no oversized memory file")


def git_last_commit_date(root: Path) -> str | None:
    try:
        out = subprocess.run(
            ["git", "-C", str(root), "log", "-1", "--format=%ad", "--date=short"],
            capture_output=True, text=True, timeout=10, check=False,
        )
        value = out.stdout.strip()
        return value or None
    except (OSError, subprocess.SubprocessError):
        return None


def check_freshness(root: Path, texts: dict[str, str], rep: Report) -> None:
    commit_date = git_last_commit_date(root)
    if not commit_date:
        rep.warn("freshness vs. git", "git unavailable; skipped")
        return
    current = texts.get(".agent-memory/current-state.md", "")
    match = DATE_RE.search(current)
    if not match:
        rep.warn("freshness vs. git", "no date in current-state.md")
        return
    doc_date = match.group(0)
    if doc_date >= commit_date:
        rep.ok("freshness vs. git", f"current-state {doc_date} ≥ last commit {commit_date}")
    else:
        rep.warn(
            "freshness vs. git",
            f"current-state says {doc_date}, last commit is {commit_date} — memory may be stale",
        )


def check_project_context_freshness(texts: dict[str, str], rep: Report) -> None:
    """Catch a stale project-context after any later current-state update.

    The date is a review stamp, not proof: an agent must re-read the changed
    stable facts before bumping it. This check exists because a source-only
    change can update current-state while project-context silently stays old
    (the exact miss this repo hit on 2026-11-24).
    """
    context = texts.get("docs/project-context.md", "")
    current = texts.get(".agent-memory/current-state.md", "")
    stamp = PROJECT_CONTEXT_STAMP_RE.search(context)
    current_date = DATE_RE.search(current)
    if not stamp:
        # check_project_context already reports the missing review stamp.
        return
    if not current_date:
        rep.fail(
            "project-context freshness vs. current-state",
            "current-state.md has no YYYY-MM-DD date; add a 'Last updated' date",
        )
        return
    context_date = stamp.group(1)
    state_date = current_date.group(0)
    if state_date > context_date:
        rep.fail(
            "project-context freshness vs. current-state",
            f"project-context says {context_date}, current-state says {state_date}; "
            "review the stable facts, update the doc, and bump its review stamp",
        )
    else:
        rep.ok(
            "project-context freshness vs. current-state",
            f"{context_date} ≥ {state_date}",
        )


def main() -> int:
    parser = argparse.ArgumentParser(description="Validate PenguinIQ AI's project memory system.")
    parser.add_argument("--quiet", action="store_true", help="only print warnings and failures")
    parser.add_argument(
        "--repo-root",
        default=os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
        help="repository root (defaults to the parent of scripts/)",
    )
    args = parser.parse_args()

    root = Path(args.repo_root).resolve()
    rep = Report(quiet=args.quiet)

    if not (root / "AGENTS.md").exists() and not (root / "app").exists():
        rep.fail("repository root", f"{root} does not look like the PenguinIQ AI repository")
        return rep.emit()

    texts = check_required_files(root, rep)

    if "docs/project-context.md" in texts:
        check_project_context(texts["docs/project-context.md"], rep)
    if "docs/project-context.md" in texts:
        check_toolchain_consistency(
            root, texts["docs/project-context.md"], rep, texts.get("AGENTS.md", "")
        )
    if "AGENTS.md" in texts:
        check_agents(texts["AGENTS.md"], rep)
    if ".agent-memory/current-state.md" in texts:
        check_current_state(texts[".agent-memory/current-state.md"], rep)
    if "docs/project-context.md" in texts and ".agent-memory/current-state.md" in texts:
        check_project_context_freshness(texts, rep)
    if ".agent-memory/decisions.md" in texts:
        check_decisions(texts[".agent-memory/decisions.md"], rep)
    if ".agent-memory/known-issues.md" in texts:
        check_known_issues(texts[".agent-memory/known-issues.md"], rep)
    if ".agent-memory/changelog.md" in texts:
        check_changelog(texts[".agent-memory/changelog.md"], rep)
    if ".agent-memory/session-handoff.md" in texts:
        check_handoff(texts[".agent-memory/session-handoff.md"], rep)

    check_links(root, texts, rep)
    check_secrets(texts, rep)
    check_placeholders(texts, rep)
    check_duplication(texts, rep)
    check_sizes(root, rep)
    check_freshness(root, texts, rep)

    return rep.emit()


if __name__ == "__main__":
    sys.exit(main())
