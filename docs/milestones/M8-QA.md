# Milestone #8 — QA report

Devices: HUAWEI MatePad 10.4 (Android 10), baseline · Android 13 phone emulator
`HintReader_Phone_API33` (1080×2400 @ 480 dpi).

## Results

| Check | Result |
|---|---|
| JVM tests: `:fb2`, `:dict` (incl. the bundled dictionary: no article text lost), `:ai`, `:app` | ✅ 278/278 |
| Device tests (`scripts/device.sh instrumented`) on the tablet | ✅ 209/209 |
| Reader tests (slider, brightness, contents, dictionary sheet, reading position) on the phone emulator | ✅ 28/28 |
| Lint | ✅ |
| T1, T2, T9 on the tablet: nested book, *War and Peace* 4 (three levels), *Treasure Island*, *Alice* (flat): open and close parts, jump, reopen at the chapter; the chapter whose title is on the page in the footer, bottom bar and contents | ✅ |
| T3 on the tablet, light and dark: bars, slider with parts and chapters, bar while the book is still being prepared | ✅ |
| T4 on the tablet: page, chapter and number follow the thumb; a cancelled drag changes nothing | ✅ |
| T5 on the tablet: drag and slider change the window's brightness (device 65, reader 13), kept after a restart, the library back to the device's, "Device" resets it, the device's setting untouched | ✅ |
| T6, T7 on the tablet: *pleasure, feather, thought, church, judge, aerial, nothing, examination* in one font; [bəːd], [θɔːt] | ✅ |
| T10 on the tablet and the phone: first and last lines visible with the bars; closing them gives back the identical page (screenshots compared); page turn and a press on a word on the smaller page | ✅ |
| Phone emulator: light and dark, system font 150 %, landscape, brightness drag; relative slider drag, tap ignored; no crash | ✅ |
| Release 0.8.0 (code 12) built by GitHub Actions (owner-approved run), `gh attestation verify` passes; installed over 0.7.0 on the tablet: same books, order and progress, the book being read opens at its page (133/1708), same settings and lookup history (640), page turns, contents with parts, no crash; published | ✅ |

## Measurements

Dragging the slider for 4 s across the book on the tablet (debug build, frames drawn): *War and
Peace* 4: 223 with the live page, 241 without; *Treasure Island*: 234 and 242.

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | On a phone, a slider drag from the left end was taken as the system's back gesture and closed the book | C | Fixed: the slider is excluded from that gesture |
| F2 | On a phone, the book's name was cut short to keep it centred | C | Fixed: a long name uses the free room |
| F3 | The top bar covered the first lines of the page, where the chapter's name usually is | PM | Fixed: B-72 (T10) |
| F4 | The slider's position marker covered the chapter marks | PM | Fixed: no marker |
| F5 | A touch on the slider jumped to that point | PM | Fixed: a touch starts a drag relative to the finger |
| F6 | The chapter and the page number looked different in the bottom bar and under the page | PM | Fixed: one style, the footer's |
| F7 | The progress bar's amber looked unpleasant | PM | Fixed: sage, with a fainter unread part |

## PM checklist

1. HintReader 0.8.0 on the tablet: your library, the book you are reading and your settings are
   as before.
2. Contents of a book with parts; the slider: marks, dragging with the live page.
3. In a dark room: the dark theme's green progress bar; brightness by dragging along the left side (does it
   ever start by accident?) and in ⚙.
4. Press *bird* or *thought* in a book: pronunciation.
5. Approve M8, or name what must be fixed. — **Approved by the PM, 2026-12-19.**
