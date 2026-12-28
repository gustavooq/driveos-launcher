package com.driveos.feature.obd.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.driveos.core.ui.components.OemSegmentedControl
import com.driveos.core.ui.components.OemStatusBadge
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.obd.obd.model.ConnectionState
import com.driveos.feature.obd.ui.dashboard.ObdDashboardContent
import com.driveos.feature.obd.ui.diagnostics.ObdDiagnosticsContent
import com.driveos.feature.obd.ui.trip.ObdTripContent
import java.util.Locale

enum class ObdSubTab { DASHBOARD, TRIP, DIAGNOSTICS }

@Composable
fun ObdPageScreen(
    isVisible: Boolean,
    requestedTab: ObdSubTab?,
    onConsumeRequestedTab: () -> Unit,
    onOpenObdSettings: () -> Unit
) {
    val viewModel: ObdViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    var currentTab by rememberSaveable { mutableStateOf(ObdSubTab.DASHBOARD) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            currentTab = requestedTab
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .padding(innerPadding)
        ) {
            ObdTopBar(
                currentTab = currentTab,
                connectionState = uiState.connectionState,
                onSelectTab = { currentTab = it },
                onToggleConnection = {
                    val state = uiState.connectionState
                    if (state is ConnectionState.Disconnected || state is ConnectionState.Error) {
                        viewModel.reconnectLastOrSimulator()
                    } else {
                        viewModel.disconnect()
                    }
                },
                onOpenObdSettings = onOpenObdSettings
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (currentTab) {
                    ObdSubTab.DASHBOARD -> ObdDashboardContent(
                        uiState = uiState,
                        animate = isVisible,
                        onSelectPreset = viewModel::setLayoutPreset,
                        onUpdateSlot = viewModel::updateSlotPid,
                        onResetSlots = viewModel::resetLayoutSlots,
                        onEnableSimulator = { viewModel.setSimulatorEnabled(true) },
                        onOpenObdSettings = onOpenObdSettings
                    )
                    ObdSubTab.TRIP -> ObdTripContent(
                        uiState = uiState,
                        onSelectFuel = viewModel::setFuelTypeQuick,
                        onResetAverageSpeed = viewModel::resetAverageSpeed,
                        onResetTrip = viewModel::resetTrip,
                        onClearHistory = viewModel::clearTripHistory,
                        onOpenObdSettings = onOpenObdSettings
                    )
                    ObdSubTab.DIAGNOSTICS -> ObdDiagnosticsContent(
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
}

@Composable
private fun ObdTopBar(
    currentTab: ObdSubTab,
    connectionState: ConnectionState,
    onSelectTab: (ObdSubTab) -> Unit,
    onToggleConnection: () -> Unit,
    onOpenObdSettings: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette

    val (statusText, dotColor) = when (connectionState) {
        is ConnectionState.Disconnected -> "Desconectado" to palette.textTertiary
        is ConnectionState.Connecting -> "Conectando..." to palette.warning
        is ConnectionState.InitializingElm -> "Iniciando ELM..." to palette.warning
        is ConnectionState.DiscoveringPids -> "Lendo PIDs..." to palette.warning
        is ConnectionState.Streaming -> {
            val hzText = if (connectionState.pollHz > 0.4) {
                " • ${String.format(Locale.US, "%.1f Hz", connectionState.pollHz).replace('.', ',')}"
            } else {
                ""
            }
            val label = if (connectionState.isSimulator) {
                "Simulador$hzText"
            } else {
                "${connectionState.deviceName}$hzText"
            }
            label to palette.ok
        }
        is ConnectionState.WaitingIgnition -> {
            val volt = connectionState.voltageVolts?.let {
                " • ${String.format(Locale.US, "%.1fV", it).replace('.', ',')}"
            } ?: ""
            "Aguardando ignição$volt" to palette.warning
        }
        is ConnectionState.Reconnecting -> "Reconectando (#${connectionState.attempt})" to palette.warning
        is ConnectionState.Error -> "Erro de conexão" to palette.critical
    }

    val isConnectedOrBusy = connectionState !is ConnectionState.Disconnected &&
        connectionState !is ConnectionState.Error

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OemSegmentedControl(
            options = ObdSubTab.entries,
            selected = currentTab,
            labelProvider = { tab ->
                when (tab) {
                    ObdSubTab.DASHBOARD -> "Painel"
                    ObdSubTab.TRIP -> "Viagem"
                    ObdSubTab.DIAGNOSTICS -> "Diagnóstico"
                }
            },
            onSelect = onSelectTab,
            fillWidth = false
        )

        Box(modifier = Modifier.weight(1f)) {
            if (connectionState is ConnectionState.Error) {
                Text(
                    text = connectionState.message,
                    color = palette.critical,
                    fontFamily = theme.uiFont,
                    fontSize = (12 * theme.scaleFactor).coerceAtMost(15f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OemStatusBadge(
                text = statusText,
                dotColor = dotColor,
                onClick = onOpenObdSettings,
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .widthIn(max = 220.dp)
            )

            val pillShape = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(pillShape)
                    .background(if (isConnectedOrBusy) palette.surfaceElevated else theme.accent)
                    .clickable(onClick = onToggleConnection)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isConnectedOrBusy) "Parar" else "Conectar",
                    color = if (isConnectedOrBusy) palette.textPrimary else theme.onAccent,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (13 * theme.scaleFactor).coerceAtMost(16f).sp,
                    maxLines = 1
                )
            }

            Surface(
                onClick = onOpenObdSettings,
                shape = pillShape,
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.heightIn(min = 38.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Ajustes OBD",
                        color = palette.textPrimary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = (13 * theme.scaleFactor).coerceAtMost(16f).sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
