#!/usr/bin/env bash
# Tests fetch-book-list.sh with a stand-in for curl, which gives a list made here: no network. The books, deities and
# creatures are made up. Run it from anywhere; it exits 1 when a case fails.
set -euo pipefail

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
FAILURES=0
COMMIT="$(printf 'a%.0s' {1..40})"
PIN="$WORK/repo/book-list.pin"
CATALOG="$WORK/bundle/Generated/catalog.sqlite"
ADDED="$WORK/bundle/Sources/SourcebookLore/Resources/sourcebooks.json"

# The script reads the pin beside its own folder, so a copy of it runs beside a pin made here.
mkdir -p "$WORK/repo/scripts" "$WORK/bin"
cp "$(cd "$(dirname "$0")" && pwd)/fetch-book-list.sh" "$WORK/repo/scripts/"

# The stand-in: writes the list to the file after --output, and notes how it was called.
cat > "$WORK/bin/curl" <<'CURL'
#!/usr/bin/env bash
echo "$*" >> "$CALLS"
[[ "$STUB" == refuses ]] && { echo "curl: (22) 404" >&2; exit 22; }
while [[ $# -gt 0 && "$1" != --output ]]; do shift; done
[[ $# -ge 2 ]] || { echo "curl was called without --output" >&2; exit 2; }
cp "$SERVED" "$2"
CURL
chmod +x "$WORK/bin/curl"
export PATH="$WORK/bin:$PATH" CALLS="$WORK/calls" SERVED="$WORK/served.json" STUB=works

digest() {
    local file="$1"
    { sha256sum "$file" 2>/dev/null || shasum -a 256 "$file"; } | cut -d' ' -f1
}

# pin <missing>: a right pin for the list that is served
pin() {
    local missing="$1"
    printf 'commit=%s\nsha256=%s\nmissing=%s\n' "$COMMIT" "$(digest "$SERVED")" "$missing" > "$PIN"
}

# new_case: a list of three entries, a catalog that has two of them, a right pin, and no calls
new_case() {
    rm -rf "$WORK/bundle" "$CALLS"
    : > "$CALLS"
    STUB=works
    mkdir -p "$(dirname "$CATALOG")"
    sqlite3 "$CATALOG" "CREATE TABLE entries (id TEXT);
        INSERT INTO entries VALUES ('tinmouse'), ('teapot-god'), ('hat')"
    echo '{"samples": ["one"], "bestiaries": ["two"], "deities": {"teapot-god": 1},
        "creatures": {"tinmouse": 1, "spoonbird": 1}}' > "$SERVED"
    pin 1
}

# fetch [argument...]: runs the script; its exit status is in STATUS and what it said in SAID
fetch() {
    STATUS=0
    SAID="$("$WORK/repo/scripts/fetch-book-list.sh" "${@-$WORK/bundle}" 2>&1)" || STATUS=$?
}

check() {
    local name="$1"
    shift
    if "$@"; then echo "ok: $name"; else echo "FAILED: $name (exit $STATUS: $SAID)"; FAILURES=$((FAILURES + 1)); fi
}

# refused <words>: it stopped with these words, and added no list
refused() {
    local words="$1"
    [[ $STATUS -ne 0 && "$SAID" == *"$words"* && ! -e "$ADDED" ]]
}
no_download() { [[ ! -s "$CALLS" ]]; }

new_case; fetch
check "the pinned list is added where a checkout has it" cmp -s "$SERVED" "$ADDED"
check "the log names the commit and nothing in the list" test "$SAID" = "Added the list of sourcebooks of $COMMIT"
check "it comes from the pinned commit" \
    grep -q "https://raw.githubusercontent.com/scooper4711/field-guide/$COMMIT/Sources/.*/sourcebooks.json\$" "$CALLS"
check "over HTTPS only, also after a redirect" grep -q -- "--proto =https --proto-redir =https" "$CALLS"

for wrong in "commit=abc" "commit=" "commit=$COMMIT
commit=$COMMIT" "sha256=abc" "sha256=$(printf 'A%.0s' {1..64})" "missing=" "missing=-1" "missing=two"; do
    new_case
    key="${wrong%%=*}"
    { grep -v "^$key=" "$PIN" || true; echo "$wrong"; } > "$WORK/pin"
    mv "$WORK/pin" "$PIN"
    fetch
    check "a pin with a wrong $key is refused: ${wrong:0:16}" refused "needs one commit="
    check "and nothing is downloaded" no_download
done

new_case; rm "$PIN"; fetch
check "no pin file is refused" test "$STATUS" -ne 0 -a ! -e "$ADDED"

new_case; rm "$CATALOG"; fetch
check "a bundle without a catalog is refused" refused "no catalog at"
check "and nothing is downloaded" no_download

new_case; fetch one two
check "two folders are refused" refused "usage:"

new_case; STUB=refuses; fetch
check "a failed download stops" refused "can't download the list of $COMMIT"

new_case; echo '{}' > "$SERVED"; fetch
check "another SHA-256 is refused" refused "doesn't match the pinned SHA-256"

for part in samples bestiaries; do
    for change in "del(.$part)" ".$part = []"; do
        new_case; jq "$change" "$SERVED" > "$WORK/older" && mv "$WORK/older" "$SERVED"; pin 1; fetch
        check "a list with $change is refused" refused "has no samples or no bestiaries"
    done
done

for part in deities creatures; do
    new_case; jq "del(.$part)" "$SERVED" > "$WORK/older" && mv "$WORK/older" "$SERVED"; pin 1; fetch
    check "a list without $part is refused" test "$STATUS" -ne 0 -a ! -e "$ADDED"
done

for missing in 0 2; do
    new_case; pin "$missing"; fetch
    check "a pin that says $missing are missing is refused when it is 1" refused "the catalog lacks 1 of the entries"
done

[[ $FAILURES -eq 0 ]] || { echo "$FAILURES failed"; exit 1; }
