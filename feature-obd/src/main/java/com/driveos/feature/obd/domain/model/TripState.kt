package com.driveos.feature.obd.domain.model

enum class FuelEstimationMethod(val label: String) {
    ECU_FUEL_RATE("ECU (015E)"),
    MAF("Sensor MAF"),
    MAP_SPEED_DENSITY("MAP Estimado"),
    UNAVAILABLE("Indisponível")
}

data class TripState(
    val distanceKm: Double = 0.0,
    val elapsedSeconds: Double = 0.0,
    val movingSeconds: Double = 0.0,
    val avgSpeedDistanceKm: Double = distanceKm,
    val avgSpeedElapsedSeconds: Double = elapsedSeconds,
    val fuelUsedLiters: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    val maxCoolantC: Double? = null,
    val instantLitersPerHour: Double? = null,
    val instantKmPerL: Double? = null,
    val fuelMethod: FuelEstimationMethod = FuelEstimationMethod.UNAVAILABLE,
    val isCutOffActive: Boolean = false,
    val lastUpdatedEpochMs: Long = 0L
) {
    val averageSpeedKmh: Double
        get() = if (avgSpeedElapsedSeconds > 1.0) (avgSpeedDistanceKm / (avgSpeedElapsedSeconds / 3600.0)) else 0.0

    val averageKmPerL: Double?
        get() = if (fuelUsedLiters > 0.005 && distanceKm > 0.05) {
            (distanceKm / fuelUsedLiters).coerceIn(0.1, 99.9)
        } else {
            null
        }
}

data class TripSnapshot(
    val distanceKm: Double = 0.0,
    val elapsedSeconds: Double = 0.0,
    val movingSeconds: Double = 0.0,
    val fuelUsedLiters: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    val maxCoolantC: Double? = null,
    val lastUpdatedEpochMs: Long = 0L
)

data class TripSummaryRecord(
    val id: Long,
    val endedAtEpochMs: Long,
    val distanceKm: Double,
    val elapsedSeconds: Double,
    val movingSeconds: Double,
    val averageSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val averageKmPerL: Double?,
    val maxCoolantC: Double?
)

fun TripState.toSummaryRecordOrNull(endedAtEpochMs: Long): TripSummaryRecord? {
    val meaningful = distanceKm >= 0.3 || (distanceKm >= 0.1 && elapsedSeconds >= 60.0)
    if (!meaningful) return null
    return TripSummaryRecord(
        id = if (lastUpdatedEpochMs > 0L) lastUpdatedEpochMs else endedAtEpochMs,
        endedAtEpochMs = endedAtEpochMs,
        distanceKm = distanceKm,
        elapsedSeconds = elapsedSeconds,
        movingSeconds = movingSeconds,
        averageSpeedKmh = averageSpeedKmh,
        maxSpeedKmh = maxSpeedKmh,
        averageKmPerL = averageKmPerL,
        maxCoolantC = maxCoolantC
    )
}
