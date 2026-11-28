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

## Findings

| # | Finding | Owner | Status |
|---|---|---|---|
| F1 | `BundledDictionaryTest.formsTableHasNoNoiseForCommonWords` has failed since M3's QA fix (`c36269c`): it expects *leaves* to show *leave* as well as *leaf*, but the rule added in that fix keeps, for a form that is a headword, only the lemmas its Mueller article names, and *leaves* says only "_pl. от leaf". So *she leaves* shows *leaf* only. Re-adding regular inflections there would bring back the noise the rule removed (*does* → *doe*). Found during T5; not caused by it (same result on the data before T5) | Claude | Fixed (PM: fix in M4): an unnamed link is kept when it brings a verb and the named lemmas have none — 17 links back (*leaves* → *leave*, *lives* → *live*, *imagines* → *imagine*, *bases* → *base*, *analyses* → *analyse*, …; rare verbs among them: *hooves* → *hoove*, *wives* → *wive*); *does* → *doe*, *singing* → *singe*, *lying* → *lye* stay out |
