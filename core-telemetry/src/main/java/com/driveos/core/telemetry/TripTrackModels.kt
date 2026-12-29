package com.driveos.core.telemetry

import android.content.Context
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Compact GPS + speed breadcrumb recorded during a drive for the Trip Route & Speed Map.
 */
data class TripTrackPoint(
    val lat: Double,
    val lng: Double,
    val speedKmh: Float,
    val timestampMs: Long
)

/**
 * Pure JVM-testable recorder that downsamples trip coordinates to keep each trip lightweight
 * (~15–30 KB per hour of driving) while preserving speed transitions and peak speed points.
 */
class TripTrackRecorder(
    private val minDistanceMeters: Double = 25.0,
    private val minSpeedDeltaKmh: Float = 12f,
    private val minMovingSpeedKmh: Float = 3f,
    private val maxPoints: Int = 2_000
) {
    private val points = ArrayList<TripTrackPoint>(128)

    fun snapshot(): List<TripTrackPoint> = points.toList()

    fun reset() {
        points.clear()
    }

    /**
     * Evaluates a new location + speed reading and appends a point if meaningful.
     * Returns true when a point was added.
     */
    fun record(lat: Double, lng: Double, speedKmh: Float, timestampMs: Long): Boolean {
        if (!lat.isFinite() || !lng.isFinite() || !speedKmh.isFinite()) return false
        if (lat == 0.0 && lng == 0.0) return false
        val safeSpeed = speedKmh.coerceAtLeast(0f)
        if (safeSpeed < minMovingSpeedKmh && points.isNotEmpty()) return false
        if (safeSpeed < minMovingSpeedKmh && points.isEmpty()) return false

        val last = points.lastOrNull()
        if (last != null) {
            val dist = haversineMeters(last.lat, last.lng, lat, lng)
            val speedDelta = abs(safeSpeed - last.speedKmh)
            // Keep point if vehicle moved enough OR had a notable speed change over >= 8 m
            if (dist < minDistanceMeters && !(speedDelta >= minSpeedDeltaKmh && dist >= 8.0)) {
                return false
            }
        }

        if (points.size >= maxPoints) {
            // Downsample odd indices while keeping first and last
            val compacted = ArrayList<TripTrackPoint>(maxPoints / 2 + 2)
            for (i in points.indices step 2) {
                compacted.add(points[i])
            }
            if (compacted.lastOrNull() != points.last()) {
                compacted.add(points.last())
            }
            points.clear()
            points.addAll(compacted)
        }

        points.add(TripTrackPoint(lat = lat, lng = lng, speedKmh = safeSpeed, timestampMs = timestampMs))
        return true
    }

    companion object {
        fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLng = Math.toRadians(lng2 - lng1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLng / 2) * sin(dLng / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }

        fun encodeTrack(points: List<TripTrackPoint>): String = buildString(points.size * 36) {
            points.forEach { p ->
                append(String.format(Locale.US, "%.6f,%.6f,%.1f,%d\n", p.lat, p.lng, p.speedKmh, p.timestampMs))
            }
        }

        fun decodeTrack(raw: String?): List<TripTrackPoint> {
            if (raw.isNullOrBlank()) return emptyList()
            return buildList {
                raw.lineSequence().forEach { line ->
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) return@forEach
                    val parts = trimmed.split(',')
                    if (parts.size < 4) return@forEach
                    val lat = parts[0].toDoubleOrNull() ?: return@forEach
                    val lng = parts[1].toDoubleOrNull() ?: return@forEach
                    val speed = parts[2].toFloatOrNull() ?: return@forEach
                    val ts = parts[3].toLongOrNull() ?: return@forEach
                    if (lat.isFinite() && lng.isFinite() && speed.isFinite()) {
                        add(TripTrackPoint(lat = lat, lng = lng, speedKmh = speed, timestampMs = ts))
                    }
                }
            }
        }
    }
}

/**
 * Lightweight per-trip file storage in internal `filesDir/trip_tracks/` so up to 30 archived
 * trip routes never bloat DataStore preferences.
 */
class TripTrackStorage(private val context: Context) {

    private fun tracksDir(): File = File(context.filesDir, "trip_tracks").apply { mkdirs() }

    private fun trackFile(tripId: Long): File = File(tracksDir(), "track_$tripId.csv")

    fun saveTrack(tripId: Long, points: List<TripTrackPoint>) {
        if (tripId <= 0L || points.size < 2) return
        runCatching {
            trackFile(tripId).writeText(TripTrackRecorder.encodeTrack(points), Charsets.UTF_8)
        }
    }

    fun loadTrack(tripId: Long): List<TripTrackPoint> {
        if (tripId <= 0L) return emptyList()
        val file = trackFile(tripId)
        if (!file.exists()) return emptyList()
        return runCatching {
            TripTrackRecorder.decodeTrack(file.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    fun pruneKeeping(validTripIds: Set<Long>) {
        runCatching {
            val dir = tracksDir()
            dir.listFiles()?.forEach { file ->
                val id = file.name.removePrefix("track_").removeSuffix(".csv").toLongOrNull()
                if (id == null || id !in validTripIds) {
                    file.delete()
                }
            }
        }
    }

    fun clearAll() {
        runCatching {
            tracksDir().listFiles()?.forEach { it.delete() }
        }
    }
}
