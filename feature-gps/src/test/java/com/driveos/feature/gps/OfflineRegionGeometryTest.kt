package com.driveos.feature.gps

import com.driveos.feature.gps.data.offline.OfflineMapGeometry
import com.driveos.feature.gps.data.offline.OfflineRadiusOption
import com.driveos.feature.gps.data.offline.SavedOfflineRegion
import com.driveos.feature.gps.data.preferences.GpsSettingsRepository
import com.driveos.feature.gps.domain.routing.GeoPoint
import com.driveos.feature.gps.domain.routing.PlaceSearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineRegionGeometryTest {

    @Test
    fun `computeBoundingBox scales with 10 20 30 and 50 km radius options`() {
        val b10 = OfflineMapGeometry.computeBoundingBox(-23.5505, -46.6333, OfflineRadiusOption.KM_10.radiusKm.toDouble())
        val b50 = OfflineMapGeometry.computeBoundingBox(-23.5505, -46.6333, OfflineRadiusOption.KM_50.radiusKm.toDouble())
        assertTrue(b10.north > -23.5505 && b10.south < -23.5505)
        assertTrue(b10.east > -46.6333 && b10.west < -46.6333)
        assertTrue((b50.north - b50.south) > (b10.north - b10.south) * 4.5)
    }

    @Test
    fun `isRouteCoveredByRegions detects routes inside and outside saved regions`() {
        val spRegion = SavedOfflineRegion(
            id = 1L,
            name = "São Paulo",
            radiusKm = 20,
            centerLat = -23.5505,
            centerLng = -46.6333,
            sizeBytes = 35L * 1024 * 1024
        )
        val localRoute = listOf(
            GeoPoint(-23.5505, -46.6333),
            GeoPoint(-23.5614, -46.6559)
        )
        val highwayRoute = listOf(
            GeoPoint(-23.5505, -46.6333),
            GeoPoint(-22.9068, -43.1729) // Rio de Janeiro
        )
        assertTrue(OfflineMapGeometry.isRouteCoveredByRegions(localRoute, listOf(spRegion)))
        assertFalse(OfflineMapGeometry.isRouteCoveredByRegions(highwayRoute, listOf(spRegion)))
        assertFalse(OfflineMapGeometry.isRouteCoveredByRegions(localRoute, emptyList()))
    }

    @Test
    fun `mergeRecentDestination deduplicates and caps at 5 items`() {
        var list = emptyList<PlaceSearchResult>()
        for (i in 1..7) {
            list = GpsSettingsRepository.mergeRecentDestination(
                list,
                PlaceSearchResult("Destino $i", "Rua $i", -23.5 + i * 0.01, -46.6 + i * 0.01)
            )
        }
        assertEquals(5, list.size)
        assertEquals("Destino 7", list.first().displayName)

        // Adding duplicate moves it to top without exceeding 5
        list = GpsSettingsRepository.mergeRecentDestination(
            list,
            PlaceSearchResult("Destino 5", "Rua 5", -23.45, -46.55)
        )
        assertEquals(5, list.size)
        assertEquals("Destino 5", list.first().displayName)
    }
}
