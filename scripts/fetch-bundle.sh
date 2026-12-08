#!/usr/bin/env bash
# Fetches the catalog bundle that catalog-bundle.pin names from the private repo scooper4711/field-guide-bundle,
# checks its SHA-256 against the pin before unpacking, and unpacks it into the folder given, laid out like a Field
# Guide checkout: the build then takes it as -PfieldGuide=<folder>. Needs GH_TOKEN with read access to that repo.
#
# Usage: scripts/fetch-bundle.sh <folder>
set -euo pipefail

REPO="scooper4711/field-guide-bundle"
ASSET="field-guide-bundle.tar.gz"
PIN="$(dirname "$0")/../catalog-bundle.pin"

fail() { echo "fetch-bundle: $*" >&2; exit 1; }

# pinned <key>: the value of "<key>=..." in the pin file
pinned() { sed -n "s/^$1=//p" "$PIN"; }

[[ $# -eq 1 ]] || fail "usage: $0 <folder>"
[[ -f "$PIN" ]] || fail "no catalog-bundle.pin: no bundle has been pinned yet"
DESTINATION="$1"
TAG="$(pinned tag)"
SHA256="$(pinned sha256)"
[[ -n "$TAG" && "$SHA256" =~ ^[0-9a-f]{64}$ ]] || fail "catalog-bundle.pin needs tag= and a sha256= of 64 hex digits"

DOWNLOAD="$(mktemp -d)"
trap 'rm -rf "$DOWNLOAD"' EXIT
gh release download "$TAG" --repo "$REPO" --pattern "$ASSET" --dir "$DOWNLOAD"
ACTUAL="$(sha256sum "$DOWNLOAD/$ASSET" 2>/dev/null || shasum -a 256 "$DOWNLOAD/$ASSET")"
[[ "${ACTUAL%% *}" == "$SHA256" ]] || fail "$ASSET of $TAG doesn't match the pinned SHA-256: not unpacked"

rm -rf "$DESTINATION"
mkdir -p "$DESTINATION"
tar -xzf "$DOWNLOAD/$ASSET" -C "$DESTINATION" --no-same-owner
[[ -f "$DESTINATION/Generated/catalog.sqlite" ]] || fail "the bundle has no Generated/catalog.sqlite"
echo "Unpacked $TAG into $DESTINATION:"
cat "$DESTINATION/manifest.json"
