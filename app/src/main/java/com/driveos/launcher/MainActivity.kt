package com.driveos.launcher

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.driveos.core.telemetry.DriveOsDeepLink
import com.driveos.core.ui.components.GlobalAlertBannerStrip
import com.driveos.core.ui.components.LocalDefaultMediaCoverStyle
import com.driveos.core.ui.components.OemToastBanner
import com.driveos.core.ui.theme.DriveOsTheme
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.core.ui.theme.ThemeColorMode
import com.driveos.feature.gps.coordinator.GpsFeatureCoordinator
import com.driveos.feature.gps.ui.GpsFullscreenScreen
import com.driveos.feature.gps.ui.MonochromeMapSurface
import com.driveos.feature.music.ui.MusicEntryScreen
import com.driveos.feature.music.ui.MusicFeatureScreen
import com.driveos.feature.obd.ui.ObdPageScreen
import com.driveos.feature.obd.ui.ObdSubTab
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.ui.drawer.AppDrawerScreen
import com.driveos.launcher.ui.home.HomePagerScreen
import com.driveos.launcher.ui.settings.SettingsScreen
import com.driveos.launcher.ui.welcome.WelcomeSplashOverlay
import com.driveos.launcher.viewmodel.LauncherViewModel
import com.driveos.launcher.viewmodel.SettingsTab
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

private sealed interface ScreenRoute {
    data object Home : ScreenRoute
    data object Gps : ScreenRoute
    data class Music(val entryScreen: MusicEntryScreen = MusicEntryScreen.AUTO) : ScreenRoute
    data class Drawer(val selectingSlot: Int? = null) : ScreenRoute
    data class Settings(val initialTab: SettingsTab = SettingsTab.APPEARANCE) : ScreenRoute
}

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val driveOsApp: DriveOsApplication get() = application as DriveOsApplication

    private val pendingDeepLink = MutableStateFlow<DriveOsDeepLink?>(null)
    private var currentFullscreen = true
    private var currentIsDark = true
    private var screenOnReceiverRegistered = false

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == Intent.ACTION_SCREEN_ON || action == Intent.ACTION_USER_PRESENT) {
                if (viewModel.licenseState.value.isPro) {
                    driveOsApp.obdCoordinator.onScreenWakeOrResume()
                }
                viewModel.onDeviceBootOrWake()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applySystemBars(fullscreen = true, isDark = true)
        registerScreenOnReceiver()
        consumeIntent(intent, isFromNewIntent = false)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val vehicleProfile by viewModel.vehicleProfile.collectAsStateWithLifecycle()
            val obdHomeTelemetry by viewModel.obdHomeTelemetry.collectAsStateWithLifecycle()
            val gpsHomeTelemetry by viewModel.gpsHomeTelemetry.collectAsStateWithLifecycle()
            val licenseState by viewModel.licenseState.collectAsStateWithLifecycle()
            val showObdOnHome by viewModel.effectiveShowObdOnHome.collectAsStateWithLifecycle()
            val latestGpsLocation by viewModel.gpsCoordinator.latestLocation.collectAsStateWithLifecycle()
            val effectiveNativeGpsEnabled by viewModel.effectiveNativeGpsEnabled.collectAsStateWithLifecycle()
            val homeThemeData by viewModel.homeThemeData.collectAsStateWithLifecycle()
            val navigationState by viewModel.navigationState.collectAsStateWithLifecycle()
            val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
            val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
            val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
            val permissions by viewModel.permissions.collectAsStateWithLifecycle()
            val obdPermissions by viewModel.obdPermissions.collectAsStateWithLifecycle()
            val hasDndAccess by viewModel.hasDndAccess.collectAsStateWithLifecycle()
            val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
            val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
            val isFetchingHomeLocation by viewModel.isFetchingHomeLocation.collectAsStateWithLifecycle()
            val isFetchingWorkLocation by viewModel.isFetchingWorkLocation.collectAsStateWithLifecycle()
            val homeSavedFeedback by viewModel.homeSavedFeedback.collectAsStateWithLifecycle()
            val workSavedFeedback by viewModel.workSavedFeedback.collectAsStateWithLifecycle()
            val isMediaMuted by viewModel.isMediaMuted.collectAsStateWithLifecycle()
            val incomingDeepLink by pendingDeepLink.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDark = when (settings.themeColorMode) {
                ThemeColorMode.DARK -> true
                ThemeColorMode.LIGHT -> false
                ThemeColorMode.AUTO -> systemDark
            }

            LaunchedEffect(settings.fullscreenMode, isDark) {
                currentFullscreen = settings.fullscreenMode
                currentIsDark = isDark
                applySystemBars(fullscreen = settings.fullscreenMode, isDark = isDark)
            }

            LaunchedEffect(Unit) {
                viewModel.triggerColdLaunchWakeIfNeeded()
            }

            LaunchedEffect(toastMessage) {
                if (toastMessage != null) {
                    delay(2600L)
                    viewModel.clearToast()
                }
            }

            var splashDismissed by remember { mutableStateOf(false) }

            val locationLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.refreshPermissions()
                viewModel.onResume()
            }

            val audioLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) {
                viewModel.refreshPermissions()
            }

            val bluetoothLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                viewModel.refreshPermissions()
                if (!granted) {
                    viewModel.showToast("Permissão Bluetooth negada")
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) {
                viewModel.refreshPermissions()
            }

            val requestLocation: () -> Unit = {
                locationLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }

            val requestAudio: () -> Unit = {
                audioLauncher.launch(LauncherViewModel.requiredAudioPermission())
            }

            val requestBluetooth: () -> Unit = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bluetoothLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                } else {
                    viewModel.refreshPermissions()
                }
            }

            val requestNotificationPermission: () -> Unit = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.refreshPermissions()
                }
            }

            val resolvedAccent = remember(
                settings.useAlbumAccentColor,
                settings.fixedAccentColorHex,
                mediaState.isActive,
                mediaState.accentColor
            ) {
                val dynamicInt = if (settings.useAlbumAccentColor && mediaState.isActive) {
                    mediaState.accentColor
                } else {
                    null
                }
                if (dynamicInt != null) Color(dynamicInt) else Color(settings.fixedAccentColorHex)
            }

            val idleMusicApp = remember(
                settings.lastMediaPackage,
                settings.defaultMusicSource,
                installedApps
            ) {
                val targetSource = settings.defaultMusicSource
                if (targetSource == LauncherSettings.NATIVE_MUSIC_TOKEN) {
                    null
                } else {
                    val pkg = targetSource.ifBlank { settings.lastMediaPackage ?: return@remember null }
                    installedApps.firstOrNull { it.packageName == pkg }
                }
            }

            var currentRoute by remember { mutableStateOf<ScreenRoute>(ScreenRoute.Home) }
            var settingsReturnRoute by remember { mutableStateOf<ScreenRoute>(ScreenRoute.Home) }
            val homePageCount = if (showObdOnHome) HOME_PAGE_COUNT else 2
            val homeDashboardPage = if (showObdOnHome) HOME_DASHBOARD_PAGE else 0
            val pagerState = rememberPagerState(initialPage = homeDashboardPage, pageCount = { homePageCount })
            var pendingHomePage by remember { mutableStateOf<Int?>(null) }
            var requestedObdTab by remember { mutableStateOf<ObdSubTab?>(null) }

            LaunchedEffect(showObdOnHome) {
                if (pendingHomePage == null) {
                    // Wait one frame so HorizontalPager is attached with the updated pageCount
                    withFrameNanos { }
                    if (pagerState.currentPage != homeDashboardPage) {
                        pagerState.scrollToPage(homeDashboardPage)
                    }
                }
            }

            val openSettings: (SettingsTab, ScreenRoute) -> Unit = { tab, returnTo ->
                settingsReturnRoute = returnTo
                currentRoute = ScreenRoute.Settings(initialTab = tab)
            }

            val navigateToObd: (ObdSubTab) -> Unit = { subTab ->
                splashDismissed = true
                if (showObdOnHome) {
                    requestedObdTab = subTab
                    pendingHomePage = HOME_OBD_PAGE
                    currentRoute = ScreenRoute.Home
                } else {
                    openSettings(SettingsTab.OBD, ScreenRoute.Home)
                }
            }

            LaunchedEffect(incomingDeepLink) {
                val target = incomingDeepLink ?: return@LaunchedEffect
                splashDismissed = true
                when (target) {
                    DriveOsDeepLink.HOME -> {
                        pendingHomePage = homeDashboardPage
                        currentRoute = ScreenRoute.Home
                    }
                    DriveOsDeepLink.OBD_DASHBOARD -> navigateToObd(ObdSubTab.DASHBOARD)
                    DriveOsDeepLink.OBD_DIAGNOSTICS -> navigateToObd(ObdSubTab.DIAGNOSTICS)
                    DriveOsDeepLink.MUSIC_PLAYER -> currentRoute = ScreenRoute.Music(MusicEntryScreen.PLAYER)
                    DriveOsDeepLink.MUSIC_LIBRARY -> currentRoute = ScreenRoute.Music(MusicEntryScreen.LIBRARY)
                    DriveOsDeepLink.GPS -> {
                        if (licenseState.isPro) {
                            currentRoute = ScreenRoute.Gps
                        } else {
                            openSettings(SettingsTab.GPS, ScreenRoute.Home)
                        }
                    }
                }
                pendingDeepLink.value = null
            }

            // Apply pending pager jumps once HomePagerScreen is composed on ScreenRoute.Home
            LaunchedEffect(currentRoute, pendingHomePage) {
                val targetPage = pendingHomePage
                if (currentRoute == ScreenRoute.Home && targetPage != null) {
                    if (pagerState.currentPage != targetPage) {
                        pagerState.animateScrollToPage(targetPage)
                    }
                    pendingHomePage = null
                }
            }

            DriveOsTheme(
                colorMode = settings.themeColorMode,
                accentColor = resolvedAccent,
                fontPreset = settings.fontPreset,
                customFontPath = settings.customFontPath,
                readingScale = settings.readingScale
            ) {
                CompositionLocalProvider(
                    LocalDefaultMediaCoverStyle provides settings.defaultMediaCoverStyle.id
                ) {
                val palette = LocalDriveOsTheme.current.palette
                val obdAlert = if (licenseState.isPro) obdHomeTelemetry.activeAlerts.firstOrNull() else null
                val radarAlert = if (licenseState.isPro) gpsHomeTelemetry.activeRadar else null
                val obdCritical = obdAlert?.takeIf { it.isCritical }
                val radarOverspeed = radarAlert?.takeIf { it.isOverspeeding }
                val bannerKey = when {
                    obdCritical != null -> "obd_crit"
                    radarOverspeed != null -> "radar_crit"
                    radarAlert != null -> "radar_warn"
                    obdAlert != null -> "obd_warn"
                    else -> null
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                                targetState = currentRoute,
                                modifier = Modifier.fillMaxSize(),
                                transitionSpec = {
                                    if (targetState == ScreenRoute.Home) {
                                        (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { -it / 12 }) togetherWith
                                            (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { it / 12 })
                                    } else {
                                        (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 12 }) togetherWith
                                            (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 12 })
                                    }
                                },
                                label = "screen_transition"
                            ) { route ->
                                when (route) {
                                    ScreenRoute.Home -> HomePagerScreen(
                                        pagerState = pagerState,
                                        settings = settings,
                                        homeThemeData = homeThemeData,
                                        navigationState = navigationState,
                                        mediaState = mediaState,
                                        idleMusicApp = idleMusicApp,
                                        systemStatus = systemStatus,
                                        hasMissingPermission = permissions.hasAnyMissing,
                                        installedApps = installedApps,
                                        obdPageContent = { isVisible ->
                                            ObdPageScreen(
                                                isVisible = isVisible,
                                                requestedTab = requestedObdTab,
                                                onConsumeRequestedTab = { requestedObdTab = null },
                                                onOpenObdSettings = {
                                                    openSettings(SettingsTab.OBD, ScreenRoute.Home)
                                                },
                                                tripMapContent = { slot ->
                                                    val dateFmt = remember {
                                                        java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault())
                                                    }
                                                    val tripOptions = remember(slot.tripState, slot.tripHistory) {
                                                        buildList {
                                                            val cur = slot.tripState
                                                            add(
                                                                com.driveos.feature.gps.ui.TripMapOption(
                                                                    id = null,
                                                                    title = "Viagem Atual",
                                                                    distanceLabel = String.format(java.util.Locale.US, "%.1f km", cur.distanceKm).replace('.', ','),
                                                                    durationLabel = formatTripDurationShort(cur.elapsedSeconds),
                                                                    speedLabel = "${cur.averageSpeedKmh.toInt()} / ${cur.maxSpeedKmh.toInt()} km/h",
                                                                    fuelLabel = cur.averageKmPerL?.let {
                                                                        String.format(java.util.Locale.US, "%.1f km/L", it).replace('.', ',')
                                                                    } ?: "--"
                                                                )
                                                            )
                                                            slot.tripHistory.forEach { h ->
                                                                add(
                                                                    com.driveos.feature.gps.ui.TripMapOption(
                                                                        id = h.id,
                                                                        title = dateFmt.format(java.util.Date(h.endedAtEpochMs)),
                                                                        distanceLabel = String.format(java.util.Locale.US, "%.1f km", h.distanceKm).replace('.', ','),
                                                                        durationLabel = formatTripDurationShort(h.elapsedSeconds),
                                                                        speedLabel = "${h.averageSpeedKmh.toInt()} / ${h.maxSpeedKmh.toInt()} km/h",
                                                                        fuelLabel = h.averageKmPerL?.let {
                                                                            String.format(java.util.Locale.US, "%.1f km/L", it).replace('.', ',')
                                                                        } ?: "--"
                                                                    )
                                                                )
                                                            }
                                                        }
                                                    }
                                                    val activePoints = remember(slot.selectedTripId, slot.currentTripTrack) {
                                                        val id = slot.selectedTripId
                                                        if (id == null) slot.currentTripTrack else slot.loadArchivedTrack(id)
                                                    }
                                                    com.driveos.feature.gps.ui.TripSpeedMapContent(
                                                        isVisible = slot.isVisible && currentRoute == ScreenRoute.Home,
                                                        tripOptions = tripOptions,
                                                        selectedTripId = slot.selectedTripId,
                                                        points = activePoints,
                                                        onSelectTrip = slot.onSelectTrip,
                                                        onBackToDashboard = slot.onBackToDashboard
                                                    )
                                                }
                                            )
                                        },
                                        onOpenActiveNav = viewModel::openActiveNavApp,
                                        onHomeClick = {
                                            viewModel.navigateHome(
                                                onMissingAddress = {
                                                    openSettings(SettingsTab.GPS, ScreenRoute.Home)
                                                },
                                                onOpenNativeGps = {
                                                    currentRoute = ScreenRoute.Gps
                                                }
                                            )
                                        },
                                        onWorkClick = {
                                            viewModel.navigateWork(
                                                onMissingAddress = {
                                                    openSettings(SettingsTab.GPS, ScreenRoute.Home)
                                                },
                                                onOpenNativeGps = {
                                                    currentRoute = ScreenRoute.Gps
                                                }
                                            )
                                        },
                                        onOpenMapClick = viewModel::openDefaultMap,
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onPrevious = viewModel::skipToPrevious,
                                        onNext = viewModel::skipToNext,
                                        onOpenMusicApp = {
                                            viewModel.openCurrentMusicApp(
                                                onOpenNativeMusic = { entry ->
                                                    currentRoute = ScreenRoute.Music(entry)
                                                }
                                            )
                                        },
                                        onPlayIdleApp = { sourceKey ->
                                            viewModel.playIdleMusicApp(
                                                sourceKey = sourceKey,
                                                onOpenNativeMusic = { entry ->
                                                    currentRoute = ScreenRoute.Music(entry)
                                                }
                                            )
                                        },
                                        onLaunchApp = viewModel::launchApp,
                                        onOpenNativeMusic = {
                                            currentRoute = ScreenRoute.Music(MusicEntryScreen.AUTO)
                                        },
                                        onPickFavoriteSlot = { slot ->
                                            currentRoute = ScreenRoute.Drawer(selectingSlot = slot)
                                        },
                                        onMoveFavoriteSlot = viewModel::moveFavoriteSlot,
                                        onRemoveFavoriteSlot = { slot ->
                                            viewModel.setFavoriteSlot(slot, null)
                                        },
                                        onOpenDrawer = {
                                            currentRoute = ScreenRoute.Drawer(selectingSlot = null)
                                        },
                                        onOpenSettings = {
                                            openSettings(SettingsTab.APPEARANCE, ScreenRoute.Home)
                                        },
                                        isMediaMuted = isMediaMuted,
                                        onVolumeDown = {
                                            viewModel.adjustMediaVolume(android.media.AudioManager.ADJUST_LOWER)
                                        },
                                        onToggleMute = viewModel::toggleMediaMute,
                                        onVolumeUp = {
                                            viewModel.adjustMediaVolume(android.media.AudioManager.ADJUST_RAISE)
                                        },
                                        nativeGpsEnabled = effectiveNativeGpsEnabled,
                                        nativeMapContent = { isActive, onCycleCardMode, onExpandFullscreen ->
                                            MonochromeMapSurface(
                                                coordinator = viewModel.gpsCoordinator,
                                                isCardMode = true,
                                                isActive = isActive && effectiveNativeGpsEnabled && currentRoute == ScreenRoute.Home,
                                                onCycleCardMode = onCycleCardMode,
                                                onExpandFullscreen = onExpandFullscreen
                                            )
                                        },
                                        onOpenNativeGps = {
                                            if (licenseState.isPro) {
                                                currentRoute = ScreenRoute.Gps
                                            } else {
                                                openSettings(SettingsTab.GPS, ScreenRoute.Home)
                                            }
                                        },
                                        showObdPage = showObdOnHome,
                                        isPro = licenseState.isPro,
                                        latestLocation = latestGpsLocation,
                                        onUpdatePioneerMenuSlots = viewModel::setPioneerMenuSlots
                                    )

                                    ScreenRoute.Gps -> {
                                        if (licenseState.isPro) {
                                            val homePlace = if (settings.homeLat != null && settings.homeLng != null) {
                                                com.driveos.feature.gps.domain.routing.PlaceSearchResult(
                                                    displayName = "Casa",
                                                    subtitle = settings.homeAddress.ifBlank { "Endereço salvo" },
                                                    lat = settings.homeLat!!,
                                                    lng = settings.homeLng!!
                                                )
                                            } else null
                                            val workPlace = if (settings.workLat != null && settings.workLng != null) {
                                                com.driveos.feature.gps.domain.routing.PlaceSearchResult(
                                                    displayName = "Trabalho",
                                                    subtitle = settings.workAddress.ifBlank { "Endereço salvo" },
                                                    lat = settings.workLat!!,
                                                    lng = settings.workLng!!
                                                )
                                            } else null
                                            GpsFullscreenScreen(
                                                coordinator = viewModel.gpsCoordinator,
                                                onBack = { currentRoute = ScreenRoute.Home },
                                                onOpenSettings = {
                                                    openSettings(SettingsTab.GPS, ScreenRoute.Gps)
                                                },
                                                homeDestination = homePlace,
                                                workDestination = workPlace
                                            )
                                        } else {
                                            LaunchedEffect(Unit) {
                                                openSettings(SettingsTab.GPS, ScreenRoute.Home)
                                            }
                                        }
                                    }

                                    is ScreenRoute.Music -> MusicFeatureScreen(
                                        entryScreen = route.entryScreen,
                                        playerFontScale = settings.playerFontScale.factor,
                                        onBackToLauncher = {
                                            currentRoute = ScreenRoute.Home
                                        },
                                        onOpenMusicSettings = {
                                            openSettings(SettingsTab.MUSIC, route)
                                        }
                                    )

                                    is ScreenRoute.Drawer -> AppDrawerScreen(
                                        allApps = installedApps,
                                        hiddenApps = settings.hiddenApps,
                                        customOrder = settings.drawerCustomOrder,
                                        iconSize = settings.drawerIconSize,
                                        useOemIcons = settings.useOemIcons,
                                        isSelectionMode = route.selectingSlot != null,
                                        onSelectApp = { app ->
                                            val slot = route.selectingSlot
                                            if (slot != null) {
                                                viewModel.setFavoriteSlot(slot, app.componentName)
                                                currentRoute = ScreenRoute.Home
                                            } else {
                                                viewModel.launchApp(app.componentName)
                                            }
                                        },
                                        onSaveHiddenApps = viewModel::setHiddenApps,
                                        onSaveCustomOrder = viewModel::setDrawerCustomOrder,
                                        onResetOrder = viewModel::resetDrawerOrder,
                                        onIconSizeChange = viewModel::setDrawerIconSize,
                                        onBack = { currentRoute = ScreenRoute.Home }
                                    )

                                    is ScreenRoute.Settings -> SettingsScreen(
                                        initialTab = route.initialTab,
                                        settings = settings,
                                        vehicleProfile = vehicleProfile,
                                        permissions = permissions,
                                        obdPermissions = obdPermissions,
                                        installedApps = installedApps,
                                        diagnosticLogs = diagnosticLogs,
                                        hasDndAccess = hasDndAccess,
                                        isFetchingHomeLocation = isFetchingHomeLocation,
                                        isFetchingWorkLocation = isFetchingWorkLocation,
                                        homeSavedFeedback = homeSavedFeedback,
                                        workSavedFeedback = workSavedFeedback,
                                        onBack = { currentRoute = settingsReturnRoute },
                                        onUseAlbumAccentChange = viewModel::setUseAlbumAccentColor,
                                        onFixedAccentChange = viewModel::setFixedAccentColorHex,
                                        onUseOemIconsChange = viewModel::setUseOemIcons,
                                        onFontPresetChange = viewModel::setFontPreset,
                                        onImportFont = viewModel::importCustomFont,
                                        onReadingScaleChange = viewModel::setReadingScale,
                                        onSwapHomeSidesChange = viewModel::setSwapHomeSides,
                                        onUseAudioControlsOnHomeChange = viewModel::setUseAudioControlsOnHome,
                                        onPrimaryCardSlotChange = viewModel::setPrimaryCardSlot,
                                        onSecondaryTopSlotChange = viewModel::setSecondaryTopSlot,
                                        onSecondaryBottomSlotChange = viewModel::setSecondaryBottomSlot,
                                        onClockFormatChange = viewModel::setClockFormat,
                                        onClockAlignmentChange = viewModel::setClockAlignment,
                                        onClockSizeChange = viewModel::setClockSize,
                                        onThemeChange = viewModel::setThemeId,
                                        onVwPlayFontScaleChange = viewModel::setVwPlayFontScale,
                                        onBmwAccentPresetChange = viewModel::setBmwAccentPreset,
                                        onBmwClockCardModeChange = viewModel::setBmwClockCardMode,
                                        onBmwVehicleSlotChange = viewModel::setBmwVehicleSlot,
                                        onThemeColorModeChange = viewModel::setThemeColorMode,
                                        onHomeDisplayModeChange = viewModel::setHomeDisplayMode,
                                        onFullscreenChange = viewModel::setFullscreenMode,
                                        onDefaultNavChange = viewModel::setDefaultNavPackage,
                                        onSaveHomeAddress = viewModel::saveHomeAddress,
                                        onSaveWorkAddress = viewModel::saveWorkAddress,
                                        onUseCurrentLocationHome = viewModel::useCurrentLocationForHome,
                                        onUseCurrentLocationWork = viewModel::useCurrentLocationForWork,
                                        onImportVehicleImage = viewModel::importVehicleImage,
                                        onRemoveVehicleImage = viewModel::removeVehicleImage,
                                        onRestoreDefaultVehicleImage = viewModel::restoreDefaultVehicleImage,
                                        onWelcomeEnabledChange = viewModel::setWelcomeEnabled,
                                        onWelcomeAnimationStyleChange = viewModel::setWelcomeAnimationStyle,
                                        onVehicleReturnDelayChange = viewModel::setVehicleReturnDelaySeconds,
                                        onVehicleNameChange = viewModel::setVehicleName,
                                        onImportBrandLogo = viewModel::importBrandLogo,
                                        onRemoveBrandLogo = viewModel::removeBrandLogo,
                                        onUpdateVehicleMechanical = viewModel::updateVehicleMechanical,
                                        onDrivingModeBlockPopupsChange = viewModel::setDrivingModeBlockPopups,
                                        onOpenMapsNotificationSettings = viewModel::openMapsNotificationSettings,
                                        onDefaultMusicSourceChange = viewModel::setDefaultMusicSource,
                                        onDefaultMediaCoverStyleChange = viewModel::setDefaultMediaCoverStyle,
                                        onPlayerFontScaleChange = viewModel::setPlayerFontScale,
                                        onRequestNotificationAccess = viewModel::openNotificationListenerSettings,
                                        onRequestLocationPermission = requestLocation,
                                        onRequestDefaultLauncher = viewModel::openHomeSettings,
                                        onOpenLauncherChooser = viewModel::openLauncherChooser,
                                        onRequestAudioPermission = requestAudio,
                                        onRequestBluetoothPermission = requestBluetooth,
                                        onRequestNotificationPermission = requestNotificationPermission,
                                        onOpenOverlaySettings = viewModel::openOverlaySettings,
                                        onObdFeedback = viewModel::showToast,
                                        onSendBugReportEmail = viewModel::sendBugReportEmail,
                                        onCopyText = viewModel::copyToClipboard,
                                        onClearDiagnostics = viewModel::clearDiagnosticLogs,
                                        gpsCoordinator = viewModel.gpsCoordinator,
                                        licenseState = licenseState,
                                        onActivateLicense = viewModel::activateLicense,
                                        onDeactivateLicense = viewModel::deactivateLicense,
                                        onExportBackupToUri = viewModel::exportBackupToUri,
                                        onImportBackupFromUri = viewModel::importBackupFromUri,
                                        onExportBackupToDefault = viewModel::exportBackupToDefaultFolder,
                                        onImportBackupFromDefault = viewModel::importBackupFromDefaultFolder,
                                        hardwareSpecsPreview = viewModel.hardwareSpecsPreview,
                                        onTelemetryConsentChange = viewModel::setTelemetryConsentEnabled
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = bannerKey != null,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth(),
                                enter = slideInVertically { -it } + fadeIn(),
                                exit = slideOutVertically { -it } + fadeOut()
                            ) {
                                when (bannerKey) {
                                    "obd_crit", "obd_warn" -> obdAlert?.let { alert ->
                                        GlobalAlertBannerStrip(
                                            title = alert.title,
                                            message = alert.message,
                                            metricBadge = alert.metricBadge,
                                            isCritical = alert.isCritical,
                                            onSilence = { viewModel.silenceGlobalObdAlert(alert.id) },
                                            onClick = {
                                                navigateToObd(
                                                    if (alert.opensDiagnostics) {
                                                        ObdSubTab.DIAGNOSTICS
                                                    } else {
                                                        ObdSubTab.DASHBOARD
                                                    }
                                                )
                                            }
                                        )
                                    }
                                    "radar_crit", "radar_warn" -> radarAlert?.let { r ->
                                        GlobalAlertBannerStrip(
                                            title = if (r.isOverspeeding) "Acima do limite!" else r.type.label,
                                            message = "${r.type.label} a ${r.distanceMeters} m",
                                            metricBadge = if (r.speedLimitKmh > 0) "${r.speedLimitKmh} km/h" else "${r.distanceMeters} m",
                                            isCritical = r.isOverspeeding,
                                            onSilence = {
                                                viewModel.gpsCoordinator.setRadarSoundMode(
                                                    com.driveos.core.telemetry.RadarSoundMode.SILENT
                                                )
                                            },
                                            onClick = { currentRoute = ScreenRoute.Gps }
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = vehicleProfile.welcomeEnabled && !splashDismissed,
                            enter = fadeIn(tween(150)),
                            exit = fadeOut(tween(420))
                        ) {
                            WelcomeSplashOverlay(
                                vehicleProfile = vehicleProfile,
                                animationStyle = settings.welcomeAnimationStyle,
                                onFinished = { splashDismissed = true }
                            )
                        }

                    OemToastBanner(message = toastMessage)
                }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (viewModel.licenseState.value.isPro) {
            driveOsApp.obdCoordinator.onAppForegroundChanged(true)
            driveOsApp.obdCoordinator.onScreenWakeOrResume()
        }
    }

    override fun onStop() {
        driveOsApp.obdCoordinator.onAppForegroundChanged(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent, isFromNewIntent = true)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
        applySystemBars(currentFullscreen, currentIsDark)
    }

    override fun onPause() {
        viewModel.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        unregisterScreenOnReceiver()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applySystemBars(currentFullscreen, currentIsDark)
        }
    }

    private fun consumeIntent(intent: Intent?, isFromNewIntent: Boolean) {
        if (intent == null) return
        val deepLinkRaw = intent.getStringExtra(EXTRA_DEEP_LINK)
        val deepLink = deepLinkRaw?.let { raw ->
            runCatching { DriveOsDeepLink.valueOf(raw) }.getOrNull()
        }
        if (deepLink != null) {
            intent.removeExtra(EXTRA_DEEP_LINK)
            pendingDeepLink.value = deepLink
            return
        }
        if (isFromNewIntent &&
            (intent.hasCategory(Intent.CATEGORY_HOME) || intent.action == Intent.ACTION_MAIN)
        ) {
            pendingDeepLink.value = DriveOsDeepLink.HOME
        }
    }

    private fun registerScreenOnReceiver() {
        if (screenOnReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenOnReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenOnReceiverRegistered = true
        }
    }

    private fun unregisterScreenOnReceiver() {
        if (!screenOnReceiverRegistered) return
        runCatching { unregisterReceiver(screenOnReceiver) }
        screenOnReceiverRegistered = false
    }

    private fun applySystemBars(fullscreen: Boolean, isDark: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, !fullscreen)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (fullscreen) {
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                } else {
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                }
            }
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    companion object {
        const val EXTRA_DEEP_LINK = "extra_deep_link"
        private const val HOME_PAGE_COUNT = 3
        private const val HOME_OBD_PAGE = 0
        private const val HOME_DASHBOARD_PAGE = 1
    }
}

private fun formatTripDurationShort(totalSeconds: Double): String {
    val sec = totalSeconds.toLong().coerceAtLeast(0L)
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) {
        String.format(java.util.Locale.US, "%dh%02d", h, m)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}
