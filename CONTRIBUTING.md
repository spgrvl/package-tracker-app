# Contributing to Greek Package Tracker

Bug reports, courier requests and pull requests are welcome.

## 1. Find or open an issue

Browse the [issues](https://github.com/spgrvl/package-tracker-app/issues), or [open a new one](https://github.com/spgrvl/package-tracker-app/issues/new/choose) if nothing fits. For larger changes, agree on the approach in the issue before you start.

Issues are public: don't post your own tracking numbers or package details. If a number is needed to reproduce a problem or to add a courier, email it to [contact.sgsoftware@gmail.com](mailto:contact.sgsoftware@gmail.com).

## 2. Create a feature branch

Fork the repo, then branch from `develop`:

```
git checkout develop
git checkout -b fix/short-description
```

## 3. Make your change

- Keep changes small and focused, with short [Conventional Commits](https://www.conventionalcommits.org/) (`fix: Show Skroutz Point parcels as out for delivery`).
- Add English and Greek text together, in `values/strings.xml` and `values-el/strings.xml`.
- For a change users will notice, add a line to `fastlane/metadata/android/en-US/changelogs/unreleased.txt` and `fastlane/metadata/android/el-GR/changelogs/unreleased.txt` (create them if they don't exist). Write it for users, one `• ` bullet per line, in informal Greek (εσύ). Each file must stay within Play's 500 characters.
- Don't change the version in `app/build.gradle`; the maintainer bumps it.
- Never commit real tracking numbers, order numbers or anything copied from real packages (events, places, dates, lockers, API responses), in code, tests, comments or commit messages. In tests, use made-up numbers in the courier's format (`SE000000000GR`, `1234567890`) and invented events.
- Run the unit tests, `./gradlew :app:testDebugUnitTest`, and try the change on a device or emulator, in light and dark theme and in both languages. Also try a release build when you add classes or resources that are only used by name (R8 can remove them): `./gradlew :app:assembleRelease -PsignWithDebugKey` signs it with the repo's public debug key, so `app/build/outputs/apk/release/app-release.apk` installs next to the debug app.

### Adding a courier

A new courier usually touches:

- `Carriers.java`: its key in `KEYS`, and its logo in `logoResId`.
- `UpdateTrackingDetails.java`: detection by number format, the tracking request and parsing, and `getWebsite`.
- `PackageDetailsActivity.java`: the link for opening the package on the courier's website.
- `values/strings.xml` and `values-el/strings.xml`: the courier's name, and any new status keywords. Names looked up by key also go in `res/raw/keep.xml`.
- `res/drawable/ic_carrier_<key>.xml`: the logo.
- Unit tests for parsing and detection, in `UpdateTrackingDetailsTest` and `PackageStatusTest`.

Use the courier's public tracking page or the API it uses itself. Don't get around access controls such as captchas or bot blocking.

## 4. Open a pull request

Open a pull request against the `develop` branch of `spgrvl/package-tracker-app`. `master` only receives `develop` for releases.

CI runs the unit tests, Lint, a minified release build and a check of the release notes. If a check fails, see [Troubleshooting CI failures](docs/CI-Troubleshooting.md).

## License

Contributions are released under the [MIT License](LICENSE).
