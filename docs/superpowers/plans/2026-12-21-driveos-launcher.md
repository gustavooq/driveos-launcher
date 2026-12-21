# DriveOS Launcher Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build **DriveOS Launcher** (`com.driveos.launcher`), a unified landscape-only Android automotive launcher that integrates `car-launcher-minimal`, `obd-clean`, and `320-music` into one single-Activity Compose app with instant cached-track wake playback, smart OBD-II wake reconnection, and a 3-page home pager (`OBD-II ← Início → Favoritos`).

**Architecture:** Strictly acyclic 5-module Gradle project (`:core-ui`, `:core-telemetry`, `:feature-music`, `:feature-obd`, `:app`) compiled into one R8-shrunk APK with a single `MainActivity`. `:core-ui` owns the unified OEM Clean theme and reusable components; `:core-telemetry` owns cross-module contracts (`TelemetrySource`, `UnifiedVehicleProfile`, `ObdHomeTelemetry`, `NativeMusicController`, `AppDeepLinkFactory`, `HomeThemeData`); `:feature-music` and `:feature-obd` depend only on `:core-ui` and `:core-telemetry`; `:app` composes all four modules and enforces launcher/media/favorites invariants.

**Tech Stack:** Kotlin `2.0.21`, AGP `8.7.3`, Gradle `8.9`, Java `17`, `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, Jetpack Compose BOM `2024.10.01`, Material 3, Media3 `1.5.1` (`exoplayer`, `session`, `common`), Preferences DataStore `1.1.1`, Coil `2.7.0`, Palette KTX `1.0.0`, Coroutines `1.8.1`, JUnit 4 + `kotlinx-coroutines-test`.

**Spec:** [2026-12-21-driveos-launcher-design.md](file:///c:/Users/gusta/Documents/Antigravity/driveos-launcher/docs/superpowers/specs/2026-12-21-driveos-launcher-design.md)

---

## Global Constraints

- **New independent repo:** Create everything inside `c:\Users\gusta\Documents\Antigravity\driveos-launcher`; NEVER modify `car-launcher-minimal`, `obd-clean`, or `320-music` (read-only reference sources).
- **Identity & SDK:** App label `"DriveOS Launcher"`, `applicationId = "com.driveos.launcher"`, `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, Java/Kotlin JVM target `17`, `android.nonTransitiveRClass=true`.
- **Orientation & Launcher:** `MainActivity` locked to `sensorLandscape`, `singleTask`, `clearTaskOnLaunch="true"`, `stateNotNeeded="true"`, two separate intent-filters (`MAIN/LAUNCHER` and `MAIN/HOME/DEFAULT`), `<queries>` without `QUERY_ALL_PACKAGES`.
- **Strict 5-module DAG:** `:core-ui` and `:core-telemetry` have zero internal module deps; `:feature-music` and `:feature-obd` depend ONLY on `:core-ui` and `:core-telemetry`; `:app` depends on all four.
- **4 isolated DataStores:** `driveos_launcher_prefs` (`:app`), `driveos_vehicle_prefs` (`:core-telemetry`), `driveos_music_prefs` (`:feature-music`), `driveos_obd_prefs` (`:feature-obd`).
- **Release build:** `:app` release uses `isMinifyEnabled = true` and `isShrinkResources = true` with `consumer-rules.pro` in `:feature-music` and `:feature-obd`.
- **Mandatory Favorites invariant:** Native player token `NATIVE_MUSIC_TOKEN = "internal://driveos/music"` is labeled `"Música"`, hidden from the App Drawer, defaults to slot `0`, movable across slots `0..6`, and never removable.
- **Windows shell:** Use `.\gradlew.bat` in PowerShell from `c:\Users\gusta\Documents\Antigravity\driveos-launcher`.

## Review Focus

1. **Slow USB mount during active cached playback:** `AudioLibraryRepository` returns empty at boot and populates 6 s later after USB mounts; `QueueHydrationPlanner` + `PlaybackController` must stitch surrounding tracks without duplicating the playing track, without cutting audio, and without crashing if the cached track was deleted from USB. *(Pinned in Task 3: `LastTrackCacheAndQueueHydrationTest`)*
2. **Oversized (> 30 MB) or unreadable audio file during cache write:** `LastTrackCacheManager` must skip files `> 30 MB` and use atomic temp-file → rename so a failed/aborted copy never corrupts an existing valid cached file. *(Pinned in Task 3: `LastTrackCacheAndQueueHydrationTest`)*
3. **Own `MusicPlaybackService` MediaSession echoing into external `MediaSessionController`:** `MediaSessionManager.getActiveSessions()` includes `com.driveos.launcher`; `UnifiedMediaRepository` / `MediaSessionController` must ignore own-package sessions so native playback never echoes, loses direct control, or hijacks tap routing. *(Pinned in Task 7: `UnifiedMediaRepositoryTest`)*
4. **Corrupted or legacy Favorites map:** Missing `NATIVE_MUSIC_TOKEN`, duplicate entries, or placement in slot `7` must self-heal into exactly one entry in `0..6`, and removal/replacement calls against that slot must be rejected. *(Pinned in Task 8: `FavoritesInvariantTest`)*
5. **Repeated wakes / Home presses away from car or after manual `Parar` under Android 14/15 FGS limits:** `ObdWakeReconnectPolicy` must enforce the 60 s cooldown, block auto-reconnect after `USER_STOPPED` until manual Connect or cold boot, and block `ObdForegroundService` start when `isAppInForeground == false`. *(Pinned in Task 5: `ObdWakeReconnectPolicyTest`)*

---

## File Structure Overview

- **Root:** `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties`, `.gitignore`, `gradlew`, `gradlew.bat`, `gradle/wrapper/*`
- **`:core-telemetry` (`com.driveos.core.telemetry`):** `TelemetryContracts.kt`, `ObdTelemetryContracts.kt`, `VehicleProfile.kt`, `VehicleProfileRepository.kt`, `NativeMusicContracts.kt`, `DeepLinkContracts.kt`, `HomeThemeData.kt`
- **`:core-ui` (`com.driveos.core.ui`):** `DriveOsThemeConfig.kt`, `DriveOsTheme.kt`, `OemComponents.kt`, `OemTelemetryComponents.kt`, `GlobalAlertBannerStrip.kt`, shared `res/font/*.ttf`
- **`:feature-music` (`com.driveos.feature.music`):** `model/MusicModels.kt`, `data/{AudioLibraryRepository,LibraryLogic,ArtworkLoader,LastTrackCacheManager,MusicPreferencesRepository}.kt`, `playback/{MediaItemMapper,TrackBitmapLoader,MusicPlaybackService,PlaybackController,QueueHydrationPlanner}.kt`, `coordinator/MusicFeatureCoordinator.kt`, `ui/{MusicFeatureViewModel,MusicFeatureScreen,MusicSettingsSection}.kt`, `ui/components/ArtworkImage.kt`, `ui/screens/{LibraryScreen,PlayerScreen,PermissionScreen}.kt`, `ui/util/TimeFormatter.kt`
- **`:feature-obd` (`com.driveos.feature.obd`):** `obd/model/{ObdModels,ObdPid}.kt`, `obd/protocol/{ConnectionPolicy,Elm327Parser,Elm327Session,ObdTransport,PriorityPollingScheduler}.kt`, `obd/transport/{BluetoothSppTransport,SimulatedObdTransport}.kt`, `domain/model/{DtcModels,SmartAlert,TripState,DashboardLayoutPreset}.kt`, `domain/{alerts/SmartAlertEngine,dtc/OfflineDtcRepository,dtc/SaeJ2012Decoder,trip/TripComputerEngine}.kt`, `data/preferences/{ObdSettings,ObdSettingsRepository}.kt`, `service/{ObdWakeReconnectPolicy,PermissionHelper,AlertOverlayController,ObdForegroundService,ObdRuntimeCoordinator}.kt`, `ui/{ObdViewModel,ObdPageScreen,ObdSettingsSection}.kt`, `ui/{dashboard/ObdDashboardContent,trip/ObdTripContent,diagnostics/ObdDiagnosticsContent}.kt`, `assets/dtc_ptbr.json`
- **`:app` (`com.driveos.launcher`):** `DriveOsApplication.kt`, `MainActivity.kt`, `data/model/{AppInfo,LauncherSettings,MediaState,NavigationState,NotificationDiagnosticEntry}.kt`, `data/apps/{DrawerAppOrdering,InstalledAppsRepository,FavoritesSlotManager}.kt`, `data/preferences/SettingsRepository.kt`, `data/storage/{InternalFileStorage,VehicleImageProcessor}.kt`, `service/{CarNotificationListener,location/SpeedStateMachine,location/SpeedometerTracker,location/CompositeTelemetrySource,media/HeadUnitRadioReceiver,media/MediaSessionController,media/UnifiedMediaRepository,navigation/GoogleMapsParser,navigation/WazeParser,navigation/NavigationNotificationParser,system/DrivingModeController,system/SystemStatusMonitor}.kt`, `viewmodel/LauncherViewModel.kt`, `ui/{components/NavigationCard,components/MediaCard,components/StatusCard,components/OemAppIcon,home/DashboardPage,home/FavoritesPage,home/HomePagerScreen,drawer/AppDrawerScreen,welcome/WelcomeSplashOverlay,onboarding/OnboardingScreen,settings/SettingsScreen}.kt`

---

### Task 1: 5-Module Gradle Scaffold, `:core-telemetry` Contracts, and `:core-ui` OEM Clean Theme

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore` (plus copy `gradlew`, `gradlew.bat`, `gradle/wrapper/*`, `local.properties` from `car-launcher-minimal`)
- Create: `core-telemetry/build.gradle.kts`, `core-telemetry/src/main/AndroidManifest.xml`
- Create: `core-telemetry/src/main/java/com/driveos/core/telemetry/{TelemetryContracts,ObdTelemetryContracts,VehicleProfile,VehicleProfileRepository,NativeMusicContracts,DeepLinkContracts,HomeThemeData}.kt`
- Create: `core-ui/build.gradle.kts`, `core-ui/src/main/AndroidManifest.xml`, `core-ui/src/main/res/font/*.ttf` (copied from `car-launcher-minimal`)
- Create: `core-ui/src/main/java/com/driveos/core/ui/theme/{DriveOsThemeConfig,DriveOsTheme}.kt`
- Create: `core-ui/src/main/java/com/driveos/core/ui/components/{OemComponents,OemTelemetryComponents,GlobalAlertBannerStrip}.kt`
- Test: `core-telemetry/src/test/java/com/driveos/core/telemetry/VehicleProfileContractTest.kt`

**Interfaces:**
- Consumes: none (root modules).
- Produces (`:core-telemetry`):
  - `enum class SpeedSource { OBD, GPS, NONE }`
  - `enum class SpeedSourcePreference(val id: String, val label: String) { AUTO_OBD_FIRST("auto_obd_first", "Automático (OBD → GPS)"), GPS_ONLY("gps_only", "Somente GPS") }`
  - `data class TelemetrySnapshot(val speedKmh: Int = 0, val source: SpeedSource = SpeedSource.NONE, val hasSignal: Boolean = false, val showVehicleImage: Boolean = true, val isSignalLostWhileMoving: Boolean = false)`
  - `interface TelemetrySource { val telemetry: StateFlow<TelemetrySnapshot>; fun start(); fun stop() }`
  - `data class ObdSpeedReading(val speedKmh: Int, val timestampMs: Long)`
  - `data class GlobalObdAlert(val id: String, val title: String, val message: String, val metricBadge: String, val isCritical: Boolean, val opensDiagnostics: Boolean)`
  - `data class ObdHomeTelemetry(val isConnected: Boolean = false, val isStreaming: Boolean = false, val isSimulator: Boolean = false, val speedKmh: Int? = null, val rpm: Int? = null, val coolantTempC: Int? = null, val batteryVoltage: Double? = null, val instantFuelKmL: Double? = null, val averageFuelKmL: Double? = null, val activeAlerts: List<GlobalObdAlert> = emptyList())`
  - `enum class FuelType(val label: String, val shortLabel: String, val stoichiometricAfr: Double, val densityGramsPerLiter: Double)` (`GASOLINE_E27`, `ETHANOL_E100`, `DIESEL`)
  - `data class UnifiedVehicleProfile(val name: String = "Meu Carro", val vehicleImagePath: String? = null, val brandLogoPath: String? = null, val hideDefaultVehicleImage: Boolean = false, val welcomeEnabled: Boolean = true, val displacementLiters: Double = 1.6, val fuelType: FuelType = FuelType.GASOLINE_E27, val fuelCalibrationPercent: Int = 100, val volumetricEfficiency: Double = 0.82, val coolantWarningC: Int = 105, val coolantCriticalC: Int = 112, val coldEngineRpmLimit: Int = 3500, val redlineRpm: Int = 6500)`
  - `class VehicleProfileRepository(context: Context)` backed by `driveos_vehicle_prefs`: `val profileFlow: Flow<UnifiedVehicleProfile>`, `suspend fun getProfile(): UnifiedVehicleProfile`, `suspend fun updateVisual(...)`, `suspend fun updateMechanical(...)`, `suspend fun setFuelType(fuelType: FuelType)`
  - `data class NativeMusicSnapshot(val isPrepared: Boolean = false, val isFromCache: Boolean = false, val isQueueHydrating: Boolean = false, val isPlaying: Boolean = false, val hasTracks: Boolean = false, val hasAudioPermission: Boolean = false, val trackId: Long? = null, val title: String = "", val artist: String = "", val album: String = "", val artworkUri: String? = null, val cachedArtworkPath: String? = null, val contentUri: String? = null, val accentColor: Int? = null, val secondaryAccentColor: Int? = null)`
  - `interface NativeMusicController { val state: StateFlow<NativeMusicSnapshot>; fun togglePlayPause(); fun skipNext(); fun skipPrevious(); suspend fun resumeLastOrStart(): Boolean; fun onDeviceBootOrWake(externalMediaCurrentlyPlaying: Boolean) }`
  - `enum class DriveOsDeepLink { HOME, OBD_DASHBOARD, OBD_DIAGNOSTICS, MUSIC_PLAYER, MUSIC_LIBRARY }`
  - `interface AppDeepLinkFactory { fun createIntent(target: DriveOsDeepLink): Intent }`
  - `interface AppDeepLinkHost { val deepLinkFactory: AppDeepLinkFactory }`
  - `data class HomeThemeData(val obdTelemetry: ObdHomeTelemetry = ObdHomeTelemetry(), val vehicleProfile: UnifiedVehicleProfile = UnifiedVehicleProfile())`
- Produces (`:core-ui`):
  - `enum class ThemeColorMode(val id: String, val label: String) { DARK, LIGHT, AUTO }`
  - `enum class FontPreset(val id: String, val label: String) { OEM_CLEAN, GEOMETRIC, CONDENSED, TECH, CUSTOM }`
  - `enum class ReadingScale(val id: String, val label: String, val factor: Float) { NORMAL, LARGE, HUGE }`
  - `data class DriveOsPalette(...)` & `object DriveOsPalettes { Dark, Light, DEFAULT_ACCENT, accentSwatches }`
  - `data class DriveOsThemeTokens(val palette: DriveOsPalette, val accent: Color, val accentSoft: Color, val uiFont: FontFamily, val numericFont: FontFamily, val displayFont: FontFamily, val scaleFactor: Float, val isDark: Boolean)`
  - `val LocalDriveOsTheme: ProvidableCompositionLocal<DriveOsThemeTokens>`
  - `@Composable fun DriveOsTheme(colorMode: ThemeColorMode, accentColor: Color, fontPreset: FontPreset, customFontPath: String?, readingScale: ReadingScale, content: @Composable () -> Unit)`
  - Shared composables: `OemCard`, `OemStatusBadge`, `OemSegmentedControl`, `OemSettingRow`, `OemBottomSheetPanel`, `OemToastBanner`, `OemArcGauge`, `OemProgressBar`, `OemNumericValue`, `GlobalAlertBannerStrip(alert: GlobalObdAlert, onSilence: (String) -> Unit, onClickAlert: (GlobalObdAlert) -> Unit)`.

- [ ] **Step 1: Initialize git repo and 5-module Gradle root files**
  Initialize git in `c:\Users\gusta\Documents\Antigravity\driveos-launcher`. Copy `gradlew`, `gradlew.bat`, `gradle/wrapper/*`, and `local.properties` from `car-launcher-minimal`. Create `settings.gradle.kts` with `rootProject.name = "DriveOSLauncher"` and `include(":core-ui", ":core-telemetry", ":feature-music", ":feature-obd", ":app")`, root `build.gradle.kts` declaring `com.android.application` (`8.7.3`), `com.android.library` (`8.7.3`), `org.jetbrains.kotlin.android` (`2.0.21`), and `org.jetbrains.kotlin.plugin.compose` (`2.0.21`) with `apply false`, `gradle.properties`, `.gitignore`, and minimal placeholder `build.gradle.kts` + `AndroidManifest.xml` for `:feature-music`, `:feature-obd`, and `:app` so Gradle syncs cleanly.

- [ ] **Step 2: Write failing tests for `:core-telemetry` contracts**
  Create `core-telemetry/src/test/java/com/driveos/core/telemetry/VehicleProfileContractTest.kt` asserting:
  - `UnifiedVehicleProfile()` defaults (`name == "Meu Carro"`, `displacementLiters == 1.6`, `fuelType == FuelType.GASOLINE_E27`, `fuelCalibrationPercent == 100`, `coolantWarningC == 105`, `coolantCriticalC == 112`, `welcomeEnabled == true`).
  - `SpeedSourcePreference.fromId(null)` returns `AUTO_OBD_FIRST` and `fromId("gps_only")` returns `GPS_ONLY`.
  - `FuelType` exact AFR/density constants (`GASOLINE_E27`: `13.2` / `748.0`, `ETHANOL_E100`: `9.0` / `789.0`, `DIESEL`: `14.5` / `835.0`).
  - `UnifiedVehicleProfile.sanitized()` clamps `displacementLiters` to `0.6..8.0`, `fuelCalibrationPercent` to `50..150`, `coolantWarningC` to `85..120`, and `coolantCriticalC` to `>= coolantWarningC + 4`.

- [ ] **Step 3: Run `:core-telemetry:testDebugUnitTest` to verify failure**
  Run: `.\gradlew.bat :core-telemetry:testDebugUnitTest`
  Expected: FAIL with unresolved references (`UnifiedVehicleProfile`, `SpeedSourcePreference`, `FuelType`).

- [ ] **Step 4: Implement `:core-telemetry` contracts and `VehicleProfileRepository`**
  Configure `core-telemetry/build.gradle.kts` (`com.android.library`, `namespace = "com.driveos.core.telemetry"`, `datastore-preferences:1.1.1`, `kotlinx-coroutines-android:1.8.1`, `junit:4.13.2`, `kotlinx-coroutines-test:1.8.1`). Implement all contract files listed under Produces (`:core-telemetry`) including `VehicleProfileRepository` backed by `preferencesDataStore(name = "driveos_vehicle_prefs")`.

- [ ] **Step 5: Implement `:core-ui` theme, fonts, and shared OEM components**
  Configure `core-ui/build.gradle.kts` (`com.android.library`, `namespace = "com.driveos.core.ui"`, Compose BOM `2024.10.01`, Material 3, `material-icons-extended`, `buildFeatures { compose = true }`). Copy all 9 `.ttf` font files from `car-launcher-minimal/app/src/main/res/font/` into `core-ui/src/main/res/font/`. Implement `DriveOsThemeConfig.kt`, `DriveOsTheme.kt`, `OemComponents.kt`, `OemTelemetryComponents.kt` (supporting `animate: Boolean = true` on `OemArcGauge` / `OemProgressBar` so off-screen OBD gauges skip spring animations), and `GlobalAlertBannerStrip.kt`.

- [ ] **Step 6: Verify `:core-telemetry` tests and `:core-ui` compilation**
  Run: `.\gradlew.bat :core-telemetry:testDebugUnitTest :core-ui:compileDebugKotlin`
  Expected: BUILD SUCCESSFUL, all unit tests in `VehicleProfileContractTest` PASS.

- [ ] **Step 7: Commit**
  ```powershell
  git add docs/ .gitignore settings.gradle.kts build.gradle.kts gradle.properties gradlew gradlew.bat gradle/ core-telemetry/ core-ui/ feature-music/ feature-obd/ app/
  git commit -m "chore: scaffold 5-module Gradle project with core-telemetry and core-ui"
  ```

---

### Task 2: `:feature-music` Core Engine, Library Logic, and Media3 Service

**Files:**
- Modify: `feature-music/build.gradle.kts`, `feature-music/src/main/AndroidManifest.xml`
- Create: `feature-music/consumer-rules.pro`
- Create: `feature-music/src/main/java/com/driveos/feature/music/model/MusicModels.kt`
- Create: `feature-music/src/main/java/com/driveos/feature/music/data/{AudioLibraryRepository,LibraryLogic,ArtworkLoader,MusicPreferencesRepository}.kt`
- Create: `feature-music/src/main/java/com/driveos/feature/music/playback/{MediaItemMapper,TrackBitmapLoader,MusicPlaybackService,PlaybackController}.kt`
- Create: `feature-music/src/main/java/com/driveos/feature/music/ui/util/TimeFormatter.kt`
- Test: `feature-music/src/test/java/com/driveos/feature/music/{LibraryLogicTest,RepeatModeTest,TimeFormatterTest}.kt`

**Interfaces:**
- Consumes (`:core-telemetry`): `AppDeepLinkHost`, `DriveOsDeepLink`.
- Produces (`:feature-music` internal):
  - `data class MusicSettings(val ignoreShortAudio45s: Boolean = true, val folderViewMode: FolderViewMode = FolderViewMode.DIRECT, val hiddenFolders: Set<String> = emptySet(), val autoPlayOnWake: Boolean = true, val albumGradientInPlayer: Boolean = true, val keepScreenOnInPlayer: Boolean = true)`
  - `data class CachedTrackMetadata(val trackId: Long, val title: String, val artist: String, val album: String, val durationMs: Long, val originalContentUri: String, val cachedAudioPath: String, val cachedArtworkPath: String?, val accentColor: Int?, val secondaryAccentColor: Int?)`
  - `data class SavedPlaybackSession(val trackId: Long? = null, val queueTrackIds: List<Long> = emptyList(), val contextLabel: String = "Todas as músicas", val positionMs: Long = 0L, val shuffleEnabled: Boolean = false, val repeatMode: RepeatMode = RepeatMode.OFF, val cachedTrack: CachedTrackMetadata? = null)`
  - `class MusicPreferencesRepository(context: Context)` backed by `driveos_music_prefs`
  - `class AudioLibraryRepository(context: Context)`: `suspend fun loadAllTracks(): List<Track>`, `fun observeAudioChanges(): Flow<Unit>` (combines `MediaStore` `ContentObserver` + `ACTION_MEDIA_MOUNTED` broadcast receiver)
  - `class PlaybackController(context: Context)`: existing controls + `fun playCachedTrack(meta: CachedTrackMetadata, startPositionMs: Long, shuffle: Boolean, repeatMode: RepeatMode, autoPlay: Boolean)`, `fun stitchQueueAroundCurrent(beforeTracks: List<Track>, afterTracks: List<Track>)` (uses ExoPlayer `addMediaItems(0, before)` + `addMediaItems(after)` without restarting current index).

- [ ] **Step 1: Configure `:feature-music` Gradle, Manifest, and ProGuard rules**
  Update `feature-music/build.gradle.kts` (`com.android.library`, `namespace = "com.driveos.feature.music"`, depends on `project(":core-ui")` and `project(":core-telemetry")`, `media3-exoplayer:1.5.1`, `media3-session:1.5.1`, `media3-common:1.5.1`, `datastore-preferences:1.1.1`, `palette-ktx:1.0.0`, `coil-compose:2.7.0`, `consumerProguardFiles("consumer-rules.pro")`). Declare `READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`), `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `WAKE_LOCK`, `MusicPlaybackService` (`foregroundServiceType="mediaPlayback"`), and `MediaButtonReceiver` in `feature-music/src/main/AndroidManifest.xml`.

- [ ] **Step 2: Port failing unit tests from `320-music` into `:feature-music`**
  Port `LibraryLogicTest.kt`, `RepeatModeTest.kt`, and `TimeFormatterTest.kt` to `com.driveos.feature.music` (updating references from `AppSettings` to `MusicSettings`).

- [ ] **Step 3: Run `:feature-music:testDebugUnitTest` to verify failure**
  Run: `.\gradlew.bat :feature-music:testDebugUnitTest`
  Expected: FAIL with unresolved classes (`LibraryLogic`, `RepeatMode`, `TimeFormatter`).

- [ ] **Step 4: Port and adapt data, model, and playback engine**
  Port `MusicModels.kt` (removing `ThemeMode`/`dynamicColor`, adding `autoPlayOnWake` + `CachedTrackMetadata`), `LibraryLogic.kt`, `ArtworkLoader.kt`, `AudioLibraryRepository.kt` (adding `ACTION_MEDIA_MOUNTED` listener), `MusicPreferencesRepository.kt` (`driveos_music_prefs` persisting `autoPlayOnWake` and `CachedTrackMetadata`), `MediaItemMapper.kt`, `TrackBitmapLoader.kt`, `TimeFormatter.kt`, `MusicPlaybackService.kt` (resolving session activity PendingIntent via `(application as? AppDeepLinkHost)?.deepLinkFactory?.createIntent(DriveOsDeepLink.MUSIC_PLAYER)` with package-launch fallback), and `PlaybackController.kt` (adding `playCachedTrack(...)` and `stitchQueueAroundCurrent(...)`).

- [ ] **Step 5: Run tests to verify pass**
  Run: `.\gradlew.bat :feature-music:testDebugUnitTest`
  Expected: PASS (`LibraryLogicTest`, `RepeatModeTest`, `TimeFormatterTest`).

- [ ] **Step 6: Commit**
  ```powershell
  git add feature-music/
  git commit -m "feat(music): port Media3 playback engine, library logic, and preferences to feature-music"
  ```

---

### Task 3: `:feature-music` Instant-Resume Cache (`LastTrackCacheManager`), Queue Hydration, and Coordinator

**Files:**
- Create: `feature-music/src/main/java/com/driveos/feature/music/data/LastTrackCacheManager.kt`
- Create: `feature-music/src/main/java/com/driveos/feature/music/playback/QueueHydrationPlanner.kt`
- Create: `feature-music/src/main/java/com/driveos/feature/music/coordinator/MusicFeatureCoordinator.kt`
- Test: `feature-music/src/test/java/com/driveos/feature/music/LastTrackCacheAndQueueHydrationTest.kt`

**Interfaces:**
- Consumes (`:core-telemetry`): `NativeMusicSnapshot`, `NativeMusicController`.
- Consumes (Task 2): `MusicPreferencesRepository`, `AudioLibraryRepository`, `PlaybackController`, `CachedTrackMetadata`, `Track`.
- Produces (`:feature-music` public API for `:app`):
  - `interface MusicCoordinatorHost { val musicCoordinator: MusicFeatureCoordinator }`
  - `class LastTrackCacheManager(cacheDir: File, maxFileBytes: Long = 30L * 1024L * 1024L)`: `fun cacheAudioStream(extension: String, sourceSizeBytes: Long?, openInput: () -> InputStream?): File?` (atomic temp file → rename to single `active_track.<ext>`, deleting previous cached audio files; returns `null` if `> maxFileBytes` or stream fails without touching prior valid cache), `fun saveArtworkBytes(bytes: ByteArray): File?`, `fun resolveValidAudioFile(path: String?): File?`
  - `data class QueueStitchPlan(val beforeTracks: List<Track>, val afterTracks: List<Track>, val activeTrackFoundInLibrary: Boolean)`
  - `object QueueHydrationPlanner { fun planAroundActive(activeTrackId: Long?, savedQueueIds: List<Long>, libraryTracks: List<Track>): QueueStitchPlan }`
  - `object WakeAutoPlayDecider { fun shouldAutoPlay(autoPlayEnabled: Boolean, hasValidCache: Boolean, externalMediaPlaying: Boolean): Boolean }`
  - `class MusicFeatureCoordinator(context: Context) : NativeMusicController`: implements `state`, `togglePlayPause()`, `skipNext()`, `skipPrevious()`, `suspend fun resumeLastOrStart(): Boolean`, `fun onDeviceBootOrWake(externalMediaCurrentlyPlaying: Boolean)`, plus internal accessors (`preferencesRepository`, `audioLibraryRepository`, `playbackController`, `ensureLibraryLoaded()`, `hydrateQueueWithRetries()`) for `MusicFeatureViewModel`.

- [ ] **Step 1: Write failing tests in `LastTrackCacheAndQueueHydrationTest.kt` (pins Review Focus #1 & #2)**
  Assert:
  - `cacheAudioStream` copies a valid 1 KB stream to `active_track.mp3` and deletes any older `active_track.flac` on subsequent track change (only 1 file retained).
  - `cacheAudioStream` rejects a stream exceeding `maxFileBytes` (30 MB) or throwing `IOException` mid-stream, leaves zero `.tmp` files, and preserves the previously cached valid file untouched *(Review Focus #2)*.
  - `QueueHydrationPlanner.planAroundActive(activeTrackId = 20L, savedQueueIds = [10, 20, 30, 40], libraryTracks = [10, 20, 30, 40])` returns `beforeTracks = [10]`, `afterTracks = [30, 40]`, `activeTrackFoundInLibrary = true` (active track `20` NOT duplicated).
  - `QueueHydrationPlanner.planAroundActive(activeTrackId = 99L, savedQueueIds = [10, 99, 30], libraryTracks = [10, 30])` (cached track deleted from USB) returns `beforeTracks = []`, `afterTracks = [10, 30]`, `activeTrackFoundInLibrary = false` *(Review Focus #1)*.
  - `WakeAutoPlayDecider.shouldAutoPlay(autoPlayEnabled = true, hasValidCache = true, externalMediaPlaying = false)` returns `true`; returns `false` when `autoPlayEnabled = false`, `hasValidCache = false`, or `externalMediaPlaying = true`.

- [ ] **Step 2: Run `:feature-music:testDebugUnitTest` to verify failure**
  Run: `.\gradlew.bat :feature-music:testDebugUnitTest`
  Expected: FAIL with unresolved symbols (`LastTrackCacheManager`, `QueueHydrationPlanner`, `WakeAutoPlayDecider`).

- [ ] **Step 3: Implement `LastTrackCacheManager`, `QueueHydrationPlanner`, and `MusicFeatureCoordinator`**
  - In `LastTrackCacheManager`: write to `active_track.tmp`, check byte count against `maxFileBytes` while streaming (abort + delete `.tmp` if exceeded), atomically move/rename to `active_track.<ext>`, and remove any older `active_track.*` with different extension.
  - In `QueueHydrationPlanner`: preserve `savedQueueIds` order filtered to available `libraryTracks` (falling back to all `libraryTracks` if saved IDs unavailable), split strictly around `activeTrackId` without duplicating it.
  - In `MusicFeatureCoordinator`:
    - On init, emit cached `NativeMusicSnapshot(isFromCache = true, ...)` immediately from `MusicPreferencesRepository` (zero `MediaStore` scan, zero `ExoPlayer` startup until needed).
    - On `onDeviceBootOrWake(externalMediaCurrentlyPlaying)`: if `WakeAutoPlayDecider.shouldAutoPlay(...)` is true, immediately invoke `playbackController.playCachedTrack(meta, saved.positionMs, saved.shuffleEnabled, saved.repeatMode, autoPlay = true)` and launch parallel USB/MediaStore hydration with retry delays `listOf(0L, 2_000L, 5_000L, 10_000L, 18_000L)` plus `audioLibraryRepository.observeAudioChanges()`, calling `playbackController.stitchQueueAroundCurrent(...)` as soon as tracks arrive.
    - Whenever active playback switches to a library track, asynchronously copy that single active track + artwork thumbnail via `LastTrackCacheManager` on `Dispatchers.IO` and persist `CachedTrackMetadata` + `Palette` accents.

- [ ] **Step 4: Run tests to verify pass**
  Run: `.\gradlew.bat :feature-music:testDebugUnitTest`
  Expected: PASS (all tests including `LastTrackCacheAndQueueHydrationTest`).

- [ ] **Step 5: Commit**
  ```powershell
  git add feature-music/
  git commit -m "feat(music): add last-track local cache, seamless USB queue hydration, and coordinator"
  ```

---

### Task 4: `:feature-music` OEM Clean UI (`MusicFeatureScreen` & `MusicSettingsSection`)

**Files:**
- Create: `feature-music/src/main/java/com/driveos/feature/music/ui/components/ArtworkImage.kt`
- Create: `feature-music/src/main/java/com/driveos/feature/music/ui/screens/{LibraryScreen,PlayerScreen,PermissionScreen}.kt`
- Create: `feature-music/src/main/java/com/driveos/feature/music/ui/{MusicFeatureViewModel,MusicFeatureScreen,MusicSettingsSection}.kt`

**Interfaces:**
- Consumes (`:core-ui`): `LocalDriveOsTheme`, `OemSettingRow`, `OemSegmentedControl`.
- Consumes (Tasks 2–3): `MusicCoordinatorHost`, `MusicFeatureCoordinator`, `MusicSettings`, `Track`, `LibraryTab`, `FolderViewMode`, `LibraryDrillDown`.
- Produces (`:feature-music` public UI entry points for `:app`):
  - `enum class MusicEntryScreen { AUTO, PLAYER, LIBRARY }`
  - `@Composable fun MusicFeatureScreen(entryScreen: MusicEntryScreen, onBackToLauncher: () -> Unit, onOpenMusicSettings: () -> Unit)`
  - `@Composable fun MusicSettingsSection(onRequestAudioPermission: () -> Unit)` (renders inside `:app`'s unified Settings `Música` tab: *Tocar automaticamente ao ligar/acordar*, *Visualização de pastas* Direto/Árvore, *Pastas ocultas*, *Ignorar áudios < 45s*, *Gradiente dinâmico no player*, *Manter tela acesa no player*).

- [ ] **Step 1: Port `ArtworkImage.kt` and `MusicFeatureViewModel.kt`**
  Connect `MusicFeatureViewModel` to `(application as MusicCoordinatorHost).musicCoordinator` so UI and Home MediaCard share one single `PlaybackController`, `AudioLibraryRepository`, and `MusicPreferencesRepository`.

- [ ] **Step 2: Port and restyle `PermissionScreen.kt`, `LibraryScreen.kt`, and `PlayerScreen.kt` to `LocalDriveOsTheme`**
  - Replace all `MaterialTheme.colorScheme` hardcoded dark colors and `OemUiFont`/`OemNumericFont` imports with `LocalDriveOsTheme.current` (`palette`, `accent`, `uiFont`, `numericFont`, `displayFont`, `scaleFactor`, `isDark`).
  - Add a clear top **"Painel"** return button in `LibraryScreen`'s `OemSideRail`, in `PlayerScreen`'s top bar, and in `PermissionScreen` invoking `onBackToLauncher`.
  - Wire gear buttons in both `LibraryScreen` and `PlayerScreen` to `onOpenMusicSettings`.
  - Keep `BackHandler` inside `MusicFeatureScreen` so pressing Back inside `Player` returns to `Library`, and pressing Back at `Library` root invokes `onBackToLauncher`.

- [ ] **Step 3: Create `MusicFeatureScreen.kt` and `MusicSettingsSection.kt`**
  Implement `MusicFeatureScreen` handling runtime audio permission request (`READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE`), routing `MusicEntryScreen.AUTO` (Player if active/cached track exists, else Library), `PLAYER`, and `LIBRARY`. Implement `MusicSettingsSection` using `:core-ui` `OemSettingRow` and `OemSegmentedControl` matching Polestar/Tesla Settings style.

- [ ] **Step 4: Verify compilation and tests**
  Run: `.\gradlew.bat :feature-music:testDebugUnitTest :feature-music:compileDebugKotlin`
  Expected: BUILD SUCCESSFUL, all unit tests PASS.

- [ ] **Step 5: Commit**
  ```powershell
  git add feature-music/
  git commit -m "feat(music): add OEM Clean MusicFeatureScreen and MusicSettingsSection"
  ```

---

### Task 5: `:feature-obd` Core Protocol, Trip/Alert/DTC Engines, and Wake-Reconnect Policy

**Files:**
- Modify: `feature-obd/build.gradle.kts`, `feature-obd/src/main/AndroidManifest.xml`
- Create: `feature-obd/consumer-rules.pro`
- Copy: `feature-obd/src/main/assets/dtc_ptbr.json` and `feature-obd/src/main/res/drawable/ic_notification_obd.xml` from `obd-clean`
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/obd/model/{ObdModels,ObdPid}.kt`
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/obd/protocol/{ConnectionPolicy,Elm327Parser,Elm327Session,ObdTransport,PriorityPollingScheduler}.kt`
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/obd/transport/{BluetoothSppTransport,SimulatedObdTransport}.kt`
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/domain/model/{DtcModels,SmartAlert,TripState,DashboardLayoutPreset}.kt`
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/domain/{alerts/SmartAlertEngine,dtc/OfflineDtcRepository,dtc/SaeJ2012Decoder,trip/TripComputerEngine}.kt`
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/data/preferences/{ObdSettings,ObdSettingsRepository}.kt`
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/service/ObdWakeReconnectPolicy.kt`
- Test: `feature-obd/src/test/java/com/driveos/feature/obd/{domain/alerts/SmartAlertEngineTest,domain/dtc/OfflineDtcRepositoryTest,domain/trip/TripComputerEngineTest,obd/protocol/ConnectionPolicyTest,obd/protocol/Elm327ParserTest,obd/protocol/Elm327SessionTest,obd/protocol/PriorityPollingSchedulerTest,service/ObdWakeReconnectPolicyTest,domain/VehicleProfileSyncTest}.kt`

**Interfaces:**
- Consumes (`:core-telemetry`): `UnifiedVehicleProfile`, `FuelType`, `SpeedSourcePreference`.
- Produces (`:feature-obd` internal):
  - `enum class DisconnectReason { NONE, USER_STOPPED, IGNITION_TIMEOUT, OUT_OF_RANGE, BACKGROUND_OFF, ERROR }`
  - `class ObdWakeReconnectPolicy(private val cooldownMs: Long = 60_000L)`:
    - `fun shouldReconnectOnWakeOrResume(autoReconnectEnabled: Boolean, hasSavedDevice: Boolean, hasBluetoothPermission: Boolean, isSimulatorEnabled: Boolean, isDisconnectedOrError: Boolean, lastDisconnectReason: DisconnectReason, lastAttemptMs: Long?, nowMs: Long): Boolean`
    - `fun canStartForegroundService(isAppInForeground: Boolean, hasBluetoothPermission: Boolean): Boolean`
  - `data class ObdSettings(...)` (includes `speedSourcePreference: SpeedSourcePreference = SpeedSourcePreference.AUTO_OBD_FIRST`; removes duplicated `VehicleProfile`, `ThemeColorMode`, and `accentColorLong`).

- [ ] **Step 1: Configure `:feature-obd` Gradle, Manifest, assets, and ProGuard rules**
  Update `feature-obd/build.gradle.kts` (`com.android.library`, `namespace = "com.driveos.feature.obd"`, depends on `project(":core-ui")` and `project(":core-telemetry")`, `datastore-preferences:1.1.1`, `kotlinx-coroutines-android:1.8.1`, `testImplementation("org.json:json:20240303")`, `consumerProguardFiles("consumer-rules.pro")`). Declare Bluetooth Classic (`maxSdkVersion="30"`), `BLUETOOTH_CONNECT`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`, and `ObdForegroundService` (`foregroundServiceType="connectedDevice"`) in `feature-obd/src/main/AndroidManifest.xml`. Copy `dtc_ptbr.json` and `ic_notification_obd.xml` from `obd-clean`.

- [ ] **Step 2: Write failing tests (7 ported OBD tests + `ObdWakeReconnectPolicyTest` + `VehicleProfileSyncTest`)**
  Port all 7 unit tests from `obd-clean` to `com.driveos.feature.obd` (using `UnifiedVehicleProfile` and `FuelType` from `:core-telemetry`). Add `ObdWakeReconnectPolicyTest` asserting *(Review Focus #5)*:
  - Returns `false` when `lastDisconnectReason == USER_STOPPED` (even after > 60 s).
  - Returns `true` after `IGNITION_TIMEOUT`, `OUT_OF_RANGE`, `BACKGROUND_OFF`, or `ERROR` when `lastAttemptMs == null` or `nowMs - lastAttemptMs >= 60_000L`.
  - Returns `false` when `nowMs - lastAttemptMs < 60_000L` (rapid screen wakes / Home presses).
  - Returns `false` when `isSimulatorEnabled == true`, `!autoReconnectEnabled`, `!hasSavedDevice`, or `!hasBluetoothPermission`.
  - `canStartForegroundService(isAppInForeground = false, hasBluetoothPermission = true)` returns `false` (Android 14/15 guard).
  Add `VehicleProfileSyncTest` verifying `TripComputerEngine` and `SmartAlertEngine` immediately reflect `UnifiedVehicleProfile` fuel switch (`GASOLINE_E27` → `ETHANOL_E100`) and coolant warning threshold changes.

- [ ] **Step 3: Run `:feature-obd:testDebugUnitTest` to verify failure**
  Run: `.\gradlew.bat :feature-obd:testDebugUnitTest`
  Expected: FAIL with unresolved references.

- [ ] **Step 4: Implement `:feature-obd` protocol, domain engines, `ObdSettingsRepository`, and `ObdWakeReconnectPolicy`**
  Port all protocol, transport, DTC, trip, alert, and settings files from `obd-clean` into `com.driveos.feature.obd`, wired to `UnifiedVehicleProfile` and `FuelType` from `:core-telemetry` and `driveos_obd_prefs`. Implement `ObdWakeReconnectPolicy.kt`.

- [ ] **Step 5: Run tests to verify pass**
  Run: `.\gradlew.bat :feature-obd:testDebugUnitTest`
  Expected: PASS (all 9 test suites green).

- [ ] **Step 6: Commit**
  ```powershell
  git add feature-obd/
  git commit -m "feat(obd): port ELM327, trip, alert, DTC engines and add wake-reconnect policy"
  ```

---

### Task 6: `:feature-obd` Coordinator, Services, and Full-Width Landscape `ObdPageScreen`

**Files:**
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/service/{PermissionHelper,AlertOverlayController,ObdForegroundService,ObdRuntimeCoordinator}.kt`
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/ui/{ObdViewModel,ObdPageScreen,ObdSettingsSection}.kt`
- Create: `feature-obd/src/main/java/com/driveos/feature/obd/ui/{dashboard/ObdDashboardContent,trip/ObdTripContent,diagnostics/ObdDiagnosticsContent}.kt`
- Create: `feature-obd/src/main/res/values/strings.xml`

**Interfaces:**
- Consumes (`:core-ui`): `LocalDriveOsTheme`, `OemCard`, `OemStatusBadge`, `OemSegmentedControl`, `OemSettingRow`, `OemArcGauge`, `OemProgressBar`, `OemNumericValue`.
- Consumes (`:core-telemetry`): `VehicleProfileRepository`, `UnifiedVehicleProfile`, `ObdHomeTelemetry`, `GlobalObdAlert`, `ObdSpeedReading`, `SpeedSourcePreference`, `AppDeepLinkHost`, `DriveOsDeepLink`.
- Produces (`:feature-obd` public API for `:app`):
  - `interface ObdCoordinatorHost { val obdCoordinator: ObdRuntimeCoordinator }`
  - `class ObdRuntimeCoordinator(context: Context, settingsRepository: ObdSettingsRepository, vehicleProfileRepository: VehicleProfileRepository, dtcRepository: OfflineDtcRepository, alertOverlayController: AlertOverlayController)`:
    - `val obdHomeTelemetry: StateFlow<ObdHomeTelemetry>`
    - `val obdSpeedFlow: StateFlow<ObdSpeedReading?>`
    - `val speedSourcePreference: StateFlow<SpeedSourcePreference>`
    - `fun onAppForegroundChanged(inForeground: Boolean)`
    - `fun onScreenWakeOrResume()`
    - `fun silenceAlertById(alertId: String)`
    - `fun disconnect(reason: DisconnectReason = DisconnectReason.USER_STOPPED)`
  - `enum class ObdSubTab { DASHBOARD, TRIP, DIAGNOSTICS }`
  - `@Composable fun ObdPageScreen(isVisible: Boolean, requestedTab: ObdSubTab?, onConsumeRequestedTab: () -> Unit, onOpenObdSettings: () -> Unit)` (no `NavigationRail`; full-width top bar with `Painel | Viagem | Diagnóstico`, status badge, `Conectar/Parar`, `Ajustes OBD`)
  - `@Composable fun ObdSettingsSection(onRequestBluetoothPermission: () -> Unit, onRequestNotificationPermission: () -> Unit)` (renders inside `:app`'s unified Settings `OBD-II` tab, including Speed Source selector `Automático (OBD → GPS)` / `Somente GPS`).

- [ ] **Step 1: Implement `PermissionHelper`, `AlertOverlayController`, `ObdForegroundService`, and `ObdRuntimeCoordinator`**
  - Update `AlertOverlayController` and `ObdForegroundService` to resolve launch intents via `(context.applicationContext as? AppDeepLinkHost)?.deepLinkFactory?.createIntent(...)` (`OBD_DIAGNOSTICS` when MIL alert tapped, else `OBD_DASHBOARD`), resolve coordinator via `(application as? ObdCoordinatorHost)?.obdCoordinator`, and update user-facing strings to `"DriveOS Launcher"`.
  - In `ObdRuntimeCoordinator`:
    - Observe `vehicleProfileRepository.profileFlow` continuously and pass current `UnifiedVehicleProfile` to `TripComputerEngine` and `SmartAlertEngine`.
    - Enforce `ObdWakeReconnectPolicy` on `onScreenWakeOrResume()` and `onAppForegroundChanged(true)` (respecting `DisconnectReason.USER_STOPPED`, 60 s cooldown, and `canStartForegroundService`).
    - Map `activeAlerts` into `ObdHomeTelemetry.activeAlerts: List<GlobalObdAlert>` and stream `ObdSpeedReading(speedKmh, nowMs)` whenever `ConnectionState.Streaming` produces a valid speed PID.

- [ ] **Step 2: Port and adapt OBD UI screens to `LocalDriveOsTheme` and full-width landscape**
  - Create `ObdViewModel.kt` backed by `ObdCoordinatorHost` + `VehicleProfileRepository` (quick fuel switch on Trip screen writes directly to `vehicleProfileRepository.setFuelType(...)`).
  - Create `ObdPageScreen.kt` (no `NavigationRail`; top bar with `OemSegmentedControl` for `Painel | Viagem | Diagnóstico`, `OemStatusBadge`, `Conectar/Parar` pill, and `Ajustes OBD` button). Pass `animate = isVisible` down to `ObdDashboardContent` gauges so off-screen Page 0 avoids idle recomposition/animation cost.
  - Create `ObdDashboardContent.kt`, `ObdTripContent.kt`, `ObdDiagnosticsContent.kt`, and `ObdSettingsSection.kt` (landscape-optimized, 100% `LocalDriveOsTheme`, adding Speed Source selector in `ObdSettingsSection`).

- [ ] **Step 3: Verify compilation and tests**
  Run: `.\gradlew.bat :feature-obd:testDebugUnitTest :feature-obd:compileDebugKotlin`
  Expected: BUILD SUCCESSFUL, all 9 OBD test suites PASS.

- [ ] **Step 4: Commit**
  ```powershell
  git add feature-obd/
  git commit -m "feat(obd): add runtime coordinator, foreground/overlay services, and landscape ObdPageScreen"
  ```

---

### Task 7: `:app` Launcher Core Services, `CompositeTelemetrySource`, and `UnifiedMediaRepository`

**Files:**
- Modify: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `app/proguard-rules.pro`
- Copy: `app/src/main/res/drawable-nodpi/default_vehicle.png`, launcher mipmaps/drawables, `values/strings.xml`, `values/themes.xml` from `car-launcher-minimal` (updating app name to `"DriveOS Launcher"`)
- Create: `app/src/main/java/com/driveos/launcher/data/model/{AppInfo,LauncherSettings,MediaState,NavigationState,NotificationDiagnosticEntry}.kt` *(note: `speedSourcePreference` lives exclusively in `ObdSettings` / `driveos_obd_prefs` and is consumed via `obdCoordinator.speedSourcePreference` — no duplicate key in `LauncherSettings`)*
- Create: `app/src/main/java/com/driveos/launcher/data/apps/{DrawerAppOrdering,InstalledAppsRepository}.kt`
- Create: `app/src/main/java/com/driveos/launcher/data/preferences/SettingsRepository.kt`
- Create: `app/src/main/java/com/driveos/launcher/data/storage/{InternalFileStorage,VehicleImageProcessor}.kt`
- Create: `app/src/main/java/com/driveos/launcher/service/{CarNotificationListener,location/SpeedStateMachine,location/SpeedometerTracker,location/CompositeTelemetrySource,media/HeadUnitRadioReceiver,media/MediaSessionController,media/UnifiedMediaRepository,navigation/GoogleMapsParser,navigation/WazeParser,navigation/NavigationNotificationParser,system/DrivingModeController,system/SystemStatusMonitor}.kt`
- Test: `app/src/test/java/com/driveos/launcher/{DrawerOrderTest,NavigationParsersTest,OemFeaturesTest,SpeedStateMachineTest,VehicleImageProcessorTest,CompositeTelemetrySourceTest,UnifiedMediaRepositoryTest}.kt`

**Interfaces:**
- Consumes (`:core-telemetry`): `TelemetrySource`, `TelemetrySnapshot`, `SpeedSource`, `SpeedSourcePreference`, `ObdSpeedReading`, `NativeMusicSnapshot`, `NativeMusicController`.
- Consumes (`:core-ui`): `ThemeColorMode`, `FontPreset`, `ReadingScale`.
- Produces (`:app` internal):
  - `LauncherSettings.NATIVE_MUSIC_TOKEN = "internal://driveos/music"` (also default `defaultMusicSource`)
  - `class CompositeTelemetrySource(gpsTracker: SpeedometerTracker, obdSpeedFlow: StateFlow<ObdSpeedReading?>, preferenceFlow: StateFlow<SpeedSourcePreference>, obdFreshnessMs: Long = 3_000L, nowProvider: () -> Long = System::currentTimeMillis) : TelemetrySource`
  - `object UnifiedMediaResolver { fun resolve(native: NativeMusicSnapshot, externalSession: MediaState, notifFallback: MediaState?, radio: MediaState?, lastSourceKey: String?, defaultSourceKey: String, ownPackageName: String): MediaState }`
  - `class UnifiedMediaRepository(...)` exposing `val mediaState: StateFlow<MediaState>`, `togglePlayPause()`, `skipNext()`, `skipPrevious()`, `fun isNativeMediaActiveOrDefault(): Boolean`.

- [ ] **Step 1: Configure `:app` Gradle, Manifest, resources, and ProGuard rules**
  Update `app/build.gradle.kts` (`applicationId = "com.driveos.launcher"`, `namespace = "com.driveos.launcher"`, depends on all 4 modules + Coil + Palette + `androidx.media:media:1.7.0`, release `isMinifyEnabled = true`, `isShrinkResources = true`). Write `app/src/main/AndroidManifest.xml` with `DriveOsApplication`, `MainActivity` (`sensorLandscape`, `singleTask`, `clearTaskOnLaunch="true"`, `stateNotNeeded="true"`, 2 separated intent-filters `MAIN/LAUNCHER` and `MAIN/HOME/DEFAULT`), `CarNotificationListener`, `<queries>` (without `QUERY_ALL_PACKAGES`), location/network/DND permissions. Write `app/proguard-rules.pro`.

- [ ] **Step 2: Write failing tests (5 ported launcher tests + `CompositeTelemetrySourceTest` + `UnifiedMediaRepositoryTest`)**
  Port `DrawerOrderTest`, `NavigationParsersTest`, `OemFeaturesTest`, `SpeedStateMachineTest`, and `VehicleImageProcessorTest` to `com.driveos.launcher`.
  Add `CompositeTelemetrySourceTest` asserting:
  - Under `AUTO_OBD_FIRST` with fresh OBD reading (`age <= 3_000L`), emitted snapshot has `source == SpeedSource.OBD` and OBD speed even when GPS has no fix.
  - When OBD reading becomes stale (`age > 3_000L`) or `null`, falls back seamlessly to GPS (`source == SpeedSource.GPS`).
  - Under `GPS_ONLY`, ignores fresh OBD readings and uses GPS exclusively.
  Add `UnifiedMediaRepositoryTest` asserting *(Review Focus #3)*:
  - When `externalSession.packageName == ownPackageName` (`"com.driveos.launcher"`), it is ignored and never overrides or echoes `native: NativeMusicSnapshot`.
  - Active playing source wins dynamically (Spotify playing beats paused native; native playing beats paused Spotify; FM radio playing wins when others paused).
  - On cold start with nothing playing and `native.isFromCache == true`, returns native cached track metadata/cover (`packageName = NATIVE_MUSIC_TOKEN`, `isActive = true`, `isPlaying = false`).
  - When nothing is playing and no cache exists, falls back to idle state targeting `defaultSourceKey` (`NATIVE_MUSIC_TOKEN` by default).

- [ ] **Step 3: Run `:app:testDebugUnitTest` to verify failure**
  Run: `.\gradlew.bat :app:testDebugUnitTest`
  Expected: FAIL with unresolved symbols.

- [ ] **Step 4: Implement `:app` data models, repositories, services, `CompositeTelemetrySource`, and `UnifiedMediaRepository`**
  Port all data and service classes from `car-launcher-minimal` into `com.driveos.launcher` (`driveos_launcher_prefs`, removing duplicated vehicle identity fields that now live in `VehicleProfileRepository`). In `MediaSessionController.kt`, explicitly filter out `it.packageName != context.packageName` in `updateFromControllers(...)`. Implement `CompositeTelemetrySource.kt` and `UnifiedMediaRepository.kt` (with pure testable `UnifiedMediaResolver`).

- [ ] **Step 5: Run tests to verify pass**
  Run: `.\gradlew.bat :app:testDebugUnitTest`
  Expected: PASS (all 7 test suites green).

- [ ] **Step 6: Commit**
  ```powershell
  git add app/
  git commit -m "feat(app): port launcher services and add CompositeTelemetrySource and UnifiedMediaRepository"
  ```

---

### Task 8: `:app` Favorites Invariant, 3-Page `HomePagerScreen`, and Launcher UI Components

**Files:**
- Create: `app/src/main/java/com/driveos/launcher/data/apps/FavoritesSlotManager.kt`
- Create: `app/src/main/java/com/driveos/launcher/ui/components/{NavigationCard,MediaCard,StatusCard,OemAppIcon}.kt`
- Create: `app/src/main/java/com/driveos/launcher/ui/home/{DashboardPage,FavoritesPage,HomePagerScreen}.kt`
- Create: `app/src/main/java/com/driveos/launcher/ui/drawer/AppDrawerScreen.kt`
- Create: `app/src/main/java/com/driveos/launcher/ui/welcome/WelcomeSplashOverlay.kt`
- Test: `app/src/test/java/com/driveos/launcher/FavoritesInvariantTest.kt`

**Interfaces:**
- Consumes (`:core-ui`): `LocalDriveOsTheme`, `OemBottomSheetPanel`, `OemToastBanner`.
- Consumes (`:core-telemetry`): `HomeThemeData`, `UnifiedVehicleProfile`.
- Consumes (Task 7): `LauncherSettings.NATIVE_MUSIC_TOKEN`, `AppInfo`, `NavigationState`, `MediaState`, `SystemStatus`.
- Produces (`:app` internal):
  - `object FavoritesSlotManager`:
    - `const val VALID_SLOT_RANGE_END = 6` (slots `0..6`; slot `7` is fixed App Drawer)
    - `fun ensureInvariant(raw: Map<Int, String>): Map<Int, String>`
    - `fun setAppAtSlot(current: Map<Int, String>, slot: Int, componentName: String?): Map<Int, String>` (refuses removing or overwriting the slot currently holding `NATIVE_MUSIC_TOKEN`)
    - `fun moveSlot(current: Map<Int, String>, fromSlot: Int, toSlot: Int): Map<Int, String>` (swaps `fromSlot` and `toSlot` across `0..6`, preserving `NATIVE_MUSIC_TOKEN` invariant)
  - `@Composable fun HomePagerScreen(...)` with `HorizontalPager(pageCount = 3, initialPage = 1)` (`0 = obdPageContent(isVisible)`, `1 = DashboardPage(homeThemeData = ...)`, `2 = FavoritesPage(...)`), 3-dot page indicator, and `BackHandler` returning to page `1`.

- [ ] **Step 1: Write failing tests in `FavoritesInvariantTest.kt` (pins Review Focus #4)**
  Assert:
  - `ensureInvariant(emptyMap())` places `NATIVE_MUSIC_TOKEN` at slot `0`.
  - `ensureInvariant(mapOf(2 to NATIVE_MUSIC_TOKEN, 5 to NATIVE_MUSIC_TOKEN, 7 to "com.bad/act"))` removes slot `7` and keeps exactly one `NATIVE_MUSIC_TOKEN` (at slot `2`).
  - `ensureInvariant(mapOf(0 to "com.a/1", 1 to "com.b/1"))` (missing music token) inserts `NATIVE_MUSIC_TOKEN` at first free slot (`2`), and if all 7 slots `0..6` are full, places `NATIVE_MUSIC_TOKEN` at slot `0`.
  - `setAppAtSlot(slotsWithMusicAt0, slot = 0, componentName = null)` and `setAppAtSlot(slotsWithMusicAt0, slot = 0, componentName = "com.spotify/.Main")` both leave `NATIVE_MUSIC_TOKEN` intact at slot `0`.
  - `moveSlot(mapOf(0 to NATIVE_MUSIC_TOKEN, 3 to "com.waze/.Main"), 0, 3)` produces `mapOf(3 to NATIVE_MUSIC_TOKEN, 0 to "com.waze/.Main")`.
  - `moveSlot(mapOf(0 to NATIVE_MUSIC_TOKEN), 0, 4)` moves `NATIVE_MUSIC_TOKEN` to slot `4` and leaves slot `0` empty.
  - `moveSlot(..., 0, 7)` (invalid slot 7) is a safe no-op.

- [ ] **Step 2: Run `:app:testDebugUnitTest` to verify failure**
  Run: `.\gradlew.bat :app:testDebugUnitTest`
  Expected: FAIL with unresolved `FavoritesSlotManager`.

- [ ] **Step 3: Implement `FavoritesSlotManager` and wire into `SettingsRepository`**
  Implement `FavoritesSlotManager.kt` and apply `ensureInvariant(...)` both when reading `favoriteApps` in `SettingsRepository` and on every write mutation (`setFavoriteSlot`, `moveFavoriteSlot`).

- [ ] **Step 4: Port and adapt Launcher UI components and 3-page `HomePagerScreen`**
  - Restyle `NavigationCard`, `MediaCard` (supporting `cachedArtworkPath` local file cover + tapping card opens native Music when `packageName == NATIVE_MUSIC_TOKEN`), `StatusCard`, `OemAppIcon` (dedicated OEM Clean icon for `NATIVE_MUSIC_TOKEN` in both normal and monochrome `useOemIcons` mode), `DashboardPage` (accepts `homeThemeData: HomeThemeData` for future themes while keeping OEM Clean layout unchanged), `AppDrawerScreen`, and `WelcomeSplashOverlay` onto `LocalDriveOsTheme`.
  - Update `FavoritesPage`: render `NATIVE_MUSIC_TOKEN` tile with label **"Música"** and native icon; short tap invokes `onOpenNativeMusic()`; long press on **"Música"** opens bottom sheet with **only** `"Mover posição"` (visual slot selector for slots `0..6` calling `onMoveFavoriteSlot(from, to)`); long press on other favorites offers `"Trocar app"`, `"Mover posição"`, and `"Remover"`.
  - Implement 3-page `HomePagerScreen`: `0 -> obdPage(isVisible = pagerState.currentPage == 0)`, `1 -> DashboardPage(...)`, `2 -> FavoritesPage(...)`, 3-dot indicator, `BackHandler` returning to page `1`.

- [ ] **Step 5: Run tests and verify compilation**
  Run: `.\gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin`
  Expected: PASS (all 8 `:app` test suites green, Kotlin compiles cleanly).

- [ ] **Step 6: Commit**
  ```powershell
  git add app/
  git commit -m "feat(app): add FavoritesSlotManager invariant, 3-page HomePagerScreen, and launcher UI"
  ```

---

### Task 9: `:app` `DriveOsApplication`, Unified `SettingsScreen`, `OnboardingScreen`, `MainActivity` Wiring, and Full Release Verification

**Files:**
- Create: `app/src/main/java/com/driveos/launcher/DriveOsApplication.kt`
- Create: `app/src/main/java/com/driveos/launcher/viewmodel/LauncherViewModel.kt`
- Create: `app/src/main/java/com/driveos/launcher/ui/onboarding/OnboardingScreen.kt`
- Create: `app/src/main/java/com/driveos/launcher/ui/settings/SettingsScreen.kt`
- Create: `app/src/main/java/com/driveos/launcher/MainActivity.kt`

**Interfaces:**
- Consumes: all public entry points from `:core-ui`, `:core-telemetry`, `:feature-music` (`MusicCoordinatorHost`, `MusicFeatureScreen`, `MusicSettingsSection`), and `:feature-obd` (`ObdCoordinatorHost`, `ObdPageScreen`, `ObdSettingsSection`).
- Produces: complete installable **DriveOS Launcher** APK (`app-debug.apk` & R8-optimized `app-release.apk`).

- [ ] **Step 1: Implement `DriveOsApplication.kt` and `LauncherViewModel.kt`**
  - `DriveOsApplication : Application(), AppDeepLinkHost, MusicCoordinatorHost, ObdCoordinatorHost`: initializes `vehicleProfileRepository`, `musicCoordinator`, `obdCoordinator` (with `OfflineDtcRepository.fromAssets(this)` and `AlertOverlayController`), and implements `deepLinkFactory` putting `EXTRA_DEEP_LINK = target.name` on `Intent(this, MainActivity::class.java)`.
  - `LauncherViewModel`: combines `SettingsRepository`, `VehicleProfileRepository`, `CompositeTelemetrySource` (consuming `obdCoordinator.obdSpeedFlow` + `obdCoordinator.speedSourcePreference`), `UnifiedMediaRepository` (consuming `musicCoordinator`), `obdCoordinator.obdHomeTelemetry`, `InstalledAppsRepository`, and exposes `homeThemeData`, `moveFavoriteSlot`, `onDeviceBootOrWake()`, and `silenceGlobalObdAlert(alertId)`.

- [ ] **Step 2: Implement lean `OnboardingScreen.kt` and unified `SettingsScreen.kt`**
  - `OnboardingScreen`: 3 essential Launcher items (Acesso a Notificações, Localização GPS, Launcher Padrão) + 1 optional item (**Acesso às Músicas Locais** for `"Música"`). OBD permissions (`BLUETOOTH_CONNECT`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`) are NOT shown here — requested on demand in OBD-II.
  - `SettingsScreen`: Polestar/Tesla sidebar with `SettingsTab` (`PANEL`, `MUSIC`, `OBD`, `APPEARANCE`, `VEHICLE`, `THEMES`, `INFO`, `PERMISSIONS`):
    - `MUSIC` tab: Default music source picker (`"Música (nativo)"` first + installed music apps), custom fallback cover, and embedded `MusicSettingsSection(...)`.
    - `OBD` tab: embedded `ObdSettingsSection(...)`.
    - `VEHICLE` tab: visual/welcome settings + navigation shortcuts (Maps/Waze, Casa/Trabalho, DND popup blocker) + unified OBD motor/Flex profile (`displacementLiters`, `fuelType`, `fuelCalibrationPercent`, `volumetricEfficiency`, coolant warning/critical thresholds, cold RPM / redline) saving to `VehicleProfileRepository`.
    - `PERMISSIONS` tab: shown automatically in sidebar when essential Launcher permissions are missing, and always reachable from `INFO` tab to inspect/manage Launcher, Música, and OBD permissions.

- [ ] **Step 3: Implement single-Activity `MainActivity.kt` wiring**
  - `ScreenRoute`: `Home`, `Music(entryScreen: MusicEntryScreen)`, `Drawer(selectingSlot: Int?)`, `Settings(initialTab: SettingsTab)`.
  - `pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })`.
  - Dynamic `BroadcastReceiver` for `Intent.ACTION_SCREEN_ON` (registered in `onCreate`, unregistered in `onDestroy`): triggers `obdCoordinator.onScreenWakeOrResume()` and `viewModel.onDeviceBootOrWake()` (also triggered once on cold launch after onboarding is complete).
  - `onNewIntent`: handles `EXTRA_DEEP_LINK` (`OBD_DASHBOARD` → Home Page 0 + `DASHBOARD`; `OBD_DIAGNOSTICS` → Home Page 0 + `DIAGNOSTICS`; `MUSIC_PLAYER` → `ScreenRoute.Music(PLAYER)`; `MUSIC_LIBRARY` → `ScreenRoute.Music(LIBRARY)`), and handles `CATEGORY_HOME` / `ACTION_MAIN` returning to `ScreenRoute.Home` Page 1 (`Início`).
  - `onStart()` / `onStop()`: notifies `obdCoordinator.onAppForegroundChanged(true/false)` and triggers `obdCoordinator.onScreenWakeOrResume()` on foreground return.
  - Renders `GlobalAlertBannerStrip` above `AnimatedContent` across ALL routes (`Home`, `Music`, `Drawer`, `Settings`); tapping jumps straight to Page 0 (or `DIAGNOSTICS` if `opensDiagnostics == true`).
  - Renders `WelcomeSplashOverlay` using `UnifiedVehicleProfile` and `OemToastBanner` globally.

- [ ] **Step 4: Run full debug & release verification across all 5 modules**
  Run:
  ```powershell
  .\gradlew.bat testDebugUnitTest assembleDebug
  .\gradlew.bat testReleaseUnitTest assembleRelease
  ```
  Expected: BUILD SUCCESSFUL for all 5 modules (`:core-telemetry`, `:core-ui`, `:feature-music`, `:feature-obd`, `:app`), zero test failures, and `app\build\outputs\apk\release\app-release.apk` generated cleanly with R8 + resource shrinking.

- [ ] **Step 5: Verify no untouched reference repo was modified & commit**
  Verify `car-launcher-minimal`, `obd-clean`, and `320-music` remain unmodified; check `app\build\outputs\apk\release\app-release.apk` size; commit final `:app` wiring in `driveos-launcher`.
  ```powershell
  git add app/
  git commit -m "feat(app): wire DriveOsApplication, unified Settings, Onboarding, and MainActivity"
  ```
