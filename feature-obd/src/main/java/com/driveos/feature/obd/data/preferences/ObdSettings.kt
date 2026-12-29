package com.driveos.feature.obd.data.preferences

import com.driveos.core.telemetry.SpeedSourcePreference
import com.driveos.feature.obd.domain.model.AlertType
import com.driveos.feature.obd.domain.model.DashboardLayoutPreset
import com.driveos.feature.obd.domain.model.TripSnapshot
import com.driveos.feature.obd.domain.model.TripSummaryRecord
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.obd.model.SimulatorScenario

enum class RangeCalculationMode(val id: String, val label: String) {
    AVERAGE_CONSUMPTION("average", "Consumo médio"),
    INSTANT_CONSUMPTION("instant", "Consumo instantâneo");

    companion object {
        fun fromId(id: String?): RangeCalculationMode =
            entries.firstOrNull { it.id == id } ?: AVERAGE_CONSUMPTION
    }
}

enum class ClusterFontScale(val id: String, val label: String, val factor: Float) {
    COMPACT("compact", "Compacto", 0.86f),
    NORMAL("normal", "Normal", 1.0f),
    LARGE("large", "Grande", 1.14f);

    companion object {
        fun fromId(id: String?): ClusterFontScale =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

data class ObdSettings(
    val showObdOnHome: Boolean = true,
    val layoutPreset: DashboardLayoutPreset = DashboardLayoutPreset.CLUSTER,
    val clusterSlots: List<ObdPidId> = DEFAULT_CLUSTER_SLOTS,
    val techGridSlots: List<ObdPidId> = DEFAULT_TECH_GRID_SLOTS,
    val minimalSlots: List<ObdPidId> = DEFAULT_MINIMAL_SLOTS,
    val lastDeviceAddress: String = "",
    val lastDeviceName: String = "",
    val autoReconnectOnStart: Boolean = true,
    val cloneCompatMode: Boolean = false,
    val backgroundMonitoringEnabled: Boolean = true,
    val criticalAlertAudioEnabled: Boolean = true,
    val disabledAlertTypes: Set<AlertType> = emptySet(),
    val simulatorEnabled: Boolean = false,
    val simulatorScenario: SimulatorScenario = SimulatorScenario.NORMAL_DRIVE,
    val speedSourcePreference: SpeedSourcePreference = SpeedSourcePreference.AUTO_OBD_FIRST,
    val rangeCalculationMode: RangeCalculationMode = RangeCalculationMode.AVERAGE_CONSUMPTION,
    val clusterFontScale: ClusterFontScale = ClusterFontScale.NORMAL,
    val savedTripSnapshot: TripSnapshot = TripSnapshot(),
    val tripHistory: List<TripSummaryRecord> = emptyList()
) {
    fun slotsFor(preset: DashboardLayoutPreset): List<ObdPidId> = when (preset) {
        DashboardLayoutPreset.CLUSTER -> clusterSlots
        DashboardLayoutPreset.TECH_GRID -> techGridSlots
        DashboardLayoutPreset.MINIMAL_ROAD -> minimalSlots
    }

    val activeSlots: List<ObdPidId>
        get() = slotsFor(layoutPreset)

    companion object {
        val DEFAULT_CLUSTER_SLOTS = listOf(
            ObdPidId.RPM,
            ObdPidId.SPEED,
            ObdPidId.COOLANT_TEMP,
            ObdPidId.BATTERY_VOLTAGE,
            ObdPidId.INSTANT_FUEL,
            ObdPidId.ENGINE_LOAD
        )

        val DEFAULT_TECH_GRID_SLOTS = listOf(
            ObdPidId.RPM,
            ObdPidId.SPEED,
            ObdPidId.COOLANT_TEMP,
            ObdPidId.BATTERY_VOLTAGE,
            ObdPidId.ENGINE_LOAD,
            ObdPidId.THROTTLE_POS,
            ObdPidId.MAP_PRESSURE,
            ObdPidId.INTAKE_TEMP
        )

        val DEFAULT_MINIMAL_SLOTS = listOf(
            ObdPidId.SPEED,
            ObdPidId.COOLANT_TEMP,
            ObdPidId.BATTERY_VOLTAGE,
            ObdPidId.INSTANT_FUEL
        )
    }
}
