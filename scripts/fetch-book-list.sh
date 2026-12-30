#!/usr/bin/env bash
# Fetches Field Guide's list of sourcebooks, which says what lore each book holds, and puts it into a catalog bundle
# at the path it has in a Field Guide checkout. The list is public and comes without a token.
#
# book-list.pin names it: commit=<the commit in scooper4711/field-guide>, sha256=<64 hex digits>, and missing=<how
# many of the deities and creatures it names the pinned catalog lacks>. Any other number stops the script, a lower
# one too: the list and the catalog then belong to different versions, and somebody has to look. A list without
# samples or bestiaries is an older form, which would leave creatures without their lore and say nothing.
#
# Usage: scripts/fetch-book-list.sh <bundle folder>
set -euo pipefail

fail() { echo "fetch-book-list: $*" >&2; exit 1; }

# pinned <key>: the value of "<key>=..." in the pin file
pinned() {
    local key="$1"
    sed -n "s/^$key=//p" "$PIN"
}

# named_ids: the entries the list names, one a line
named_ids() { jq -er '(.deities, .creatures) | keys[]' "$LIST"; }

[[ $# -eq 1 ]] || fail "usage: $0 <bundle folder>"
PIN="$(dirname "$0")/../book-list.pin"
CATALOG="$1/Generated/catalog.sqlite"
RESOURCES="$1/Sources/SourcebookLore/Resources"

COMMIT="$(pinned commit)"
SHA256="$(pinned sha256)"
EXPECTED="$(pinned missing)"
[[ "$COMMIT" =~ ^[0-9a-f]{40}$ && "$SHA256" =~ ^[0-9a-f]{64}$ && "$EXPECTED" =~ ^[0-9]+$ ]] ||
    fail "$PIN needs one commit= of 40 hex digits, one sha256= of 64 and one missing= number"
[[ -f "$CATALOG" ]] || fail "no catalog at $CATALOG"

DOWNLOAD="$(mktemp -d)"
trap 'rm -rf "$DOWNLOAD"' EXIT
LIST="$DOWNLOAD/sourcebooks.json"
curl --fail --silent --show-error --location --proto '=https' --proto-redir '=https' --max-time 60 \
    --user-agent "FieldGuideForAndroid-build (Tableside Toolkit; +https://www.tablesidetoolkit.com)" --output "$LIST" \
    "https://raw.githubusercontent.com/scooper4711/field-guide/$COMMIT/Sources/SourcebookLore/Resources/sourcebooks.json" ||
    fail "can't download the list of $COMMIT"
ACTUAL="$(sha256sum "$LIST" 2>/dev/null || shasum -a 256 "$LIST")"
[[ "${ACTUAL%% *}" == "$SHA256" ]] || fail "the list of $COMMIT doesn't match the pinned SHA-256"

jq -e '(.samples | length > 0) and (.bestiaries | length > 0)' "$LIST" > /dev/null ||
    fail "the list of $COMMIT has no samples or no bestiaries"
named_ids | LC_ALL=C sort -u > "$DOWNLOAD/named"
sqlite3 -readonly "$CATALOG" "SELECT id FROM entries" | LC_ALL=C sort -u > "$DOWNLOAD/known"
MISSING="$(LC_ALL=C comm -23 "$DOWNLOAD/named" "$DOWNLOAD/known" | wc -l | tr -d ' ')"
[[ "$MISSING" -eq "$EXPECTED" ]] ||
    fail "the catalog lacks $MISSING of the entries the list names, and $PIN says $EXPECTED: look at them, then pin"

mkdir -p "$RESOURCES"
cp "$LIST" "$RESOURCES/sourcebooks.json"
echo "Added the list of sourcebooks of $COMMIT"
