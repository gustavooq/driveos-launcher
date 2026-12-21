package com.driveos.core.telemetry

enum class FuelType(
    val label: String,
    val shortLabel: String,
    val stoichiometricAfr: Double,
    val densityGramsPerLiter: Double
) {
    GASOLINE_E27(
        label = "Gasolina E27",
        shortLabel = "Gasolina",
        stoichiometricAfr = 13.2,
        densityGramsPerLiter = 748.0
    ),
    ETHANOL_E100(
        label = "Etanol E100",
        shortLabel = "Etanol",
        stoichiometricAfr = 9.0,
        densityGramsPerLiter = 789.0
    ),
    DIESEL(
        label = "Diesel",
        shortLabel = "Diesel",
        stoichiometricAfr = 14.5,
        densityGramsPerLiter = 835.0
    );

    companion object {
        fun fromName(name: String?): FuelType =
            entries.firstOrNull { it.name == name } ?: GASOLINE_E27
    }
}

data class UnifiedVehicleProfile(
    val name: String = "Meu Carro",
    val vehicleImagePath: String? = null,
    val brandLogoPath: String? = null,
    val hideDefaultVehicleImage: Boolean = false,
    val welcomeEnabled: Boolean = true,
    val displacementLiters: Double = 1.6,
    val fuelType: FuelType = FuelType.GASOLINE_E27,
    val fuelCalibrationPercent: Int = 100,
    val volumetricEfficiency: Double = 0.82,
    val coolantWarningC: Int = 105,
    val coolantCriticalC: Int = 112,
    val coldEngineRpmLimit: Int = 3500,
    val redlineRpm: Int = 6500
) {
    fun sanitized(): UnifiedVehicleProfile {
        val safeWarning = coolantWarningC.coerceIn(85, 120)
        val safeCritical = coolantCriticalC.coerceAtLeast(safeWarning + 4).coerceAtMost(135)
        val safeColdRpm = coldEngineRpmLimit.coerceIn(2000, 5500)
        val safeRedline = redlineRpm.coerceIn(4000, 9000).coerceAtLeast(safeColdRpm + 500)
        return copy(
            name = name.trim().ifBlank { DEFAULT_NAME },
            displacementLiters = displacementLiters.coerceIn(0.6, 8.0),
            fuelCalibrationPercent = fuelCalibrationPercent.coerceIn(50, 150),
            volumetricEfficiency = volumetricEfficiency.coerceIn(0.40, 1.20),
            coolantWarningC = safeWarning,
            coolantCriticalC = safeCritical,
            coldEngineRpmLimit = safeColdRpm,
            redlineRpm = safeRedline
        )
    }

    companion object {
        const val DEFAULT_NAME = "Meu Carro"
    }
}
