package com.driveos.core.telemetry

import kotlinx.coroutines.flow.StateFlow

enum class SpeedSource {
    OBD,
    GPS,
    NONE
}

enum class SpeedSourcePreference(val id: String, val label: String) {
    AUTO_OBD_FIRST("auto_obd_first", "Automático (OBD → GPS)"),
    GPS_ONLY("gps_only", "Somente GPS");

    companion object {
        fun fromId(id: String?): SpeedSourcePreference =
            entries.firstOrNull { it.id == id } ?: AUTO_OBD_FIRST
    }
}

data class TelemetrySnapshot(
    val speedKmh: Int = 0,
    val source: SpeedSource = SpeedSource.NONE,
    val hasSignal: Boolean = false,
    val showVehicleImage: Boolean = true,
    val isSignalLostWhileMoving: Boolean = false
)

data class LocationSnapshot(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val bearingDeg: Float = 0f,
    val speedKmh: Int = 0,
    val accuracyMeters: Float = 0f,
    val timestampMs: Long = 0L,
    val hasFix: Boolean = false
)

interface TelemetrySource {
    val telemetry: StateFlow<TelemetrySnapshot>
    fun start()
    fun stop()
}

interface LocationSnapshotSource {
    val locationFlow: StateFlow<LocationSnapshot>
}
