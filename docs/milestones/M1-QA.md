# Milestone #1 — QA report (T8)

Date: 2026-11-21 · Device: HUAWEI MatePad 10.4 (Android 10) · Build: debug, current `main`.

## Test corpus

`scripts/fetch-corpus.sh` downloads it into `testdata/corpus/` (git-ignored, third-party files).

| File | Source | Size (FB2) | Notes |
|---|---|---|---|
| `br_ru_war_and_peace_1` / `_4` | az.lib.ru | 1.3 / 2.6 MB | large prose, French passages, 73 / 143 chapters |
| `br_ru_chekhov_stories` | az.lib.ru | 1.6 MB | 101 stories, many empty lines, 298 links |
| `br_ru_dead_souls` | az.lib.ru | 1.0 MB | only 3 sections (long chapters) |
| `br_ru_onegin`, `br_ru_pushkin_poems` | az.lib.ru | 0.6 / 1.1 MB | **plain-text edition wrapped in one `<p>`** (see F1) |
| `br_pandoc_*` (6 files) | pandoc test suite | < 1 KB | emphasis, epigraph, meta, notes, poem, titles |

Coverage gaps: az.lib.ru files use only sections, paragraphs, bold/italic, links — no poems,
epigraphs or images; those are covered by the pandoc fixtures, the generated books in the
device tests, and `constructs.fb2`. No unrestricted source of real English FB2 was found
(royallib.com downloads are behind a CAPTCHA).

## Automated checks

| Check | Result |
|---|---|
| JVM unit tests (`:fb2`, `:app`) incl. `CorpusTest` (all corpus books parse and style; **no body text lost**: source vs styled character counts equal) | ✅ |
| Device tests (`scripts/device.sh instrumented`): parser on Android's XML parser, DAO, 11 pagination invariants, reading position | ✅ 54/54 |

## Manual QA on the tablet

| Area | Result |
|---|---|
| Import `.fb2` and `.fb2.zip` (all corpus books) | ✅ |
| Every corpus book opens; swipe forward/back; footer chapter + `X / N` | ✅ no crashes |
| Russian text: Cyrillic, French accents, justification, hyphenation | ✅ |
| Poem, epigraph, notes (pandoc fixtures) | ✅ render as designed |
| Reading position restored after app restart / reinstall | ✅ (War and Peace reopened at the last page read) |
| Rotation keeps the position | ✅ (T6) |
| Large book (17 MB generated) | ✅ opens in ~8 s; 45 MB Java heap (limit 384 MB) |
| Broken file, duplicate import | ✅ (T2/T3) |
| Phone smoke check (emulator, Medium Phone, Android 17) | ✅ library, War and Peace (883 pages), Onegin stanzas; no crashes |

### Pagination time on real books (tablet)

| Book | Characters | Pages | Paginate |
|---|---|---|---|
| War and Peace vol. 1 (1.3 MB) | 609 K | 540 | 2.2 s |
| War and Peace vol. 4 (2.6 MB) | 1.09 M | 1045 | 3.8 s |
| Chekhov stories | 672 K | 855 | 2.9 s |
| Dead Souls | 480 K | 381 | 1.7 s |

Target "< 3 s for 1 MB" is met; the largest volume takes ~4 s. Investigation (see
ARCHITECTURE.md): the cost is high-quality line breaking with hyphenation, and Android 10's text
engine does not scale beyond 2 threads. The fast mode (`BREAK_STRATEGY_SIMPLE`, ~3× faster) does
**not hyphenate** on this device and leaves wide gaps in justified Russian text, so it was rejected.

## Findings

| # | Finding | Kind | Status |
|---|---|---|---|
| F1 | Plain-text editions wrapped in one `<p>` (lib.ru; here Pushkin) showed verse as one wall of text | Robustness | ✅ Fixed (PM: critical): such paragraphs are rebuilt into paragraphs and poem stanzas (`Preformatted`, 4 tests). Onegin: 1 paragraph → 6265 verses + 346 paragraphs |
| F2 | Opening a very large book takes 3–4 s (8 s for a 17 MB book) | Performance | PM: moved to M2 |
| F3 | After rotating to portrait via settings commands the status bar stays visible | Known issue (T6) | PM to check with a physical rotation |
| F4 | Source artefacts in az.lib.ru books: editorial front matter | Source content | None (footnote numbers: see F9) |
| F5 | Main-body title gets its own page before chapter 1 (also the cover) | By design (FBReader-like) | PM: keep |
| F6 | Phone width: short justified lines (front matter) stretch widely; long verses wrap without hanging indent | Layout on narrow screens | PM: moved to M2 |
| F7 | Dark reading colours could not be checked on the tablet (it ignores `cmd uimode`) | Test gap | PM checklist |

## PM verification round 1 (2026-11-21) — open, must be fixed before the M1 quality gate

| # | Finding (PM) | First hypothesis (to verify) |
|---|---|---|
| F8 | Unexpected `amp;` text in some English books | Double-escaped entities in the source (`&amp;amp;`, `&amp;nbsp;`) or an entity-handling difference in Android's XML parser; need a sample (which book / passage) |
| F9 | Strange numbers after some names in War and Peace | Footnote reference numbers stored as plain digits glued to words (`Charmant,61`) in the az.lib.ru file; the notes text is elsewhere. Options: render them as superscript note marks, or hide them |
| F11 | Saved reading positions are block indices in the styled book: app updates that change how a book is split into blocks (e.g. the T9 fix dropping empty lines in titles) shift saved positions | Found by Claude. Store a position that survives styling changes (e.g. offset in the book's text, plus a short text fingerprint to re-anchor) — proposal, needs PM priority |
| F10 | Unexpected line breaks in «Рассказы и юморески 1885-1886» (Chekhov) | Possibly the new preformatted-paragraph recovery (F1) splitting paragraphs that contain line breaks, or `<empty-line/>`s / line breaks in the source; compare against the source |

## PM feedback round 1 (2026-11-21) — done

| Feedback | Change |
|---|---|
| New lines (F1) are critical | Preformatted paragraphs rebuilt (see F1) |
| Gap between paragraphs smaller than between lines | Android adds no line spacing after a paragraph's last line; paragraphs now get 0.5 em space before (Lingva-like) |
| `--` looks weird; check similar apps | Readers (KOReader/CoolReader) show it as is; the usual fix is a converter's "smarten punctuation" (Calibre). We do it at display time: stand-alone `--`/`---` → em dash `—`, bound to the previous word with a no-break space so a line never starts with a dash |
| Fine-tune visuals, Lingva as reference | Line spacing 1.15 → 1.35; reading colours: soft grey `#CDCDCD` on `#121212` (dark), `#262626` on warm paper `#FAF7F0` (light); dimmer footer |
| Font slightly smaller | 20 sp → 18 sp |

Also fixed during this round: the last reading-position write could be overtaken by an older one on
a parallel dispatcher (found by `ReadingPositionTest`); `device.sh` foreground detection on newer Android.

## PM verification checklist

1. Import an `.fb2` and an `.fb2.zip` from the device (your own books); title, author, cover appear.
2. Open a book; swipe through pages; check typography (titles, poems, epigraphs, italics).
3. Footer shows chapter and `X / N`; `N` stays the same while reading.
4. Leave the book, close the app (swipe away from recents), reopen: same page.
5. Rotate the tablet physically while reading: same place; check the status bar (F3).
5a. Switch the tablet to dark mode and open a book: check the reading colours (F7).
6. Long-press → delete a book; import a broken file and a duplicate.
7. Check round-1 changes: line breaks in poetry books, paragraph spacing, dashes, font size, look.
8. Decide F5 and whether F2/F6 go to M2.
