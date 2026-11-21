# Backlog

Open work not yet assigned to a milestone. Read the index, then only the item you need: each
item is a `## B-<n> · <title>` section with the same fields.

Statuses: `proposed` (suggested, not yet agreed by the PM) · `open` (agreed) · `planned`
(assigned to a milestone) · `in progress` · `done` · `won't do`. IDs are never reused.
Priority is set by the PM when a milestone is planned.

## Index

| ID | Title | Type | Status | Priority |
|---|---|---|---|---|
| B-1 | Open large books faster | improvement | open | — |
| B-2 | Stable reading positions across app updates | bug | open | — |
| B-3 | Correct chapter name in the footer for bold-paragraph titles | bug | open | — |
| B-4 | Phone-width layout polish | improvement | open | — |
| B-5 | Nested levels in the table of contents | feature | open | — |
| B-6 | "Back to page N" after a table-of-contents jump | feature | open | — |
| B-7 | Footnote popups | feature | open | — |
| B-8 | Upgrade the toolchain | tech debt | open | — |
| B-9 | No dot at the end of the loading progress bar | bug | open | — |
| B-10 | Page-turn animation on swipe | feature | open | — |
| B-11 | Softer reading contrast, especially in the dark theme | improvement | open | — |
| B-12 | Settings screen, starting with the colour theme | feature | open | — |

---

## B-1 · Open large books faster

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** M1 QA finding F2, 2026-11-21

**Problem.** The reader opens a book only after the whole book is paginated: 2–4 s for real
books on the baseline tablet, 7 s for a 17 MB book.

**Proposal.** Show the first page (or the saved position) immediately; paginate the rest in
the background; show the total page count when ready. Revisits the M1 decision of full
pagination before opening.

**Done when.** The first page appears in < 1 s for War and Peace vol. 4 on the tablet; page
numbers and the table of contents work once pagination finishes.

## B-2 · Stable reading positions across app updates

- **Status:** open · **Type:** bug · **Priority:** — · **Milestone:** —
- **Origin:** M1 QA finding F11, 2026-11-21

**Problem.** Saved positions are block indices of the styled book. App updates that change how
a book is split into blocks move them (seen: Chekhov after F10, War and Peace vol. 4 after the
T9 title fix).

**Proposal.** Store a position that survives styling changes, e.g. an offset in the book's
text plus a short text fingerprint to re-anchor; migrate existing positions.

**Done when.** A test changes the block structure of a book (e.g. joins paragraphs) and the
saved position still opens at the same text.

## B-3 · Correct chapter name in the footer for bold-paragraph titles

- **Status:** open · **Type:** bug · **Priority:** — · **Milestone:** —
- **Origin:** M1 QA finding F12 (PM: a real issue), 2026-11-21

**Problem.** In books whose chapter titles are bold paragraphs instead of `<title>` (e.g.
az.lib.ru's Chekhov), the footer shows the last real title — the previous story's
"Примечания" — instead of the current story.

**Proposal.** Detect title-like paragraphs (short, bold, followed by empty lines) as section
titles; or make the footer prefer top-level TOC entries.

**Done when.** In the Chekhov corpus book the footer shows the current story's title; other
corpus books are unchanged (`CorpusTest`).

## B-4 · Phone-width layout polish

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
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

**Done when.** A book with parts and chapters shows both levels with page numbers; jumps work
at every level.

## B-6 · "Back to page N" after a table-of-contents jump

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** M1 T9 PM decision (no way back in M1), 2026-11-21

**Problem.** After jumping to a chapter there is no way to return to where the reader was.

**Proposal.** After a jump, offer "Back to page N" (e.g. a snackbar or a top-bar action) until
the reader turns a page or dismisses it.

**Done when.** Jump → "Back to page N" → returns to the previous page and saves that position.

## B-7 · Footnote popups

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** Claude, after M1 F9, 2026-11-21 (agreed by the PM, 2026-11-21)

**Problem.** Footnote marks are shown, but the notes can only be read at the end of the book.

**Proposal.** Tapping a note mark shows the note in a popup (note ids exist since F9:
`#note-N`, real FB2 `<a type="note">` links).

**Done when.** Tapping a mark in War and Peace shows its note; the page does not change.

## B-8 · Upgrade the toolchain

- **Status:** open · **Type:** tech debt · **Priority:** — · **Milestone:** —
- **Origin:** M1 T0 scaffolding (versions taken from the local cache), 2026-11-20

**Problem.** Gradle 8.13, AGP 8.11.1, Kotlin 2.0.21 and Compose BOM 2024.09.00 were chosen
because they were cached locally; they are about a year old.

**Proposal.** Upgrade to current stable versions in one step; fix deprecations.

**Done when.** Build, JVM and device tests green on the new versions.

## B-9 · No dot at the end of the loading progress bar

- **Status:** open · **Type:** bug · **Priority:** — · **Milestone:** —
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

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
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

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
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

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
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
