# Emulator setup

Optional, secondary target — the primary test device is the real tablet (see [DEVICE_TESTING.md](DEVICE_TESTING.md)).
The emulator is noticeably slower. Configuration: 10" tablet, portrait, 1600×2560 @ 320 dpi, API 37.

## Create the AVD

One-time setup — create the AVD `HintReader_Tablet_10` (1600×2560, 320 dpi, API 37):
```
./scripts/create-tablet-avd.sh
```
The script needs the `android-37.0 / google_apis_playstore / x86_64` system image
(Android Studio → Settings → Languages & Frameworks → Android SDK → SDK Platforms →
"Show Package Details" → Android 37 → "Google Play Intel x86_64 Atom System Image").
Alternatively, create it in Android Studio's Device Manager: *Medium Tablet*, API 37, portrait.

## Start

Start the emulator in interactive mode (with a window you can click and swipe in):
```
~/Library/Android/sdk/emulator/emulator -avd HintReader_Tablet_10 &
```
Useful flags: `-no-snapshot-load` (cold boot), `-wipe-data` (factory reset).
Headless runs (`-no-window`): restoring the saved snapshot left the device `offline` for
minutes twice — start with `-no-snapshot-load` (boot ~1 min); the app's data may be gone.
You can also start it from Android Studio → Device Manager → ▶.

## Install and run the app

Install and launch the app once the emulator has booted:
```
./gradlew :app:installDebug
~/Library/Android/sdk/platform-tools/adb shell am start -n com.hintreader.app.dev/com.hintreader.app.MainActivity
```
Copy a test book to the emulator's Downloads folder so it can be picked in the app:
```
~/Library/Android/sdk/platform-tools/adb push mybook.fb2 /sdcard/Download/
```
Stop the emulator: close its window, or `~/Library/Android/sdk/platform-tools/adb emu kill`.

## Phone emulator (smoke checks)

The AVD `Medium_Phone_API_37.0` (Android 17) is used for phone smoke checks. With the tablet
connected too, select it with `ANDROID_SERIAL=emulator-5554 scripts/device.sh ...`.
- If adb shows the emulator as `offline`, try `adb reconnect offline`; otherwise kill it and
  cold-boot: `emulator -avd Medium_Phone_API_37.0 -no-window -no-snapshot-load -no-snapshot-save`.
- The first time the reader hides the system bars, Android shows a one-time "Viewing full
  screen" hint over the page.
- Stop it when done: `adb -s emulator-5554 emu kill`.
