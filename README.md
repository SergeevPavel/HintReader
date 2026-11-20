# BookReader

Android FB2 e-book reader (Kotlin, Jetpack Compose).

## Modules
- `:fb2` — pure Kotlin/JVM FB2 parser and document model (unit-tested on the JVM).
- `:app` — Android application: library, reader UI, layout/pagination engine.

## Build
```
./gradlew :fb2:test          # parser unit tests
./gradlew :app:assembleDebug # debug APK -> app/build/outputs/apk/debug/
./gradlew :app:installDebug  # install on a connected device/emulator
```
Requires JDK 17+ and Android SDK 36 (`local.properties` → `sdk.dir`).

## Emulator (baseline device: 10" tablet, portrait)

One-time setup — create the AVD `BookReader_Tablet_10` (1600×2560, 320 dpi, API 37):
```
./scripts/create-tablet-avd.sh
```
The script needs the `android-37.0 / google_apis_playstore / x86_64` system image
(Android Studio → Settings → Languages & Frameworks → Android SDK → SDK Platforms →
"Show Package Details" → Android 37 → "Google Play Intel x86_64 Atom System Image").
Alternatively, create it in Android Studio's Device Manager: *Medium Tablet*, API 37, portrait.

Start the emulator in interactive mode (with a window you can click and swipe in):
```
~/Library/Android/sdk/emulator/emulator -avd BookReader_Tablet_10 &
```
Useful flags: `-no-snapshot-load` (cold boot), `-wipe-data` (factory reset).
You can also start it from Android Studio → Device Manager → ▶.

Install and launch the app once the emulator has booted:
```
./gradlew :app:installDebug
~/Library/Android/sdk/platform-tools/adb shell am start -n com.bookreader.app/.MainActivity
```
Copy a test book to the emulator's Downloads folder so it can be picked in the app:
```
~/Library/Android/sdk/platform-tools/adb push mybook.fb2 /sdcard/Download/
```
Stop the emulator: close its window, or `~/Library/Android/sdk/platform-tools/adb emu kill`.

## Planning
- [Milestone #1 plan](docs/MILESTONE_1_PLAN.md)
