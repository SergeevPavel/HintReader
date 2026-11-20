# Milestone #1 — Plan of Work

## Goal

A user can add FB2 books from the device, see them in a library, open one and read it
as screen-sized pages, with "current page / total pages" shown at all times.
Basic FB2 constructions render correctly.

**Baseline device:** 10" tablet, portrait — HUAWEI MatePad 10.4 (BAH3-W59, Android 10 / API 29,
1200×2000 px, 320 dpi, no Google Play services). Layout defaults and performance measurements
use this device; the API 37 tablet emulator is a secondary target (see docs/EMULATOR.md); phones must still work.

## Architecture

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

Key decisions:

| Area | Decision | Why |
|---|---|---|
| UI | Jetpack Compose + Material 3, single Activity, Navigation-Compose | Modern standard, fast iteration |
| FB2 parsing | Own streaming parser on `XmlPullParser` in a separate pure-JVM module `:fb2` | No good maintained FB2 libs; JVM module = fast unit tests without emulator |
| Document model | Immutable sealed-class tree (`Block` / `Inline`) | Decouples parsing from layout; easy to test |
| Text layout | Android `StaticLayout` per paragraph + own page breaker | Gives line breaking, hyphenation (API 23+), justification (API 26+) for free; we control pagination |
| Page rendering | Pages drawn on a `Canvas` (Compose `Canvas` / `drawIntoCanvas`) | Exact match between measured and drawn text |
| Position model | `(blockIndex, charOffset)` anchor, not page number | Survives re-pagination (rotation, font changes later) |
| Storage | Imported file copied into app-private storage; metadata in Room | SAF URI permissions can be revoked; private copy is reliable |
| Threading | Coroutines; parsing and pagination on `Dispatchers.Default` | Large books (3–5 MB) must not block UI |
| minSdk | 26 | Justified text; covers ~97% devices |

## Task decomposition

Status: ✅ done · ⬜ todo. Estimates are relative size (S/M/L).

### T0. Scaffolding ✅
- Gradle project with version catalog, modules `:app` and `:fb2`, Gradle wrapper 8.13.
- `:fb2` document model, parser skeleton (title-info, sections, titles, paragraphs,
  subtitle, empty-line, strong, emphasis) + 3 unit tests.
- App shell: theme, navigation, Library screen (empty state, "+" opens system file picker),
  Reader placeholder. Verified: builds, tests pass, launches on API 37 emulator.

### T1. FB2 parser — full "basic" construction set (M)
- **Must have:** `title`, `subtitle`, `p`, `empty-line`, `poem`/`stanza`/`v`, `strong`, `emphasis`
  (plus nested `section` as structural necessity).
- **Nice to have** (may be deprioritized if costly): `epigraph`, `cite`, `text-author`,
  block `image`, `annotation`, cover.
- `.fb2.zip` input: open the first `*.fb2` entry of the archive (streamed, no temp file).
- `<binary>` decoding (base64 images), `coverpage`, `annotation`, `sequence`.
- Links (`<a l:href>`), notes body (`<body name="notes">`), `id` attributes for anchors.
- Encodings: UTF-8, windows-1251, KOI8-R, UTF-16 (via XML declaration / BOM).
- Robustness: tolerate common real-world errors (unknown tags, stray text, missing description).
- Tests: one fixture per construction + encoding fixtures + a malformed-file fixture.

### T2. Library persistence & import (M)
- Room DB: `books(id, title, authors, series, coverPath, filePath, fileHash, addedAt, lastOpenedAt)`.
- Import use case: SAF `OpenDocument` (`.fb2` and `.fb2.zip`) → copy to `filesDir/books/` → parse description only
  (fast path, stop before `<body>`) → extract cover to file → insert row.
- Duplicate detection by content hash; user-facing errors for non-FB2 / broken files.
- Unit tests for repository logic.

### T3. Library screen (S)
- List of books: cover thumbnail (placeholder if none), title, author(s), series.
- "+" FAB import with progress indicator and error snackbar.
- Tap opens reader; long-press → delete from library (with confirmation).
- Sort: last opened first, then added date.

### T4. Styling: FB2 model → styled text blocks (M)
- `BlockStyler` turns the `Fb2Book` tree into a flat list of `LayoutBlock`s:
  `CharSequence` with spans (bold/italic/…) + block style (font scale, alignment,
  first-line indent, left/right margins, space before/after, page-break-before).
- Default stylesheet modelled on FBReader's defaults (e.g. titles centered & bold,
  epigraphs right-indented italic, poems indented, text-author right aligned).
- Unit tests on the produced block list (no rendering).

### T5. Pagination engine (L) — the core
- Input: list of `LayoutBlock`s + page size (width/height minus margins) + base text paint.
- Build `StaticLayout` per block (justified, hyphenation on), lazily and cached.
- Page breaker: fill page line-by-line, split paragraphs across pages, apply
  spacing, `page-break-before` for top-level sections, avoid orphan titles at page bottom.
- Images: scale to fit page width/height, never split; own page if too tall.
- Output: `Page(startAnchor, endAnchor, fragments)`; page index ↔ anchor lookup.
- Full-book pagination (decision for M1); runs off the main thread with a progress indicator.
  The reader opens once pagination completes. To be revisited based on measurements.
- Measure & log: parse time, pagination time, page count (baseline tablet emulator,
  small and ~3 MB books). Target to verify: full pagination of a 1 MB-text book < 3 s.
- Instrumented tests: deterministic page count for fixtures; no lost/duplicated text across page boundaries.

### T6. Reader screen (M)
- Full-screen page renderer drawing the current `Page`.
- Navigation: horizontal swipe for next/prev page, no animation.
- Footer status line: `current / total` page (and book title / chapter title — FBReader-style).
- Tap center → show/hide top bar (back button, title).
- Re-paginate on size change (rotation, split screen) keeping the current anchor.

### T7. Reading position (S)
- Save anchor on page change (debounced) and on leave; restore on open.

### T8. Test corpus & QA pass (S)
- Collect public-domain FB2 books (Russian & English; small and ~3 MB) into a test corpus.
- Manual QA checklist per construction, rotation, large book, broken file.
- Fix list → done criteria below.

### Suggested order

```
T1 ─┬─► T4 ──► T5 ──► T6 ──► T7 ──► T8
T2 ─┴─► T3
```
T1/T2 can go in parallel; T5 is the critical path and largest risk.

## Definition of Done (Milestone #1)
- Can import ≥ 1 FB2 file from device storage; it appears in the library with title/author/cover and survives app restart.
- Opening a book shows correctly paginated text fitting the screen width; no text lost between pages.
- "Page X / N" visible and correct; X updates on page turn.
- All agreed basic constructions render per the default stylesheet.
- Reading position is restored when a book is reopened (also after app restart).
- `.fb2.zip` books import and open the same as `.fb2`.
- Unit tests green; manual QA checklist passed on the baseline tablet (portrait), smoke-checked on a phone.
- Milestone commit tagged `M1`.

## PM decisions (2026-11-20)

1. **Basic constructions:** must-have = titles, subtitles, paragraphs, empty lines, poems,
   bold, italic. Others in the T1 list are nice-to-have and may be deprioritized.
2. **`.fb2.zip`:** in M1 scope.
3. **Reading position:** in M1 scope (T7).
4. **Page turning:** swipe only, no animation.
5. **Total pages:** exact, via full-book pagination; revisit after performance measurements.
6. **Font size / theme settings:** out of M1 (fixed defaults, system light/dark).
7. **Baseline device:** 10" tablet, portrait.
8. **Git:** logical commit history; completed milestones are tagged (`M1`, `M2`, ...).
