package com.driveos.core.telemetry

data class ObdSpeedReading(
    val speedKmh: Int,
    val timestampMs: Long
)

data class GlobalObdAlert(
    val id: String,
    val title: String,
    val message: String,
    val metricBadge: String,
    val isCritical: Boolean,
    val opensDiagnostics: Boolean
)

data class ObdHomeTelemetry(
    val isConnected: Boolean = false,
    val isStreaming: Boolean = false,
    val isSimulator: Boolean = false,
    val speedKmh: Int? = null,
    val rpm: Int? = null,
    val coolantTempC: Int? = null,
    val batteryVoltage: Double? = null,
    val instantFuelKmL: Double? = null,
    val averageFuelKmL: Double? = null,
    val fuelLiters: Double? = null,
    val fuelLevelPct: Int? = null,
    val estimatedRangeKm: Int? = null,
    val tripDistanceKm: Double = 0.0,
    val tripElapsedSeconds: Double = 0.0,
    val tripAverageSpeedKmh: Double = 0.0,
    val longTermDistanceKm: Double = 0.0,
    val longTermElapsedSeconds: Double = 0.0,
    val longTermAverageSpeedKmh: Double = 0.0,
    val longTermAverageFuelKmL: Double? = null,
    val activeAlerts: List<GlobalObdAlert> = emptyList()
)
