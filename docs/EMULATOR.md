# Emulators

Optional, secondary targets: the primary test device is the real tablet (see
[DEVICE_TESTING.md](DEVICE_TESTING.md)). Emulators are slower; they cover other Android
versions and screen sizes, and the README screenshots.

| AVD | Android | Screen | Used for |
|---|---|---|---|
| `HintReader_Tablet_10` | 17 (API 37) | 1600×2560 @ 320 dpi, 10" tablet | Tablet checks without the real tablet; README tablet screenshots |
| `Medium_Phone_API_37.0` | 17 | phone | Phone smoke checks |
| `HintReader_Phone_API33` | 13 | 1080×2400 @ 480 dpi, camera cutout | Phone checks on an older system (as the PM's realme 8), cutout and window changes; README phone screenshots |

## Tablet emulator

### Create the AVD

One-time setup — create the AVD `HintReader_Tablet_10` (1600×2560, 320 dpi, API 37):
```
./scripts/create-tablet-avd.sh
```
The script needs the `android-37.0 / google_apis_playstore / x86_64` system image
(Android Studio → Settings → Languages & Frameworks → Android SDK → SDK Platforms →
"Show Package Details" → Android 37 → "Google Play Intel x86_64 Atom System Image").
Alternatively, create it in Android Studio's Device Manager: *Medium Tablet*, API 37, portrait.

### Start

Start the emulator in interactive mode (with a window you can click and swipe in):
```
~/Library/Android/sdk/emulator/emulator -avd HintReader_Tablet_10 &
```
Useful flags: `-no-snapshot-load` (cold boot), `-wipe-data` (factory reset).
Headless runs (`-no-window`): restoring the saved snapshot can leave the device `offline` —
start with `-no-snapshot-load` (boot ~1 min); the app's data may then be gone.
You can also start it from Android Studio → Device Manager → ▶.

### Install and run the app

Install and launch HintReader Dev once the emulator has booted:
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

## Android 13 phone emulator

`HintReader_Phone_API33`: Android 13 without Google APIs (`system-images;android-33;default;x86_64`),
1080×2400 @ 480 dpi (360 dp wide, as the PM's realme 8), with a camera cutout (Pixel 6
profile). Android 9–14 treat the display cutout and edge-to-edge windows differently from
Android 15+, so window and cutout changes are checked here too. Start it on its own port so it
does not clash with the Android 17 phone:
```
~/Library/Android/sdk/emulator/emulator -avd HintReader_Phone_API33 -no-window -no-snapshot-save -no-audio -port 5556
```
and select it with `ANDROID_SERIAL=emulator-5556`. A new emulator has no
`Android/data/com.hintreader.app.dev/files/debug-import` folder until the app creates it:
create it with `adb shell mkdir -p` before the first `scripts/device.sh import`.

Recreate it with the SDK command-line tools (`cmdline-tools/latest`):
```
avdmanager create avd -n HintReader_Phone_API33 -k "system-images;android-33;default;x86_64" -d pixel_6
```
then set `hw.lcd.width=1080`, `hw.lcd.height=2400`, `hw.lcd.density=480` in its `config.ini`.

## Other screens on one emulator

Other phone and tablet sizes are emulated on a running phone emulator without new AVDs; reset
everything afterwards:

| What | Set | Reset |
|---|---|---|
| Screen size and density | `adb shell wm size 720x1280`, `adb shell wm density 320` | `wm size reset`, `wm density reset` |
| Font scale | `adb shell settings put system font_scale 1.3` | `... font_scale 1.0` |
| Landscape | `adb shell settings put system accelerometer_rotation 0` and `... user_rotation 1` | `user_rotation 0` |
| Camera cutout | `adb shell cmd overlay enable-exclusive --category com.android.internal.display.cutout.emulation.hole` | `cmd overlay disable com.android.internal.display.cutout.emulation.hole` |
| 3-button navigation | `adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.threebutton` | `... navbar.gestural` |

Sizes used in QA: small phone 720×1280 @ 320, large phone 1440×3120 @ 560, 7" tablet
1200×1920 @ 240, foldable inner screen 1840×2208 @ 420. Changing the size re-paginates the
open book (a new geometry).

## README screenshots

The images in `docs/images/` are emulator screenshots in device frames, never taken on the
baseline tablet (its library and status bar are personal).
- Books: copies of the Gutenberg corpus books with their covers embedded (cover images from
  the Gutenberg mirror, `<id>/<id>-h/images/cover.jpg`), named `br_show_*.fb2`, kept outside
  the repo; imported with `scripts/device.sh import` into a cleared HintReader Dev. EPUB editions from the
  mirror have their covers and need no preparation.
- Phone: the Android 13 emulator with `adb shell wm size 1080x2424` (the Pixel 9 frame's
  screen) and gesture navigation (`cmd overlay enable
  com.android.internal.systemui.navbar.gestural`). Tablet: the tablet emulator as is
  (1600×2560, the Pixel Tablet frame's screen turned to portrait).
- Clean status bar: System UI demo mode (`settings put global sysui_demo_allowed 1`, then
  `am broadcast -a com.android.systemui.demo -e command enter`, `clock -e hhmm 1000`,
  `notifications -e visible false`, …); again after each change of size or density.
- Framing: `scripts/frame-screenshots.py <shots> docs/images` with Android Studio's device
  art; it expects `phone-word`, `tablet-word` (hero), `phone-library`, `tablet-cover`,
  `phone-find`.
