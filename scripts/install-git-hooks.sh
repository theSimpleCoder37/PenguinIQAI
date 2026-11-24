#!/usr/bin/env bash
# Install the tracked git hooks from .githooks/ into .git/hooks/.
#
# Usage:  bash scripts/install-git-hooks.sh
# Undo:   rm .git/hooks/pre-commit
#
# Hooks are copied (not symlinked) so they keep working if the repository
# directory is moved. The previous hook, if any, is backed up once.

set -eu

ROOT="$(git rev-parse --show-toplevel)"
cd "$ROOT"

if [ ! -d .githooks ]; then
    echo "error: .githooks/ not found" >&2
    exit 1
fi

mkdir -p .git/hooks

for hook in .githooks/*; do
    [ -f "$hook" ] || continue
    name="$(basename "$hook")"
    target=".git/hooks/$name"
    if [ -f "$target" ] && ! grep -q "PenguinIQ AI" "$target" 2>/dev/null; then
        cp "$target" "$target.backup.$(date +%Y%m%d%H%M%S)"
        echo "backed up existing $name"
    fi
    cp "$hook" "$target"
    chmod +x "$target"
    echo "installed $target"
done

echo "done. bypass a hook once with: git commit --no-verify"
