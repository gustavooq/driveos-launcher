package com.driveos.feature.obd

import com.driveos.feature.obd.domain.model.TripState
import com.driveos.feature.obd.domain.model.toSummaryRecordOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TripSummaryTest {

    @Test
    fun `ignores tiny non-meaningful trips below distance threshold`() {
        val tiny = TripState(distanceKm = 0.05, elapsedSeconds = 20.0, movingSeconds = 10.0)
        assertNull(tiny.toSummaryRecordOrNull(endedAtEpochMs = 1_700_000_000_000L))
    }

    @Test
    fun `creates summary record with distance time average speed peaks and coolant`() {
        val trip = TripState(
            distanceKm = 12.5,
            elapsedSeconds = 900.0,
            movingSeconds = 820.0,
            fuelUsedLiters = 1.0,
            maxSpeedKmh = 94.0,
            maxCoolantC = 92.0,
            lastUpdatedEpochMs = 1_735_000_000_000L
        )
        val summary = trip.toSummaryRecordOrNull(endedAtEpochMs = 1_735_000_010_000L)
        assertNotNull(summary)
        summary!!
        assertEquals(12.5, summary.distanceKm, 0.001)
        assertEquals(900.0, summary.elapsedSeconds, 0.001)
        assertEquals(50.0, summary.averageSpeedKmh, 0.1)
        assertEquals(94.0, summary.maxSpeedKmh, 0.001)
        assertEquals(12.5, summary.averageKmPerL!!, 0.01)
        assertEquals(92.0, summary.maxCoolantC!!, 0.001)
    }
}
