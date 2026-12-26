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
- Nobody uses the tablet during a run — the script taps and swipes on it, and `start` brings
  the app to the front.
- **Two apps:** development and all tests use **HintReader Dev** (`com.hintreader.app.dev`),
  which `scripts/device.sh` targets. The PM's **HintReader** is never installed over with a debug
  build, never uninstalled and its library never touched; only the release process installs it.
  How the two differ: [RELEASE.md](RELEASE.md#two-apps).

## The loop

```
1. change code
2. ./gradlew checkAll                       # all JVM unit tests + lint (no device)
   scripts/device.sh instrumented           # same + Android tests on the device (if :fb2, :epub or tested app code touched)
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
directory `/sdcard/Android/data/com.hintreader.app.dev/files/debug-import/` and starts the activity;
it imports the file through the normal import code, deletes the pushed file, logs
`DebugImport: RESULT ...` and closes. Nothing is written to shared storage. (An activity, not a
broadcast receiver: the tablet may block broadcasts to the app.)

### Opening files from another app
The tablet's file manager (`com.huawei.filemanager`, not `hidisk`, which is Cloud) does not
know `.fb2`: tapping one asks "Open as" → **Other** → **HintReader Dev** → **Just once** (never
"Always": it would change the PM's defaults). It opens `.zip` itself: long-press → More →
**Open in app**. **Share** offers the apps too. The chooser lists both HintReader and
HintReader Dev (slate-blue icon): always pick HintReader Dev. Its search does not find
just-pushed files; browse Downloads/Received files → Download Manager instead (a file that is
missing there too is not indexed yet: `adb shell am broadcast -a
android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/<br_file>`). A tap on
`.epub` offers the apps at once. Taps in these apps need
`EXPECT=com.huawei.filemanager` (the chooser is `com.huawei.android.internal.app`). The app
runs in the file manager's task: Back from the library returns there. Delete the books
imported this way afterwards (long-press → Delete).

## Commands

| Command | What it does |
|---|---|
| `check` | Exactly one device connected and awake |
| `install` | `./gradlew :app:installDebug`: HintReader Dev, updated in place (data kept unless the database is dropped, see below) |
| `release [apk]` | Install a release APK (the CI-built draft's; without an argument, build and sign one locally) as an update of the PM's HintReader — only as part of the [release process](RELEASE.md) |
| `start` | Close a leftover picker, force-stop, clear logcat, launch the app |
| `shot <name>` | Screenshot to `build/device-shots/<name>.png` |
| `push <file>...` | Copy test files to `/sdcard/Download/` (names must start with `br_`) |
| `pick <query>` | Tap "+", search the system file picker for `<query>`, pick the first result |
| `open <id>` | Open a book in the reader by library id (as printed by `import`) |
| `import <file>...` | Debug-only import without the picker; prints `RESULT imported id=N` / `duplicate id=N` / `invalid` |
| `tap <x> <y>`, `longpress <x> <y>`, `swipe <x1> <y1> <x2> <y2>`, `back`, `type <text>`, `clear` | Raw input (guarded, see below); `type` sends one character at a time; `clear` deletes up to 80 characters of the focused text field |
| `crashes` | Print crash buffer; exit code 1 if the app crashed since `start` |
| `log [tag]` | App log, optionally one tag, e.g. `log Library` |
| `fg` | Print the foreground package |
| `cleanup` | Delete `br_*` files from `/sdcard/Download/` |
| `instrumented [class]` | Install app + test APKs and run instrumented tests with `am instrument` (all, or one class / `class#method`); app data is kept; the test APK is uninstalled afterwards (it would show as an "app details" icon on the home screen) |

## Instrumented tests
`app/src/androidTest` plus the whole `:fb2` and `:epub` JVM test suites, which are compiled into the
Android test APK so the parsers are also verified against Android's built-in `XmlPullParser`
(the JVM tests use kxml2), and the `:dict` logic tests (`dict/src/test`; the tests that read
the dictionary file through JDBC, `dict/src/test-jdbc`, run on the JVM only:
`./gradlew :dict:test`). Test method names must be plain camelCase identifiers (no backtick
names with spaces — DEX before API 30 rejects them).

Use `scripts/device.sh instrumented`, not `./gradlew connectedAndroidTest`: Gradle uninstalls
the app after the run, wiping the library.

| Class (`com.hintreader.app...`) | Purpose |
|---|---|
| `data.BookDaoTest` | Room queries |
| `data.LookupDaoTest` | Lookup history queries; a deleted book keeps its lookups |
| `data.MigrationTest` | Release migrations on the exported schemas keep the library |
| `settings.SettingsTest` | Settings stored and read back; the AI key stored encrypted (`KeyCipher`) |
| `reader.layout.PaginatorTest` | Pagination invariants: every line exactly once, page fit, forced breaks, titles kept with text, no orphans/widows, images once, determinism, anchors |
| `reader.layout.TextLayoutFactoryTest`, `ReaderFontsTest` | Text layout and the reading fonts |
| `reader.layout.NoteHitTest` | Taps on note marks |
| `reader.layout.WordHitTest` | The word under a press; highlight boxes match the drawn ink on justified and hyphenated lines (tablet and phone width) |
| `reader.layout.PaginatorPerfTest` | Timing (logged, not asserted): `adb logcat -d -s PaginatorPerf` |
| `reader.layout.RenderDumpTest` | Renders sample pages to PNG for visual review (below) |
| `ui.library.LibraryContentTest` | The library: current book on top, only whole rows on the first tab, opaque header, all books and their order, authors, search results, long-press menu, empty library |
| `ui.catalog.CatalogUiTest` | "Find books" with a made-up catalog, offline: the next part only at the end of a list, errors, the page of a book from download to reading |
| `ui.reader.ReadingPositionTest` | Reopen at the saved page, other page size, TOC jump, progress on opening, text settings change |
| `ui.reader.NoteSheetTest` | The footnote sheet |
| `ui.reader.TableOfContentsPanelTest` | Contents with levels: the part being read is open, arrows open and close parts |
| `ui.reader.ChapterSliderTest` | The progress slider: tap (ignored), relative drag, release, cancelled drag, disabled, accessibility action |
| `ui.reader.BrightnessDragTest` | Brightness by dragging along the left side, next to swipes, taps and long presses |
| `ui.reader.DictionarySheetTest` | The dictionary sheet: articles, placeholder, debug details, Translate (button, answer, error) |
| `ui.library.OpenFileTest` | A file from another app is imported once and opened |
| `dictionary.BundledWordLookupTest` | The bundled dictionary installs and finds words and forms; timing: `adb logcat -d -s DictionaryPerf` |
| `:dict` logic tests (compiled in) | Word boundaries, normalisation, lookup and Mueller formatting on Android (`com.hintreader.dict.*`) |
| `:fb2` and `:epub` test suites (compiled in) | Parsers on Android's XML parser and regex engine |

Visual review of rendering:
```
scripts/device.sh instrumented com.hintreader.app.reader.layout.RenderDumpTest
adb pull /sdcard/Android/data/com.hintreader.app.dev/files/render-dump build/
```
Pages are 1200×2000 with the content area outlined in pink.

Several devices connected (e.g. tablet + emulator): select one with the standard adb variable,
`ANDROID_SERIAL=<serial> scripts/device.sh ...` (`install` then installs only there).

## Test data
- `testdata/device/` — files pushed to the device: `br_long_note.fb2` (a short and a long
  footnote), `br_test_cp1251.fb2` (Cyrillic,
  windows-1251), `br_broken.fb2` (not XML), `br_constructs.fb2.zip` (zipped
  `constructs.fb2`: title "All Constructs", authors "Alexander S. Pushkin, Anon"),
  `br_cover.fb2` (real PNG cover, long title, series), `br_pronunciation.fb2` (one word per
  line to look up: together every phonetic symbol), `br_nested.fb2` (a foreword, three
  parts of eight chapters, notes), `br_epub.epub` (two chapters, two kinds of note marks),
  `br_protected.epub` (encrypted text, refused on import).
- Large books for performance checks are generated, not committed (they are big).
- `fb2/src/test/resources/` — fixtures for JVM unit tests.
- `testdata/corpus/` — real-world QA corpus (git-ignored), downloaded by
  `scripts/fetch-corpus.sh`: Russian classics (`br_ru_*`, az.lib.ru), English classics
  (`br_en_*`, Project Gutenberg HTML converted by `scripts/gutenberg2fb2.py`), pandoc
  fixtures, and EPUB books (`br_en_*.epub` from Project Gutenberg, `br_sample_*.epub` from the
  samples of the EPUB standard); checked by `CorpusTest` and `EpubCorpusTest` (JVM, skipped if absent; the English books also by the
  dictionary's `EnglishCorpusTest`, which prints coverage, samples of each normalisation rule
  and the most frequent misses) and used for manual
  QA: `scripts/device.sh import testdata/corpus/*`. See [milestones/M1-QA.md](milestones/M1-QA.md).

### AI assistant without a real key
`scripts/fake-ai-server.py` is a fake OpenAI-compatible server (keys and answers in its
header). `python3 scripts/fake-ai-server.py &`, then `adb reverse tcp:8077 tcp:8077`; in
Settings → AI assistant of HintReader Dev enter base URL `http://127.0.0.1:8077/v1`, key
`good-key-123` (answers), `limit-key-123` (limit reached) or any other (wrong key). A real
service without a key gives "key not accepted" too. Check that the key never reaches logcat:
`adb logcat -d | grep -c <key>` must print 0. Logcat may drop the app's lines on this tablet
("chatty … expire"): a missing log line is not a missing call.

## Working with the app's library on the tablet

The dev app's library holds only test books, imported by Claude (and re-imported whenever the
database is dropped); ids are those printed by `import`. After a fresh start:
```
scripts/device.sh import testdata/device/br_cover.fb2 testdata/device/br_long_note.fb2 \
  testdata/device/br_test_cp1251.fb2 testdata/device/br_constructs.fb2.zip \
  testdata/corpus/br_ru_chekhov_stories.fb2.zip testdata/corpus/br_ru_onegin.fb2.zip \
  testdata/corpus/br_ru_war_and_peace_1.fb2.zip testdata/corpus/br_ru_war_and_peace_4.fb2.zip
```
gives ids 1–8 in that order (cover test, long-note test, Война и мир test, All Constructs,
Chekhov, Onegin, War and Peace vol. 1, vol. 4).

The PM's HintReader is not debuggable: its database and files cannot be read, and tests never
touch its library.

- Open a book directly: `scripts/device.sh open <id>` (no list taps; the list order changes).
- Read the database: there is no `sqlite3` on the device — copy and query locally:
  ```
  for f in library.db library.db-wal; do adb exec-out run-as com.hintreader.app.dev cat databases/$f > /tmp/x/$f; done
  sqlite3 /tmp/x/library.db "SELECT id, title, positionOffset, readingProgress, datetime(lastOpenedAt/1000,'unixepoch','localtime') FROM books"
  ```
  `lastOpenedAt` tells whether the PM has been trying something in the dev app — check it
  before assuming who changed what.
- Checking something in a PM's book: HintReader's files cannot be read. Ask the PM to open the
  file with HintReader Dev too ("Open with"), then check it there read-only with a **temporary**
  instrumented test that parses the stored copy (`filesDir/books/<sha256>.<ext>`) and logs the
  result; never commit it and never copy the book off the device.

## Rules and known pitfalls
- **The PM also uses the tablet.** When starting work Claude may take it over whatever is on
  the screen (another app, a book open) and start HintReader Dev. Before each
  series of taps take a fresh screenshot and check it shows what the script expects. When the
  PM was reading in HintReader, bring it back to the front at the end
  (`adb shell am start -n com.hintreader.app/.MainActivity`: no restart, same page). Settings
  in HintReader Dev are the test setup's; if the PM has changed them there, restore their
  values after a scenario that changes them.
- **"Find books" asks the real site.** Try it by hand, a few requests at a time; no loops over
  books or pages (the site blocks robots). `device.sh type` drops spaces: search for one word.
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
- **Never send implicit intents from adb** (`am start -a VIEW …`): Android may deliver them to
  the PM's HintReader. Open files through the file manager and pick
  HintReader Dev in the chooser; start the dev app only with explicit components (the script).
- **Input is never sent blindly.** `tap`/`swipe`/`back`/`pick` abort (exit code 2) unless the
  expected app is in the foreground, so a failed launch cannot send taps to the home screen or
  another app. For input into another app set `EXPECT=<package>`.
- **Taps and swipes that do nothing in the reader** may mean that something presses the screen (a
  cover, a hand): the reader then sees a second finger. `adb shell getevent -lt` prints a steady
  stream of `ABS_MT_POSITION` lines in that case.
- **Type one character at a time.** A fast `adb shell input text` burst loses characters on
  this device's keyboard; `pick` handles this.
- **The picker remembers its last search**; `pick` clears the field before typing.
- **Coordinates come from screenshots**, which are 1:1 with screen pixels (1200×2000).
  `uiautomator dump` returns stale trees inside the system picker on this device. Calibrated
  points can be overridden with `ADD_BOOK`, `PICKER_SEARCH`, `PICKER_FIRST` env vars. When
  reading a downscaled copy (`sips -Z N`), multiply by 2000/N (portrait).
- **Reader (portrait):** tap `600 1000` toggles the bars; ☰ (table of contents) is at
  `200 104`, ⚙ at `1096 104`, the slider at y = 1948 from x = 80 to 1120; next page: `swipe 900 1000 300 1000`.
- **Brightness is not in screenshots:** read the window's value with `adb shell dumpsys power | grep
  mScreenBrightnessOverrideFromWindowManager` (-1: the device's brightness).
- **Dark mode cannot be switched from adb** on this tablet (`cmd uimode night yes` is ignored).
- A "HintReader needs to be closed while it is updating" toast after installs is Huawei's and
  harmless.
- **macOS shell:** no `timeout` command; in zsh quote logcat filters (`-s 'Reader:*'`).
- **Dev app data survives reinstall and `instrumented`**, except its database: HintReader Dev
  drops it when a migration is missing or after installing an older build (empty library;
  re-import the test books). HintReader always migrates: see [RELEASE.md](RELEASE.md).
- Inspect app-private files: `adb shell run-as com.hintreader.app.dev ls -l files/books files/covers files/pagination`.
- **Saved paginations** make a reopened book complete at once; to test the first-open path
  (partial pages, current chapter, background pagination) clear them:
  `adb shell run-as com.hintreader.app.dev rm -r files/pagination` (every install clears them too).

Timings when opening a book are logged by the reader: `adb logcat -d -s Reader:I`.
