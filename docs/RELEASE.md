# Release process

How a build gets from the repo onto the PM's tablet as **HintReader**, the app the PM reads
with. Day-to-day development happens in a separate app, **HintReader Dev**.

## Two apps

| | HintReader | HintReader Dev |
|---|---|---|
| Build | `release`: R8 + resource shrinking, not debuggable | `debug` |
| Application id | `com.hintreader.app` | `com.hintreader.app.dev` |
| Version | `0.<milestone>.<patch>` | the same + `-dev` (both shown in Settings) |
| Icon, label | brown ground | the same book on a slate-blue ground, label "HintReader Dev" (`app/src/debug/res`) |
| Library | **the PM's books**: must survive every update | test books only (`br_*`, corpus) |
| Database | every schema change has a migration | may be dropped: a missing migration or an older build after a newer one starts with an empty library |
| Installed by | `scripts/device.sh release` (this document) | `scripts/device.sh install` / `instrumented` (any time) |
| Debug tools | none | debug import (`import`), `run-as`, instrumented tests |

The two apps have separate data (library, positions, settings) and run side by side; both
appear in "Open with". Installing the dev app never restarts or changes the PM's app.

## When to release

- At the end of a milestone, as part of its completion (the commit tagged `M<n>`).
- In between, when the PM asks for a build or a fix in HintReader (a patch release).

Between releases the PM keeps the last release; new work can be tried in HintReader Dev.

## Versions

- `versionName` is `0.<milestone>.<patch>`: the first release made during milestone M<n> is
  `0.<n>.0`, every later one bumps the patch (`0.2.0` during M2, then `0.2.1` for the release
  that completes M2 or for a fix, …; `0.3.0` is the first release in M3). The dev app adds
  `-dev`.
- `versionCode` goes up by 1 with every release installed on the tablet (Android refuses an
  update with a lower code; a dev build never needs a new one).
- Both live in `app/build.gradle.kts` (`defaultConfig`). The version is shown at the bottom of
  Settings.

## Signing

Android installs an update only if it is signed with the same key as the installed app.
HintReader's key is kept **outside the repo**: in `~/.hintreader/` on the desktop and as
secrets of the GitHub environment that publishes releases (see below).

- `hintreader.keystore`: the release key (`CN=HintReader`, RSA 4096, certificate SHA-256
  `fe126113b932bf9894b57c70c4e947cfa7c0d1af506d60166390f0edb839070f`);
- `release.properties`: `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.

`app/build.gradle.kts` reads them (CI writes the same files from the secrets); without them the release APK is unsigned and
`scripts/device.sh release` refuses to run. **Back the folder up**: with the key lost, the next
release can only be installed after uninstalling HintReader, which deletes the PM's library.
Never commit these files.

## Database changes

The PM's library lives in Room (`AppDatabase`, file `library.db`). In the release app a missing
migration crashes on start; in the dev app it silently empties the library, so the dev app
alone never shows the problem. For every schema change:

1. Bump `@Database(version = …)` and add an `AutoMigration(old, new)` (with a spec for
   deleted or renamed columns and tables), or a hand-written `Migration` in
   `AppDatabase.create` when Room cannot derive it.
2. Commit the exported schema `app/schemas/com.hintreader.app.data.AppDatabase/<new>.json`
   (written by the build). Schemas are exported from version 3 on.
3. Test the migration in `MigrationTest` (Room's `MigrationTestHelper` on the exported
   schemas, which are `androidTest` assets): data written in the old schema survives.
4. Release check: install the release build over the previous release (step 4 below).

Data stored outside the database (book files, covers, saved paginations, settings) follows
the same rule: a new release reads what the previous one wrote.

## Releases from GitHub Actions

Release APKs are built, signed and published by the workflow
[`.github/workflows/release.yml`](../.github/workflows/release.yml), so anyone can check that
a downloaded APK was built from the published source:
`gh attestation verify HintReader-<version>.apk -R SergeevPavel/HintReader`.

On a pushed `v*` tag the workflow checks that the tag matches `versionName`, builds the
release APK, checks that it is signed with the release key alone, records a build provenance
attestation and creates a **draft** release: the APK as `HintReader-<version>.apk`, notes
from the tag's annotation plus the SHA-256 checksums and the verify command. GitHub adds the
tagged source archive, which the bundled GPL dictionary requires to be offered with the
binary. Drafts are visible only to the owner.

Who can do what:

| Protection | Setting |
|---|---|
| The key | Secrets of the `release` environment (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`); no repository secrets. Written to `~/.hintreader` on the runner for the build and removed right after |
| Using the environment | Only from `v*` tags (deployment policy), and each run waits for the owner's approval (required reviewer, admins cannot bypass) |
| `v*` tags | Ruleset "Release tags": only repository admins (the owner) may create, move or delete them |
| Workflows from others | The only trigger is a tag push, which needs write access (the owner alone has it); pull requests from forks never get environment secrets, and their workflows wait for approval (all external contributors) |
| Token | Default `GITHUB_TOKEN` read-only; the job asks for `contents`, `id-token`, `attestations`, `artifact-metadata` write only |
| Actions | Only GitHub-owned actions and `gradle/actions/wrapper-validation`, pinned to a full commit SHA (required by the repository setting); the Gradle wrapper is validated; no build cache |

The release key also stays in `~/.hintreader` on the desktop (the backup, and
`scripts/device.sh release` without arguments for a local signed build); desktop builds are
not published.

## Steps

1. **All work committed** and verified in HintReader Dev; `./gradlew checkAll` and
   `scripts/device.sh instrumented` green.
2. **Version:** bump `versionName` / `versionCode`; commit
   (`Release 0.<m>.<p>`, or as part of the milestone-completing commit); push `main`.
3. **Tag and push:** an annotated tag whose message is the release notes in Markdown, from
   its first line (no title line: the release is titled by the workflow): one line on what
   HintReader is, what is new, how to install (open the APK on Android 8.0 or newer, allowing
   installs from the browser or file manager):
   ```
   git tag -a v0.<m>.<p> -F notes.md && git push origin v0.<m>.<p>
   ```
   The PM approves the run (GitHub → Actions → the run → Review deployments). The draft
   appears in a few minutes (`gh run watch`).
4. **Before installing**, note the state of the PM's library (the release app is not
   debuggable, so its database cannot be read): with the PM's agreement, screenshot the
   library (books, progress bars) and, for the book being read, the page. Restore nothing by
   hand afterwards: the update must keep everything.
5. **Install the draft's APK:**
   ```
   gh release download v0.<m>.<p> -p '*.apk' -D build/release
   gh attestation verify build/release/HintReader-<version>.apk -R SergeevPavel/HintReader
   scripts/device.sh release build/release/HintReader-<version>.apk
   ```
   (`adb install -r`: an update, data kept). Never uninstall HintReader.
6. **Check HintReader** (`PKG=com.hintreader.app` makes the script target it):
   ```
   PKG=com.hintreader.app scripts/device.sh start
   PKG=com.hintreader.app scripts/device.sh shot release-library   # same books and progress as in step 4
   ```
   Then open the book being read (it opens at the same page), turn pages, open a footnote and
   the contents, open Settings (the new version at the bottom, the PM's settings unchanged),
   then `scripts/device.sh crashes` (the crash log is shared by both apps: check the package).
   Leave the app in the library or on the PM's page.
7. **Publish:** `gh release edit v0.<m>.<p> --draft=false`. A milestone release also gets its
   `M<n>` tag. If the draft fails a check, delete it (`gh release delete`), fix, and release
   the next patch version.
8. **Tell the PM** what the release contains and that it is installed.

## Google Play

Play gets the same version as an app bundle, built from the release tag and signed with the
release key (Play's upload key):

```
./gradlew :app:bundleRelease   # app/build/outputs/bundle/release/app-release.aab
```

- The PM uploads it in Play Console (the track → "Create release") with short release notes
  (500 characters at most per language).
- Play must deliver the app signed with **our** release key (App signing → app signing key
  certificate = the SHA-256 in [Signing](#signing)), so that GitHub and Play installs update
  each other and keep the library. Play allows changing that key only until the first open
  testing or production release.
- Production access needs a closed test with at least 12 testers opted in for 14 days in a
  row; internal testing does not count.
- Store texts, images and the answers to Play's forms: [store/LISTING.md](store/LISTING.md);
  privacy policy: [PRIVACY.md](PRIVACY.md). Update them when a release changes what they say,
  above all what the app sends over the network.

## If a release misbehaves

If the release misbehaves, fix it in a patch release; do not roll back by uninstalling
(downgrades are refused, and uninstalling deletes the library).

## Current release

**0.8.0** (code 12, tag `v0.8.0`), built and published by GitHub Actions, installed on the
tablet. What a release contains is in its
milestone doc (`docs/milestones/`).
