<div align="center">

# HintReader

**Read books in English on Android — and understand every word.**

Press and hold any word to see its Russian translation right on the page.<br>
Free, open source, works offline.

[![Licence: GPL v3](https://img.shields.io/badge/licence-GPL%20v3-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84.svg?logo=android&logoColor=white)
![Formats: FB2, EPUB](https://img.shields.io/badge/formats-FB2%20%7C%20EPUB-orange.svg)

<img src="docs/images/hero.png" width="640" alt="HintReader on a tablet in the light theme and on a phone in the dark theme, each showing the translation of a pressed word">

</div>

## Why HintReader?

Reading real books is one of the best ways to learn a language, but stopping to look up
every unknown word breaks the story. HintReader keeps you on the page: hold your finger on a
word and its dictionary article slides up from the bottom; let go and you are back in the
book.

## Features

- 📖 **Translation under your finger:** the English–Russian dictionary article for the word
  you press.
- 🔎 **Free books:** find classics in English on Project Gutenberg by title, author or genre, see
  how hard they are to read, and download them with one tap. HintReader is not affiliated with it.
- 🗂️ **Your library** by author, genre or series, with search.
- ✈️ **Offline:** the dictionary is built in. No account, no tracking; nothing goes online unless
  you look for free books or set up the optional AI assistant.
- 📚 **FB2 books**, plain or zipped, **and EPUB books** without DRM.
- 📱 **Phones and tablets** with Android 8.0 or newer.

<table>
  <tr>
    <td align="center"><img src="docs/images/phone-library.png" height="420" alt="The library: the book being read on top, then other books with their reading progress"></td>
    <td align="center"><img src="docs/images/phone-find.png" height="420" alt="Find books: popular free classics from Project Gutenberg"></td>
    <td align="center"><img src="docs/images/tablet-cover.png" height="420" alt="A book's cover page on a tablet with the reader's controls"></td>
  </tr>
  <tr>
    <td align="center">Your library</td>
    <td align="center">Free classics</td>
    <td align="center">Cover and controls</td>
  </tr>
</table>

## Install

Download the APK from the [Releases](https://github.com/SergeevPavel/HintReader/releases)
page and open it on your device (allow installing from your browser or file manager when
Android asks). Then tap **+** in the library to add an FB2 or EPUB book, or open
**Find books** to download a free one.

## Feedback

Found a bug or have an idea? Please open an
[issue](https://github.com/SergeevPavel/HintReader/issues) — feedback is very welcome.
Pull requests are not accepted at this point.

## Build from source

Requirements: JDK 21 and the Android SDK with platform 37.2 (`local.properties` → `sdk.dir`).

```
./gradlew checkAll               # unit tests and lint (JVM, no device needed)
./gradlew :app:installDebug      # build and install "HintReader Dev" on a connected device
scripts/build-dictionary.sh      # rebuild the bundled dictionary (downloads ~530 MB of sources)
```

## Licence

Copyright 2026 Pavel Sergeev. HintReader is free software under the
[GNU General Public License 3.0 or later](LICENSE).

The bundled data keeps its own licences: the English–Russian dictionary by V. K. Mueller
(GPL 2.0), word forms from Wiktionary (CC BY-SA 4.0), the Literata and PT Serif fonts
(SIL OFL 1.1). Details and the libraries used: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md);
in the app: Settings → About. The books in the screenshots are public-domain editions from
Project Gutenberg.

## How the project is run

The author is the product manager; the code, architecture and tests are written by an AI
coding agent (Claude Code). [CLAUDE.md](CLAUDE.md) holds the working agreements, and every
milestone's plan, product decisions and QA report are in [docs/milestones/](docs/milestones/).

| Document | Contents |
|---|---|
| [CLAUDE.md](CLAUDE.md) | Working agreements: roles, milestones, workflow, git |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modules, components, technical decisions, pitfalls |
| [docs/DICTIONARY.md](docs/DICTIONARY.md) | The dictionary: sources, file, normalisation, lookup rules |
| [docs/DEVICE_TESTING.md](docs/DEVICE_TESTING.md) | Test device, its setup, the test loop (`scripts/device.sh`), test data |
| [docs/RELEASE.md](docs/RELEASE.md) | The two apps, versions, signing, database changes, release steps |
| [docs/EMULATOR.md](docs/EMULATOR.md) | Optional emulators (tablet, phones) and the README screenshots |
| [docs/BACKLOG.md](docs/BACKLOG.md) | Work not done yet (index + one section per item) |
| [docs/milestones/](docs/milestones/) | One plan (`M<n>.md`) and QA report (`M<n>-QA.md`) per milestone |
