# Architecture

WeBeep Android is a single Gradle module (`:app`), next to `:baselineprofile`, which only generates its startup profiles and benchmarks it (see [Startup](#startup)). Sources live in `app/src/main/java/it/polimi/webeep`. The app reads Moodle's REST web service, keeps the result in Room, and draws it with Jetpack Compose. Reads go through the local cache first, so screens work offline.

Decisions behind this layout are in [docs/adr](adr/README.md). Contribution rules are in [CONTRIBUTING.md](../CONTRIBUTING.md).

## Package map

All paths are relative to `app/src/main/java/it/polimi/webeep`.

| Package | Contents |
|---|---|
| `core/common` | `Resource`, `DataError`, `resourceOf`, `runCatchingCancellable`, `cacheThenRefresh`, `updateDayOf`, `ConnectivityObserver`, `stripAuthFromUrl` (`MoodleUrls.kt`), Moodle text and exception helpers. Pure Kotlin. |
| `core/network` | `MoodleApiService` (Ktor over OkHttp), the interceptors, DTOs in `dto/`, `LogRedactor`, `NetworkMonitor`, `MoodleFileUrlBuilder`, `MoodleBinaryDownload`. |
| `core/database` | `WeBeepDatabase` (Room), `DatabaseMigrations`, `dao/`, `entity/`. |
| `core/datastore` | `TokenProvider` / `TokenManager`, `SecureStore` (Tink), `LegacySecurePrefsCleanup`. |
| `core/session` | `SessionExpiryHandler`, the `SessionDataCleaner` interface; `data/SessionDataCleanerImpl` and `data/SessionCaches`. |
| `core/storage` | `LocalFileStore` (size-capped private directory), `MimeTypes.kt`. |
| `core/ui` | `components/` (shared composables), `theme/`, `util/` (`ObserveEffects`, `DataErrorMessages.kt`, motion and window helpers). |
| `core/di` | Hilt modules for dispatchers, network, database, DataStore and core bindings. |
| `feature/auth` | SSO login. |
| `feature/dashboard` | Course list, search and filters, profile header. |
| `feature/course` | Course sections, modules and files; `CourseContentMapper`. |
| `feature/download` | Downloads to private storage: `DownloadWorker`, `FileDownloader`, `DownloadStorage`, and the storage screen. |
| `feature/news` | Files added or updated in every course, and which ones the user has seen. |
| `feature/deadlines` | What the user still has to do in every course, and the reminders: `DeadlineReminderWorker`. |
| `feature/search` | Search by name in the contents of every course. |
| `feature/fileviewer` | PDF, media, image and code viewers; the last page read of each PDF. |
| `feature/settings` | Theme, language, sync frequency, Wi-Fi only, logout. |
| `feature/sync` | `CourseSyncWorker`, scheduling, change detection, notifications, `SyncState`. |
| `navigation` | `Routes.kt`, `NavGraph.kt`, `NavTransitions.kt`, `NavigationCallbacks.kt`. |

Each `feature/<x>` is split into `domain`, `data`, `presentation` and `di`. `feature/sync` and `feature/download` also keep their worker at their root (see [Background sync](#background-sync) and [Downloads](#downloads)). `feature/sync` has no `presentation` package.

## Dependency rule

```mermaid
flowchart LR
    subgraph Feature["feature/x"]
        P[presentation] --> D[domain]
        DA[data] --> D
        DI[di] -.binds.-> DA
    end
    P --> CUI[core/ui]
    DA --> CN[core/network]
    DA --> CDB[core/database]
    DA --> CDS[core/datastore]
    D --> CC[core/common]
    CN --> CC
    CDB --> CC
    NAV[navigation] --> P
    APP[MainActivity / WeBeepApp] --> NAV
```

- `presentation` and `data` depend on `domain`. `domain` depends on neither. No `domain` file imports `android.*` or `androidx.*`.
- `presentation` never imports another feature's `data`. `domain` never imports `core/ui`.
- `data` talks to `core/network`, `core/database` and `core/datastore`. Repository interfaces live in `domain`; implementations are bound in `feature/<x>/di`.
- Features may use another feature's `domain` types. Current links: `course` to `download`; `fileviewer` to `course` and `download`; `auth` and `settings` to `sync`; `settings` to `auth`, `deadlines` and `download`; `sync` to `course`, `dashboard`, `deadlines`, `news` and `settings`; `dashboard` to `deadlines`, `news`, `search`, `settings` and `sync`; `search` to `course`, `dashboard`, `download` and `sync`; `deadlines` to `settings` and `sync`; `course` to `news`; `news` to `course` and `sync`. `course` and `dashboard` also use the labels in `feature/news/presentation/NewsLabels.kt`, and `search` the row parts of `course` (`FileRowParts.kt`, `browserHostOf`).
- `core/session` is the exception that points the other way: `SessionExpiryHandler` uses `AuthRepository`, and `SessionDataCleanerImpl` uses the download, sync and reading position repositories and the reminders, because logout must wipe all of them.
- `navigation` is the only place that knows every feature's destination.

## Data flow

Example: the course contents screen.

```
Moodle REST (webservice/rest/server.php)
  -> MoodleApiServiceImpl        POST form, Ktor over the OkHttp client
  -> interceptors                Retry, PluginFileAuth, Token, Logging; NoStoreAuthCache (network level)
  -> CourseSectionDto            core/network/dto
  -> CourseContentMapper.map     feature/course/data; orders subsections, filters modules, strips tokens from URLs
  -> Course*Entity               Room, written by CourseContentDao.replaceCourseContent
  -> toDomain() (CourseEntityMapper.kt)   Room entities to Section / Module / FileResource
  -> GetCourseContentsUseCase    cacheThenRefresh: CachedList (sections and state of the refresh)
  -> CourseDetailViewModel       combines the flow with search and folder state
  -> CourseDetailUiState         rendered by CourseDetailScreen
```

Details:

- `MoodleApiService` has six calls: `getSiteInfo`, `getEnrolledCourses`, `getCourseContents`, `getUpdatesSince`, `getActionEvents`, which read, and `setFavouriteCourse`, the only one that writes: it is not marked read-only, so it is never repeated by itself. Requests are `POST` forms. `TokenInterceptor` adds `wstoken` to the form body for the trusted host (`MoodleFileUrlBuilder.TRUSTED_HOST`). It ends the session only when the token actually sent is rejected (401, or a 2xx/403 body with `invalidtoken`) and is still the current one. `accessexception` can also be a plain permission denial, so it is first confirmed with one `core_webservice_get_site_info` call: an expired token answers `invalidtoken` to it.
- Module types (`ModuleType`) fall in three groups. `FileBearing` (`resource`, `folder`) holds files: they are counted, downloaded, shown in the viewer and watched by the background sync. `Link` (`url`, `lti`, `webex`) opens an address. `Activity` is every other module with a page, except `label` and `subsection`: it has no files and opens on WeBeep. Activities without a page are left out.
- A Moodle 4.5 subsection is a `subsection` module in its parent plus a section of its own at the end of the list. `CourseContentMapper` moves that section after its parent; `CourseSectionEntity.section` stores the resulting order.
- `RetryInterceptor` retries only idempotent methods and POSTs marked read-only by `MoodleApiServiceImpl.READ_ONLY_WS_HEADER`, up to 3 attempts, on network errors, 429 and 5xx. It waits as `Retry-After` asks (beyond 10 s it returns the response), otherwise it backs off with jitter. Protocol and certificate failures are not retried. REST calls have a 60 s overall timeout covering all attempts; file downloads have none.
- `PluginFileAuthInterceptor` appends `token=` to `pluginfile.php` file requests, because Moodle requires it there. `NoStoreAuthCacheInterceptor` marks such responses `no-store` so they never reach the OkHttp disk cache.
- Moodle errors in a 200 response become `MoodleException`. `toDataError()` (`core/common/DataErrorMapper.kt`) classifies them.
- The dashboard follows the same shape: `DashboardRepositoryImpl.syncCourses` maps `CourseDto` to `CourseEntity` and calls `CourseDao.replaceAllCoursesIf`, which looks at the session again inside the transaction. `GetCoursesUseCase` wraps it in `cacheThenRefresh`.
- Favourites are written to the cache first and then to Moodle (`DashboardRepositoryImpl.setFavourite`); a failure puts the old value back. A list asked for before a change does not overwrite it. The star is shown only if the site has `core_course_set_favourite_courses` (`ServerFunctions`).
- Mappers are the single place where URLs are stripped (`stripAuthFromUrl`) before they reach Room.
- Repositories switch to the injected `@DefaultDispatcher` for mapping. Dispatchers come from `core/di/DispatcherModule.kt`; do not hard-code `Dispatchers.*` in new code.

## Offline-first

`cacheThenRefresh` (`core/common/CacheThenRefresh.kt`) is shared by `GetCoursesUseCase`, `GetCourseContentsUseCase` and `GetDeadlinesUseCase`. It emits `CachedList(items, refresh)`: every cache change, with where the one network refresh stands.

1. The first emission is the cache with `RefreshState.Running`.
2. If `ConnectivityObserver.isOnline` is true, it runs the refresh. If the check itself fails, it assumes online. Offline nothing is requested and the state is `Offline`.
3. The refresh ends in `Done` or `Failed(DataError)`. A failure never hides the cached items. `Done` waits for Room to report what was just written, so the first load does not flash an empty state.

The ViewModels of the dashboard, of the course and of the deadlines map it the same way:

| Items | Refresh | Screen |
|---|---|---|
| some | any | content, plus the notice below |
| none | `Running` | loading; an empty state already shown stays |
| none | `Done` | empty |
| none | `Offline` | network error |
| none | `Failed` | that error |

- **One way to load.** The first load, pull-to-refresh, "retry" and reconnection all call the same function, which cancels the load in flight and keeps the content on screen. Only a refresh the user asked for shows the pull indicator, until any outcome.
- **Reconnection.** When the device goes back online and the last outcome was `Offline` or `Failed(Network)` (`waitsForNetwork`), the screen refreshes once. Never after `Done`.
- **Expired session.** The repositories throw before any request when there is no token, and `Failed(Unauthorized)` shows no notice: the session banner already says it.
- **Notice.** `refreshProblemOf` (`core/ui/util/RefreshProblem.kt`) turns the state and the connectivity into "offline" or "failed". `RefreshStatus` (`core/ui/components`) draws it in the list header of the three screens, with the time of the last update.
- **Last update.** The dashboard reads `courses.lastSyncTimestamp`, the course reads `course_sync_meta`, written by `CourseContentDao.replaceCourseContent` in the same transaction as the contents (also by the background worker), and moved forward when a background check finds nothing new. Courses cached before database version 7 have no row and show no time. `updateDayOf` chooses between time, "yesterday" and date by calendar day in the device's zone.

Downloaded files and the viewer cache are plain files in app-private storage, so they open without a network.

The file viewer looks for every type of file in the downloads first, then in its cache, and only then on the network, which is the only step that needs a session. Audio and video without a local copy are streamed and not cached. The player holds the audio focus while it plays and never plays in the background, which from Android 17 needs a media service. The cache (80 MB) is trimmed after a successful download, least recently used first. One mutex per cache entry keeps the page and "share" from downloading the same file twice. The last page of each PDF is in its own DataStore file, `reading_positions`, keyed by a hash of the download key. While a PDF is zoomed and still, the visible part of each page is rendered again at screen resolution (`PdfRegionGeometry.kt`, `PdfZoomRegions.kt`). PDFs and images have a floating bar for zoom (and page, in PDFs) that is shown and hidden with the top bar; with TalkBack or Switch Access both stay (`core/ui/util/AssistiveNavigation.kt`, decided in `FileViewerScreen`).

Room is the source of truth. Its schema version is 10 (`WeBeepDatabase`); version 7 added the table `course_sync_meta` (`courseId`, `lastSyncedAt`), whose rows go away with their course, version 8 its column `lastFullSyncAt`, version 9 the table `course_changes` (see [What's new](#whats-new)), and version 10 the table `deadlines` (see [Deadlines](#deadlines)). A write that would change nothing is skipped: `replaceCourseContent` and `replaceAllCourses` move only the times, and the list flows are `distinctUntilChanged`. Migrations are in `DatabaseMigrations.ALL`. Release builds fall back to a destructive reset only on downgrade; debug builds also reset on a missing migration (`core/di/DatabaseModule.kt`).

## Error model

- `Resource<T>` is `Success(data)` or `Error(error: DataError, throwable)`.
- `DataError` is `Network`, `Unauthorized`, `Forbidden`, `Server(errorCode)`, `Storage` or `Unknown`.
- Data-layer calls return `Resource` through `resourceOf { ... }`. It maps any `Exception` with `toDataError()` and keeps the throwable for logging.
- The UI never shows exception text. `DataError.toMessageRes()` (`core/ui/util/DataErrorMessages.kt`) maps each case to a string resource. The file viewer has its own finer mapping, `DataError.toViewerError()` in `feature/fileviewer/presentation/FileContentState.kt`. Login uses `LoginError` and `LoginErrorMapper`.
- **Cancellation rule.** `resourceOf` rethrows `CancellationException`. Best-effort code that does not return a `Resource` uses `runCatchingCancellable`, which also rethrows it. Never use `runCatching` around suspending code, and never catch `Exception` without rethrowing cancellation.
- `Resource<T>.getOrThrow()` is for code, like the sync worker, that wants to turn a failure back into an exception it handles itself.

## UI conventions

Every screen follows the same pattern. `feature/course/presentation` is the fullest example.

- **UiState.** One `StateFlow<XUiState>` per ViewModel. State is immutable (`@Immutable` data classes, sealed interfaces for mutually exclusive stages such as `DashboardContent`). Strings in state are `@StringRes` ids, not text.
- **Action.** `XAction` is a sealed interface of user intents. The ViewModel exposes `onAction(action)`. Screens that need only one or two callbacks may pass lambdas instead (`DashboardScreen` takes navigation lambdas next to `onAction`).
- **Effect.** One-shot events that need an Activity or navigation use `Channel<XEffect>(Channel.BUFFERED)` exposed as a flow. Features with effects: auth, course, dashboard, fileviewer, settings.
- **Route / Screen split.**
  - `XRoute` owns the `hiltViewModel()`, collects state with `collectAsStateWithLifecycle`, and handles effects with `ObserveEffects` (`core/ui/util/ObserveEffects.kt`, which collects only while the screen is STARTED).
  - `XScreen(state, onAction, ...)` is stateless. It gets everything as parameters, which is what makes Compose UI tests and previews cheap.
- **Previews.** Stateless screens and components have `@Preview` functions. Shared sample data sits beside them (`CourseDetailPreviewData.kt`, `CourseCardPreviews.kt`). Kover excludes `@Preview` functions.
- Navigation callbacks are wrapped with `dropUnlessResumed` so a tap during a transition does not push twice.
- **Transitions stay smooth by doing nothing else meanwhile** (`core/ui/util/SharedMotion.kt`). A destination puts its screen in `NavScreen`, or uses `Modifier.rasterizedInTransition()`, so that the moving screen is a texture and is not drawn again at each frame. What is long to compose, or animates by itself, waits for `hasScreenArrived()`: the materials of a course that land during the transition show when it ends.

## Navigation

- Routes are `@Serializable` types in `navigation/Routes.kt`: `Login`, `Dashboard`, `Settings`, `Storage`, `CourseNews`, `Deadlines`, `Search(query)`, `CourseDetail(courseId)`, `FileViewer(url, title, mimeType, courseId)`.
- Routes carry only what a screen cannot look up itself. They never carry tokens. `FileViewer.url` has been through `stripAuthFromUrl`. ViewModels read their arguments with `SavedStateHandle.toRoute<T>()` (covered by `navigation/RoutesTest.kt`).
- Each feature exposes one `NavGraphBuilder` extension in its `presentation/*Navigation.kt`: `loginDestination`, `dashboardDestination`, `settingsDestination`, `courseDestination`, `fileViewerDestination`. `NavGraph.kt` wires them and supplies the callbacks, so features do not know each other's routes.
- **Two panes.** Where `paneLayoutFor` finds room (at least 840 dp by 480 dp, or a separating hinge with 320 dp on both sides), the `Dashboard` destination shows the list and a course side by side (`CoursePanes`). A phone on its side is too short and keeps one screen at a time.
  - The course in the pane is an id in the saved state of the dashboard's entry, not an entry of the back stack: back leaves the app, as from the dashboard. The pane is a nested `NavHost` that always holds one destination, so `CourseDetailViewModel` reads its route as usual.
  - `AppNavigator.openCourse(courseId)` chooses between the pane and `CourseDetail` over the current screen; the dashboard, the search, the news and the notifications all call it. From the search and the news the course opens over them, so that back returns to the results.
  - When the window shrinks, the course in the pane fills it and back returns to the list. When it grows, a `CourseDetail` opened over the dashboard stays over it: moved into the pane it would be a new entry, without its open folders and position. The next course opens beside the list.
  - `material3.adaptive` only reports the hinges. Its scaffold is not used, because its animated panes would sit between the cards and the shared transition to the course.
- `NavController.navigateToLogin()` clears the whole back stack and is a no-op if login is already showing. Logout, the loss of the session (`WeBeepApp`) and the SSO deep link call it. `navigateToLoginOnTop()` is what the "session expired" banner uses: it pushes login over the current screen, so back returns to the offline content. The SSO deep link does the same while the session is `EXPIRED` (`navigateToLoginFor`), so a failed login does not hide that content. Back is ignored while a login is being completed. After a login `navigateToDashboard()` clears the stack, because older screens may hold another user's data in memory. The start destination is the dashboard unless the session is `LOGGED_OUT`.
- **Notification deep link.** `SyncNotifier` builds a `PendingIntent` for `MainActivity` with the int extra `SyncExtras.COURSE_ID` (`"EXTRA_COURSE_ID"`). `DeadlineNotifier` does the same with the boolean extra `DeadlineExtras.OPEN_DEADLINES`. `MainActivity.checkNotificationIntent` notes what to open and removes the extra from the intent. Once the `AppNavigator` is ready, `openPendingScreen` opens the course (`openCourse`) or `Deadlines` unless the session is `LOGGED_OUT` (what is cached is readable with an expired session). Intents are consumed only on a fresh start, so rotation does not replay them.
- **SSO callback.** The app requests `webeepandroid://`, but the PoliMi server forces the `moodlemobile://` scheme, so in practice the callback arrives on `moodlemobile://`; both schemes are accepted. It comes back in one of two ways: as the result of the Auth Tab, which `LoginViewModel` receives from the Route, or as a deep link, which `MainActivity.consumeSsoDeepLink` takes, clearing `intent.data`. Both hand it to `SsoCallbackRelay`, which delivers one answer per sign-in attempt. The login screen collects it from the relay; the token never enters a route.
- **No implicit deep links.** No destination declares a deep link, because the activity is exported (`appDestinations` in `NavGraph.kt`). Navigation adds none for type-safe routes and ignores destination ids sent by another app; `navigation/NavGraphDeepLinkTest.kt` checks both.

## Startup

- The splash screen stays until the first screen is composed with the stored theme (`SplashGate`), for 1.5 s at most: after that the app shows what it has, spinner included. `AppStartViewModel` reads the theme preferences once per process, so a recreated activity is never held and never drawn with the wrong theme first.
- `LegacySecurePrefsCleanup` runs at the first start of an install (again at the next one if it failed) and at every logout.

### Startup and baseline profile

`app/src/release/generated/baselineProfiles/` holds `baseline-prof.txt` (compiled ahead of time on the user's device; `profileinstaller` installs it where the store does not) and `startup-prof.txt` (orders the dex files). Both are generated by `:baselineprofile` and committed: no build, in CI or for a release, needs a device.

The journeys are the cold start up to the login screen, which alone makes the startup profile, and the dashboard and a course, scrolled. The last two are behind the sign-in, so `ProfilingActivity` (`app/src/profiling`) shows the same screens with invented data. It exists only in the `nonMinifiedRelease` and `benchmarkRelease` build types, never in `debug` or `release`.

Regenerate them after changing the start of the app, the dashboard or the course screen, or after upgrading Compose or Navigation. Use an emulator (or a device with Android 13 or later) that does not have the app: the run installs it under the release's id and uninstalls it at the end, with its data.

```bash
ANDROID_SERIAL=emulator-5554 ./gradlew :app:generateBaselineProfile
```

The benchmarks compare cold start, dashboard scrolling and opening and leaving a course with and without the profile. The last argument is only for an emulator, whose figures are good for that comparison and nothing else:

```bash
ANDROID_SERIAL=emulator-5554 ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR
```

## Downloads

A download is WorkManager work, so it survives the death of the process and waits for the network. See [ADR 0008](adr/0008-downloads-as-persistent-work.md).

- A file is identified by `downloadKeyOf(url)`: the URL without token, query and Moodle's revision number. The name on disk (`DownloadableFile.localName`) still includes the revision, so it names one version.
- `DownloadWorker` (`it.polimi.webeep.feature.download.DownloadWorker`) runs one unique work per key. **Its fully qualified name is stored in WorkManager's queue on installed apps. Do not move or rename it.** It needs a connection, any connection, and uses no foreground service.
- `FileDownloader` resumes a partial file with `Range` and `If-Range` when the server gave a strong `ETag`, and checks the `ETag` and `Content-Range` of the answer itself. At most 3 transfers run at once, to leave room for REST calls on the same host.
- `DownloadStorage` owns `filesDir/downloads` and the `downloads` table. A writer must still own its file to create, truncate or commit it, which stops a late worker after a cancel or a wipe. Once per process it reconciles the table with the directory, which it lists only once. The table has no foreign key to the course tables.
- Finished downloads are never removed to make room (only the viewer cache has a budget). The storage screen, reached from the settings, lists them by course (`DownloadRepository.storedFiles`) and deletes them.
- "Download all" on a section or folder is one `enqueueAll` after a confirmation that compares the known sizes with the free space; `bulkActionFor` decides which button a row shows.
- The screens combine `DownloadRepository.snapshot` (WorkManager's state and the table) with their content; `DownloadSnapshot.stateOf` decides what a row shows.

## Background sync

`feature/sync` refreshes courses periodically and notifies about new or updated files. It never downloads files by itself.

- `CourseSyncWorker` (`it.polimi.webeep.feature.sync.CourseSyncWorker`) is a Hilt `@HiltWorker` `CoroutineWorker`. **Its fully qualified name is stored in WorkManager's queue on installed apps. Do not move or rename it.** `WeBeepApplication` supplies the `HiltWorkerFactory`. The periodic and the one-shot run can be due together: they work one after the other, so an older answer never replaces a newer snapshot.
- `SyncScheduler` (implements `SyncScheduling`) enqueues unique periodic work `"CourseSyncWorker"` and unique one-shot work `"CourseSyncWorkerImmediate"`. Interval comes from `SyncFrequency`. Automatic work needs a connected or unmetered network (Wi-Fi only setting) and battery not low. A check the user asks for (tagged `manual_check`) only needs a network and replaces a one-shot that is not running yet. Changing the settings also re-enqueues a queued automatic one-shot, or cancels it when checks are turned off. With no token, it cancels everything.
- The worker: delivers changes left over from an interrupted run, refreshes the course list, checks courses (2 at a time, current courses first via `CourseSyncOrder`), records the run, then delivers notifications. What was fetched is recorded in a single `SyncState` update at the end, also when the run is stopped halfway, unless a logout stopped it. It returns `retry` when the course list cannot be refreshed, on a fatal error or when every course failed, up to 5 attempts, then `failure`. Partial success counts as success. If the token is rejected during a run, it posts one "session expired" notification and returns `failure`; later runs have no token and stop at once.
- A check downloads a course only when it may have changed (`CourseChecker`, rules in `CourseCheckPolicy`; see [ADR 0009](adr/0009-incremental-sync.md)). It downloads it in full when it was never fetched, the sync has no snapshot or the app cached something the sync has not seen, the last full fetch is 12 hours old or in the future (1 hour for "check now"), or the server does not offer `core_course_get_updates_since`. Otherwise it asks that function about settings and files changed since the last full fetch, less 1 hour, and downloads only on a yes or an error; on a no, only the times move. A course that ended over 30 days ago is checked at most weekly by automatic runs.
- The one-shot enqueued at app launch or sign-in (input `launch_check`) makes no request when every course that is due was checked in the last 30 minutes. A manual one carries `manual_check`.
- `ServerFunctions` (`core/network`) holds, in memory, the functions listed by the last site info of the current user; it asks once when unknown and is cleared by the session wipe.
- `FileChangeDetector` compares two snapshots. Files are identified by module id, path and name, never by URL, because Moodle puts a revision number in pluginfile URLs. A file is `UPDATED` when `timeModified` grew, or its size changed when times are unknown. A course with no previous snapshot only sets the baseline.
- `SyncState` (`feature/sync/domain/model/SyncState.kt`) is persisted by `SyncStateStore` as `sync_state.json` in `noBackupFilesDir`, written through `android.util.AtomicFile` and serialized by a mutex. Fields: `snapshots`, `undelivered`, `pending`, `lastCheckAt`. Names are the on-disk format. A corrupt file costs one silent baseline sync.
  - `undelivered`: detected, not yet notified. Saved atomically with the new snapshot, so an interrupted run loses nothing.
  - `pending`: shown in notifications the user has not dismissed; later syncs add to them.
- `SyncNotifier` (implements `SyncNotifications`) posts one notification per course plus a group summary. The lock-screen version has no course or file names. If notifications are off (`NotificationAccess`), changes stay in `undelivered`. The permission is asked from a card on the dashboard, once; the settings screen shows the current state and leads to the system settings. The "session expired" notification carries no personal data, is not posted while the app is in the foreground (the banner is there) and is removed by the next login.

## What's new

`feature/news` lists the files that the background sync found added or updated. It reads the table `course_changes`, one row per file (course, module, path and name), with the time of the check that found it and the time the user saw it.

- `CourseSyncWorker` detects the changes once and gives them to `CourseNewsRepository.record` **before** it stores the snapshots and `undelivered` in `SyncState`. A run killed between the two finds the same changes again, and the unique key keeps one row; in the other order the new snapshots would hide them for good. If the rows cannot be written, the error is logged and the notifications still go out.
- A new change of a file replaces its row under a new id and makes it unseen. A file updated before the user saw it as new stays `ADDED`. The first look at a course is a baseline, not news. Every sync deletes the rows older than 60 days.
- The table has a foreign key to `courses`, so leaving a course or logging out deletes its rows. It has none to `module_contents`, which is rewritten at every refresh: the file to open is found by module, path and name when the list is read. A file that is gone stays in the list and leads to its course.
- **Seen.** In the list, a file counts as seen when the list stops with it on screen. In a course, all its news count as seen once the contents are on screen. Both screens keep the marks until the visit ends. The dashboard counts what is unseen: on a card, in the top bar and on each course.
- Notifications do not depend on any of this: they work from `SyncState` alone.

## Deadlines

`feature/deadlines` lists what the user still has to hand in or answer. It asks Moodle's calendar (`core_calendar_get_action_events_by_timesort`) from 14 days ago to 180 days ahead, in pages of 50 and four pages at most. Moodle takes an event off the list once it is done, so `DeadlineDao.replaceAll` replaces the whole table.

- It is refreshed when the list is opened, at the end of each background check, whose result it never changes, and before a reminder. Where the site does not have the function (`ServerFunctions`), the background work skips it, and the button and the setting stay hidden until something is cached.
- An event that only says when an activity opens is not a deadline and is dropped. The page to open is kept only on the WeBeep host and without a token; it opens in a Custom Tab.
- The table has no foreign key to `courses`: Moodle can report a course that is not in the list.
- **Groups.** `groupDeadlines` works with calendar days in the zone of the device. The screen receives the time as a parameter: `rememberCurrentTime` reads it on resume and once a minute.
- **Reminders.** `DeadlineReminderScheduler` keeps one work in the queue, for the first reminder to come. `DeadlineReminderWorker` tries to refresh for 20 s, reminds of what came due since the time it was planned for, and plans the next one from the moment it looked at the clock, so nothing is lost or repeated when Android runs it late. A work per deadline would take the few places that WorkManager has with Android from the sync and the downloads. No exact alarm is used, because it needs a permission: the settings say "about". `ReminderPlanner` holds the rules, without Android. `it.polimi.webeep.feature.deadlines.DeadlineReminderWorker` **is stored in WorkManager's queue on installed apps. Do not move or rename it.**
- **Changes.** Every refresh and every change of the setting plan again. A reminder that is due and that Android is holding back stays in the queue, because it will plan the next one.
- **Notifications.** They have a channel of their own and a tag per event, since the ids are those of the courses in the sync notifications. They give the date, not the time left, and the lock screen shows no names. The wipe at logout cancels the work and the notifications.

## Search

`feature/search` finds courses, files, folders, links and activities by name. It asks the network nothing: `SearchDao` reads the names that Room already holds for the course screen, so there is no table and no index to keep in step.

- `SearchIndex` is built once when the screen opens, and again if a course changes meanwhile. It folds case and accents (`foldedForSearch`), which SQLite's `LIKE` cannot do outside ASCII. A query then only compares strings, off the main thread, 150 ms after the last key.
- Every word has to match, in any order, and at least one in the name of the entry itself; the others can be in its folder, section or course. Names that start with a word come first, then ongoing and favourite courses (`CourseSyncOrder`). Each group shows 50 matches and says how many more there are.
- A module with one file answers to both its name and the file's.
- Courses whose contents were never downloaded cannot be searched: the screen says how many they are.
- What is typed stays in the saved state, under the key of the route's argument. The row on the dashboard passes on what was typed there.

## Session and security

The user-facing summary is in the README [Security model](../README.md#security-model) section, and the data inventory is in [PRIVACY.md](../PRIVACY.md). This section covers how the code does it.

- **Login.** `LoginUseCase.generateSsoLaunchUrl` creates a numeric passport, stores it with a timestamp (`PendingPassports`: 10 minute TTL, at most 8), and `SsoBrowser` opens the Moodle launch URL: in an Auth Tab where the browser declares it, otherwise in a Custom Tab, otherwise in a plain browser. The app never sees the password. After a tab closed without an answer, the login screen offers to start again without the Auth Tab, which covers a CIE ID hand-off that does not work from it. See [ADR 0010](adr/0010-sign-in-through-an-auth-tab.md). On callback, `execute` decodes the blob, checks the passport hash against the pending passports, and validates the token with `getSiteInfo` before saving.
- **Token storage.** `TokenManager` (a `TokenProvider`) persists an `AuthRecord` through `SecureStore`: values sealed with Tink AES-256-GCM (key name as associated data), keyset wrapped by an Android Keystore master key, ciphertexts in a DataStore file under `noBackupFilesDir`. If Keystore is unusable, writes fail; nothing is written in clear. `LegacySecurePrefsCleanup` only deletes the old `EncryptedSharedPreferences` file and its Keystore master key; the old session is not imported. See [ADR 0005](adr/0005-encrypted-secure-store.md).
- **Required, accepted risk: `moodlemobile://`.** The manifest claims the `moodlemobile` scheme because the PoliMi server forces it (Moodle's `tool_mobile_forcedurlscheme`). Verified on a real device on 2026-10-13: a build that registered only `webeepandroid://` could not complete the SSO login, because the browser never returned to the app. Restoring `moodlemobile://` fixed it. The cost is a collision with the official Moodle app, which may also handle that scheme. An Auth Tab gives the callback to the app that opened it; without one (a browser that lacks it, "open in the browser", a redirect that lands outside the tab) another app could receive the callback or the user could be asked which app to open. The passport check and token validation in `LoginUseCase.execute` limit the impact. The scheme must stay (audit SEC-05).
- **Not stored.** The SSO `private_token` is dropped in `LoginUseCase.execute`. The user's full name is kept in memory only (`UserSession`, `UserProfile`); `AuthRecord` holds the token, user id and pending passports.
- **No tokens at rest elsewhere.** `stripAuthFromUrl` runs in `CourseContentMapper`, in the Room-to-domain mappers, in `DashboardRepositoryImpl` and before URLs go into a `FileViewer` route. Room never holds a token. `LogRedactor` masks `wstoken`, `token`, `private_token` and Bearer values; HTTP body logging exists only in debug builds, and not for files, which are logged by their headers.
- **Session loss.** `SessionState` is derived from the store: `ACTIVE` (token), `EXPIRED` (no token, user id known) and `LOGGED_OUT` (neither). `TokenInterceptor` removes only the token on an auth failure, so the session becomes `EXPIRED`: the data stays and `SessionExpiredHost` shows a banner over the dashboard, course and settings screens. `SessionExpiryHandler.sessionLost` emits when a session becomes `LOGGED_OUT`, after calling `AuthRepository.clearOrphanedData()` (under `NonCancellable`), and `WeBeepApp` then calls `navigateToLogin()`. At startup, `wipeStaleDataIfLoggedOut` removes data that nobody owns, and `sessionEndedWhileAway` sends a restored back stack to the login screen. Repositories check that the token they started with is still current before writing to Room. See [ADR 0007](adr/0007-keep-data-when-the-session-expires.md).
- **Wipe order.** Data is erased on logout, when a different user signs in (before the new session is saved) and when it is orphaned; `AuthRepositoryImpl` serializes these with one mutex. Each cancels sync work, clears the credentials on logout only, then runs `SessionDataCleaner.wipe()`:
  1. `clearAllTables()` (Room)
  2. `DownloadRepository.clearAll()` (cancels the download work, deletes files and records, prunes finished work)
  3. `SyncStateRepository.clear()`
  4. `ReadingPositionRepository.clear()`
  5. `DeadlineReminders.cancelAll()` (planned and shown reminders)
  6. cancel sync notifications and forget the server's functions
  7. HTTP cache (`Cache.evictAll`), viewer cache directory, Coil memory and disk caches

  Each step is isolated so one failure leaves the others running.

## Dependencies

Each dependency group resolves from one repository only (`settings.gradle.kts`). There is no `gradle/verification-metadata.xml`: Dependabot does not update it, so each of its pull requests would fail until someone regenerated it by hand.

## Testing strategy

Unit tests run on the JVM with `./gradlew test`. Details and conventions: [ADR 0006](adr/0006-jvm-first-testing.md) and [CONTRIBUTING.md](../CONTRIBUTING.md#tests).

- Plain JUnit for domain logic, mappers, interceptors (MockWebServer), use cases and ViewModels (`MainDispatcherRule`, Turbine, hand-written fakes in `app/src/test/java/it/polimi/webeep/util/fakes`).
- Robolectric for Room DAOs and migrations (`core/database`), `SavedStateHandle` routes, and Compose UI tests of each stateless screen (`util/ComposeTestSupport.kt`).
- `TokenManager` logic is tested on the JVM against an in-memory `CredentialStore`; `app/src/androidTest` runs it once more on the real Keystore, which Robolectric cannot provide. `SecureStore` itself (Tink + Keystore) is only exercised there. CI runs these tests on an emulator, in their own job.
- Kover enforces a minimum of 75% line coverage on the debug variant (`app/build.gradle.kts`). It is a ratchet: raise it when coverage rises.

## Where to put new code

- [ ] New Moodle call: add the DTO in `core/network/dto`, a method on `MoodleApiService`, and a test in `MoodleApiServiceTest`.
- [ ] New table or column: change the entity, bump `WeBeepDatabase.version`, add a migration to `DatabaseMigrations.ALL`, commit the exported schema, add a `MigrationTest` case.
- [ ] New feature: `feature/<x>/{domain,data,presentation,di}`; interface in `domain`, `Impl` in `data`, `@Binds` in `di`.
- [ ] Anything that can fail returns `Resource<T>` via `resourceOf`; suspending best-effort code uses `runCatchingCancellable`.
- [ ] New screen: `XUiState`, `XAction`, `XViewModel` (`@HiltViewModel`), `XRoute`, stateless `XScreen`, a preview, and a Compose test. Add `XEffect` only for one-shot events.
- [ ] New destination: a `@Serializable` type in `Routes.kt` and an `xDestination` builder in the feature; register it in `NavGraph.kt`. No tokens in the route.
- [ ] Any URL that is persisted or put in a route goes through `stripAuthFromUrl`.
- [ ] User-visible strings go in `res/values` and `res/values-en` (Italian is the default locale). Error strings map from `DataError` in `DataErrorMessages.kt`.
- [ ] Shared composable: `core/ui/components`. Shared helper with no Android dependency: `core/common`.
- [ ] Settings stored in the DataStore: add a key in `SettingsRepositoryImpl`; do not rename existing keys or enum constants.
- [ ] Fakes for new domain interfaces go in `util/fakes`.
- [ ] Add a line to the `[Unreleased]` section of [CHANGELOG.md](../CHANGELOG.md).
