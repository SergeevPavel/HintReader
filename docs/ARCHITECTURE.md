# Architecture

## Modules

| Module | Type | Responsibility |
|---|---|---|
| `:fb2` | Pure Kotlin/JVM library | FB2 parsing (`PullFb2Parser`) into an immutable document model (`Fb2Book`). No Android dependencies → fast JVM unit tests. |
| `:dict` | Pure Kotlin/JVM library | Word lookup behind interfaces (`WordLookup`, `WordNormalizer`, `Dictionary`, `DictionaryStore`): English normalisation, Mueller's articles, the dictionary file format. No Android dependencies. |
| `:dictbuilder` | JVM tool, run by hand | Builds the dictionary file from the downloaded sources (`scripts/build-dictionary.sh`). Not part of the app. |
| `:app` | Android application | Library (storage, import, UI), styling, pagination, reader UI. |

App name **HintReader**, application ID and code packages `com.hintreader.*`. Debug builds are a
separate app, HintReader Dev (see *Development app* below).

`:app` packages: `data` (Room: `AppDatabase`, `BookEntity`, `BookDao`), `library`
(`BookLibrary` — Android-free import/delete/details logic, JVM-tested; `LibraryRepository` —
Android wrapper), `reader/style` (`BlockStyler`, `Stylesheet`, `LayoutBlock` — Android-free,
JVM-tested), `reader/layout` (`TextLayoutFactory`, `Paginator`, `PageRenderer`, `Pagination`,
`PaginationCache` — tested on device), `reader/position` (`BookPosition`, `PositionIndex`),
`ui/*` (screens + ViewModels), `settings` (`Settings`: DataStore), `AppContainer` (manual
dependency injection), `dictionary` (`BundledWordLookup`: the bundled dictionary file on
Android's SQLite), `debug` (debug-build-only tooling in `app/src/debug`).

## Components

```
┌──────────────────────────── :app (Android) ─────────────────────────────┐
│  ui/library   LibraryScreen ── LibraryViewModel ──┐                     │
│  ui/reader    ReaderScreen  ── ReaderViewModel ───┤                     │
│                    │  draws Page                  ▼                     │
│  reader/layout  Paginator (StaticLayout) ◄── LibraryRepository ── Room  │
│                    ▲                              │  (books, positions) │
│  reader/style   BlockStyler (FB2 → styled text)   │  app-private files  │
│  dictionary     BundledWordLookup (SQLite): the reader's WordLookup     │
└────────────────────┼──────────────────────────────┼──────────┼──────────┘
                     │                              │          │
     ┌───────────────┴──── :fb2 (pure Kotlin/JVM) ──┐  ┌───────┴── :dict (pure Kotlin/JVM) ──┐
     │  PullFb2Parser → Fb2Book (document model)    │  │  DictionaryLookup: EnglishNormalizer │
     └──────────────────────────────────────────────┘  │  + MuellerDictionary over a store    │
                                                       └──────────────────────────────────────┘
```

Data flow when reading: file → `PullFb2Parser` → `Fb2Book` → `BlockStyler` → styled
`LayoutBlock`s → `Paginator` (page size, text paint) → `Page`s → drawn by `ReaderScreen`.

Looking up a word: long press → `PageRenderer.wordAt` (word under the finger) →
`ReaderViewModel` → `WordLookup.lookup` (normaliser candidates → dictionary articles as
`ArticleText`) → `DictionarySheet`.

## Decisions

### Platform and app

| Area | Decision | Why |
|---|---|---|
| Platform | minSdk 26, targetSdk 37, compileSdk 37.2 (AndroidX/Compose require the 37.1+ platform; AGP downloads it); no Google Play services | Justified text needs API 26; the baseline device (Huawei) has no GMS |
| UI | Jetpack Compose + Material 3, single Activity, Navigation-Compose | Modern standard, fast iteration |
| Dependency injection | Manual `AppContainer` in the `Application` | Small app; no DI framework needed |
| Threading | Coroutines; parsing and pagination off the main thread | Large books (3–5 MB) must not block the UI |
| Settings | Jetpack DataStore (preferences), one `Settings` class exposing flows; theme = Light / Dark / System (default). `MainActivity` reads the theme before the first frame, provides `LocalDarkTheme` and sets the system bar style from it | No Play services needed; reading the tiny file synchronously once avoids a flash of the wrong theme; screens and the reader's page colours follow the app theme, not the device's |
| Release build | `release`: R8 + resource shrinking, not debuggable, version `0.<milestone>.<patch>` shown in Settings and About (from `PackageInfo`; BuildConfig is off). Signed with a key kept outside the repo; process, versions and signing: [RELEASE.md](RELEASE.md) | No store publishing; the release opens a book ~2× faster than a debug build |
| Licence | Code and docs GPL-3.0-or-later ([LICENSE](../LICENSE)); bundled data, fonts and libraries keep their own licences, listed in [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md). The licence texts the app must show are in `assets/licences` (GPL 3.0, GPL 2.0, CC BY-SA 4.0, Apache 2.0) and `assets/fonts` (OFL) | Copyleft keeps forks open; the GPL-2.0-only dictionary stays a separate work read as data, so it does not restrict the code's licence; the texts ship offline because the licences require them to reach the user |
| Development app | The `debug` build is "HintReader Dev": `applicationIdSuffix .dev`, `versionNameSuffix -dev`, its own label and icon ground (`app/src/debug/res`), its own data | Development and tests never touch the PM's library |
| Database | Room. The release app migrates every schema change (`MIGRATION_1_2`, `MIGRATION_2_3`); schemas are exported to `app/schemas/` for migration tests. A debuggable app adds `fallbackToDestructiveMigration(dropAllTables = true)` (detected at runtime via `FLAG_DEBUGGABLE`), which also covers downgrades | The PM's library must survive updates; the dev app may lose its test library. `fallbackToDestructiveMigrationOnDowngrade` must not be added: it switches "migration required" back on |
| App icon | Adaptive icon as vector drawables only (`mipmap-anydpi-v26`, minSdk 26: no PNG fallbacks): background, foreground (book lifted 2.5 units for optical centring) and a monochrome layer for themed icons where each page is one even-odd path with its lines as holes (shapes drawn in transparent paint over opaque ones would not cut) | Sharp at every size and density; themed icons keep the text lines visible |
| Opening a book by id | `MainActivity` (singleTop) accepts `--el bookId <id>`; the reader records `lastOpenedAt` itself | Device tests open books without tapping list rows; any entry point updates the library order |

### Parsing and styling

| Area | Decision | Why |
|---|---|---|
| FB2 parsing | Own streaming parser on `XmlPullParser` in pure-JVM `:fb2` | No well-maintained FB2 library; JVM module allows fast unit tests. `XmlPullParser` is built into Android (kxml2 in tests) and detects encoding from the XML declaration |
| Parser testing | The same test suite runs on the JVM (kxml2) and on the device (Android's parser) | The two XmlPullParser implementations can differ |
| Document model | Immutable sealed-class tree (`Block` / `Inline`) | Decouples parsing from layout; easy to test |
| Parse modes | `Fb2ParseOptions`: full parse, metadata only (skip bodies, decode only the cover), description only (book details) | Import and details must be fast for large books |
| Zipped books | `Fb2Input.unwrap` detects ZIP by signature and streams the first `*.fb2` entry; the parser applies it automatically | Callers handle `.fb2` and `.fb2.zip` the same way |
| Unknown markup | Unknown blocks skipped, unknown inline tags keep their content; stray text, loose verses and content outside sections accepted; HTML entities resolved | Real-world FB2 files are often non-conforming; never fail on them |
| Repairing real-world files | In the parser/styler, never by editing the stored file: preformatted plain-text paragraphs rebuilt (`Preformatted`), plain-text footnotes linked (`PlainFootnotes`), line-by-line conversions re-joined into paragraphs (`LineSplitParagraphs`), typography (below) | Common in lib.ru-style sources |
| Typography | At display time (styler): stand-alone `--`/`---` → em dash bound to the previous word with NBSP (no line starts with a dash; dialogue dashes are *not* bound to the next word — justification stretched that unit); lost-`&` entities repaired. Plain loops and trigger-character checks, not regexes on every paragraph | Reversible, files untouched; regexes took ~80 % of styling time |
| Styling | `BlockStyler` flattens the FB2 tree into `LayoutBlock`s (text + spans, image, spacer) with resolved styles; container indents/italics accumulate; lengths in `em`. `StyledBook.notesStart` marks where the notes bodies begin | Pure Kotlin, testable without a device; the paginator gets a flat list |
| Reading order | Cover (own page) → main body → notes bodies (new page); each top-level section starts a page; tables as plain cells | Conventional e-reader order; no text is lost |
| Placeholder section titles | When 3+ sibling sections share a title and a section starts with a short all-bold paragraph, that paragraph names the chapter in the TOC and footer; the page is unchanged | Some converters title every section alike (az.lib.ru Chekhov: "Примечания"); the real title is the bold first paragraph |

### Dictionary

| Area | Decision | Why |
|---|---|---|
| Boundaries | The app sees only `WordLookup.lookup(word) → LookupResult` (entries with headword, how the word led there, `ArticleText`, source name; plus a trace of the forms tried). `DictionaryLookup` combines a `WordNormalizer` (language) with `Dictionary`s (sources, in order of preference); `Dictionary` and the forms table read a `DictionaryStore` (storage). `AppContainer` wires `BundledWordLookup` | The dictionary and the normalisation can be improved or replaced (another source, better rules) without touching the UI (PM) |
| Sources | Articles: V. K. Mueller's English–Russian dictionary, 7th edition (mueller-dict 3.1.1, GPL-2.0; 53.7k headwords incl. abbreviations, names, places). Word forms: English Wiktionary via kaikki.org (CC BY-SA 4.0), only pairs whose lemma is a Mueller headword (~102k). Credits in Settings → About | The only complete open English–Russian dictionary found; Wiktionary has the most complete inflection data |
| Article model | `ArticleText`: paragraphs (indent level) of styled runs (plain, marker, transcription, label). The file stores each source's raw markup; `MuellerFormatter` converts at lookup time. A paragraph opening a homonym or numbered part of speech carries its part of speech (first label `_n.`, `_v.`, `_a.`, `_adv.`), the forms it lists ("2. _v. (led)") and whether its homonym is obsolete, archaic, poetic or dialect | The UI renders one model for any source; better formatting never needs a data rebuild |
| Words | `Words`: letters with inner apostrophes and hyphens (*I'll*, *well-made*), soft hyphens ignored, a trailing apostrophe kept for the normaliser (*goin'*). One definition for the word under the finger and for corpus measurements | What the reader presses and what is measured are the same thing |
| Normalisation | `EnglishNormalizer` candidates: **exact** (cleaned word, lowercase, with a leading apostrophe: *'tis*); **known** (forms table; possessives; contractions from a closed table — *don't* → *do*, *I'll* → *I*, *'ll*, *will*; a dropped g *goin'*; dialect *a-going*); **guess** (suffix rules for inflections and derivations: *-ies*, *-ed*, *-ing*, doubled consonants, *-ly*, *-ically*, *-ness*, British *-ise* → *-ize*; never for hyphenated words); **parts** of a compound (*innocent-looking* → *innocent*, *look*) | Measured on the corpus: 96.2 % of distinct words of 10 classics, 95.2 % of Lord of the Rings; the misses are dialect and invented words |
| Lookup policy | Every exact or known candidate with an article is shown (*went*: "went", then "go"), at most 3 headwords; a guess only when nothing else matched (the first with an article); compound parts only when the whole word has no article. An all-capital headword (*IS*) is shown for an ordinary word only when nothing else has that key. A form whose lemma has one part of speech in the forms table opens the lemma's article at that block (`DictEntry.focus`): the block listing the form (*led*: lead II), else the only one outside uncommon homonyms (*tired*: tire III); none when several remain (*peering*: peer I or II) or when the article starts with it (*went*: go). `DictionarySheet` marks it with a bar and, unless it is already in view at half height, scrolls it to the top; a short article gets empty space after it so it can scroll that far, and the sheet stays at half height so the pressed word stays visible above it | Showing the word's own entry and its lemma covers ambiguous forms (*left*, *found*) without guessing which is meant |
| Forms table | Wiktionary form → lemma pairs whose lemma is a Mueller headword, of ≥ 2 letters and without an apostrophe; no abbreviation-type links; a form that is a headword itself keeps only inflection links (*left* → *leave*, *better* → *good*, not *better* → *bettor*); when its article names some of its lemmas, only those, plus a verb if none of them is one (*does* → *do*, not *doe*; *leaves* → *leaf* and *leave*); pairs tagged archaic / obsolete / dialectal / nonstandard are marked uncommon and used only for words with no common reading (*went* → *go*, not *wend*); each pair keeps the parts of speech (noun, verb, adjective, adverb) of the Wiktionary entries that list it as an inflection (*minutest* → *minute*: adjective; *minutes*: noun, verb) | Wiktionary links every variant spelling and letter plural (*is* = plural of *i*); unfiltered they put wrong articles next to common words |
| Dictionary file | One SQLite file (format in `DictionaryFile`): articles raw-deflated, `headword` and `form` tables `WITHOUT ROWID`; 12.7 MB, +8.2 MB in the APK. Articles are keyed by their real headword (lowercase); a word without an exact match is tried without its punctuation (*bles-sed*, split in the book, → *blessed*), then against headwords without theirs (*pocketbook* → *pocket-book*, *phd* → *Ph.D.*), so *hell* never shows *he'll*. Built deterministically by `:dictbuilder` (~30 s) and committed as `app/src/main/assets/dict/en-ru-<version>.db`; the version (in `scripts/build-dictionary.sh`) is bumped on any data or format change | Android's own SQLite: no new app dependency; rebuilding needs a 530 MB download, so the result is committed |
| Dictionary licences | The file holds data under two licences in separate tables: `article` and `headword` from Mueller (GPL-2.0-only), `form` from Wiktionary (CC BY-SA 4.0). It is data the app reads, not part of the program; credited in [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md) and in the app | Each table has exactly one licence, so one file is as clear as two; splitting it would add a second copy step and store for nothing |
| Installing the file | SQLite cannot open a file inside the APK: on first use `BundledWordLookup` copies the asset to `filesDir/dict/` (60 ms on the tablet), again when the app was updated after the copy, and deletes other versions. Lookups take ~4 ms on the tablet | Development builds change the data without a new version; nothing to compare but the install time |

### Layout and pagination

| Area | Decision | Why |
|---|---|---|
| Text layout | Android `StaticLayout` per paragraph (justified, hyphenated in the book language) built by one `TextLayoutFactory` for both measuring and drawing; pages drawn on a Compose `Canvas` by `PageRenderer` | Line breaking, hyphenation and justification for free; measured and drawn lines are identical |
| Line breaking | `BREAK_STRATEGY_HIGH_QUALITY` + hyphenation | `BREAK_STRATEGY_SIMPLE` is ~3× faster but does not hyphenate on the baseline tablet (wide gaps in justified Russian text) |
| Reading fonts | `ReaderFonts`: system serif/sans, bundled Literata (variable, weight 400/700, `opsz` 12) and PT Serif (4 static files) in `assets/fonts` (SIL OFL 1.1, licence texts alongside; +3.3 MB). Bold/italic runs get the family's real faces via a `MetricAffectingSpan` per run (`StyleSpan` would synthesize them; `TypefaceSpan(Typeface)` needs API 28) | Full Cyrillic, designed for long reading; real bold/italic look right |
| Line spacing | The line-spacing multiplier (×1.35 prose, ×1.0 verses) is scaled by the font's own line height (font metrics), so every font gets the system serif's pitch | Fonts' natural line heights differ (serif 1.17 em, PT Serif 1.32, Literata 1.49) |
| Over-stretched justification | A justified paragraph is set ragged when justifying would widen a word gap by > 2.5 em (lines with ≤ 4 gaps are measured, on the text without leading-margin spans) | Phone widths stretch front matter, URLs and one-gap lines; > 2.5 em hits 3–4 % of phone paragraphs, ~0.03 % on the tablet |
| Verses | Wrapped verse lines continue with a 1.5 em hanging indent at single line spacing | A continuation at prose spacing sat further away than the next verse |
| Pagination | Line-by-line page filling; collapsed block spacing; titles kept with the next lines; no orphans/widows; images shrink to ≥ 50 % to fit the page rest | Book-like pages |
| Pagination memory | Pages store only slices (block, line range, position); layouts rebuilt on demand by `PageRenderer` (LRU cache) | Large books stay light in memory |
| Pagination speed | Phase 1: all text blocks laid out on 2 threads, keeping only `LineMetrics`; phase 2: page breaking per segment (split at forced breaks) in parallel | Android 10's text engine serialises layout internally: 2 threads are fastest on the tablet. ~0.6 M chars in ~2 s |
| Opening a book | 0. A saved pagination for this book and key → complete at once. Otherwise: 1. `Paginator.pagesFrom(anchor)`: a few pages forward from the reading position (~30–100 ms), shown at once (`Ready.complete = false`: no page numbers or TOC; the footer and bottom bar show a progress ring of steps 2–3, from `Paginator`'s `onProgress`: share of text laid out, weighted by length, 98 % of the time, then page breaking); 2. `paginateSegmentOf(anchor)`: the exact pages of the current segment (usually a chapter) are put in front, so turning back works; 3. the full pagination, reusing the segment's layout; then saved. Back turns before the known pages are queued; partial pages are extended ahead while reading forward | Page breaking looks only forward and every page starts from the same state, so partial pages equal the full pagination's pages (device tests). Segments can be 0.5 M chars (Dead Souls), hence forward pages first |
| Pagination cache | `filesDir/pagination/<book sha256>/<key digest>.bin`: all slices of all pages (~0.4 MB for 1076 pages); key = geometry + text settings + app install (version code + install time) + `Build.FINGERPRINT`; at most 4 per book (most recently used); validated against the book on load; deleted with the book | Any app install or OS update empties it, so code changes or new system fonts never meet a stale pagination; reading it takes ~20–40 ms |

### Positions and storage

| Area | Decision | Why |
|---|---|---|
| Position model | In memory: `Anchor (blockIndex, charOffset)` of the styled book; re-pagination (rotation, size or font change) maps it to the page that contains it. Stored: `BookPosition` = letters/digits before the point + the next 32 letters/digits as context; `PositionIndex` maps both ways (nearest context occurrence wins, else the count) | Anchors survive re-pagination; stored positions survive parser/styler changes that re-split blocks, dashes or whitespace. Block indices are never stored |
| Saving the position | `positionOffset`, `positionContext`, `readingProgress` (0..1) per book, written on each page turn and when a book has been paginated (then only the progress moves), on a serial app-wide scope that keeps the latest value. Legacy block-index columns (`positionBlock`, `positionChar`) are read while `positionOffset` is null and converted when the book opens | The last write is not lost when the reader closes; reopening at another page size never drifts |
| Reading progress | Letters and digits up to the **end** of the page on screen, relative to the main text (notes bodies do not count). The last page of the main text gives exactly 1 → "Finished"; the percentage is rounded down; a book never opened shows nothing | Known without paginating; a page-start measure never reaches 100 %, and nobody pages through the notes at the end |
| Storage | Imported file copied to `filesDir/books/<sha256>.fb2[.zip]`, cover to `filesDir/covers/<sha256>.<ext>`, saved paginations in `filesDir/pagination/<sha256>/`; metadata in Room | File-picker URI permissions can be revoked; a private copy is reliable |
| Duplicates | Same SHA-256 of file content = same book (unique index) | Re-importing a renamed copy must not duplicate the book |

### Screens

| Area | Decision | Why |
|---|---|---|
| Visual reference | Two reference apps chosen by the PM: one for behaviour and default styles, one for the look (looser line spacing, 0.5 em between paragraphs, soft colours) | Product decision |
| Reader screen | Page geometry from the page area: side margins `sideMargin` (16 dp on phones, narrower than 600 dp; 40 dp otherwise; on wide screens the column is at most 36 em, centred), footer 40 dp; the page area keeps out of the display cutout (`WindowInsets.displayCutout`); reading colours `#9E9E9E` on `#232323` (dark, 5.9:1) / `#4A3F33` on `#F2E7D3` (light sepia, 8.4:1), chosen by the PM on the tablet, following the app theme (`LocalDarkTheme`); system bars hidden, top bar overlaid (no re-pagination on toggle) | Full-screen reading; page size stable while reading; ~70 characters per line at most; no text under a camera hole |
| Reading text settings | Font size (14–28 sp steps, default 18) and font (`serif`, `sans`, `literata`, `pt-serif`) in `Settings`; part of `PageGeometry`, so of the pagination cache key. In the reader, ⚙ opens a bottom sheet without scrim over the page, which re-paginates at once; the full Settings screen shows a preview | The effect is seen on the real page while choosing |
| Slide page turn | A pager (`PageSlider`): one continuous position `scroll` in pages is the single source of truth for the screen; page `i` sits at `(i − scroll) × width` in its own layer, and the pages around `round(scroll)` are composed. A drag moves it (`dragScroll`; rubber band past the first/last page); a release picks a whole page (`settlePage`: a fling > 300 dp/s or a drag past 15 % of the width, measured on this gesture, turns one page from the start page) and animates there with a critically damped spring started at the finger's velocity (~0.3 s). A drag during a settle takes over the position (the start page is the settle's target). The view model is told the target page at release (`showPage`: footer, saved position, pages kept ready ahead); index changes it did not cause are applied during composition before drawing: jumps snap, re-pagination keeps the shown page in place and slides on to the reader's page. Layers are positioned from the measured width at placement (`placeWithLayer`) | Deriving the screen from several sources (an offset, a base page and the view model's lagging index) drops swipes, blinks and jumps back; with one position fast flicking never loses a turn. Per-page layers: 3.8 % janky frames vs 18 % when redrawing both pages per frame |
| Reader bottom bar | Shown with the top bar: chapter, a `Slider` over all pages (page = round(fraction × (N−1))), `X / N` opening "Go to page"; while dragging, the chapter line and `X / N` show the target (no popup), the jump happens on release (`goToPage`, saves the position); disabled until the whole book is paginated; the bar's `Surface` keeps touches from the page (no manual consuming, see pitfalls) | One jump per drag |
| Table of contents | Left `ModalNavigationDrawer` opened only by ☰ (gestures disabled: they would conflict with page swipes); top-level entries; page = `Pagination.pageOfBlock` (robust to dropped spacers); current chapter = chapter of the page's first line, like the footer | No conflict with swipes |
| Footnote popups | A tap is first tested against note marks (`PageRenderer.noteAt`: each mark's box enlarged by 20 dp, nearest wins), then the middle third toggles the bars. `StyledBook.note(href)`: blocks from the link target to the next anchored block (FB2 note sections and recovered plain-text notes alike), shown in a modal bottom sheet (half height, expandable, scrollable) in the reading font | Marks are tiny superscripts; one lookup serves both kinds of notes |
| Word translation | A long press on the page (`detectTapGestures.onLongPress`, after the note-mark test) → `PageRenderer.wordAt`: the line under the finger, the character whose *drawn* box contains the point (4 dp slop), the word around it by `Words`. The view model looks it up off the main thread (`WordLookup`); `DictionarySheet` (modal bottom sheet like the footnote sheet, reading font, transcriptions in the system font for IPA) renders `LookupResult`/`ArticleText` only, and "No translation found" when there is no entry. The word is highlighted in translucent amber (`ReaderColors.highlight`) on an overlay over the shown page until the sheet closes; the box spans the font's ascent to descent (not the line slot with its spacing) and follows justification, including spaces Android draws narrower on lines the line breaker overfilled by a few px. When the word's line would be under the sheet, the page area moves up (a `graphicsLayer` translation, `wordShift`) to keep the line 16 dp above the sheet's top, followed while the sheet slides in and out; an expanded sheet counts as half height, so the page never runs off. Back always closes the sheet. Debuggable builds add "Lookup details" (the forms tried). The dictionary is opened in the background when the app starts | The reader knows neither the dictionary nor the language rules (interfaces in `:dict`); a page turn is impossible under the modal sheet, so the overlay needs no page tracking. Moving the page rather than opening the sheet lower: Material's sheet rests only at half height or at its content's height, and a sheet low enough for a word in the bottom third would be too small to read (tried on the tablet and a phone) |
| Keep screen on | `KeepScreenOn` in the reader sets `View.keepScreenOn` and clears it 10 min after the last touch (`ReaderIdleLimit`); touches are observed on the reader's root in the `Initial` pass without consuming them (`onAnyTouch`); cleared when the reader leaves composition | The window flag, not a wake lock: no permission, and it ends with the window. Touches inside bottom sheets (separate windows) do not restart the limit; a page turn does |
| Open from other apps | `MainActivity` takes `VIEW` (content URIs) and `SEND` for the FB2 MIME types plus `application/zip` and `application/octet-stream` (file managers and messengers rarely know FB2: the tablet's file manager sends `.fb2` as `*/*`). The navigation host pops back to the library, which imports the file (`LibraryViewModel.open`: a duplicate is found by hash) and opens the book; a file that is not FB2 gets the usual message. The import reads the stream at once, while the activity's URI grant is valid | One import path for the picker and other apps; generic types are needed to be offered at all |
| Book details | Long-press on a library row: a menu (Details / Delete) at the row's text; the row is highlighted while it is open. The details screen shows the row's data live from Room (progress; leaves when the book is deleted) plus `BookDetails` read from the stored file's `<description>` when the screen opens (annotation as plain paragraphs, genre codes → English names, language code → English name, translators, `publish-info` publisher/year). Read opens the reader over the library (Back → library) | Nothing new to store or migrate; the description is cheap to read on demand |
| About and licences | Settings ends with an "About HintReader" row (with the version) that opens `AboutScreen`: version, description, source link, copyright and one row per `Credit` (the app and each component of THIRD_PARTY_NOTICES.md). A row opens `LicenceScreen`: the component, its source link and the bundled licence text, reflowed (`reflowLicence`: hard-wrapped lines joined per paragraph). Links open the browser; nothing else in the app goes online | The licences require the credits and texts to reach the user, offline too; plain-text licences wrapped at 70 columns are unreadable on a phone |
| UI language | English only, including dates and sizes, whatever the device language | Product decision |

## Implementation pitfalls

- **Regex `\s` and NBSP:** `\s` matches U+00A0 on Android (ICU) but not on the JVM — spell NBSP
  out (`[\s ]`) in any pattern shared by JVM tests and the app.
- **StaticLayout line spacing:** no extra spacing after a paragraph's last line, so without
  explicit paragraph spacing paragraph gaps look smaller than line gaps.
- **Line breaking on Android 10:** `BREAK_STRATEGY_SIMPLE` silently skips hyphenation; layout
  does not scale beyond ~2 threads (the text engine serialises work).
- **Measuring line widths:** `Layout.getDesiredWidth` on text with a `LeadingMarginSpan` adds
  the indent to every measured range; `getLineLeft/Right/Width` ignore indents or justification.
  Measure on text without margin spans; in tests, check what is drawn (render to a bitmap).
- **Compose drawer:** the drawer sheet must always be composed at its full width — with empty
  content while loading it measures 0 wide and stays drawn open (taps hit invisible rows).
- **Consuming pointer events in a parent** cancels the children's tap and drag detectors
  (they check for consumption in the final pass): a slider cannot be dragged and taps are lost.
  To keep touches from views below, rely on `Surface` (it blocks them already).
- **Justified text positions (Android 10 and 17):** `getPrimaryHorizontal` and
  `getOffsetForHorizontal` ignore inter-word justification (a word late in a stretched line is
  reported ~10 px left of where it is drawn); `Layout.getJustificationMode` needs API 33.
  `PageRenderer.drawnX` adds the line's extra per U+0020 space (paragraph right − natural right
  of the last visible character, ÷ spaces; trailing spaces and the paragraph's last line are
  not stretched); `TextLayoutFactory.isJustified` tells which layouts it justified. A line
  ending in a word Android hyphenated has a drawn `-` (U+002D) that is not in the text: its
  width belongs to the natural right, or every box drifts right. `getLineMax` includes the
  hyphen but is wrong for PT Serif. Vendors differ: realme UI leaves some justified lines of
  the bundled fonts unstretched, so before applying the stretch `PageRenderer` draws the
  pressed line once into a bitmap and checks where its ink ends (cached per line). Checked
  against the drawn ink in `WordHitTest`, also at phone width.
- **ModalBottomSheet Back:** from `Expanded` the sheet's own Back goes to half height first.
  When the content fits at half height, it still becomes `Expanded` as soon as it grows (e.g.
  a section opened inside it), so Back looks like it does nothing; the dictionary and footnote
  sheets close on Back with their own `BackHandler`.
- **`graphicsLayer { size }` is 0 on the layer's first run:** a layer positioned from it is
  drawn at 0 for a frame (a page entering during a turn covers the shown one). Position from
  the measured size at placement (`placeWithLayer` in `Modifier.layout`).
- **System bars on rotation:** the old activity's cleanup can re-show bars after the new one hid
  them; skip the cleanup when `isChangingConfigurations` and re-apply on window focus.
- **`enableEdgeToEdge` before the window is attached:** the display-cutout mode it sets is a
  window attribute applied only when the window is added. Called from composition only, Android
  9–14 kept the window out of the cutout while the bars were hidden (a black band) and resized
  it on every bar toggle, re-paginating the book. `MainActivity` calls it in `onCreate` before
  `setContent`; later calls only restyle the bars. The page also keeps out of the cutout, so
  its size cannot depend on how a vendor (realme UI) treats the cutout area.
- **A modal bottom sheet is its own window:** it shows the system bars the reader hides.
  `SheetSystemBars` hides them in the sheet's window (found through `DialogWindowProvider`).
- **Ordering of background writes:** writes launched per event may finish out of order on a
  parallel dispatcher; save the *latest* value under a lock (reading position).
- **Room:** DAO parameter names end up in generated Java — no Java keywords (`char`).
  `fallbackToDestructiveMigrationOnDowngrade` cancels an earlier `fallbackToDestructiveMigration`.
- **AGP built-in Kotlin:** Kotlin source dirs added to a source set must go to
  `kotlin.directories`, not `java` — otherwise they are silently not compiled. In a plain
  Kotlin/JVM module (`:dict`) use `kotlin { sourceSets.getByName("test").kotlin.srcDir(...) }`;
  `sourceSets.test { kotlin.srcDir(...) }` is silently ignored too.
- **DICT index words** (Mueller's `.index`) have case and punctuation stripped: *he'll* is
  filed as "hell", *pocket-book* as "pocketbook". The real headword is the article's first line.
- **Huawei:** may block broadcasts to the app ("targets O+, restricted") — debug hooks use an
  invisible activity instead of a receiver.

## Toolchain

Versions: `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties`. AGP
with built-in Kotlin (no `kotlin-android` plugin), KSP for Room; sqlite-jdbc and
kotlinx-serialization-json only in `:dictbuilder` and `:dict` tests, never in the app; JDK 21
runs Gradle, bytecode targets Java 17. `./gradlew checkAll` runs every check that needs no
device: the JVM tests of `:fb2`, `:dict` and `:app` and `:app:lintDebug`. Lint's known
warnings: `ObsoleteSdkInt` (the `mipmap-anydpi-v26` folder) and newer Gradle / AGP versions
being available.
