#!/usr/bin/env bash
# Puts the APK given on a draft GitHub release v<VERSION> of this commit, with its SHA-256 and the changelog's
# Unreleased section as notes, ending in one line that names the rules data from the bundle's manifest (the full
# manifest stays in the private bundle, which catalog-bundle.pin names). Publishing the draft (Stephen) makes the
# tag. Refuses when v<VERSION> exists.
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
if STATE="$(gh release view "$TAG" --json isDraft -q .isDraft 2>/dev/null)"; then
    [[ "$STATE" == "true" ]] && fail "a draft of $TAG is left from an earlier run: delete it, then run this again"
    fail "$TAG is published: raise VERSION first"
fi
# An existing tag decides the release's commit (gh ignores --target then), so it must be what was built.
TAGGED="$(git ls-remote --tags origin "refs/tags/$TAG" "refs/tags/$TAG^{}" | sort -k2 | tail -1 | cut -f1)" ||
    fail "can't ask origin for $TAG"
if [[ -n "$TAGGED" && "$TAGGED" != "$(git rev-parse HEAD)" ]]; then
    fail "$TAG is on ${TAGGED:0:7}, but this build is of $(git rev-parse --short HEAD): build the tagged commit"
fi

OUTPUT="$(mktemp -d)"
trap 'rm -rf "$OUTPUT"' EXIT
NAME="field-guide-$VERSION-$BUILD.apk"
cp "$APK" "$OUTPUT/$NAME"
(cd "$OUTPUT" && sha256sum "$NAME" > "$NAME.sha256")
RULES="$(jq -er '[.pf2eRelease.releases[]
    | if startswith("pf2e-") then "Pathfinder " + .[5:]
      elif startswith("sf2e-") then "Starfinder " + .[5:]
      else error("unknown rules release \(.)") end]
    | sort | if length == 0 then error("no rules release") else join(" and ") end' "$MANIFEST")" ||
    fail "can't read the rules releases from $MANIFEST"
FIELD_GUIDE="$(jq -er .fieldGuideVersion "$MANIFEST")" || fail "no fieldGuideVersion in $MANIFEST"
{
    scripts/release-notes.sh
    printf '\n---\n\nBuild %s. Rules data: %s, from Field Guide %s.\n' "$BUILD" "$RULES" "$FIELD_GUIDE"
} > "$OUTPUT/notes.md"

gh release create "$TAG" --draft --target "$(git rev-parse HEAD)" --title "Field Guide for Android $VERSION" \
    --notes-file "$OUTPUT/notes.md" "$OUTPUT/$NAME" "$OUTPUT/$NAME.sha256"
