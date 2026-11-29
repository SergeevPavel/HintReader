# Milestone #2 — QA report

Device: HUAWEI MatePad 10.4 (Android 10), baseline · Phone: emulator, Medium Phone (Android 17).
Corpus: as in [M1-QA.md](M1-QA.md#test-corpus). Measurements were filled in as tasks were
verified; the full QA pass (T17) ran on 2026-11-22 in HintReader Dev (debug build) on the
tablet, plus the release checks on HintReader 0.2.1 ([RELEASE.md](../RELEASE.md)).

## Results

### Automated

| Check | Result |
|---|---|
| JVM tests (`:fb2`, `:app`), incl. `CorpusTest`: every corpus book parses and styles, no body text lost | ✅ 134/134 |
| Device tests (`scripts/device.sh instrumented`): parser on Android, DAO, pagination invariants, reading position, open from other apps, … | ✅ 87/87 (86 + F4 test) |
| Lint | ✅ no new warnings (1 old `ObsoleteSdkInt`) |

### Manual (tablet, HintReader Dev, unless noted)

| Area | Result |
|---|---|
| Import the whole corpus (`.fb2`, `.fb2.zip`), a broken file, duplicates | ✅ 16 books; `invalid` / `duplicate` reported |
| Every book (ids 1–16) opens, turns forward and back | ✅ no crashes |
| Footnotes: short note in a half sheet; long note expands when dragged up and scrolls; Back closes | ✅ |
| Bars, table of contents (jump to chapter V → p. 28), progress slider (→ p. 625 / 1076) | ✅ |
| Reading settings: size 20, Literata, Dark apply at once and survive an app restart (same place in the book); defaults restored | ✅ |
| Rotation: portrait p. 625 → landscape (same text) → portrait p. 625 | ✅ |
| Library: reading progress, "Finished"; long-press → Details / Delete; details (genre, language, size, date); delete with confirmation | ✅ after F4 |
| Open from the file manager: "Open in app" chooser lists HintReader and HintReader Dev (different icons); opening a book already in the library opens it | ✅ |
| Keep the screen on (T16): 1-min system timeout, no touches: on for 10 min, released at 10:00, back on with a touch, not held in the library | ✅ |
| HintReader Dev drops its database on a missing migration and on a downgrade (empty library, no crash) | ✅ (T15b) |
| Phone (emulator, Medium Phone, Android 17): library, War and Peace with bars, Onegin | ✅ no crashes |
| Release 0.2.1 installed over 0.2.0 (HintReader): library, progress, the PM's page and settings unchanged; "Version 0.2.1" | ✅ |

## Measurements

### First page after a cold start — War and Peace vol. 4 (T17)

Intent (`ActivityTaskManager START`) → first page on screen, process not running.

| Build | App on screen | Book loaded (parse + style) | Intent → first page |
|---|---|---|---|
| HintReader 0.2.1 (release), no saved pagination (first open after install) | 0.25 s | 0.30 + 0.08 s | 0.83 s |
| HintReader 0.2.1 (release), saved pagination (2 runs) | 0.22–0.23 s | 0.30 + 0.08 s | 0.73–0.75 s |
| HintReader Dev (debug), saved pagination | 2.2 s | 0.45 + 0.12 s | 3.0 s |

Target "first page < 1 s" is met by the release build. The debug build's cold start (2.2 s to
the first frame: no R8, no compiled code) is why the PM saw slow starts (B-31).

### Opening a book (T3, B-1) — tablet, War and Peace vol. 4 (1.09 M chars, 1076 pages)

Time from the open intent (`ActivityTaskManager START`) to the first page on screen, reading
position in the middle of the book (p. 163).

| | Parse | Style | First page after load | Intent → first page | Full pagination (background) |
|---|---|---|---|---|---|
| Before T3 (M1 flow, warm) | 0.35–0.55 s | 0.37–0.40 s | — (waits for full pagination) | ~4.6 s | 3.7 s |
| After T3, cold process | 0.46 s | 0.11 s | 59 ms | 0.81 s | 3.7 s |
| After T3, warm | 0.30–0.44 s | 0.06–0.09 s | 29–32 ms | 0.55–0.74 s | 3.5 s |

Target "first page < 1 s" met. The remaining time is mostly XML parsing.

### Opening with saved paginations and the current chapter first (T3, extended)

| Book | Case | Intent → first page | Turning back possible after | Page numbers, TOC after |
|---|---|---|---|---|
| War and Peace vol. 4, p. 161 | first open after install (no saved pagination) | 0.70 s | 0.11 s more (chapter XV: 4 pages) | 3.7 s more |
| War and Peace vol. 4 | saved pagination | 0.67 s | at once | at once (cache read 34 ms) |
| Onegin (one 240 K-char segment) | no saved pagination | 0.44 s | 1.0 s more (whole book is one segment) | 1.0 s more |
| Onegin | saved pagination | 0.24 s | at once | at once (37 ms) |

Saved pagination of War and Peace vol. 4: 0.4 MB.

### Justified paragraphs set ragged (T4, B-4)

Paragraphs whose worst word gap would be stretched by more than 2.5 em are set ragged.

| Book | Tablet (1040 px) | Phone (870 px, emulator geometry) |
|---|---|---|
| War and Peace vol. 1 (3438 justified paragraphs) | 1 | 88 (2.6 %) |
| Chekhov (4440) | 2 | 184 (4.1 %) |

At 1.5 em it would have been ~15 % on the phone; ordinary prose there stretches gaps up to
~2 em on lines of 2–3 words.

### Page-turn animation (T10, B-10) — tablet, War and Peace vol. 4, 10 turns

`dumpsys gfxinfo` over 10 swipes of 700 px / 400 ms:

| Drawing | Frames | Janky | 50th / 90th / 95th / 99th percentile |
|---|---|---|---|
| Both pages redrawn every frame | 388 | 18.3 % | 11 / 18 / 20 / 24 ms |
| Each page in its own graphics layer | 397 | 3.8 % | 9 / 14 / 15 / 30 ms |

The remaining slow frames (≈ 1.5 per turn) come when a turn has finished and the new neighbour
page is drawn; the page is at rest then.

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | Once, during T3 testing, War and Peace vol. 4 opened in chapter XIV although page 161 (start of XV) had been the last page shown; repeated the same sequence (install, open, early back turn) three times without it happening again. The database shows the PM opening books at the same time (19:02–19:40), so the PM most likely turned pages in between. Watch in QA | C | Not reproduced (probably PM reading) |
| F2 | B-9 (dot at the end of the loading progress bar): the reader's determinate bar was removed in T3; the library's import bar is indeterminate (no dot) | PM | Fixed by T3 (PM confirmed) |
| F3 | Chekhov stories: every story starts with a bold "Примечания" heading before its real title. The file itself titles 98 of 102 sections "Примечания" (probably the converter took the printed "Notes" heading as the next section's title); the app shows titles as the file defines them. The TOC and footer use the real names since T4b | PM | Source file probably malformed, no action (PM) |
| F4 | A book opened but never turned (e.g. a one-page book) showed no reading progress in the library: the position was saved only on page turns. Now the shown page counts as read once the book is paginated (only the progress moves, the position is kept) | C | Fixed |
| F5 | Testing "open from another app", an `am start -a VIEW` from adb went to the PM's HintReader (its task was brought to the front) instead of the dev app: nothing imported (the shell's link cannot be read), but the PM's app left the open book for the library; the book was reopened at the same page. Rule added to DEVICE_TESTING: never send implicit intents from adb; open files through the file manager and pick HintReader Dev | C | Fixed (process) |
| F6 | The PM's colour theme was Light after the 0.2.1 update; at T15 it was "Device". No test changed the PM's app settings (all settings scenarios ran in the dev app) and the update keeps settings; probably changed by the PM. The release app's data cannot be read to confirm | C | Set by the PM (confirmed), no action |

## PM verification checklist

Passed on 2026-11-22 (PM: "Looks good to me"; milestone approved).
To check on the tablet in HintReader 0.2.1 (findings → patch release 0.2.2 or the backlog):

1. Settings: "Version 0.2.1"; theme, font and size as you left them (F6: theme is Light now).
2. Your books: same positions and progress; open with a cold start feels quick (< 1 s to the page).
3. Swipe quickly through pages; turn back; the animation as approved in T10.
4. Bars: slider and "Go to page"; table of contents.
5. A footnote in a book that has them (short and long).
6. Library: progress bars, "Finished", long-press → Details.
7. Open an `.fb2` from the file manager with HintReader.
8. Leave a book open without touching it: the screen stays on (with a system timeout set) and
   lets the tablet sleep after 10 minutes.
9. HintReader Dev (slate-blue icon) is the development app; it can be ignored.
