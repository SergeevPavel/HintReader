# Backlog

Work not done yet. Read the index, then only the item you need: each item is a
`## B-<n> · <title>` section with the same fields.

Statuses: `proposed` (suggested, not yet agreed by the PM) · `open` (agreed) · `planned`
(assigned to a milestone) · `in progress` · `done` · `won't do`. Priority is set by the PM when
a milestone is planned. When a milestone is completed, its `done` items are removed (the
milestone doc keeps what was done).

IDs are never reused. **Next free ID: B-49.**

## Index

| ID | Title | Type | Status | Priority |
|---|---|---|---|---|
| B-5 | Nested levels in the table of contents | feature | open | — |
| B-6 | "Back to page N" after a table-of-contents jump | feature | open | — |
| B-16 | Bookmarks | feature | open | — |
| B-22 | Turn pages by tapping the page edges | feature | open | — |
| B-23 | Search and sort in the library | feature | open | — |
| B-24 | Reopen books without parsing the file again | improvement | open | — |
| B-25 | Show preparation progress instead of "…" in the footer | improvement | done | — |
| B-26 | Choose among several reading colour schemes for each theme | feature | open | — |
| B-27 | Read with fonts installed on the device | feature | open | — |
| B-29 | Chapter hierarchy from titles in flat books | improvement | open | — |
| B-30 | Show the page live while dragging the progress slider | improvement | open | — |
| B-31 | Start the app faster | improvement | done | — |
| B-33 | Adjust screen brightness from the reader | feature | open | — |
| B-34 | Close the reading settings sheet without a ✕ button | improvement | done | — |
| B-38 | Wiktionary translations for words Mueller lacks | improvement | open | — |
| B-39 | Close an expanded footnote with one Back | improvement | done | — |
| B-40 | Open the article at the homonym the word form belongs to | improvement | done | — |
| B-41 | Keep the pressed word visible above the dictionary sheet | improvement | done | — |
| B-42 | Vocabulary list of looked-up words | feature | open | — |
| B-43 | Hear how a word is pronounced | feature | open | — |
| B-44 | Translate phrasal verbs and fixed expressions | feature | open | — |
| B-45 | Show how common a looked-up word is | feature | open | — |
| B-46 | Give the reader a look of its own | improvement | open | — |
| B-47 | Ask an AI model with the reader's own key | feature | open | — |
| B-48 | Highlight exactly the pressed word | bug | done | — |

---

## B-5 · Nested levels in the table of contents

- **Status:** open · **Type:** feature · **Priority:** — · **Milestone:** —
- **Origin:** M1 T9 PM decision (top level only in M1), 2026-11-21

**Problem.** The table of contents shows top-level chapters only; parts → chapters structures
lose the chapter level.

**Proposal.** Show nested levels indented (possibly collapsible).

**Note.** None of the books on the PM's tablet is nested (War and Peace, Chekhov, HPMOR: every
entry on one level), so this changes nothing visible for them. See also B-29.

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

## B-25 · Show preparation progress instead of "…" in the footer

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M4
- **Origin:** PM request (after M2 T3), 2026-11-21

**Problem.** On the first open of a book (no saved pagination), the footer shows "…" instead
of the page number for 1–4 s while the book is being paginated in the background. The reader
cannot tell how long it will take.

**Proposal.** In place of "…", a small progress indicator of the background pagination (e.g.
a thin ring or a short bar with "34 %", in the footer's dim colour), replaced by `X / N` when
done. The paginator has to report progress per laid-out chunk (it does not now). It shows how far
the pages are prepared, not how far the reader is in the book.

**Done when.** On the tablet, the first open of War and Peace vol. 4 without a saved
pagination shows the indicator growing in the footer and then `X / N`; no "…" appears.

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

**Done when.** War and Peace vol. 4 shows Том → Часть → chapters with page numbers; Chekhov,
HPMOR and the other corpus books keep their flat lists.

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

## B-31 · Start the app faster

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M4
- **Origin:** PM request, 2026-11-22

**Problem.** The PM saw cold starts of more than 5 s on a debug build (2.2 s to the first frame
there). The release build shows its first screen 0.22–0.25 s after a cold start when opening a
book ([M2-QA.md](milestones/M2-QA.md)); the start into a usable library has not been measured.

**Proposal.** Measure the release build's cold start to a usable library (`am start -W`,
`Displayed` in logcat, a trace of the main thread). If it misses the target, fix what the trace
shows (work on the main thread during `Application`/first composition, database or library
loading, cover decoding) and add a baseline profile for startup.

**Done when.** Cold start to a usable library takes < 1.5 s on the tablet in the build the PM
reads with, measured as the median of 5 runs and recorded in the milestone QA doc.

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

## B-34 · Close the reading settings sheet without a ✕ button

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M4
- **Origin:** PM request, 2026-11-22

**Problem.** The reading settings sheet has a ✕ button in its header. It is redundant: the
sheet always closes with a swipe down (or a tap outside), and the button takes space in the
header.

**Proposal.** Remove the ✕ from `ReadingSettingsSheet`; keep the title, swipe down, tap outside
and Back. Revisits the M2 reading-settings mockup ("drag down or ✕ to close"). The footnote
sheet already works this way.

**Done when.** On the tablet the reading settings sheet shows no ✕ and closes by swipe down,
tap outside and Back.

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

## B-39 · Close an expanded footnote with one Back

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M4
- **Origin:** PM request during M3 T4, 2026-11-23

**Problem.** When a long footnote has been swiped up to full height, the first Back only
shrinks it to half height; a second Back closes it. When the note fits at half height but has
become "expanded", the first Back seems to do nothing at all. The dictionary sheet closes with
one Back (M3 T4).

**Proposal.** Give `NoteSheet` the dictionary sheet's own `BackHandler`: Back always hides the
sheet. Revisits the M2 footnote sheet behaviour (Material's default).

**Done when.** On the tablet a long footnote swiped up to full height closes with one Back;
a short note too; swipe down and tap outside still close it.

## B-40 · Open the article at the homonym the word form belongs to

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M4
- **Origin:** PM question during M3 T4 (*minutest* → *minute*), Claude, 2026-11-23 (agreed by the PM, 2026-11-28)

**Problem.** A pressed inflected form reaches the right headword but the article starts with
the wrong homonym. *minutest* (superlative of the adjective *minute* [maɪˈnjuːt], "мельчайший")
opens Mueller's *minute* at I [ˈmɪnɪt] "минута"; the adjective is homonym III at the bottom of a
long article, so the reader has to scroll past unrelated meanings.

**Proposal.** Keep the part of speech implied by the Wiktionary form tags in the forms table
(comparative/superlative → adjective, past/participle → verb, plural → noun) and pass it with
the candidate; the sheet scrolls to (or shows first) the homonym / part-of-speech block with that
label (`_a.`, `_v.`, `_n.`) and marks it. Needs a data rebuild (forms table column) and
`ArticleText` blocks tagged with their part of speech by `MuellerFormatter`.

**Done when.** On the tablet *minutest* opens with "III [maɪˈnju:t] a. мелкий, мельчайший" in
view; *went* still shows *go*'s verb; words reached without a form tag behave as today.

## B-41 · Keep the pressed word visible above the dictionary sheet

- **Status:** done · **Type:** improvement · **Priority:** — · **Milestone:** M4
- **Origin:** M3 QA finding F4, 2026-11-23

**Problem.** A word in the lower half of the page is covered by the dictionary sheet (half
height), so its highlight is not seen and the sentence around it cannot be read while the
article is open; most visible on a phone. The sheet's first line names the word.

**Proposal.** When the highlighted word would end up under the sheet, open the sheet lower
(only as high as the space below the word allows, with a minimum height) or shift the page
content up while the sheet is open; options to be tried on the tablet and a phone.

**Done when.** On the tablet and a phone, pressing a word in the bottom third of the page opens
the article with the highlighted word and its line still visible.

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

## B-48 · Highlight exactly the pressed word

- **Status:** done · **Type:** bug · **Priority:** — · **Milestone:** M4
- **Origin:** PM report, 2026-11-28

**Problem.** The highlight of the selected word is sometimes shifted off the word (covering part
of it or of a neighbour), especially when italic text comes before it on the line.

**Proposal.** Compute the highlight bounds from the laid-out text with the actual styles of
every run on the line (italic glyphs differ in advance width from regular ones), not from
offsets measured in a single style.

**Done when.** On the tablet, words pressed right after italic text (and after bold or other
styled runs) are highlighted exactly over their glyphs; a test covers a line mixing italic and
regular text.
