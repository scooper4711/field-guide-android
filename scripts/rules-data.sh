#!/usr/bin/env bash
# Prints the line a release's notes end in: the rules data in a catalog bundle, read from its manifest.json, e.g.
# "Rules data: Pathfinder 8.7.0 and Starfinder 1.7.0, from Field Guide 2.1.0."
#
# Usage: scripts/rules-data.sh <bundle manifest.json>
set -euo pipefail

fail() { echo "rules-data: $*" >&2; exit 1; }

[[ $# -eq 1 ]] || fail "usage: $0 <bundle manifest.json>"
MANIFEST="$1"
RULES="$(jq -er '[.pf2eRelease.releases[]
    | if startswith("pf2e-") then "Pathfinder " + .[5:]
      elif startswith("sf2e-") then "Starfinder " + .[5:]
      else error("unknown rules release \(.)") end]
    | sort | if length == 0 then error("no rules release") else join(" and ") end' "$MANIFEST")" ||
    fail "can't read the rules releases from $MANIFEST"
FIELD_GUIDE="$(jq -er .fieldGuideVersion "$MANIFEST")" || fail "no fieldGuideVersion in $MANIFEST"
echo "Rules data: $RULES, from Field Guide $FIELD_GUIDE."
