# Changelog

All notable changes are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [2.0.1] - 2026-12-27

Fixes to the sign-in and to what a logout leaves behind. Updating is recommended to everyone.

It installs over 2.0.0 and keeps the sign-in, the courses, the downloads and the settings.

### Security

- The sign-in page opens only in Chrome or in the default browser, never in another app that merely offers Custom Tabs.
- Tokens are removed from saved links however they are written: in any case, escaped, in the fragment or inside the address of a redirect.
- Releases and debug builds are published by a job of their own, so the build and its plugins never hold the right to publish or to sign the proof of origin. A release signed with any certificate other than the project's is refused.

### Fixed

- Logging out while a folder is being queued for download no longer leaves the rest of it to be downloaded later.
- A background check interrupted by another user signing in no longer leaves the previous user's courses and files in its records.
- A course list that arrives during a logout is no longer saved after the local data has been erased.
- A sign-in link opened from a page or another app while you are signed in no longer takes you to the login screen.

## [2.0.0] - 2026-12-24

What's new and deadlines of all your courses in one place, search everywhere, favourites, a layout for tablets and a new look. Courses and downloads stay with you offline, also when the session expires.

It installs over 1.2.0 and keeps the sign-in, the courses, the downloads and the settings.

### Added

- On tablets and unfolded foldables the course list and the open course are side by side.
- Search in all courses: files, folders, links and activities by name, also offline, whatever their accents and case.
- Deadlines: what you still have to hand in or answer in every course, also offline, with a reminder before each one.
- What's new: a list of the files added or updated in every course, with a badge on courses and files.
- Assignments, quizzes, forums, pages and the other activities are listed in the course and open in WeBeep.
- Mark courses as favourites: they come first.
- Releases carry a signed proof of where they were built.
- After a sign-in tab closed without signing you in, the login screen offers to open the page in the browser.
- Downloads show their progress, can be cancelled, and a file the teacher has replaced is marked as having a new version.
- Settings show the space used by downloads, per course, and let you delete them.
- The storage screen shows which courses take the space.
- The viewer has a bar for page and zoom.
- Download a whole section or folder.
- A download that fails for lack of space says so.
- PDFs reopen at the last page you read.
- The course list and each course say when they were last updated.
- Pull down in a course to refresh it.
- Settings show the app version.
- Opening a course keeps the colour and cover of its card: the course screen starts with the cover, or the course photo, behind the status bar.
- Course sections say how many files they hold.
- New graphics: file icons that tell the types apart, a cover of its own for every course, drawings for empty and error screens and a short splash animation (Android 12+).

### Changed

- Smoother animations when a course opens and closes and when the screen changes.
- Ready for Android 17 (`targetSdk` 37): connections to WeBeep need certificates published in the Certificate Transparency logs.
- Audio and video stop for calls and for other apps' audio, and pause when headphones are unplugged.
- Debug builds install beside the real app.
- Signing in uses an Auth Tab where the browser has it, so no other app can receive the answer.
- PDFs stay sharp when zoomed in.
- The sign-in button is readable across its whole width.
- With TalkBack or switch access the viewer keeps its bars on screen.
- Downloads continue when the app is closed, wait for the network and resume where they stopped.
- Downloading a new version of a file removes the old copy.
- Downloaded files are no longer removed automatically above 500 MB.
- Colours are easier to read, especially in the light theme, the dark theme stays in the same blue family, and the system's high-contrast setting is honoured (Android 14+).
- Larger, bolder headings and a background glow that looks the same on every screen size.
- When WeBeep rejects the token you stay in the app with cached courses and downloads and can sign in again from a banner; data is erased only on logout or when a different user signs in.
- Notifications are asked for after signing in, with an explanation; the settings show whether they are on.
- "Check now" starts at once, on any network and with a low battery.
- The splash screen stays until the first screen is ready, instead of giving way to a spinner or to the wrong theme.
- Releases carry a baseline profile, so that Android can compile the start, the course list and the course screen ahead of time.
- Background checks use much less data: only courses with changes are downloaded again, with a full check every 12 hours.
- Opening the app does not check again within 30 minutes.
- New course list: every course has its cover at the side, the progress is also written as a percentage and the filters are chips.
- What could not be refreshed for lack of a connection is refreshed when it returns.
- File rows show the type, size and date of each file, and links that open in the browser are marked and name their site.
- File sizes use the decimal separator of the device's language.
- Material 3 is updated to 1.5; the app looks the same.

### Fixed

- The clock and the icons at the top stay readable when the app and the phone use different themes.
- Subsections are shown where the teacher put them.
- A download interrupted by closing the app or losing the connection is no longer lost.
- The logo and the card of the sign-in screen are no longer cut while they come in.
- A background check that cannot refresh the course list tries again instead of ending as done.
- A refresh that fails is shown, with a button to retry, also when saved content is on screen.
- Downloaded images, audio and video open without a connection.
- A failed share or "open with" shows a message instead of doing nothing.
- Tapping a downloaded file that no installed app can open shows a message instead of an empty list of apps.
- Screen readers say whether a section or folder of a course is open or closed.
- With large text the name of a course is no longer cut.
- With large text the theme can be read and chosen in the settings, and "Check now" no longer squeezes its row.
- Course materials are listed in the order set by the teacher instead of by internal id; courses already cached are reordered the next time they are refreshed.
- A permission denied by WeBeep on a single request no longer signs the user out and deletes the local data; only a rejected token does.
- A late answer to a request made with an older token no longer ends the current session.
- Network retries respect the server's `Retry-After` and are spread randomly, and WeBeep requests give up after 60 seconds in total.
- The course progress bar shows the real percentage instead of being full as soon as a course is started.
- Accented and special characters in names are shown correctly.
- Course, section and material names follow the app's language when WeBeep provides more than one (applied at the next refresh).
- Logging out no longer breaks the HTTP and image caches, and the previous user's images are also removed from memory.
- An error sent by WeBeep in place of a file or image is no longer saved as if it were that file.
- With large text the search field and the course filters are no longer cut.
- On wide screens the search field and the filters no longer stretch across the whole window.

## [1.2.0] - 2026-11-13

### Added

- Release workflow: pushing a `vX.Y.Z` tag (or running it manually for an existing tag) builds the signed APK and AAB and publishes them with checksums and the signing certificate SHA-256. The `debug-latest` release is now labelled as a developer build.

### Changed

- Removed the migration from the old `EncryptedSharedPreferences` store and the deprecated `security-crypto` dependency. Users upgrading from a version before 1.1.0 must sign in again; the old preferences file and its Keystore key are deleted on first launch.
- Removed the unused Ktor ContentNegotiation plugin and its two dependencies (responses are parsed by `MoodleApiService`) and the unneeded `-dontwarn` rules from the R8 configuration.
- Build toolchain cleanup: AGP built-in Kotlin and the new DSL (no `kotlin-android` plugin), AGP 9 defaults instead of the deprecated opt-out flags, Kotlin language level 2.4 instead of 2.1, `activity-compose` 1.13.0, `lifecycle-runtime-compose` 2.11.0 and the relocated `hiltViewModel` import.
- `TokenManager` now sits on a small `CredentialStore` interface and is covered by JVM tests; tests were also added for navigation transitions and actions and for the PDF viewer components.

### Fixed

- Signing in on a device with no browser installed shows a message instead of crashing the app.
- Rotating the device while a video plays keeps the playback position and the paused state instead of restarting from the beginning.
- Links to other hosts that merely contain `pluginfile.php` open in a Custom Tab instead of being downloaded in-app, and the session token is only added to HTTPS requests on the WeBeep host.
- The offline state follows the default network only, so a secondary network losing validation no longer reports the device as offline.
- Course, section and module names show `&` instead of `&amp;`: HTML entities are now decoded in every name, not only in multi-language ones.
- Reopening the app after the background sync found the session expired returns to the login screen instead of an empty dashboard.
- The login button no longer encrypts and writes the SSO passport on the main thread.
- Logout no longer loads the WebView engine to clear cookies the app never had; a device without a usable WebView can no longer break the local data wipe.
- "Check now" in Settings no longer stays stuck when the device is offline or the check fails: it shows that the check is queued until a connection is available and becomes available again when the check ends.
- Leaving a course while a file is downloading no longer cancels the download, and tapping download again on a file already downloading does not start a second copy.
- Files opened with another app or shared from the viewer keep their title as file name instead of an internal code.

### Documentation

- Confirmed on a real device (2026-10-13) that the PoliMi SSO requires the `moodlemobile://` callback scheme: the server forces it, and a build with only `webeepandroid://` could not complete login. The scheme is kept and documented as an accepted risk (collision with the official Moodle app, audit SEC-05).

## [1.1.0] - 2026-10-13

Everything on `master` since the `v1.0.1` tag, ending with the code-quality stack (PRs #37 to #44).

### Added

- Background checks notify files that were first seen inside the app, and an unread notification accumulates new files instead of being replaced. Settings shows when the last check ran and has a "Check now" button.
- Persistent course folders, a richer file viewer and predictive back transitions.
- Adaptive layouts, and screens that recreate in place on rotation.
- Restyled settings (grouped, tonal surfaces) and a new "layered glass" launcher icon.
- Bundled Outfit and Inter fonts, Material 3 colour roles and spacing tokens.
- ktlint (blocking), detekt with Compose rules (blocking) and a Kover line-coverage floor of 75% in CI.
- `SECURITY.md` (private vulnerability reporting), `CODE_OF_CONDUCT.md` (Contributor Covenant 2.1), issue forms and a pull request template.
- Optional `scripts/pre-commit` hook, `docs/ARCHITECTURE.md`, architecture decision records in `docs/adr` and `CONTRIBUTING.md`.
- 488 JVM unit tests, including Room DAO and migration tests and Compose UI tests of every screen (Robolectric).

### Changed

- Every feature is layered as `presentation -> domain <- data`. Domain code is pure Kotlin. Each feature has its own Hilt module in `feature/<x>/di`.
- One error model: `Resource<T>` / `DataError` in `core/common`. The UI maps errors to localized strings.
- Every screen has one `StateFlow<XUiState>`, one-shot effects through a `Channel`, and a stateful `XRoute` / stateless `XScreen` split with previews.
- Navigation uses type-safe `@Serializable` routes, with one destination builder per feature.
- Credentials are stored in a Tink-encrypted store backed by Android Keystore instead of `EncryptedSharedPreferences`. Existing installs are migrated.
- New application id `io.github.alethegoat.webeep`. Target SDK 36, compile SDK 37, Kotlin 2.4.20, AGP 9.4.1.
- Course and dashboard lists load lazily per row. Detail screens slide so the back gesture tracks the finger.
- A download tracker is shared by every screen that offers a download.

### Fixed

- An expired token in the file viewer now says "session expired" instead of a generic error.
- Downloaded files with spaces in the name get the right MIME type.
- Coroutine cancellation is no longer reported as an error.
- The snackbar dismiss button now has an accessibility label.
- Background checks that were cancelled or lost notifications now resume and deliver them later.
- New and updated file notifications are reported correctly.
- Navigation jank in the course list.

### Security

- The user's full name is no longer stored. Neither is the SSO `private_token`.
- Tokens no longer travel in navigation routes. The SSO callback goes through an in-memory relay.
- URLs are stripped of tokens before they reach Room or a route.
- Tokens are sent in the POST body, and responses that carry them are `no-store`. Logs redact `wstoken`, `token`, `private_token` and Bearer values.
- Logout and a server-revoked session wipe the database, downloads, sync state, notifications, cookies and caches.
- Release builds fail without a keystore. The security audit of 2026-09 (`docs/AUDIT-2026-09.md`) was largely addressed.

### Removed

- Dead code and duplicated constants.

## [1.0.1] - 2026-06-06

### Changed

- Dynamic Moodle URLs and module filtering are handled in one place.
- Code smells fixed: hard-coded dispatchers, exception handling and regexes.
- README rewritten as a bilingual (EN/IT) document.

### Fixed

- Phantom `index.html` files returned by the Moodle API no longer cause false new-file notifications.

## [1.0.0] - 2026-06-06

First tagged version.

### Added

- Notifications grouped by course, with a deep link that opens the course.
- New launcher icon.

### Fixed

- Background sync and notification channel are initialized at startup.

[Unreleased]: https://github.com/alethegoat/WeBeepAndroid/compare/v2.0.1...HEAD
[2.0.1]: https://github.com/alethegoat/WeBeepAndroid/compare/v2.0.0...v2.0.1
[2.0.0]: https://github.com/alethegoat/WeBeepAndroid/compare/v1.2.0...v2.0.0
[1.2.0]: https://github.com/alethegoat/WeBeepAndroid/compare/v1.1.0...v1.2.0
[1.1.0]: https://github.com/alethegoat/WeBeepAndroid/compare/v1.0.1...v1.1.0
[1.0.1]: https://github.com/alethegoat/WeBeepAndroid/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/alethegoat/WeBeepAndroid/releases/tag/v1.0.0
