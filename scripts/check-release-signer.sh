#!/usr/bin/env bash
# Fails unless the APK given is signed by exactly one key, the one release-key.sha256 pins (its certificate's
# SHA-256). Android updates an installed app only from the same key: a release signed by another can't go out.
#
# Usage: scripts/check-release-signer.sh <apk>
set -euo pipefail

PIN="$(dirname "$0")/../release-key.sha256"

fail() { echo "check-release-signer: $*" >&2; exit 1; }

[[ $# -eq 1 ]] || fail "usage: $0 <apk>"
[[ -f "$PIN" ]] || fail "no release-key.sha256: pin the release key's certificate first"
APKSIGNER="$(find "${ANDROID_HOME:?}/build-tools" -name apksigner -type f | sort -V | tail -1)"
[[ -n "$APKSIGNER" ]] || fail "no apksigner under $ANDROID_HOME/build-tools"

SIGNERS="$("$APKSIGNER" verify --print-certs "$1" | sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p')"
[[ "$(wc -l <<<"$SIGNERS")" -eq 1 && -n "$SIGNERS" ]] || fail "$1 has not exactly one signer"
[[ "$SIGNERS" == "$(tr -d '[:space:]' < "$PIN")" ]] || fail "$1 is signed by $SIGNERS, not the pinned release key"
echo "Signed by the pinned release key."
