# Backlog

Work not done yet. Read the index, then only the item you need: each item is a
`## B-<n> · <title>` section with the same fields.

Statuses: `proposed` (suggested, not yet agreed by the PM) · `open` (agreed) · `planned`
(assigned to a milestone) · `in progress` · `done` · `won't do`. Priority is set by the PM when
a milestone is planned. When a milestone is completed, its `done` items are removed (the
milestone doc keeps what was done).

IDs are never reused. **Next free ID: B-73.**

## Index

| ID | Title | Type | Status | Priority |
|---|---|---|---|---|
| B-5 | Nested levels in the table of contents | feature | done (M8) | — |
| B-6 | "Back to page N" after a table-of-contents jump | feature | open | — |
| B-16 | Bookmarks | feature | open | — |
| B-22 | Turn pages by tapping the page edges | feature | open | — |
| B-23 | Search and sort in the library | feature | open | — |
| B-24 | Reopen books without parsing the file again | improvement | open | — |
| B-26 | Choose among several reading colour schemes for each theme | feature | open | — |
| B-27 | Read with fonts installed on the device | feature | open | — |
| B-29 | Chapter hierarchy from titles in flat books | improvement | done (M8) | — |
| B-30 | Show the page live while dragging the progress slider | improvement | done (M8) | — |
| B-33 | Adjust screen brightness from the reader | feature | done (M8) | — |
| B-38 | Wiktionary translations for words Mueller lacks | improvement | open | — |
| B-43 | Hear how a word is pronounced | feature | open | — |
| B-45 | Show how common a looked-up word is | feature | open | — |
| B-46 | Give the reader a look of its own | improvement | done (M8) | — |
| B-49 | Easier-to-read dictionary articles | improvement | open | — |
| B-55 | Justified text on phones whose system ignores justification | bug | open | low |
| B-60 | Publish releases from GitHub Actions with build provenance | improvement | planned (M6) | — |
| B-62 | Keep the pressed word highlighted while the book finishes paginating | bug | proposed | — |
| B-63 | Read EPUB books | feature | open | — |
| B-64 | Find and download free books from Project Gutenberg | feature | open | — |
| B-65 | Always open a dictionary article at its marked entry | bug | open | — |
| B-66 | Open a word at its own article, not at its verb | bug | proposed | — |
| B-67 | Fewer wrong expressions around a pressed word | improvement | proposed | — |
| B-68 | Draw pronunciation in a single font | improvement | done (M8) | — |
| B-69 | Show long vowels with the proper length mark | improvement | planned (M8) | — |
| B-70 | Interface in Russian | feature | open | — |
| B-71 | Name the chapter whose title is on the page | improvement | done (M8) | — |
| B-72 | Keep the whole page visible while the bars are shown | improvement | done (M8) | — |

---

## B-5 · Nested levels in the table of contents

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M8
- **Origin:** M1 T9 PM decision (top level only in M1), 2026-11-21

**Problem.** The table of contents shows top-level chapters only; parts → chapters structures
lose the chapter level.

**Proposal.** Show nested levels indented (possibly collapsible).

**Note.** None of the corpus books is nested (War and Peace, Chekhov: every entry on one
level), so this changes nothing visible for them. See also B-29.

**Done when.** A book with parts and chapters shows both levels with page numbers; jumps work
at every level.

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

## B-29 · Chapter hierarchy from titles in flat books

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M8
- **Origin:** Claude, M2 T8 analysis (agreed by the PM), 2026-11-21

**Problem.** Many real FB2 files have no nesting: in War and Peace (az.lib.ru) "ТОМ ПЕРВЫЙ",
"ЧАСТЬ ПЕРВАЯ." and the chapters "I.", "II." are sibling sections, so the table of contents is
one long list (143 entries in vol. 4) and nested levels (B-5) cannot help.

**Proposal.** Infer levels from title patterns among sibling sections: volume (ТОМ / Книга /
Volume), part (ЧАСТЬ / Part), chapter (Глава / Chapter / Roman or Arabic numerals), and show
the TOC with those levels (as B-5 would). Only when the pattern is consistent; front matter
stays at the top level. Proven on the corpus (no false hierarchy in books without such titles).

**Done when.** War and Peace vol. 4 shows Том → Часть → chapters with page numbers; Chekhov
and the other corpus books keep their flat lists.

## B-30 · Show the page live while dragging the progress slider

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M8
- **Origin:** PM request, 2026-11-22

**Problem.** While the reader drags the progress slider, only the chapter name and page number in the bottom bar follow the thumb; the page on the
screen stays where it was and jumps only when the finger is lifted
(`ReaderBottomBar.kt`: `onGoToPage` is called in `onValueChangeFinished`). The reader cannot
see the text they are about to land on, so finding a place takes several drag-release tries.

**Proposal.** Render the page under the thumb while dragging (a preview of the target page,
throttled so a fast drag on a long book stays smooth); commit the position and save it only
on release, as now. Dragging back to the start page before release leaves the position
unchanged. Replaces the current jump on release.

**Done when.** On War and Peace vol. 4 on the tablet, dragging the slider slowly changes the
page text continuously with no visible lag or jank; after release the page and saved
position match the number shown; a drag that ends on the original page does not move it.

## B-33 · Adjust screen brightness from the reader

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M8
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

## B-46 · Give the reader a look of its own

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M8
- **Origin:** PM request, 2026-11-28

**Problem.** The reading screen is built from stock Material components and looks generic: the
go-to-page slider is the default Material slider, and the stripe with the book name looks odd
on the page. The app has no recognisable look of its own.

**Proposal.** Design a visual language for the reading experience (reader chrome: top stripe
with the book name, footer, go-to-page slider, reading settings sheet, dictionary sheet) with
custom components that suit a book page rather than an app form. Keep Material where it fits:
settings and other utility screens stay standard. Start with a design proposal (mockups of the
reader chrome in light and dark) for the PM before implementing; B-30 (live page while
dragging the slider) can be designed together with the new slider.

The new slider shows how the book is divided into chapters (PM, 2026-12-19).

**Done when.** The PM approves the mockups, and on the tablet the reader chrome (book-name
stripe, footer, go-to-page slider) matches them in light and dark themes; the slider marks
where chapters start; the settings screen still uses standard Material components.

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

## B-60 · Publish releases from GitHub Actions with build provenance

- **Status:** planned · **Type:** improvement · **Priority:** — · **Milestone:** M6
- **Origin:** PM request (CI publishing, after M6), 2026-11-29

**Problem.** A release APK built on the developer's desktop cannot show that it was built
from the published sources: a visitor has to trust it.

**Proposal.** A workflow on a pushed `v*` tag, in a GitHub environment that needs the owner's
approval and holds the signing key as secrets: build and sign the release APK, record a build
provenance attestation (`actions/attest-build-provenance`; free for public repos), and create
a *draft* release with the APK and its SHA-256. The draft's APK is installed on the tablet
with the usual release checks, then the draft is published, so the tested, attested and
downloaded APKs are the same file. Same signing key as the desktop releases (docs/RELEASE.md →
Signing; another key would stop installed apps from updating); third-party actions pinned; uploading the
key to GitHub needs the PM's explicit approval. Steps go into RELEASE.md. The releases
published from the desktop until then (from 0.6.2 on) are removed (PM decision 2026-11-29).

**Done when.** A release on GitHub was built by the workflow, `gh attestation verify
<apk> -R SergeevPavel/HintReader` succeeds for its APK, and that APK installed over the
previous release on the tablet keeps the library.

## B-62 · Keep the pressed word highlighted while the book finishes paginating

- **Status:** proposed · **Type:** bug · **Priority:** — · **Milestone:** —
- **Origin:** Claude, during M7 T5, 2026-11-29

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

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request (Gutenberg integration), 2026-11-30

**Problem.** The app reads only FB2. Most free and bought books outside the Russian-speaking
world are EPUB, and Project Gutenberg offers no FB2 at all, so a Gutenberg catalog
([B-64](#b-64--find-and-download-free-books-from-project-gutenberg)) needs another format.

**Proposal.** An EPUB parser (container, OPF spine, XHTML chapters, NCX/nav table of contents,
cover, footnotes) that produces the same book model the FB2 parser does, so styling,
pagination and word lookup work unchanged. Import, open-from-other-apps and storage accept
`.epub`. Preferred over converting Gutenberg's files to FB2 on download, which would cover
only Gutenberg. Product questions (is general EPUB reading wanted, or only Gutenberg's) are
asked when the milestone is planned.

**Done when.** On the tablet, EPUB books from Gutenberg and from at least one other source
import, open with chapters, table of contents, cover and footnotes, and words can be looked
up; parser unit tests cover the EPUB structures, and a corpus of EPUBs loses no text.

## B-64 · Find and download free books from Project Gutenberg

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-30

**Problem.** A reader learning English has to find, download and import books by hand;
Project Gutenberg's ~75,000 public-domain books (mostly English) would fit the app well.

**Proposal.** A catalog screen backed by Gutenberg's official OPDS feed (search, language
filter, popular books), not a third-party API. One download per tap, never bulk or pre-fetch
(Gutenberg blocks automated crawling); no suggestion of affiliation with Project Gutenberg.
Downloads take the EPUB edition, so this depends on [B-63](#b-63--read-epub-books). A general
OPDS client would let other free catalogs be added later. The network is then used beyond the
AI assistant: ARCHITECTURE and the README's privacy wording are updated. Product questions
for the PM at planning: search only or browsing too; English only or all languages; whether a
downloaded book opens at once or just joins the library.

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

- **Status:** proposed · **Type:** bug · **Priority:** — · **Milestone:** —
- **Origin:** Claude, analysis of the PM's lookup history, 2026-12-19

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

- **Status:** proposed · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** Claude, analysis of the PM's lookup history, 2026-12-19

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

## B-68 · Draw pronunciation in a single font

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M8
- **Origin:** Claude, pronunciation check asked for by the PM, 2026-12-19 (agreed by the PM, 2026-12-19)

**Problem.** On the baseline tablet a transcription mixes two fonts: its system sans font
(HarmonyOS) lacks `ˈ ˌ ɪ ɔ ʌ ʃ ʤ ʧ ɛ`, so Android takes them from another one. Every symbol is
drawn correctly, but the letters do not quite match and the stress marks look small
(*examination* [ɪgˌzæmɪˈneɪʃən]).

**Proposal.** Draw transcriptions (`RunStyle.Transcription` in `DictionarySheet`) in the system
serif font instead of the system sans: the tablet's Noto Serif has every symbol the dictionary
uses, and `ː`. No extra app size. The bundled reading fonts are no option: PT Serif and
Literata lack many of the symbols. If the PM does not like the result, bundle a phonetic font
cut down to the symbols used (adds a licence and a credit).

**Done when.** On the tablet, *pleasure, feather, thought, church, judge, aerial, nothing,
examination* (together every special symbol) show their transcriptions in one font, and the PM
approves before / after screenshots.

## B-69 · Show long vowels with the proper length mark

- **Status:** planned · **Type:** improvement · **Priority:** — · **Milestone:** M8
- **Origin:** Claude, pronunciation check asked for by the PM, 2026-12-19 (agreed by the PM, 2026-12-19)

**Problem.** Mueller's transcriptions write a long vowel with an ordinary colon (*bird*
[bə:d]) instead of the phonetic length mark `ː` ([bəːd]).

**Proposal.** `MuellerFormatter` replaces `:` with `ː` inside transcriptions only, at lookup
time; the dictionary file stays as it is. The sheet's font must have `ː`: the tablet's system
sans font lacks it, its serif font has it, so this is best done after
[B-68](#b-68--draw-pronunciation-in-a-single-font).

**Done when.** `MuellerFormatterTest` covers a long vowel and a colon outside a transcription
(unchanged); on the tablet *bird* shows [bəːd] and *thought* [θɔːt].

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

## B-71 · Name the chapter whose title is on the page

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M8
- **Origin:** Claude, during M8 T1, 2026-12-19 (agreed by the PM, 2026-12-19)

**Problem.** A page belongs to the chapter of its first line. Chapters inside a part do not
start on a new page, so after a jump to a chapter whose title is partway down the page, the
footer, the bottom bar and the contents still name the previous one: in `br_nested.fb2`, a tap
on "Two, chapter 4" shows page 19 with "Two, chapter 3" in the footer.

**Proposal.** A page counts as the chapter whose title is on it; with several titles on one
page, the last one, or after a jump from the contents the one that was tapped. One shared rule
for the footer, the bottom bar and the contents (now `chapterAt` and `currentTocIndex`, both
given the page's first block). This revisits the M1 rule (the chapter of the page's first line).

**Done when.** On the tablet, a tap on "Two, chapter 4" in `br_nested.fb2` shows that name in
the footer and the bottom bar, and the contents reopen with it marked; unit tests cover a page
with no title, one title and several.

## B-72 · Keep the whole page visible while the bars are shown

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M8
- **Origin:** PM feedback on M8 T3, 2026-12-19

**Problem.** A tap in the middle of the page shows the bars over it: the top bar covers the
first lines, where the chapter's name usually is, and the bottom bar the last ones.

**Proposal.** While the bars are shown, draw the whole page smaller between them, with a short
animation; the book is not paginated anew and the page keeps its lines.

**Done when.** On the tablet and a phone, the first and last lines of a page are visible with
the bars shown; closing them brings back the same page; page turns, presses on words and the
slider work on the smaller page; the PM likes how it feels.
