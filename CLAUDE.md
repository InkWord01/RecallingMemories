# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project overview

拾忆 / RecallingMemories is a Kotlin Android app for lightweight "in-the-moment" memory capture. The app records text, photos/audio/media, people, tags, mood, time, and optional location; memories are viewed through timeline, search, map, "on this day" (那年今日), sharing/export, widgets, and profile/settings flows. Data is local-first (Room + files); optional manual WebDAV cloud sync uploads an end-to-end encrypted backup snapshot only when enabled and explicitly triggered.

The repository is a single-module Android project:

- Root project: `RecallingMemories`
- App module: `:app`
- Package / application ID: `com.recallingmemories`
- Min SDK 26; compile/target SDK 35
- Java/Kotlin target 17
- Gradle wrapper `gradlew.bat` on Gradle 8.9 (AGP 8.7.3, Kotlin 2.0.21, Compose compiler plugin)

## Common commands

Use the checked-in wrapper. In this Windows repository from bash, invoke it as `./gradlew.bat`.

```bash
# Build debug APK
./gradlew.bat assembleDebug

# Build release APK (minified/shrunk; uses app/proguard-rules.pro)
./gradlew.bat assembleRelease

# Install debug build on a connected emulator/device
./gradlew.bat installDebug

# Run Android lint for the debug variant
./gradlew.bat lintDebug

# Run local JVM unit tests for the debug variant
./gradlew.bat testDebugUnitTest

# Run a single local unit test class or method (when tests exist)
./gradlew.bat testDebugUnitTest --tests "com.recallingmemories.ExampleTest"
./gradlew.bat testDebugUnitTest --tests "com.recallingmemories.ExampleTest.methodName"

# Run instrumented tests on a connected emulator/device (when androidTest tests exist)
./gradlew.bat connectedDebugAndroidTest

# Run a single instrumented test class or method
./gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.recallingmemories.ExampleInstrumentedTest
./gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.recallingmemories.ExampleInstrumentedTest#methodName

# Run Gradle's aggregate verification tasks
./gradlew.bat check
```

There are 132 JVM unit tests under `app/src/test` covering use cases, policies, exporters, backup crypto, update/cloud sync logic, auto backup rotation, weather options and WebDAV client; the top-level `test/` directory contains image files, not Gradle tests. The wrapper fetches via Aliyun mirrors (see `settings.gradle.kts`) for fast builds in China.

## Architecture

Jetpack Compose app with MVVM-style screen ViewModels, Room for persistence, Hilt for DI, Coroutines/Flow for async state, WorkManager for scheduled background checks, Glance for app widgets, Coil for images, the AMap (高德) SDK for map + location, and the Android framework `PdfDocument` for PDF export (no iText/AGPL dependency). Sharing uses the Android system share sheet (no dedicated WeChat SDK).

### App startup and dependency injection

`App` (`@HiltAndroidApp`) implements `Configuration.Provider` to plug `HiltWorkerFactory` into WorkManager. In `onCreate` it:

1. Initializes `AttachmentStore` (sets the app context for resolving attachment paths).
2. Initializes `ThemeManager` (loads saved theme).
3. On an IO coroutine, applies any pending backup restore before Room opens, then sets `restoreCompleted` (SplashScreen waits on it), schedules enabled workers via `WorkScheduler`, and refreshes widget snapshots.

AMap SDK privacy consent is no longer granted automatically in `App.onCreate`: first launch shows `PrivacyConsentScreen`, and `PrivacyConsentManager` gates SDK initialization (accepting enables AMap; local-only mode leaves it disabled and the map page can ask again).

`MainActivity` calls `installSplashScreen()` (before `super.onCreate` and `enableEdgeToEdge`) so the `Theme.RecallingMemories.Splash` is swapped to `postSplashScreenTheme` and dismissed — skipping this leaves the splash icon overlaying the first frame. It sets edge-to-edge, adapts display cutout (shortEdges for Realme/OPPO notch), dynamically recolors the status/nav bar from the theme, and hosts `RecappTheme { AppNavGraph }`.

DI modules live in `di/`:

- `DatabaseModule` builds the Room database `recalling_memories.db` (with `MIGRATION_1_2` and `MIGRATION_2_3`) and provides the three DAOs.
- `AppModule` is now mostly a placeholder — location no longer needs a provided client (see Location below).

When adding injected workers, keep them `@HiltWorker` with assisted `Context`/`WorkerParameters` because WorkManager is configured through the app-level `HiltWorkerFactory`.

### Data layer

Room entities (`data/model/`):

- `MemoryEntity` (`memories`): id, text, createdAt (Long), locationName, latitude, longitude, weatherIcon, moodTag, **tags as comma-separated String**.
- `PersonEntity` (`persons`): id, name, contactIdentifier, avatarPath, relationship, birthday (ISO `yyyy-MM-dd`), note.
- `AttachmentEntity` (`attachments`): id, kindRaw (`photo`/`livePhoto`/`video`/`audio`), path, thumbnailPath, duration, createdAt, memoryId (FK → memories, CASCADE).
- `MemoryPersonCrossRef` (`memory_person_cross_ref`): many-to-many memory↔person, both FKs CASCADE, indexed (added in `MIGRATION_1_2`).
- `MemoryWithRelations`: `@Embedded` memory + `@Relation` people (via Junction) + attachments.

`Converters` converts `Date`↔`Long`. Database version is **3** with `exportSchema = true` (schemas go to `app/schemas`); bump and add a migration when changing schemas (the migration must match, since `fallbackToDestructiveMigration` is not enabled).

DAOs (`data/db/`) expose `Flow` queries and suspend mutations. `PersonDao.getAllWithMemoryCount` returns `PersonWithMemoryCount` (LEFT JOIN + COUNT + MAX(m.createdAt) for 「最近同行」 sorting); `PersonDao.observeById` and `MemoryDao.getByPersonWithRelations` power the person detail page. `MemoryDao.search` is a SQL `LIKE` over text/locationName/moodTag (the richer in-memory search lives in `SearchMemoriesUseCase`/`MemorySearch`).

Repositories (`data/repository/`) are thin wrappers. `MemoryRepository.setPeople` rewrites a memory's person associations (delete-then-insert). `AttachmentRepository.delete*` also deletes the underlying file via `AttachmentStore`.

Attachment bytes are stored under `app filesDir/Attachments/`; Room stores generated filenames/paths + metadata, never media blobs. `AttachmentStore` is a singleton with a `companion` holding the app context (initialized in `App`); paths may be absolute or relative to the Attachments dir.

### Domain layer

Domain models (`domain/model/`): `Memory`, `Person`, `Attachment` (with `Kind` enum), `SpacetimeAnchor` (timestamp + optional location/mood), `TimeOfDay` (greeting by hour).

`MemoryMapper` (`domain/mapper/`) converts entities↔domain. **Tags**: encoded as comma-separated; commas inside a tag are replaced with the full-width `，` on write (not decoded back) so they never break parsing. `Attachment` has `imageData: ByteArray?` for transient preview bytes (not persisted).

Use cases (`domain/usecase/`):

- `SaveMemoryUseCase` — the canonical write path: writes memory + attachments + person refs in **one Room transaction** (`database.withTransaction`), returning `Result<Unit>`.
- `SearchMemoriesUseCase` — the single in-memory multi-token filter + relevance scoring implementation; legacy `service/MemorySearch` delegates to it.
- `TimelineGroupingUseCase` — buckets memories into 今天/昨天/本周/本月/M 月/yyyy 年 M 月 groups.
- `OnThisDayUseCase` — the single month-day matcher (with Feb-29→Feb-28 fallback in non-leap years), excluding today itself; legacy `service/OnThisDayMatcher` delegates to it.

Typical read path: `Room DAO Flow` → `Repository` → `ViewModel` → `MemoryMapper`/use case → Compose state.
Typical write path: Compose event → screen `ViewModel` → `SaveMemoryUseCase` (or directly through a repository) → Room DAO; attachments go through `AttachmentStore`.

### UI and navigation

`MainActivity` enables edge-to-edge and hosts `RecappTheme` + `AppNavGraph`.

Navigation is centralized in `ui/navigation/`:

- `Screen` defines routes, including parameterized `memory/{memoryId}`, `share/{memoryId}` and `person/{personId}` (with `createRoute(id)` helpers).
- `Tab` defines the four bottom tabs: Record(记录), Timeline(时光), Map(足迹), Profile(我的).
- `AppNavGraph` shows `OnboardingScreen` before the main `NavHost` when `OnboardingService.needsToShow`. The `Scaffold` only shows the `BottomNavBar` for tab routes; `contentWindowInsets = WindowInsets.statusBars` (the bottom bar handles its own gesture inset).

Feature UI is grouped under `ui/<feature>/`, each with a screen composable and (for stateful screens) a Hilt `ViewModel`. Reusable Compose components live in `ui/component/`; theme colors/typography/shapes and theme selection live in `ui/theme/`.

The four tab screens share a custom `RecordHeader` component (shows the app name "拾忆" + search/more actions) instead of a per-page `TopAppBar`; sub-screens use standard `Scaffold` + `TopAppBar` with their own title and a back button.

UI interaction/click rules for this project live in `docs/前端交互与点击规范.md` (48dp touch targets, click budgets, no dead `onClick = {}`, feedback/loading/empty states, theme-consistent layout). Tab screens use `Modifier.recappBackground()` from `ui/component/RecappBackground.kt` for the shared subtle brand-tinted background; `RecordHeader`, `BottomNavBar`, `EmptyStateView`, `MonthSelector`, `MoodSlider` and `DateTimeCard` are the shared interaction primitives to reuse when adding pages.

### Services

`service/` contains Android-facing capabilities and app services:

- `LocationService` — **uses AMap's `AMapLocationClient` for single-shot location** (not Google Play Services). Switched because Realme/OPPO devices lack GMS and `FusedLocationProviderClient.getCurrentLocation` never calls back, leaving the map/record pages stuck on "正在获取位置…". `AMapLocation` carries poiName/address which is preferred over the `Geocoder` fallback in `reverseGeocode`.
- `AttachmentStore` — file storage for media under `Attachments/`.
- `DraftService` — multi-draft store in `record_draft` prefs: `drafts_v2` (Gson JSON list of `DraftRecord` with full state: text/attachments/tags/personIds/mood/moodScore/anchor) + `active_draft_id`; legacy single draft under `draft_state` is migrated once into the list. Empty-draft detection ignores auto-captured anchor unless `anchorEdited`. `DraftReferences.exclusiveAttachmentPaths` computes which attachment files a deleted draft owns (not referenced by remaining drafts or saved memories via `AttachmentDao.getAllPaths()`).
- `CloudSyncService` — cloud sync switch/consent/include-media prefs plus WebDAV URL/account and Android Keystore–encrypted app password (`DeviceSecretCipher`).
- `NotificationService` — creates separate channels `on_this_day`, `daily_reminder`, `weekly_digest` and posts notifications with explicit intents; has a `NotificationReceiver` for the view-memory deep link.
- `OnboardingService`, `EasterEggService` — boolean prefs in `recalling_memories_prefs`.
- `ShareCardRenderer` — Canvas-drawn share cards (1080×1440), 3 implemented templates (MINIMAL/POLAROID/KRAFT).
- `ShareSheetHelper` — writes the rendered card to cache + FileProvider share sheet; also `saveToGallery` via MediaStore (`Pictures/拾忆分享`).
- `MarkdownExporter`, `PdfExporter` (Android `PdfDocument`) — export memories to files under `filesDir/exports/`.
- `SpeechService`, `ContactsService`, `MediaCompressor`, `MemorySearch`, `OnThisDayMatcher`, `WidgetSnapshotPublisher`.

### Workers, widgets, and integrations

`worker/`:

- `DailyCheckWorker` (`@HiltWorker`) — loads memories via `.first()` (not an open-ended `collect`), runs `OnThisDayUseCase`, and posts a notification for the latest match.
- `WorkScheduler` — enqueues unique periodic work `daily_check_work` (1 day, 1h initial delay, `KEEP` policy).

`widget/` (Glance):

- `QuickRecordWidget` and `OnThisDayWidget` (`GlanceAppWidget`) with their `GlanceAppWidgetReceiver`s (declared in the manifest with `widget_quick_record` / `widget_on_this_day` provider metadata). `QuickRecordWidget` opens the record page and shows the latest memory (clickable to detail); `OnThisDayWidget` shows `那年今日 · M月D日`, years-ago/count line and the first matching memory/location. `WidgetSnapshotStore` (`widget_snapshot` prefs, Gson, top 5) keeps separate `on_this_day` and `latest_memories` snapshots; `WidgetSnapshotPublisher` writes both and refreshes widgets after data changes. Preview uses `widget_preview_on_this_day` with a transparent outer backdrop.
- `service/RecordTileService` and `service/RandomMemoryTileService` are Quick Settings tiles (`BIND_QUICK_SETTINGS_TILE`) opening `recallingmemories://record` and `recallingmemories://random`; Android 14+ uses `startActivityAndCollapse(PendingIntent)`. `res/xml/shortcuts.xml` adds long-press launcher shortcuts for record/search/random, routed by `AppNavGraph` (`RandomMemoryViewModel` picks a random memory or falls back to record when empty).


The manifest declares minimal runtime permissions (fine/coarse location, legacy write-external-storage only ≤ API 28, microphone, notifications, internet), sets `allowBackup="false"`, injects the AMap API key from `local.properties`/`AMAP_API_KEY` (not committed), and declares `FileProvider` plus deep-link intent filters for `recallingmemories://record`, `recallingmemories://on-this-day`, and `recallingmemories://memory`.

## Notable implementation details

- **AMap SDK**: `com.amap.api:3dmap:9.8.2` is the only AMap dependency. Its jar **already includes the full `com.amap.api.location.*` API** — do **not** add `com.amap.api:location` separately (it causes `Duplicate class` build errors). The `search` artifact was removed (unused). The AMap API key is bound to the release signing SHA1 only, so the map does not load in debug builds unless you register the debug SHA1 on the AMap console.
- **Location** uses `AMapLocationClient` (single-shot, `Hight_Accuracy`, `isNeedAddress`, 10s timeout), with `stopLocation`/`onDestroy` in the callback to avoid leaks. Privacy compliance (`MapsInitializer` + `AMapLocationClient.updatePrivacyShow/Agree`) is called in `App.onCreate`.
- **Splash**: `MainActivity.installSplashScreen()` must run before `super.onCreate`; the splash theme uses `ic_launcher_foreground` as `windowSplashScreenAnimatedIcon`. The foreground is a vector whose 忆 glyph must be scaled/centered inside the adaptive-icon safe zone (center 72dp) — see `ic_launcher_foreground.xml` for the transform math.
- **Theme selection** is managed by the singleton `ThemeManager`, persisted in `theme_prefs`, exposed as `StateFlow<AppTheme>` (9 themes; `NIGHT` and `NIGHT_GOLD` are dark). `RecappTheme` reads it and applies the matching `ColorScheme`.
- **Tags** are stored on `MemoryEntity` as a comma-separated string and mapped to/from domain lists in `MemoryMapper` (commas in a tag become full-width `，`).
- **Write path**: `SaveMemoryUseCase` is the transactional entry point; `RecordViewModel.save` uses it. Some other screens write directly through repositories — check the surrounding feature before choosing a pattern.
- **Cloud sync (F-16, manual snapshot)**: `WebDavClient` talks to user-configured WebDAV (OPTIONS/PUT/GET + Basic Auth); `CloudSyncManager` gates every network call behind enabled+consent, exports via `BackupService.exportBackup(password, includeAttachments = includeMedia)` then uploads the AES-256-GCM encrypted zip (`BackupCrypto`), downloads to cache and inspects/previews before restore; sync passphrase is never persisted. `CloudSyncPolicy` validates URLs/credentials/passphrase and maps HTTP errors. Tests: `CloudSyncPolicyTest`, `WebDavClientTest`. Incremental sync / two-way conflict merging remain future work.
- **Versioning**: bump `versionCode` and `versionName` patch for every testable change (currently 0.1.52 / code 53). About/Profile screens read `BuildConfig.VERSION_NAME` where possible. GitHub Actions workflow `.github/workflows/android-ci.yml` runs unit tests, lint and debug build on the `android` branch.
- **Testing & release engineering (F-15, partial)**: pure policies live in `domain/usecase/SearchDateRangePolicy.kt`, `RecordSavePolicy.kt`, `MemoryEditPolicy.kt` and `service/BackupValidationPolicy.kt`, with JUnit tests `SearchDateRangePolicyTest`, `RecordSavePolicyTest`, `MemoryEditPolicyTest`, `BackupValidationPolicyTest`. `SearchViewModel` uses `SearchDateRangePolicy`; `RecordViewModel` uses `RecordSavePolicy.canSave`/`deriveMoodTag`; `MemoryDetailViewModel` uses `MemoryEditPolicy` for pending photo cleanup; `BackupService.restoreBackup` uses `BackupValidationPolicy` for zip-slip/size/checksum/SQLite header checks. `.github/workflows/android-ci.yml` always uploads unit-test and lint reports. `.github/workflows/android-release.yml` triggers on `v*` tags, writes `app/signing.properties` from GitHub Secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, builds signed `assembleRelease`, writes `app-release.apk.sha256`, and attaches APK + checksum to a GitHub Release. Instrumented Compose UI smoke tests and Room migration tests remain TODO because no emulator is available in the VM.
- **Accessibility / large font / adaptive layout (F-14)**: `AppNavGraph` centers the `NavHost` inside a `widthIn(max = 720.dp)` box (bottom `BottomNavBar` also capped at 720dp) so tablets/landscape do not stretch content. `BottomNavBar` uses `heightIn(min = 56.dp)` and scalable single-line labels. `MonthSelector` / report `PeriodNavigator` allow 2-line centered titles; `AttachmentOptionCard` allows 2-line title/hint; `RecordScreen` save button uses `heightIn(min = 52.dp)` and a Long-duration save Snackbar. Touch targets raised to 48dp (calendar day cells, tag input buttons, search history delete, record format toolbar, attachment/cover actions). Semantics added for `MoodSlider` (`contentDescription` + `progressBarRangeInfo`), timeline/report mood chart summaries, `CalendarDayCell` (date/count/selected), record formatting buttons, and share cover options (`selected` state). `MapScreen` replaced hardcoded NightGold colors with `MaterialTheme.colorScheme` and captures `primary` for the trajectory polyline (redraws on theme change). TalkBack flow for writing → saving → viewing is covered by clear button labels and longer Snackbar duration.
- **Reminder enhancements (F-13)**: `domain/model/ReminderModels.kt` defines `NotificationPermissionStatus` (GRANTED / CAN_REQUEST / REQUIRES_SETTINGS); `domain/usecase/ReminderPolicy.kt` computes `millisUntilNext`, timezone-aware `hasRecordedOnDate`, `shouldSkipDailyReminder`, `shouldSendCatchUp` (3 full missing calendar days, at most once per day, first-use date when no memories) and `evaluatePermission`. `NotificationSettingsService` persists custom `dailyReminderHour`/`dailyReminderMinute` (default 21:00), `skipDailyReminderWhenRecorded` (default true), `catchUpReminderEnabled`, permission-requested flag, first-use date and last catch-up date. `WorkScheduler.scheduleDailyReminder`/`scheduleCatchUpReminder` calculate delay from the saved time and use `CANCEL_AND_REENQUEUE` so time changes reschedule immediately; `App` restores enabled jobs on startup. `DailyReminderWorker` checks the switch and skips when a memory exists today; `CatchUpReminderWorker` posts a separate `catch_up_reminder` channel notification (`NotificationService.showCatchUpNotification`, deep link to daily review template). `NotificationSettingsScreen` adds a top permission status card (request / open system settings / refresh on ON_RESUME), all-reminders-off permission warning, daily time row + Material3 `TimeInput` dialog, skip-recorded and catch-up switches; `NotificationSettingsViewModel` exposes the new states and reschedules on time change. Tests in `ReminderPolicyTest`.
- **System integrations (F-17)**: quick-record widget shows latest memory and enters detail; on-this-day widget shows Chinese date header, years-ago/count line and translucent runtime/preview backgrounds; snapshot store keeps separate on-this-day and latest lists. Quick Settings tiles (`RecordTileService`, `RandomMemoryTileService`), launcher shortcuts (`res/xml/shortcuts.xml`) and deep links `recallingmemories://search` / `recallingmemories://random` route through `AppNavGraph` (random picks via `RandomMemoryViewModel`, empty DB falls back to Record). `WidgetContentPolicy` holds latest/date/years-ago pure logic with tests in `WidgetContentPolicyTest`.
- **Update check (F-18)**: `domain/model/UpdateModels.kt` + `domain/usecase/UpdatePolicy.kt` parse GitHub Releases JSON (`tag_name`, `body`, `assets`, `html_url`) with a pure, unit-tested policy. It prefers a `Build: <versionCode>` marker in the release body (injected by `.github/workflows/android-release.yml`) and falls back to semantic tag comparison for older releases; draft/invalid JSON is ignored. `service/UpdateChecker.kt` performs the single manual/startup HTTPS GET to `api.github.com/repos/InkWord01/RecallingMemories/releases/latest` with 10s timeouts and friendly error states, only when invoked. `UpdateSettingsService` persists `checkOnStart` (default false) and last-notified version; `AboutViewModel`/`AboutScreen` show idle/checking/up-to-date/available/failed states, release notes, 「前往下载」 browser open (never silent install) and the startup-check switch. `App` runs the startup check in background only when enabled and posts an `app_update` notification via `NotificationService` (deep link `recallingmemories://about`, deduplicated per version). Privacy copy and About notice state this optional network request. Tests in `UpdatePolicyTest`.
- **Video attachments (F-19)**: `domain/usecase/VideoAttachmentPolicy.kt` enforces 60s / 100MB limits and formats duration/size. Record page adds 「录像」 (`ACTION_VIDEO_CAPTURE` with `EXTRA_DURATION_LIMIT=60`, cache file cleaned after import) and 「视频」 (`GetMultipleContents video/*`) entries; `RecordViewModel.addCapturedVideo` / `addVideosFromUris` stream through `AttachmentStore` with `maxBytes` override, read duration via `VideoSupport`, reject over-limit files and delete them. Detail screen shows clickable `VideoThumbnail` (first-frame JPEG cached under `files/video_thumbnails`, generated on IO with MediaMetadataRetriever at ≤640px) with play icon/duration and opens the internal file in the system player via `FileProvider`; edit mode adds a video picker and validates in `MemoryDetailViewModel`. Markdown/PDF exports include video counts/duration, JSON keeps `kind=video` + `durationSeconds`; export/backup UI warns about video size while backup already packages all `Attachments` files. Tests in `VideoAttachmentPolicyTest` and `JsonExporterTest`.
- **Performance / thumbnails (F-20, partial)**: `service/ThumbnailGenerator.kt` generates 512px-longest-side JPEG thumbnails on import (EXIF orientation via framework ExifInterface, inSampleSize decode, RGB_565, atomic write under `files/thumbnails/`), stored in `Attachment.thumbnailPath` and removed with `AttachmentStore.deleteFile`. `ui/component/PhotoThumbnail.kt` prefers the thumbnail and lazily backfills legacy photos on IO; used in `ThumbnailGrid`, Timeline list/detail sheet and Search result rows. `App` implements `coil.ImageLoaderFactory` with 15% RAM memory cache + 64MB disk cache. `TimelineGroupingUseCase` reuses one Calendar with precomputed boundaries. `PerformanceBaselineTest` covers 10k-memory grouping and combined-filter search budgets. Macrobenchmark startup baseline remains pending (needs emulator/device).
- **Weather (v0.1.52)**: `WeatherOptions` stores ASCII codes (`sunny/cloudy/overcast/rain/snow/wind/fog/thunder`) in `Memory.weatherIcon`; `WeatherSelector` shared by record page and edit mode, draft state persists `anchorWeather` (included in `isEmpty`), location refresh preserves selected weather, detail read mode shows weather via `WeatherOptions.displayText` and unknown legacy values are ignored.
- **Auto backup to folder (v0.1.51)**: `AutoBackupService` stores SAF tree URI/permissions, Android Keystore–encrypted backup passphrase, last backup time/result in `auto_backup_prefs`; `backupNow()` exports via `BackupService.exportBackup(password, includeAttachments = true)`, creates `RecallingMemories_auto_yyyyMMdd_HHmmss.zip` with `DocumentsContract`, prunes older auto files via `AutoBackupPolicy` (keeps newest 7, ignores other files), deletes cache export in all paths. `AutoBackupWorker` (HiltWorker) runs via `WorkScheduler.scheduleAutoBackup` (1 day period, 1h initial delay; rescheduled when toggled on, restored on App start) and only executes when enabled + configured. `CloudSyncSettingsScreen` adds folder picker, passphrase dialog, enable toggle, 「立即备份」 and last-result status; tests in `AutoBackupPolicyTest`.
- **Cloud sync (F-16)**: manual WebDAV snapshot sync uses `BackupService` format with AES-256-GCM end-to-end encryption; WebDAV app password encrypted via Android Keystore (`DeviceSecretCipher`), sync passphrase never stored; `CloudSyncSettingsScreen` offers config/test/upload/download-preview-restore dialogs while disabled sync blocks all network requests in `CloudSyncManager`; `WebDavClientTest` exercises OPTIONS/PUT/GET/auth/errors against a local socket server.
- **Edit-mode audio recording (v0.1.50)**: `MemoryDetailViewModel` injects `AudioRecorder`, exposes `isAudioRecording`/`audioElapsedMs`, enforces the 5-minute max in UI, adds recorded `AttachmentEntity(kindRaw="audio")` to `pendingAttachments` and releases the recorder in `onCleared`; `MemoryDetailScreen` adds a record button + `PermissionHandler(RECORD_AUDIO)` and reuses the extracted shared `AudioRecordingDialog` (also used by `RecordScreen`).
- **Export enhancements (F-12)**: `domain/model/ExportModels.kt` defines `ExportContentOptions` (photos/audio/location/people); `domain/usecase/ExportPolicy.kt` sorts memories chronologically, strips disabled fields/attachments for every format, partitions visual/audio attachments, and normalizes attachment paths to relative form (`Attachments/xxx.jpg`) without device absolute paths. `JsonExporter` writes deterministic structured JSON (`formatVersion`, options, stats, dateRange, people, tags, memories with location/people/attachments relative paths) via manual escaping with no reflection. `MarkdownExporter` also respects options and reports photo/audio counts. `PdfExporter.export` is now a suspend cancellable two-phase planner/renderer: page 1 cover (date range, stats, first available photo or quote), TOC pages with real month start page numbers, monthly content pages with header/footer page numbers, wrapped multi-page text, single-photo proportional layout, 2-column photo grid, decode-per-photo with immediate recycle, `.part` temp file cleaned on cancel/failure, progress callback. `ExportViewModel` exposes `ExportProgress`/`contentOptions`, runs all exports in cancellable jobs with cleanup, supports `openFile`/`shareFile`/`deleteExportFile` (delete restricted to `files/exports`); `ExportScreen` adds content option chips, PDF/Markdown/JSON buttons, progress bar + cancel, and result card with 打开/分享/删除/复制路径. UI image previews resolve attachment paths via `AttachmentStore.resolveFile`.
- **Share card customization (F-11)**: `domain/model/ShareCardModels.kt` defines `ShareCardAspect` (3:4 1080×1440 / 9:16 1080×1920 / 1:1 1080×1080), `ShareDateStyle` (YEAR_MONTH_DAY / MONTH_DAY / YEAR_ONLY) and `ShareCardOptions` (hideLocation/hidePeople/hideSpecificTime/showWatermark/usePhotoCover/coverPhotoId). `domain/usecase/ShareCardPolicy.kt` centralizes visible location/people, date formatting, cover photo selection & people summary; tests in `ShareCardPolicyTest`. `ShareCardRenderer.render(memory, template, options)` uses dynamic canvas sizes, draws theme gradient backgrounds when no cover, center-crops the selected cover photo into rounded photo areas, renders people as initial avatars + names (hidden by policy), applies date style/hide time and only draws branding when `showWatermark` is true. `ShareComposerViewModel` exposes `ShareComposerUiState` (memory + rendered bytes) and caches memory; `prepare(force=true)` refreshes after returning from editing. `ShareComposerScreen` provides preview, template/aspect chips, cover photo picker (gradient option + photo thumbnails), privacy/watermark switches, date style chips, edit entry, share/save actions. Navigation `Screen.MemoryEdit` (`memory/{memoryId}/edit`) opens `MemoryDetailScreen(startInEditMode = true)` which auto-enters edit mode after memory loads.
- **Search enhancements (F-10)**: `domain/model/SearchModels.kt` holds `SearchDatePreset`, `SearchSortOrder` (RELEVANCE/NEWEST/OLDEST/MOST_ATTACHMENTS), multi-select `SearchFilters` (moodTags + personIds sets with `activeCount`) and `SavedSearch`. `SearchMemoriesUseCase` applies OR within mood/person dimensions and AND across dimensions, and sorts by the requested order (`RELEVANCE` remains the default for existing callers). `domain/usecase/SearchHistoryPolicy.kt` normalizes/dedupes/caps recent keywords at 10; `service/SearchPreferencesService.kt` persists `recent_keywords` + `saved_searches` in `search_prefs` (`clearHistory` removes the key) and exposes StateFlows. `SearchViewModel` owns keyword/filters/sort, records history on submit/result click, applies recent/saved searches, saves current search, and changes sort with `debounceMs = 0` (no input debounce). `SearchScreen` shows multi-select filter chips with selected count/clear, sort chips, recent history chips (single delete + confirm clear), 我的搜索 list, save dialog, and result rows with photo thumbnail + 照片/语音 count badges.
- **Tag management (F-09)**: `domain/usecase/TagOperations.kt` is the pure tag logic (normalize, rename/merge with dedupe & order preservation, remove, usage counting, quick-tag ordering); `service/TagSettingsService.kt` persists pinned tags in `tag_prefs` and exposes `pinnedTags: StateFlow<List<String>>`. `MemoryDao.getAllOnce()` + partial `updateTags(id, tags)` back `MemoryRepository.renameOrMergeTag` / `deleteTag`, each inside one `database.withTransaction` and refreshing the widget after success. `ui/tags/TagManagementViewModel.kt` combines memories with pinned tags into `TagListItem` (pinned first, then usage desc); `ui/tags/TagManagementScreen.kt` provides rename dialog (auto-merge when target exists), merge target picker + confirm, delete confirm, one-tap pin star, and toast feedback. Entry points: Profile → 偏好 → 标签管理 and Timeline more menu → 标签管理. Record page (`RecordViewModel.pinnedTags` + `TagOperations.quickTags`) shows pinned tags first with a star/primary tint in the quick tag area, and `AddTagBottomSheet` prioritizes pinned tags in suggestions.
- **Location picker (F-08)**: `ui/location/LocationPickerComponents.kt` provides `LocationSourceSheet` (当前/地图选点/手输地点/清除), `ManualLocationDialog`, `LocationPrivacyDialog` and shared `hasAnyLocationPermission` / `rememberLocationPermissionLauncher` / `formatCoordinates`. `ui/location/MapPickerDialog.kt` is a full-screen Dialog hosting `TextureMapView` (same lifecycle forwarding as MapScreen) that only initializes after `PrivacyConsentManager.accept`; tapping the map drops a marker and calls `LocationService.reverseGeocode` (5s timeout, falls back to coordinate text), with a 回到我的位置 action, coordinate caption and 使用此地点 confirm. Record page delegates to `RecordViewModel.applyPickedLocation` / `setManualLocation`, both invalidating pending location requests and preserving user-edited time while persisting draft. MemoryDetail editing tracks `editLatitude/editLongitude`, offers 在地图上选点, clears old coordinates on manual text edits, and preserves picked coordinates on save. `domain/usecase/LocationClusterer.kt` groups located memories by normalized location name (or 4-decimal coordinate bucket when unnamed, averaging coords) and extracts `unlocated` memories; MapViewModel exposes `unlocatedMemories` + `backfillingMemoryId` and `MemoryRepository.updateLocation` (DAO partial UPDATE) backfills to the current location without touching people/attachments; MapScreen shows a 无地点记忆 banner/sheet with 「补到当前位置」 and permission prompt.
- **Memory report (F-07)**: pure Kotlin `domain/model/MemoryReport.kt` + `domain/usecase/MemoryReportCalculator.kt` build a read-only monthly/yearly snapshot (memoryCount/activeDays/photoCount/audioCount/active time bucket with share, top 5 tags & people, mood series by day or month, up to 9 photos prioritizing one cover per memory, local-rule summary). `ui/report/ReportViewModel.kt` reads route args `year`/`month` from `SavedStateHandle`, maps DB rows and computes reports on `Dispatchers.Default`, guards stale results and exposes latest available month/year for empty-state jumps. `ui/report/ReportScreen.kt` hosts 月度/年度 toggle, period navigator, summary/metrics/rank/mood/photo-wall cards and bottom save/share actions (`ShareSheetHelper`, legacy storage permission on API ≤ 28). `service/ReportCardRenderer.kt` draws a dynamic-height 1080px JPEG long image in two passes (measure without decoding photos, then draw) using `ReportPalette` mapped from `MaterialTheme.colorScheme`; tap photos opens the related memory. Entry points: `MonthCalendarCard`「报告」button and Timeline more menu.
- **Timeline date jump (v0.1.49)**: `MonthSelector` title is clickable and opens a Material3 `DatePickerDialog` in `TimelineScreen`; `TimelineDateJumpPolicy` converts UTC date-picker millis to year/month, blocks future dates and clamps unsafe selections to today; tests in `TimelineDateJumpPolicyTest`.
- **Timeline insights (F-06)**: pure Kotlin `domain/usecase/TimelineInsightsCalculator.kt` computes day counts for the selected month, month mood series (per-day average score, slot=day-1, latest memory id), week mood series (days grouped into weeks), current/longest streak, and year day heatmap (`calculate(memories, year, month, today)`). `TimelineViewModel` tracks `selectedDay` + `insights`, filters month memories on `Dispatchers.Default` and resets `selectedDay` when a month becomes empty. `ui/timeline/TimelineInsightsCards.kt` renders `MonthCalendarCard` (clickable days filter timeline, dots scale with count), `MoodTrendCard` (Canvas line/bars with 按月/按周 toggle + tap-to-open memory) and `ActivityHeatmapCard` (streaks + horizontally scrollable year heatmap); all colors come from `MaterialTheme.colorScheme`. `TimelineScreen` scrolls to the day-filter banner when a day is selected and shows a dedicated month-empty state before the activity card.
- **Daily prompt / templates (F-05)**: pure Kotlin `domain/model/DailyPrompt.kt` (`DailyPromptProvider`) exposes 30 date-rotated prompts (`promptForDate(LocalDate)`, `floorMod(epochDay, size)`), 4 `RecordTemplate`s (`gratitude` / `daily_review` / `travel` / `together`) and `cursorOffset`. `ui/record/TodayPromptCard.kt` renders the collapsible daily card above the record input (expanded by default; collapsing persists today's epoch day in `daily_prompt_prefs`/`collapsed_day` and re-expands next day). `RecordScreen` inserts the question or template at cursor/end with 500-char truncation feedback and template duplicate guard. `DailyReminderWorker` posts the day's question with `templateId=daily_review`; `NotificationService` builds `recallingmemories://record?template=daily_review`; `MainActivity` emits `NavIntentEvent(eventId, intent)` (monotonic nonce) so identical deep links retrigger; `AppNavGraph` passes `templateSignal` to `RecordScreen`, which defers application until any 「继续上次草稿？」 dialog is resolved.
- **Draft box (F-04)**: `RecordViewModel` keeps `currentDraftId` / `savedDrafts` / `pendingResumeDraft`; on init a non-empty active draft triggers the 「继续上次草稿？」 dialog instead of auto-loading (`resumePendingDraft` / `startNewDraftAfterPrompt`). Debounced writes go through `writeDraftState`; `openDraft`, `saveCurrentAsNewDraft`, `deleteDraft`, `saveDraft`, `flushDraftNow` manage the box. Location requests carry `draftGeneration` + `locationRequestToken` so stale results are dropped after switching drafts. UI: `DraftBoxSheet.kt` (opened from RecordScreen top-right more menu) with `draftPreviewText`/`formatDraftTime` helpers; attachments are cleaned with reference counting on delete/clear/remove.
- **People center (F-03)**: `PeopleManagementScreen` lists people with 最近同行/记忆最多/按姓名 sort and opens `PersonDetailScreen` (relationship/birthday/note header, associated memories timeline, 「记录与 TA 的此刻」). Shared `PersonInputDialog` (`ui/people/PersonComponents.kt`) edits name/avatar/relationship/birthday/note using the same avatar cleanup rules as before. Record page `PeoplePickerDialog` can create-and-select a person by name (`RecordViewModel.createPersonAndSelect`; reuses exact same-name person); `RecordScreen` consumes `recordPersonIdSignal` to preselect a person when navigating from person detail (`RecordViewModel.addPersonById`).
- **App lock**: `AppLockService` (`app_lock_prefs`) stores only a PBKDF2-HmacSHA256 salted hash of a 4-6 digit app password (helper `AppLockPassword`, covered by `AppLockPasswordTest`), plus bio/auto-lock/hide-recent prefs and persisted failed-attempt/lockout state (5 failures → 30s cooldown). `MainActivity` is a `FragmentActivity` (for `androidx.biometric.BiometricPrompt`) and gates `AppNavGraph` behind `AppLockScreen`; `onStop` records background time and `onStart` re-locks according to auto-lock delay (0/60s/300s). Biometric unlock falls back to the app password; hide-recent adds `FLAG_SECURE`. Settings live in `AppLockSettingsScreen`/`AppLockSettingsViewModel` under Profile → 隐私与安全.
- **Backup/restore**: exports take a consistent snapshot (`PRAGMA wal_checkpoint(TRUNCATE)` + checked write transaction), validate zip bounds/path traversal/SQLite integrity/SHA-256, and restore on next launch before Room opens with rollback on failure. Optional password encryption uses `BackupCrypto` (AES-256-GCM + PBKDF2-HmacSHA256, 120k iterations, header as AAD, magic `RMENC001`); `inspectBackup` decrypts/authenticates first for the pre-restore preview, while legacy plain zip backups remain readable. `BackupCryptoTest` covers round-trip, wrong password and tampering.
- **Search / OnThisDay**: consolidated on `SearchMemoriesUseCase` and `OnThisDayUseCase`; legacy service wrappers delegate to them.
