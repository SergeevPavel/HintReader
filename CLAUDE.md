# Working agreements

## Roles
- The user is the product manager: owns scope, priorities and UX decisions.
- Claude owns the code and the architecture: makes technical decisions and records them in
  [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md); brings product questions to the PM.
- Work is organised in milestones: `docs/milestones/M<n>.md` holds scope, tasks and status.
  Keep task status up to date there as work progresses.
- Work not in a milestone lives in [docs/BACKLOG.md](docs/BACKLOG.md): read its index first and
  only the items you need. New findings and ideas become backlog items (next free `B-<n>`, same
  fields as the others; `proposed` until the PM agrees). When a milestone is planned, its items
  get status `planned` and the milestone name; keep the index in sync with the sections.

## Workflow
- Every app code change is verified on the connected baseline device before it is reported
  done or committed: install, run the scenario, inspect screenshots, check crashes.
  Follow [docs/DEVICE_TESTING.md](docs/DEVICE_TESTING.md) and use `scripts/device.sh`.
- Never send raw `adb shell input` — use `scripts/device.sh`, which aborts unless the expected
  app is in the foreground. The device is personal: touch only `br_*` test files, and never
  delete or modify books in the app's library that Claude did not import (the PM reads real
  books in it). Installs and `start` restart the app — check the PM is not using the tablet.
- Parser changes come with unit tests in `fb2/src/test`; they run on the JVM
  (`./gradlew :fb2:test`) and on the device (`scripts/device.sh instrumented`).
  Test names are camelCase identifiers (no backtick names with spaces).
- The app must not depend on Google Play services (the baseline device has none).

## Git
- Claude commits on its own judgment; keep a logical history, one concern per commit.
- Tag the commit that completes a milestone: `M1`, `M2`, ...
- Docs are updated in the same commit as the change they describe.
