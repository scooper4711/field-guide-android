#!/usr/bin/env bash
# Puts the APK given and its SHA-256 on the draft release v<VERSION> that the release script made with the tag.
# Refuses unless that tag is on the commit that was built, the release is still a draft, and its description names
# the rules data of the bundle that was built with (written by scripts/write-release-notes.sh).
#
# Usage: scripts/attach-release-apk.sh <apk> <bundle manifest.json>
set -euo pipefail
cd "$(dirname "$0")/.."

fail() { echo "attach-release-apk: $*" >&2; exit 1; }

[[ $# -eq 2 ]] || fail "usage: $0 <apk> <bundle manifest.json>"
APK="$1"
MANIFEST="$2"
VERSION="$(tr -d '[:space:]' < VERSION)"
BUILD="$(git rev-list --count HEAD)"
TAG="v$VERSION"

# The tag decides the release's commit, so it must be what was built. Once main has moved past it, the way out is a
# new version: the release environment builds only main, and a tag can't be moved.
TAGGED="$(git ls-remote --tags origin "refs/tags/$TAG" "refs/tags/$TAG^{}" | sort -k2 | tail -1 | cut -f1)" ||
    fail "can't ask origin for $TAG"
[[ -n "$TAGGED" ]] || fail "there is no tag $TAG: make the release first, then run this workflow"
[[ "$TAGGED" == "$(git rev-parse HEAD)" ]] ||
    fail "$TAG is on ${TAGGED:0:7}, but this build is of $(git rev-parse --short HEAD): release a new version"

STATE="$(gh release view "$TAG" --json isDraft -q .isDraft)" || fail "there is no release $TAG to attach to"
[[ "$STATE" == "true" ]] || fail "$TAG is published already"
RULES="$(scripts/rules-data.sh "$MANIFEST")"
# A description edited on GitHub's web page comes back with CRLF line ends.
BODY="$(gh release view "$TAG" --json body -q .body | tr -d '\r')"
grep -qxF "$RULES" <<<"$BODY" ||
    fail "the description of $TAG doesn't say \"$RULES\": write it with scripts/write-release-notes.sh"

OUTPUT="$(mktemp -d)"
trap 'rm -rf "$OUTPUT"' EXIT
NAME="field-guide-$VERSION-$BUILD.apk"
cp "$APK" "$OUTPUT/$NAME"
(cd "$OUTPUT" && sha256sum "$NAME" > "$NAME.sha256")
gh release upload "$TAG" --clobber "$OUTPUT/$NAME" "$OUTPUT/$NAME.sha256"
gh release edit "$TAG" --title "Field Guide for Android $VERSION" > /dev/null
echo "Attached $NAME to the draft $TAG."
