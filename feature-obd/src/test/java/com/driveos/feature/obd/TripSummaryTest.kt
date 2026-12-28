package com.driveos.feature.obd

import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.feature.obd.data.preferences.ObdSettingsRepository
import com.driveos.feature.obd.domain.model.TripState
import com.driveos.feature.obd.domain.model.toSummaryRecordOrNull
import com.driveos.feature.obd.domain.trip.TripComputerEngine
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.obd.model.ObdSnapshot
import com.driveos.feature.obd.obd.protocol.PriorityPollingScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun `trip history cap is 30 items`() {
        assertEquals(30, ObdSettingsRepository.MAX_TRIP_HISTORY)
    }

    @Test
    fun `resetAverageSpeed clears only average speed while preserving distance fuel and peaks`() {
        val engine = TripComputerEngine()
        val profile = UnifiedVehicleProfile(tankCapacityLiters = 55.0)
        // Drive 30 seconds at 72 km/h (0.6 km)
        engine.update(
            ObdSnapshot(values = mapOf(ObdPidId.SPEED to 72.0, ObdPidId.RPM to 2400.0, ObdPidId.COOLANT_TEMP to 91.0)),
            profile,
            nowMs = 1_000L
        )
        val beforeReset = engine.update(
            ObdSnapshot(values = mapOf(ObdPidId.SPEED to 72.0, ObdPidId.RPM to 2400.0, ObdPidId.COOLANT_TEMP to 93.0)),
            profile,
            nowMs = 6_000L
        )
        assertTrue(beforeReset.distanceKm > 0.05)
        assertEquals(72.0, beforeReset.averageSpeedKmh, 1.0)

        val afterReset = engine.resetAverageSpeed(nowMs = 6_500L)
        assertEquals(0.0, afterReset.averageSpeedKmh, 0.001)
        assertEquals(beforeReset.distanceKm, afterReset.distanceKm, 0.0001)
        assertEquals(beforeReset.elapsedSeconds, afterReset.elapsedSeconds, 0.0001)
        assertEquals(93.0, afterReset.maxCoolantC!!, 0.001)
    }

    @Test
    fun `scheduler polls hardware FUEL_LEVEL when derived tank liters or range is visible`() {
        val scheduler = PriorityPollingScheduler()
        val pids = scheduler.resolveActiveHardwarePids(
            visibleDashboardPids = listOf(ObdPidId.FUEL_LEVEL_LITERS, ObdPidId.ESTIMATED_RANGE),
            supportedMode01Pids = setOf(0x0C, 0x0D, 0x05, 0x2F)
        )
        assertTrue(ObdPidId.FUEL_LEVEL in pids)
    }
}
