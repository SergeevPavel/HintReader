# Milestone #2 — QA report

Device: HUAWEI MatePad 10.4 (Android 10), baseline · Phone: emulator, Medium Phone (Android 17).
Corpus: as in [M1-QA.md](M1-QA.md#test-corpus). Filled in as tasks are verified; the full QA
pass is T17.

## Measurements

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
