# Milestone #7 — QA report

Devices: HUAWEI MatePad 10.4 (Android 10), baseline · Android 13 phone emulator
`HintReader_Phone_API33` (1080×2400 @ 480 dpi).

## Results

| Check | Result |
|---|---|

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | With an article opened at a marked entry (a phrasal verb), tapping Explain scrolled back to the entry when the answer appeared above it, so the answer was out of view | PM | Fixed: the sheet scrolls to the entry once, when the article opens, and to the top when Explain is tapped; a saved answer (history) opens at the top. `DictionarySheetTest` |
| F2 | The pressed word's highlight disappears when the book finishes paginating while the sheet is open (older than M7) | C | → backlog B-62 |

## PM checklist
