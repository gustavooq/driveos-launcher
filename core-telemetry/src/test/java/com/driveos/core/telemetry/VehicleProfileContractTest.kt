package com.driveos.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleProfileContractTest {

    @Test
    fun unifiedVehicleProfileHasExpectedDefaults() {
        val profile = UnifiedVehicleProfile()

        assertEquals("Meu Carro", profile.name)
        assertEquals(1.6, profile.displacementLiters, 0.0001)
        assertEquals(FuelType.GASOLINE_E27, profile.fuelType)
        assertEquals(100, profile.fuelCalibrationPercent)
        assertEquals(0.82, profile.volumetricEfficiency, 0.0001)
        assertEquals(105, profile.coolantWarningC)
        assertEquals(112, profile.coolantCriticalC)
        assertEquals(3500, profile.coldEngineRpmLimit)
        assertEquals(6500, profile.redlineRpm)
        assertTrue(profile.welcomeEnabled)
    }

    @Test
    fun speedSourcePreferenceFromIdResolvesExpectedValues() {
        assertEquals(SpeedSourcePreference.AUTO_OBD_FIRST, SpeedSourcePreference.fromId(null))
        assertEquals(SpeedSourcePreference.AUTO_OBD_FIRST, SpeedSourcePreference.fromId("unknown"))
        assertEquals(SpeedSourcePreference.AUTO_OBD_FIRST, SpeedSourcePreference.fromId("auto_obd_first"))
        assertEquals(SpeedSourcePreference.GPS_ONLY, SpeedSourcePreference.fromId("gps_only"))
    }

    @Test
    fun fuelTypeConstantsMatchSpec() {
        assertEquals(13.2, FuelType.GASOLINE_E27.stoichiometricAfr, 0.0001)
        assertEquals(748.0, FuelType.GASOLINE_E27.densityGramsPerLiter, 0.0001)

        assertEquals(9.0, FuelType.ETHANOL_E100.stoichiometricAfr, 0.0001)
        assertEquals(789.0, FuelType.ETHANOL_E100.densityGramsPerLiter, 0.0001)

        assertEquals(14.5, FuelType.DIESEL.stoichiometricAfr, 0.0001)
        assertEquals(835.0, FuelType.DIESEL.densityGramsPerLiter, 0.0001)
    }

    @Test
    fun sanitizedClampsOutOfRangeMechanicalValuesAndEnforcesCriticalGap() {
        val low = UnifiedVehicleProfile(
            name = "   ",
            displacementLiters = 0.2,
            fuelCalibrationPercent = 10,
            coolantWarningC = 60,
            coolantCriticalC = 70
        ).sanitized()

        assertEquals("Meu Carro", low.name)
        assertEquals(0.6, low.displacementLiters, 0.0001)
        assertEquals(50, low.fuelCalibrationPercent)
        assertEquals(85, low.coolantWarningC)
        assertEquals(89, low.coolantCriticalC)

        val high = UnifiedVehicleProfile(
            displacementLiters = 12.0,
            fuelCalibrationPercent = 250,
            coolantWarningC = 140,
            coolantCriticalC = 100
        ).sanitized()

        assertEquals(8.0, high.displacementLiters, 0.0001)
        assertEquals(150, high.fuelCalibrationPercent)
        assertEquals(120, high.coolantWarningC)
        assertEquals(124, high.coolantCriticalC)

        val gapFix = UnifiedVehicleProfile(
            coolantWarningC = 105,
            coolantCriticalC = 107
        ).sanitized()

        assertEquals(105, gapFix.coolantWarningC)
        assertEquals(109, gapFix.coolantCriticalC)

        val valid = UnifiedVehicleProfile(
            name = "Civic",
            displacementLiters = 2.0,
            fuelCalibrationPercent = 103,
            coolantWarningC = 102,
            coolantCriticalC = 110
        ).sanitized()

        assertEquals("Civic", valid.name)
        assertEquals(2.0, valid.displacementLiters, 0.0001)
        assertEquals(103, valid.fuelCalibrationPercent)
        assertEquals(102, valid.coolantWarningC)
        assertEquals(110, valid.coolantCriticalC)
    }

    @Test
    fun sanitizedReplacesNonFiniteValuesWithDefaults() {
        val nanProfile = UnifiedVehicleProfile(
            displacementLiters = Double.NaN,
            volumetricEfficiency = Double.NaN
        ).sanitized()

        assertEquals(1.6, nanProfile.displacementLiters, 0.0001)
        assertEquals(0.82, nanProfile.volumetricEfficiency, 0.0001)

        val infProfile = UnifiedVehicleProfile(
            displacementLiters = Double.POSITIVE_INFINITY,
            volumetricEfficiency = Double.NEGATIVE_INFINITY
        ).sanitized()

        assertEquals(1.6, infProfile.displacementLiters, 0.0001)
        assertEquals(0.82, infProfile.volumetricEfficiency, 0.0001)
    }
}
