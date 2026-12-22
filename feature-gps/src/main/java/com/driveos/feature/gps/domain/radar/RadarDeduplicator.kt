package com.driveos.feature.gps.domain.radar

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Spatial deduplicator that merges radar points within [radiusMeters] (default ~35 m)
 * sharing the same [RadarPoint.type]. When complementing, imported points take precedence.
 */
object RadarDeduplicator {

    const val DEFAULT_DEDUP_RADIUS_METERS = 35.0
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun merge(
        osmPoints: List<RadarPoint>,
        importedPoints: List<RadarPoint>,
        radiusMeters: Double = DEFAULT_DEDUP_RADIUS_METERS
    ): List<RadarPoint> {
        if (importedPoints.isEmpty()) return osmPoints
        if (osmPoints.isEmpty()) return importedPoints

        val result = ArrayList<RadarPoint>(osmPoints.size + importedPoints.size)
        // Add imported first so they win deduplication when complementing OSM.
        result.addAll(importedPoints)

        // Simple spatial bucket (~111 m per 0.001 deg latitude) for O(n) merging even on large DBs.
        val cellSizeDeg = 0.001
        val buckets = HashMap<Long, MutableList<RadarPoint>>(importedPoints.size)
        for (pt in importedPoints) {
            val key = cellKey(pt.lat, pt.lng, cellSizeDeg)
            buckets.getOrPut(key) { mutableListOf() }.add(pt)
        }

        for (osm in osmPoints) {
            val cx = Math.floor(osm.lat / cellSizeDeg).toLong()
            val cy = Math.floor(osm.lng / cellSizeDeg).toLong()
            var isDuplicate = false

            outer@ for (dx in -1L..1L) {
                for (dy in -1L..1L) {
                    val neighbors = buckets[packKey(cx + dx, cy + dy)] ?: continue
                    for (existing in neighbors) {
                        if (
                            existing.type == osm.type &&
                            haversineMeters(existing.lat, existing.lng, osm.lat, osm.lng) <= radiusMeters
                        ) {
                            isDuplicate = true
                            break@outer
                        }
                    }
                }
            }

            if (!isDuplicate) {
                result.add(osm)
            }
        }

        return result
    }

    fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(rLat1) * cos(rLat2) * sin(dLng / 2.0) * sin(dLng / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return EARTH_RADIUS_METERS * c
    }

    private fun cellKey(lat: Double, lng: Double, cellSizeDeg: Double): Long {
        val cx = Math.floor(lat / cellSizeDeg).toLong()
        val cy = Math.floor(lng / cellSizeDeg).toLong()
        return packKey(cx, cy)
    }

    private fun packKey(x: Long, y: Long): Long = (x shl 32) xor (y and 0xFFFF_FFFFL)
}
