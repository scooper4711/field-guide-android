#!/usr/bin/env bash
# Prints the changelog's Unreleased section without its heading: a release's notes.
#
# Usage: scripts/release-notes.sh [CHANGELOG.md]
set -euo pipefail

awk '/^## \[Unreleased\]/ { inside = 1; next } /^## / { inside = 0 } inside' "${1:-CHANGELOG.md}" \
    | sed '/./,$!d'
