# Milestone #4 — QA report

Device: HUAWEI MatePad 10.4 (Android 10), baseline · Phone: emulator, Medium Phone (Android 17).
The QA pass (T7) follows the tasks; measurements taken during the tasks are recorded here.

## Measurements

### Cold start to a usable library (T6, B-31)

HintReader 0.3.0 (release, the PM's build) on the tablet, process not running, launched from
the home screen with `am start -W` (with the PM's permission; the app opens at the library, so
nothing in it changes).

| Run | 1 | 2 | 3 | 4 | 5 | Median |
|---|---|---|---|---|---|---|
| Intent → first frame (`TotalTime`, LaunchState COLD) | 271 ms | 183 ms | 183 ms | 180 ms | 186 ms | **183 ms** |

A screenshot taken right after a sixth cold start (189 ms to the first frame; the screenshot
itself takes ~0.3 s) shows the library complete, covers included: a usable library in < 0.5 s.
Target < 1.5 s: met, no change needed. The slow starts the PM saw were the debug build
(2.2 s to the first frame, [M2-QA.md](M2-QA.md)).
