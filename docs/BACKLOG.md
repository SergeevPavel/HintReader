# Backlog

Work not done yet. Read the index, then only the item you need: each item is a
`## B-<n> · <title>` section with the same fields.

Statuses: `proposed` (suggested, not yet agreed by the PM) · `open` (agreed) · `planned`
(assigned to a milestone) · `in progress` · `done` · `won't do`. Priority is set by the PM when
a milestone is planned. When a milestone is completed, its `done` items are removed (the
milestone doc keeps what was done).

IDs are never reused. **Next free ID: B-80.**

## Index

| ID | Title | Type | Status | Priority |
|---|---|---|---|---|
| B-6 | "Back to page N" after a table-of-contents jump | feature | open | — |
| B-16 | Bookmarks | feature | open | — |
| B-22 | Turn pages by tapping the page edges | feature | open | — |
| B-23 | Search, sort and group the library | feature | done | — |
| B-24 | Reopen books without parsing the file again | improvement | open | — |
| B-26 | Choose among several reading colour schemes for each theme | feature | open | — |
| B-27 | Read with fonts installed on the device | feature | open | — |
| B-38 | Wiktionary translations for words Mueller lacks | improvement | open | — |
| B-43 | Hear how a word is pronounced | feature | open | — |
| B-45 | Show how common a looked-up word is | feature | open | — |
| B-49 | Easier-to-read dictionary articles | improvement | open | — |
| B-55 | Justified text on phones whose system ignores justification | bug | open | low |
| B-62 | Keep the pressed word highlighted while the book finishes paginating | bug | open | — |
| B-63 | Read EPUB books | feature | done | — |
| B-64 | Find and download free books from Project Gutenberg | feature | done | — |
| B-65 | Always open a dictionary article at its marked entry | bug | open | — |
| B-66 | Open a word at its own article, not at its verb | bug | open | — |
| B-67 | Fewer wrong expressions around a pressed word | improvement | open | — |
| B-70 | Interface in Russian | feature | open | — |
| B-73 | Give the library a look of its own | improvement | done | — |
| B-74 | One book model for all formats | tech debt | done | — |
| B-75 | Finish a download after the reader leaves the app | improvement | won't do | — |
| B-76 | Give Settings and the sheets the colours of the library | improvement | done | — |
| B-77 | Make a large library calm: recent books first, plain lists of authors and genres | improvement | done | — |
| B-78 | Find a free book while typing | improvement | open | — |
| B-79 | Keep "Find books" working after the site's XML feed ends | tech debt | open | — |

---

## B-6 · "Back to page N" after a table-of-contents jump

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** M1 T9 PM decision (no way back in M1), 2026-11-21

**Problem.** After jumping to a chapter there is no way to return to where the reader was.

**Proposal.** After a jump, offer "Back to page N" (e.g. a snackbar or a top-bar action) until
the reader turns a page or dismisses it. Applies to every jump (TOC, slider / go to page,
later bookmarks).

**Done when.** Jump → "Back to page N" → returns to the previous page and saves that position.

## B-16 · Bookmarks

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, M2 planning, 2026-11-21

**Problem.** A reader cannot mark a place to come back to; only the last reading position is
kept.

**Proposal.** Add a bookmark for the current page from the reader menu; a bookmark list
(next to the table of contents) shows each one with its chapter, page number and the first
words of the page; tap to jump, swipe or long-press to delete. Bookmarks store stable positions
(`BookPosition`, like the reading position), so they survive font and app changes.

**Done when.** Add three bookmarks, restart the app, change the font size: all three are
listed and open at their text; deleting one removes it.

## B-22 · Turn pages by tapping the page edges

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** Claude, M2 planning, 2026-11-21 (agreed by the PM, 2026-11-21)

**Problem.** Pages turn only by swipe; many readers expect taps on the left / right side of
the page (and sometimes volume keys) to turn pages.

**Proposal.** Tap zones (left third = back, right third = forward, middle = menu) and,
optionally, volume keys. Must be designed together with tap-to-translate (M3): taps on words
will be needed for translation.

**Done when.** On the tablet, taps on the edges turn pages and do not conflict with word taps.

## B-23 · Search, sort and group the library

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M9
- **Origin:** Claude, M2 planning, 2026-11-21 (agreed by the PM, 2026-11-21); grouping: PM request, M9 planning, 2026-12-25

**Problem.** With many books the library is a single list ordered by last opened; there is no
way to find a book by title or author, or to see the books of one author or genre together.

**Proposal.** A search field (title, author, series), sort options (recent, title, author,
series) and views grouped by author and by genre, the same for files added from the device and
for downloaded books. The genres of all sources are mapped to one short list.

**Done when.** With 50+ books, searching a part of a title or author finds them; sorting
changes the order and is remembered; an FB2 file, an EPUB file and a downloaded book of the same
author and genre stand together in both grouped views.

## B-24 · Reopen books without parsing the file again

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** Claude, during M2 T3 (agreed by the PM), 2026-11-21

**Problem.** With saved paginations most of the remaining opening time is reading the FB2
file: War and Peace vol. 4 (release build, cold start) takes ~0.75 s from tap to page, of which
~0.3 s is XML parsing and ~0.08 s styling.

**Proposal.** Save the styled book (`StyledBook`: blocks, spans, TOC, anchors; images by
reference into the file) in a compact binary form next to the saved paginations, keyed like
them (app install + book hash), so any app update rebuilds it. Load it instead of parsing.

**Done when.** War and Peace vol. 4 with saved data opens in < 0.3 s on the tablet; a test
shows the loaded book equals a freshly styled one for every corpus book.

## B-26 · Choose among several reading colour schemes for each theme

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request (after M2 T5b), 2026-11-21

**Problem.** Each theme has one fixed reading palette (dark `#9E9E9E` on `#232323`, light
sepia `#4A3F33` on `#F2E7D3`). Readers differ: some want plain white paper by
day or deeper black at night, and the right choice depends on the room light.

**Proposal.** In Settings, under the colour theme, a choice of reading colour schemes for the
light theme and for the dark theme separately (e.g. light: sepia, warm paper, white; dark: dim
grey, soft grey, warm, black), shown as swatches with a sample line. The current palettes stay the defaults. Stored with the other settings; applies at once.

**Done when.** On the tablet, choosing another light and another dark scheme changes the
reading colours of the matching theme immediately, and both choices survive an app restart.

## B-27 · Read with fonts installed on the device

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request (M2 T6 proposal, question T6-Q2), 2026-11-21

**Problem.** The font choice offers only the system serif and sans and the fonts
bundled with the app; other fonts on the device cannot be used for reading.

**Proposal.** List the device's font families (`SystemFonts`, Android 10+) that cover Latin and
Cyrillic text, named after their family, next to the built-in choices; a chosen device font
is used for the book text like the bundled ones. On Android 8–9 the list is not available.

**Done when.** On the tablet, the font list shows the device's Latin/Cyrillic families; choosing
one re-flows the page in it and the choice survives an app restart.

## B-38 · Wiktionary translations for words Mueller lacks

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** PM decision on M3 T1-Q2, 2026-11-22

**Problem.** Mueller (a mid-20th-century dictionary) lacks some words that English Wiktionary
translates into Russian: modern words (*motorboat*, *dunno*), *-ness* / *-ly* derivations
(*shyness*, *excitedly*), *o'clock*. In the M3 spike corpus they were 0.6 % of the distinct
words (153 of 24.4k); those words show "No translation found".

**Proposal.** A second `Dictionary` built from the kaikki.org extract (Russian translations
listed per English sense gloss), consulted after Mueller, with its own source line and CC BY-SA
attribution. M3 keeps articles from Mueller only for simplicity (PM, 2026-11-22).

**Done when.** On the tablet a word missing from Mueller but translated in Wiktionary (e.g.
*motorboat*) shows a Wiktionary article; words Mueller has still show Mueller first.

## B-43 · Hear how a word is pronounced

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-23 (idea from the M3 brainstorm)

**Problem.** The dictionary sheet shows the transcription ([ˈmɪnɪt]) but cannot say the word.

**Proposal.** A ▶ button in the dictionary sheet that speaks the headword with Android's
text-to-speech (English voice). First check what the tablet has: without Google Play services
an English voice may be missing and cannot be downloaded from Google; then the button is
hidden, or another offline engine is needed.

**Done when.** On the tablet, ▶ in the sheet speaks the word in English; without an English
voice the button is not shown.

## B-45 · Show how common a looked-up word is

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-28

**Problem.** The dictionary sheet shows what a word means but not whether it is worth learning:
a reader cannot tell a common word they should remember from a rare one they can skip. The
goal is to help the reader find the common words they do not know yet.

**Proposal.** Show a frequency mark (e.g. a band like "top 1000 / top 5000 / rare") next to the
headword in the dictionary sheet, from a word-frequency list bundled with the app (lemma-based,
so *gave* counts as *give*). Ideally take the context into account: the frequency of the sense
or part of speech used in the sentence (*book* as a noun vs. a verb), or of the phrasal verb
or expression the word belongs to (the sheet already finds it in the sentence). Context-aware frequency needs sense-tagged data
and is a later step; the plain word frequency comes first. Pairs with the lookup history
(Settings → Lookup history), which could sort or filter looked-up words by frequency.

**Done when.** On the tablet, a press on a common word (*house*) and a rare one (*parsimonious*)
shows clearly different frequency marks in the dictionary sheet; a word missing from the list
shows no mark.

## B-49 · Easier-to-read dictionary articles

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-28

**Problem.** The dictionary sheet shows Mueller's full article only lightly formatted (the
M3 decision). Long articles (*give*, *set*, *run*) are hard to scan: translations, examples,
phrasal verbs and idioms all look much alike, so finding the meaning that fits the sentence
takes effort.

**Proposal.** Improve `MuellerFormatter` and the sheet's rendering of `ArticleText`: set
translations apart from examples, give numbered meanings and the `#)` phrasal-verb and `*)`
idiom sections clear structure, tune indents and spacing. Possibly collapse long sections or
open a shortened article with "show all". This revisits the M3 decision (full article,
lightly formatted). The file keeps raw markup, so no dictionary rebuild is needed. Open PM
question: which problems matter most in the current articles (with examples from books);
answered in the design proposal with a mockup.

**Done when.** On the tablet, *give*, *set* and a short word (*minute*) open in the new
layout the PM approved; `MuellerFormatterTest` covers the new structure, and no article text
is lost (checked over the whole dictionary).

## B-55 · Justified text on phones whose system ignores justification

- **Status:** open · **Type:** bug · **Priority:** low · **Milestone:** —
- **Origin:** M5 QA finding F8, 2026-11-28 (backlog with low priority: PM, 2026-11-28)

**Problem.** On the PM's realme 8 (realme UI, Android 13) every justified paragraph is drawn
ragged-right: realme UI ignores Android's inter-word justification when drawing a
`StaticLayout`, with any break strategy (lines end at 771–813 px in an 870 px column; stock
Android 13 reaches 866–872). Stock Android, the tablet and the emulators justify. The PM: low
priority while only this vendor departs from Android.

**Proposal.** Detect a system that does not stretch (`PageRenderer`'s drawn-line check already
sees it) and stretch the lines in the app: draw each justified line with extra word spacing
(`Paint.wordSpacing`, API 29+) or word by word. Highlight positions must follow.

**Done when.** On the realme, justified paragraphs end flush at the right margin;
`WordHitTest` stays green there and on the tablet; stock devices draw as before.

## B-62 · Keep the pressed word highlighted while the book finishes paginating

- **Status:** open · **Type:** bug · **Priority:** — · **Milestone:** —
- **Origin:** Claude, during M7 T5, 2026-11-29
  (agreed by the PM, 2026-12-19)

**Problem.** A word pressed within a few seconds of opening a book (while the full pagination
still runs, the ring in the corner) loses its highlight while its sheet is open: on the tablet,
*dwindling* in The Lord of the Rings was highlighted when pressed after the pagination ended,
not when pressed 3 s after opening. Probably the page's index changes when the full pagination
replaces the partial one, and the highlight is drawn only on the page with the pressed word's
old index (`PressedWord.pageIndex`).

**Proposal.** Keep the pressed word as an anchor (block and offset, like the reading position)
rather than a page index, and find its page in the current pagination.

**Done when.** On the tablet, a word pressed right after opening a book that is not paginated
yet stays highlighted until its sheet closes.

## B-63 · Read EPUB books

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M9
- **Origin:** PM request (Gutenberg integration), 2026-11-30

**Problem.** The app reads only FB2. Most free and bought books outside the Russian-speaking
world are EPUB, and Project Gutenberg offers no FB2 at all, so a Gutenberg catalog
([B-64](#b-64--find-and-download-free-books-from-project-gutenberg)) needs another format.

**Proposal.** An EPUB parser (container, OPF spine, XHTML chapters, NCX/nav table of contents,
cover, footnotes) that produces the shared book model ([B-74](#b-74--one-book-model-for-all-formats)), so styling,
pagination and word lookup work unchanged. Import, open-from-other-apps and storage accept
`.epub`. Preferred over converting Gutenberg's files to FB2 on download, which would cover
only Gutenberg. Any EPUB without DRM is read, not only Gutenberg's.

**Done when.** On the tablet, EPUB books from Gutenberg and from at least one other source
import, open with chapters, table of contents, cover and footnotes, and words can be looked
up; parser unit tests cover the EPUB structures, and a corpus of EPUBs loses no text.

## B-64 · Find and download free books from Project Gutenberg

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M9
- **Origin:** PM request, 2026-11-30

**Problem.** A reader learning English has to find, download and import books by hand;
Project Gutenberg's ~75,000 public-domain books (mostly English) would fit the app well.

**Proposal.** A catalog screen backed by Gutenberg's official OPDS feed (search, language
filter, popular books), not a third-party API. One download per tap, never bulk or pre-fetch
(Gutenberg blocks automated crawling); no suggestion of affiliation with Project Gutenberg.
Downloads take the EPUB edition, so this depends on [B-63](#b-63--read-epub-books). A general
OPDS client would let other free catalogs be added later. The network is then used beyond the
AI assistant: ARCHITECTURE and the README's privacy wording are updated. The PM's decisions and
the design are in [M9](milestones/M9.md).

**Done when.** On the tablet, the reader searches the catalog, downloads a book with one tap,
and it appears in the library and opens; nothing goes online until the catalog is opened.

## B-65 · Always open a dictionary article at its marked entry

- **Status:** open · **Type:** bug · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-12-19

**Problem.** An article with a marked entry (the pressed form's part of speech or homonym, a
phrasal verb, an idiom) should open scrolled to it. Sometimes it does not: the article stays
at the top and the reader has to find the entry by hand. No word or book that shows it is
recorded yet.

**Proposal.** Reproduce it first. A suspect from reading the code, not confirmed: in
`DictionarySheet` the scroll runs in an effect keyed on the entry's measured position, and
`focusShown` is set before the scroll is done. If the position changes while the effect waits
for the layout, the effect is cancelled, and its restart returns early without scrolling.
Setting the flag only after the scroll would close that gap. Two cases are intended and stay:
no scroll when the entry already counts as in view at half height, and none when a saved AI
answer is shown.

**Done when.** The failing case is reproduced and covered by a test in `DictionarySheetTest`
that fails without the fix; on the tablet, marked entries far down in long articles and at the
end of short ones are in view each time the article is opened, over repeated openings.

## B-66 · Open a word at its own article, not at its verb

- **Status:** open · **Type:** bug · **Priority:** — · **Milestone:** —
- **Origin:** Claude, analysis of the PM's lookup history, 2026-12-19
  (agreed by the PM, 2026-12-19)

**Problem.** When a pressed form has an article of its own and its verb is shown too, only the
verb's block is marked, and the sheet scrolls to it when it is not in view, past the word's own
meaning. *A trying time* opens at "try: пробовать" instead of "trying". In 640 lookups the mark
was wrong for 9 of 521 distinct words: *trying, parting, disquieting, laughing, longing,
padding, contented, laden, cracked*. In the whole dictionary 913 headwords with a meaning of
their own are affected (538 in *-ing*, 317 in *-ed*).

**Proposal.** In `DictionaryLookup`, do not focus a lemma's block when the word's own article
comes first and has a meaning of its own; the sheet then opens at the top. Keep the focus when
that article only refers to the lemma (*shone*: "p. и p-p. от shine"; 115 headwords). The cost:
forms that do mean the verb (*the tunnel wound on*, *they bore the mark*) are no longer marked.

**Done when.** Unit tests cover both cases; on the tablet *trying*, *longing* and *disquieting*
open at their own article with no mark on the verb, and *shone* still opens at "shine", verb.

## B-67 · Fewer wrong expressions around a pressed word

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** Claude, analysis of the PM's lookup history, 2026-12-19
  (agreed by the PM, 2026-12-19)

**Problem.** A looked-up word sometimes opens at an expression that is not in the sentence.
Of 20 expressions found in 640 lookups, 6 were wrong: *tucked away* → "tuck up", *took the
point* → "to the point", *he fades: he becomes in the end* → "fade in", *drew the curtains* →
"to draw the (enemy's) fire", *Of the Ordering of the Shire* → "of the order of", *favoured
by millers* → "favoured by smb." (of a letter).

**Proposal.** In `PhraseFinder`: no match across punctuation (*fades: … in*); the words of a
phrasal verb's object gap may not include another particle (*tucked away up*); the fixed words
of an idiom match as written, inflected only in its verb (*ordering* is not *order*); a phrase
whose parentheses hold required words (*the (enemy's) fire*) is not cut short at them. *Took the
point* and *favoured by* may need exclusions of their own. Measure on the corpus, as for the
existing exclusions.

**Done when.** `PhraseFinderTest` covers the six sentences with the expected result, and the
14 correct ones (*hold forth*, *in vain*, *all and sundry*, …) are still found.

## B-70 · Interface in Russian

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-12-19

**Problem.** The interface is in English only, while the dictionary and the AI explanations
are for readers whose language is Russian. They meet English menus, settings, messages and
errors even on a device set to Russian.

**Proposal.** Add a Russian translation of `strings.xml` (`values-ru`), with the Russian plural
forms (one / few / many); English stays the default for every other language. Text fixed to
English in the code follows the interface language too: genre names (`Genres.kt`), and the
dates, file sizes and language names in book details and lookup history. The app follows
the device's language; Android 13+ can also offer it per app in the system settings
(`localeConfig`). Whether the app needs its own language switch is a question for the PM at
planning. Names of the app, fonts and licences stay as they are.

**Done when.** On the tablet set to Russian, every screen, dialog and error message is in
Russian, with no text cut off and correct plurals (1, 2, 5, 21 lookups); set to English,
nothing changes. A check fails the build when a string has no Russian translation.

## B-73 · Give the library a look of its own

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M9
- **Origin:** PM request, M9 planning, 2026-12-25

**Problem.** The library is a plain Material list with small covers. It does not match the
reader's look, the book being read does not stand out, and the list will get long once books can
be downloaded from a catalog ([B-64](#b-64--find-and-download-free-books-from-project-gutenberg)).

**Proposal.** Redesign the library screen: the current book on top, the others by their covers,
drawn covers for books without one, the reader's colours, and an empty library that shows how to
add a book. The design leaves room for search and sort
([B-23](#b-23--search-sort-and-group-the-library)) and for the way into the catalog. Mockups for
the PM come first.

**Done when.** The PM approves the mockups, and on the tablet and a phone the library matches
them in light and dark themes, with books with and without covers and with an empty library.

## B-74 · One book model for all formats

- **Status:** done · **Type:** tech debt · **Priority:** — · **Milestone:** M9
- **Origin:** PM suggestion, M9 planning, 2026-12-25

**Problem.** The document model lives in the FB2 module and carries its names and habits
(`Fb2Book`, notes recognised by body name, all images held in memory). A second format would
either depend on the FB2 module or repeat the model.

**Proposal.** Move the model to its own JVM module without FB2 specifics, with a common parser
interface; the FB2 parser becomes its first implementation and EPUB
([B-63](#b-63--read-epub-books)) the second. Images are read from the file when needed.

**Done when.** `:app` uses no FB2 types except where a parser is chosen; `CorpusTest` gives the
same result as before; on the tablet, books opened before the change keep their positions.

## B-75 · Finish a download after the reader leaves the app

- **Status:** won't do · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** Claude, during M9 T5, 2026-12-25; the PM, 2026-12-25: a download may end when the system
  closes the app

**Problem.** A download from the catalog goes on while the reader uses the app, but stops if they
switch to another app and the system closes HintReader, or if the connection breaks. It then
starts again from zero, which hurts with large books (*The Count of Monte Cristo*: 81 MB with
pictures) on a slow connection.

**Proposal.** Continue an interrupted file from where it stopped (the site supports it), and hand
the download to the system so that it survives leaving the app, with a notification. This
revisits the M9 decision to keep downloads inside the app; a notification needs one more
permission on Android 13+.

**Done when.** On the tablet, an 80 MB download finishes with the app in the background, and after
a break in the connection it continues without loading the first part again.

## B-76 · Give Settings and the sheets the colours of the library

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M9
- **Origin:** M9 QA finding F10 (agreed by the PM, 2026-12-25)

**Problem.** The library, the catalog and the reading page have warm colours of their own;
Settings with its screens, the lookup history and the dictionary and note sheets keep the cold
colours of the system, which stand out next to them.

**Proposal.** One colour scheme for the whole app, the library's, light and dark.

**Done when.** On the tablet and a phone, in light and dark themes, every screen, sheet, menu and
dialog has the library's colours, and all text stays readable.

## B-77 · Make a large library calm: recent books first, plain lists of authors and genres

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M9
- **Origin:** PM verification of M9, 2026-12-25

**Problem.** With 40 books the first page of the library shows a wall of small covers: about 15 at
once on the tablet, five in a row. The PM likes the pages of "Find books" better.

**Proposal.** The library built like "Find books": a search field, three tabs, books as rows with
a cover, authors and genres as plain lists with only those that have a book. The first tab holds
the book being read and the last few others; all books are one tap away. Design proposal in the
milestone doc. Revisits the cover grid and the shelves of covers.

**Done when.** On the tablet and a phone with 30 or more books, the first page shows only the
books that fit without scrolling; any book is found in two taps or by search; no author or genre
without a book is listed.

## B-78 · Find a free book while typing

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** PM verification of M9, 2026-12-25

**Problem.** The search of "Find books" answers only after the search key is pressed, so the
reader has to know the whole title or name and sees nothing until then.

**Proposal.** Show matches while typing, from a list built into the app (1.8 MB): the site's terms do
not allow a request for every few letters. Design proposal in [M9.md](milestones/M9.md), T10; the PM
postponed it on 2026-12-26.

**Done when.** On the tablet, "sherl" shows the Sherlock Holmes books without the search key, the
most popular first; the site's terms are kept: one request per search.

## B-79 · Keep "Find books" working after the site's XML feed ends

- **Status:** open · **Type:** tech debt · **Priority:** — · **Milestone:** —
- **Origin:** Claude, during M9 T10, 2026-12-25 (agreed by the PM, 2026-12-26)

**Problem.** The catalog reads Project Gutenberg's XML feed (OPDS). The site expects to shut it down
in 2027 and offers a JSON feed (OPDS 2) for testing, with access on request
(<https://www.gutenberg.org/ebooks/offline_catalogs.html>). After that "Find books" shows only errors,
also in versions already installed.

**Proposal.** Ask the site for access to the new feed and for its schedule; add a reader for it
behind `Catalog`. If a list of books is built into the app (B-78), popular books, authors and
search can come from it, and only the page of a book and the download need the site.

**Done when.** Every page of "Find books" works on the tablet without the XML feed, and the
release with it is out before the feed ends.
