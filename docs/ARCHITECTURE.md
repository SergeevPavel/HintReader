# Architecture

## Modules

| Module | Type | Responsibility |
|---|---|---|
| `:fb2` | Pure Kotlin/JVM library | FB2 parsing (`PullFb2Parser`) into an immutable document model (`Fb2Book`). No Android dependencies → fast JVM unit tests. |
| `:app` | Android application | Library (storage, import, UI), styling, pagination, reader UI. |

`:app` packages: `data` (Room: `AppDatabase`, `BookEntity`, `BookDao`), `library`
(`BookLibrary` — Android-free import/delete logic, JVM-tested; `LibraryRepository` — Android
wrapper), `reader/style` (`BlockStyler`, `Stylesheet`, `LayoutBlock` — Android-free, JVM-tested),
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
| Zipped books | `Fb2Input.unwrap` detects ZIP by signature and streams the first `*.fb2` entry; the parser applies it automatically | Callers handle `.fb2` and `.fb2.zip` the same way |
| Parse modes | `Fb2ParseOptions`: full parse, or metadata only (skip bodies, decode only the cover) | Import must be fast for large books |
| Parser testing | Same test suite runs on the JVM (kxml2) and on the device (Android's parser) | The two XmlPullParser implementations can differ |
| Styling | `BlockStyler` flattens the FB2 tree into `LayoutBlock`s (text + spans, image, spacer) with resolved styles; container indents/italics accumulate; lengths in `em` | Pure Kotlin, testable without a device; paginator gets a simple flat list |
| Reading order | Cover (own page) → main body → notes bodies (new page); each top-level section starts a page | FBReader-like; no text is lost (tables shown as plain cells in M1) |
| Text layout | Android `StaticLayout` per paragraph + own page breaker | Line breaking, hyphenation and justification for free; we control pagination |
| Page rendering | Pages drawn on a Canvas | Exact match between measured and drawn text |
| Position model | `(blockIndex, charOffset)` anchor, not page number | Survives re-pagination (rotation, future font settings) |
| Storage | Imported file copied to `filesDir/books/<sha256>.fb2[.zip]`, cover to `filesDir/covers/<sha256>.<ext>`; metadata in Room | File-picker URI permissions can be revoked; a private copy is reliable |
| Duplicates | Same SHA-256 of file content = same book (unique index) | Re-importing a renamed copy must not duplicate the book |
| DB migrations | Destructive until the first release (`M1` tag), real migrations after | No user data to preserve during development |
| Dependency injection | Manual `AppContainer` in the `Application` | Small app; no DI framework needed yet |
| Threading | Coroutines; parsing and pagination off the main thread | Large books (3–5 MB) must not block the UI |
| Platform | minSdk 26, target/compile SDK 36; no Google Play services | Justified text needs API 26; baseline device (Huawei) has no GMS |

## Toolchain
Gradle 8.13, AGP 8.11.1, Kotlin 2.0.21, Compose BOM 2024.09.00 (see
`gradle/libs.versions.toml`). Chosen because they were already cached locally; upgrading is
a known, low-priority technical-debt item.
