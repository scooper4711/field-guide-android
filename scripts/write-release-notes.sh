#!/usr/bin/env bash
# Writes the next release's description: the changelog's Unreleased section, then the rules data of the catalog
# bundle that catalog-bundle.pin names. Run it on main just before the release, and give the file to the release
# script's --notes-file. tmp/ is ignored by git, so the file is never committed.
#
# Usage: scripts/write-release-notes.sh [file, default tmp/release-notes.md]
set -euo pipefail
cd "$(dirname "$0")/.."

fail() { echo "write-release-notes: $*" >&2; exit 1; }

OUT="${1:-tmp/release-notes.md}"
NOTES="$(scripts/release-notes.sh)"
[[ -n "$NOTES" ]] || fail "the changelog's Unreleased section is empty"

mkdir -p tmp
BUNDLE="$(mktemp -d tmp/release-notes-bundle.XXXXXX)"
trap 'rm -rf "$BUNDLE"' EXIT
scripts/fetch-bundle.sh "$BUNDLE" > /dev/null
RULES="$(scripts/rules-data.sh "$BUNDLE/manifest.json")"

printf '%s\n\n---\n\n%s\n' "$NOTES" "$RULES" > "$OUT"
echo "Wrote $OUT:"
cat "$OUT"
