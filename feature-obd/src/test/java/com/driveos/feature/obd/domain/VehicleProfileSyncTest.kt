package com.driveos.feature.obd.domain

import com.driveos.core.telemetry.FuelType
import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.feature.obd.domain.alerts.SmartAlertEngine
import com.driveos.feature.obd.domain.model.AlertType
import com.driveos.feature.obd.domain.trip.TripComputerEngine
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.obd.model.ObdSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleProfileSyncTest {

    @Test
    fun `TripComputerEngine immediately reflects UnifiedVehicleProfile fuel switch from GASOLINE_E27 to ETHANOL_E100`() {
        val engine = TripComputerEngine()
        val snap = ObdSnapshot(
            values = mapOf(
                ObdPidId.SPEED to 80.0,
                ObdPidId.RPM to 2400.0,
                ObdPidId.MAF_RATE to 12.0,
                ObdPidId.THROTTLE_POS to 25.0
            )
        )

        val gasProfile = UnifiedVehicleProfile(fuelType = FuelType.GASOLINE_E27)
        val ethanolProfile = gasProfile.copy(fuelType = FuelType.ETHANOL_E100)

        val gasState = engine.update(snap, gasProfile, nowMs = 1_000L)
        val ethanolState = engine.update(snap, ethanolProfile, nowMs = 2_000L)

        assertNotNull(gasState.instantLitersPerHour)
        assertNotNull(ethanolState.instantLitersPerHour)
        assertNotNull(gasState.instantKmPerL)
        assertNotNull(ethanolState.instantKmPerL)

        val expectedRatio = (FuelType.GASOLINE_E27.stoichiometricAfr * FuelType.GASOLINE_E27.densityGramsPerLiter) /
            (FuelType.ETHANOL_E100.stoichiometricAfr * FuelType.ETHANOL_E100.densityGramsPerLiter)

        assertEquals(
            gasState.instantLitersPerHour!! * expectedRatio,
            ethanolState.instantLitersPerHour!!,
            0.01
        )
        assertTrue(ethanolState.instantKmPerL!! < gasState.instantKmPerL!!)
    }

    @Test
    fun `SmartAlertEngine immediately reflects UnifiedVehicleProfile coolant warning threshold change`() {
        val engine = SmartAlertEngine()
        val snap = ObdSnapshot(values = mapOf(ObdPidId.COOLANT_TEMP to 98.0))

        val highThresholdProfile = UnifiedVehicleProfile(coolantWarningC = 105, coolantCriticalC = 112)
        assertTrue(engine.evaluate(snap, highThresholdProfile, nowMs = 0L).activeAlerts.isEmpty())
        assertTrue(engine.evaluate(snap, highThresholdProfile, nowMs = 6_000L).activeAlerts.isEmpty())

        // Lower warning threshold below current coolant temp -> debounce starts immediately and fires after 5 s
        val lowThresholdProfile = highThresholdProfile.copy(coolantWarningC = 96, coolantCriticalC = 104)
        assertTrue(engine.evaluate(snap, lowThresholdProfile, nowMs = 10_000L).activeAlerts.isEmpty())
        val triggered = engine.evaluate(snap, lowThresholdProfile, nowMs = 15_000L)
        assertEquals(1, triggered.activeAlerts.size)
        assertEquals(AlertType.COOLANT_HIGH, triggered.activeAlerts.first().type)

        // Raise warning threshold above hysteresis clear (105 - 5 = 100 > 98) -> clears immediately
        val cleared = engine.evaluate(snap, highThresholdProfile, nowMs = 16_000L)
        assertTrue(cleared.activeAlerts.isEmpty())
    }
}
