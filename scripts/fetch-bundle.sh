#!/usr/bin/env bash
# Fetches the catalog bundle that catalog-bundle.pin names from the private repo scooper4711/field-guide-bundle, with
# the kit's script, which checks its SHA-256 before unpacking. The folder is then laid out like a Field Guide
# checkout: the build takes it as -PfieldGuide=<folder>. The list of sourcebooks isn't in the bundle and is added to it
# by fetch-book-list.sh, and the pinned tag last, as catalog-bundle.tag: the build orders catalogs by it, and a folder
# without it is no published bundle. Needs GH_TOKEN with read access to that repo.
# The folder must be new, empty or an earlier bundle: nothing else is replaced.
#
# Usage: scripts/fetch-bundle.sh <folder>
set -euo pipefail

[[ $# -eq 1 ]] || { echo "usage: $0 <folder>" >&2; exit 1; }
ROOT="$(dirname "$0")/.."
TAG_FILE="$1/catalog-bundle.tag"

# Gone before anything else happens, so a fetch that fails never leaves an old tag beside a new catalog.
rm -f "$TAG_FILE"

# The build takes Images, Fonts and Licenses by pattern: a bundle without them would build, and ship without icons,
# action glyphs or license texts.
"$ROOT/kit/scripts/release/fetch-bundle.sh" scooper4711/field-guide-bundle field-guide-bundle.tar.gz \
    "$ROOT/catalog-bundle.pin" "$1" \
    Generated/catalog.sqlite Generated/Images Generated/Fonts Generated/Licenses Generated/SkinArt/skins.json \
    Sources/FieldGuideUI/Resources/entry.css
"$ROOT/scripts/fetch-book-list.sh" "$1"
sed -n 's/^tag=//p' "$ROOT/catalog-bundle.pin" > "$TAG_FILE"
