# Release process

How a build gets from the repo onto the PM's tablet as **HintReader**, the app the PM reads
with. Day-to-day development happens in a separate app, **HintReader Dev**.

## Two apps

| | HintReader | HintReader Dev |
|---|---|---|
| Build | `release`: R8 + resource shrinking, not debuggable | `debug` |
| Application id | `com.hintreader.app` | `com.hintreader.app.dev` |
| Version | `0.<milestone>.<patch>` | the same + `-dev` (both shown in Settings) |
| Icon | brown ground | the same book on a slate-blue ground |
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

Android installs an update only if it is signed with a key the installed app trusts.
HintReader's keys are kept **outside the repo** in `~/.hintreader/`:

- `hintreader.keystore`: the release key (`CN=HintReader`, RSA 4096, certificate SHA-256
  `fe126113b932bf9894b57c70c4e947cfa7c0d1af506d60166390f0edb839070f`);
- `original-debug.keystore`: the key the app was first installed with (a copy of this
  computer's Android debug key, certificate SHA-256 `c47c07b3…0e7fb2b`);
- `lineage.bin`: the original key's signed hand-over to the release key (key rotation,
  `apksigner rotate`);
- `release.properties`: file names, aliases and passwords of both keys and the lineage.

Gradle builds the release APK unsigned; `scripts/sign-release.sh` signs it as
`app/build/outputs/apk/release/HintReader-<version>.apk` (the Gradle plugin cannot sign with
a lineage). The APK carries two signatures:
- **APK Signature Scheme v3 with the lineage, for Android 9+**: the release key. Installs made
  with the original key update to it and keep their data; from then on they trust the release
  key.
- **v2, for Android 8.x**, which has no key rotation: the original key. Android 8 installs are
  therefore signed with the debug-derived key as long as `minSdk` is below 28.

Both keys and the lineage are needed for every release. **Back the folder up**: with the keys
lost, the next release can only be installed after uninstalling HintReader, which deletes the
PM's library. Never commit these files.

## Database changes

The PM's library lives in Room (`AppDatabase`, file `library.db`). In the release app a missing
migration crashes on start; in the dev app it silently empties the library, so the dev app
alone never shows the problem. For every schema change:

1. Bump `@Database(version = …)` and add a `Migration(old, new)` to `AppDatabase.create`.
2. Commit the exported schema `app/schemas/com.hintreader.app.data.AppDatabase/<new>.json`
   (written by the build). Schemas are exported from version 3 on.
3. Test the migration with Room's `MigrationTestHelper` on the exported schemas (add
   `room-testing` and the schemas as `androidTest` assets with the first such change).
4. Release check: install the release build over the previous release (step 4 below).

Data stored outside the database (book files, covers, saved paginations, settings) follows
the same rule: a new release reads what the previous one wrote.

## Steps

1. **All work committed** and verified in HintReader Dev; `./gradlew :fb2:test
   :app:testDebugUnitTest :app:lintDebug` and `scripts/device.sh instrumented` green.
2. **Version:** bump `versionName` / `versionCode`; commit
   (`Release 0.<m>.<p>`, or as part of the milestone-completing commit).
3. **Before installing**, note the state of the PM's library (the release app is not
   debuggable, so its database cannot be read): with the PM's agreement, screenshot the
   library (books, progress bars) and, for the book being read, the page. Restore nothing by
   hand afterwards: the update must keep everything.
4. **Install:** `scripts/device.sh release` (builds and signs the APK and installs it as an
   update: `adb install -r`, data kept). Never uninstall HintReader.
5. **Check HintReader** (`PKG=com.hintreader.app` makes the script target it):
   ```
   PKG=com.hintreader.app scripts/device.sh start
   PKG=com.hintreader.app scripts/device.sh shot release-library   # same books and progress as in step 3
   ```
   Then open the book being read (it opens at the same page), turn pages, open a footnote and
   the contents, open Settings (the new version at the bottom, the PM's settings unchanged),
   then `scripts/device.sh crashes` (the crash log is shared by both apps: check the package).
   Leave the app in the library or on the PM's page.
6. **Tag:** `git tag -a v0.<m>.<p> -m "Release 0.<m>.<p>"` on the released commit (a
   milestone release also gets its `M<n>` tag).
7. **Publish on GitHub:** push the tag, then attach the APK that was installed in step 4
   (`app/build/outputs/apk/release/HintReader-<version>.apk`, built from the tagged commit):
   ```
   gh release create v0.<m>.<p> app/build/outputs/apk/release/HintReader-<version>.apk --verify-tag \
     --title "HintReader <version>" --notes-file notes.md
   ```
   The notes say what is new, how to install, the APK's SHA-256 (`shasum -a 256`) and the
   release key's certificate SHA-256 (`apksigner verify --print-certs`). GitHub adds the tagged
   source archive, which the bundled GPL dictionary requires to be offered with the binary.
   These desktop-built releases are replaced by CI-built ones in B-60.
8. **Tell the PM** what the release contains and that it is installed.

If the release misbehaves, fix it in a patch release; do not roll back by uninstalling
(downgrades are refused, and uninstalling deletes the library).

## Current release

**0.6.1** (code 8, tag `v0.6.1`), the first release signed with the release key, published on
GitHub Releases; the tablet has 0.6.0 and the PM's phone (realme 8) 0.5.0 until 0.6.1 is
installed. What a release contains is in its
milestone doc (`docs/milestones/`).
