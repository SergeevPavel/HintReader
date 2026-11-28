# Milestone #4 — QA report

Device: HUAWEI MatePad 10.4 (Android 10), baseline · Phone: emulator, Medium Phone (Android 17).
Measurements taken during the tasks are recorded here too. The QA pass (T8) ran on 2026-11-28
in HintReader Dev on the tablet and the phone emulator; the release checks on HintReader 0.4.0
([RELEASE.md](../RELEASE.md)) followed.

## Results

### Automated

| Check | Result |
|---|---|
| JVM tests: `:fb2` 46, `:dict` 63 (incl. the bundled dictionary and the English corpus), `:app` 93 (incl. `CorpusTest`) | ✅ 202/202 |
| Device tests (`scripts/device.sh instrumented`): all earlier ones, plus one Back closes a footnote (short and expanded), pagination progress, the highlight against the drawn ink on mixed italic/bold lines in all four fonts and its height, *minutest* / *leaves* on the bundled data, the `:dict` part-of-speech tests on Android | ✅ 159/159 |
| Lint | ✅ no new warnings (the old `ObsoleteSdkInt`; `AndroidGradlePluginVersion`: a newer AGP exists) after F2 |

### Manual (tablet, HintReader Dev, unless noted)

| Area | Result |
|---|---|
| T1: a long footnote swiped up to full height closes with one Back; a short one too; swipe down and tap outside still close it | ✅ |
| T2: reading settings sheet without ✕; Back, tap outside and swipe down close it | ✅ |
| T3: first open of War and Peace vol. 4 after an install: a ring fills in the footer (and the bottom bar) for ~3.9 s, then `625 / 1076` | ✅ |
| T4: a word in the bottom third (*and*, *led*, *crowded*): the page moves up, the word and its line stay above the sheet, the page returns on Back; a word in the upper half leaves the page in place; page turns afterwards | ✅ |
| T4 on the phone: *curtseying* at 71 % of the height stays visible above the sheet | ✅ |
| T5: *led* → lead II "2. v. (led)" marked and scrolled to; *crowded* → crowd "2. v." marked, short article scrolled to it at half height (after F4); *cried* → cry "2. v."; a word without a single part of speech opens at the top | ✅ after F4 |
| T5 on the phone: *curtseying* → curtsey, the whole short article in view, "2. v." marked, no scroll | ✅ after F3 |
| T7: PT Serif, words after italic text highlighted exactly (*me* after *hated*); the box fits the letters, no band under the line | ✅ after F5 |
| Dark theme: highlight, page shift and the marking bar readable | ✅ (theme restored to Light) |
| Rotation with the sheet open over a moved page: the sheet stays with its marked block, the page is laid out anew without the highlight (as in M3); no crash | ✅ (auto-rotate restored) |
| Release 0.4.0 installed over 0.3.0 (HintReader, code 5): library, covers and progress unchanged (The Hobbit 9 %, HPMOR 24 %, Lord of the Rings 1 %, War and Peace 1 0 %), no crashes, left at the library. Opening your book in HintReader was left to the PM (checklist 2–8) | ✅ |

## Measurements

### Cold start to a usable library (T6, B-31)

HintReader 0.3.0 (release, the PM's build) on the tablet, process not running, launched from
the home screen with `am start -W` (with the PM's permission; the app opens at the library, so
nothing in it changes).

| Run | 1 | 2 | 3 | 4 | 5 | Median |
|---|---|---|---|---|---|---|
| Intent → first frame (`TotalTime`, LaunchState COLD) | 271 ms | 183 ms | 183 ms | 180 ms | 186 ms | **183 ms** |

A screenshot taken right after a sixth cold start (189 ms to the first frame; the screenshot
itself takes ~0.3 s) shows the library complete, covers included: a usable library in < 0.5 s.
Target < 1.5 s: met, no change needed. The slow starts the PM saw were the debug build
(2.2 s to the first frame, [M2-QA.md](M2-QA.md)).

### Pagination (T3)

Laying out text is 98–99 % of a whole-book pagination on the tablet (`PaginatorPerfTest`:
523 of 534 ms for 0.7 M chars, 1307 of 1314 ms for 2.1 M), so the progress ring counts it as
98 %.

### Dictionary (T5, F1)

| Measure | Value |
|---|---|
| Dictionary file (data version 2) / share of the release APK | 12.7 MB / 8.2 MB (M3: 12.3 MB / 8.1 MB) |
| Form → lemma links / articles | 95,865 / 54,814 (M3: 95,848 / 54,814; +17 from F1) |
| Lookup in the app (press → result), dev build | 20–36 ms |

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | `BundledDictionaryTest.formsTableHasNoNoiseForCommonWords` had failed since M3's QA fix (`c36269c`): *leaves* showed only *leaf*, not *leave*, because a form that has its own Mueller article kept only the lemmas the article names ("_pl. от leaf") | C | Fixed (PM: fix in M4): an unnamed link is kept when it brings a verb and the named lemmas have none — 17 links back (*leaves* → *leave*, *lives* → *live*, *imagines* → *imagine*, *bases* → *base*, *analyses* → *analyse*, …; rare verbs among them: *hooves* → *hoove*, *wives* → *wive*); *does* → *doe*, *singing* → *singe*, *lying* → *lye* stay out |
| F2 | Lint `ConfigurationScreenWidthHeight`: the dictionary sheet read the screen height from the configuration | C | Fixed: the window's height |
| F3 | Phone: *curtseying* scrolled curtsey's tiny article so far that the headword and the noun left the sheet and empty space filled it | C | Fixed: a marked block already in view at half height is not scrolled to |
| F4 | A short article with a marked block opened the sheet at full height, covering a pressed word in the lower half | PM | Fixed: empty space after the article lets it scroll in a half-height sheet |
| F5 | The highlight took in the line spacing under the word | PM | Fixed: the box spans the font's ascent to descent |

## PM verification checklist

To check on the tablet in HintReader 0.4.0 (findings → patch release 0.4.1 or the backlog):

1. Settings: "Version 0.4.0"; theme, font and size as you left them.
2. Your books: same positions and progress.
3. A footnote: swipe it up to full height, one Back closes it.
4. Reading settings (⚙ in the reader): no ✕; it closes with Back, a swipe down or a tap outside.
5. A book you have not opened in 0.4.0 yet: the footer shows a filling ring instead of "…"
   until the page numbers appear (the first open of every book after the update paginates
   anew).
6. In an English book, press and hold a word in the lower third of the page: the page moves up
   and the word stays visible above the article; Back puts the page back.
7. Inflected forms whose article starts with another part of speech (*looked*, *ran*,
   *tried*, *led*, *crowded*): the article opens at the verb, marked with a bar on the left.
   Words like *minutest* open at the adjective homonym.
8. The highlight sits exactly on the word and fits its letters, also in PT Serif after italic
   text.
9. *leaves* (as in "she leaves") shows *leaf* and *leave*.
