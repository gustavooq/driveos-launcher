package com.driveos.feature.obd.ui.trip

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.driveos.core.ui.components.OemCard
import com.driveos.core.ui.components.OemNumericValue
import com.driveos.core.ui.components.OemStatusBadge
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.obd.domain.model.FuelEstimationMethod
import com.driveos.feature.obd.domain.model.TripSummaryRecord
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.ui.ObdUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ObdTripContent(
    uiState: ObdUiState,
    onResetAverageSpeed: () -> Unit,
    onResetTrip: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenObdSettings: () -> Unit,
    onOpenTripOnMap: (Long?) -> Unit = {}
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val trip = uiState.tripState
    val profile = uiState.vehicleProfile
    var showResetDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero consumption + Quick Flex fuel switcher
        OemCard(contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalGasStation,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "CONSUMO INSTANTÂNEO",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (trip.isCutOffActive) {
                        OemStatusBadge(
                            text = "CUT-OFF • 0 L/h",
                            dotColor = palette.ok
                        )
                    }
                    OemStatusBadge(
                        text = trip.fuelMethod.label,
                        dotColor = when (trip.fuelMethod) {
                            FuelEstimationMethod.ECU_FUEL_RATE, FuelEstimationMethod.MAF -> palette.ok
                            FuelEstimationMethod.MAP_SPEED_DENSITY -> theme.accent
                            FuelEstimationMethod.UNAVAILABLE -> palette.textTertiary
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val showKmPerL = trip.instantKmPerL != null
            val heroValue = when {
                showKmPerL -> formatDec(trip.instantKmPerL!!, 1)
                trip.instantLitersPerHour != null -> formatDec(trip.instantLitersPerHour, 1)
                else -> "--"
            }
            val heroUnit = when {
                showKmPerL -> "km/L"
                trip.instantLitersPerHour != null -> "L/h (parado)"
                else -> "km/L"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                OemNumericValue(
                    value = heroValue,
                    unit = heroUnit,
                    fontSize = 54.sp,
                    unitFontSize = 16.sp,
                    color = if (trip.isCutOffActive) palette.ok else palette.textPrimary
                )

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "MÉDIA DA VIAGEM",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                    OemNumericValue(
                        value = trip.averageKmPerL?.let { formatDec(it, 1) } ?: "--",
                        unit = "km/L",
                        fontSize = 32.sp,
                        unitFontSize = 13.sp
                    )
                }
            }
        }

        // Tank liters + Estimated range row (derived from PID 012F + tank capacity + avg consumption)
        val fuelLiters = uiState.snapshot.values[ObdPidId.FUEL_LEVEL_LITERS]
        val fuelPct = uiState.snapshot.values[ObdPidId.FUEL_LEVEL]
        val estimatedRangeKm = uiState.snapshot.values[ObdPidId.ESTIMATED_RANGE]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OemCard(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "COMBUSTÍVEL NO TANQUE (${profile.tankCapacityLiters.toInt()}L)",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                OemNumericValue(
                    value = fuelLiters?.let { formatDec(it, 1) } ?: "--",
                    unit = if (fuelPct != null) "L (${fuelPct.toInt()}%)" else "L",
                    fontSize = 32.sp,
                    unitFontSize = 13.sp,
                    color = when {
                        fuelLiters == null -> palette.textPrimary
                        fuelLiters < 7.0 -> palette.critical
                        fuelLiters < 12.0 -> palette.warning
                        else -> palette.ok
                    }
                )
            }
            OemCard(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "AUTONOMIA ESTIMADA",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                OemNumericValue(
                    value = estimatedRangeKm?.toInt()?.toString() ?: "--",
                    unit = "km",
                    fontSize = 32.sp,
                    unitFontSize = 13.sp,
                    color = when {
                        estimatedRangeKm == null -> palette.textPrimary
                        estimatedRangeKm < 60.0 -> palette.critical
                        estimatedRangeKm < 110.0 -> palette.warning
                        else -> palette.ok
                    }
                )
            }
        }

        // Trip metrics grid (3x2 landscape)
        val cards = listOf(
            TripMetricItem("Distância", formatDec(trip.distanceKm, 1), "km"),
            TripMetricItem("Combustível Usado", formatDec(trip.fuelUsedLiters, 2), "L"),
            TripMetricItem("Tempo de Viagem", formatDuration(trip.elapsedSeconds), "ativo"),
            TripMetricItem("Em Movimento", formatDuration(trip.movingSeconds), "rodando"),
            TripMetricItem(
                "Velocidade Média / Máx",
                "${trip.averageSpeedKmh.toInt()} / ${trip.maxSpeedKmh.toInt()}",
                "km/h"
            ),
            TripMetricItem(
                "Temp. Máx. da Água",
                trip.maxCoolantC?.toInt()?.toString() ?: "--",
                "°C",
                highlightColor = trip.maxCoolantC?.let { c ->
                    when {
                        c >= profile.coolantCriticalC -> palette.critical
                        c >= profile.coolantWarningC -> palette.warning
                        else -> null
                    }
                }
            )
        )

        cards.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { item ->
                    OemCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Text(
                            text = item.label.uppercase(),
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 0.6.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OemNumericValue(
                            value = item.value,
                            unit = item.unit,
                            fontSize = 32.sp,
                            unitFontSize = 13.sp,
                            color = item.highlightColor ?: palette.textPrimary
                        )
                    }
                }
            }
        }

        // Resumo da última viagem & histórico (dedicado na aba OBD-II, sem interromper a Home)
        val tripHistory = uiState.settings.tripHistory
        if (tripHistory.isNotEmpty()) {
            TripSummaryHistoryCard(
                history = tripHistory,
                onClearHistory = onClearHistory,
                onOpenTripOnMap = onOpenTripOnMap
            )
        }

        // Footer actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Calibração: ${profile.fuelCalibrationPercent}% • Motor ${formatDec(profile.displacementLiters, 1)}L • Tanque ${profile.tankCapacityLiters.toInt()}L",
                    color = palette.textPrimary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
                Text(
                    text = "Salva automaticamente a cada 30 s. Ajuste tanque, cilindrada e calibração na aba OBD-II dos Ajustes.",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onResetAverageSpeed,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Zerar vel. média", color = palette.textPrimary, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onOpenObdSettings,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ajustes", color = palette.textPrimary, fontSize = 12.sp)
                }
                Button(
                    onClick = { showResetDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceElevated,
                        contentColor = palette.textPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Zerar Viagem", fontSize = 12.sp)
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Zerar viagem atual?") },
            text = {
                Text(
                    "Distância, tempo, consumo médio e máxima de temperatura serão zerados e os alertas silenciados voltarão a ficar ativos."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetTrip()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.accent,
                        contentColor = theme.onAccent
                    )
                ) {
                    Text("Zerar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancelar", color = palette.textSecondary)
                }
            }
        )
    }
}

private data class TripMetricItem(
    val label: String,
    val value: String,
    val unit: String,
    val highlightColor: Color? = null
)

private fun formatDec(v: Double, decimals: Int): String {
    return String.format(Locale.US, "%.${decimals}f", v).replace('.', ',')
}

private fun formatDuration(totalSeconds: Double): String {
    val sec = totalSeconds.toLong().coerceAtLeast(0L)
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) {
        String.format(Locale.US, "%dh%02d", h, m)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

@Composable
private fun TripSummaryHistoryCard(
    history: List<TripSummaryRecord>,
    onClearHistory: () -> Unit,
    onOpenTripOnMap: (Long?) -> Unit
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    val latest = history.first()
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    OemCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "RESUMO DA ÚLTIMA VIAGEM (${history.size}/30)",
                    color = palette.textSecondary,
                    fontFamily = theme.uiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = "Encerrada em ${dateFmt.format(Date(latest.endedAtEpochMs))}",
                    color = palette.textTertiary,
                    fontFamily = theme.uiFont,
                    fontSize = 11.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onOpenTripOnMap(latest.id) }) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Ver no mapa",
                        color = theme.accent,
                        fontFamily = theme.uiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = onClearHistory) {
                    Text(
                        text = "Limpar histórico",
                        color = palette.textSecondary,
                        fontFamily = theme.uiFont,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TripSummaryStatCell(
                label = "DISTÂNCIA",
                value = "${formatDec(latest.distanceKm, 1)} km",
                modifier = Modifier.weight(1f)
            )
            TripSummaryStatCell(
                label = "TEMPO",
                value = formatDuration(latest.elapsedSeconds),
                modifier = Modifier.weight(1f)
            )
            TripSummaryStatCell(
                label = "VEL. MÉDIA / MÁX",
                value = "${latest.averageSpeedKmh.toInt()} / ${latest.maxSpeedKmh.toInt()} km/h",
                modifier = Modifier.weight(1.2f)
            )
            TripSummaryStatCell(
                label = "MÉDIA / ÁGUA MÁX",
                value = "${latest.averageKmPerL?.let { "${formatDec(it, 1)} km/L" } ?: "--"} • ${latest.maxCoolantC?.toInt()?.let { "${it}°C" } ?: "--"}",
                modifier = Modifier.weight(1.3f)
            )
        }

        if (history.size > 1) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "HISTÓRICO DE VIAGENS (${history.size - 1} ANTERIORES)",
                color = palette.textTertiary,
                fontFamily = theme.uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.7.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                history.drop(1).forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceElevated)
                            .clickable { onOpenTripOnMap(item.id) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateFmt.format(Date(item.endedAtEpochMs)),
                            color = palette.textSecondary,
                            fontFamily = theme.uiFont,
                            fontSize = 12.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${formatDec(item.distanceKm, 1)} km • ${formatDuration(item.elapsedSeconds)} • Méd ${item.averageSpeedKmh.toInt()} km/h • Máx ${item.maxSpeedKmh.toInt()} km/h",
                                color = palette.textPrimary,
                                fontFamily = theme.uiFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp
                            )
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = "Ver rota no mapa",
                                tint = theme.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TripSummaryStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalDriveOsTheme.current
    val palette = theme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceElevated)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = palette.textTertiary,
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = palette.textPrimary,
            fontFamily = theme.uiFont,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}
