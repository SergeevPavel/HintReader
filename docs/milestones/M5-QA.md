# Milestone #5 — QA report

Devices: HUAWEI MatePad 10.4 (Android 10), baseline · Phone emulator `Medium_Phone_API_37.0`
(Android 17, 1080×2400 @ 420 dpi), other screens emulated on it with `wm size` /
`wm density` / font scale · The PM's realme 8 (RMX3085, Android 13, 1080×2400), where the
reported bugs were seen.

## Device matrix (T4)

| Configuration | Screen | Result |
|---|---|---|
| Medium phone, gesture navigation | 1080×2400 @ 420 dpi (411×914 dp) | margins too big (B-51) |
| Medium phone, hole cutout, 3-button navigation | 1080×2400 @ 420 dpi | middle taps toggle the bars, no re-pagination |
| Medium phone, font scale 1.3 | 1080×2400 @ 420 dpi | hyphenated lines: highlight exact after B-50 |

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | Highlight shifted sideways on the phone | PM | Fixed ([B-50](../BACKLOG.md#b-50--highlight-exactly-the-pressed-word-on-hyphenated-lines)) |
| F2 | Margins too big on the phone | PM | Must fix ([B-51](../BACKLOG.md#b-51--page-margins-that-fit-a-phone-screen)) |
| F3 | A tap in the middle turns the page on the phone | PM | Must fix ([B-52](../BACKLOG.md#b-52--a-tap-in-the-middle-of-the-page-never-turns-it)) |
