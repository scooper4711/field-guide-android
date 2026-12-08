#!/usr/bin/env bash
# Makes the key that signs every release of Field Guide for Android, once. Android installs an update only when it is
# signed with the same key as the installed app: a lost key means nobody's copy can ever be updated, so back it up.
#
# The keystore goes to ~/git/signing (KEYSTORE chooses another path) and its password, made at random, to the login
# keychain, where `make release` reads it. Neither is printed. It refuses to replace a keystore that exists.
# SERVICE names the keychain item: give a trial run with a throwaway KEYSTORE a SERVICE of its own too.
#
# Usage: scripts/make-release-key.sh
set -euo pipefail

KEYSTORE="${KEYSTORE:-$HOME/git/signing/field-guide-android.p12}"
SERVICE="${SERVICE:-field-guide-android-release}"
ALIAS="field-guide"
KEYTOOL="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}/bin/keytool"

fail() { echo "make-release-key: $*" >&2; exit 1; }

[[ -e "$KEYSTORE" ]] && fail "$KEYSTORE exists: a release key is never replaced"
security find-generic-password -s "$SERVICE" >/dev/null 2>&1 && fail "the keychain already holds $SERVICE"

FIELD_GUIDE_KEYSTORE_PASSWORD="$(openssl rand -base64 32 | tr -d '/+=' | cut -c1-32)"
export FIELD_GUIDE_KEYSTORE_PASSWORD

# The password is stored first: a keystore whose password was never kept could never be opened.
# Through security's own prompt, so the password never shows on a command line.
printf 'add-generic-password -s %s -a %s -w %s\n' "$SERVICE" "$ALIAS" "$FIELD_GUIDE_KEYSTORE_PASSWORD" | security -i \
    || fail "the keychain refused the password; nothing was made"
[[ "$(security find-generic-password -s "$SERVICE" -w)" == "$FIELD_GUIDE_KEYSTORE_PASSWORD" ]] \
    || fail "the keychain's $SERVICE doesn't read back as stored: delete it and run this again"

umask 077
if ! "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" -storetype PKCS12 -alias "$ALIAS" \
    -keyalg RSA -keysize 4096 -validity 36500 \
    -dname "CN=Tableside Toolkit, O=Tableside Toolkit" \
    -storepass:env FIELD_GUIDE_KEYSTORE_PASSWORD -keypass:env FIELD_GUIDE_KEYSTORE_PASSWORD; then
    rm -f "$KEYSTORE"
    security delete-generic-password -s "$SERVICE" >/dev/null
    fail "keytool failed; the keychain item and any partial keystore were removed"
fi

echo "Made $KEYSTORE; its password is in the login keychain as $SERVICE."
echo "Back up both now, together. The password: security find-generic-password -s $SERVICE -w"
echo "Pin the certificate in release-key.sha256 (the SHA256 line below, without colons, in lower case):"
"$KEYTOOL" -list -v -keystore "$KEYSTORE" -storepass:env FIELD_GUIDE_KEYSTORE_PASSWORD | grep "SHA256:"
