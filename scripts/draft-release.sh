#!/usr/bin/env bash
# Puts the APK given on a draft GitHub release v<VERSION> of this commit, with its SHA-256 and the changelog's
# Unreleased section as notes. Publishing the draft (Stephen) makes the tag. Refuses when v<VERSION> exists.
#
# Usage: scripts/draft-release.sh <apk> <bundle manifest.json>
set -euo pipefail
cd "$(dirname "$0")/.."

fail() { echo "draft-release: $*" >&2; exit 1; }

[[ $# -eq 2 ]] || fail "usage: $0 <apk> <bundle manifest.json>"
APK="$1"
MANIFEST="$2"
VERSION="$(tr -d '[:space:]' < VERSION)"
BUILD="$(git rev-list --count HEAD)"
TAG="v$VERSION"
gh release view "$TAG" >/dev/null 2>&1 && fail "$TAG exists: raise VERSION first"

OUTPUT="$(mktemp -d)"
trap 'rm -rf "$OUTPUT"' EXIT
NAME="field-guide-$VERSION-$BUILD.apk"
cp "$APK" "$OUTPUT/$NAME"
(cd "$OUTPUT" && sha256sum "$NAME" > "$NAME.sha256")
{
    scripts/release-notes.sh
    printf '\n---\n\nBuild %s. Catalog bundle:\n\n```json\n' "$BUILD"
    cat "$MANIFEST"
    printf '\n```\n'
} > "$OUTPUT/notes.md"

gh release create "$TAG" --draft --target "$(git rev-parse HEAD)" --title "Field Guide for Android $VERSION" \
    --notes-file "$OUTPUT/notes.md" "$OUTPUT/$NAME" "$OUTPUT/$NAME.sha256"
