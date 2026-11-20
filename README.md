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

## Real device (primary): HUAWEI MatePad 10.4 (BAH3-W59, Android 10 / API 29, 1200×2000 @ 320 dpi)

One-time setup on the tablet:
1. Settings → About tablet → tap **Build number** 7 times (enables Developer options).
2. Settings → System & updates → Developer options → enable **USB debugging**
   (optionally also *Allow ADB debugging in charge only mode*).
3. Connect via USB, choose *Transfer files* if asked, and accept the
   *Allow USB debugging?* prompt (tick *Always allow from this computer*).

Check the connection, then build, install and launch:
```
~/Library/Android/sdk/platform-tools/adb devices -l   # must show the device as "device", not "unauthorized"
./gradlew :app:installDebug
~/Library/Android/sdk/platform-tools/adb shell am start -n com.bookreader.app/.MainActivity
```
Or simply press ▶ Run in Android Studio with the tablet selected. Test books can be
copied with `adb push mybook.fb2 /sdcard/Download/`.

Troubleshooting: if the device is `unauthorized`, revoke USB debugging authorizations in
Developer options, reconnect and accept the prompt again. If installation is blocked,
disable *Monitor apps installed via ADB* in Developer options.
Note: Huawei devices have no Google Play services — the app must not depend on them.

## Testing on the device
Automated change → reinstall → verify loop: see [docs/DEVICE_TESTING.md](docs/DEVICE_TESTING.md)
(`scripts/device.sh smoke` for a quick check).

## Emulator
Optional and slower — see [docs/EMULATOR.md](docs/EMULATOR.md).

## Planning
- [Milestone #1 plan](docs/MILESTONE_1_PLAN.md)
