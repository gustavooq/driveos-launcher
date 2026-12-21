package com.driveos.launcher

import com.driveos.core.telemetry.ObdSpeedReading
import com.driveos.core.telemetry.SpeedSource
import com.driveos.core.telemetry.SpeedSourcePreference
import com.driveos.core.telemetry.TelemetrySnapshot
import com.driveos.launcher.service.location.CompositeTelemetrySource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CompositeTelemetrySourceTest {

    @Test
    fun autoObdFirst_withFreshObdAndNoGps_emitsObdSpeed() = runTest {
        var now = 10_000L
        val gpsFlow = MutableStateFlow(TelemetrySnapshot(hasSignal = false, source = SpeedSource.NONE))
        val obdFlow = MutableStateFlow<ObdSpeedReading?>(ObdSpeedReading(speedKmh = 64, timestampMs = 8_500L))
        val prefFlow = MutableStateFlow(SpeedSourcePreference.AUTO_OBD_FIRST)

        val source = CompositeTelemetrySource(
            gpsTelemetryFlow = gpsFlow,
            obdSpeedFlow = obdFlow,
            preferenceFlow = prefFlow,
            obdFreshnessMs = 3_000L,
            nowProvider = { now },
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        source.start()
        runCurrent()

        val snap = source.telemetry.value
        assertEquals(SpeedSource.OBD, snap.source)
        assertEquals(64, snap.speedKmh)
        assertTrue(snap.hasSignal)
        assertFalse(snap.showVehicleImage)

        // Exact freshness boundary (age == 3_000L) stays OBD
        now = 11_500L
        advanceTimeBy(500L)
        runCurrent()
        assertEquals(SpeedSource.OBD, source.telemetry.value.source)
        assertEquals(64, source.telemetry.value.speedKmh)

        source.stop()
    }

    @Test
    fun autoObdFirst_whenObdBecomesStaleOrNull_fallsBackToGps() = runTest {
        var now = 10_000L
        val gpsFlow = MutableStateFlow(
            TelemetrySnapshot(
                speedKmh = 48,
                source = SpeedSource.GPS,
                hasSignal = true,
                showVehicleImage = false
            )
        )
        val obdFlow = MutableStateFlow<ObdSpeedReading?>(ObdSpeedReading(speedKmh = 52, timestampMs = 9_500L))
        val prefFlow = MutableStateFlow(SpeedSourcePreference.AUTO_OBD_FIRST)

        val source = CompositeTelemetrySource(
            gpsTelemetryFlow = gpsFlow,
            obdSpeedFlow = obdFlow,
            preferenceFlow = prefFlow,
            obdFreshnessMs = 3_000L,
            nowProvider = { now },
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        source.start()
        runCurrent()
        assertEquals(SpeedSource.OBD, source.telemetry.value.source)
        assertEquals(52, source.telemetry.value.speedKmh)

        // Advance past 3_000L freshness window (age == 3_500L)
        now = 13_000L
        advanceTimeBy(500L)
        runCurrent()
        assertEquals(SpeedSource.GPS, source.telemetry.value.source)
        assertEquals(48, source.telemetry.value.speedKmh)
        assertTrue(source.telemetry.value.hasSignal)

        // Fresh OBD returns, then becomes null -> falls back to GPS immediately
        obdFlow.value = ObdSpeedReading(speedKmh = 55, timestampMs = 13_000L)
        runCurrent()
        assertEquals(SpeedSource.OBD, source.telemetry.value.source)
        assertEquals(55, source.telemetry.value.speedKmh)

        obdFlow.value = null
        runCurrent()
        assertEquals(SpeedSource.GPS, source.telemetry.value.source)
        assertEquals(48, source.telemetry.value.speedKmh)

        // GPS signal lost -> reports NONE
        gpsFlow.value = TelemetrySnapshot(hasSignal = false, source = SpeedSource.NONE, showVehicleImage = true)
        runCurrent()
        assertEquals(SpeedSource.NONE, source.telemetry.value.source)
        assertFalse(source.telemetry.value.hasSignal)

        source.stop()
    }

    @Test
    fun gpsOnly_ignoresFreshObdReadingsAndUsesGpsExclusively() = runTest {
        val now = 20_000L
        val gpsFlow = MutableStateFlow(
            TelemetrySnapshot(
                speedKmh = 37,
                source = SpeedSource.GPS,
                hasSignal = true,
                showVehicleImage = false
            )
        )
        val obdFlow = MutableStateFlow<ObdSpeedReading?>(ObdSpeedReading(speedKmh = 80, timestampMs = 20_000L))
        val prefFlow = MutableStateFlow(SpeedSourcePreference.GPS_ONLY)

        val source = CompositeTelemetrySource(
            gpsTelemetryFlow = gpsFlow,
            obdSpeedFlow = obdFlow,
            preferenceFlow = prefFlow,
            obdFreshnessMs = 3_000L,
            nowProvider = { now },
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        source.start()
        runCurrent()

        assertEquals(SpeedSource.GPS, source.telemetry.value.source)
        assertEquals(37, source.telemetry.value.speedKmh)

        // Switching preference to AUTO_OBD_FIRST switches immediately to fresh OBD
        prefFlow.value = SpeedSourcePreference.AUTO_OBD_FIRST
        runCurrent()
        assertEquals(SpeedSource.OBD, source.telemetry.value.source)
        assertEquals(80, source.telemetry.value.speedKmh)

        source.stop()
    }

    @Test
    fun backwardWallClockJump_resetsAndAcceptsNewObdReadingsImmediately() = runTest {
        var now = 100_000L
        val gpsFlow = MutableStateFlow(
            TelemetrySnapshot(
                speedKmh = 30,
                source = SpeedSource.GPS,
                hasSignal = true,
                showVehicleImage = false
            )
        )
        val obdFlow = MutableStateFlow<ObdSpeedReading?>(ObdSpeedReading(speedKmh = 60, timestampMs = 100_000L))
        val prefFlow = MutableStateFlow(SpeedSourcePreference.AUTO_OBD_FIRST)

        val source = CompositeTelemetrySource(
            gpsTelemetryFlow = gpsFlow,
            obdSpeedFlow = obdFlow,
            preferenceFlow = prefFlow,
            obdFreshnessMs = 3_000L,
            nowProvider = { now },
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        source.start()
        runCurrent()
        assertEquals(SpeedSource.OBD, source.telemetry.value.source)
        assertEquals(60, source.telemetry.value.speedKmh)

        // NTP/GPS adjusts wall clock backward before next OBD reading arrives
        now = 50_000L
        advanceTimeBy(500L)
        runCurrent()
        assertEquals(SpeedSource.GPS, source.telemetry.value.source)
        assertEquals(30, source.telemetry.value.speedKmh)

        // Next OBD reading arrives with the corrected (smaller) timestamp
        obdFlow.value = ObdSpeedReading(speedKmh = 42, timestampMs = 50_000L)
        runCurrent()
        assertEquals(SpeedSource.OBD, source.telemetry.value.source)
        assertEquals(42, source.telemetry.value.speedKmh)

        source.stop()
    }
}
