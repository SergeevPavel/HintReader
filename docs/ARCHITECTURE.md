# Architecture

## Modules

| Module | Type | Responsibility |
|---|---|---|
| `:fb2` | Pure Kotlin/JVM library | FB2 parsing (`PullFb2Parser`) into an immutable document model (`Fb2Book`). No Android dependencies → fast JVM unit tests. |
| `:app` | Android application | Library (storage, import, UI), styling, pagination, reader UI. |

`:app` packages: `data` (Room: `AppDatabase`, `BookEntity`, `BookDao`), `library`
(`BookLibrary` — Android-free import/delete logic, JVM-tested; `LibraryRepository` — Android
wrapper), `reader/style` (`BlockStyler`, `Stylesheet`, `LayoutBlock` — Android-free, JVM-tested),
`reader/layout` (`TextLayoutFactory`, `Paginator`, `PageRenderer`, `Pagination` — tested on device),
`ui/*` (screens + ViewModels), `AppContainer` (manual dependency injection),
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
| FB2 parsing | Own streaming parser on `XmlPullParser` in pure-JVM `:fb2` | No well-maintained FB2 library; JVM module allows fast unit tests. `XmlPullParser` is built into Android (kxml2 in tests) and detects encoding from the XML declaration |
| Document model | Immutable sealed-class tree (`Block` / `Inline`) | Decouples parsing from layout; easy to test |
| Unknown markup | Unknown blocks skipped, unknown inline tags keep their content; stray text, loose verses and content outside sections accepted; HTML entities resolved | Real-world FB2 files are often non-conforming; never fail on them |
| Repairing real-world files | Done in the parser/styler, never by editing the stored file: preformatted plain-text paragraphs rebuilt (`Preformatted`), plain-text footnotes linked (`PlainFootnotes`), line-by-line conversions re-joined into paragraphs (`LineSplitParagraphs`), typography (em dashes, lost-`&` entities). Regexes spell out NBSP instead of relying on `\s` (it matches NBSP on Android/ICU but not on the JVM) | Common in lib.ru-style sources; JVM tests and device must behave the same |
| Zipped books | `Fb2Input.unwrap` detects ZIP by signature and streams the first `*.fb2` entry; the parser applies it automatically | Callers handle `.fb2` and `.fb2.zip` the same way |
| Parse modes | `Fb2ParseOptions`: full parse, or metadata only (skip bodies, decode only the cover) | Import must be fast for large books |
| Parser testing | Same test suite runs on the JVM (kxml2) and on the device (Android's parser) | The two XmlPullParser implementations can differ |
| Styling | `BlockStyler` flattens the FB2 tree into `LayoutBlock`s (text + spans, image, spacer) with resolved styles; container indents/italics accumulate; lengths in `em` | Pure Kotlin, testable without a device; paginator gets a simple flat list |
| Reading order | Cover (own page) → main body → notes bodies (new page); each top-level section starts a page | FBReader-like; no text is lost (tables shown as plain cells in M1) |
| Text layout | Android `StaticLayout` per paragraph (serif, justified, hyphenated in the book language, line spacing 1.15) built by one `TextLayoutFactory` for both measuring and drawing | Line breaking, hyphenation and justification for free; measured and drawn lines are identical |
| Pagination | Line-by-line page filling; collapsed block spacing; keep titles with the next lines; no orphans/widows; images shrink to ≥ 50 % to fit the page rest | Book-like pages, FBReader-style behaviour |
| Pagination memory | Pages store only slices (block, line range, position); layouts rebuilt on demand by `PageRenderer` (LRU cache) | Large books stay light in memory |
| Pagination speed | Phase 1: all text blocks laid out on 2 threads, keeping only `LineMetrics`; phase 2: page breaking per segment (split at forced breaks) in parallel | Android 10's text engine serialises layout internally: 2 threads are fastest on the tablet, 8 are slower. Real Russian books: ~0.6 M chars in ~2 s |
| Line breaking | `BREAK_STRATEGY_HIGH_QUALITY` + hyphenation | `BREAK_STRATEGY_SIMPLE` is ~3× faster but does not hyphenate on the baseline tablet (wide gaps in justified Russian text) |
| Page rendering | Pages drawn on a Canvas | Exact match between measured and drawn text |
| Position model | `(blockIndex, charOffset)` anchor, not page number | Survives re-pagination (rotation, future font settings) |
| Storage | Imported file copied to `filesDir/books/<sha256>.fb2[.zip]`, cover to `filesDir/covers/<sha256>.<ext>`; metadata in Room | File-picker URI permissions can be revoked; a private copy is reliable |
| Duplicates | Same SHA-256 of file content = same book (unique index) | Re-importing a renamed copy must not duplicate the book |
| DB migrations | Every schema change ships a migration (`MIGRATION_1_2`: position columns); no destructive fallback since `M1` | Users' libraries must survive app updates |
| Reading position | Stored per book as an anchor (`positionBlock`, `positionChar`), saved on each page turn on a serial app-wide scope | Independent of page size; the last write is not lost when the reader closes |
| Dependency injection | Manual `AppContainer` in the `Application` | Small app; no DI framework needed yet |
| Threading | Coroutines; parsing and pagination off the main thread | Large books (3–5 MB) must not block the UI |
| Reader screen | Page drawn on a Compose `Canvas` via `PageRenderer`; page geometry from the screen size (40 dp side margins, 20 sp text, footer 40 dp); system bars hidden, top bar overlaid (no re-pagination on toggle) | Full-screen reading like FBReader; page size stable while reading |
| Reading position in reader | `Anchor` of the current page start; re-pagination maps it to the new page index | Rotation/resize keep the place |
| Platform | minSdk 26, target/compile SDK 36; no Google Play services | Justified text needs API 26; baseline device (Huawei) has no GMS |

## Toolchain
Gradle 8.13, AGP 8.11.1, Kotlin 2.0.21, Compose BOM 2024.09.00 (see
`gradle/libs.versions.toml`). Chosen because they were already cached locally; the upgrade is
backlog item [B-8](BACKLOG.md#b-8--upgrade-the-toolchain).
