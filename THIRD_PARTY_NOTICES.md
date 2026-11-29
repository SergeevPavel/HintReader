# Licence and third-party notices

## HintReader

Copyright 2026 Pavel Sergeev

HintReader is free software: you can redistribute it and/or modify it under the terms of the
GNU General Public License as published by the Free Software Foundation, either version 3 of
the License, or (at your option) any later version. It is distributed in the hope that it
will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
or FITNESS FOR A PARTICULAR PURPOSE. See [LICENSE](LICENSE) for the full text.

This covers the source code and documentation in this repository, except the components
below, which keep their own licences. The dictionary and the fonts are data the app reads;
they are distributed with it, not part of the program.

## Bundled data

| Component | Where | Licence | Source |
|---|---|---|---|
| English–Russian dictionary by V. K. Mueller, 7th edition (mueller-dict 3.1.1), maintained by CHG and vlh: the dictionary articles | `article` and `headword` tables of `app/src/main/assets/dict/en-ru-2.db` | GNU GPL 2.0 only — [text](app/src/main/assets/licences/gpl-2.0.txt) | <https://mueller-dict.sourceforge.net/>, archive `mueller-dict-3.1.1.tar.gz`; the file is built by [scripts/build-dictionary.sh](scripts/build-dictionary.sh) |
| English word forms and their parts of speech from Wiktionary, by Wiktionary contributors, extracted by kaikki.org. Adapted: only form → lemma pairs whose lemma is a Mueller headword, filtered as described in [DICTIONARY.md](docs/DICTIONARY.md#forms-table) | `form` table of `app/src/main/assets/dict/en-ru-2.db` | CC BY-SA 4.0 — [text](app/src/main/assets/licences/cc-by-sa-4.0.txt); the adapted table is shared under the same licence | <https://en.wiktionary.org/>, <https://kaikki.org/dictionary/English/> |
| Literata, Copyright 2017 The Literata Project Authors | `app/src/main/assets/fonts/literata*.ttf` | SIL OFL 1.1 — [text](app/src/main/assets/fonts/OFL-Literata.txt) | <https://github.com/googlefonts/literata> |
| PT Serif, Copyright 2010 ParaType Ltd. | `app/src/main/assets/fonts/pt_serif*.ttf` | SIL OFL 1.1 — [text](app/src/main/assets/fonts/OFL-PT-Serif.txt) | <https://www.paratype.com/public> |

## Libraries in the app

All under the Apache License 2.0 — [text](app/src/main/assets/licences/apache-2.0.txt).

| Library | Copyright |
|---|---|
| AndroidX: Core, Activity, Lifecycle, Navigation, Compose (UI, Material 3, Material Icons), Room, DataStore | The Android Open Source Project |
| Kotlin standard library | JetBrains s.r.o. and Kotlin Programming Language contributors |
| kotlinx.coroutines | JetBrains s.r.o. and Kotlin Programming Language contributors |
| kotlinx.serialization (JSON) | JetBrains s.r.o. and Kotlin Programming Language contributors |

Build tools and test-only libraries (Gradle, the Android Gradle plugin, JUnit, sqlite-jdbc,
kXML 2) are not distributed with the app.
