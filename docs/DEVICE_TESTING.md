# Device testing workflow

Every change to app code is verified on the real baseline device before it is reported
as done or committed. The loop runs without human interaction through `adb`, driven by
`scripts/device.sh`.

Baseline device: HUAWEI MatePad 10.4 (BAH3-W59), Android 10, 1200×2000 portrait,
connected via USB with USB debugging enabled (setup: see [README](../README.md)).

## Prerequisites
- Tablet connected via USB, authorized, **screen unlocked and awake**
  (recommended: Developer options → *Stay awake* while charging).
- Nobody uses the tablet during a run — the script taps and swipes on it.
- `scripts/device.sh check` prints `OK: BAH3-W59, Android 10`.

## The loop

```
1. change code
2. ./gradlew :fb2:test                      # JVM unit tests (if parser touched)
3. scripts/device.sh install                # build + install, keeps app data
4. scripts/device.sh start                  # fresh launch, clears logs
5. drive the scenario                       # push / pick / tap / swipe / back
                                            # (aborts if the expected app is not in front)
6. scripts/device.sh shot <name>            # screenshot -> build/device-shots/
7. inspect the screenshots; scripts/device.sh crashes; scripts/device.sh log <Tag>
8. fix and repeat from 3 until the scenario passes
9. scripts/device.sh cleanup                # remove test files from the device
10. commit
```

`scripts/device.sh smoke` does check + install + start + screenshot + crash check in one go.

## Commands

| Command | What it does |
|---|---|
| `check` | Exactly one device connected and awake |
| `install` | `./gradlew :app:installDebug` (update in place, data kept) |
| `start` | Force-stop, clear logcat, launch `MainActivity` |
| `shot <name>` | Screenshot to `build/device-shots/<name>.png` |
| `push <file>...` | Copy test files to `/sdcard/Download/` (names must start with `br_`) |
| `pick <query>` | Tap "+", search the system file picker for `<query>`, pick the first result |
| `tap <x> <y>`, `swipe <x1> <y1> <x2> <y2>`, `back` | Raw input |
| `crashes` | Print crash buffer; exit code 1 if the app crashed since `start` |
| `log [tag]` | App log (optionally one tag), e.g. `log Library` |
| `fg` | Print the foreground package |
| `cleanup` | Delete `br_*` files from `/sdcard/Download/` |

## Test data
- `testdata/device/` — files pushed to the device for scenarios
  (`br_test_cp1251.fb2`: Cyrillic windows-1251 book; `br_broken.fb2`: not XML).
- `fb2/src/test/resources/` — fixtures for JVM unit tests.

## Rules and gotchas
- **Input is never sent blindly.** `tap`/`swipe`/`back`/`pick` first check which app is in
  the foreground and abort (exit code 2) if it is not the expected one (our app, or the
  system picker inside `pick`). Without this, a failed launch made taps land on the
  launcher. For input into another app set `EXPECT=<package>`.
- **Typing goes one character at a time.** A fast `adb shell input text` burst loses
  characters on this device's keyboard (`br_test` became `b_test`).
- **The picker remembers its last search** between openings; `pick` clears the field
  before typing. `start` closes a picker left open by a previous run.
- **Never touch personal files on the device.** Test files always start with `br_`;
  `push` enforces it and `cleanup` only removes `br_*`.
- **Pick files via the picker's search**, not by scrolling: the Downloads folder holds
  personal files and its order changes.
- **Use screenshots, not `uiautomator dump`, for coordinates.** On this device
  `uiautomator dump` returns stale trees inside the system file picker. Screenshots are
  1:1 with screen pixels (1200×2000).
- Tap coordinates for the "+" button and the picker are calibrated for the baseline
  device; override with `FAB_ADD`, `PICKER_SEARCH`, `PICKER_FIRST` env vars elsewhere.
- Reinstalling keeps app data. During M1 development a DB schema change may require
  `adb uninstall com.bookreader.app` (wipes app data).
- The system file picker is device-specific UI; a debug-only import hook (planned with T2)
  will let scenarios skip it. The real picker is still checked periodically.

## Planned
- Instrumented tests (`./gradlew connectedAndroidTest`) for pagination invariants and
  reading-position restore.
- Performance logging (parse / pagination time) read via `scripts/device.sh log`.
