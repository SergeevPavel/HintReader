# HintReader

Android e-book reader for the FB2 format (Kotlin, Jetpack Compose).

## Quick start

Requirements: JDK 17+, Android SDK 36 (`local.properties` → `sdk.dir`), a device connected
via USB with USB debugging enabled (see [device setup](docs/DEVICE_TESTING.md#one-time-device-setup)).

```
./gradlew :fb2:test           # parser unit tests (JVM, no device needed)
./gradlew :app:installDebug   # build and install on the connected device
scripts/device.sh smoke       # install + launch + screenshot + crash check
```

## Documentation

| Document | Contents |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modules, components, technical decisions |
| [docs/DEVICE_TESTING.md](docs/DEVICE_TESTING.md) | Baseline device, its setup, automated test loop (`scripts/device.sh`) |
| [docs/EMULATOR.md](docs/EMULATOR.md) | Optional emulator setup |
| [docs/milestones/M1.md](docs/milestones/M1.md) | Milestone #1: scope, tasks, status, definition of done; QA report: [M1-QA.md](docs/milestones/M1-QA.md) |
| [docs/milestones/M2.md](docs/milestones/M2.md) | Milestone #2 (planning): stabilization and essential reader features |
| [docs/BACKLOG.md](docs/BACKLOG.md) | Backlog: open work not yet in a milestone (index + one section per item) |
| [CLAUDE.md](CLAUDE.md) | Working agreements: roles, workflow, git conventions |
