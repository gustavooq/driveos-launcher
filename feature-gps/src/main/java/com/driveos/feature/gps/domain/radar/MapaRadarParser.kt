package com.driveos.feature.gps.domain.radar

import com.driveos.core.telemetry.RadarType

/**
 * Tolerant parser for MapaRadar / iGO `.txt` radar files:
 * Format: `X,Y,TYPE,SPEED,DIRTYPE,DIRECTION`
 * where X = longitude, Y = latitude.
 */
object MapaRadarParser {

    fun parse(rawContent: String, maxPoints: Int = 100_000): RadarImportValidationResult {
        val cleaned = rawContent.removePrefix("\uFEFF")
        val lines = cleaned.lineSequence().toList()
        if (lines.isEmpty()) {
            return RadarImportValidationResult(
                points = emptyList(),
                skippedLines = 0,
                errorMessage = "Arquivo vazio."
            )
        }

        val points = ArrayList<RadarPoint>(minOf(lines.size, 1024))
        var skipped = 0
        var index = 0

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//") || line.startsWith(";")) {
                continue
            }
            // Skip optional header row
            if (line.startsWith("X,", ignoreCase = true) || line.contains("DIRTYPE", ignoreCase = true)) {
                continue
            }

            val parts = line.split(',').map { it.trim() }
            if (parts.size < 4) {
                skipped++
                continue
            }

            val lng = parts[0].toDoubleOrNull()
            val lat = parts[1].toDoubleOrNull()
            val typeCode = parts[2].toIntOrNull()
            val speedKmh = parts[3].toIntOrNull()
            val dirTypeCode = parts.getOrNull(4)?.toIntOrNull() ?: 0
            val directionDeg = parts.getOrNull(5)?.toFloatOrNull() ?: 0f

            if (
                lng == null || lat == null || typeCode == null || speedKmh == null ||
                lat !in -90.0..90.0 || lng !in -180.0..180.0 ||
                speedKmh !in 0..250
            ) {
                skipped++
                continue
            }

            val radarType = mapIgoType(typeCode)
            if (radarType == null) {
                skipped++
                continue
            }

            if (points.size < maxPoints) {
                index++
                points.add(
                    RadarPoint(
                        id = "imp_$index",
                        lat = lat,
                        lng = lng,
                        type = radarType,
                        speedLimitKmh = speedKmh,
                        dirType = RadarDirType.fromMapaRadarCode(dirTypeCode),
                        directionDeg = normalizeBearing(directionDeg),
                        source = RadarPoint.SOURCE_IMPORTED
                    )
                )
            }
        }

        return if (points.isEmpty()) {
            RadarImportValidationResult(
                points = emptyList(),
                skippedLines = skipped,
                errorMessage = "Nenhum radar válido encontrado no formato MapaRadar/iGO (X,Y,TYPE,SPEED,DIRTYPE,DIRECTION)."
            )
        } else {
            RadarImportValidationResult(
                points = points,
                skippedLines = skipped,
                errorMessage = null
            )
        }
    }

    private fun mapIgoType(typeCode: Int): RadarType? = when (typeCode) {
        1 -> RadarType.FIXED_SPEED
        2 -> RadarType.RED_LIGHT_SPEED
        3 -> RadarType.RED_LIGHT_CAMERA
        4 -> RadarType.AVERAGE_SPEED
        5 -> RadarType.MOBILE_SPEED
        7, 14, 15 -> RadarType.SPEED_BUMP
        12 -> RadarType.TOLL
        else -> null
    }

    private fun normalizeBearing(deg: Float): Float {
        var norm = deg % 360f
        if (norm < 0f) norm += 360f
        return norm
    }
}
