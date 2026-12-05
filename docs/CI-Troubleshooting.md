# Troubleshooting CI failures

If a check on a pull request fails (❌), click "Details" next to it, or find the run in
[Actions](https://github.com/spgrvl/package-tracker-app/actions), and read its log. Each check can
also be run locally from the repository root.

## Unit tests

```
./gradlew :app:testDebugUnitTest
```

The report is in `app/build/reports/tests/testDebugUnitTest/index.html`. On a failed run in CI, it
is attached to the run as `unit-test-reports`.

## APK

```
./gradlew :app:assembleRelease
```

Builds the minified, resource-shrunk release APK. If it fails while the debug build works, look
for R8 or resource shrinker problems: classes or resources that are only used by name (for example
strings looked up with `getIdentifier()`) must be kept, see `app/src/main/res/raw/keep.xml` and
`app/proguard-rules.pro`.

Add `-PsignWithDebugKey` to sign it with the public `debug.jks`, so it can be installed on an
emulator next to the debug app (`com.spgrvl.packagetracker.debug`).

## Lint

```
./gradlew :app:lintRelease
```

Fails on lint errors, warnings are only reported. The report is in
`app/build/reports/lint-results-release.html` (attached in CI as `lint-release-report`).

Fix new errors rather than hiding them. Errors that were already there when CI started running
lint are listed in `app/lint-baseline.xml`; when one of them is fixed, remove its entry. If lint is
wrong in one place, suppress that check there (`@SuppressLint("CheckId")` or
`tools:ignore="CheckId"`).

## Release notes

Play release notes live in `fastlane/metadata/android/{el-GR,en-US}/changelogs/`. The check fails
when a file exists in only one language, or is longer than Play's limit of 500 characters.
Changes for the next release go in `unreleased.txt`; the release PR renames it to
`<versionCode>.txt`.

## Draft release

Runs when a release reaches `master`. It reads `versionName` and `versionCode` from
`app/build.gradle` and fails if `changelogs/<versionCode>.txt` is missing in either language.
