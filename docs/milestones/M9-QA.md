# Milestone #9 — QA report

Devices: HUAWEI MatePad 10.4 (Android 10), baseline · Android 13 phone emulator
`HintReader_Phone_API33` (1080×2400 @ 480 dpi).

## Results

| Check | Result |
|---|---|
| JVM tests: `:fb2`, `:epub`, `:dict`, `:ai`, `:catalog`, `:app`; lint | ✅ 366/366 |
| Device tests (`scripts/device.sh instrumented`) on the tablet | ✅ 246/246 |
| Library, catalog, reader and migration tests on the phone emulator | ✅ 42/42 |
| T7: 31 corpus books give the same styled text before and after the common model | ✅ |
| T2: 24 EPUB files lose no text; on the tablet: contents, jump to a chapter, word lookup, notes, refusal of a protected book, opening from the file manager | ✅ |
| T3 on the tablet and the phone, light and dark; books with and without covers; empty library | ✅ |
| T4 on the tablet and the phone: order and covers/list kept after a restart; shelves by author and genre; search while typing | ✅ |
| T4: the update of the database on the tablet: 35 books, positions unchanged, genres read from the files | ✅ |
| T5 on the tablet and the phone, against the real site: popular books, authors, genres, search, search from the library, next part of a list, author of a book | ✅ |
| T5: download, "Read", "In library"; *The Count of Monte Cristo* (81 MB, 1,917 pages); a download goes on after its page is left; cancel and start again; connection lost during a download and before a list | ✅ |
| T5: nothing goes online before "Find books" is opened: bytes of the app counted by Android before and after using the library and the reader | ✅ 0 bytes |
| T1 on the phone with the fake AI server: "Translate" sends the sentence with the word marked, the answer shows the word's counterpart highlighted; the key is not in the log | ✅ |
| Phone: system font 150 %, small screen (720×1280 @ 320), landscape | ✅ after F5, F6 |
| "Translate" with a real AI service | PM checklist |
| Downloads from inside Russia | PM checklist |
| Release build 0.9.0 over the published 0.8.0 on the phone emulator: books, page, progress, font and history kept; genres of the old books found; a book found, downloaded and opened | ✅ |
| Release 0.9.0 (built by GitHub Actions) over 0.8.0 on the tablet: 11 books and their progress, the page being read, settings, 931 lookups | ✅ |

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | "Find books" opened at the end of the first part of the list and at once asked the site for the next one | C | Fixed |
| F2 | At the end of a list two parts were loaded instead of one, against the site's terms | C | Fixed |
| F3 | After a change of the order, or after opening the first book, the book on top was hidden above the list | C | Fixed |
| F4 | A download of a book with a number below 10 stopped the app | C | Fixed |
| F5 | On a phone on its side, the bars left a third of the screen for the books | C | Fixed: the bar moves to the left side |
| F6 | On a phone on its side, the lists and the search field ran under the camera | C | Fixed |
| F7 | A co-author stood before the main author on the page of a book | C | Fixed |
| F8 | The progress of laying out a book could step back by a few percent (older than M9) | C | Fixed |
| F9 | A download stops if the system closes the app, and starts again from zero | C | Accepted by the PM (B-75: won't do) |
| F10 | Settings and the dictionary sheet keep their old cold colours next to the warm library | C | Fixed (T8): one colour scheme for the whole app; checked on the tablet and the phone, light and dark |
| F11 | The library shows too many books, and too small | PM | Fixed (T9): the book being read and the few others that fit on the first tab, the rest under "All books"; plain lists of authors and genres |
| F12 | The search of "Find books" is hard to use: nothing is shown while typing | PM | → backlog [B-78](../BACKLOG.md#b-78--find-a-free-book-while-typing): stays as it is for now |
| F13 | Lists of the library could be seen through the area around the search field (new with T9) | PM | Fixed: one header for the library and "Find books" |
| F14 | The first tab of the library scrolled by a part of a row | PM | Fixed: it holds only the rows that fit |
| F15 | Books looked different in the library and in "Find books": size of the cover, height of the row | PM | Fixed: one row for both |

## PM checklist

In HintReader Dev on the tablet (test books):

1. Library: the look, the tabs, "All books" and their order, search.
2. Find books: pick a book by genre or by search, download it, read it.
3. Without a VPN, from Russia if possible: do the lists open, does a book download?
4. "Translate" in the dictionary sheet with your AI service.
5. F10: should Settings and the dictionary sheet get the library's colours? — **Yes, 2026-12-25.**
6. The answers for Google Play's data safety form change with this release
   ([store/LISTING.md](../store/LISTING.md)): the words searched for in the catalog are declared.
7. Approve M9, or name what must be fixed.
