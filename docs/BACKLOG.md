# Backlog

Open work not yet assigned to a milestone. Read the index, then only the item you need: each
item is a `## B-<n> · <title>` section with the same fields.

Statuses: `proposed` (suggested, not yet agreed by the PM) · `open` (agreed) · `planned`
(assigned to a milestone) · `in progress` · `done` · `won't do`. IDs are never reused.
Priority is set by the PM when a milestone is planned.

## Index

| ID | Title | Type | Status | Priority |
|---|---|---|---|---|
| B-1 | Open large books faster | improvement | done | — |
| B-2 | Stable reading positions across app updates | bug | done | — |
| B-3 | Correct chapter name in the footer for bold-paragraph titles | bug | done | — |
| B-4 | Phone-width layout polish | improvement | done | — |
| B-5 | Nested levels in the table of contents | feature | open | — |
| B-6 | "Back to page N" after a table-of-contents jump | feature | open | — |
| B-7 | Footnote popups | feature | done | — |
| B-8 | Upgrade the toolchain | tech debt | done | — |
| B-9 | No dot at the end of the loading progress bar | bug | done | — |
| B-10 | Page-turn animation on swipe | feature | done | — |
| B-11 | Softer reading contrast, especially in the dark theme | improvement | done | — |
| B-12 | Settings screen, starting with the colour theme | feature | done | — |
| B-13 | Distinguishable app icon | feature | done | — |
| B-14 | Adjustable font size and font family | feature | done | — |
| B-15 | Go to any place in the book | feature | done | — |
| B-16 | Bookmarks | feature | open | — |
| B-17 | Reading progress in the library | feature | done | — |
| B-18 | Open FB2 files from other apps | feature | done | — |
| B-19 | Book details | feature | done | — |
| B-20 | Installable release build | tech debt | done | — |
| B-21 | Keep the screen on while reading | improvement | done | — |
| B-22 | Turn pages by tapping the page edges | feature | open | — |
| B-23 | Search and sort in the library | feature | open | — |
| B-24 | Reopen books without parsing the file again | improvement | open | — |
| B-25 | Show preparation progress instead of "…" in the footer | improvement | open | — |
| B-26 | Choose among several reading colour schemes for each theme | feature | open | — |
| B-27 | Read with fonts installed on the device | feature | open | — |
| B-28 | Same line spacing for every font | improvement | done | — |
| B-29 | Chapter hierarchy from titles in flat books | improvement | open | — |
| B-30 | Show the page live while dragging the progress slider | improvement | open | — |
| B-31 | Start the app faster | improvement | open | — |
| B-32 | Separate development app | tech debt | done | — |
| B-33 | Adjust screen brightness from the reader | feature | open | — |

---

## B-1 · Open large books faster

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M2
- **Origin:** M1 QA finding F2, 2026-11-21

**Problem.** The reader opens a book only after the whole book is paginated: 2–4 s for real
books on the baseline tablet, 7 s for a 17 MB book.

**Proposal.** Show the first page (or the saved position) immediately; paginate the rest in
the background; show the total page count when ready. Revisits the M1 decision of full
pagination before opening.

**Done when.** The first page appears in < 1 s for War and Peace vol. 4 on the tablet; page
numbers and the table of contents work once pagination finishes.

## B-2 · Stable reading positions across app updates

- **Status:** done · **Type:** bug · **Priority:** — · **Milestone:** M2
- **Origin:** M1 QA finding F11, 2026-11-21

**Problem.** Saved positions are block indices of the styled book. App updates that change how
a book is split into blocks move them (seen: Chekhov after F10, War and Peace vol. 4 after the
T9 title fix).

**Proposal.** Store a position that survives styling changes, e.g. an offset in the book's
text plus a short text fingerprint to re-anchor; migrate existing positions.

**Done when.** A test changes the block structure of a book (e.g. joins paragraphs) and the
saved position still opens at the same text.

## B-3 · Correct chapter name in the footer for bold-paragraph titles

- **Status:** done · **Type:** bug · **Priority:** — · **Milestone:** M2
- **Origin:** M1 QA finding F12 (PM: a real issue), 2026-11-21

**Problem.** In books whose chapter titles are bold paragraphs instead of `<title>` (e.g.
az.lib.ru's Chekhov), the footer shows the last real title — the previous story's
"Примечания" — instead of the current story.

**Proposal.** Detect title-like paragraphs (short, bold, followed by empty lines) as section
titles; or make the footer prefer top-level TOC entries.

**Done when.** In the Chekhov corpus book the footer shows the current story's title; other
corpus books are unchanged (`CorpusTest`).

## B-4 · Phone-width layout polish

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M2
- **Origin:** M1 QA finding F6, 2026-11-21

**Problem.** On a phone, short justified lines (front matter) stretch widely and long verses
wrap without a hanging indent. Not visible on the baseline tablet.

**Proposal.** Do not justify lines that are much shorter than the page; hanging indent for
wrapped verse lines.

**Done when.** Phone emulator screenshots of War and Peace front matter and Onegin show no
stretched short lines and indented verse continuations.

## B-5 · Nested levels in the table of contents

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** M1 T9 PM decision (top level only in M1), 2026-11-21

**Problem.** The table of contents shows top-level chapters only; parts → chapters structures
lose the chapter level.

**Proposal.** Show nested levels indented (possibly collapsible).

**Note (M2 planning, 2026-11-21).** None of the books on the PM's tablet is nested (War and
Peace, Chekhov, HPMOR: every entry on one level), so this changes nothing visible for them;
moved out of M2. See also B-29.

**Done when.** A book with parts and chapters shows both levels with page numbers; jumps work
at every level.

## B-6 · "Back to page N" after a table-of-contents jump

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** M1 T9 PM decision (no way back in M1), 2026-11-21

**Problem.** After jumping to a chapter there is no way to return to where the reader was.

**Proposal.** After a jump, offer "Back to page N" (e.g. a snackbar or a top-bar action) until
the reader turns a page or dismisses it. Applies to every jump (TOC, slider / go to page,
later bookmarks). Left out of M2 (PM, 2026-11-21).

**Done when.** Jump → "Back to page N" → returns to the previous page and saves that position.

## B-7 · Footnote popups

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M2
- **Origin:** Claude, after M1 F9, 2026-11-21 (agreed by the PM, 2026-11-21)

**Problem.** Footnote marks are shown, but the notes can only be read at the end of the book.

**Proposal.** Tapping a note mark shows the note in a bottom sheet (note ids exist since F9:
`#note-N`, real FB2 `<a type="note">` links). A long note opens at half height and can be
swiped up to take more of the screen and scrolled (PM, 2026-11-21).

**Done when.** Tapping a mark in War and Peace shows its note; the page does not change.

## B-8 · Upgrade the toolchain

- **Status:** done · **Type:** tech debt · **Priority:** — · **Milestone:** M2
- **Origin:** M1 T0 scaffolding (versions taken from the local cache), 2026-11-20

**Problem.** Gradle 8.13, AGP 8.11.1, Kotlin 2.0.21 and Compose BOM 2024.09.00 were chosen
because they were cached locally; they are about a year old.

**Proposal.** Upgrade to current stable versions in one step; fix deprecations.

**Done when.** Build, JVM and device tests green on the new versions.

## B-9 · No dot at the end of the loading progress bar

- **Status:** done · **Type:** bug · **Priority:** — · **Milestone:** M2
- **Origin:** PM report, 2026-11-21

**Problem.** The progress bar shown while a book is being prepared ("Preparing pages…") draws a
dot at the right end of the bar. It looks like a rendering glitch. Likely cause: Material 3's
determinate `LinearProgressIndicator` (`ReaderScreen.kt`) draws a "stop indicator" at the end
of the track by default.

**Proposal.** Turn off the stop indicator (`drawStopIndicator = {}`) or draw a plain bar;
check the indeterminate bar in the library during import too.

**Done when.** Opening a large book on the tablet shows a plain progress bar with no dot at
the end; the library's import progress bar has no dot either.

## B-10 · Page-turn animation on swipe

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, 2026-11-21

**Problem.** A swipe switches pages instantly; the page does not follow the finger. M1
deliberately had no animation (M1 decision, 2026-11-20).

**Proposal.** The page follows the finger during the swipe, and the next or previous page slides
in. Releasing the finger past a threshold (or with a fling) completes the turn; otherwise the
page springs back. Pages come from the existing `PageRenderer` cache, with neighbours
pre-rendered so the animation stays smooth. Animation style (slide like FBReader's default,
or page curl) is the PM's choice when the item is planned. Revisits the M1 "no animation"
decision.

**Done when.** On the tablet, a swipe turns the page with a smooth slide (no dropped frames
on War and Peace); a short or cancelled swipe returns the page to place; the page number
and saved position change only for completed turns.

## B-11 · Softer reading contrast, especially in the dark theme

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, 2026-11-21

**Problem.** The reader's themes are too contrasty. The light theme is almost fine; the dark
theme is far too harsh: light-grey text on a near-black background glares and tires the eyes
in long reading sessions. Current colours (`ReaderScreen.kt`, `readerColors`): dark
`#CDCDCD` on `#121212` (≈ 11.8:1), light `#262626` on `#FAF7F0` (≈ 14:1).

**Proposal.** Dark theme: lift the background to a dark grey (around `#1E1E1E`–`#232323`)
and dim the text to a soft grey, possibly slightly warm (around `#A8A8A8`–`#B4B4B4`), aiming
at ≈ 7–8:1 (still above WCAG AAA 7:1). Light theme: a small step only, e.g. text around
`#333333`. Pick the final values from two or three candidates shown to the PM on the tablet.
Colours stay in one place (`readerColors`) so a future theme setting can reuse them; the
library and other screens follow the same palette if they look equally harsh.

**Done when.** The PM reads a few pages in both themes on the tablet and approves the colours;
the chosen values and their contrast ratios are recorded in `docs/ARCHITECTURE.md`.

## B-12 · Settings screen, starting with the colour theme

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, 2026-11-21

**Problem.** The app has no settings. The colour theme always follows the device's dark mode
(`isSystemInDarkTheme()` in `Theme.kt` and `ReaderScreen.kt`), so a reader who wants a dark
page on a light-mode tablet, or the other way round, cannot have it.

**Proposal.** Add a Settings screen, opened from the library (and later from the reader
menu). Its first setting is **Colour theme**: Light · Dark · Same as device (default, today's
behaviour). The choice is stored locally (Jetpack DataStore; no Play services), applies
immediately and to every screen, library and reader alike, and survives restarts. The screen
is built so that later settings (font size, margins, translation language) slot in as more
rows. Theme colours come from the single palette that [B-11](#b-11--softer-reading-contrast-especially-in-the-dark-theme)
tunes. Entry point, layout and wording go into the design proposal when the item is planned.

**Done when.** On the tablet, with the device in light mode, choosing Dark turns the library
and an open book dark at once; the choice survives an app restart; Same as device follows a
change of the device's dark mode without restarting the app.

## B-13 · Distinguishable app icon

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, M2 planning, 2026-11-21

**Problem.** The app has no launcher icon of its own: it shows Android's default icon, which is
easy to confuse with other apps and debug builds.

**Proposal.** An adaptive icon (foreground + background layers, monochrome layer for themed
icons) that says "book + hint", e.g. an open book with a small speech-bubble or a highlighted
word. It must look professionally designed, not "AI-like" (PM, 2026-11-21): a restrained
geometric mark, few shapes, limited palette. Several directions shown to the PM on a launcher
grid first; the chosen one drawn as vector drawables.

**Done when.** The tablet's launcher and recents show the new icon; it is recognisable at
small size next to other reader apps.

## B-14 · Adjustable font size and font family

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, M2 planning, 2026-11-21

**Problem.** Text is fixed at 18 sp. Readers need larger or smaller text depending on the
device, the book and their eyes.

**Proposal.** Font size and font family settings on the Settings screen
([B-12](#b-12--settings-screen-starting-with-the-colour-theme)). Size steps 14 · 16 · 18 · 20 · 22 · 24 · 28 sp
(PM, 2026-11-21). Font family: system serif / sans or bundled open-licence book fonts with
good Cyrillic. Changing either re-paginates and keeps the reading position (anchors survive
re-pagination). How the effect is shown on the page while choosing is an experiment
(preview, settings over the page). Line spacing and margins are not planned. Revisits the M1
"no font settings" decision.

**Done when.** On the tablet, changing the font size or family re-paginates, the page still
starts at the same text, and both survive an app restart.

## B-15 · Go to any place in the book

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, M2 planning, 2026-11-21

**Problem.** The only ways to move through a book are page-by-page swipes and the table of
contents. Jumping to the middle of a long book, or to a page number, is impossible.

**Proposal.** A progress slider in the reader's bottom bar (shown with the top bar) with the
page number under the thumb while dragging, plus "Go to page N" by tapping the page number.
The exact reader-menu layout is found by experiment on the tablet (PM, 2026-11-21).
"Back to page N" ([B-6](#b-6--back-to-page-n-after-a-table-of-contents-jump)) is a separate item.

**Done when.** On War and Peace vol. 4 the slider and "Go to page" reach any page; the saved
position follows.

## B-16 · Bookmarks

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, M2 planning, 2026-11-21

**Problem.** A reader cannot mark a place to come back to; only the last reading position is
kept.

**Proposal.** Add a bookmark for the current page from the reader menu; a bookmark list
(next to the table of contents) shows each one with its chapter, page number and the first
words of the page; tap to jump, swipe or long-press to delete. Bookmarks store stable positions,
so they need [B-2](#b-2--stable-reading-positions-across-app-updates) first.

**Done when.** Add three bookmarks, restart the app, change the font size: all three are
listed and open at their text; deleting one removes it.

## B-17 · Reading progress in the library

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, M2 planning, 2026-11-21

**Problem.** The library shows title, author and cover, but not how far each book has been
read; started and finished books look the same as new ones.

**Proposal.** Each book row shows its progress (e.g. a thin bar and "34 %", or "Finished").
Progress = position in the book's text, so it does not depend on page size and is known
without paginating the book.

**Done when.** After reading a few pages of a book and returning to the library, its row shows
the new percentage; a book read to the last page shows as finished.

## B-18 · Open FB2 files from other apps

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, M2 planning, 2026-11-21

**Problem.** Books can be added only from the library's + button. Opening an `.fb2` from a
file manager, a browser download or a messenger does not offer HintReader.

**Proposal.** Register for `ACTION_VIEW` (and `ACTION_SEND`) on FB2 MIME types and file
extensions (`.fb2`, `.fb2.zip`; file managers report them inconsistently). The file is
imported like any other (duplicates detected) and opened in the reader.

**Done when.** On the tablet, tapping an `.fb2` and an `.fb2.zip` in the file manager offers
HintReader; the book opens; doing it again opens the same library entry (no duplicate).

## B-19 · Book details

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, M2 planning, 2026-11-21

**Problem.** The library row shows little about a book; the annotation, genres and language
are parsed but never shown.

**Proposal.** A details screen opened from the library's long-press menu (Details / Delete,
PM, 2026-11-21):
large cover, title, authors, series, annotation, genres, language, file size and added date;
translator and publisher / year need small parser additions (`title-info`, `publish-info`).
Actions: Read, Delete.

**Done when.** The details of a corpus book show its annotation and metadata; Read opens it at
the saved position; Delete works as from the library.

## B-20 · Installable release build

- **Status:** done · **Type:** tech debt · **Priority:** — · **Milestone:** M2
- **Origin:** Claude, M2 planning, 2026-11-21 (agreed by the PM, 2026-11-21)

**Problem.** The PM reads on a debug build: slower (no R8, debuggable), signed with the debug
key, and the version never changes (`0.1.0`, code 1), so it is unclear which build is
installed.

**Proposal.** A signed release build (release key kept outside the repo), R8 enabled with keep
rules checked on the device, version name/code bumped per milestone (`0.2.0` for M2); a
`scripts/` command that builds and installs it. Debug tooling stays in the debug build only.

**Done when.** The release APK installs on the tablet over nothing lost (library and positions
kept), all M2 scenarios pass on it, and the version shows in the app (e.g. on the Settings
screen).

## B-21 · Keep the screen on while reading

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M2
- **Origin:** Claude, M2 planning, 2026-11-21 (agreed by the PM, 2026-11-21)

**Problem.** While reading, the tablet's screen timeout dims and turns off the screen between
page turns on slow pages.

**Proposal.** Keep the screen on while the reader is in the foreground, with a timeout after
the last interaction (e.g. 10 min) so a forgotten tablet still sleeps. Possibly a setting.

**Done when.** On the tablet, with a 1-minute system timeout, the screen stays on for 5 minutes
of reading without touches and turns off after the reader's timeout.

## B-22 · Turn pages by tapping the page edges

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** Claude, M2 planning, 2026-11-21 (agreed by the PM, 2026-11-21)

**Problem.** Pages turn only by swipe; many readers expect taps on the left / right side of
the page (and sometimes volume keys) to turn pages.

**Proposal.** Tap zones (left third = back, right third = forward, middle = menu) and,
optionally, volume keys. Must be designed together with tap-to-translate (M3): taps on words
will be needed for translation.

**Done when.** On the tablet, taps on the edges turn pages and do not conflict with word taps.

## B-23 · Search and sort in the library

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** Claude, M2 planning, 2026-11-21 (agreed by the PM, 2026-11-21)

**Problem.** With many books the library is a single list ordered by last opened; there is no
way to find a book by title or author.

**Proposal.** A search field (title, author, series) and sort options (recent, title,
author, series).

**Done when.** With 50+ books, searching a part of a title or author finds them; sorting
changes the order and is remembered.

## B-24 · Reopen books without parsing the file again

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** Claude, during M2 T3 (agreed by the PM), 2026-11-21

**Problem.** With saved paginations (M2 T3) most of the remaining opening time is reading the
FB2 file: War and Peace vol. 4 takes ~0.67 s from tap to page, of which ~0.45 s is XML
parsing and ~0.1 s styling.

**Proposal.** Save the styled book (`StyledBook`: blocks, spans, TOC, anchors; images by
reference into the file) in a compact binary form next to the saved paginations, keyed like
them (app install + book hash), so any app update rebuilds it. Load it instead of parsing.

**Done when.** War and Peace vol. 4 with saved data opens in < 0.3 s on the tablet; a test
shows the loaded book equals a freshly styled one for every corpus book.

## B-25 · Show preparation progress instead of "…" in the footer

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** PM request (after M2 T3), 2026-11-21

**Problem.** On the first open of a book (no saved pagination), the footer shows "…" instead
of the page number for 1–4 s while the book is being paginated in the background. The reader
cannot tell how long it will take.

**Proposal.** In place of "…", a small progress indicator of the background pagination (e.g.
a thin ring or a short bar with "34 %", in the footer's dim colour), replaced by `X / N` when
done. The paginator reports progress per laid-out chunk (removed in T3 together with the old
loading screen; to be restored). It shows how far the pages are prepared, not how far the
reader is in the book (PM, 2026-11-21).

**Done when.** On the tablet, the first open of War and Peace vol. 4 without a saved
pagination shows the indicator growing in the footer and then `X / N`; no "…" appears.

## B-26 · Choose among several reading colour schemes for each theme

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request (after M2 T5b), 2026-11-21

**Problem.** Each theme has one fixed reading palette (since M2 T5b: dark `#9E9E9E` on
`#232323`, light sepia `#4A3F33` on `#F2E7D3`). Readers differ: some want plain white paper by
day or deeper black at night, and the right choice depends on the room light.

**Proposal.** In Settings, under the colour theme, a choice of reading colour schemes for the
light theme and for the dark theme separately (e.g. light: sepia, warm paper, white; dark: dim
grey, soft grey, warm, black), shown as swatches with a sample line, like the trial picker of
T5b. The current palettes stay the defaults. Stored with the other settings; applies at once.

**Done when.** On the tablet, choosing another light and another dark scheme changes the
reading colours of the matching theme immediately, and both choices survive an app restart.

## B-27 · Read with fonts installed on the device

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request (M2 T6 proposal, question T6-Q2), 2026-11-21

**Problem.** The font choice of M2 T6a offers only the system serif and sans and the fonts
bundled with the app; other fonts on the device cannot be used for reading.

**Proposal.** List the device's font families (`SystemFonts`, Android 10+) that cover Latin and
Cyrillic text, named after their family, next to the built-in choices; a chosen device font
is used for the book text like the bundled ones. On Android 8–9 the list is not available.

**Done when.** On the tablet, the font list shows the device's Latin/Cyrillic families; choosing
one re-flows the page in it and the choice survives an app restart.

## B-28 · Same line spacing for every font

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M2
- **Origin:** PM question after M2 T6a, 2026-11-21

**Problem.** Line spacing is ×1.35 of each font's own line height, so it differs per font: at
18 sp the line pitch is 1.58 em with the system serif and sans (Noto Serif, HarmonyOS on the
tablet), 1.79 em with PT Serif and 2.00 em with Literata — a Literata page is ~27 % airier.

**Proposal.** Give every font the same line pitch: the one approved in M1 for the serif
(1.58 em = 1.17 em single spacing × 1.35); verses' single spacing becomes 1.17 em for every
font. The layout scales the line-spacing multiplier by the font's own metrics.

**Done when.** A device test shows equal line pitch (±1 px) for all four fonts at the same size;
on the tablet the serif page looks as before and Literata/PT Serif pages are as dense.

## B-29 · Chapter hierarchy from titles in flat books

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** Claude, M2 T8 analysis (agreed by the PM), 2026-11-21

**Problem.** Many real FB2 files have no nesting: in War and Peace (az.lib.ru) "ТОМ ПЕРВЫЙ",
"ЧАСТЬ ПЕРВАЯ." and the chapters "I.", "II." are sibling sections, so the table of contents is
one long list (143 entries in vol. 4) and nested levels (B-5) cannot help.

**Proposal.** Infer levels from title patterns among sibling sections: volume (ТОМ / Книга /
Volume), part (ЧАСТЬ / Part), chapter (Глава / Chapter / Roman or Arabic numerals), and show
the TOC with those levels (as B-5 would). Only when the pattern is consistent; front matter
stays at the top level. Proven on the corpus (no false hierarchy in books without such titles).

**Done when.** War and Peace vol. 4 shows Том → Часть → chapters with page numbers; Chekhov,
HPMOR and the other corpus books keep their flat lists.

## B-30 · Show the page live while dragging the progress slider

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-22

**Problem.** While the reader drags the progress slider ([B-15](#b-15--go-to-any-place-in-the-book)),
only the chapter name and page number in the bottom bar follow the thumb; the page on the
screen stays where it was and jumps only when the finger is lifted
(`ReaderBottomBar.kt`: `onGoToPage` is called in `onValueChangeFinished`). The reader cannot
see the text they are about to land on, so finding a place takes several drag-release tries.

**Proposal.** Render the page under the thumb while dragging (a preview of the target page,
throttled so a fast drag on a long book stays smooth); commit the position and save it only
on release, as now. Dragging back to the start page before release leaves the position
unchanged. Revisits the B-15 decision to jump on release only.

**Done when.** On War and Peace vol. 4 on the tablet, dragging the slider slowly changes the
page text continuously with no visible lag or jank; after release the page and saved
position match the number shown; a drag that ends on the original page does not move it.

## B-31 · Start the app faster

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-22

**Problem.** A cold start of the app on the tablet takes more than 5 seconds (PM observation)
before the library is usable; nothing has been measured yet.

**Proposal.** First measure: time to first frame and to a usable library (`am start -W`,
`Displayed` in logcat, a trace of the main thread) on the debug build and on a release build
([B-20](#b-20--installable-release-build)): debug builds are not minified or AOT-compiled and
start much slower, so part of the gap may close with B-20 alone. Then fix what the trace shows
(work on the main thread during `Application`/first composition, database or library loading,
cover decoding) and add a baseline profile for startup.

*M2 QA (2026-11-22):* the release build shows its first screen 0.22–0.25 s after a cold start
(with a book: [M2-QA.md](milestones/M2-QA.md)); the > 5 s came from the debug build the PM read
with until T15 (2.2 s to the first frame there). The library start remains to be measured.

**Done when.** Cold start to a usable library takes < 1.5 s on the tablet in the build the PM
reads with, measured as the median of 5 runs and recorded in the milestone QA doc.

## B-32 · Separate development app

- **Status:** done · **Type:** tech debt · **Priority:** — · **Milestone:** M2
- **Origin:** PM request, 2026-11-22 (revises the T15 decision "no separate development app")

**Problem.** Since T15 development builds install over the PM's release build: every task
replaces the app the PM reads with, a development build could damage the PM's library, and the
release has to be put back after each task.

**Proposal.** Debug builds become a separate app, "HintReader Dev" (own id, label, icon ground
and data), used for development and tests; it may drop its database when a migration is
missing. HintReader (release) is installed only through a documented release process and
always migrates its data.

**Done when.** Both apps are installed side by side on the tablet; development installs and
instrumented tests leave HintReader untouched; HintReader Dev survives a missing migration and
a downgrade with an empty library; the release process is in `docs/RELEASE.md`.

## B-33 · Adjust screen brightness from the reader

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-22

**Problem.** To change the screen brightness while reading (e.g. moving from daylight to a dark
room), the reader has to leave the book and use the system controls. A reader app should offer
quick access to brightness without leaving the page.

**Proposal.** An app-level brightness setting that overrides the system brightness for the
reader window only (`WindowManager.LayoutParams.screenBrightness`), with "system" as the
default. Quick access from the reader (e.g. a brightness slider in the reader menu, or a
vertical drag along a page edge); the value is remembered. Details (gesture, placement, whether
it applies outside the reader) go to the design proposal when the item is planned.

**Done when.** On the tablet, the reader changes brightness from inside a book without opening
the system controls; the chosen level survives closing and reopening the book; "system" restores
the device brightness; the system brightness setting itself is not changed.
