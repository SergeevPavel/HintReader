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
- Tablet connected, **unlocked and awake** (`scripts/device.sh check` fails if the screen is
  off). The PM's tablet sleeps and locks when idle: UI steps (`start`, taps) then hang or abort —
  never send input to the lock screen. Instrumented tests still run on a locked tablet.
- Nobody uses the tablet during a run — the script taps and swipes on it, and installs or
  `start` restart the app. The app's library also holds the PM's own books: never delete or
  change them (only books imported by tests).
- The PM reads on the **release build** (since M2 T15). Debug builds install over it as updates
  (same id and key, data kept) — needed for `run-as`, the debug import and instrumented tests.
  **At the end of every task, put the release back:** `scripts/device.sh release`.
- Release signing lives outside the repo in `~/.hintreader/` (`release.keystore`, a copy of
  the key the app was first installed with, and `release.properties`). Without it release
  builds are unsigned; with a different key the tablet would need a reinstall (library lost).
  Back that folder up.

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
directory `/sdcard/Android/data/com.hintreader.app/files/debug-import/` and starts the activity;
it imports the file through the normal import code, deletes the pushed file, logs
`DebugImport: RESULT ...` and closes. Nothing is written to shared storage. (A broadcast
receiver was used first, but the baseline device's app-launch management may block broadcasts
to the app — "targets O+, restricted" in logcat.)

### Opening files from another app (M2 T12)
The tablet's file manager (`com.huawei.filemanager`, not `hidisk`, which is Cloud) does not
know `.fb2`: tapping one asks "Open as" → **Other** → HintReader → **Just once** (never
"Always": it would change the PM's defaults). It opens `.zip` itself: long-press → More →
**Open in app**. **Share** offers HintReader too. Taps in these apps need
`EXPECT=com.huawei.filemanager` (the chooser is `com.huawei.android.internal.app`). The app
runs in the file manager's task: Back from the library returns there. Delete the books
imported this way afterwards (long-press → Delete).

## Commands

| Command | What it does |
|---|---|
| `check` | Exactly one device connected and awake |
| `install` | `./gradlew :app:installDebug` (update in place, data kept) |
| `release` | Build the signed release APK (R8, not debuggable) and install it as an update (data kept) |
| `start` | Close a leftover picker, force-stop, clear logcat, launch the app |
| `shot <name>` | Screenshot to `build/device-shots/<name>.png` |
| `push <file>...` | Copy test files to `/sdcard/Download/` (names must start with `br_`) |
| `pick <query>` | Tap "+", search the system file picker for `<query>`, pick the first result |
| `open <id>` | Open a book in the reader by library id (as printed by `import`) |
| `import <file>...` | Debug-only import without the picker; prints `RESULT imported id=N` / `duplicate id=N` / `invalid` |
| `tap <x> <y>`, `longpress <x> <y>`, `swipe <x1> <y1> <x2> <y2>`, `back`, `type <text>` | Raw input (guarded, see below); `type` sends one character at a time |
| `crashes` | Print crash buffer; exit code 1 if the app crashed since `start` |
| `log [tag]` | App log, optionally one tag, e.g. `log Library` |
| `fg` | Print the foreground package |
| `cleanup` | Delete `br_*` files from `/sdcard/Download/` |
| `instrumented [class]` | Install app + test APKs and run instrumented tests with `am instrument` (all, or one class / `class#method`); app data is kept; the test APK is uninstalled afterwards (it would show as an "app details" icon on the home screen) |

## Instrumented tests
`app/src/androidTest` plus the whole `:fb2` JVM test suite, which is compiled into the
Android test APK so the parser is also verified against Android's built-in `XmlPullParser`
(the JVM tests use kxml2). Test method names must be plain identifiers (no backtick names
with spaces — DEX before API 30 rejects them).

Use `scripts/device.sh instrumented`, not `./gradlew connectedAndroidTest`: Gradle uninstalls
the app after the run, wiping the library.

| Class (`com.hintreader.app...`) | Purpose |
|---|---|
| `data.BookDaoTest` | Room queries |
| `reader.layout.PaginatorTest` | Pagination invariants: every line exactly once, page fit, forced breaks, titles kept with text, no orphans/widows, images once, determinism, anchors |
| `reader.layout.PaginatorPerfTest` | Timing (logged, not asserted): `adb logcat -d -s PaginatorPerf` |
| `reader.layout.RenderDumpTest` | Renders sample pages to PNG for visual review (below) |
| `ui.reader.ReadingPositionTest` | Reopen at the saved page, other page size, TOC jump saves the position |
| `:fb2` test suite (compiled in) | Parser on Android's XML parser and regex engine |

Visual review of rendering:
```
scripts/device.sh instrumented com.hintreader.app.reader.layout.RenderDumpTest
adb pull /sdcard/Android/data/com.hintreader.app/files/render-dump build/
```
Pages are 1200×2000 with the content area outlined in pink.

Several devices connected (e.g. tablet + emulator): select one with the standard adb variable,
`ANDROID_SERIAL=<serial> scripts/device.sh ...` (`install` then installs only there).

## Test data
- `testdata/device/` — files pushed to the device: `br_long_note.fb2` (a short and a long
  footnote, B-7), `br_test_cp1251.fb2` (Cyrillic,
  windows-1251), `br_broken.fb2` (not XML), `br_constructs.fb2.zip` (zipped
  `constructs.fb2`: title "All Constructs", authors "Alexander S. Pushkin, Anon"),
  `br_cover.fb2` (real PNG cover, long title, series).
- Large books for performance checks are generated, not committed (they are big).
- `fb2/src/test/resources/` — fixtures for JVM unit tests.
- `testdata/corpus/` — real-world QA corpus (git-ignored), downloaded by
  `scripts/fetch-corpus.sh`; checked by `CorpusTest` (JVM, skipped if absent) and used for manual
  QA: `scripts/device.sh import testdata/corpus/*`. See [milestones/M1-QA.md](milestones/M1-QA.md).

## Working with the app's library on the tablet

The library mixes the PM's own books with test books; ids are stable.

| Ids | Books | Use in tests |
|---|---|---|
| 3 | PM's own book (HPMOR) | **Never open, turn pages or delete** |
| 1, 2, 8 | Test books (cover test, Война и мир test, long-note test `br_long_note.fb2`) | Free to use |
| 4–7 | Corpus, imported by Claude in M2 (War and Peace vol. 1, vol. 4, Chekhov, Onegin) | Free to use unless the PM starts reading them — check `lastOpenedAt` |

The table describes the library of `com.hintreader.app` (recreated after the rename on
2026-11-21). Check the database before relying on it: the PM may have added books.

- Open a book directly: `scripts/device.sh open <id>` (no list taps; the list order changes).
- Read the database: there is no `sqlite3` on the device — copy and query locally:
  ```
  for f in library.db library.db-wal; do adb exec-out run-as com.hintreader.app cat databases/$f > /tmp/x/$f; done
  sqlite3 /tmp/x/library.db "SELECT id, title, positionOffset, readingProgress, datetime(lastOpenedAt/1000,'unixepoch','localtime') FROM books"
  ```
  `lastOpenedAt` tells whether the PM has been reading — check it before assuming who changed
  what.
- Checking something in a PM's book: do it read-only with a **temporary** instrumented test that
  parses the app's stored copy (`filesDir/books/<sha256>.fb2`) and logs the result; never commit
  it and never copy the book off the device.

## Rules and known pitfalls
- **The PM also uses the tablet.** When starting work Claude may take it over whatever is on
  the screen (another app, a book open) and start HintReader (PM, 2026-11-21). Before each
  series of taps take a fresh screenshot and check it shows what the script expects. App
  settings (theme, font, …) are the PM's: read them before a scenario that changes them and
  restore exactly that value (in M2 T5b a guessed "original" value was wrong).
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
- **Coordinates come from screenshots**, which are 1:1 with screen pixels (1200×2000).
  `uiautomator dump` returns stale trees inside the system picker on this device. Calibrated
  points can be overridden with `FAB_ADD`, `PICKER_SEARCH`, `PICKER_FIRST` env vars. When
  reading a downscaled copy (`sips -Z N`), multiply by 2000/N (portrait) — a wrong factor once
  missed the ☰ button.
- **Reader (portrait):** tap `600 1000` toggles the top bar; ☰ (table of contents) is at
  `149 114`; next page: `swipe 900 1000 300 1000`.
- **Dark mode cannot be switched from adb** on this tablet (`cmd uimode night yes` is ignored).
- A "HintReader needs to be closed while it is updating" toast after installs is Huawei's and
  harmless.
- **macOS shell:** no `timeout` command; in zsh quote logcat filters (`-s 'Reader:*'`).
- **App data survives reinstall and `instrumented`.** Schema changes need a Room migration
  (no destructive fallback since `M1`).
- Inspect app-private files: `adb shell run-as com.hintreader.app ls -l files/books files/covers files/pagination`.
- **Saved paginations** make a reopened book complete at once; to test the first-open path
  (partial pages, current chapter, background pagination) clear them:
  `adb shell run-as com.hintreader.app rm -r files/pagination` (every install clears them too).

Timings when opening a book are logged by the reader: `adb logcat -d -s Reader:I`.
