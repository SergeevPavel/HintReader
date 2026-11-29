# Milestone #6 — QA report

Devices: HUAWEI MatePad 10.4 (Android 10), baseline · Android 13 phone emulator
`HintReader_Phone_API33` (1080×2400 @ 480 dpi) · tablet emulator `HintReader_Tablet_10`
(1600×2560 @ 320 dpi; README screenshots only).

## Results

| Check | Result |
|---|---|
| JVM tests: `:fb2`, `:dict` (incl. the bundled dictionary over JDBC), `:app` (incl. `ReflowLicenceTest`, `CorpusTest`) | ✅ 208/208 |
| Device tests (`scripts/device.sh instrumented`) on the tablet | ✅ 163/163 (incl. `AboutScreenTest` 3/3) |
| `AboutScreenTest` on the Android 13 phone emulator | ✅ 3/3 |
| Lint | ✅ no new warnings |
| About screen (T2) on the tablet and the phone emulator: version, description, source link (opens the browser, Back returns), every credit opens its licence text, reflowed to the width | ✅ |
| APK contains the licence texts (`assets/licences/*`, `assets/fonts/OFL-*`) | ✅ |
| Repo ready to go public: no keys, passwords, signing files or personal paths in any commit; no reference-app names and no lists of the PM's books with progress in the current files; every bundled asset folder (`dict`, `fonts`, `licences`) covered by THIRD_PARTY_NOTICES.md; GitHub has only `main` and `m6` | ✅ |
| README rendered by GitHub (`m6`), light and dark mode: hero, gallery, sections | ✅ |
| Release 0.6.0 (code 7) over 0.5.0 on the tablet: library unchanged (every book's progress the same), the book being read opens at its saved page and comes back there after a turn, Settings "Version 0.6.0" with the PM's settings (Literata, 18, Light), About shows 0.6.0, no crash, left at the library | ✅ |

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | The README's Install section points to GitHub Releases, which stay empty until a release is published there; CI publishing is B-60 | C | Fixed: PM decision, 0.6.0 published on GitHub Releases from the desktop (removed when B-60 publishes from CI) |
| F2 | 0.6.0 is signed with this computer's Android debug key (`CN=Android Debug`, the key the PM's first install was signed with): debug keystores share a well-known password and the certificate marks the app as a debug build. Not a leak, but it stays with every install of a published APK | C | Fixed in 0.6.1 (PM decision): release key `CN=HintReader` by key rotation (RELEASE.md → Signing); the 0.6.0 GitHub release deleted (2 downloads, at least one of them Claude's check). Update checked on the Android 13 emulator: 0.6.0 with a book → 0.6.1 as an update, book kept, both certificates in the app's signing history, no crash |

## PM checklist

1. HintReader on the tablet: Settings → **About HintReader** (Version 0.6.0) → About: the
   description, the source link, the copyright line and six licence rows; open one or two.
2. Your library, the book you are reading and your settings are as before.
3. The README on GitHub (switch the branch to `m6`): text and images.
4. The realme 8 still has 0.5.0 (it was not connected); install 0.6.0 there when convenient.
5. Decide F1; then approve M6. After approval: merge to `main`, tag `M6`, and you make the
   repository public (Settings → General → Change visibility).
