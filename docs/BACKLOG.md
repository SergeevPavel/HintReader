# Backlog

Work not done yet. Read the index, then only the item you need: each item is a
`## B-<n> · <title>` section with the same fields.

Statuses: `proposed` (suggested, not yet agreed by the PM) · `open` (agreed) · `planned`
(assigned to a milestone) · `in progress` · `done` · `won't do`. Priority is set by the PM when
a milestone is planned. When a milestone is completed, its `done` items are removed (the
milestone doc keeps what was done).

IDs are never reused. **Next free ID: B-61.**

## Index

| ID | Title | Type | Status | Priority |
|---|---|---|---|---|
| B-5 | Nested levels in the table of contents | feature | open | — |
| B-6 | "Back to page N" after a table-of-contents jump | feature | open | — |
| B-16 | Bookmarks | feature | open | — |
| B-22 | Turn pages by tapping the page edges | feature | open | — |
| B-23 | Search and sort in the library | feature | open | — |
| B-24 | Reopen books without parsing the file again | improvement | open | — |
| B-26 | Choose among several reading colour schemes for each theme | feature | open | — |
| B-27 | Read with fonts installed on the device | feature | open | — |
| B-29 | Chapter hierarchy from titles in flat books | improvement | open | — |
| B-30 | Show the page live while dragging the progress slider | improvement | open | — |
| B-33 | Adjust screen brightness from the reader | feature | open | — |
| B-38 | Wiktionary translations for words Mueller lacks | improvement | open | — |
| B-42 | Vocabulary list of looked-up words | feature | open | — |
| B-43 | Hear how a word is pronounced | feature | open | — |
| B-44 | Translate phrasal verbs and fixed expressions | feature | open | — |
| B-45 | Show how common a looked-up word is | feature | open | — |
| B-46 | Give the reader a look of its own | improvement | open | — |
| B-47 | Ask an AI model with the reader's own key | feature | open | — |
| B-49 | Easier-to-read dictionary articles | improvement | open | — |
| B-55 | Justified text on phones whose system ignores justification | bug | open | low |
| B-56 | Licence the code and credit the bundled data | tech debt | done | — |
| B-57 | About screen with the licence and credits | feature | done | — |
| B-58 | A README for visitors of the public repo | improvement | done | — |
| B-59 | Keep the PM's own books and devices out of the public docs | tech debt | done | — |
| B-60 | Publish releases from GitHub Actions with build provenance | improvement | open | — |

---

## B-5 · Nested levels in the table of contents

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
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

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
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

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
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

## B-42 · Vocabulary list of looked-up words

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-23 (idea from the M3 brainstorm); context emphasised by the PM,
  2026-11-28

**Problem.** Words looked up while reading are forgotten: there is no way to come back to them
and learn them.

**Proposal.** Every lookup with an article saves the word, its headword, the short translation
and its context to a list: the sentence it came from with the pressed word marked (plus the
neighbouring sentence when the sentence is too short to make sense alone), the book and the
position; a screen shows the list (newest first), opens the article again and jumps back to
the place in the book. Later steps, if wanted: remove or mark words as learned, flashcards with
spaced repetition, export.

**Done when.** On the tablet, words looked up in a book appear in the list with their sentence
and the word marked in it; tapping one shows its article; the list survives an app update.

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

## B-44 · Translate phrasal verbs and fixed expressions

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-23 (idea from the M3 brainstorm)

**Problem.** In "she *gave up* smoking" a press on *gave* shows the whole article for *give*; the
meaning of *give up* (бросить) is buried among dozens of senses. The same holds for fixed
expressions (*by and large*, *in spite of*).

**Proposal.** Look at the words around the pressed one (particles *up*, *in*, *out*, *off*, …,
and known expressions) and, when a combination is found in the article (Mueller lists them in
its `#)` phrasal-verb and `*)` idiom sections), open the article at that combination and mark
it. Needs the sentence context from the reader and an index of combinations from the
dictionary data.

**Done when.** On the tablet, a press on *gave* in "gave up smoking" shows *give up* first; a
press on a verb without a particle behaves as today.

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
or expression the word belongs to (see B-44). Context-aware frequency needs sense-tagged data
and is a later step; the plain word frequency comes first. Pairs with the vocabulary list
(B-42), which could sort or filter looked-up words by frequency.

**Done when.** On the tablet, a press on a common word (*house*) and a rare one (*parsimonious*)
shows clearly different frequency marks in the dictionary sheet; a word missing from the list
shows no mark.

## B-46 · Give the reader a look of its own

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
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

**Done when.** The PM approves the mockups, and on the tablet the reader chrome (book-name
stripe, footer, go-to-page slider) matches them in light and dark themes; the settings screen
still uses standard Material components.

## B-47 · Ask an AI model with the reader's own key

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** PM request, 2026-11-28

**Problem.** The dictionary explains single words only. The reader cannot get a translation
of a whole sentence, an explanation of what a passage means, or help sorting saved words
into flashcard groups (B-42). All of these need a language model.

**Proposal.** Bring your own key: the reader enters a base URL, an API key and a model name
in settings. The app sends requests directly to the provider, with no server of ours. Use one
client for the OpenAI-style chat completions API: Google Gemini (its OpenAI-compatible
endpoint), Groq, OpenRouter and Mistral all accept it, so each one is just a preset, and
paid keys work too. Free tiers cover the expected use (about 50 lookups of ~300 tokens each
per reading day), but their limits change often: Gemini Flash dropped to 20 requests/day in
Dec 2025, Groq gives ~1,000/day, OpenRouter `:free` models 50/day. So when a limit is hit
(HTTP 429) the app shows a clear message rather than failing silently. The key stays on the
device, encrypted with Android Keystore. Answers are cached locally by sentence and request
kind. Settings say plainly that sentences are sent to the provider and that free tiers may
train on them. No Google Play services: Gemini Nano through AICore is out. An on-device model
(llama.cpp) is a possible later option for offline use. The first slice is the client,
settings and presets. Sentence translation, meaning explanation and flashcard grouping then
each become their own item, with a design proposal for the PM. Open PM question: which
preset is the default (Gemini is the best quality but not available in every region and may
train on free-tier data; Groq/OpenRouter are the alternatives).

**Done when.** On the tablet, with a free Gemini or Groq key entered in settings, a test
request from the settings screen returns an answer; a wrong key and an exhausted limit
each show a clear message; the key survives an app update and does not appear in logcat.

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

## B-56 · Licence the code and credit the bundled data

- **Status:** done · **Type:** tech debt · **Priority:** — · **Milestone:** M6
- **Origin:** PM decision (copyleft licence before making the repo public), 2026-11-29

**Problem.** The repo has no licence, so once public it is "all rights reserved". The bundled
data has its own terms: the Mueller articles are GPL-2.0-only, the Wiktionary word forms
CC BY-SA 4.0, the fonts SIL OFL 1.1, the libraries mostly Apache-2.0; none of this is
collected in one place.

**Proposal.** `LICENSE` with GPL-3.0-or-later ("Copyright 2026 Pavel Sergeev") for the code; a
third-party notices file listing each bundled component, its licence and its source (for the
dictionary: the mueller-dict archive and `scripts/build-dictionary.sh`). The dictionary stays
separately licensed data read by the app. If one file holding both data licences is unclear,
split the database into an articles file and a forms file (decision in ARCHITECTURE).

**Done when.** `LICENSE` and the notices file are in the repo; every bundled asset and runtime
dependency appears in the notices with its licence; the licence texts the notices refer to
are shipped in the app's assets.

## B-57 · About screen with the licence and credits

- **Status:** done · **Type:** feature · **Priority:** — · **Milestone:** M6
- **Origin:** PM decision (credits in an About section), 2026-11-29

**Problem.** CC BY-SA and the GPL require the credits and licences to reach the people who use
the app, not only the repo. Today Settings ends with the version and a one-line dictionary
credit; the app's own licence, the fonts and the libraries are not mentioned.

**Proposal.** An About screen reached from Settings: version, the app's licence, a link to
the source code, and the open-source licences (dictionary, word forms, fonts, libraries) with
their full texts, readable offline. Design proposal in the M6 doc.

**Done when.** On the tablet and a phone, Settings → About shows the version, the licence and
the repo link, and every component of the notices file with its licence text.

## B-58 · A README for visitors of the public repo

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M6
- **Origin:** Claude, while preparing the repo to go public (agreed by the PM, 2026-11-29)

**Problem.** The README is written for the project's own workflow (quick start for the test
device, working agreements); a visitor does not learn what the app does, how it looks, how to
install it, or under what terms.

**Proposal.** README with: what HintReader is, screenshots, how to install (APK), how to
build, licence and credits, "pull requests are not accepted at this point; issues and feedback
are welcome", and a line explaining that CLAUDE.md and `docs/milestones/` show how the project
is run.

**Done when.** A visitor can tell from the README what the app is, see it, install it and find
the licence, without opening other docs.

## B-59 · Keep the PM's own books and devices out of the public docs

- **Status:** done · **Type:** tech debt · **Priority:** — · **Milestone:** M6
- **Origin:** Claude, while preparing the repo to go public (agreed by the PM, 2026-11-29)

**Problem.** QA reports list the books in the PM's own library with reading progress (e.g.
`M4-QA.md`, `M5-QA.md`); these become public with the repo.

**Proposal.** Replace them with neutral wording ("the library and positions unchanged").
Device models stay where they explain a fix (realme UI ignores justification). Whether to also
rewrite the git history is a separate PM decision (M6 doc).

**Done when.** `git grep` finds no reading progress or library lists of the PM's books in the
current files (the M3 test book chosen by the PM stays, PM decision 2026-11-29).

## B-60 · Publish releases from GitHub Actions with build provenance

- **Status:** open · **Type:** improvement · **Priority:** — · **Milestone:** —
- **Origin:** PM request (CI publishing, after M6), 2026-11-29

**Problem.** A release APK built on the developer's desktop cannot show that it was built
from the published sources: a visitor has to trust it.

**Proposal.** A workflow on a pushed `v*` tag, in a GitHub environment that needs the owner's
approval and holds the signing key as secrets: build and sign the release APK, record a build
provenance attestation (`actions/attest-build-provenance`; free for public repos), and create
a *draft* release with the APK and its SHA-256. The draft's APK is installed on the tablet
with the usual release checks, then the draft is published, so the tested, attested and
downloaded APKs are the same file. Same signing key as the PM's installs (a separate key would
stop the PM's devices from updating from GitHub); third-party actions pinned; uploading the
key to GitHub needs the PM's explicit approval. Steps go into RELEASE.md.

**Done when.** A release on GitHub was built by the workflow, `gh attestation verify
<apk> -R SergeevPavel/HintReader` succeeds for its APK, and that APK installed over the
previous release on the tablet keeps the library.

