# Architecture

## Modules

| Module | Type | Responsibility |
|---|---|---|
| `:book` | Pure Kotlin/JVM library | The immutable document model shared by all file formats (`Book`) and the interface of their parsers (`BookParser`). No Android dependencies. |
| `:fb2` | Pure Kotlin/JVM library | FB2 parsing (`PullFb2Parser`) into that model. No Android dependencies → fast JVM unit tests. |
| `:epub` | Pure Kotlin/JVM library | EPUB 2 and 3 parsing (`EpubParser`) into that model. No Android dependencies. |
| `:dict` | Pure Kotlin/JVM library | Word lookup behind interfaces (`WordLookup`, `WordNormalizer`, `Dictionary`, `DictionaryStore`): English normalisation, Mueller's articles, the dictionary file format. No Android dependencies. |
| `:ai` | Pure Kotlin/JVM library | Client for AI models behind the OpenAI-style chat-completions API (`ChatClient`: completion, model list, errors as `AiError`); `HttpURLConnection` and the kotlinx.serialization JSON tree. No Android dependencies. |
| `:catalog` | Pure Kotlin/JVM library | Free books online behind the interface `Catalog`: `GutenbergCatalog` reads the OPDS feed of Project Gutenberg (`Opds`) and downloads files over `HttpURLConnection`; errors as `CatalogError`. No Android dependencies. |
| `:dictbuilder` | JVM tool, run by hand | Builds the dictionary file from the downloaded sources (`scripts/build-dictionary.sh`). Not part of the app. |
| `:app` | Android application | Library (storage, import, UI), styling, pagination, reader UI. |

App name **HintReader**, application ID and code packages `com.hintreader.*`. Debug builds are a
separate app, HintReader Dev (see *Development app* below).

`:app` packages: `data` (Room: `AppDatabase`, `BookEntity`, `BookDao`, `LookupEntity`, `LookupDao`), `library`
(`BookLibrary` — Android-free import/delete/details logic, JVM-tested; `LibraryRepository` —
Android wrapper), `reader/style` (`BlockStyler`, `Stylesheet`, `LayoutBlock` — Android-free,
JVM-tested), `reader/layout` (`TextLayoutFactory`, `Paginator`, `PageRenderer`, `Pagination`,
`PaginationCache` — tested on device), `reader/position` (`BookPosition`, `PositionIndex`),
`catalog` (`Downloads`, `CatalogCovers`, the built-in lists of authors and categories),
`ui/*` (screens + ViewModels), `settings` (`Settings`: DataStore), `ai` (`KeyCipher`: the AI
key encrypted with Android Keystore; `Explainer`), `AppContainer` (manual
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
│  reader/style   BlockStyler (Book → styled text)  │  app-private files  │
│  dictionary     BundledWordLookup (SQLite): the reader's WordLookup     │
└────────────────────┼──────────────────────────────┼──────────┼──────────┘
                     │                              │          │
     ┌───────────────┴──── :fb2, :epub (Kotlin/JVM) ┐  ┌───────┴── :dict (pure Kotlin/JVM) ──┐
     │  PullFb2Parser, EpubParser → Book (:book)    │  │  DictionaryLookup: EnglishNormalizer │
     └──────────────────────────────────────────────┘  │  + MuellerDictionary over a store    │
                                                       └──────────────────────────────────────┘
```

Data flow when reading: file → `BookParser` (`PullFb2Parser` or `EpubParser`, chosen by the content) → `Book` → `BlockStyler` → styled
`LayoutBlock`s → `Paginator` (page size, text paint) → `Page`s → drawn by `ReaderScreen`.

Looking up a word: long press → `PageRenderer.wordAt` (word under the finger) →
`ReaderViewModel` → `WordLookup.lookup` (normaliser candidates → dictionary articles as
`ArticleText`) → `DictionarySheet`. The dictionary side: [DICTIONARY.md](DICTIONARY.md).

## Decisions

### Platform and app

| Area | Decision | Why |
|---|---|---|
| Platform | minSdk 26, targetSdk 37, compileSdk 37.2 (AndroidX/Compose require the 37.1+ platform; AGP downloads it); no Google Play services | Justified text needs API 26; the baseline device (Huawei) has no GMS |
| UI | Jetpack Compose + Material 3, single Activity, Navigation-Compose | Modern standard, fast iteration |
| Dependency injection | Manual `AppContainer` in the `Application` | Small app; no DI framework needed |
| Threading | Coroutines; parsing and pagination off the main thread | Large books (3–5 MB) must not block the UI |
| Settings | Jetpack DataStore (preferences), one `Settings` class exposing flows; theme = Light / Dark / System (default). `MainActivity` reads the theme before the first frame, provides `LocalDarkTheme` and sets the system bar style from it | No Play services needed; reading the tiny file synchronously once avoids a flash of the wrong theme; screens and the reader's page colours follow the app theme, not the device's |
| Release build | `release`: R8 + resource shrinking, not debuggable, version `0.<milestone>.<patch>` shown in Settings and About (from `PackageInfo`; BuildConfig is off). Signed with a key kept outside the repo; process, versions and signing: [RELEASE.md](RELEASE.md) | The release opens a book ~2× faster than a debug build |
| Licence | Code and docs GPL-3.0-or-later ([LICENSE](../LICENSE)); bundled data, fonts and libraries keep their own licences, listed in [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md). The licence texts the app must show are in `assets/licences` (GPL 3.0, GPL 2.0, CC BY-SA 4.0, Apache 2.0) and `assets/fonts` (OFL) | Copyleft keeps forks open; the GPL-2.0-only dictionary stays a separate work read as data, so it does not restrict the code's licence; the texts ship offline because the licences require them to reach the user |
| Development app | The `debug` build is a separate app, HintReader Dev (`applicationIdSuffix .dev`, own label, icon and data); what differs from HintReader: [RELEASE.md](RELEASE.md#two-apps) | Development and tests never touch the PM's library |
| Database | Room. The release app migrates every schema change (`MIGRATION_1_2`, `MIGRATION_2_3`, then Room auto-migrations from v3); schemas are exported to `app/schemas/` and tested with `MigrationTestHelper` (`MigrationTest`). A debuggable app adds `fallbackToDestructiveMigration(dropAllTables = true)` (detected at runtime via `FLAG_DEBUGGABLE`), which also covers downgrades | The PM's library must survive updates; the dev app may lose its test library. `fallbackToDestructiveMigrationOnDowngrade` must not be added: it switches "migration required" back on |
| App icon | Adaptive icon as vector drawables only (`mipmap-anydpi-v26`, minSdk 26: no PNG fallbacks): background, foreground (book lifted 2.5 units for optical centring) and a monochrome layer for themed icons where each page is one even-odd path with its lines as holes (shapes drawn in transparent paint over opaque ones would not cut) | Sharp at every size and density; themed icons keep the text lines visible |
| Colours | One scheme for the whole app (`HintReaderTheme`, light and dark) in the colours of the reading page; the device's dynamic colours are not used. `ThemeTest` keeps every text colour at a contrast of 4.5 or more on the backgrounds it stands on. `@color/window` repeats the page colour for the window before the first frame | Neither opening a book nor a sheet over the page changes the light |
| Lists of books | The library and the catalog share their header and rows (`Rows.kt`: `PageHeader`, `RowsGrid`, `BookRowLayout`, `NameRow`): one column, from 600 dp two; `BookRowLayout` alone sets the size of a cover in a list. The first tab of the library (`recentBooks`) holds the book opened last and, by the later of "opened" and "added", as many others as fit in whole rows (`FittingRows`), so that it does not scroll and a book just added is seen; the rest is in `AllBooksScreen`. Only where not one row fits (a phone on its side) does it scroll, over four rows. A book without a cover gets one drawn from its title and author (`BookCover`) | A wall of forty covers hides the few books that matter; one look for both places |
| Two places | `HomeScreen` switches between the library and the catalog and keeps the state of both; Back in the catalog leads to the library. The bar is at the bottom, on a screen lower than 480 dp (a phone on its side) at the left | At the bottom it would leave a third of such a screen for the books |
| Sorting, grouping, search | `LibraryViewModel` takes all books from Room and arranges them in memory with plain functions (`Shelves.kt`): the order, the shelves by author and by genre, the search. Names are compared by a `Collator` that ignores case and accents, titles without a leading article, authors by surname; "T.S. Eliot" and "T. S. Eliot" are one author. The order is kept in `Settings`; "by series" is offered only when two books share a series (`sortsFor`), otherwise "by title" is used | A library is hundreds of rows, not thousands; SQLite sorts and compares only ASCII without regard to case, which fails for Russian titles |
| Genres | `books.genres` keeps what the file says (FB2 codes, EPUB subjects; null = not read yet, filled from the stored files by `LibraryRepository.readMissingGenres`). `genresOf` maps it to the short list `Genre` when the library is shown. In a subject, words about a story's topic do not count ("Great Britain -- History -- Fiction" is a novel, not history) | The mapping can be improved without a migration or reading the files again; one list for all sources puts a book under the same name wherever it came from |
| Cover thumbnails | Decoded off the main thread, scaled to the exact size on the screen, kept in a 32 MB memory cache (`CoverThumbnails`) | Subsampling alone leaves up to four times the pixels: a screen of covers would not fit in the cache |
| Opening a book by id | `MainActivity` (singleTop) accepts `--el bookId <id>`; the reader records `lastOpenedAt` itself | Device tests open books without tapping list rows; any entry point updates the library order |

### Parsing and styling

| Area | Decision | Why |
|---|---|---|
| FB2 parsing | Own streaming parser on `XmlPullParser` in pure-JVM `:fb2` | No well-maintained FB2 library; JVM module allows fast unit tests. `XmlPullParser` is built into Android (kxml2 in tests) and detects encoding from the XML declaration |
| Parser testing | The same test suite runs on the JVM (kxml2) and on the device (Android's parser) | The two XmlPullParser implementations can differ |
| Document model | Immutable sealed-class tree (`Block` / `Inline`) in `:book`, one for all formats: it says what the text is (section, title, quote, verse), never how it looks. A format is one `BookParser`; `bookParser()` in `library` is the only place in `:app` that names one | Decouples parsing from layout; easy to test. Keeping a format's own markup would need a browser view, while pagination, positions and word lookup work on our own layout |
| Images | `BookImage.read()` gives the encoded bytes on demand. The FB2 parser holds them in memory (base64 has no random access); the EPUB parser reads them from the book file, so the file must not move while a book is in use | Illustrated books can be tens of MB |
| Parse modes | `ParseOptions`: full parse, metadata only (skip bodies, decode only the cover), description only (book details) | Import and details must be fast for large books |
| Zipped books | `Fb2Input.unwrap` detects ZIP by signature and streams the first `*.fb2` entry; the parser applies it automatically | Callers handle `.fb2` and `.fb2.zip` the same way |
| EPUB parsing | Own parser in pure-JVM `:epub`: container and package (`EpubPackage`), each XHTML file as a flat list of blocks (`XhtmlReader`), then chapters (`Sections`), then links (`Links`). Malformed XHTML is read again with a tolerant parser | Libraries give the file's HTML, which needs a browser view; our layout needs our model |
| EPUB look | The publisher's CSS is ignored, except single-class rules that make text bold, italic or superscript (`CssHints`) | Converted books often have no `<i>` or `<b>`, and lost emphasis changes the meaning |
| EPUB chapters | Cut where the file's own contents (EPUB 3 `nav`, else EPUB 2 `ncx`) point; without contents, at the headings. A file that the contents do not mention continues the chapter before it. A chapter with no heading keeps its name from the contents (`Section.contentsName`) | One chapter per file is wrong both ways: converters split chapters and join them |
| EPUB notes | A link is a footnote mark if the file says so (`noteref`) or if it is a short mark ([1], ¹, *) that leads to a *later* paragraph which is not a title or a printed-page anchor | Most books do not say; the direction tells a mark from the way back |
| EPUB pages left out | The page that only repeats the cover, and pages of pictures reached only by tapping a picture (enlarged copies). Also pictures between words, except a drawn initial, whose letter is kept; page numbers of the printed edition (`pagebreak`); `hidden` parts | They are not part of the text |
| Protected EPUB | Refused on import (`ProtectedBookException`) if anything but fonts is encrypted; font obfuscation is part of the standard | The reader is told why, instead of seeing garbage |
| Unknown markup | Unknown blocks skipped, unknown inline tags keep their content; stray text, loose verses and content outside sections accepted; HTML entities resolved | Real-world FB2 files are often non-conforming; never fail on them |
| Repairing real-world files | In the parser/styler, never by editing the stored file: preformatted plain-text paragraphs rebuilt (`Preformatted`), plain-text footnotes linked (`PlainFootnotes`), line-by-line conversions re-joined into paragraphs (`LineSplitParagraphs`), typography (below) | Common in lib.ru-style sources |
| Typography | At display time (styler): stand-alone `--`/`---` → em dash bound to the previous word with NBSP (no line starts with a dash; dialogue dashes are *not* bound to the next word — justification stretched that unit); lost-`&` entities repaired. Plain loops and trigger-character checks, not regexes on every paragraph | Reversible, files untouched; regexes took ~80 % of styling time |
| Styling | `BlockStyler` flattens the document tree into `LayoutBlock`s (text + spans, image, spacer) with resolved styles; container indents/italics accumulate; lengths in `em`. `StyledBook.notesStart` marks where the notes bodies begin | Pure Kotlin, testable without a device; the paginator gets a flat list |
| Reading order | Cover (own page) → main body → notes bodies (new page); each top-level section starts a page; tables as plain cells | Conventional e-reader order; no text is lost |
| Placeholder section titles | When 3+ sibling sections share a title and a section starts with a short all-bold paragraph, that paragraph names the chapter in the TOC and footer; the page is unchanged | Some converters title every section alike (az.lib.ru Chekhov: "Примечания"); the real title is the bold first paragraph |
| Levels from titles | When the file puts volumes, parts and chapters side by side, `inferLevels` gives the contents entries depths from their titles: volume (том, книга, volume, book), part (часть, part), chapter (глава, chapter, a bare number). Only numbered titles count; needed are two kinds, the first one being the highest, otherwise the list stays flat. An epilogue holds the parts or chapters that follow it. The page and its styles are unchanged | Files converted from HTML have no nesting; a wrong hierarchy is worse than none (`CorpusTest` fixes the levels of every corpus book) |

### Dictionary

The reader sees only `WordLookup` from `:dict`; the dictionary's sources, file format,
normalisation and lookup rules are in [DICTIONARY.md](DICTIONARY.md).

### AI assistant

| Area | Decision | Why |
|---|---|---|
| Servers | Any OpenAI-compatible server: the reader enters base URL, key (may be empty) and model in Settings → AI assistant. Well-known base URLs (`KnownServer`) are only suggestions in a menu; nothing depends on which service it is. "Choose…" loads `GET {base}/models` (Gemini's `models/` prefix dropped). A pasted `…/chat/completions` is accepted (`BaseUrl.normalize`) | No closed set of providers (PM); one API covers Gemini, OpenRouter, Mistral, Groq, DeepSeek, OpenAI and local servers |
| Client | `:ai` `ChatClient`, blocking, on `HttpURLConnection` (connect 15 s, read 60 s); requests carry only `model` and `messages`; answer = `choices[0].message.content` (string or text parts). Errors: 401/403 key, 404 URL or model, 429 limit (+ `Retry-After`), other status, network, timeout, unreadable answer; the server's own message is shown under ours | No HTTP library needed; `max_tokens`/`temperature` are named or restricted differently across providers and models |
| Key | Encrypted with an AES-256-GCM key held by Android Keystore (`KeyCipher`), stored as Base64 in the settings DataStore; never logged (logs carry status and timing only; `AiEndpoint.toString` hides it); a key echoed in an error message is replaced by `•••` (keys of 8+ characters) | The key is the reader's money; a restored backup cannot be decrypted on another device, so the reader enters it again |
| Translate | "✨ Translate" in the dictionary sheet (reader and history) when a server is set up; nothing is sent until it is tapped. `ExplainPrompt` (`:ai`): a system prompt (answer in Russian: first line the word's translation in this sentence, second line the whole sentence translated with the word's counterpart marked `**…**`, then 1–2 sentences on the meaning here) and the book, the sentence with the word marked `**…**`, the word; `clean` strips other Markdown and, when the model forgot the marks, adds them if the first line occurs in the sentence as is. The marks stay in the saved text; `ExplainAnswer.parse` splits it for the sheet, which highlights the counterpart in the page's highlight colour. An answer without a marked sentence is shown as plain text. `Explainer` (`app/ai`) caches answers for the process by model, word and sentence; the answer is saved with the lookup (tapping Translate saves the lookup at once). When the answer makes a short article taller than half the window, the sheet settles at half height so the pressed word stays visible | Only the reader decides what is sent; the history keeps answers across runs, so a word is never paid for twice; one request gives both the word and the sentence, and marks in the text need no database change and cope with word forms and split expressions, which positions or a search for the word would not |
| Network | `INTERNET` permission, used only by the AI assistant; nothing goes online until a base URL is entered. Cleartext http is allowed (`usesCleartextTraffic`) for servers on the reader's own network, with a warning under the field | A local model has no TLS; the reader decides |

### Catalog of free books

| Area | Decision | Why |
|---|---|---|
| Source | Project Gutenberg's own OPDS feed, not a third-party API; screens and downloads know only `Catalog`. The feed is read with the platform's DOM parser | Official and without an account; another catalog can be added behind the same interface |
| The site's terms | The User-Agent names the app, its version and the address of the repository. One call is one request: search on the keyboard's search key, not while typing; the next part of a list when its end is in sight (by the grid's layout), never ahead; an error is tried again only on a tap. Addresses that lead to another site are refused | The site blocks what looks like a robot |
| Nothing online unasked | The first request is made when "Find books" is opened, or by "Search Project Gutenberg" under the results of the library's search | The app works offline; the privacy policy says so |
| English only | Popular books and search use the site's filter (`l.en`). Author and category lists have none; there, books in other languages are recognised by the language in the title ("Madame Bovary (French)") and left out | The dictionary is English–Russian |
| Lists of authors and genres | Built in (`WellKnown.kt`: names with the site's numbers): the feed has neither. Fiction categories carry the names of the library's genres | |
| Covers | From the site, a few at a time, kept in the cache folder (`CatalogCovers`; an empty file: has none); shown through the same `Cover` as in the library | A list in the feed has only an icon |
| Downloads | `Downloads` runs in a scope of the app, not of a screen: a download goes on while the reader does something else in the app, and ends if the system stops the app; the part of the file it leaves is deleted at the next start. EPUB with pictures if there is one. The file goes through the usual import, with the number of the book (`books.gutenbergId`) and the catalog's genres. Not a system service: that would need a notification and one more permission | The files on the site change, so the same book cannot be recognised by its hash; the number stays |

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
| Pagination cache | `filesDir/pagination/<book sha256>/<key digest>.bin`: all slices of all pages (~0.4 MB for 1076 pages); key = geometry + text settings + app install (version code + install time) + `Build.FINGERPRINT`; at most 4 per book (most recently used); validated against the book on load; deleted with the book | Any app install or OS update empties it, so code changes or new system fonts never meet a stale pagination; reading it takes ~20–40 ms |

#### Opening a book

0. A saved pagination for this book and key: complete at once. Otherwise:
1. `Paginator.pagesFrom(anchor)`: a few pages forward from the reading position (~30–100 ms),
   shown at once. `Ready.complete = false`: no page numbers or TOC yet; the footer and bottom
   bar show a progress ring of steps 2–3 (`Paginator`'s `onProgress`: share of text laid out,
   weighted by length, 98 % of the time, then page breaking).
2. `paginateSegmentOf(anchor)`: the exact pages of the current segment (usually a chapter) are
   put in front, so turning back works.
3. The full pagination, reusing the segment's layout; then saved.

Back turns before the known pages are queued; partial pages are extended ahead while reading
forward.

*Why:* page breaking looks only forward and every page starts from the same state, so partial
pages equal the full pagination's pages (device tests). Segments can be 0.5 M chars (Dead
Souls), hence forward pages first.

### Positions and storage

| Area | Decision | Why |
|---|---|---|
| Position model | In memory: `Anchor (blockIndex, charOffset)` of the styled book; re-pagination (rotation, size or font change) maps it to the page that contains it. Stored: `BookPosition` = letters/digits before the point + the next 32 letters/digits as context; `PositionIndex` maps both ways (nearest context occurrence wins, else the count) | Anchors survive re-pagination; stored positions survive parser/styler changes that re-split blocks, dashes or whitespace. Block indices are never stored |
| Saving the position | `positionOffset`, `positionContext`, `readingProgress` (0..1) per book, written on each page turn and when a book has been paginated (then only the progress moves), on a serial app-wide scope that keeps the latest value. | The last write is not lost when the reader closes; reopening at another page size never drifts |
| Reading progress | Letters and digits up to the **end** of the page on screen, relative to the main text (notes bodies do not count). The last page of the main text gives exactly 1 → "Finished"; the percentage is rounded down; a book never opened shows nothing | Known without paginating; a page-start measure never reaches 100 %, and nobody pages through the notes at the end |
| Storage | Imported file copied to `filesDir/books/<sha256>.fb2`, `.fb2.zip` or `.epub`, cover to `filesDir/covers/<sha256>.<ext>`, saved paginations in `filesDir/pagination/<sha256>/`; metadata in Room | File-picker URI permissions can be revoked; a private copy is reliable |
| Duplicates | Same SHA-256 of file content = same book (unique index) | Re-importing a renamed copy must not duplicate the book |

### Screens

| Area | Decision | Why |
|---|---|---|
| Visual reference | Two reference apps chosen by the PM: one for behaviour and default styles, one for the look (looser line spacing, 0.5 em between paragraphs, soft colours) | Product decision |
| Reading text settings | Font size (14–28 sp steps, default 18) and font (`serif`, `sans`, `literata`, `pt-serif`) in `Settings`; part of `PageGeometry`, so of the pagination cache key. In the reader, ⚙ opens a bottom sheet without scrim over the page, which re-paginates at once; the full Settings screen shows a preview | The effect is seen on the real page while choosing |
| Brightness | `screenBrightness` of the reader's window only (`WindowBrightness`), reset when the reader closes; the device's setting is only read. One level for all books in `Settings` (none = the device's brightness, the default), squared into window brightness because the eye tells dark shades apart better. Two controls: a vertical drag on the left quarter of the page (`brightnessDrag`: not from the top 48 dp, only after a clearly vertical movement, outside the page's other gestures so that it yields to what they consume), and a Material slider with "Device" in the reading settings sheet. Applied at every step, stored at the end of a change | Dimming without leaving the page; works on every device without permissions |
| Reader bars | Page-coloured, with a thin line towards the page, texts in the reading font and aligned with the page's side margins; the book's name is an italic running title, centred when it fits. The bars' `Surface` keeps touches from the page (no manual consuming, see pitfalls) | The controls belong to the book; settings, sheets and other screens keep Material's shapes and the app's font |
| Progress slider | `ChapterSlider`, a custom component over all pages (page = round(fraction × (N−1))); dividers at the first page of chapters and parts, thicker for upper levels (`sliderMarks`): when the chapters would be closer than 5 dp on average only the upper levels are marked, or none. No marker at the position: it would cover the dividers, and the read portion's end shows it. A drag starts anywhere on it and moves the position by as much as the finger moves, a tap changes nothing (so a careless touch does not lose the page); no snapping; excluded from the system's back gesture, which would take a drag from the track's ends on phones. Progress semantics and the set-progress action for accessibility. Above it the part's short name and the chapter (`chapterLabel`, also in the footer) and `X / N`, which opens "Go to page". While dragging, the page itself, the footer, the chapter and the number follow the thumb (`ReaderState.Ready.at`: a preview the view model does not know of); one page per frame, without its neighbours, so a fast drag skips pages and the thumb never waits. The reading position changes and is saved only on release (`goToPage`); a cancelled drag returns to the page before it; disabled and unmarked until the whole book is paginated | The reader sees where they are among the chapters and finds a place in one drag; one saved position per drag |
| Table of contents | Left `ModalNavigationDrawer` opened only by ☰ (gestures disabled: they would conflict with page swipes); entries with levels from the section depths, without gaps, single notes left out (`tableOfContents`); arrows open and close an entry, and each opening of the panel starts with only the entries around the current chapter open, scrolled to it; page = `Pagination.pageOfBlock` (robust to dropped spacers); current chapter = the one whose title is on the page (`ReaderState.Ready.chapterBlock`, also for the footer and the bottom bar): the last title, or the one just chosen in the contents | No conflict with swipes; a long book stays a short list |
| Footnote popups | A tap is first tested against note marks (`PageRenderer.noteAt`: each mark's box enlarged by 20 dp, nearest wins), then the middle third toggles the bars. `StyledBook.note(href)`: blocks from the link target to the next anchored block (FB2 note sections and recovered plain-text notes alike), shown in a modal bottom sheet (half height, expandable, scrollable) in the reading font | Marks are tiny superscripts; one lookup serves both kinds of notes |
| Keep screen on | `KeepScreenOn` in the reader sets `View.keepScreenOn` and clears it 10 min after the last touch (`ReaderIdleLimit`); touches are observed on the reader's root in the `Initial` pass without consuming them (`onAnyTouch`); cleared when the reader leaves composition | The window flag, not a wake lock: no permission, and it ends with the window. Touches inside bottom sheets (separate windows) do not restart the limit; a page turn does |
| Open from other apps | `MainActivity` takes `VIEW` (content URIs) and `SEND` for the FB2 and EPUB MIME types plus `application/zip` and `application/octet-stream` (file managers and messengers rarely know FB2: the tablet's file manager sends `.fb2` as `*/*`). The navigation host pops back to the library, which imports the file (`LibraryViewModel.open`: a duplicate is found by hash) and opens the book; a file that is not a book gets the usual message. The import reads the stream at once, while the activity's URI grant is valid | One import path for the picker and other apps; generic types are needed to be offered at all |
| Book details | Long-press on a library row: a menu (Details / Delete) at the row's text; the row is highlighted while it is open. The details screen shows the row's data live from Room (progress; leaves when the book is deleted) plus `BookDetails` read from the stored file's `<description>` when the screen opens (annotation as plain paragraphs, genre codes → English names, language code → English name, translators, `publish-info` publisher/year). Read opens the reader over the library (Back → library) | Nothing new to store or migrate; the description is cheap to read on demand |
| Lookup history | Settings → "Lookup history" (`HistoryScreen`): every saved lookup, newest first: headword · short translation (`ArticleText.shortTranslation`, from the focused block when there is one), the sentence with the word marked, book · author · time. Tap → the dictionary sheet (the word looked up anew); swipe → delete with "Undo"; a top-bar action deletes all after a confirmation. The snackbar sits 48 dp above the bottom: the tablet sends taps in its bottom gesture area to the system without reporting an inset | The PM's field to experiment with; a vocabulary view per word can be built on the rows later |
| About and licences | Settings ends with an "About HintReader" row (with the version) that opens `AboutScreen`: version, description, source link, copyright and one row per `Credit` (the app and each component of THIRD_PARTY_NOTICES.md). A row opens `LicenceScreen`: the component, its source link and the bundled licence text, reflowed (`reflowLicence`: hard-wrapped lines joined per paragraph). Links open the browser; only the AI assistant goes online (see *AI assistant*) | The licences require the credits and texts to reach the user, offline too; plain-text licences wrapped at 70 columns are unreadable on a phone |
| UI language | English only, including dates and sizes, whatever the device language | Product decision |

#### Reader screen

- Page geometry from the page area: side margins `sideMargin` (16 dp on phones, narrower than
  600 dp; 40 dp otherwise); on wide screens the column is at most 36 em, centred; footer 40 dp.
- The page area keeps out of the display cutout (`WindowInsets.displayCutout`).
- Reading colours, chosen by the PM on the tablet, follow the app theme (`LocalDarkTheme`):
  `#9E9E9E` on `#232323` (dark, 5.9:1), `#4A3F33` on `#F2E7D3` (light sepia, 8.4:1).
  The bars add a muted green as the only accent, in the dark theme dimmer than the text (`ReaderColors`).
- System bars hidden. The reader's bars never change the page's geometry (no re-pagination on
  toggle): while they are shown, the whole page is drawn smaller between them (`PageFit`, a
  scaled layer, animated), so neither its first nor its last line is covered. Touches are mapped
  back to the page; the neighbouring pages stay a screen's width away, out of sight.

*Why:* full-screen reading; page size stable while reading; ~70 characters per line at most;
no text under a camera hole.

#### Slide page turn

- A pager (`PageSlider`): one continuous position `scroll` in pages is the single source of
  truth for the screen. Page `i` sits at `(i − scroll) × width` in its own layer; the pages
  around `round(scroll)` are composed. Layers are positioned from the measured width at
  placement (`placeWithLayer`).
- A drag moves it (`dragScroll`; rubber band past the first/last page). A release picks a whole
  page (`settlePage`: a fling > 300 dp/s or a drag past 15 % of the width, measured on this
  gesture, turns one page from the start page) and animates there with a critically damped
  spring started at the finger's velocity (~0.3 s). A drag during a settle takes over the
  position (the start page is the settle's target).
- The view model is told the target page at release (`showPage`: footer, saved position, pages
  kept ready ahead). Index changes it did not cause are applied during composition before
  drawing: jumps snap; re-pagination keeps the shown page in place and slides on to the
  reader's page.

*Why:* deriving the screen from several sources (an offset, a base page and the view model's
lagging index) drops swipes, blinks and jumps back; with one position fast flicking never loses
a turn. Per-page layers: 3.8 % janky frames vs 18 % when redrawing both pages per frame.

#### Word translation

- **Finding the word:** a long press on the page (`detectTapGestures.onLongPress`, after the
  note-mark test) → `PageRenderer.wordAt`: the line under the finger, the character whose
  *drawn* box contains the point (4 dp slop), the word around it by `Words`.
- **Lookup:** the view model looks it up off the main thread (`WordLookup`, see
  [DICTIONARY.md](DICTIONARY.md)), looks for the phrasal verb or idiom it is part of in its
  sentence (`PhraseLookup`; the match goes first, opened at its entry) and cuts its sentence
  out of the block's text (`Sentences.around`, `lookupContext`). The dictionary is opened in the background when the
  app starts.
- **Sheet:** `DictionarySheet` (a modal bottom sheet like the footnote sheet, reading font,
  transcriptions in the system serif: the bundled fonts and some devices' system sans lack
  phonetic symbols, and Android then mixes two fonts) renders `LookupResult`/`ArticleText` only, and
  "No translation found" when there is no entry. Back always closes it. Debuggable builds add
  "Lookup details" (the forms tried and the sentence).
- **History:** a lookup whose sheet stays open 1.5 s (`SAVE_AFTER_MS`) is saved as a
  `LookupEntity`: word, headwords, short translation, sentence and word range, book id, title
  and author (copied: the row outlives the book, whose id is set null), `BookPosition` of the
  word. A sheet closed sooner, or replaced by another word, was a slip and is not saved;
  tapping Translate saves it at once.
- **Highlight:** translucent amber (`ReaderColors.highlight`) on an overlay over the shown page
  until the sheet closes; every word of a matched expression (`lookupWords`). The box spans the font's ascent to descent (not the line slot with
  its spacing) and follows justification, including spaces Android draws narrower on lines the
  line breaker overfilled by a few px.
- **Keeping the word visible:** when the word's line would be under the sheet, the page area
  moves up (a `graphicsLayer` translation, `wordShift`) to keep the line 16 dp above the
  sheet's top, following the sheet as it slides in and out; an expanded sheet counts as half
  height, so the page never runs off.

*Why:* the reader knows neither the dictionary nor the language rules (interfaces in `:dict`);
a page turn is impossible under the modal sheet, so the overlay needs no page tracking. The page
moves rather than the sheet opening lower: Material's sheet rests only at half height or at its
content's height, and a sheet low enough for a word in the bottom third would be too small to
read (tried on the tablet and a phone).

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
- **Lazy lists keep the item at the top by its key.** A progress row shown before the first items
  must not have the key of the row at the end of the list, or the list jumps to its end when the
  items arrive. An effect inside the last row runs once more with the new items before the row
  goes out of sight: load more by `layoutInfo`, not by such an effect.
- **`File.createTempFile`** refuses prefixes shorter than three characters.
- **Room:** DAO parameter names end up in generated Java — no Java keywords (`char`).
  `fallbackToDestructiveMigrationOnDowngrade` cancels an earlier `fallbackToDestructiveMigration`.
- **AGP built-in Kotlin:** Kotlin source dirs added to a source set must go to
  `kotlin.directories`, not `java` — otherwise they are silently not compiled. In a plain
  Kotlin/JVM module (`:dict`) use `kotlin { sourceSets.getByName("test").kotlin.srcDir(...) }`;
  `sourceSets.test { kotlin.srcDir(...) }` is silently ignored too.
- **Huawei:** may block broadcasts to the app ("targets O+, restricted") — debug hooks use an
  invisible activity instead of a receiver.

## Toolchain

Versions: `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties`. AGP
with built-in Kotlin (no `kotlin-android` plugin), KSP for Room; sqlite-jdbc and
kotlinx-serialization-json only in `:dictbuilder` and `:dict` tests, never in the app; JDK 21
runs Gradle, bytecode targets Java 17. `./gradlew checkAll` runs every check that needs no
device: the JVM tests of `:fb2`, `:epub`, `:dict` and `:app` and `:app:lintDebug`. Lint's known
warnings: `ObsoleteSdkInt` (the `mipmap-anydpi-v26` folder) and newer Gradle / AGP versions
being available.
