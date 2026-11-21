# Device testing

Every change to app code is verified on the real baseline device before it is reported as
done or committed. The loop runs over USB without human interaction, driven by
`scripts/device.sh`.

## Baseline device

HUAWEI MatePad 10.4 (BAH3-W59): 10" tablet, **portrait**, Android 10 (API 29),
1200×2000 px, 320 dpi, no Google Play services.
Layout defaults and performance measurements target this device; phones must still work.
An emulator is an optional, slower alternative: see [EMULATOR.md](EMULATOR.md).

## One-time device setup
1. Settings → About tablet → tap **Build number** 7 times (enables Developer options).
2. Settings → System & updates → Developer options → enable **USB debugging**;
   recommended: **Stay awake** (screen stays on while charging).
3. Connect via USB, accept *Allow USB debugging?* (tick *Always allow from this computer*).
4. `scripts/device.sh check` prints `OK: BAH3-W59, Android 10`.

Troubleshooting: device listed as `unauthorized` → revoke USB debugging authorizations in
Developer options, reconnect, accept again. Install blocked → disable *Monitor apps
installed via ADB* in Developer options.

## Before each run
- Tablet connected, **unlocked and awake**.
- Nobody uses the tablet during a run — the script taps and swipes on it, and installs or
  `start` restart the app. The app's library also holds the PM's own books: never delete or
  change them (only books imported by tests).

## The loop

```
1. change code
2. ./gradlew :fb2:test                      # JVM unit tests (if :fb2 touched)
   scripts/device.sh instrumented           # same + Android tests on the device (if :fb2 or tested app code touched)
3. scripts/device.sh install                # build + install, keeps app data
4. scripts/device.sh start                  # fresh launch, clears logs
5. drive the scenario                       # push / pick / tap / swipe / back
6. scripts/device.sh shot <name>            # screenshot -> build/device-shots/
7. inspect screenshots; scripts/device.sh crashes; scripts/device.sh log <Tag>
8. fix and repeat from 3 until the scenario passes
9. scripts/device.sh cleanup                # remove test files from the device
10. commit
```

`scripts/device.sh smoke` = check + install + start + screenshot + crash check.
`PICK_SETTLE=0.3 scripts/device.sh pick ...` returns right after picking, to catch transient UI
such as the import progress bar.

Example scenario (library import):
```
scripts/device.sh start
scripts/device.sh import testdata/device/br_test_cp1251.fb2 testdata/device/br_broken.fb2
scripts/device.sh shot library
scripts/device.sh start && scripts/device.sh shot after-restart   # persistence
scripts/device.sh crashes
```
Prefer `import` (fast, deterministic). Use `push` + `pick` only to test the real picker flow,
then `cleanup`.

### Debug import shortcut
Debug builds contain `DebugImportActivity` (`app/src/debug`, absent from release builds), an
invisible activity. `scripts/device.sh import` pushes the file into the app's own external
directory `/sdcard/Android/data/com.bookreader.app/files/debug-import/` and starts the activity;
it imports the file through the normal import code, deletes the pushed file, logs
`DebugImport: RESULT ...` and closes. Nothing is written to shared storage. (A broadcast
receiver was used first, but the baseline device's app-launch management may block broadcasts
to the app — "targets O+, restricted" in logcat.)

## Commands

| Command | What it does |
|---|---|
| `check` | Exactly one device connected and awake |
| `install` | `./gradlew :app:installDebug` (update in place, data kept) |
| `start` | Close a leftover picker, force-stop, clear logcat, launch the app |
| `shot <name>` | Screenshot to `build/device-shots/<name>.png` |
| `push <file>...` | Copy test files to `/sdcard/Download/` (names must start with `br_`) |
| `pick <query>` | Tap "+", search the system file picker for `<query>`, pick the first result |
| `open <id>` | Open a book in the reader by library id (as printed by `import`) |
| `import <file>...` | Debug-only import without the picker; prints `RESULT imported id=N` / `duplicate id=N` / `invalid` |
| `tap <x> <y>`, `longpress <x> <y>`, `swipe <x1> <y1> <x2> <y2>`, `back` | Raw input (guarded, see below) |
| `crashes` | Print crash buffer; exit code 1 if the app crashed since `start` |
| `log [tag]` | App log, optionally one tag, e.g. `log Library` |
| `fg` | Print the foreground package |
| `cleanup` | Delete `br_*` files from `/sdcard/Download/` |
| `instrumented [class]` | Install app + test APKs and run instrumented tests with `am instrument` (all, or one class / `class#method`); app data is kept |

## Instrumented tests
`app/src/androidTest` plus the whole `:fb2` JVM test suite, which is compiled into the
Android test APK so the parser is also verified against Android's built-in `XmlPullParser`
(the JVM tests use kxml2). Test method names must be plain identifiers (no backtick names
with spaces — DEX before API 30 rejects them).

Use `scripts/device.sh instrumented`, not `./gradlew connectedAndroidTest`: Gradle uninstalls
the app after the run, wiping the library.

| Class (`com.bookreader.app...`) | Purpose |
|---|---|
| `data.BookDaoTest` | Room queries |
| `reader.layout.PaginatorTest` | Pagination invariants: every line exactly once, page fit, forced breaks, titles kept with text, no orphans/widows, images once, determinism, anchors |
| `reader.layout.PaginatorPerfTest` | Timing (logged, not asserted): `adb logcat -d -s PaginatorPerf` |
| `reader.layout.RenderDumpTest` | Renders sample pages to PNG for visual review (below) |

Visual review of rendering:
```
scripts/device.sh instrumented com.bookreader.app.reader.layout.RenderDumpTest
adb pull /sdcard/Android/data/com.bookreader.app/files/render-dump build/
```
Pages are 1200×2000 with the content area outlined in pink.

Several devices connected (e.g. tablet + emulator): select one with the standard adb variable,
`ANDROID_SERIAL=<serial> scripts/device.sh ...` (`install` then installs only there).

## Test data
- `testdata/device/` — files pushed to the device: `br_test_cp1251.fb2` (Cyrillic,
  windows-1251), `br_broken.fb2` (not XML), `br_constructs.fb2.zip` (zipped
  `constructs.fb2`: title "All Constructs", authors "Alexander S. Pushkin, Anon"),
  `br_cover.fb2` (real PNG cover, long title, series).
- Large books for performance checks are generated, not committed (they are big).
- `fb2/src/test/resources/` — fixtures for JVM unit tests.
- `testdata/corpus/` — real-world QA corpus (git-ignored), downloaded by
  `scripts/fetch-corpus.sh`; checked by `CorpusTest` (JVM, skipped if absent) and used for manual
  QA: `scripts/device.sh import testdata/corpus/*`. See [milestones/M1-QA.md](milestones/M1-QA.md).

## Rules and known pitfalls
- **Library order changes when a book is opened** (last opened first). Take tap positions from
  a fresh screenshot before each tap on a book row.
- **Rotation tests** change system settings; always restore the original values:
  ```
  adb shell settings get system accelerometer_rotation   # note both values first
  adb shell settings get system user_rotation
  adb shell settings put system accelerometer_rotation 0 && adb shell settings put system user_rotation 1  # landscape
  ...                                                     # 0 = portrait
  adb shell settings put system accelerometer_rotation <orig> && adb shell settings put system user_rotation <orig>
  ```
  With auto-rotate on, the screen then follows the physical position of the tablet.
- **The device is personal.** Other apps (including an unrelated `com.example.bookreader`)
  and files are never touched. Test files always start with `br_`; `push` enforces it and
  `cleanup` removes only `br_*`. Never modify other files; pick files via the picker's
  search, not by scrolling through Downloads.
- **Input is never sent blindly.** `tap`/`swipe`/`back`/`pick` abort (exit code 2) unless the
  expected app is in the foreground. (Without this guard, a failed launch once made taps
  land on the home screen.) For input into another app set `EXPECT=<package>`.
- **Type one character at a time.** A fast `adb shell input text` burst loses characters on
  this device's keyboard; `pick` handles this.
- **The picker remembers its last search**; `pick` clears the field before typing.
- **Coordinates come from screenshots**, which are 1:1 with screen pixels. `uiautomator dump`
  returns stale trees inside the system picker on this device. Calibrated points can be
  overridden with `FAB_ADD`, `PICKER_SEARCH`, `PICKER_FIRST` env vars.
- **App data survives reinstall and `instrumented`.** Until the `M1` tag, a DB schema change
  wipes the library (destructive migration).
- Inspect app-private files: `adb shell run-as com.bookreader.app ls -l files/books files/covers`.

## Planned improvements (M1)
- Parse/style/pagination timing logged by the reader when opening a book (T6).
- Instrumented test for reading-position restore (T7).
