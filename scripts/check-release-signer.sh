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

# apksigner 36 and 37 print "Signer #1 certificate SHA-256 digest: …", 38 one line per scheme ("V2 Signer:
# certificate SHA-256 digest: …"); every version prints the count with -v.
REPORT="$("$APKSIGNER" verify -v --print-certs "$1")"
COUNT="$(sed -n 's/^Number of signers: //p' <<<"$REPORT")"
[[ "$COUNT" == "1" ]] || fail "$1 has ${COUNT:-an unknown number of} signers, not exactly one"
DIGESTS="$(sed -n 's/^.*[Ss]igner.* certificate SHA-256 digest: //p' <<<"$REPORT" | sort -u)"
[[ -n "$DIGESTS" && "$(wc -l <<<"$DIGESTS")" -eq 1 ]] || fail "$1's signer has not exactly one certificate digest"
[[ "$DIGESTS" == "$(tr -d '[:space:]' < "$PIN")" ]] || fail "$1 is signed by $DIGESTS, not the pinned release key"
echo "Signed by the pinned release key."
