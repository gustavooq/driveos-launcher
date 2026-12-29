package com.driveos.feature.obd.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.driveos.core.telemetry.TripTrackPoint
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.obd.domain.model.TripState
import com.driveos.feature.obd.domain.model.TripSummaryRecord
import com.driveos.feature.obd.obd.model.ConnectionState
import com.driveos.feature.obd.ui.dashboard.ObdDashboardContent
import com.driveos.feature.obd.ui.diagnostics.ObdDiagnosticsContent
import com.driveos.feature.obd.ui.trip.ObdTripContent
import kotlinx.coroutines.launch

enum class ObdSubTab(val pageIndex: Int) {
    MAP(0),
    DASHBOARD(1),
    TRIP(2),
    DIAGNOSTICS(3)
}

/**
 * Decoupled state passed to `:app`'s Trip Speed Map slot so `:feature-obd` never depends on
 * `:feature-gps`.
 */
data class ObdTripMapSlotState(
    val isVisible: Boolean,
    val selectedTripId: Long?,
    val tripState: TripState,
    val tripHistory: List<TripSummaryRecord>,
    val currentTripTrack: List<TripTrackPoint>,
    val loadArchivedTrack: (Long) -> List<TripTrackPoint>,
    val onSelectTrip: (Long?) -> Unit,
    val onBackToDashboard: () -> Unit
)

@Composable
fun ObdPageScreen(
    isVisible: Boolean,
    requestedTab: ObdSubTab?,
    onConsumeRequestedTab: () -> Unit,
    onOpenObdSettings: () -> Unit,
    tripMapContent: @Composable (ObdTripMapSlotState) -> Unit = {}
) {
    val viewModel: ObdViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentTripTrack by viewModel.currentTripTrack.collectAsStateWithLifecycle()
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val scope = rememberCoroutineScope()

    // 4 vertical pages: 0 = Trip Map (1x up), 1 = Dashboard (default), 2 = Trip, 3 = Diagnostics
    val pagerState = rememberPagerState(initialPage = ObdSubTab.DASHBOARD.pageIndex, pageCount = { 4 })
    var selectedMapTripId by remember { mutableStateOf<Long?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            pagerState.animateScrollToPage(requestedTab.pageIndex)
            onConsumeRequestedTab()
        }
    }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            viewModel.refreshEnvironment()
        }
    }

    LaunchedEffect(uiState.feedbackMessage, isVisible) {
        val msg = uiState.feedbackMessage
        if (msg != null && isVisible) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeFeedback()
        }
    }

    Scaffold(
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .padding(innerPadding)
        ) {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    ObdSubTab.MAP.pageIndex -> {
                        tripMapContent(
                            ObdTripMapSlotState(
                                isVisible = isVisible && pagerState.currentPage == ObdSubTab.MAP.pageIndex,
                                selectedTripId = selectedMapTripId,
                                tripState = uiState.tripState,
                                tripHistory = uiState.settings.tripHistory,
                                currentTripTrack = currentTripTrack,
                                loadArchivedTrack = viewModel::loadArchivedTripTrack,
                                onSelectTrip = { selectedMapTripId = it },
                                onBackToDashboard = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(ObdSubTab.DASHBOARD.pageIndex)
                                    }
                                }
                            )
                        )
                    }

                    ObdSubTab.DASHBOARD.pageIndex -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 42.dp, top = 46.dp)
                        ) {
                            ObdDashboardContent(
                                uiState = uiState,
                                animate = isVisible && pagerState.currentPage == ObdSubTab.DASHBOARD.pageIndex,
                                onSelectPreset = viewModel::setLayoutPreset,
                                onUpdateSlot = viewModel::updateSlotPid,
                                onResetSlots = viewModel::resetLayoutSlots,
                                onEnableSimulator = { viewModel.setSimulatorEnabled(true) },
                                onOpenObdSettings = onOpenObdSettings
                            )
                        }
                    }

                    ObdSubTab.TRIP.pageIndex -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 42.dp, top = 46.dp)
                        ) {
                            ObdTripContent(
                                uiState = uiState,
                                onResetAverageSpeed = viewModel::resetAverageSpeed,
                                onResetTrip = viewModel::resetTrip,
                                onClearHistory = viewModel::clearTripHistory,
                                onOpenObdSettings = onOpenObdSettings,
                                onOpenTripOnMap = { tripId ->
                                    selectedMapTripId = tripId
                                    scope.launch {
                                        pagerState.animateScrollToPage(ObdSubTab.MAP.pageIndex)
                                    }
                                }
                            )
                        }
                    }

                    ObdSubTab.DIAGNOSTICS.pageIndex -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 42.dp, top = 46.dp)
                        ) {
                            ObdDiagnosticsContent(
                                uiState = uiState,
                                onScan = viewModel::scanDtcs,
                                onClear = viewModel::clearDtcs,
                                onCopyReport = viewModel::copyDtcReportToClipboard,
                                onShareReport = viewModel::shareDtcReport
                            )
                        }
                    }
                }
            }

            // Minimalist top-right controls: connection status dot button + OBD settings icon button
            ObdMinimalTopRightControls(
                connectionState = uiState.connectionState,
                onToggleConnection = {
                    val state = uiState.connectionState
                    if (state is ConnectionState.Disconnected || state is ConnectionState.Error) {
                        viewModel.reconnectLastOrSimulator()
                    } else {
                        viewModel.disconnect()
                    }
                },
                onOpenObdSettings = onOpenObdSettings,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 16.dp)
            )

            // Discreet left-edge vertical navigation rail (4 pages: Map, Dashboard, Trip, Diagnostics)
            ObdVerticalPageRail(
                currentPage = pagerState.currentPage,
                onSelectPage = { target ->
                    scope.launch { pagerState.animateScrollToPage(target) }
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun ObdMinimalTopRightControls(
    connectionState: ConnectionState,
    onToggleConnection: () -> Unit,
    onOpenObdSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    val dotColor = when (connectionState) {
        is ConnectionState.Streaming -> palette.ok
        is ConnectionState.Connecting,
        is ConnectionState.InitializingElm,
        is ConnectionState.DiscoveringPids,
        is ConnectionState.WaitingIgnition,
        is ConnectionState.Reconnecting -> palette.warning
        is ConnectionState.Error -> palette.critical
        is ConnectionState.Disconnected -> palette.textTertiary
    }
    val ringColor = when (connectionState) {
        is ConnectionState.Streaming -> palette.ok.copy(alpha = 0.55f)
        is ConnectionState.Error -> palette.critical.copy(alpha = 0.55f)
        else -> palette.border
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onToggleConnection,
            shape = CircleShape,
            color = palette.surface.copy(alpha = 0.88f),
            border = BorderStroke(1.2.dp, ringColor),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }

        Surface(
            onClick = onOpenObdSettings,
            shape = CircleShape,
            color = palette.surface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Ajustes OBD",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ObdVerticalPageRail(
    currentPage: Int,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = palette.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            RailIconButton(
                icon = Icons.Rounded.Map,
                contentDescription = "Mapa da Viagem",
                selected = currentPage == ObdSubTab.MAP.pageIndex,
                onClick = { onSelectPage(ObdSubTab.MAP.pageIndex) }
            )
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(1.dp)
                    .background(palette.border)
            )
            RailIconButton(
                icon = Icons.Rounded.Speed,
                contentDescription = "Painel OBD-II",
                selected = currentPage == ObdSubTab.DASHBOARD.pageIndex,
                onClick = { onSelectPage(ObdSubTab.DASHBOARD.pageIndex) }
            )
            RailIconButton(
                icon = Icons.Rounded.Route,
                contentDescription = "Viagem",
                selected = currentPage == ObdSubTab.TRIP.pageIndex,
                onClick = { onSelectPage(ObdSubTab.TRIP.pageIndex) }
            )
            RailIconButton(
                icon = Icons.Rounded.Build,
                contentDescription = "Diagnóstico",
                selected = currentPage == ObdSubTab.DIAGNOSTICS.pageIndex,
                onClick = { onSelectPage(ObdSubTab.DIAGNOSTICS.pageIndex) }
            )
        }
    }
}

@Composable
private fun RailIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (selected) theme.accent else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) theme.onAccent else palette.textTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}
