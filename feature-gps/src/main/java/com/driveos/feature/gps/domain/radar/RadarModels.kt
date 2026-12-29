package com.driveos.feature.gps.domain.radar

import com.driveos.core.telemetry.RadarType

enum class RadarDirType {
    ALL_DIRECTIONS,
    SINGLE_DIRECTION,
    BI_DIRECTIONAL;

    companion object {
        fun fromMapaRadarCode(code: Int): RadarDirType = when (code) {
            1 -> SINGLE_DIRECTION
            2 -> BI_DIRECTIONAL
            else -> ALL_DIRECTIONS
        }

        fun fromId(id: String?): RadarDirType =
            entries.firstOrNull { it.name.equals(id, ignoreCase = true) } ?: ALL_DIRECTIONS
    }
}

enum class RadarImportMode(val id: String, val label: String) {
    COMPLEMENT("complement", "Complementar"),
    REPLACE("replace", "Substituir");

    companion object {
        fun fromId(id: String?): RadarImportMode =
            entries.firstOrNull { it.id == id } ?: COMPLEMENT
    }
}

data class RadarPoint(
    val id: String,
    val lat: Double,
    val lng: Double,
    val type: RadarType,
    val speedLimitKmh: Int,
    val dirType: RadarDirType = RadarDirType.ALL_DIRECTIONS,
    val directionDeg: Float = 0f,
    val source: String = SOURCE_OSM
) {
    companion object {
        const val SOURCE_OSM = "osm"
        const val SOURCE_IMPORTED = "imported"
    }
}

data class RadarImportValidationResult(
    val points: List<RadarPoint>,
    val skippedLines: Int,
    val errorMessage: String? = null
) {
    val isValid: Boolean get() = points.isNotEmpty() && errorMessage == null
}

data class RadarDatabaseStatus(
    val osmCount: Int = 0,
    val importedCount: Int = 0,
    val activeCount: Int = 0,
    val osmUpdatedAt: String = "Base embarcada",
    val importedFileName: String? = null,
    val importMode: RadarImportMode = RadarImportMode.COMPLEMENT,
    val isUpdating: Boolean = false,
    val lastError: String? = null
)
