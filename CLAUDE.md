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
  To add an item, use the `add-to-backlog` skill (`.claude/skills/add-to-backlog`).

## Milestone lifecycle
1. Plan in `docs/milestones/M<n>.md`: goal, scope, PM decisions log, tasks, Definition of Done.
   One issue (backlog item) per task: never bundle several issues into one task; each is
   implemented, verified and committed on its own.
2. New features: write a design proposal (user story, mockup, behaviour, questions for the PM)
   in the milestone doc **before** implementing; implement after the PM answers.
3. QA in `docs/milestones/M<n>-QA.md`: corpus, results, measurements, findings `F<n>`
   (owner, status: fixed / must fix / → backlog), PM checklist. One place per fact — the
   milestone doc links to it instead of repeating it.
4. PM verification rounds; findings the PM marks must-fix block the milestone; others go to
   the backlog.
5. When the PM approves: update the docs, tag the commit (`git tag -a M<n>`).

Product references and similar apps are not named in the repo; Claude keeps them in its project memory.

## Workflow
- Every app code change is verified on the connected baseline device before it is reported
  done or committed: install, run the scenario, inspect screenshots, check crashes.
  Follow [docs/DEVICE_TESTING.md](docs/DEVICE_TESTING.md) and use `scripts/device.sh`.
- Never send raw `adb shell input` — use `scripts/device.sh`, which aborts unless the expected
  app is in the foreground. The device is personal: touch only `br_*` test files, and never
  delete or modify books in the app's library that Claude did not import (the PM reads real
  books in it). Development and tests use the separate app HintReader Dev; the PM's
  HintReader (release build) is only installed through [docs/RELEASE.md](docs/RELEASE.md).
- Parser changes come with unit tests in `fb2/src/test`; they run on the JVM
  (`./gradlew :fb2:test`) and on the device (`scripts/device.sh instrumented`).
  Test names are camelCase identifiers (no backtick names with spaces).
- The app must not depend on Google Play services (the baseline device has none).
- Real-world FB2 files are often broken; repairs go into the parser/styler (never edit the
  stored file) and must be proven on the corpus (`CorpusTest`: no text lost, no false repairs).
- Before attributing a change on the tablet to the PM (moved positions, opened books), check
  the evidence (logcat, `lastOpenedAt` in the DB) — test taps have caused such changes before.

## Git
- Claude commits on its own judgment; keep a logical history, one concern per commit (one issue
  per commit; docs that several issues touch are split along with them).
- Tag the commit that completes a milestone: `M1`, `M2`, ...
- Docs are updated in the same commit as the change they describe.
