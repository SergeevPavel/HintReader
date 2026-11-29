# HintReader

An Android e-book reader for FB2 books with English → Russian word translation: press and
hold a word to see its dictionary article. Free, open source, works offline.

<p>
  <img src="docs/images/readme-page.png" width="240" alt="A page of a book">
  <img src="docs/images/readme-word.png" width="240" alt="The dictionary article for a pressed word">
  <img src="docs/images/readme-library.png" width="240" alt="The library">
</p>

## Features

- **Word translation.** Press and hold a word: the English–Russian dictionary article opens
  under the page. Inflected forms find their base word (*went* → *go*, *mysteries* →
  *mystery*). The dictionary is built in, so no internet connection is needed.
- **FB2 books**, plain or zipped (`.fb2`, `.fb2.zip`), in UTF-8, Windows-1251, KOI8-R or
  UTF-16. Common damage in real-world files is repaired while reading.
- **Typography:** justified text with hyphenation, Literata and PT Serif fonts, adjustable
  font size, light and dark themes.
- **Reading:** page-turn animation, table of contents, footnotes in a pop-up, progress
  slider, and the reading position kept for every book.
- **Library** with covers and progress; open books from a file manager or a browser.
- Android 8.0 or newer, phones and tablets. No Google Play services, no accounts, no tracking.

## Install

Download the APK from the [Releases](https://github.com/SergeevPavel/HintReader/releases)
page and open it on the device (allow installing from your browser or file manager when
Android asks).

## Build

Requirements: JDK 21 and the Android SDK with platform 37 (`local.properties` → `sdk.dir`).

```
./gradlew :fb2:test :dict:test   # parser and dictionary unit tests (JVM, no device needed)
./gradlew :app:installDebug      # build and install "HintReader Dev" on a connected device
scripts/build-dictionary.sh      # rebuild the bundled dictionary (downloads ~530 MB of sources)
```

The debug build installs as a separate app, *HintReader Dev*, next to the release one. A
release build is signed only with a key configured in `~/.hintreader/release.properties`
(see [RELEASE.md](docs/RELEASE.md)); without it, `assembleRelease` produces an unsigned APK.

## Feedback

Bug reports and ideas are welcome in [Issues](https://github.com/SergeevPavel/HintReader/issues).
Pull requests are not accepted at this point.

## Licence

Copyright 2026 Pavel Sergeev. HintReader is free software under the
[GNU General Public License 3.0 or later](LICENSE).

The bundled data keeps its own licences: the English–Russian dictionary by V. K. Mueller
(GPL 2.0), word forms from Wiktionary (CC BY-SA 4.0), the Literata and PT Serif fonts
(SIL OFL 1.1). Details and the libraries used: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md);
in the app: Settings → About.

## How the project is run

The author is the product manager; the code, architecture and tests are written by an AI
coding agent (Claude Code). [CLAUDE.md](CLAUDE.md) holds the working agreements, and every
milestone's plan, product decisions and QA report are in [docs/milestones/](docs/milestones/).

| Document | Contents |
|---|---|
| [CLAUDE.md](CLAUDE.md) | Working agreements: roles, milestones, workflow, git |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modules, components, technical decisions, pitfalls |
| [docs/DEVICE_TESTING.md](docs/DEVICE_TESTING.md) | Test device, its setup, the test loop (`scripts/device.sh`) |
| [docs/RELEASE.md](docs/RELEASE.md) | The two apps, versions, signing, database changes, release steps |
| [docs/EMULATOR.md](docs/EMULATOR.md) | Optional emulators (tablet, phone) |
| [docs/BACKLOG.md](docs/BACKLOG.md) | Work not done yet (index + one section per item) |
| [docs/milestones/](docs/milestones/) | One plan (`M<n>.md`) and QA report (`M<n>-QA.md`) per milestone |
