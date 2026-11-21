# Milestone #2 — QA report

Device: HUAWEI MatePad 10.4 (Android 10), baseline · Phone: emulator, Medium Phone (Android 17).
Corpus: as in [M1-QA.md](M1-QA.md#test-corpus). Filled in as tasks are verified; the full QA
pass is T17.

## Measurements

### Opening a book (T3, B-1) — tablet, War and Peace vol. 4 (1.09 M chars, 1076 pages)

Time from the open intent (`ActivityTaskManager START`) to the first page on screen, reading
position in the middle of the book (p. 163).

| | Parse | Style | First page after load | Intent → first page | Full pagination (background) |
|---|---|---|---|---|---|
| Before T3 (M1 flow, warm) | 0.35–0.55 s | 0.37–0.40 s | — (waits for full pagination) | ~4.6 s | 3.7 s |
| After T3, cold process | 0.46 s | 0.11 s | 59 ms | 0.81 s | 3.7 s |
| After T3, warm | 0.30–0.44 s | 0.06–0.09 s | 29–32 ms | 0.55–0.74 s | 3.5 s |

Target "first page < 1 s" met. The remaining time is mostly XML parsing.

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
