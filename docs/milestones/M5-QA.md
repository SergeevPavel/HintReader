# Milestone #5 — QA report

Devices: HUAWEI MatePad 10.4 (Android 10), baseline · Phone emulator `Medium_Phone_API_37.0`
(Android 17, 1080×2400 @ 420 dpi), other screens emulated on it with `wm size` /
`wm density` / font scale · The PM's realme 8 (RMX3085, Android 13, 1080×2400), where the
reported bugs were seen.

## Results

| Check | Result |
|---|---|
| JVM tests: `:fb2`, `:dict`, `:app` (incl. `PageMarginsTest`, `CorpusTest`) | ✅ 205/205 |
| Device tests (`scripts/device.sh instrumented`) on the tablet and the Android 17 emulator | ✅ 160/160 on both. One tablet run right after reconnecting the cable failed two `NoteSheetTest` cases (Espresso waited for window focus); they passed twice alone and in a full rerun |
| `WordHitTest` on the realme 8 and the Android 13 emulator | ✅ 9/9 on both |
| Lint | ✅ no new warnings (the old `ObsoleteSdkInt`, `AndroidGradlePluginVersion`) after fixing two `UseKtx` |
| Release 0.5.0 (code 6) over 0.4.0 on the tablet: library unchanged (The Hobbit 10 %, HPMOR 24 %, Lord of the Rings 1 %, War and Peace 1 0 %), The Hobbit opens at 36/322 and comes back there after a turn, Settings "Version 0.5.0" with the PM's settings (Literata, 18, Light), no crash, left at the library | ✅ |
| Release 0.5.0 over 0.4.0 on the realme 8: library unchanged (Harry Potter 4 %, Dune 29 %), Harry Potter opens at 15/352 with 16 dp margins, no crash, left at the library | ✅ |

## Device matrix (T4)

| Configuration | Screen | Result |
|---|---|---|
| Medium phone, gesture navigation | 1080×2400 @ 420 dpi (411×914 dp) | margins too big (F2) |
| Medium phone, hole cutout, 3-button navigation | 1080×2400 @ 420 dpi | middle taps toggle the bars, no re-pagination; fast 11–27 dp twitches do not turn the page |
| Medium phone, font scale 1.3 | 1080×2400 @ 420 dpi | hyphenated lines: highlight exact after B-50 |
| Stock Android 13 emulator (`HintReader_Phone_API33`) | 1080×2400 @ 480 dpi (360×800 dp) | `WordHitTest` green (before the realme fix too) |
| realme 8 (the PM's phone, HintReader Dev) | 1080×2400 @ 480 dpi, 110 px top cutout, 3-button navigation | highlight off for the bundled fonts until the drawn-line check (B-50); `WordHitTest` green after it. Final build: 16 dp margins (Alice 188 pages), four middle taps → one pagination, page in place; *when* low on the page highlighted exactly, page moved above the sheet, no bars; text not justified (F8) |
| realme 8 as configured (density 480) | 1080×2400 @ 480 dpi (360×800 dp) | margins too big (F2); sheets bring the bars back (F6) |
| Small phone | 720×1280 @ 320 dpi (360×640 dp) | as above; no other problem |
| Large phone | 1440×3120 @ 560 dpi (411×891 dp) | as the medium phone |
| 7" tablet, portrait | 1200×1920 @ 240 dpi (800×1280 dp) | ~110 characters per line (F4) |
| Foldable, inner screen | 1840×2208 @ 420 dpi (701×841 dp) | ~95 characters per line (F4); the taskbar covers the sheet's bottom while it scrolls (the end stays reachable) |
| Medium phone, landscape | 2400×1080 @ 420 dpi | ~95 characters per line (F4); dictionary sheet opens very low (F5) |

All: one pagination per opening (no re-pagination on bar toggles), no crashes. Not covered:
Android 11, 12 and 14.

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | Highlight shifted sideways on the phone | PM | Fixed ([B-50](../BACKLOG.md#b-50--highlight-exactly-the-pressed-word-on-phones)) |
| F2 | Margins too big on the phone | PM | Fixed ([B-51](../BACKLOG.md#b-51--page-margins-that-fit-a-phone-screen)) |
| F3 | A tap in the middle turns the page on the phone | PM | Fixed ([B-52](../BACKLOG.md#b-52--a-tap-in-the-middle-of-the-page-never-turns-it)) |
| F4 | Wide screens (7" tablet portrait, foldable, phone landscape): 95–110 characters per line, tiring to read | C | Fixed in T2 (column at most 36 em, centred) |
| F5 | Landscape phone: the dictionary sheet opens at half of a short screen, showing only the headword and one sense | C | Fixed ([B-54](../BACKLOG.md#b-54--a-dictionary-article-readable-in-landscape-at-first-sight)) |
| F6 | An open dictionary or footnote sheet brings the status and navigation bars back over the page (the sheet is its own window) | C | Fixed ([B-53](../BACKLOG.md#b-53--keep-the-system-bars-hidden-while-a-sheet-is-open)) |
| F7 | Opening a book from another app while another book is open shows the status bar over the page until the next tap in the middle (seen on the tablet with `device.sh open`; probably older than M5) | C | Not a problem for now (PM) |
| F8 | realme 8: justified text is drawn ragged-right. realme UI ignores Android's inter-word justification when drawing (`StaticLayout`, any break strategy): lines end at 771–813 px in an 870 px column, where stock Android 13 reaches 866–872 | C | → backlog [B-55](../BACKLOG.md#b-55--justified-text-on-phones-whose-system-ignores-justification) (low priority) |

## PM verification checklist

In HintReader 0.5.0 (findings → patch release 0.5.1 or the backlog):

1. Phone: the page has narrow margins (16 dp); the tablet's page looks as before.
2. Phone: tapping the middle of the page only shows and hides the bars; the page and its
   number stay.
3. Phone: press and hold words, also near the end of lines that end with a hyphen: the
   highlight sits on the word.
4. Both: an article, a footnote and the reading settings open without the status and
   navigation bars over the page; after closing them the bars stay hidden.
5. Phone in landscape: a word's article opens showing several meanings.
6. Phone: text in the light theme has no black band at the top, and no text under the camera.

