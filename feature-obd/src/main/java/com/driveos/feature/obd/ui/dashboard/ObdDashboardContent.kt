package com.driveos.feature.obd.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.core.ui.components.OemArcGauge
import com.driveos.core.ui.components.OemCard
import com.driveos.core.ui.components.OemNumericValue
import com.driveos.core.ui.components.OemProgressBar
import com.driveos.core.ui.components.OemSegmentedControl
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.obd.domain.model.DashboardLayoutPreset
import com.driveos.feature.obd.obd.model.ConnectionState
import com.driveos.feature.obd.obd.model.ObdPidCatalog
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.obd.model.ObdSnapshot
import com.driveos.feature.obd.ui.ObdUiState

@Composable
fun ObdDashboardContent(
    uiState: ObdUiState,
    animate: Boolean,
    onSelectPreset: (DashboardLayoutPreset) -> Unit,
    onUpdateSlot: (DashboardLayoutPreset, Int, ObdPidId) -> Unit,
    onResetSlots: (DashboardLayoutPreset) -> Unit,
    onEnableSimulator: () -> Unit,
    onOpenObdSettings: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val preset = uiState.settings.layoutPreset
    val slots = uiState.settings.activeSlots
    var isEditingSlots by remember { mutableStateOf(false) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Layout preset selector + Edit slots button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OemSegmentedControl(
                items = listOf(
                    DashboardLayoutPreset.CLUSTER.name to "Cluster",
                    DashboardLayoutPreset.TECH_GRID.name to "Grade Técnica",
                    DashboardLayoutPreset.MINIMAL_ROAD.name to "Estrada"
                ),
                selectedKey = preset.name,
                onSelect = { key ->
                    isEditingSlots = false
                    onSelectPreset(DashboardLayoutPreset.valueOf(key))
                },
                modifier = Modifier.weight(1f),
                fillWidth = true
            )

            val editShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .clip(editShape)
                    .background(if (isEditingSlots) theme.accent else palette.surfaceElevated)
                    .border(1.dp, if (isEditingSlots) theme.accent else palette.border, editShape)
                    .clickable { isEditingSlots = !isEditingSlots }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Editar Slots",
                    tint = if (isEditingSlots) theme.onAccent else palette.textPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isEditingSlots) "Concluir" else "Slots",
                    color = if (isEditingSlots) theme.onAccent else palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = (13 * theme.scaleFactor).coerceAtMost(16f).sp
                )
            }
        }

        if (isEditingSlots) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.accentSoft)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Toque em qualquer mostrador ou cartão para trocar o sensor exibido.",
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontSize = (12.5f * theme.scaleFactor).coerceAtMost(15f).sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { onResetSlots(preset) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Padrão",
                        color = theme.accent,
                        fontFamily = theme.uiFont,
                        fontSize = 12.5.sp
                    )
                }
            }
        }

        // Quick onboarding banner when Disconnected and no live readings yet
        if (uiState.connectionState is ConnectionState.Disconnected && uiState.snapshot.values.isEmpty()) {
            DisconnectedQuickStartCard(
                hasSavedAdapter = uiState.settings.lastDeviceAddress.isNotBlank(),
                savedAdapterName = uiState.settings.lastDeviceName,
                onEnableSimulator = onEnableSimulator,
                onOpenObdSettings = onOpenObdSettings
            )
        }

        val onSlotSelect: (Int) -> Unit = { idx -> editingSlotIndex = idx }
        val clusterFontScale = uiState.settings.clusterFontScale.factor

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (preset) {
                DashboardLayoutPreset.CLUSTER -> ClusterLayout(
                    slots = slots,
                    snapshot = uiState.snapshot,
                    profile = uiState.vehicleProfile,
                    fontScale = clusterFontScale,
                    isEditing = isEditingSlots,
                    animate = animate,
                    onSlotTapEdit = onSlotSelect
                )
                DashboardLayoutPreset.TECH_GRID -> TechGridLayout(
                    slots = slots,
                    snapshot = uiState.snapshot,
                    profile = uiState.vehicleProfile,
                    fontScale = clusterFontScale,
                    isEditing = isEditingSlots,
                    animate = animate,
                    onSlotTapEdit = onSlotSelect
                )
                DashboardLayoutPreset.MINIMAL_ROAD -> MinimalRoadLayout(
                    slots = slots,
                    snapshot = uiState.snapshot,
                    profile = uiState.vehicleProfile,
                    fontScale = clusterFontScale,
                    isEditing = isEditingSlots,
                    animate = animate,
                    onSlotTapEdit = onSlotSelect
                )
            }
        }
    }

    val targetSlot = editingSlotIndex
    if (targetSlot != null && targetSlot in slots.indices) {
        PidPickerDialog(
            currentPid = slots[targetSlot],
            supportedMode01Pids = uiState.supportedPids,
            onSelect = { chosen ->
                onUpdateSlot(preset, targetSlot, chosen)
                editingSlotIndex = null
            },
            onDismiss = { editingSlotIndex = null }
        )
    }
}

@Composable
private fun DisconnectedQuickStartCard(
    hasSavedAdapter: Boolean,
    savedAdapterName: String,
    onEnableSimulator: () -> Unit,
    onOpenObdSettings: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    OemCard(
        elevated = true,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching,
                contentDescription = null,
                tint = theme.accent,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasSavedAdapter) "Adaptador salvo: $savedAdapterName" else "Nenhum adaptador OBD-II conectado",
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (14 * theme.scaleFactor).coerceAtMost(17f).sp
                )
                Text(
                    text = "Teste o painel agora no Simulador ou selecione seu ELM327 pareado nos Ajustes OBD.",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = (12.5f * theme.scaleFactor).coerceAtMost(15f).sp
                )
            }
            OutlinedButton(
                onClick = onOpenObdSettings,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Adaptador", color = palette.textPrimary, fontSize = 12.5.sp)
            }
            Button(
                onClick = onEnableSimulator,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.accent,
                    contentColor = theme.onAccent
                )
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Simular", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ClusterLayout(
    slots: List<ObdPidId>,
    snapshot: ObdSnapshot,
    profile: UnifiedVehicleProfile,
    fontScale: Float,
    isEditing: Boolean,
    animate: Boolean,
    onSlotTapEdit: (Int) -> Unit
) {
    val safeSlots = List(6) { idx -> slots.getOrElse(idx) { ObdPidId.RPM } }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeroGaugeSlotCard(
                pidId = safeSlots[0],
                snapshot = snapshot,
                profile = profile,
                fontScale = fontScale,
                isEditing = isEditing,
                animate = animate,
                onEdit = { onSlotTapEdit(0) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            HeroGaugeSlotCard(
                pidId = safeSlots[1],
                snapshot = snapshot,
                profile = profile,
                fontScale = fontScale,
                isEditing = isEditing,
                animate = animate,
                onEdit = { onSlotTapEdit(1) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricSlotCard(
                    pidId = safeSlots[2],
                    snapshot = snapshot,
                    profile = profile,
                    fontScale = fontScale,
                    isEditing = isEditing,
                    animate = animate,
                    onEdit = { onSlotTapEdit(2) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                MetricSlotCard(
                    pidId = safeSlots[3],
                    snapshot = snapshot,
                    profile = profile,
                    fontScale = fontScale,
                    isEditing = isEditing,
                    animate = animate,
                    onEdit = { onSlotTapEdit(3) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricSlotCard(
                    pidId = safeSlots[4],
                    snapshot = snapshot,
                    profile = profile,
                    fontScale = fontScale,
                    isEditing = isEditing,
                    animate = animate,
                    onEdit = { onSlotTapEdit(4) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                MetricSlotCard(
                    pidId = safeSlots[5],
                    snapshot = snapshot,
                    profile = profile,
                    fontScale = fontScale,
                    isEditing = isEditing,
                    animate = animate,
                    onEdit = { onSlotTapEdit(5) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun TechGridLayout(
    slots: List<ObdPidId>,
    snapshot: ObdSnapshot,
    profile: UnifiedVehicleProfile,
    fontScale: Float,
    isEditing: Boolean,
    animate: Boolean,
    onSlotTapEdit: (Int) -> Unit
) {
    val safeSlots = List(8) { idx -> slots.getOrElse(idx) { ObdPidId.RPM } }
    val rows = safeSlots.chunked(4)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        rows.forEachIndexed { rowIdx, rowPids ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowPids.forEachIndexed { colIdx, pid ->
                    val slotIdx = rowIdx * 4 + colIdx
                    MetricSlotCard(
                        pidId = pid,
                        snapshot = snapshot,
                        profile = profile,
                        fontScale = fontScale,
                        isEditing = isEditing,
                        animate = animate,
                        onEdit = { onSlotTapEdit(slotIdx) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalRoadLayout(
    slots: List<ObdPidId>,
    snapshot: ObdSnapshot,
    profile: UnifiedVehicleProfile,
    fontScale: Float,
    isEditing: Boolean,
    animate: Boolean,
    onSlotTapEdit: (Int) -> Unit
) {
    val safeSlots = List(4) { idx -> slots.getOrElse(idx) { ObdPidId.SPEED } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MinimalHeroTile(
                pidId = safeSlots[0],
                snapshot = snapshot,
                profile = profile,
                fontScale = fontScale,
                isEditing = isEditing,
                animate = animate,
                onEdit = { onSlotTapEdit(0) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            MinimalHeroTile(
                pidId = safeSlots[1],
                snapshot = snapshot,
                profile = profile,
                fontScale = fontScale,
                isEditing = isEditing,
                animate = animate,
                onEdit = { onSlotTapEdit(1) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MinimalHeroTile(
                pidId = safeSlots[2],
                snapshot = snapshot,
                profile = profile,
                fontScale = fontScale,
                isEditing = isEditing,
                animate = animate,
                onEdit = { onSlotTapEdit(2) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            MinimalHeroTile(
                pidId = safeSlots[3],
                snapshot = snapshot,
                profile = profile,
                fontScale = fontScale,
                isEditing = isEditing,
                animate = animate,
                onEdit = { onSlotTapEdit(3) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun HeroGaugeSlotCard(
    pidId: ObdPidId,
    snapshot: ObdSnapshot,
    profile: UnifiedVehicleProfile,
    fontScale: Float,
    isEditing: Boolean,
    animate: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val def = ObdPidCatalog.get(pidId)
    val value = snapshot.values[pidId]
    val maxVal = if (pidId == ObdPidId.RPM) profile.redlineRpm.toDouble() else def.maxValue
    val fraction = if (value != null && maxVal > def.minValue) {
        ((value - def.minValue) / (maxVal - def.minValue)).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val warnFrac = when (pidId) {
        ObdPidId.RPM -> 0.85f
        ObdPidId.COOLANT_TEMP -> (profile.coolantWarningC / def.maxValue).toFloat().coerceIn(0.6f, 0.92f)
        else -> null
    }
    val accent = resolveMetricAccent(pidId, value, profile)

    OemCard(
        modifier = modifier,
        borderColor = if (isEditing) theme.accent else null,
        contentPadding = PaddingValues(12.dp),
        onClick = if (isEditing) onEdit else null,
        onLongClick = onEdit
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            OemArcGauge(
                label = def.shortLabel,
                formattedValue = def.formatValue(value),
                unit = def.unit,
                fraction = fraction,
                accentColor = accent,
                warningFraction = warnFrac,
                subtitle = if (isEditing) "Toque para trocar" else null,
                fontScale = fontScale,
                animate = animate,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun MetricSlotCard(
    pidId: ObdPidId,
    snapshot: ObdSnapshot,
    profile: UnifiedVehicleProfile,
    fontScale: Float,
    isEditing: Boolean,
    animate: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val def = ObdPidCatalog.get(pidId)
    val value = snapshot.values[pidId]
    val accent = resolveMetricAccent(pidId, value, profile)

    OemCard(
        modifier = modifier,
        borderColor = if (isEditing) theme.accent else if (accent == palette.critical) palette.critical else null,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        onClick = if (isEditing) onEdit else null,
        onLongClick = onEdit
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = def.shortLabel.uppercase(),
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (11f * fontScale).coerceIn(9.5f, 13.5f).sp,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isEditing) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            OemNumericValue(
                value = def.formatValue(value),
                unit = def.unit,
                fontSize = (32f * fontScale).coerceIn(24f, 40f).sp,
                unitFontSize = (13f * fontScale).coerceIn(10.5f, 16f).sp,
                color = if (accent == palette.critical || accent == palette.warning) accent else palette.textPrimary
            )

            Spacer(modifier = Modifier.height(6.dp))

            OemProgressBar(
                fraction = def.progressFraction(value),
                color = accent,
                height = 5.dp,
                animate = animate
            )
        }
    }
}

@Composable
private fun MinimalHeroTile(
    pidId: ObdPidId,
    snapshot: ObdSnapshot,
    profile: UnifiedVehicleProfile,
    fontScale: Float,
    isEditing: Boolean,
    animate: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val def = ObdPidCatalog.get(pidId)
    val value = snapshot.values[pidId]
    val accent = resolveMetricAccent(pidId, value, profile)

    OemCard(
        modifier = modifier,
        borderColor = if (isEditing) theme.accent else if (accent == palette.critical) palette.critical else null,
        contentPadding = PaddingValues(18.dp),
        onClick = if (isEditing) onEdit else null,
        onLongClick = onEdit
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = def.label.uppercase(),
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (12f * fontScale).coerceIn(10f, 15f).sp,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isEditing) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            OemNumericValue(
                value = def.formatValue(value),
                unit = def.unit,
                fontSize = (52f * fontScale).coerceIn(38f, 64f).sp,
                unitFontSize = (17f * fontScale).coerceIn(13f, 22f).sp,
                color = if (accent == palette.critical || accent == palette.warning) accent else palette.textPrimary
            )

            OemProgressBar(
                fraction = def.progressFraction(value),
                color = accent,
                height = 6.dp,
                animate = animate
            )
        }
    }
}

@Composable
private fun resolveMetricAccent(pidId: ObdPidId, value: Double?, profile: UnifiedVehicleProfile): Color {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    if (value == null) return theme.accent
    return when (pidId) {
        ObdPidId.COOLANT_TEMP -> when {
            value >= profile.coolantCriticalC -> palette.critical
            value >= profile.coolantWarningC -> palette.warning
            value < 60.0 -> if (theme.isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
            else -> palette.ok
        }
        ObdPidId.BATTERY_VOLTAGE -> when {
            value < 12.2 || value > 15.0 -> palette.critical
            value < 13.0 -> palette.warning
            else -> palette.ok
        }
        ObdPidId.RPM -> when {
            value >= profile.redlineRpm * 0.90 -> palette.critical
            value >= profile.redlineRpm * 0.78 -> palette.warning
            else -> theme.accent
        }
        ObdPidId.FUEL_LEVEL_LITERS -> when {
            value < 7.0 -> palette.critical
            value < 12.0 -> palette.warning
            else -> palette.ok
        }
        ObdPidId.ESTIMATED_RANGE -> when {
            value < 60.0 -> palette.critical
            value < 110.0 -> palette.warning
            else -> palette.ok
        }
        else -> theme.accent
    }
}

@Composable
private fun PidPickerDialog(
    currentPid: ObdPidId,
    supportedMode01Pids: Set<Int>,
    onSelect: (ObdPidId) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val sortedPids = remember(supportedMode01Pids) {
        ObdPidCatalog.all.sortedByDescending { def ->
            def.isDerived || def.id == ObdPidId.BATTERY_VOLTAGE ||
                supportedMode01Pids.isEmpty() || (def.mode01Pid in supportedMode01Pids)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = "Escolher Sensor do Slot",
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sortedPids, key = { it.id.name }) { def ->
                    val isSupported = def.isDerived ||
                        def.id == ObdPidId.BATTERY_VOLTAGE ||
                        supportedMode01Pids.isEmpty() ||
                        (def.mode01Pid in supportedMode01Pids)
                    val isSelected = def.id == currentPid
                    val shape = RoundedCornerShape(14.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (isSelected) theme.accentSoft else palette.surfaceElevated)
                            .border(
                                1.dp,
                                if (isSelected) theme.accent else palette.border,
                                shape
                            )
                            .clickable { onSelect(def.id) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = def.label,
                                color = if (isSupported) palette.textPrimary else palette.textTertiary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp
                            )
                            val meta = buildString {
                                append(def.unit.ifBlank { "—" })
                                if (def.command != null) append(" • PID ${def.command}")
                                else append(" • Calculado")
                                if (!isSupported) append(" • não detectado neste carro")
                            }
                            Text(
                                text = meta,
                                color = palette.textSecondary,
                                fontFamily = theme.uiFont,
                                fontSize = 11.5.sp
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selecionado",
                                tint = theme.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = theme.accent)
            }
        }
    )
}
