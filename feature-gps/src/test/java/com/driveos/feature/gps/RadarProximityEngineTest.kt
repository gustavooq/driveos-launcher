package com.driveos.feature.gps

import com.driveos.core.telemetry.LocationSnapshot
import com.driveos.core.telemetry.RadarType
import com.driveos.feature.gps.domain.radar.RadarDirType
import com.driveos.feature.gps.domain.radar.RadarPoint
import com.driveos.feature.gps.domain.radar.RadarProximityEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarProximityEngineTest {

    @Test
    fun triggersAlertForRadarAheadAndRespectsOverspeed() {
        // Vehicle moving North (0 deg) at 72 km/h
        val vehicle = LocationSnapshot(
            latitude = -23.5650,
            longitude = -46.6559,
            bearingDeg = 0f,
            speedKmh = 72,
            hasFix = true
        )
        // ~333m north, single direction north, limit 60
        val radar = RadarPoint(
            id = "r1",
            lat = -23.5620,
            lng = -46.6559,
            type = RadarType.FIXED_SPEED,
            speedLimitKmh = 60,
            dirType = RadarDirType.SINGLE_DIRECTION,
            directionDeg = 0f
        )

        val alert500 = RadarProximityEngine.findClosestAlert(vehicle, listOf(radar), alertDistanceMeters = 500)
        assertNotNull(alert500)
        assertTrue(alert500!!.isOverspeeding)
        assertEquals(60, alert500.speedLimitKmh)

        val alert300 = RadarProximityEngine.findClosestAlert(vehicle, listOf(radar), alertDistanceMeters = 300)
        assertNull(alert300)
    }

    @Test
    fun ignoresOppositeLaneSingleDirectionRadar() {
        val vehicle = LocationSnapshot(
            latitude = -23.5650,
            longitude = -46.6559,
            bearingDeg = 0f,
            speedKmh = 50,
            hasFix = true
        )
        // Radar ahead, but pointing South (180 deg)
        val oppositeRadar = RadarPoint(
            id = "r_opp",
            lat = -23.5630,
            lng = -46.6559,
            type = RadarType.FIXED_SPEED,
            speedLimitKmh = 60,
            dirType = RadarDirType.SINGLE_DIRECTION,
            directionDeg = 180f
        )

        val alert = RadarProximityEngine.findClosestAlert(vehicle, listOf(oppositeRadar), alertDistanceMeters = 500)
        assertNull(alert)
    }

    @Test
    fun triggersBiDirectionalRadarInBothDirectionsAndNotOverspeedUnderLimit() {
        val vehicle = LocationSnapshot(
            latitude = -23.5650,
            longitude = -46.6559,
            bearingDeg = 0f,
            speedKmh = 55,
            hasFix = true
        )
        val biRadar = RadarPoint(
            id = "r_bi",
            lat = -23.5630,
            lng = -46.6559,
            type = RadarType.FIXED_SPEED,
            speedLimitKmh = 60,
            dirType = RadarDirType.BI_DIRECTIONAL,
            directionDeg = 180f
        )

        val alert = RadarProximityEngine.findClosestAlert(vehicle, listOf(biRadar), alertDistanceMeters = 500)
        assertNotNull(alert)
        assertFalse(alert!!.isOverspeeding)
    }

    @Test
    fun ignoresRadarBehindVehicle() {
        val vehicle = LocationSnapshot(
            latitude = -23.5600,
            longitude = -46.6559,
            bearingDeg = 0f,
            speedKmh = 60,
            hasFix = true
        )
        val behindRadar = RadarPoint(
            id = "r_behind",
            lat = -23.5620,
            lng = -46.6559,
            type = RadarType.FIXED_SPEED,
            speedLimitKmh = 50,
            dirType = RadarDirType.ALL_DIRECTIONS
        )

        assertNull(RadarProximityEngine.findClosestAlert(vehicle, listOf(behindRadar), alertDistanceMeters = 500))
    }
}
