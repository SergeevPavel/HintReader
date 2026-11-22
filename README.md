# HintReader

Android e-book reader for the FB2 format with English → Russian word translation: press and
hold a word to see its dictionary article (Kotlin, Jetpack Compose).

## Quick start

Requirements: JDK 21, Android SDK with platform 37 (`local.properties` → `sdk.dir`), a device
connected via USB with USB debugging enabled (see
[device setup](docs/DEVICE_TESTING.md#one-time-device-setup)).

```
./gradlew :fb2:test :dict:test   # parser and dictionary unit tests (JVM, no device needed)
scripts/device.sh smoke          # build + install HintReader Dev, launch, screenshot, crash check
scripts/build-dictionary.sh      # rebuild the bundled dictionary (downloads ~530 MB of sources)
```

## Documentation

| Document | Contents |
|---|---|
| [CLAUDE.md](CLAUDE.md) | Working agreements: roles, milestones, workflow, git |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modules, components, technical decisions, pitfalls |
| [docs/DEVICE_TESTING.md](docs/DEVICE_TESTING.md) | Baseline device, its setup, the test loop (`scripts/device.sh`) |
| [docs/RELEASE.md](docs/RELEASE.md) | The two apps, versions, signing, database changes, release steps |
| [docs/EMULATOR.md](docs/EMULATOR.md) | Optional emulators (tablet, phone) |
| [docs/BACKLOG.md](docs/BACKLOG.md) | Work not done yet (index + one section per item) |
| [docs/milestones/](docs/milestones/) | One plan (`M<n>.md`) and QA report (`M<n>-QA.md`) per milestone: scope, decisions, tasks, results |
