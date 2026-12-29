package com.driveos.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.driveos.core.telemetry.HomeThemeData
import com.driveos.core.telemetry.LocationSnapshot
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.data.model.NavigationState
import com.driveos.launcher.service.system.SystemStatus
import kotlinx.coroutines.launch

private const val HOME_PAGE_COUNT = 3
private const val DASHBOARD_PAGE_INDEX = 1

@Composable
fun HomePagerScreen(
    settings: LauncherSettings,
    homeThemeData: HomeThemeData,
    navigationState: NavigationState,
    mediaState: MediaState,
    idleMusicApp: AppInfo?,
    systemStatus: SystemStatus,
    hasMissingPermission: Boolean,
    installedApps: List<AppInfo>,
    obdPageContent: @Composable (isVisible: Boolean) -> Unit,
    onOpenActiveNav: () -> Unit,
    onHomeClick: () -> Unit,
    onWorkClick: () -> Unit,
    onOpenMapClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenMusicApp: () -> Unit,
    onPlayIdleApp: (String) -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenNativeMusic: () -> Unit,
    onPickFavoriteSlot: (Int) -> Unit,
    onMoveFavoriteSlot: (fromSlot: Int, toSlot: Int) -> Unit,
    onRemoveFavoriteSlot: (Int) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    pagerState: PagerState = rememberPagerState(
        initialPage = DASHBOARD_PAGE_INDEX,
        pageCount = { HOME_PAGE_COUNT }
    ),
    isMediaMuted: Boolean = false,
    onVolumeDown: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onVolumeUp: () -> Unit = {},
    nativeGpsEnabled: Boolean = false,
    nativeMapContent: (@Composable (isActive: Boolean, onCycleCardMode: () -> Unit, onExpandFullscreen: () -> Unit) -> Unit)? = null,
    onOpenNativeGps: () -> Unit = {},
    showObdPage: Boolean = true,
    isPro: Boolean = false,
    latestLocation: LocationSnapshot = LocationSnapshot()
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val scope = rememberCoroutineScope()
    val pageCount = if (showObdPage) HOME_PAGE_COUNT else 2
    val dashboardPageIndex = if (showObdPage) DASHBOARD_PAGE_INDEX else 0

    BackHandler {
        if (pagerState.currentPage != dashboardPageIndex) {
            scope.launch { pagerState.animateScrollToPage(dashboardPageIndex) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            val renderDashboard: @Composable () -> Unit = {
                when {
                    settings.themeId == "bmw_idrive" && isPro -> BmwIdriveDashboardPage(
                        settings = settings,
                        homeThemeData = homeThemeData,
                        navigationState = navigationState,
                        mediaState = mediaState,
                        installedApps = installedApps,
                        latestLocation = latestLocation,
                        nativeGpsEnabled = nativeGpsEnabled,
                        isMapSurfaceActive = pagerState.currentPage == dashboardPageIndex,
                        nativeMapContent = nativeMapContent,
                        onHomeClick = onHomeClick,
                        onWorkClick = onWorkClick,
                        onOpenMapClick = onOpenMapClick,
                        onOpenNativeGps = onOpenNativeGps,
                        onTogglePlayPause = onTogglePlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onOpenMusicApp = onOpenMusicApp,
                        onOpenNativeMusic = onOpenNativeMusic,
                        onLaunchApp = onLaunchApp,
                        onOpenDrawer = onOpenDrawer,
                        onOpenSettings = onOpenSettings
                    )
                    settings.themeId == "vw_play" && isPro -> VwPlayDashboardPage(
                        settings = settings,
                        homeThemeData = homeThemeData,
                        navigationState = navigationState,
                        mediaState = mediaState,
                        isMediaMuted = isMediaMuted,
                        nativeGpsEnabled = nativeGpsEnabled,
                        isMapSurfaceActive = pagerState.currentPage == dashboardPageIndex,
                        nativeMapContent = nativeMapContent,
                        onOpenMapClick = onOpenMapClick,
                        onOpenNativeGps = onOpenNativeGps,
                        onVolumeUp = onVolumeUp,
                        onToggleMute = onToggleMute,
                        onVolumeDown = onVolumeDown,
                        onOpenDrawer = onOpenDrawer,
                        onTogglePlayPause = onTogglePlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onOpenMusicApp = onOpenMusicApp
                    )
                    else -> DashboardPage(
                        settings = settings,
                        homeThemeData = homeThemeData,
                        navigationState = navigationState,
                        mediaState = mediaState,
                        idleMusicApp = idleMusicApp,
                        systemStatus = systemStatus,
                        onOpenActiveNav = onOpenActiveNav,
                        onHomeClick = onHomeClick,
                        onWorkClick = onWorkClick,
                        onOpenMapClick = onOpenMapClick,
                        onTogglePlayPause = onTogglePlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onOpenMusicApp = onOpenMusicApp,
                        onPlayIdleApp = onPlayIdleApp,
                        isMediaMuted = isMediaMuted,
                        onVolumeDown = onVolumeDown,
                        onToggleMute = onToggleMute,
                        onVolumeUp = onVolumeUp,
                        nativeGpsEnabled = nativeGpsEnabled,
                        isMapSurfaceActive = pagerState.currentPage == dashboardPageIndex,
                        nativeMapContent = nativeMapContent,
                        onExpandNativeGps = onOpenNativeGps
                    )
                }
            }
            val renderFavorites: @Composable () -> Unit = {
                FavoritesPage(
                    systemStatus = systemStatus,
                    useOemIcons = settings.useOemIcons,
                    hasMissingPermission = hasMissingPermission,
                    favoriteSlots = settings.favoriteApps,
                    installedApps = installedApps,
                    onLaunchApp = onLaunchApp,
                    onOpenNativeMusic = onOpenNativeMusic,
                    onOpenNativeGps = onOpenNativeGps,
                    onPickFavoriteSlot = onPickFavoriteSlot,
                    onMoveFavoriteSlot = onMoveFavoriteSlot,
                    onRemoveFavoriteSlot = onRemoveFavoriteSlot,
                    onOpenDrawer = onOpenDrawer,
                    onOpenSettings = onOpenSettings
                )
            }

            if (showObdPage) {
                when (page) {
                    0 -> obdPageContent(pagerState.currentPage == 0)
                    1 -> renderDashboard()
                    else -> renderFavorites()
                }
            } else {
                when (page) {
                    0 -> renderDashboard()
                    else -> renderFavorites()
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp, top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(pageCount) { index ->
                val active = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .size(if (active) 9.dp else 7.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) palette.textPrimary else palette.textTertiary.copy(alpha = 0.5f)
                        )
                )
            }
        }
    }
}
