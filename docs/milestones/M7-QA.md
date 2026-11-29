# Milestone #7 — QA report

Devices: HUAWEI MatePad 10.4 (Android 10), baseline · Android 13 phone emulator
`HintReader_Phone_API33` (1080×2400 @ 480 dpi).

## Results

| Check | Result |
|---|---|
| JVM tests: `:fb2`, `:dict` (incl. the bundled dictionary over JDBC: no article text lost, `PhraseFinderTest`, `SentencesCorpusTest`), `:ai`, `:app` | ✅ 252/252 |
| Device tests (`scripts/device.sh instrumented`) on the tablet | ✅ 194/194 |
| `SettingsTest`, `LookupDaoTest`, `MigrationTest`, `DictionarySheetTest` on the Android 13 phone emulator | ✅ 17/17 |
| Lint | ✅ no new warnings |
| T4 on the tablet: Settings → AI assistant; suggested URLs; wrong key (Mistral without a key, fake server), limit reached with retry time, answer, model list with filter (fake server, `scripts/fake-ai-server.py`); key kept after a restart and not in logcat; the PM's test with Groq | ✅ |
| T1/T2 on the tablet: the sentence in Lookup details; a sheet closed sooner than 1.5 s not saved; History: rows, article on tap, swipe + Undo, delete all, empty state; dev library migrated 3 → 5 | ✅ |
| T5 on the tablet with Groq: Explain on a long article, a short one (sheet settles at half height, word stays visible), a word without an article; answer saved and shown again from the history without a request; error state in `DictionarySheetTest` | ✅ |
| T3 on the tablet and the phone: *came down*, *go out*, *held it out* (both words highlighted, article at the entry); history row "come down · падать" | ✅ |
| Release 0.7.0 (code 11) built by GitHub Actions (owner-approved run), `gh attestation verify` passes; installed over 0.6.3 on the tablet: library unchanged (same books, order and progress; database 3 → 5), the book being read opens at its page (3/252), Settings show 0.7.0 with the PM's settings (Literata, 18, Light), no crash; published | ✅ |
| Phone emulator (Android 13, dark theme): library after migration, sheet with a phrasal verb, History, AI assistant screen; no crash | ✅ |

## Findings

By: C = found by Claude, PM = reported by the PM.

| # | Finding | By | Status |
|---|---|---|---|
| F1 | With an article opened at a marked entry (a phrasal verb), tapping Explain scrolled back to the entry when the answer appeared above it, so the answer was out of view | PM | Fixed: the sheet scrolls to the entry once, when the article opens, and to the top when Explain is tapped; a saved answer (history) opens at the top. `DictionarySheetTest` |
| F2 | The pressed word's highlight disappears when the book finishes paginating while the sheet is open (older than M7) | C | → backlog B-62 |

## PM checklist

1. HintReader 0.7.0 on the tablet: your library, the book you are reading and your settings
   are as before.
2. Settings → AI assistant: enter your Groq key there too (HintReader and HintReader Dev keep
   separate settings), Test.
3. Read a little: press words, phrasal verbs (*gave up*), tap ✨ Explain; then Settings →
   Lookup history.
4. Approve M7, or name what must be fixed. — **Approved by the PM, 2026-11-30.**
