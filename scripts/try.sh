#!/bin/sh
# Shows the app on the tablet emulator: starts the emulator in a window unless one is running, waits until it has
# booted, then installs the debug APK and starts the app. `make try` builds the APK first.
#
#   EMULATOR_FLAGS   extra flags for the emulator, such as "-no-window" to run it without a window
#   AVD              the emulator to start (default FieldGuideTablet; `make avd` creates it)
set -eu

ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
ADB="$ANDROID_HOME/platform-tools/adb"
AVD="${AVD:-FieldGuideTablet}"
PACKAGE=io.github.scooper4711.fieldguide
APK="$(dirname "$0")/../app/build/outputs/apk/debug/app-debug.apk"
BOOT_SECONDS=300

is_booted() {
    [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]
}

start_emulator() {
    echo "Starting the $AVD emulator..."
    # Detached, so it keeps running when this terminal closes. Its window's close button shuts it down.
    # No snapshot: one costs 3 GB of disk to save a 20-second boot.
    # shellcheck disable=SC2086  # EMULATOR_FLAGS holds several flags
    nohup "$ANDROID_HOME/emulator/emulator" -avd "$AVD" -no-boot-anim -no-snapshot ${EMULATOR_FLAGS:-} \
        > "${TMPDIR:-/tmp}/field-guide-emulator.log" 2>&1 &
}

wait_for_boot() {
    waited=0
    until is_booted; do
        if [ "$waited" -ge "$BOOT_SECONDS" ]; then
            echo "try.sh: the emulator hasn't booted after $BOOT_SECONDS seconds" >&2
            exit 1
        fi
        sleep 2
        waited=$((waited + 2))
    done
}

[ -f "$APK" ] || { echo "try.sh: no APK at $APK: run 'make app' first" >&2; exit 1; }
"$ADB" start-server
is_booted || start_emulator
wait_for_boot
"$ADB" install -r "$APK"
# As the launcher starts it, so a later tap on its icon returns to this screen instead of opening a second one.
"$ADB" shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n "$PACKAGE/.MainActivity"
echo "Field Guide is running on the emulator. 'make stop' shuts the emulator down."
