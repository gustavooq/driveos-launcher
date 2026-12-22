package com.driveos.core.telemetry

enum class RadarType(val label: String) {
    FIXED_SPEED("Radar fixo"),
    MOBILE_SPEED("Radar móvel"),
    RED_LIGHT_CAMERA("Avanço de sinal"),
    RED_LIGHT_SPEED("Sinal e velocidade"),
    AVERAGE_SPEED("Velocidade média"),
    SPEED_BUMP("Lombada"),
    TOLL("Pedágio")
}

enum class RadarSoundMode(val id: String, val label: String) {
    ALWAYS("always", "Sempre"),
    OVERSPEED_ONLY("overspeed_only", "Só acima do limite"),
    SILENT("silent", "Silencioso");

    companion object {
        fun fromId(id: String?): RadarSoundMode =
            entries.firstOrNull { it.id == id } ?: OVERSPEED_ONLY
    }
}

enum class GpsPerformanceProfile(val id: String, val label: String, val maxFps: Int) {
    AUTO("auto", "Automático", 30),
    LIGHT_20FPS("light", "Leve (20 FPS)", 20),
    BALANCED_30FPS("balanced", "Equilibrado (30 FPS)", 30),
    FLUID_60FPS("fluid", "Fluido (60 FPS)", 60);

    companion object {
        fun fromId(id: String?): GpsPerformanceProfile =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class ActiveRadarAlert(
    val radarId: String,
    val type: RadarType,
    val speedLimitKmh: Int,
    val distanceMeters: Int,
    val currentSpeedKmh: Int,
    val isOverspeeding: Boolean
)

data class GpsHomeTelemetry(
    val enabled: Boolean = false,
    val hasFix: Boolean = false,
    val currentSpeedKmh: Int = 0,
    val activeRadar: ActiveRadarAlert? = null,
    val isOfflineFallback: Boolean = false,
    val radarCount: Int = 0
)
