package com.driveos.launcher

import com.driveos.core.telemetry.SpeedSource
import com.driveos.launcher.service.location.SpeedStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedStateMachineTest {

    @Test
    fun initialTickWithoutSignal_showsVehicleImage() {
        val sm = SpeedStateMachine()
        val snap = sm.onTick(nowMs = 1_000L)
        assertTrue(snap.showVehicleImage)
        assertFalse(snap.hasSignal)
        assertEquals(SpeedSource.NONE, snap.source)
        assertFalse(snap.isSignalLostWhileMoving)
    }

    @Test
    fun hysteresis_staysVehicleUntilOver8_thenHoldsSpeedUntilBelow3For5Seconds() {
        val sm = SpeedStateMachine()

        // 5 km/h should NOT switch to moving (GPS noise)
        val noise = sm.onSpeedSample(rawSpeedKmh = 5, nowMs = 1_000L, source = SpeedSource.GPS)
        assertTrue(noise.showVehicleImage)
        assertEquals(SpeedSource.GPS, noise.source)

        // 12 km/h switches to moving
        val moving = sm.onSpeedSample(rawSpeedKmh = 12, nowMs = 2_000L, source = SpeedSource.OBD)
        assertFalse(moving.showVehicleImage)
        assertEquals(12, moving.speedKmh)
        assertEquals(SpeedSource.OBD, moving.source)

        // Dropping to 2 km/h for 3 seconds should stay in speedometer mode
        val stoppedBrief1 = sm.onSpeedSample(rawSpeedKmh = 2, nowMs = 3_000L, source = SpeedSource.OBD)
        val stoppedBrief2 = sm.onSpeedSample(rawSpeedKmh = 0, nowMs = 6_000L, source = SpeedSource.OBD)
        assertFalse(stoppedBrief1.showVehicleImage)
        assertEquals(0, stoppedBrief1.speedKmh)
        assertFalse(stoppedBrief2.showVehicleImage)

        // Reaching 5 seconds below 3 km/h returns to vehicle image
        val returned = sm.onSpeedSample(rawSpeedKmh = 0, nowMs = 8_000L, source = SpeedSource.OBD)
        assertTrue(returned.showVehicleImage)
        assertEquals(SpeedSource.OBD, returned.source)
    }

    @Test
    fun signalLostWhileMoving_showsDashedThenReturnsToVehicleAfter30s() {
        val sm = SpeedStateMachine()
        sm.onSpeedSample(rawSpeedKmh = 60, nowMs = 10_000L, source = SpeedSource.GPS)

        // Within 5s: still valid
        val stillValid = sm.onTick(nowMs = 14_000L)
        assertTrue(stillValid.hasSignal)
        assertEquals(SpeedSource.GPS, stillValid.source)
        assertFalse(stillValid.isSignalLostWhileMoving)
        assertEquals(60, stillValid.speedKmh)

        // At 16s (6s without signal while moving): shows "-- km/h"
        val lost = sm.onTick(nowMs = 16_000L)
        assertFalse(lost.hasSignal)
        assertEquals(SpeedSource.NONE, lost.source)
        assertTrue(lost.isSignalLostWhileMoving)
        assertFalse(lost.showVehicleImage)

        // At 41s (31s without signal): returns to vehicle image
        val timeout = sm.onTick(nowMs = 41_000L)
        assertFalse(timeout.hasSignal)
        assertEquals(SpeedSource.NONE, timeout.source)
        assertFalse(timeout.isSignalLostWhileMoving)
        assertTrue(timeout.showVehicleImage)
    }

    @Test
    fun configurableStopHoldDelay_supports3_10_30_and60Seconds() {
        val options = listOf(3, 10, 30, 60)
        for (seconds in options) {
            val sm = SpeedStateMachine(stopHoldMs = seconds * 1_000L)
            sm.onSpeedSample(rawSpeedKmh = 40, nowMs = 1_000L, source = SpeedSource.GPS)
            val stopped = sm.onSpeedSample(rawSpeedKmh = 0, nowMs = 2_000L, source = SpeedSource.GPS)
            assertFalse("Expected speedometer at stop start for ${seconds}s", stopped.showVehicleImage)

            val justBefore = sm.onSpeedSample(
                rawSpeedKmh = 0,
                nowMs = 2_000L + (seconds * 1_000L) - 100L,
                source = SpeedSource.GPS
            )
            assertFalse("Expected speedometer before ${seconds}s", justBefore.showVehicleImage)

            val atLimit = sm.onSpeedSample(
                rawSpeedKmh = 0,
                nowMs = 2_000L + (seconds * 1_000L),
                source = SpeedSource.GPS
            )
            assertTrue("Expected vehicle image at ${seconds}s", atLimit.showVehicleImage)
        }
    }

    @Test
    fun updateStopHoldMs_appliesLiveDuringStopAndOnTick() {
        val sm = SpeedStateMachine(stopHoldMs = 60_000L)
        sm.onSpeedSample(rawSpeedKmh = 35, nowMs = 1_000L, source = SpeedSource.GPS)
        sm.onSpeedSample(rawSpeedKmh = 0, nowMs = 2_000L, source = SpeedSource.GPS)

        sm.updateStopHoldMs(3_000L)
        val before = sm.onTick(nowMs = 4_900L)
        assertFalse(before.showVehicleImage)

        val after = sm.onTick(nowMs = 5_100L)
        assertTrue(after.showVehicleImage)
    }
}
