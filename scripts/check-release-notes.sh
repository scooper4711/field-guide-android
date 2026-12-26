#!/usr/bin/env bash
# Fails unless the description of the release v<VERSION> names the rules data of the bundle given, the one the APK is
# built with (written by scripts/write-release-notes.sh).
#
# Usage: scripts/check-release-notes.sh <bundle manifest.json>
set -euo pipefail

fail() { echo "check-release-notes: $*" >&2; exit 1; }

[[ $# -eq 1 ]] || fail "usage: $0 <bundle manifest.json>"
RULES="$("$(dirname "$0")/rules-data.sh" "$1")"
TAG="v$(tr -d '[:space:]' < "$(dirname "$0")/../VERSION")"
# A description edited on GitHub's web page comes back with CRLF line ends.
BODY="$(gh release view "$TAG" --json body -q .body | tr -d '\r')" || fail "there is no release $TAG"
grep -qxF "$RULES" <<<"$BODY" ||
    fail "the description of $TAG doesn't say \"$RULES\": write it with scripts/write-release-notes.sh"
echo "The description of $TAG says \"$RULES\""
