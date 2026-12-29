package com.driveos.launcher.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.driveos.core.telemetry.HomeThemeData
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.HomeDisplayMode
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.data.model.NavigationState
import com.driveos.launcher.data.model.PrimaryCardSlot
import com.driveos.launcher.data.model.SecondaryBottomSlot
import com.driveos.launcher.data.model.SecondaryTopSlot
import com.driveos.launcher.service.system.SystemStatus
import com.driveos.launcher.ui.components.CompactMediaCard
import com.driveos.launcher.ui.components.FullscreenClockCard
import com.driveos.launcher.ui.components.MediaCard
import com.driveos.launcher.ui.components.NavigationCard
import com.driveos.launcher.ui.components.SpeedometerCard
import com.driveos.launcher.ui.components.StatusCard

@Composable
fun DashboardPage(
    settings: LauncherSettings,
    homeThemeData: HomeThemeData,
    navigationState: NavigationState,
    mediaState: MediaState,
    idleMusicApp: AppInfo?,
    systemStatus: SystemStatus,
    onOpenActiveNav: () -> Unit,
    onHomeClick: () -> Unit,
    onWorkClick: () -> Unit,
    onOpenMapClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenMusicApp: () -> Unit,
    onPlayIdleApp: (String) -> Unit,
    isMediaMuted: Boolean = false,
    onVolumeDown: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onVolumeUp: () -> Unit = {},
    nativeGpsEnabled: Boolean = false,
    isMapSurfaceActive: Boolean = false,
    nativeMapContent: (@Composable (isActive: Boolean, onCycleCardMode: () -> Unit, onExpandFullscreen: () -> Unit) -> Unit)? = null,
    onExpandNativeGps: () -> Unit = {}
) {
    val vehicleProfile = homeThemeData.vehicleProfile
    val paddingModifier = Modifier
        .fillMaxSize()
        .padding(
            start = if (settings.fullscreenMode) 16.dp else 20.dp,
            end = if (settings.fullscreenMode) 16.dp else 20.dp,
            top = if (settings.fullscreenMode) 12.dp else 20.dp,
            bottom = if (settings.fullscreenMode) 8.dp else 10.dp
        )

    when (settings.homeDisplayMode) {
        HomeDisplayMode.MUSIC_ONLY -> MediaCard(
            mediaState = mediaState,
            idleApp = idleMusicApp,
            defaultMusicSource = settings.defaultMusicSource,
            useDynamicLighting = settings.useAlbumAccentColor,
            useOemIcons = settings.useOemIcons,
            customFallbackCoverPath = settings.customFallbackCoverPath,
            onTogglePlayPause = onTogglePlayPause,
            onPrevious = onPrevious,
            onNext = onNext,
            onOpenMusicApp = onOpenMusicApp,
            onPlayIdleApp = onPlayIdleApp,
            fullscreen = true,
            modifier = paddingModifier
        )
        HomeDisplayMode.GPS_ONLY -> NavigationCard(
            state = navigationState,
            vehicleImagePath = vehicleProfile.vehicleImagePath,
            hideDefaultVehicleImage = vehicleProfile.hideDefaultVehicleImage,
            useAudioControlsOnHome = settings.useAudioControlsOnHome,
            isMediaMuted = isMediaMuted,
            onOpenActiveNav = onOpenActiveNav,
            onHomeClick = onHomeClick,
            onWorkClick = onWorkClick,
            onOpenMapClick = onOpenMapClick,
            onVolumeDown = onVolumeDown,
            onToggleMute = onToggleMute,
            onVolumeUp = onVolumeUp,
            nativeGpsEnabled = nativeGpsEnabled,
            isMapSurfaceActive = isMapSurfaceActive,
            nativeMapContent = nativeMapContent?.let { renderer ->
                { onCycle, onExpand -> renderer(isMapSurfaceActive, onCycle, onExpand) }
            },
            onExpandNativeGps = onExpandNativeGps,
            modifier = paddingModifier
        )
        HomeDisplayMode.CLOCK_ONLY -> FullscreenClockCard(
            systemStatus = systemStatus,
            clockFormat = settings.clockFormat,
            modifier = paddingModifier
        )
        HomeDisplayMode.SPEED_ONLY -> SpeedometerCard(
            state = navigationState,
            fullscreen = true,
            modifier = paddingModifier
        )
        HomeDisplayMode.DEFAULT -> {
            val primaryColumn: @Composable (Modifier) -> Unit = { mod ->
                when (settings.primaryCardSlot) {
                    PrimaryCardSlot.GPS_VEHICLE -> NavigationCard(
                        state = navigationState,
                        vehicleImagePath = vehicleProfile.vehicleImagePath,
                        hideDefaultVehicleImage = vehicleProfile.hideDefaultVehicleImage,
                        suppressSpeedometer = settings.secondaryTopSlot == SecondaryTopSlot.SPEEDOMETER,
                        useAudioControlsOnHome = settings.useAudioControlsOnHome,
                        isMediaMuted = isMediaMuted,
                        onOpenActiveNav = onOpenActiveNav,
                        onHomeClick = onHomeClick,
                        onWorkClick = onWorkClick,
                        onOpenMapClick = onOpenMapClick,
                        onVolumeDown = onVolumeDown,
                        onToggleMute = onToggleMute,
                        onVolumeUp = onVolumeUp,
                        nativeGpsEnabled = nativeGpsEnabled,
                        isMapSurfaceActive = isMapSurfaceActive,
                        nativeMapContent = nativeMapContent?.let { renderer ->
                            { onCycle, onExpand -> renderer(isMapSurfaceActive, onCycle, onExpand) }
                        },
                        onExpandNativeGps = onExpandNativeGps,
                        modifier = mod
                    )
                    PrimaryCardSlot.PLAYER -> MediaCard(
                        mediaState = mediaState,
                        idleApp = idleMusicApp,
                        defaultMusicSource = settings.defaultMusicSource,
                        useDynamicLighting = settings.useAlbumAccentColor,
                        useOemIcons = settings.useOemIcons,
                        customFallbackCoverPath = settings.customFallbackCoverPath,
                        onTogglePlayPause = onTogglePlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onOpenMusicApp = onOpenMusicApp,
                        onPlayIdleApp = onPlayIdleApp,
                        modifier = mod
                    )
                    PrimaryCardSlot.CLOCK -> FullscreenClockCard(
                        systemStatus = systemStatus,
                        clockFormat = settings.clockFormat,
                        modifier = mod
                    )
                }
            }

            val secondaryColumn: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (settings.secondaryTopSlot == SecondaryTopSlot.SPEEDOMETER) {
                        SpeedometerCard(
                            state = navigationState,
                            modifier = Modifier.weight(0.78f)
                        )
                    } else {
                        MediaCard(
                            mediaState = mediaState,
                            idleApp = idleMusicApp,
                            defaultMusicSource = settings.defaultMusicSource,
                            useDynamicLighting = settings.useAlbumAccentColor,
                            useOemIcons = settings.useOemIcons,
                            customFallbackCoverPath = settings.customFallbackCoverPath,
                            onTogglePlayPause = onTogglePlayPause,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onOpenMusicApp = onOpenMusicApp,
                            onPlayIdleApp = onPlayIdleApp,
                            modifier = Modifier.weight(0.78f)
                        )
                    }

                    if (settings.secondaryBottomSlot == SecondaryBottomSlot.MINI_MEDIA) {
                        CompactMediaCard(
                            mediaState = mediaState,
                            idleApp = idleMusicApp,
                            defaultMusicSource = settings.defaultMusicSource,
                            useDynamicLighting = settings.useAlbumAccentColor,
                            useOemIcons = settings.useOemIcons,
                            customFallbackCoverPath = settings.customFallbackCoverPath,
                            onTogglePlayPause = onTogglePlayPause,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onOpenMusicApp = onOpenMusicApp,
                            onPlayIdleApp = onPlayIdleApp,
                            modifier = Modifier.weight(0.22f)
                        )
                    } else {
                        StatusCard(
                            systemStatus = systemStatus,
                            clockFormat = settings.clockFormat,
                            clockAlignment = settings.clockAlignment,
                            clockSize = settings.clockSize,
                            modifier = Modifier.weight(0.22f)
                        )
                    }
                }
            }

            Row(
                modifier = paddingModifier,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (settings.swapHomeSides) {
                    secondaryColumn(Modifier.weight(0.42f).fillMaxHeight())
                    primaryColumn(Modifier.weight(0.58f).fillMaxHeight())
                } else {
                    primaryColumn(Modifier.weight(0.58f).fillMaxHeight())
                    secondaryColumn(Modifier.weight(0.42f).fillMaxHeight())
                }
            }
        }
    }
}
