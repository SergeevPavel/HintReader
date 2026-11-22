# Architecture

## Modules

| Module | Type | Responsibility |
|---|---|---|
| `:fb2` | Pure Kotlin/JVM library | FB2 parsing (`PullFb2Parser`) into an immutable document model (`Fb2Book`). No Android dependencies → fast JVM unit tests. |
| `:app` | Android application | Library (storage, import, UI), styling, pagination, reader UI. |

App name **HintReader**, application ID and code packages `com.hintreader.*` (renamed from
BookReader / `com.bookreader.*` on 2026-11-21, before any release; the old install is not migrated).

`:app` packages: `data` (Room: `AppDatabase`, `BookEntity`, `BookDao`), `library`
(`BookLibrary` — Android-free import/delete logic, JVM-tested; `LibraryRepository` — Android
wrapper), `reader/style` (`BlockStyler`, `Stylesheet`, `LayoutBlock` — Android-free, JVM-tested),
`reader/layout` (`TextLayoutFactory`, `Paginator`, `PageRenderer`, `Pagination` — tested on device),
`ui/*` (screens + ViewModels), `settings` (`Settings`: DataStore), `AppContainer` (manual dependency injection),
`debug` (debug-build-only tooling in `app/src/debug`).

## Components (target state for M1)

```
┌──────────────────────────── :app (Android) ────────────────────────────┐
│  ui/library   LibraryScreen ── LibraryViewModel ──┐                    │
│  ui/reader    ReaderScreen  ── ReaderViewModel ───┤                    │
│                    │  draws Page                  ▼                    │
│  reader/layout  Paginator (StaticLayout) ◄── BookRepository ── Room DB │
│                    ▲                              │  (books, positions)│
│  reader/style   BlockStyler (FB2 → styled text)   │  app-private files │
└────────────────────┼──────────────────────────────┼────────────────────┘
                     │                              │
              ┌──────┴──────────── :fb2 (pure Kotlin/JVM) ───────────┐
              │  PullFb2Parser → Fb2Book (document model)            │
              └──────────────────────────────────────────────────────┘
```

Data flow when reading: file → `PullFb2Parser` → `Fb2Book` → `BlockStyler` → styled
`LayoutBlock`s → `Paginator` (page size, text paint) → `Page`s → drawn by `ReaderScreen`.

## Decisions

| Area | Decision | Why |
|---|---|---|
| UI | Jetpack Compose + Material 3, single Activity, Navigation-Compose | Modern standard, fast iteration |
| Settings (B-12) | Jetpack DataStore (preferences), one `Settings` class exposing flows; theme = Light / Dark / System (default). `MainActivity` reads the theme before the first frame, provides `LocalDarkTheme` and sets the system bar style from it | No Play services needed; reading the tiny file synchronously once avoids a flash of the wrong theme; screens and the reader's page colours follow the app theme, not the device's |
| Reading text settings (B-14) | Font size (14–28 sp steps, default 18) and font (`serif`, `sans`, `literata`, `pt-serif`) in `Settings`; part of `PageGeometry` (so of the pagination cache key). In the reader, ⚙ opens a bottom sheet without scrim over the page, which re-paginates at once (T3 partial pages); the full Settings screen shows a preview | The effect is seen on the real page while choosing (PM, T6-Q1) |
| Reading fonts | `ReaderFonts`: system serif/sans, bundled Literata (variable, weight 400/700, `opsz` 12) and PT Serif (4 static files) in `assets/fonts` (SIL OFL 1.1, licence texts alongside; +3.3 MB). Bold/italic runs get the family's real faces via a `MetricAffectingSpan` per run (`StyleSpan` would synthesize them; `TypefaceSpan(Typeface)` needs API 28) | Full Cyrillic, designed for long reading; real bold/italic look right |
| Line spacing per font (B-28) | The line-spacing multiplier is scaled by the font's own line height (font metrics) so every font gets the system serif's pitch (×1.35 for prose, ×1.0 for verses) | Fonts' natural line heights differ (serif 1.17 em, PT Serif 1.32, Literata 1.49): bundled fonts were up to 27 % airier |
| FB2 parsing | Own streaming parser on `XmlPullParser` in pure-JVM `:fb2` | No well-maintained FB2 library; JVM module allows fast unit tests. `XmlPullParser` is built into Android (kxml2 in tests) and detects encoding from the XML declaration |
| Document model | Immutable sealed-class tree (`Block` / `Inline`) | Decouples parsing from layout; easy to test |
| Unknown markup | Unknown blocks skipped, unknown inline tags keep their content; stray text, loose verses and content outside sections accepted; HTML entities resolved | Real-world FB2 files are often non-conforming; never fail on them |
| Repairing real-world files | Done in the parser/styler, never by editing the stored file: preformatted plain-text paragraphs rebuilt (`Preformatted`), plain-text footnotes linked (`PlainFootnotes`), line-by-line conversions re-joined into paragraphs (`LineSplitParagraphs`), typography (em dashes, lost-`&` entities). Regexes spell out NBSP instead of relying on `\s` (it matches NBSP on Android/ICU but not on the JVM) | Common in lib.ru-style sources; JVM tests and device must behave the same |
| Zipped books | `Fb2Input.unwrap` detects ZIP by signature and streams the first `*.fb2` entry; the parser applies it automatically | Callers handle `.fb2` and `.fb2.zip` the same way |
| Parse modes | `Fb2ParseOptions`: full parse, or metadata only (skip bodies, decode only the cover) | Import must be fast for large books |
| Parser testing | Same test suite runs on the JVM (kxml2) and on the device (Android's parser) | The two XmlPullParser implementations can differ |
| Styling | `BlockStyler` flattens the FB2 tree into `LayoutBlock`s (text + spans, image, spacer) with resolved styles; container indents/italics accumulate; lengths in `em` | Pure Kotlin, testable without a device; paginator gets a simple flat list |
| Reading order | Cover (own page) → main body → notes bodies (new page); each top-level section starts a page | Conventional e-reader order; no text is lost (tables shown as plain cells in M1) |
| Text layout | Android `StaticLayout` per paragraph (serif, justified, hyphenated in the book language, line spacing 1.35) built by one `TextLayoutFactory` for both measuring and drawing | Line breaking, hyphenation and justification for free; measured and drawn lines are identical |
| Over-stretched justification (B-4) | A justified paragraph is set ragged when justifying would widen a word gap by > 2.5 em (lines with ≤ 4 gaps are measured, on the text without leading-margin spans) | Phone widths: front matter, URLs and one-gap lines stretched to 3–4 em. Measured: > 1.5 em in ~15 % of phone paragraphs (too many to set ragged), > 2.5 em in 3–4 %; tablet ~0.03 % |
| Verses (B-4) | Wrapped verse lines continue with a 1.5 em hanging indent at single line spacing | One-line verse blocks get no spacing below them, so a continuation at 1.35 sat further away than the next verse |
| Placeholder section titles (B-3) | When 3+ sibling sections share a title and a section starts with a short all-bold paragraph, that paragraph names the chapter in the TOC and footer; the page is unchanged | az.lib.ru Chekhov: every story is titled "Примечания" by the converter; the real title is the bold first paragraph. No text moved or lost; only Chekhov is affected in the corpus (97 of 98 sections; one has broken markup) |
| Pagination | Line-by-line page filling; collapsed block spacing; keep titles with the next lines; no orphans/widows; images shrink to ≥ 50 % to fit the page rest | Book-like pages, conventional e-reader behaviour |
| Pagination memory | Pages store only slices (block, line range, position); layouts rebuilt on demand by `PageRenderer` (LRU cache) | Large books stay light in memory |
| Pagination speed | Phase 1: all text blocks laid out on 2 threads, keeping only `LineMetrics`; phase 2: page breaking per segment (split at forced breaks) in parallel | Android 10's text engine serialises layout internally: 2 threads are fastest on the tablet, 8 are slower. Real Russian books: ~0.6 M chars in ~2 s |
| Opening a book (B-1, T3) | 0. A saved pagination (`PaginationCache`) for this book and key → complete at once. Otherwise: 1. `Paginator.pagesFrom(anchor)`: a few pages forward from the reading position, laying out only the blocks they need (~30–100 ms), shown at once (`Ready.complete = false`: footer "…", no TOC); 2. `paginateSegmentOf(anchor)`: the exact pages of the current segment (usually a chapter) are put in front, so turning back works; 3. the full pagination, reusing the segment's layout; then saved. Back turns that reach before the known pages are queued; partial pages are extended ahead while reading forward | Page breaking looks only forward and every page starts from the same state, so partial pages equal the full pagination's pages from a page start (device tests). Segments can be 0.5 M chars (Dead Souls), which is why the forward pages come first |
| Pagination cache | `filesDir/pagination/<book sha256>/<key digest>.bin`: all slices of all pages (~0.4 MB for 1076 pages); key = geometry + text settings + app install (version code + install time) + `Build.FINGERPRINT`; at most 4 per book (most recently used); validated against the book on load (block kinds, text lengths); deleted with the book | Any app install or OS update empties it, so parser/styler/paginator changes or new system fonts can never meet a stale pagination; pages are plain data, cheap to read (~35 ms) |
| Typography / footnote scanning speed | Plain loops and trigger-character checks instead of regexes on every paragraph (dashes, broken entities, footnote references) | Regexes took ~80 % of styling and ~45 % of parsing; styling of War and Peace vol. 4: 130 → 13 ms on the JVM |
| Line breaking | `BREAK_STRATEGY_HIGH_QUALITY` + hyphenation | `BREAK_STRATEGY_SIMPLE` is ~3× faster but does not hyphenate on the baseline tablet (wide gaps in justified Russian text) |
| Page rendering | Pages drawn on a Canvas | Exact match between measured and drawn text |
| Position model | In memory: `Anchor (blockIndex, charOffset)` of the styled book, not a page number. Stored: `BookPosition` = letters/digits before the point + the next 32 letters/digits as context; `PositionIndex` maps both ways (nearest context occurrence wins, else the count) | Anchors survive re-pagination (rotation, font settings); stored positions also survive parser/styler changes that re-split blocks, dashes or whitespace (B-2) |
| Storage | Imported file copied to `filesDir/books/<sha256>.fb2[.zip]`, cover to `filesDir/covers/<sha256>.<ext>`, saved paginations in `filesDir/pagination/<sha256>/`; metadata in Room | File-picker URI permissions can be revoked; a private copy is reliable |
| Duplicates | Same SHA-256 of file content = same book (unique index) | Re-importing a renamed copy must not duplicate the book |
| DB migrations | Every schema change ships a migration (`MIGRATION_1_2`: position columns; `MIGRATION_2_3`: stable positions); no destructive fallback since `M1` | Users' libraries must survive app updates |
| Reading position | Stored per book as `positionOffset`, `positionContext`, `readingProgress` (0..1), saved on each page turn on a serial app-wide scope. M1 positions (`positionBlock`, `positionChar`) are read while `positionOffset` is null and converted the first time the book opens | Independent of page size and of styling changes; the last write is not lost when the reader closes |
| Dependency injection | Manual `AppContainer` in the `Application` | Small app; no DI framework needed yet |
| Threading | Coroutines; parsing and pagination off the main thread | Large books (3–5 MB) must not block the UI |
| Reader screen | Page drawn on a Compose `Canvas` via `PageRenderer`; page geometry from the screen size (40 dp side margins, 18 sp text, footer 40 dp); reading colours `#9E9E9E` on `#232323` (dark, 5.9:1) / `#4A3F33` on `#F2E7D3` (light sepia, 8.4:1), chosen by the PM from candidates on the tablet (B-11), following the app theme (`LocalDarkTheme`); system bars hidden, top bar overlaid (no re-pagination on toggle) | Full-screen reading; page size stable while reading |
| Reader bottom bar (B-15) | Shown with the top bar: chapter, a `Slider` over all pages (page = round(fraction × (N−1))), `X / N` opening "Go to page"; while dragging, the chapter line and `X / N` show the target (no popup, PM), the jump happens on release (`goToPage`, saves the position); disabled until the whole book is paginated; the bar's `Surface` keeps touches from the page (no manual consuming, see pitfalls) | M2 T7 starting point; final layout settled with the PM on the tablet |
| Footnote popups (B-7) | A tap is first tested against note marks (`PageRenderer.noteAt`: each mark's box enlarged by 20 dp, nearest wins), then the middle third toggles the bars. `StyledBook.note(href)`: blocks from the link target to the next anchored block (FB2 note sections and recovered plain-text notes alike), shown in a modal bottom sheet (half height, expandable, scrollable) in the reading font | Marks are tiny superscripts; one lookup serves both kinds of notes |
| Slide page turn (B-10) | A pager (`PageSlider`): one continuous position `scroll` in pages is the single source of truth for the screen; page `i` sits at `(i − scroll) × width` in its own layer, and the pages around `round(scroll)` are composed. A drag moves it (`dragScroll`; rubber band past the first/last page); a release picks a whole page (`settlePage`: a fling > 300 dp/s or a drag past 15 % of the width — measured on this gesture — turns one page from the start page; PM: ⅓ and 600 dp/s were too long) and animates there with a critically damped spring started at the finger's velocity (~0.3 s, smooth arrival). A drag during a settle just takes over the position (the start page is the settle's target), so fast flicking never drops a swipe or jumps. The view model is told the target page at release (`showPage`: footer, saved position, pages kept ready ahead); index changes it did not cause are applied during composition before drawing: jumps snap, re-pagination keeps the shown page in place and slides on to the reader's page (queued turns back). Layers are positioned from the measured width at placement (`placeWithLayer`) | First version (offset + base page + the view model's lagging index, three sources of truth) dropped swipes, blinked and jumped back. Per-page layers: 3.8 % janky frames vs 18 % when redrawing both pages per frame |
| Keep screen on (B-21) | `KeepScreenOn` in the reader sets `View.keepScreenOn` and clears it 10 min after the last touch (`ReaderIdleLimit`); touches are observed on the reader's root in the `Initial` pass without consuming them (`onAnyTouch`); cleared when the reader leaves composition | The window flag, not a wake lock: no permission, and it ends with the window. Touches inside bottom sheets (separate windows) do not restart the limit; a page turn does |
| Library reading progress (B-17) | Saved with every position: letters and digits up to the **end** of the page on screen, relative to the main text (`StyledBook.notesStart`: notes bodies do not count). The last page of the main text gives exactly 1 → "Finished"; the percentage is rounded down. No progress stored (never turned a page) → nothing shown | Known without paginating; a page-start measure never reaches 100 %, and nobody pages through the notes at the end of a book |
| Open from other apps (B-18) | `MainActivity` takes `VIEW` (content URIs) and `SEND` for the FB2 MIME types plus `application/zip` and `application/octet-stream` (file managers and messengers rarely know FB2: the tablet's file manager sends `.fb2` as `*/*`). The navigation host pops back to the library, which imports the file (`LibraryViewModel.open`: a duplicate is found by hash) and opens the book; a file that is not FB2 gets the usual message. The import reads the stream at once, while the URI grant of the activity is valid | One import path for the picker and other apps; generic types are needed to be offered at all, the import rejects what is not FB2 |
| Book details (B-19) | Long-press on a library row: a menu (Details / Delete) at the row's text; the row is highlighted while it is open. The details screen shows the row's data live from Room (progress; leaves when the book is deleted) plus `BookDetails` read from the stored file's `<description>` when the screen opens (parser without bodies and binaries: annotation as plain paragraphs, genre codes → English names, language code → English name, translators, `publish-info` publisher/year). Read opens the reader over the library (Back → library) | Nothing new to store or migrate; the description is cheap to read on demand |
| Release build (B-20) | `release`: R8 + resource shrinking, not debuggable, version `0.<milestone>.<patch>`, shown at the bottom of Settings (from `PackageInfo`, no BuildConfig). Signed with a key outside the repo (`~/.hintreader/release.properties`), which is a copy of the debug key the app was first installed with: Android updates an app only with the same key, so releases install over existing installs and keep the library. Process: [RELEASE.md](RELEASE.md) | No store publishing planned; a new key would have cost the PM's library. Release opens a book ~2× faster to the first page than debug |
| Development app (B-32) | The `debug` build is a separate app, "HintReader Dev": `applicationIdSuffix .dev`, `versionNameSuffix -dev`, its own label and icon ground (`app/src/debug/res`), its own data. Its database may be dropped (`fallbackToDestructiveMigration(dropAllTables = true)` when the app is debuggable, which also covers downgrades); the release always migrates. Room schemas are exported to `app/schemas/` (from version 3) for migration tests | PM, 2026-11-22: development builds must not touch the PM's library. Detected at runtime (`FLAG_DEBUGGABLE`) rather than BuildConfig, which is off. `fallbackToDestructiveMigrationOnDowngrade` must not be added: it switches "migration required" back on (verified on the tablet) |
| App icon (B-13) | Adaptive icon as vector drawables only (`mipmap-anydpi-v26`, minSdk 26: no PNG fallbacks): background, foreground (book lifted 2.5 units for optical centring) and a monochrome layer for themed icons where each page is one even-odd path with its lines as holes (shapes drawn in transparent paint over opaque ones would not cut) | Sharp at every size and density; themed icons keep the text lines visible |
| Reading position in reader | `Anchor` of the current page start; re-pagination maps it to the new page index | Rotation/resize keep the place |
| Visual reference | Reference apps chosen by the PM: one for behaviour and default styles, one for the look: looser line spacing, 0.5 em between paragraphs, soft colours | PM decisions in M1 |
| Typography | At display time (styler): stand-alone `--`/`---` → em dash bound to the previous word with NBSP (no line starts with a dash; dialogue dashes are *not* bound to the next word — justification stretched that unit); lost-`&` entities repaired | Real-world sources; reversible, files untouched |
| Table of contents | Left `ModalNavigationDrawer` opened only by ☰ (gestures disabled: they would conflict with page swipes); top-level entries; page = `Pagination.pageOfBlock` (robust to dropped spacers); current chapter = chapter of the page's first line, like the footer | M1 T9 spec |
| Opening a book by id | `MainActivity` (singleTop) accepts `--el bookId <id>`; the reader records `lastOpenedAt` itself | Device tests open books without tapping list rows; any entry point updates the library order |
| Platform | minSdk 26, targetSdk 37, compileSdk 37.2 (AndroidX/Compose 2026 require the 37.1+ platform; AGP downloads it); no Google Play services | Justified text needs API 26; baseline device (Huawei) has no GMS |

## Implementation pitfalls (learned the hard way)

- **Regex `\s` and NBSP:** `\s` matches U+00A0 on Android (ICU) but not on the JVM — spell NBSP
  out (`[\s\u00A0]`) in any pattern shared by JVM tests and the app.
- **StaticLayout line spacing:** no extra spacing after a paragraph's last line, so without
  explicit paragraph spacing paragraph gaps look smaller than line gaps.
- **Line breaking on Android 10:** `BREAK_STRATEGY_SIMPLE` silently skips hyphenation; layout
  does not scale beyond ~2 threads (text engine serialises work).
- **Compose drawer:** the drawer sheet must always be composed at its full width — with empty
  content while loading it measured 0 wide and stayed drawn open (taps hit invisible rows).
- **System bars on rotation:** the old activity's cleanup can re-show bars after the new one hid
  them; skip the cleanup when `isChangingConfigurations` and re-apply on window focus.
- **Ordering of background writes:** writes launched per event may finish out of order on a
  parallel dispatcher; save the *latest* value under a lock (reading position).
- **Room:** DAO parameter names end up in generated Java — no Java keywords (`char`).
- **AGP built-in Kotlin:** Kotlin source dirs added to a source set must go to
  `kotlin.directories`, not `java` — otherwise they are silently not compiled (the shared
  `:fb2` tests vanished from the device run: 21 instead of 66 tests).
- **Consuming pointer events in a parent** cancels the children's tap and drag detectors
  (they check for consumption in the final pass): the T7 slider could not be dragged and taps
  were lost. To keep touches from views below, rely on `Surface` (it blocks them already).
- **`graphicsLayer { size }` is 0 on the layer's first run:** a layer positioned from it is
  drawn at 0 for a frame — a page entering during a turn covered the shown one (blinks, and
  "jumps back" when turning back). Position from the measured size at placement
  (`placeWithLayer` in `Modifier.layout`).
- **Measuring line widths:** `Layout.getDesiredWidth` on text with a `LeadingMarginSpan` adds
  the indent to every measured range; `getLineLeft/Right/Width` ignore indents or justification.
  Measure on text without margin spans; in tests, check what is drawn (render to a bitmap).
- **Instrumented tests:** no backtick names with spaces (DEX < API 30); run with
  `scripts/device.sh instrumented`, not `connectedAndroidTest` (which uninstalls the app).
- **Huawei:** may block broadcasts to the app ("targets O+, restricted") — debug hooks use an
  invisible activity instead of a receiver.
- **Block indices are not stable** across changes to parsing/styling: never store them for
  anything long-lived; store a `BookPosition` instead (B-2).

## Toolchain
Gradle 9.9.2, AGP 9.5.2 with built-in Kotlin (no `kotlin-android` plugin), Kotlin 2.4.21,
KSP 2.3.14, Compose BOM 2026.11.01, Room 2.8.5 (see `gradle/libs.versions.toml`); JDK 21 runs
Gradle, bytecode targets Java 17. Upgraded in M2 T1 (2026-11-21). `./gradlew :app:lintDebug`
is clean except the missing launcher icon (M2 T14).
