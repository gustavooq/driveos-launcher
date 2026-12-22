package com.driveos.feature.obd.domain.alerts

import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.feature.obd.domain.model.AlertSeverity
import com.driveos.feature.obd.domain.model.AlertType
import com.driveos.feature.obd.obd.model.MilStatus
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.obd.model.ObdSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartAlertEngineTest {

    @Test
    fun `coolant warning and critical enforce debounce and hysteresis`() {
        val engine = SmartAlertEngine()
        val profile = UnifiedVehicleProfile(coolantWarningC = 105, coolantCriticalC = 112)

        // At 106 C -> must sustain 5 seconds before firing
        val r0 = engine.evaluate(ObdSnapshot(mapOf(ObdPidId.COOLANT_TEMP to 106.0)), profile, 0L)
        assertTrue(r0.activeAlerts.isEmpty())

        val r4 = engine.evaluate(ObdSnapshot(mapOf(ObdPidId.COOLANT_TEMP to 106.0)), profile, 4_000L)
        assertTrue(r4.activeAlerts.isEmpty())

        val r5 = engine.evaluate(ObdSnapshot(mapOf(ObdPidId.COOLANT_TEMP to 106.0)), profile, 5_000L)
        assertEquals(1, r5.activeAlerts.size)
        assertEquals(AlertType.COOLANT_HIGH, r5.activeAlerts.first().type)
        assertEquals(1, r5.newlyTriggered.size)

        // Drops to 102 C -> still above hysteresis clear (105 - 5 = 100), so stays active!
        val rHyst = engine.evaluate(ObdSnapshot(mapOf(ObdPidId.COOLANT_TEMP to 102.0)), profile, 6_000L)
        assertEquals(1, rHyst.activeAlerts.size)

        // Climbs to 113 C -> critical fires after 3 seconds and replaces warning
        engine.evaluate(ObdSnapshot(mapOf(ObdPidId.COOLANT_TEMP to 113.0)), profile, 10_000L)
        val rCrit = engine.evaluate(ObdSnapshot(mapOf(ObdPidId.COOLANT_TEMP to 114.0)), profile, 13_000L)
        assertEquals(1, rCrit.activeAlerts.size)
        assertEquals(AlertType.COOLANT_CRITICAL, rCrit.activeAlerts.first().type)
        assertEquals(AlertSeverity.CRITICAL, rCrit.activeAlerts.first().severity)

        // Clears only below 112 - 6 = 106 C (and warning clears below 100 C)
        val rCool = engine.evaluate(ObdSnapshot(mapOf(ObdPidId.COOLANT_TEMP to 98.0)), profile, 20_000L)
        assertTrue(rCool.activeAlerts.isEmpty())
    }

    @Test
    fun `alternator failure triggers only when engine running and voltage low for 10s`() {
        val engine = SmartAlertEngine()
        val profile = UnifiedVehicleProfile()
        val badSnap = ObdSnapshot(mapOf(ObdPidId.RPM to 2000.0, ObdPidId.BATTERY_VOLTAGE to 12.1))

        assertTrue(engine.evaluate(badSnap, profile, 0L).activeAlerts.isEmpty())
        assertTrue(engine.evaluate(badSnap, profile, 9_500L).activeAlerts.isEmpty())

        val fired = engine.evaluate(badSnap, profile, 10_000L)
        assertEquals(AlertType.ALTERNATOR_FAILURE, fired.activeAlerts.first().type)

        // Recovers at 13.5 V
        val recovered = engine.evaluate(
            ObdSnapshot(mapOf(ObdPidId.RPM to 2000.0, ObdPidId.BATTERY_VOLTAGE to 13.5)),
            profile,
            15_000L
        )
        assertTrue(recovered.activeAlerts.isEmpty())
    }

    @Test
    fun `cold engine high rpm and per-trip silencing work cleanly`() {
        val engine = SmartAlertEngine()
        val profile = UnifiedVehicleProfile(coldEngineRpmLimit = 3500)
        val coldSnap = ObdSnapshot(mapOf(ObdPidId.COOLANT_TEMP to 45.0, ObdPidId.RPM to 3900.0))

        engine.evaluate(coldSnap, profile, 0L)
        val fired = engine.evaluate(coldSnap, profile, 2_000L)
        assertEquals(AlertType.COLD_ENGINE_HIGH_RPM, fired.activeAlerts.first().type)
        assertFalse(fired.activeAlerts.first().isSilenced)

        // Silencing marks alert silenced and prevents re-notifying newlyTriggered
        val afterSilence = engine.silence(AlertType.COLD_ENGINE_HIGH_RPM)
        assertTrue(afterSilence.first().isSilenced)

        // Drop RPM below 3000 to clear, then trigger again -> remains silenced for this trip
        engine.evaluate(ObdSnapshot(mapOf(ObdPidId.COOLANT_TEMP to 45.0, ObdPidId.RPM to 2200.0)), profile, 5_000L)
        engine.evaluate(coldSnap, profile, 6_000L)
        val refired = engine.evaluate(coldSnap, profile, 8_000L)
        assertTrue(refired.newlyTriggered.isEmpty())
        assertTrue(refired.activeAlerts.first().isSilenced)

        // Reset trip silences restores notifications
        engine.resetTripSilences()
        val afterReset = engine.evaluate(coldSnap, profile, 9_000L)
        assertFalse(afterReset.activeAlerts.first().isSilenced)
    }

    @Test
    fun `MIL active triggers immediately and clears when MIL turns off`() {
        val engine = SmartAlertEngine()
        val profile = UnifiedVehicleProfile()

        val on = engine.evaluate(ObdSnapshot(milStatus = MilStatus(true, 2)), profile, 1_000L)
        assertEquals(AlertType.MIL_ACTIVE, on.activeAlerts.first().type)

        val off = engine.evaluate(ObdSnapshot(milStatus = MilStatus(false, 0)), profile, 2_000L)
        assertTrue(off.activeAlerts.isEmpty())
    }

    @Test
    fun `disabled alert types never trigger and are pruned immediately when disabled`() {
        val engine = SmartAlertEngine()
        val profile = UnifiedVehicleProfile(coolantWarningC = 105, coolantCriticalC = 112)
        val snap = ObdSnapshot(
            mapOf(
                ObdPidId.COOLANT_TEMP to 107.0,
                ObdPidId.RPM to 0.0,
                ObdPidId.BATTERY_VOLTAGE to 11.4
            )
        )

        // With LOW_BATTERY_OFF disabled, only COOLANT_HIGH should trigger
        val disabled = setOf(AlertType.LOW_BATTERY_OFF)
        engine.evaluate(snap, profile, 0L, disabledTypes = disabled)
        val fired = engine.evaluate(snap, profile, 6_000L, disabledTypes = disabled)
        assertEquals(1, fired.activeAlerts.size)
        assertEquals(AlertType.COOLANT_HIGH, fired.activeAlerts.first().type)

        // Pruning COOLANT_HIGH clears it immediately
        val afterPrune = engine.pruneDisabled(setOf(AlertType.LOW_BATTERY_OFF, AlertType.COOLANT_HIGH))
        assertTrue(afterPrune.isEmpty())
    }
}
