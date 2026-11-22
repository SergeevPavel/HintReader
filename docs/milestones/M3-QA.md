# Milestone #3 — QA report

Device: HUAWEI MatePad 10.4 (Android 10), baseline · Phone: emulator, Medium Phone (Android 17).
Corpus: the M1 corpus plus 10 English classics from Project Gutenberg (`br_en_*`,
`scripts/fetch-corpus.sh`) and the PM's Lord of the Rings (in HintReader Dev only, measured on
the tablet; the file never leaves it). The QA pass (T5) ran on 2026-11-23 in HintReader Dev on
the tablet; the release checks on HintReader 0.3.0 ([RELEASE.md](../RELEASE.md)) followed.

## Results

### Automated

| Check | Result |
|---|---|
| JVM tests (`:fb2`, `:dict`, `:app`), incl. `CorpusTest` and the dictionary's `EnglishCorpusTest` | ✅ 182/182 |
| Device tests (`scripts/device.sh instrumented`): parser and `:dict` logic on Android, the bundled dictionary, word hit testing (incl. a word hyphenated across lines, highlight vs. drawn ink), dictionary sheet, all M2 tests | ✅ 140/140 |
| Lint | ✅ no new warnings (1 old `ObsoleteSdkInt`) |

### Manual (tablet, HintReader Dev, unless noted)

| Area | Result |
|---|---|
| All 10 English classics imported; in each, 5 pages in, three long presses: articles found or nothing (on spaces / between lines); no crashes | ✅ |
| Lord of the Rings: *minutest* → *minute*, *emendations* → *emendation*, *unauthorized*; *Tolkiens* → "No translation found"; Lookup details lists the forms tried | ✅ |
| Highlight on the pressed word, also on strongly justified lines; gone when the sheet closes | ✅ after T4 fix |
| Sheet: half height, long article swiped up and scrolled; Back, swipe down, tap outside close it (Back once, also expanded) | ✅ after T4 fix |
| A press on a margin, between paragraphs, on a footnote mark: nothing; a tap on a mark still opens the footnote | ✅ |
| Long press while the bars are shown; page turns and taps unchanged | ✅ |
| Dark theme: highlight and sheet readable | ✅ |
| Russian book (War and Peace vol. 4): a Russian word → "No translation found" | ✅ |
| Rotation with the sheet open: the sheet stays, no crash (rotation settings restored) | ✅ after F3 |
| Phone (emulator, Medium Phone, 1080×2400): Alice, *curtseying* → *curtsey* | ✅ (see F4) |
| Settings: dictionary credits under the version | ✅ |
| Release 0.3.0 installed over 0.2.1 (HintReader): library and progress unchanged, the PM's book opens at the same page (714 / 2766), contents, page turns, a lookup (release build, R8) in 9 ms, "Version 0.3.0", the PM's settings unchanged, no crashes | ✅ |

## Measurements

### Dictionary coverage — distinct lowercase words with an article

| Corpus | Word tokens | Distinct words | Rare words (≤ 2) |
|---|---|---|---|
| 10 classics (852 k tokens, 24.4 k distinct) | 98.71 % | 96.15 % | 93.79 % |
| Lord of the Rings (530 k tokens, 14.4 k distinct) | 96.01 % | 95.24 % | 92.34 % |

Details and misses: [M3.md](M3.md#t3--result).

### Speed and size

| Measure | Value |
|---|---|
| Lookup in the app (press → result, incl. thread switch), 13 words across the classics | 8–23 ms |
| Lookup alone (`BundledWordLookupTest`, warm) | ~4 ms |
| Installing the dictionary file from the APK (first start after an install/update, in the background) | 60 ms |
| Cold start, War and Peace vol. 4, HintReader Dev, saved pagination: intent → app on screen / → first page | 2.2 s / 3.0 s (M2: 2.2 s / 3.0 s) |
| Dictionary file / its share of the release APK / release APK | 12.0 MB / 8.1 MB / 11.7 MB |

Opening the dictionary in the background at app start does not slow the first page.

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | *his* showed an article for *hi* (Wiktionary: plural of the noun *hi*); likewise *has* → *ha*, *its* → *it*, *does* → *doe*, *rather* → *rathe*. A form that has its own Mueller article now keeps only lemmas the article names ("от say", "гл. to be") or regular inflections of a lemma of ≥ 3 letters | C | Fixed |
| F2 | After an app update, two dictionary instances in one process (the app's background start and a test's) copied the file at once; the second failed ("cannot install"). The install is now synchronized | C | Fixed |
| F3 | Rotating the tablet closed the dictionary sheet (the footnote sheet stays). The sheet now stays; the highlight is dropped (the page is laid out anew) | C | Fixed |
| F4 | On a phone, a word in the lower half of the screen is covered by the sheet, so its highlight is not seen; the sheet's first line names the word ("curtseying → curtsey") | C | → backlog [B-41](../BACKLOG.md#b-41--keep-the-pressed-word-visible-above-the-dictionary-sheet) (PM) |
| F5 | *minutest* opens *minute* at the noun homonym (минута); the adjective (мельчайший) is homonym III at the bottom | PM | → backlog [B-40](../BACKLOG.md#b-40--open-the-article-at-the-homonym-the-word-form-belongs-to) (proposed) |
| F6 | Back from an expanded footnote goes to half height first (the dictionary sheet closes at once) | PM | → backlog [B-39](../BACKLOG.md#b-39--close-an-expanded-footnote-with-one-back) |
| F7 | Leftover ambiguous links for common words: *says* also shows *saith*, *evening* also *even*, *passed* also *passe* | C | Accepted (the word's own article comes first) |

## PM verification checklist

Passed on 2026-11-23 (PM: "I think M3 is done"; milestone approved).
To check on the tablet in HintReader 0.3.0 (findings → patch release 0.3.1 or the backlog):

1. Settings: "Version 0.3.0" and the dictionary credits; theme, font and size as you left them.
2. Your books: same positions and progress; a cold start still feels quick.
3. In an English book (Lord of the Rings): press and hold several words — common ones,
   inflected forms (*went*, *eyes*, *hobbling*), contractions (*don't*, *I'll*), hyphenated
   words. Each shows its article; the word is highlighted; the sheet closes with Back, a swipe
   down or a tap outside.
4. A long article (e.g. *set*, *get*): swipe up, scroll, close.
5. A name or invented word (*Frodo*, *hobbit*): "No translation found".
6. Footnotes, page turns, the bars and the table of contents work as before.
