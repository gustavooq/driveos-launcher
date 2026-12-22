package com.driveos.feature.gps.domain.radar

import com.driveos.core.telemetry.ActiveRadarAlert
import com.driveos.core.telemetry.LocationSnapshot
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Evaluates vehicle position and heading against local radars:
 * - Within [alertDistanceMeters] (300 / 500 / 800 m)
 * - Ahead of vehicle (relative angle ±35° when speed >= 5 km/h)
 * - Matching road direction (±35° for SINGLE_DIRECTION, ±35° or 180°±35° for BI_DIRECTIONAL)
 */
object RadarProximityEngine {

    const val HEADING_TOLERANCE_DEG = 35f
    const val MIN_MOVING_SPEED_KMH = 5

    fun findClosestAlert(
        location: LocationSnapshot,
        radars: List<RadarPoint>,
        alertDistanceMeters: Int = 500
    ): ActiveRadarAlert? {
        if (!location.hasFix || radars.isEmpty()) return null

        val maxDist = alertDistanceMeters.coerceIn(100, 2000).toDouble()
        val isMoving = location.speedKmh >= MIN_MOVING_SPEED_KMH

        var bestPoint: RadarPoint? = null
        var bestDist = Double.MAX_VALUE

        for (radar in radars) {
            val dist = RadarDeduplicator.haversineMeters(
                location.latitude,
                location.longitude,
                radar.lat,
                radar.lng
            )
            if (dist > maxDist || dist >= bestDist) continue

            if (isMoving) {
                val bearingToRadar = bearingDegrees(
                    location.latitude,
                    location.longitude,
                    radar.lat,
                    radar.lng
                )
                val aheadDiff = angularDifference(location.bearingDeg, bearingToRadar)
                if (aheadDiff > HEADING_TOLERANCE_DEG) continue

                if (!matchesRoadDirection(location.bearingDeg, radar)) continue
            }

            bestDist = dist
            bestPoint = radar
        }

        val chosen = bestPoint ?: return null
        val isOverspeeding = chosen.speedLimitKmh > 0 && location.speedKmh > chosen.speedLimitKmh
        return ActiveRadarAlert(
            radarId = chosen.id,
            type = chosen.type,
            speedLimitKmh = chosen.speedLimitKmh,
            distanceMeters = bestDist.roundToInt().coerceAtLeast(0),
            currentSpeedKmh = location.speedKmh,
            isOverspeeding = isOverspeeding
        )
    }

    fun filterWithinRadius(
        lat: Double,
        lng: Double,
        radars: List<RadarPoint>,
        radiusMeters: Double = 5_000.0
    ): List<RadarPoint> {
        if (radars.isEmpty()) return emptyList()
        return radars.filter {
            RadarDeduplicator.haversineMeters(lat, lng, it.lat, it.lng) <= radiusMeters
        }
    }

    internal fun matchesRoadDirection(vehicleBearingDeg: Float, radar: RadarPoint): Boolean {
        return when (radar.dirType) {
            RadarDirType.ALL_DIRECTIONS -> true
            RadarDirType.SINGLE_DIRECTION ->
                angularDifference(vehicleBearingDeg, radar.directionDeg) <= HEADING_TOLERANCE_DEG
            RadarDirType.BI_DIRECTIONAL -> {
                val forward = angularDifference(vehicleBearingDeg, radar.directionDeg)
                val opposite = angularDifference(vehicleBearingDeg, (radar.directionDeg + 180f) % 360f)
                forward <= HEADING_TOLERANCE_DEG || opposite <= HEADING_TOLERANCE_DEG
            }
        }
    }

    internal fun bearingDegrees(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val dLng = Math.toRadians(lng2 - lng1)
        val y = sin(dLng) * cos(rLat2)
        val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLng)
        var deg = Math.toDegrees(atan2(y, x)).toFloat()
        if (deg < 0f) deg += 360f
        return deg
    }

    internal fun angularDifference(a: Float, b: Float): Float {
        val diff = abs(a - b) % 360f
        return if (diff > 180f) 360f - diff else diff
    }
}
