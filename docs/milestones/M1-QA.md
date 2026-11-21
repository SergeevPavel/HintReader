# Milestone #1 — QA report

Device: HUAWEI MatePad 10.4 (Android 10), baseline · Phone smoke check: emulator, Medium Phone
(Android 17) · Started 2026-11-21 (T8), updated with each verification round.

## Test corpus

Downloaded by `scripts/fetch-corpus.sh` into `testdata/corpus/` (git-ignored, third-party files).

| File | Source | FB2 size | Notes |
|---|---|---|---|
| `br_ru_war_and_peace_1` / `_4` | az.lib.ru | 1.3 / 2.6 MB | large prose, French passages, 73 / 143 chapters |
| `br_ru_chekhov_stories` | az.lib.ru | 1.6 MB | 101 stories, many empty lines, 298 links. **Probably malformed:** 98 story sections are titled "Примечания" (the real title is the bold first paragraph); printed as converted line by line (M1 F10) |
| `br_ru_dead_souls` | az.lib.ru | 1.0 MB | only 3 sections (long chapters) |
| `br_ru_onegin`, `br_ru_pushkin_poems` | az.lib.ru | 0.6 / 1.1 MB | plain-text edition wrapped in one `<p>` (F1) |
| `br_pandoc_*` (6 files) | pandoc test suite | < 1 KB | emphasis, epigraph, meta, notes, poem, titles |

Coverage gaps: az.lib.ru books use only sections, paragraphs, bold/italic and links. Poems,
epigraphs and images are covered by the pandoc fixtures, `constructs.fb2` and the generated books
of the device tests. No unrestricted source of real English FB2 was found (royallib.com
downloads are behind a CAPTCHA); English is covered by the PM's own books.

## Results

### Automated

| Check | Result |
|---|---|
| JVM tests (`:fb2`, `:app`), incl. `CorpusTest`: every corpus book parses and styles; no body text lost (source vs styled character counts) | ✅ |
| Device tests (`scripts/device.sh instrumented`): parser on Android's XML parser, DAO, 11 pagination invariants, reading position, TOC jump | ✅ 66/66 |

### Manual (tablet unless noted)

| Area | Result |
|---|---|
| Import `.fb2` / `.fb2.zip` (all corpus books), broken file, duplicate | ✅ |
| Every corpus book opens; swipe forward/back; footer chapter + `X / N` | ✅ no crashes |
| Russian text: Cyrillic, French accents, justification, hyphenation, em dashes | ✅ |
| Poem, epigraph, notes (pandoc fixtures); Onegin stanzas after F1 | ✅ |
| Reading position after app restart and reinstall | ✅ |
| Rotation keeps the position (portrait p. 7 → landscape p. 7 → portrait p. 7) | ✅ |
| Table of contents: open, current chapter, jump, empty TOC, Back | ✅ |
| Large book (17 MB generated): opens, 45 MB Java heap (limit 384 MB) | ✅ |
| Phone (emulator): library, War and Peace, Onegin | ✅ |

### Performance (tablet)

| Book | Characters | Pages | Parse + style | Paginate |
|---|---|---|---|---|
| War and Peace vol. 1 | 609 K | 540 | 0.1 s | 2.2 s |
| War and Peace vol. 4 | 1.09 M | 1045 | 0.2 s | 3.8 s |
| Chekhov stories | 661 K | 626 | 0.1 s | 2.6 s |
| Dead Souls | 480 K | 381 | < 0.1 s | 1.7 s |
| Generated, 17 M chars (~8× War and Peace) | 17 M | 10 000 | 0.9 s | 7.1 s |

Target "< 3 s for 1 MB of text" is met. The cost is high-quality line breaking with
hyphenation; Android 10's text engine does not scale beyond 2 threads; the faster
`BREAK_STRATEGY_SIMPLE` does not hyphenate on this device (see [ARCHITECTURE.md](../ARCHITECTURE.md)).

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | Plain-text editions wrapped in one `<p>` (lib.ru) showed verse as one wall of text | C | ✅ Fixed: rebuilt into paragraphs and poem stanzas (Onegin: 1 paragraph → 6265 verses) |
| F2 | Opening a very large book takes 3–4 s (7 s for 17 MB) | C | → backlog [B-1](../BACKLOG.md#b-1--open-large-books-faster) |
| F3 | After rotating to portrait via settings commands the status bar stays visible | C | ✅ PM verification passed |
| F4 | az.lib.ru books contain editorial front matter | C | Source content, no action |
| F5 | Book title page before chapter 1 (also the cover) | C | By design, kept (PM) |
| F6 | Phone width: short justified lines stretch; long verses wrap without hanging indent | C | → backlog [B-4](../BACKLOG.md#b-4--phone-width-layout-polish) |
| F7 | Dark reading colours not checked (the tablet ignores `cmd uimode`) | C | ✅ PM verification passed |
| F8 | Unexpected `amp;` text in some English books ("REGISTRY OF MISDEEDS amp; REDRESS", King) | PM | ✅ Fixed. Cause: the source file itself contains `amp;` without `&` (a converter bug; the file has no entities). Typography now repairs stand-alone `amp;` `quot;` `apos;` `lt;` `gt;` `nbsp;` (not inside words). Verified on the PM's book: 0 left |
| F9 | Strange numbers after French phrases in War and Peace | PM | ✅ Fixed. Cause: footnotes kept as plain text — reference digits glued to words (`Charmant,61`), notes as a last "Примечания" section (`61 Прелестно,`). The parser now links them (`PlainFootnotes`): references → note links shown as superscript marks; note paragraphs get ids. Matching follows reading order and the notes' own numbers (vol. 4 starts at 879). Linked: vol. 1 393/393, vol. 4 252/252; no false links in other books. Also: leading NBSPs (lib.ru paragraph indent) are trimmed |
| F10 | Unexpected line breaks in «Рассказы и юморески 1885-1886» (Chekhov) | PM | ✅ Fixed. Cause: the source was converted line by line — every printed line is a `<p>`, real paragraphs are separated by `<empty-line/>` (82 % of adjacent paragraph pairs split mid-sentence; ~0 % in other books). The parser re-joins such books (`LineSplitParagraphs`): 13 416 fragments → 4 440 paragraphs, no text lost. Side effects: saved positions in this book moved (F11); the footer shows the previous story's "Примечания" (F12) |
| F12 | Footer shows a wrong chapter name in Chekhov ("Примечания" inside a story): story titles in this file are bold paragraphs, not titles, so the last real title is the previous story's notes | C/PM | → backlog [B-3](../BACKLOG.md#b-3--correct-chapter-name-in-the-footer-for-bold-paragraph-titles) |
| F11 | Saved positions are block indices: app updates changing how books split into blocks shift them | C | → backlog [B-2](../BACKLOG.md#b-2--stable-reading-positions-across-app-updates) |

## PM feedback applied

| Round | Feedback | Change |
|---|---|---|
| 1 | Line breaks are critical | F1 fixed |
| 1 | Paragraph gap smaller than line gap | Android adds no line spacing after a paragraph's last line; paragraphs get 0.5 em space before |
| 1 | `--` looks weird; check similar apps | Other readers show it as is; e-book converters replace it. We replace at display time: stand-alone `--`/`---` → `—`, bound to the previous word so a line never starts with a dash |
| 1 | Fine-tune the look, per the PM's reference app | Line spacing 1.15 → 1.35; reading colours `#CDCDCD` on `#121212` (dark), `#262626` on `#FAF7F0` (light); dimmer footer |
| 1 | Font slightly smaller | 20 sp → 18 sp |

## PM verification checklist

Passed on 2026-11-21 (PM).


1. Import an `.fb2` and an `.fb2.zip` from the device; title, author, cover appear.
2. Open a book; swipe through pages; check typography (titles, poems, epigraphs, italics, dashes).
3. Footer shows chapter and `X / N`; `N` stays the same while reading.
4. Close the app (swipe away from recents), reopen the book: same page.
5. Rotate the tablet physically while reading: same place; check the status bar (F3).
6. Switch the tablet to dark mode and open a book: check the reading colours (F7).
7. Table of contents: open from ☰, current chapter highlighted, jump to a chapter.
8. Long-press → delete a book; import a broken file and a duplicate.
9. Re-check F8–F10 after their fixes.
