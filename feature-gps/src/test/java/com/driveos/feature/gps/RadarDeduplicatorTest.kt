package com.driveos.feature.gps

import com.driveos.core.telemetry.RadarType
import com.driveos.feature.gps.domain.radar.RadarDeduplicator
import com.driveos.feature.gps.domain.radar.RadarPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class RadarDeduplicatorTest {

    @Test
    fun removesOsmDuplicateWithin35MetersAndPrefersImported() {
        val osm = listOf(
            RadarPoint("osm1", -23.56140, -46.65590, RadarType.FIXED_SPEED, 50, source = RadarPoint.SOURCE_OSM)
        )
        // ~15m away
        val imported = listOf(
            RadarPoint("imp1", -23.56150, -46.65595, RadarType.FIXED_SPEED, 60, source = RadarPoint.SOURCE_IMPORTED)
        )

        val merged = RadarDeduplicator.merge(osm, imported)
        assertEquals(1, merged.size)
        assertEquals("imp1", merged[0].id)
        assertEquals(60, merged[0].speedLimitKmh)
    }

    @Test
    fun keepsDifferentTypesEvenWhenClose() {
        val osm = listOf(
            RadarPoint("osm1", -23.56140, -46.65590, RadarType.RED_LIGHT_CAMERA, 50, source = RadarPoint.SOURCE_OSM)
        )
        val imported = listOf(
            RadarPoint("imp1", -23.56142, -46.65591, RadarType.FIXED_SPEED, 60, source = RadarPoint.SOURCE_IMPORTED)
        )

        val merged = RadarDeduplicator.merge(osm, imported)
        assertEquals(2, merged.size)
    }

    @Test
    fun keepsPointsFartherThan35Meters() {
        val osm = listOf(
            RadarPoint("osm1", -23.56140, -46.65590, RadarType.FIXED_SPEED, 60, source = RadarPoint.SOURCE_OSM)
        )
        // ~111m north
        val imported = listOf(
            RadarPoint("imp1", -23.56040, -46.65590, RadarType.FIXED_SPEED, 60, source = RadarPoint.SOURCE_IMPORTED)
        )

        val merged = RadarDeduplicator.merge(osm, imported)
        assertEquals(2, merged.size)
    }
}
