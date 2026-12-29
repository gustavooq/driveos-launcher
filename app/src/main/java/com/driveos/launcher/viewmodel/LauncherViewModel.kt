package com.driveos.launcher.viewmodel

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.driveos.core.telemetry.FuelType
import com.driveos.core.telemetry.GpsHomeTelemetry
import com.driveos.core.telemetry.HomeThemeData
import com.driveos.core.telemetry.ObdHomeTelemetry
import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.core.ui.theme.FontPreset
import com.driveos.core.ui.theme.ReadingScale
import com.driveos.core.ui.theme.ThemeColorMode
import com.driveos.feature.music.ui.MusicEntryScreen
import com.driveos.feature.obd.service.PermissionHelper
import com.driveos.feature.obd.service.PermissionSummary
import com.driveos.launcher.BuildConfig
import com.driveos.launcher.DriveOsApplication
import com.driveos.launcher.data.apps.InstalledAppsRepository
import com.driveos.launcher.data.backup.DriveOsBackupManager
import com.driveos.launcher.data.license.LicenseActivationResult
import com.driveos.launcher.data.license.LicenseState
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.BmwAccentPreset
import com.driveos.launcher.data.model.BmwClockCardMode
import com.driveos.launcher.data.model.BmwVehicleMetric
import com.driveos.launcher.data.model.ClockAlignment
import com.driveos.launcher.data.model.ClockFormat
import com.driveos.launcher.data.model.ClockSize
import com.driveos.launcher.data.model.DefaultMediaCoverStyle
import com.driveos.launcher.data.model.DrawerIconSize
import com.driveos.launcher.data.model.FontScalePreset
import com.driveos.launcher.data.model.HomeDisplayMode
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.data.model.NavigationState
import com.driveos.launcher.data.model.NotificationDiagnosticEntry
import com.driveos.launcher.data.model.PrimaryCardSlot
import com.driveos.launcher.data.model.SecondaryBottomSlot
import com.driveos.launcher.data.model.SecondaryTopSlot
import com.driveos.launcher.data.model.WelcomeAnimationStyle
import com.driveos.launcher.data.preferences.SettingsRepository
import com.driveos.launcher.data.storage.InternalFileStorage
import com.driveos.launcher.data.telemetry.DeviceHardwareSpecs
import com.driveos.launcher.data.telemetry.DeviceTelemetryReporter
import com.driveos.launcher.service.CarNotificationListener
import com.driveos.launcher.service.NotificationBridge
import com.driveos.launcher.service.location.CompositeTelemetrySource
import com.driveos.launcher.service.location.SpeedometerTracker
import com.driveos.launcher.service.media.MediaSessionController
import com.driveos.launcher.service.media.UnifiedMediaRepository
import com.driveos.launcher.service.system.DrivingModeController
import com.driveos.launcher.service.system.SystemStatus
import com.driveos.launcher.service.system.SystemStatusMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

data class PermissionsStatus(
    val hasNotificationAccess: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isDefaultLauncher: Boolean = false,
    val hasAudioPermission: Boolean = false
) {
    /** Strictly the 3 essential Launcher permissions (audio and OBD stay optional/on-demand). */
    val hasAnyMissing: Boolean
        get() = !hasNotificationAccess || !hasLocationPermission || !isDefaultLauncher
}

enum class SettingsTab(val label: String, val showInSidebar: Boolean = true) {
    APPEARANCE("Aparência"),
    PANEL("Painel"),
    THEMES("Temas"),
    MUSIC("Música"),
    VEHICLE("Veículo"),
    PRO_FEATURES("Recursos PRO"),
    OBD("OBD-II", showInSidebar = false),
    GPS("GPS Nativo", showInSidebar = false),
    PERMISSIONS("Permissões"),
    INFO("Informações"),
    GO_PRO("Vire Pro")
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val driveOsApp = application as DriveOsApplication
    private val context = application.applicationContext

    private val settingsRepo = SettingsRepository(context)
    private val vehicleProfileRepo = driveOsApp.vehicleProfileRepository
    private val licenseRepo = driveOsApp.licenseRepository
    private val musicCoordinator = driveOsApp.musicCoordinator
    private val obdCoordinator = driveOsApp.obdCoordinator
    val gpsCoordinator = driveOsApp.gpsCoordinator

    private val appsRepo = InstalledAppsRepository(context)
    private val fileStorage = InternalFileStorage(context)
    private val backupManager = DriveOsBackupManager(
        context = context,
        settingsRepository = settingsRepo,
        vehicleProfileRepository = vehicleProfileRepo,
        obdSettingsRepository = driveOsApp.obdSettingsRepository,
        gpsSettingsRepository = driveOsApp.gpsSettingsRepository,
        internalFileStorage = fileStorage
    )
    private val speedometer = SpeedometerTracker(context)
    private val systemMonitor = SystemStatusMonitor(context)
    private val drivingMode = DrivingModeController(context)

    val licenseState: StateFlow<LicenseState> = licenseRepo.licenseStateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LicenseState()
    )

    val settings: StateFlow<LauncherSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LauncherSettings()
    )

    val vehicleProfile: StateFlow<UnifiedVehicleProfile> = vehicleProfileRepo.profileFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UnifiedVehicleProfile()
    )

    val obdHomeTelemetry: StateFlow<ObdHomeTelemetry> = obdCoordinator.obdHomeTelemetry
    val gpsHomeTelemetry: StateFlow<GpsHomeTelemetry> = gpsCoordinator.gpsTelemetry
    val showObdOnHome: StateFlow<Boolean> = driveOsApp.obdSettingsRepository.settingsFlow
        .map { it.showObdOnHome }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = true
        )

    val effectiveShowObdOnHome: StateFlow<Boolean> = combine(
        licenseState,
        showObdOnHome
    ) { lic, show -> lic.isPro && show }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    val effectiveNativeGpsEnabled: StateFlow<Boolean> = combine(
        licenseState,
        gpsCoordinator.settings
    ) { lic, gps -> lic.isPro && gps.nativeGpsEnabled }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    val homeThemeData: StateFlow<HomeThemeData> = combine(
        obdHomeTelemetry,
        vehicleProfile,
        gpsHomeTelemetry
    ) { obd, profile, gps ->
        HomeThemeData(
            obdTelemetry = obd,
            vehicleProfile = profile,
            gpsTelemetry = gps
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HomeThemeData()
    )

    private val compositeTelemetry = CompositeTelemetrySource(
        gpsTracker = speedometer,
        obdSpeedFlow = obdCoordinator.obdSpeedFlow,
        preferenceFlow = obdCoordinator.speedSourcePreference
    )

    private val mediaController = MediaSessionController(
        context = context,
        preferredPackageProvider = {
            settings.value.defaultMusicSource.takeUnless {
                it == LauncherSettings.NATIVE_MUSIC_TOKEN || it == context.packageName
            }
        },
        onActivePackageChanged = { pkg ->
            viewModelScope.launch {
                settingsRepo.setLastMediaPackage(pkg)
            }
        }
    )

    private val lastSourceKeyFlow: StateFlow<String?> = settings
        .map { it.lastMediaPackage }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settings.value.lastMediaPackage)

    private val defaultSourceKeyFlow: StateFlow<String> = settings
        .map { it.defaultMusicSource }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settings.value.defaultMusicSource)

    private val unifiedMedia = UnifiedMediaRepository(
        nativeController = musicCoordinator,
        mediaSessionController = mediaController,
        lastSourceKeyFlow = lastSourceKeyFlow,
        defaultSourceKeyFlow = defaultSourceKeyFlow,
        ownPackageName = context.packageName,
        onActiveSourceKeyChanged = { key ->
            viewModelScope.launch {
                settingsRepo.setLastMediaPackage(key)
            }
        }
    )

    val mediaState: StateFlow<MediaState> = unifiedMedia.mediaState

    val installedApps: StateFlow<List<AppInfo>> = appsRepo.observeInstalledApps().stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val systemStatus: StateFlow<SystemStatus> = systemMonitor.status
    val diagnosticLogs: StateFlow<List<NotificationDiagnosticEntry>> = NotificationBridge.diagnosticLogs

    val navigationState: StateFlow<NavigationState> = combine(
        NotificationBridge.activeNavigation,
        compositeTelemetry.telemetry
    ) { activeNav, telemetry ->
        activeNav ?: NavigationState.Idle(
            speedKmh = telemetry.speedKmh,
            hasGpsSignal = telemetry.hasSignal,
            showVehicleImage = telemetry.showVehicleImage,
            isGpsLostWhileMoving = telemetry.isSignalLostWhileMoving
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = NavigationState.Idle()
    )

    private val _permissions = MutableStateFlow(PermissionsStatus())
    val permissions: StateFlow<PermissionsStatus> = _permissions.asStateFlow()

    private val _obdPermissions = MutableStateFlow(PermissionHelper.check(context))
    val obdPermissions: StateFlow<PermissionSummary> = _obdPermissions.asStateFlow()

    private val _hasDndAccess = MutableStateFlow(drivingMode.hasPolicyAccess())
    val hasDndAccess: StateFlow<Boolean> = _hasDndAccess.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isFetchingHomeLocation = MutableStateFlow(false)
    val isFetchingHomeLocation: StateFlow<Boolean> = _isFetchingHomeLocation.asStateFlow()

    private val _isFetchingWorkLocation = MutableStateFlow(false)
    val isFetchingWorkLocation: StateFlow<Boolean> = _isFetchingWorkLocation.asStateFlow()

    private val _homeSavedFeedback = MutableStateFlow(false)
    val homeSavedFeedback: StateFlow<Boolean> = _homeSavedFeedback.asStateFlow()

    private val _workSavedFeedback = MutableStateFlow(false)
    val workSavedFeedback: StateFlow<Boolean> = _workSavedFeedback.asStateFlow()

    private var coldLaunchWakeTriggered = false
    private var telemetrySentThisSession = false

    val hardwareSpecsPreview: DeviceHardwareSpecs by lazy {
        val rawId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        DeviceTelemetryReporter.collectSpecs(context, rawId)
    }

    init {
        refreshPermissions()
        // Share single LocationManager subscription with :feature-gps (PRO only)
        viewModelScope.launch {
            speedometer.locationFlow.collect { snapshot ->
                if (licenseState.value.isPro) {
                    gpsCoordinator.onLocationUpdate(snapshot)
                obdCoordinator.onGpsLocationSample(snapshot)
                }
            }
        }
        // Keep fixed GPS favorite slot synced with effective PRO + nativeGpsEnabled
        viewModelScope.launch {
            effectiveNativeGpsEnabled.collect { enabled ->
                settingsRepo.syncNativeGpsFavoriteSlot(enabled)
            }
        }
        // Sync configurable delay before returning from speedometer to vehicle image
        viewModelScope.launch {
            vehicleProfile
                .map { it.vehicleReturnDelaySeconds }
                .distinctUntilChanged()
                .collect { seconds ->
                    val delayMs = seconds * 1_000L
                    speedometer.setVehicleReturnDelayMs(delayMs)
                    compositeTelemetry.setVehicleReturnDelayMs(delayMs)
                }
        }
        // Activate OBD foreground monitoring live when user upgrades to PRO
        viewModelScope.launch {
            var wasPro = false
            licenseState.collect { state ->
                if (state.isPro && !wasPro) {
                    obdCoordinator.onAppForegroundChanged(true)
                } else if (!state.isPro && wasPro) {
                    obdCoordinator.onAppForegroundChanged(false)
                }
                wasPro = state.isPro
            }
        }
        // Opt-in anonymous hardware telemetry (sends once per session when user consented)
        viewModelScope.launch {
            settings
                .map { it.telemetryConsentEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    if (enabled && !telemetrySentThisSession) {
                        telemetrySentThisSession = true
                        DeviceTelemetryReporter.sendIfConfigured(
                            specs = hardwareSpecsPreview,
                            endpointUrl = BuildConfig.TELEMETRY_API_URL,
                            apiKey = BuildConfig.LICENSE_API_KEY
                        )
                    }
                }
        }
    }

    fun onResume() {
        refreshPermissions()
        CarNotificationListener.requestRebindIfNeeded(context)
        CarNotificationListener.refreshActiveIfConnected()
        compositeTelemetry.start()
        systemMonitor.start()
        unifiedMedia.start()
        mediaController.refreshSessions()
        if (settings.value.drivingModeBlockPopups) {
            drivingMode.applyDrivingMode(true)
        }
    }

    fun onPause() {
        drivingMode.restore()
        compositeTelemetry.stop()
        systemMonitor.stop()
        unifiedMedia.stop()
    }

    override fun onCleared() {
        drivingMode.restore()
        compositeTelemetry.stop()
        systemMonitor.stop()
        unifiedMedia.release()
        super.onCleared()
    }

    fun triggerColdLaunchWakeIfNeeded() {
        if (coldLaunchWakeTriggered || !settings.value.onboardingCompleted) return
        coldLaunchWakeTriggered = true
        onDeviceBootOrWake()
    }

    fun onDeviceBootOrWake() {
        val currentMedia = mediaState.value
        val externalPlaying = (
            currentMedia.isPlaying &&
                currentMedia.packageName != LauncherSettings.NATIVE_MUSIC_TOKEN &&
                currentMedia.packageName != context.packageName
            ) || (
            NotificationBridge.notificationMedia.value?.let {
                it.isPlaying && it.packageName != context.packageName
            } == true
            )
        musicCoordinator.onDeviceBootOrWake(externalMediaCurrentlyPlaying = externalPlaying)
    }

    fun silenceGlobalObdAlert(alertId: String) {
        obdCoordinator.silenceAlertById(alertId)
    }

    fun refreshPermissions() {
        _permissions.value = PermissionsStatus(
            hasNotificationAccess = NotificationBridge.hasNotificationAccess(context),
            hasLocationPermission = SpeedometerTracker.hasLocationPermission(context),
            isDefaultLauncher = checkIsDefaultLauncher(),
            hasAudioPermission = hasAudioPermission()
        )
        _obdPermissions.value = PermissionHelper.check(context)
        _hasDndAccess.value = drivingMode.hasPolicyAccess()
    }

    private fun hasAudioPermission(): Boolean {
        val perm = requiredAudioPermission()
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkIsDefaultLauncher(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = context.packageManager.resolveActivity(
            intent,
            PackageManager.MATCH_DEFAULT_ONLY
        )
        return resolveInfo?.activityInfo?.packageName == context.packageName
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    // Navigation actions
    fun openActiveNavApp() {
        val active = navigationState.value as? NavigationState.Active ?: return
        appsRepo.launchPackage(active.sourcePackage)
    }

    fun openDefaultMap() {
        val pkg = settings.value.defaultNavPackage
        if (!appsRepo.launchPackage(pkg)) {
            showToast("App de mapa não instalado")
        }
    }

    fun navigateHome(
        onMissingAddress: () -> Unit,
        onOpenNativeGps: (() -> Unit)? = null
    ) {
        val s = settings.value
        if (!s.hasHomeDestination) {
            onMissingAddress()
            return
        }
        if (effectiveNativeGpsEnabled.value && onOpenNativeGps != null) {
            routeDestinationInNativeGps("Casa", s.homeAddress, s.homeLat, s.homeLng, onOpenNativeGps)
        } else {
            appsRepo.launchNavigation(s.defaultNavPackage, s.homeAddress, s.homeLat, s.homeLng)
        }
    }

    fun navigateWork(
        onMissingAddress: () -> Unit,
        onOpenNativeGps: (() -> Unit)? = null
    ) {
        val s = settings.value
        if (!s.hasWorkDestination) {
            onMissingAddress()
            return
        }
        if (effectiveNativeGpsEnabled.value && onOpenNativeGps != null) {
            routeDestinationInNativeGps("Trabalho", s.workAddress, s.workLat, s.workLng, onOpenNativeGps)
        } else {
            appsRepo.launchNavigation(s.defaultNavPackage, s.workAddress, s.workLat, s.workLng)
        }
    }

    private fun routeDestinationInNativeGps(
        label: String,
        address: String,
        lat: Double?,
        lng: Double?,
        onOpenNativeGps: () -> Unit
    ) {
        if (lat != null && lng != null) {
            gpsCoordinator.startRouteTo(
                com.driveos.feature.gps.domain.routing.PlaceSearchResult(
                    displayName = label,
                    subtitle = address.ifBlank { label },
                    lat = lat,
                    lng = lng
                )
            )
            onOpenNativeGps()
            return
        }
        if (address.isBlank()) {
            onOpenNativeGps()
            return
        }
        onOpenNativeGps()
        viewModelScope.launch {
            val found = gpsCoordinator.searchAddress(address).getOrNull()?.firstOrNull()
            if (found != null) {
                gpsCoordinator.startRouteTo(
                    found.copy(
                        displayName = label,
                        subtitle = address
                    )
                )
            } else {
                showToast("Não foi possível localizar o endereço de $label.")
            }
        }
    }

    // Media actions
    fun togglePlayPause() = unifiedMedia.togglePlayPause()
    fun skipToNext() = unifiedMedia.skipNext()
    fun skipToPrevious() = unifiedMedia.skipPrevious()

    fun openCurrentMusicApp(onOpenNativeMusic: (MusicEntryScreen) -> Unit) {
        val current = mediaState.value
        val s = settings.value
        if (current.packageName == LauncherSettings.NATIVE_MUSIC_TOKEN ||
            (!current.isActive && s.defaultMusicSource == LauncherSettings.NATIVE_MUSIC_TOKEN)
        ) {
            onOpenNativeMusic(if (current.isActive) MusicEntryScreen.PLAYER else MusicEntryScreen.AUTO)
            return
        }

        val fallback = NotificationBridge.notificationMedia.value
        if (current.isFromNotificationFallback && fallback?.contentIntent != null) {
            if (runCatching { fallback.contentIntent.send() }.isSuccess) return
        }

        val pkg = current.packageName
            ?.takeIf { it.isNotBlank() && it != context.packageName }
            ?: s.lastMediaPackage?.takeIf { it.isNotBlank() && it != context.packageName }
            ?: s.defaultMusicSource.takeIf { it.isNotBlank() && it != context.packageName }
            ?: return

        if (pkg == LauncherSettings.NATIVE_MUSIC_TOKEN) {
            onOpenNativeMusic(MusicEntryScreen.AUTO)
            return
        }
        if (!appsRepo.launchPackage(pkg)) {
            openConfiguredDefaultMusicPlayer(
                attemptedPkg = pkg,
                onOpenNativeMusic = onOpenNativeMusic
            )
        }
    }

    fun playIdleMusicApp(sourceKey: String, onOpenNativeMusic: (MusicEntryScreen) -> Unit) {
        if (sourceKey == LauncherSettings.NATIVE_MUSIC_TOKEN) {
            viewModelScope.launch {
                val started = musicCoordinator.resumeLastOrStart()
                if (!started) {
                    onOpenNativeMusic(MusicEntryScreen.AUTO)
                }
            }
            return
        }
        mediaController.playIdleApp(sourceKey) { pkg ->
            if (!appsRepo.launchPackage(pkg)) {
                openConfiguredDefaultMusicPlayer(
                    attemptedPkg = pkg,
                    onOpenNativeMusic = onOpenNativeMusic
                )
            }
        }
    }

    private fun openConfiguredDefaultMusicPlayer(
        attemptedPkg: String?,
        onOpenNativeMusic: (MusicEntryScreen) -> Unit
    ) {
        val defaultSource = settings.value.defaultMusicSource
            .takeIf { it.isNotBlank() && it != context.packageName }
            ?: LauncherSettings.NATIVE_MUSIC_TOKEN

        if (defaultSource == LauncherSettings.NATIVE_MUSIC_TOKEN) {
            onOpenNativeMusic(MusicEntryScreen.AUTO)
            return
        }
        if (defaultSource != attemptedPkg && appsRepo.launchPackage(defaultSource)) {
            return
        }
        showToast("Não foi possível abrir o app de música")
    }

    // Apps & Favorites actions
    fun launchApp(componentName: String) {
        if (!appsRepo.launchComponent(componentName)) {
            showToast("Não foi possível abrir o aplicativo")
        }
    }

    fun setFavoriteSlot(slot: Int, componentName: String?) {
        val gpsEnabled = effectiveNativeGpsEnabled.value
        viewModelScope.launch { settingsRepo.setFavoriteSlot(slot, componentName, gpsEnabled) }
    }

    fun moveFavoriteSlot(fromSlot: Int, toSlot: Int) {
        val gpsEnabled = effectiveNativeGpsEnabled.value
        viewModelScope.launch { settingsRepo.moveFavoriteSlot(fromSlot, toSlot, gpsEnabled) }
    }

    fun setHiddenApps(hidden: Set<String>) {
        viewModelScope.launch { settingsRepo.setHiddenApps(hidden) }
    }

    fun setDrawerCustomOrder(order: List<String>) {
        viewModelScope.launch { settingsRepo.setDrawerCustomOrder(order) }
    }

    fun resetDrawerOrder() {
        viewModelScope.launch {
            settingsRepo.setDrawerCustomOrder(emptyList())
            showToast("Ordem alfabética restaurada")
        }
    }

    fun setDrawerIconSize(size: DrawerIconSize) {
        viewModelScope.launch { settingsRepo.setDrawerIconSize(size) }
    }

    // Appearance & Theme actions
    fun setUseAlbumAccentColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setUseAlbumAccentColor(enabled) }
    }

    fun setFixedAccentColorHex(colorHex: Long) {
        viewModelScope.launch { settingsRepo.setFixedAccentColorHex(colorHex) }
    }

    fun setFontPreset(preset: FontPreset) {
        viewModelScope.launch { settingsRepo.setFontPreset(preset) }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            val path = fileStorage.importCustomFont(uri)
            if (path != null) {
                settingsRepo.setCustomFontPath(path)
                showToast("Fonte importada com sucesso")
            } else {
                showToast("Arquivo de fonte inválido (.ttf / .otf)")
            }
        }
    }

    fun setReadingScale(scale: ReadingScale) {
        viewModelScope.launch { settingsRepo.setReadingScale(scale) }
    }

    fun setThemeId(themeId: String) {
        viewModelScope.launch { settingsRepo.setThemeId(themeId) }
    }

    fun setBmwAccentPreset(preset: BmwAccentPreset) {
        viewModelScope.launch { settingsRepo.setBmwAccentPreset(preset) }
    }

    fun setBmwClockCardMode(mode: BmwClockCardMode) {
        viewModelScope.launch { settingsRepo.setBmwClockCardMode(mode) }
    }

    fun setBmwVehicleSlot(slotIndex: Int, metric: BmwVehicleMetric) {
        viewModelScope.launch { settingsRepo.setBmwVehicleSlot(slotIndex, metric) }
    }

    fun setPioneerMenuSlots(slots: List<String>) {
        viewModelScope.launch { settingsRepo.setPioneerMenuSlots(slots) }
    }

    fun setThemeColorMode(mode: ThemeColorMode) {
        viewModelScope.launch { settingsRepo.setThemeColorMode(mode) }
    }

    fun setHomeDisplayMode(mode: HomeDisplayMode) {
        viewModelScope.launch { settingsRepo.setHomeDisplayMode(mode) }
    }

    fun setSwapHomeSides(swap: Boolean) {
        viewModelScope.launch { settingsRepo.setSwapHomeSides(swap) }
    }

    fun setPrimaryCardSlot(slot: PrimaryCardSlot) {
        viewModelScope.launch { settingsRepo.setPrimaryCardSlot(slot) }
    }

    fun setUseOemIcons(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setUseOemIcons(enabled) }
    }

    private val audioManager = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    private val _isMediaMuted = MutableStateFlow(audioManager.isStreamMute(android.media.AudioManager.STREAM_MUSIC))
    val isMediaMuted: StateFlow<Boolean> = _isMediaMuted.asStateFlow()

    fun adjustMediaVolume(direction: Int) {
        runCatching {
            audioManager.adjustStreamVolume(
                android.media.AudioManager.STREAM_MUSIC,
                direction,
                android.media.AudioManager.FLAG_SHOW_UI
            )
            _isMediaMuted.value = audioManager.isStreamMute(android.media.AudioManager.STREAM_MUSIC)
        }
    }

    fun toggleMediaMute() {
        runCatching {
            audioManager.adjustStreamVolume(
                android.media.AudioManager.STREAM_MUSIC,
                android.media.AudioManager.ADJUST_TOGGLE_MUTE,
                android.media.AudioManager.FLAG_SHOW_UI
            )
            _isMediaMuted.value = audioManager.isStreamMute(android.media.AudioManager.STREAM_MUSIC)
        }
    }

    fun setUseAudioControlsOnHome(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setUseAudioControlsOnHome(enabled) }
    }

    fun setSecondaryTopSlot(slot: SecondaryTopSlot) {
        viewModelScope.launch { settingsRepo.setSecondaryTopSlot(slot) }
    }

    fun setSecondaryBottomSlot(slot: SecondaryBottomSlot) {
        viewModelScope.launch { settingsRepo.setSecondaryBottomSlot(slot) }
    }

    fun setClockFormat(format: ClockFormat) {
        viewModelScope.launch { settingsRepo.setClockFormat(format) }
    }

    fun setClockAlignment(alignment: ClockAlignment) {
        viewModelScope.launch { settingsRepo.setClockAlignment(alignment) }
    }

    fun setClockSize(size: ClockSize) {
        viewModelScope.launch { settingsRepo.setClockSize(size) }
    }

    fun setFullscreenMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setFullscreenMode(enabled) }
    }

    // Unified Vehicle Profile — Visual
    fun setWelcomeEnabled(enabled: Boolean) {
        viewModelScope.launch { vehicleProfileRepo.updateVisual(welcomeEnabled = enabled) }
    }

    fun setVehicleReturnDelaySeconds(seconds: Int) {
        viewModelScope.launch { vehicleProfileRepo.setVehicleReturnDelaySeconds(seconds) }
    }

    fun setVehicleName(name: String) {
        viewModelScope.launch {
            vehicleProfileRepo.updateVisual(name = name)
            showToast("Nome do veículo salvo ✓")
        }
    }

    fun importVehicleImage(uri: Uri) {
        viewModelScope.launch {
            val path = fileStorage.importVehicleImage(uri)
            if (path != null) {
                vehicleProfileRepo.updateVisual(
                    vehicleImagePath = path,
                    hideDefaultVehicleImage = false
                )
                showToast("Imagem do veículo atualizada ✓")
            } else {
                showToast("Não foi possível importar a imagem")
            }
        }
    }

    fun removeVehicleImage() {
        viewModelScope.launch {
            fileStorage.removeVehicleImage()
            vehicleProfileRepo.updateVisual(
                clearVehicleImage = true,
                hideDefaultVehicleImage = true
            )
            showToast("Imagem do veículo removida")
        }
    }

    fun restoreDefaultVehicleImage() {
        viewModelScope.launch {
            fileStorage.removeVehicleImage()
            vehicleProfileRepo.updateVisual(
                clearVehicleImage = true,
                hideDefaultVehicleImage = false
            )
            showToast("Foto padrão restaurada ✓")
        }
    }

    fun importBrandLogo(uri: Uri) {
        viewModelScope.launch {
            val path = fileStorage.importBrandLogoImage(uri)
            if (path != null) {
                vehicleProfileRepo.updateVisual(brandLogoPath = path)
                showToast("Logo da marca salvo ✓")
            } else {
                showToast("Não foi possível importar o logo")
            }
        }
    }

    fun removeBrandLogo() {
        viewModelScope.launch {
            fileStorage.removeBrandLogoImage()
            vehicleProfileRepo.updateVisual(clearBrandLogo = true)
            showToast("Logo removido")
        }
    }

    // Unified Vehicle Profile — Mechanical / OBD Flex
    fun updateVehicleMechanical(
        displacementLiters: Double? = null,
        fuelType: FuelType? = null,
        fuelCalibrationPercent: Int? = null,
        volumetricEfficiency: Double? = null,
        coolantWarningC: Int? = null,
        coolantCriticalC: Int? = null,
        coldEngineRpmLimit: Int? = null,
        redlineRpm: Int? = null,
        tankCapacityLiters: Double? = null
    ) {
        viewModelScope.launch {
            vehicleProfileRepo.updateMechanical(
                displacementLiters = displacementLiters,
                tankCapacityLiters = tankCapacityLiters,
                fuelType = fuelType,
                fuelCalibrationPercent = fuelCalibrationPercent,
                volumetricEfficiency = volumetricEfficiency,
                coolantWarningC = coolantWarningC,
                coolantCriticalC = coolantCriticalC,
                coldEngineRpmLimit = coldEngineRpmLimit,
                redlineRpm = redlineRpm
            )
        }
    }

    // Navigation & Driving Mode actions
    fun setDrivingModeBlockPopups(enabled: Boolean) {
        if (enabled && !drivingMode.hasPolicyAccess()) {
            showToast("Autorize 'Não Perturbe' para bloquear pop-ups")
            drivingMode.openPolicyAccessSettings()
            return
        }
        viewModelScope.launch { settingsRepo.setDrivingModeBlockPopups(enabled) }
        drivingMode.applyDrivingMode(enabled)
        showToast(if (enabled) "Modo Direção ativado ✓" else "Modo Direção desativado")
    }

    fun openMapsNotificationSettings() {
        drivingMode.openGoogleMapsNotificationSettings()
    }

    fun setDefaultNavPackage(packageName: String) {
        viewModelScope.launch { settingsRepo.setDefaultNavPackage(packageName) }
    }

    fun saveHomeAddress(address: String) {
        viewModelScope.launch {
            settingsRepo.setHomeDestination(address, null, null)
            showToast("Endereço de Casa salvo ✓")
            _homeSavedFeedback.value = true
            delay(2000L)
            _homeSavedFeedback.value = false
        }
    }

    fun saveWorkAddress(address: String) {
        viewModelScope.launch {
            settingsRepo.setWorkDestination(address, null, null)
            showToast("Endereço de Trabalho salvo ✓")
            _workSavedFeedback.value = true
            delay(2000L)
            _workSavedFeedback.value = false
        }
    }

    fun useCurrentLocationForHome() {
        if (!SpeedometerTracker.hasLocationPermission(context)) {
            showToast("Conceda a permissão de Localização (GPS) primeiro")
            return
        }
        if (!speedometer.isAnyLocationProviderEnabled()) {
            showToast("Ative o GPS da multimídia para obter o local atual")
            return
        }
        if (_isFetchingHomeLocation.value) return
        viewModelScope.launch {
            _isFetchingHomeLocation.value = true
            val loc = speedometer.fetchFreshLocation()
            _isFetchingHomeLocation.value = false
            if (loc == null) {
                showToast("Não foi possível obter o sinal GPS agora")
            } else {
                val label = String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)
                settingsRepo.setHomeDestination(label, loc.latitude, loc.longitude)
                showToast("Localização atual salva em Casa ✓")
                _homeSavedFeedback.value = true
                delay(2000L)
                _homeSavedFeedback.value = false
            }
        }
    }

    fun useCurrentLocationForWork() {
        if (!SpeedometerTracker.hasLocationPermission(context)) {
            showToast("Conceda a permissão de Localização (GPS) primeiro")
            return
        }
        if (!speedometer.isAnyLocationProviderEnabled()) {
            showToast("Ative o GPS da multimídia para obter o local atual")
            return
        }
        if (_isFetchingWorkLocation.value) return
        viewModelScope.launch {
            _isFetchingWorkLocation.value = true
            val loc = speedometer.fetchFreshLocation()
            _isFetchingWorkLocation.value = false
            if (loc == null) {
                showToast("Não foi possível obter o sinal GPS agora")
            } else {
                val label = String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)
                settingsRepo.setWorkDestination(label, loc.latitude, loc.longitude)
                showToast("Localização atual salva em Trabalho ✓")
                _workSavedFeedback.value = true
                delay(2000L)
                _workSavedFeedback.value = false
            }
        }
    }

    // Music settings
    fun setDefaultMusicSource(source: String) {
        viewModelScope.launch {
            val normalized = source.ifBlank { LauncherSettings.NATIVE_MUSIC_TOKEN }
            settingsRepo.setDefaultMusicSource(normalized)
            NotificationBridge.preferredMusicPackage = normalized.takeUnless {
                it == LauncherSettings.NATIVE_MUSIC_TOKEN || it == context.packageName
            }
            mediaController.refreshSessions()
            showToast("Fonte de música padrão atualizada ✓")
        }
    }

    fun importFallbackCover(uri: Uri) {
        viewModelScope.launch {
            val path = fileStorage.importFallbackCoverImage(uri)
            if (path != null) {
                settingsRepo.setCustomFallbackCoverPath(path)
                showToast("Capa padrão atualizada ✓")
            } else {
                showToast("Não foi possível importar a imagem")
            }
        }
    }

    fun removeFallbackCover() {
        viewModelScope.launch {
            fileStorage.removeFallbackCoverImage()
            settingsRepo.setCustomFallbackCoverPath(null)
            showToast("Capa padrão restaurada")
        }
    }

    fun setWelcomeAnimationStyle(style: WelcomeAnimationStyle) {
        viewModelScope.launch { settingsRepo.setWelcomeAnimationStyle(style) }
    }

    fun setDefaultMediaCoverStyle(style: DefaultMediaCoverStyle) {
        viewModelScope.launch { settingsRepo.setDefaultMediaCoverStyle(style) }
    }

    fun setVwPlayFontScale(scale: FontScalePreset) {
        viewModelScope.launch { settingsRepo.setVwPlayFontScale(scale) }
    }

    fun setPlayerFontScale(scale: FontScalePreset) {
        viewModelScope.launch { settingsRepo.setPlayerFontScale(scale) }
    }

    fun setTelemetryConsentEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setTelemetryConsentEnabled(enabled)
            if (enabled) {
                telemetrySentThisSession = true
                DeviceTelemetryReporter.sendIfConfigured(
                    specs = hardwareSpecsPreview,
                    endpointUrl = BuildConfig.TELEMETRY_API_URL,
                    apiKey = BuildConfig.LICENSE_API_KEY
                )
                showToast("Envio de dados técnicos ativado ✓")
            } else {
                showToast("Envio de dados técnicos desativado")
            }
        }
    }

    fun openLauncherChooser() {
        val homeSettings = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(homeSettings) }.isSuccess) return
        val chooser = Intent.createChooser(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            "Escolher Launcher Padrão"
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(chooser) }.isFailure) {
            openHomeSettings()
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboardingCompleted(true) }
    }

    fun clearDiagnosticLogs() {
        NotificationBridge.clearDiagnostics()
    }

    fun copyToClipboard(label: String, text: String, toastMessage: String) {
        runCatching {
            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
            showToast(toastMessage)
        }.onFailure {
            showToast("Não foi possível copiar")
        }
    }

    // Licensing (Option 1 — Free vs PRO)
    fun activateLicense(rawKey: String, onResult: (LicenseActivationResult) -> Unit) {
        viewModelScope.launch {
            val result = licenseRepo.activateKey(rawKey)
            if (result is LicenseActivationResult.Activated) {
                showToast("Licença ${result.state.badgeLabel} ativada ✓")
            }
            onResult(result)
        }
    }

    fun deactivateLicense() {
        viewModelScope.launch {
            licenseRepo.deactivateLicense()
            showToast("Licença desativada neste aparelho")
        }
    }

    // Backup & Restore (PRO)
    fun exportBackupToUri(uri: Uri, onResult: (Result<String>) -> Unit) {
        if (!licenseState.value.isPro) {
            onResult(Result.failure(IllegalStateException("Recurso exclusivo da versão PRO.")))
            return
        }
        viewModelScope.launch {
            val res = backupManager.exportToUri(uri)
            res.onSuccess { showToast(it) }.onFailure { showToast(it.message ?: "Erro ao exportar backup") }
            onResult(res)
        }
    }

    fun importBackupFromUri(uri: Uri, onResult: (Result<String>) -> Unit) {
        if (!licenseState.value.isPro) {
            onResult(Result.failure(IllegalStateException("Recurso exclusivo da versão PRO.")))
            return
        }
        viewModelScope.launch {
            val res = backupManager.importFromUri(uri)
            res.onSuccess { showToast(it) }.onFailure { showToast(it.message ?: "Erro ao restaurar backup") }
            onResult(res)
        }
    }

    fun exportBackupToDefaultFolder(onResult: (Result<String>) -> Unit) {
        if (!licenseState.value.isPro) {
            onResult(Result.failure(IllegalStateException("Recurso exclusivo da versão PRO.")))
            return
        }
        viewModelScope.launch {
            val res = backupManager.exportToDefaultFolder()
            res.onSuccess { showToast("Backup salvo em Download/DriveOS ✓") }
                .onFailure { showToast(it.message ?: "Erro ao salvar backup") }
            onResult(res)
        }
    }

    fun importBackupFromDefaultFolder(onResult: (Result<String>) -> Unit) {
        if (!licenseState.value.isPro) {
            onResult(Result.failure(IllegalStateException("Recurso exclusivo da versão PRO.")))
            return
        }
        viewModelScope.launch {
            val res = backupManager.importFromDefaultFolder()
            res.onSuccess { showToast("Backup restaurado ✓") }
                .onFailure { showToast(it.message ?: "Erro ao restaurar backup") }
            onResult(res)
        }
    }

    fun sendBugReportEmail(): Boolean {
        val body = buildString {
            appendLine("Olá! Gostaria de reportar um bug ou sugerir uma melhoria no DriveOS Launcher:")
            appendLine()
            appendLine("[Descreva aqui o que aconteceu ou sua sugestão]")
            appendLine()
            appendLine("---")
            appendLine("Versão do app: 1.0.0")
            appendLine("Aparelho: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        }
        val mailtoIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:suporteprontobot@gmail.com")
            putExtra(Intent.EXTRA_EMAIL, arrayOf("suporteprontobot@gmail.com"))
            putExtra(Intent.EXTRA_SUBJECT, "Feedback / Bug — DriveOS Launcher v1.0.0")
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(mailtoIntent) }.isSuccess) {
            return true
        }
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_EMAIL, arrayOf("suporteprontobot@gmail.com"))
            putExtra(Intent.EXTRA_SUBJECT, "Feedback / Bug — DriveOS Launcher v1.0.0")
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    // Safe system intents
    fun openNotificationListenerSettings() {
        launchSystemSettings(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            "Abra Configurações → Apps → Acesso especial → Acesso a notificações"
        )
    }

    fun openHomeSettings() {
        launchSystemSettings(
            Intent(Settings.ACTION_HOME_SETTINGS),
            "Abra Configurações → Apps padrão → App de início"
        )
    }

    fun openOverlaySettings() {
        PermissionHelper.openOverlaySettings(context)
    }

    private fun launchSystemSettings(intent: Intent, fallbackHint: String) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isFailure) {
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(fallback) }
            showToast(fallbackHint)
        }
    }

    companion object {
        fun requiredAudioPermission(): String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
    }
}
