#!/usr/bin/env bash
# Device test helper for the change -> reinstall -> verify loop on a USB-connected device.
# See docs/DEVICE_TESTING.md. Coordinates are calibrated for the baseline device
# (HUAWEI MatePad 10.4, 1200x2000 portrait); override via env vars for other devices.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
ADB="$SDK/platform-tools/adb"
# Development app "HintReader Dev" (debug build). The PM's app is the release build,
# $RELEASE_PKG: never install debug builds over it. PKG=$RELEASE_PKG targets the release app
# (start, tap, ... for release checks, see docs/RELEASE.md).
RELEASE_PKG=com.hintreader.app
PKG="${PKG:-$RELEASE_PKG.dev}"
SHOTS="${SHOTS:-$ROOT/build/device-shots}"
DL=/sdcard/Download
DEBUG_IMPORT_DIR="/sdcard/Android/data/$PKG/files/debug-import"

# Calibrated tap points (x y)
ADD_BOOK="${ADD_BOOK:-1047 111}"           # Library "+" button (absent while the library is empty)
PICKER_SEARCH="${PICKER_SEARCH:-1022 112}" # file picker search icon
PICKER_FIRST="${PICKER_FIRST:-240 462}"    # first search result

usage() {
  cat <<USAGE
Usage: scripts/device.sh <command> [args]
  check              verify exactly one device is connected and awake
  install            build and install HintReader Dev (debug)
  release [apk]      install a release APK (default: build the signed one) as an update of HintReader (docs/RELEASE.md)
  start              force-stop, clear logs, launch the app
  shot <name>        save screenshot to build/device-shots/<name>.png
  push <file>...     copy test files (name must start with br_) to $DL
  pick <query>       tap "+", search the picker for <query>, pick the first result
  import <file>...   debug-only import without the picker; prints RESULT imported/duplicate/invalid
  open <id>          open a book in the reader by library id
  tap <x> <y>        tap a screen point
  swipe <x1> <y1> <x2> <y2> [ms]  swipe (default 300 ms; longer = a slow drag)
  back               press Back
  type <text>        type into the focused field, one character at a time
  longpress <x> <y>  long-press a screen point
  crashes            print crash log; exits 1 if the app crashed
  log [tag]          print app log lines (optionally for one tag)
  fg                 print the foreground package
Input commands (tap/swipe/back/pick) abort unless the expected app is in the foreground
(our app by default; set EXPECT=<package> for tap/swipe/back in other apps).
  cleanup            delete br_* test files from the device
  smoke              install + start + shot smoke + crashes
  instrumented [cls] run instrumented tests on the device (app data is kept)
USAGE
}

adb() { "$ADB" "$@"; }

PICKER_PKG=com.android.documentsui

# Package of the currently resumed (foreground) activity.
# "mResumedActivity:" (Android 10) or "ResumedActivity:" (newer versions).
fg() { adb shell dumpsys activity activities | sed -n 's/.*ResumedActivity: ActivityRecord{[^ ]* [^ ]* \([^/ ]*\)\/.*/\1/p' | head -1; }

# Safety: never send input unless the expected app is in the foreground.
# Input sent blindly could land on the launcher or another (personal) app.
expect_fg() {
  local want="$1" got
  for _ in 1 2 3 4 5; do got=$(fg); [[ "$got" == "$want" ]] && return 0; sleep 1; done
  echo "ABORT: expected $want in foreground, found '${got:-none}'. No input sent." >&2
  exit 2
}

cmd_check() {
  # With several devices connected, select one with ANDROID_SERIAL=<serial> (standard adb variable).
  if [[ -n "${ANDROID_SERIAL:-}" ]]; then
    adb devices | awk 'NR>1 && $2=="device" {print $1}' | grep -qx "$ANDROID_SERIAL" \
      || { echo "Device $ANDROID_SERIAL not connected:"; adb devices; exit 1; }
  else
    local n; n=$(adb devices | awk 'NR>1 && $2=="device"' | wc -l | tr -d ' ')
    [[ "$n" == 1 ]] || { echo "Expected 1 connected device, found $n (set ANDROID_SERIAL):"; adb devices; exit 1; }
  fi
  adb shell dumpsys power | grep -q "mWakefulness=Awake" || { echo "Device screen is off — wake and unlock it"; exit 1; }
  echo "OK: $(adb shell getprop ro.product.model | tr -d '\r'), Android $(adb shell getprop ro.build.version.release | tr -d '\r')"
}
cmd_install() {
  # Gradle installs on every connected device; with ANDROID_SERIAL install only there.
  if [[ -n "${ANDROID_SERIAL:-}" ]]; then
    (cd "$ROOT" && ./gradlew -q :app:assembleDebug --console=plain) && adb install -r "$ROOT/app/build/outputs/apk/debug/app-debug.apk" >/dev/null && echo "Installed"
  else
    (cd "$ROOT" && ./gradlew -q :app:installDebug --console=plain) && echo "Installed"
  fi
}
cmd_start() {
  # Close a picker left open by a previous run before restarting the app.
  [[ "$(fg)" == "$PICKER_PKG" ]] && adb shell input keyevent KEYCODE_BACK && sleep 1
  adb shell am force-stop "$PKG"; adb logcat -c
  for _ in 1 2; do
    adb shell am start -W -n "$PKG/$RELEASE_PKG.MainActivity" >/dev/null; sleep 2
    [[ "$(fg)" == "$PKG" ]] && { echo "Started"; return; }
  done
  expect_fg "$PKG"
}
cmd_shot() {
  mkdir -p "$SHOTS"; local f="$SHOTS/${1:?name}.png"
  adb exec-out screencap -p > "$f"; echo "$f"
}
cmd_push() {
  for f in "$@"; do
    [[ "$(basename "$f")" == br_* ]] || { echo "Refusing to push $f: test files must start with br_"; exit 1; }
    adb push "$f" "$DL/" >/dev/null && echo "Pushed $(basename "$f")"
  done
}
cmd_pick() {
  local q="${1:?query}"
  expect_fg "$PKG"
  adb shell input tap $ADD_BOOK; sleep 3
  expect_fg "$PICKER_PKG"
  # The picker remembers its last search: tapping the search icon either opens search or
  # focuses the existing query. Either way, wait for focus and clear the field before typing
  # (typing immediately after focusing drops characters).
  adb shell input tap $PICKER_SEARCH; sleep 1.5
  adb shell input keyevent KEYCODE_MOVE_END
  adb shell input keyevent $(printf 'KEYCODE_DEL %.0s' {1..40})
  expect_fg "$PICKER_PKG"
  # Type one character at a time: the IME drops characters from a fast `input text` burst.
  # Results update live while typing, so no Enter is needed.
  sleep 0.5; local i; for ((i = 0; i < ${#q}; i++)); do adb shell input text "${q:$i:1}"; sleep 0.3; done
  sleep 2
  expect_fg "$PICKER_PKG"
  adb shell input tap $PICKER_FIRST; sleep "${PICK_SETTLE:-3}" # PICK_SETTLE=0 to screenshot immediately
  expect_fg "$PKG"; echo "Picked '$q'"
}
cmd_import() {
  # Debug-only import shortcut (no picker): push into the app's own dir, then start the
  # invisible DebugImportActivity (activity starts are not blocked like broadcasts).
  local f name before after line
  for f in "$@"; do
    name=$(basename "$f")
    adb push "$f" "$DEBUG_IMPORT_DIR/$name" >/dev/null 2>&1 || { echo "Cannot push $f"; exit 1; }
    before=$(adb logcat -d -s DebugImport:* | grep -c "RESULT" || true)
    adb shell am start -n "$PKG/$RELEASE_PKG.debug.DebugImportActivity" --es file "$name" >/dev/null
    for _ in $(seq 1 30); do
      after=$(adb logcat -d -s DebugImport:* | grep -c "RESULT" || true)
      [[ "$after" -gt "$before" ]] && break; sleep 0.5
    done
    line=$(adb logcat -d -s DebugImport:* | grep "RESULT" | tail -1 | sed 's/.*RESULT /RESULT /' || true)
    if [[ "$after" -gt "$before" ]]; then echo "$line"; else echo "RESULT timeout: $name"; exit 1; fi
  done
}
cmd_open() {
  # Opens a book in the reader by library id (as printed by `import`).
  adb shell am start -n "$PKG/$RELEASE_PKG.MainActivity" --el bookId "${1:?book id}" >/dev/null 2>&1
  sleep 1; expect_fg "$PKG"; echo "Opened book ${1}"
}
cmd_crashes() {
  local out; out=$(adb logcat -d -b crash | grep -v "^--------- beginning" || true)
  if [[ -n "$out" ]]; then echo "$out"; exit 1; else echo "No crashes"; fi
}
cmd_log() {
  local pid; pid=$(adb shell pidof "$PKG" | tr -d '\r' || true)
  [[ -n "$pid" ]] || { echo "App not running"; return; }
  if [[ -n "${1:-}" ]]; then adb logcat -d --pid="$pid" -s "$1"; else adb logcat -d --pid="$pid"; fi
}
cmd_cleanup() { adb shell "rm -f $DL/br_*"; echo "Removed br_* from $DL"; }
cmd_instrumented() {
  # Installs app + test APKs and runs them with `am instrument` (unlike Gradle's
  # connectedAndroidTest this does not uninstall the app, so app data survives).
  # Optional argument: a test class (or class#method) to run only that.
  (cd "$ROOT" && ./gradlew -q :app:installDebug :app:installDebugAndroidTest --console=plain)
  local out
  out=$(adb shell am instrument -w ${1:+-e class "$1"} "$PKG.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r')
  # The test APK has no launcher activity, so launchers show it as an "app details" icon on the
  # PM's home screen: never leave it installed.
  adb uninstall "$PKG.test" >/dev/null 2>&1 || true
  if echo "$out" | grep -q "^OK ("; then
    echo "$out" | grep "^OK ("
  else
    echo "$out" | tail -60; echo "Instrumented tests FAILED"; exit 1
  fi
}
cmd_release() {
  # Release APK (R8, not debuggable), installed as an update of the PM's app: data kept.
  # With an argument: that APK (the CI-built draft); without: build and sign one locally, which
  # needs the key in ~/.hintreader (see docs/RELEASE.md).
  local apk="${1:-}"
  if [[ -z "$apk" ]]; then
    [[ -f "$HOME/.hintreader/release.properties" ]] || { echo "No release signing config in ~/.hintreader" >&2; exit 1; }
    (cd "$ROOT" && ./gradlew -q :app:assembleRelease --console=plain)
    apk="$ROOT/app/build/outputs/apk/release/app-release.apk"
  fi
  adb install -r "$apk" >/dev/null && echo "Installed $(basename "$apk")"
}
cmd_smoke() { cmd_check; cmd_install; cmd_start; cmd_shot smoke; cmd_crashes; }

c="${1:-}"; shift || true
case "$c" in
  check|install|release|start|shot|push|pick|import|open|crashes|log|cleanup|smoke|instrumented) "cmd_$c" "$@" ;;
  tap) expect_fg "${EXPECT:-$PKG}"; adb shell input tap "${1:?x}" "${2:?y}" ;;
  swipe) expect_fg "${EXPECT:-$PKG}"; adb shell input swipe "$1" "$2" "$3" "$4" "${5:-300}" ;;
  longpress) expect_fg "${EXPECT:-$PKG}"; adb shell input swipe "${1:?x}" "${2:?y}" "$1" "$2" 1000 ;;
  back) expect_fg "${EXPECT:-$PKG}"; adb shell input keyevent KEYCODE_BACK ;;
  clear) expect_fg "${EXPECT:-$PKG}"; adb shell input keyevent KEYCODE_MOVE_END; adb shell input keyevent $(printf 'KEYCODE_DEL %.0s' {1..80}) ;;
  type) expect_fg "${EXPECT:-$PKG}"; t="${1:?text}"; for ((i = 0; i < ${#t}; i++)); do adb shell input text "${t:$i:1}"; sleep 0.3; done ;;
  fg) fg ;;
  *) usage; [[ -z "$c" ]] || exit 1 ;;
esac
