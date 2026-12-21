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
    val activeAlerts: List<GlobalObdAlert> = emptyList()
)
