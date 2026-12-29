package com.driveos.feature.gps.data.radar

import com.driveos.core.telemetry.RadarType
import com.driveos.feature.gps.domain.radar.RadarDirType
import com.driveos.feature.gps.domain.radar.RadarPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Downloads Brazilian speed cameras from the public Overpass API (OpenStreetMap),
 * falling back to an optional user-configured JSON mirror URL when provided.
 */
object OverpassRadarUpdater {

    const val DEFAULT_OVERPASS_URL = "https://overpass-api.de/api/interpreter"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 25_000

    private val OVERPASS_QUERY = """
        [out:json][timeout:25];
        node["highway"="speed_camera"](-33.8,-73.9,5.3,-34.7);
        out body;
    """.trimIndent()

    suspend fun fetchBrazilRadars(
        fallbackMirrorUrl: String = "",
        overpassUrl: String = DEFAULT_OVERPASS_URL
    ): Result<List<RadarPoint>> = withContext(Dispatchers.IO) {
        val primary = runCatching {
            val encoded = URLEncoder.encode(OVERPASS_QUERY, "UTF-8")
            val body = httpGet("$overpassUrl?data=$encoded")
            parseOverpassJson(body)
        }.mapCatching { list ->
            require(list.isNotEmpty()) { "Resposta do Overpass não retornou radares." }
            list
        }

        if (primary.isSuccess || fallbackMirrorUrl.isBlank()) {
            return@withContext primary
        }

        runCatching {
            val mirrorBody = httpGet(fallbackMirrorUrl.trim())
            val parsed = HybridRadarRepository.parseStoredRadarJson(mirrorBody, RadarPoint.SOURCE_OSM)
            require(parsed.isNotEmpty()) { "Espelho JSON sem radares válidos." }
            parsed
        }
    }

    internal fun parseOverpassJson(jsonText: String): List<RadarPoint> {
        val root = JSONObject(jsonText)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val result = ArrayList<RadarPoint>(elements.length())

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val lat = el.optDouble("lat", Double.NaN)
            val lng = el.optDouble("lon", Double.NaN)
            if (lat.isNaN() || lng.isNaN()) continue

            val id = el.optLong("id", i.toLong())
            val tags = el.optJSONObject("tags")
            val maxSpeedRaw = tags?.optString("maxspeed", "").orEmpty()
            val speedKmh = parseSpeedDigits(maxSpeedRaw)
            val directionDeg = parseDirectionDegrees(tags?.optString("direction", "").orEmpty())
            val dirType = if (directionDeg != null) RadarDirType.SINGLE_DIRECTION else RadarDirType.ALL_DIRECTIONS

            result.add(
                RadarPoint(
                    id = "osm_$id",
                    lat = lat,
                    lng = lng,
                    type = RadarType.FIXED_SPEED,
                    speedLimitKmh = speedKmh,
                    dirType = dirType,
                    directionDeg = directionDeg ?: 0f,
                    source = RadarPoint.SOURCE_OSM
                )
            )
        }
        return result
    }

    private fun parseSpeedDigits(raw: String): Int {
        val digits = raw.takeWhile { it.isDigit() || it.isWhitespace() }.trim()
        return digits.toIntOrNull()?.takeIf { it in 10..200 } ?: 0
    }

    private fun parseDirectionDegrees(raw: String): Float? {
        val trimmed = raw.trim().uppercase()
        if (trimmed.isEmpty()) return null
        trimmed.toFloatOrNull()?.let { return ((it % 360f) + 360f) % 360f }
        return when (trimmed) {
            "N" -> 0f
            "NE" -> 45f
            "E" -> 90f
            "SE" -> 135f
            "S" -> 180f
            "SW" -> 225f
            "W" -> 270f
            "NW" -> 315f
            else -> null
        }
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", "DriveOSLauncher/1.0 (Android Automotive)")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("HTTP $code ao consultar base de radares.")
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
