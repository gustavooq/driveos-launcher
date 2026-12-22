package com.driveos.feature.gps.data.radar

import android.content.Context
import com.driveos.core.telemetry.RadarType
import com.driveos.feature.gps.domain.radar.MapaRadarParser
import com.driveos.feature.gps.domain.radar.RadarDeduplicator
import com.driveos.feature.gps.domain.radar.RadarDirType
import com.driveos.feature.gps.domain.radar.RadarImportMode
import com.driveos.feature.gps.domain.radar.RadarImportValidationResult
import com.driveos.feature.gps.domain.radar.RadarPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream

private const val DEFAULT_SEED_ASSET_PATH = "radars/osm_br_seed.json.gz"

/**
 * Manages the hybrid offline radar database:
 * - Default embedded `OpenStreetMap · Brasil` seed (`assets/radars/osm_br_seed.json.gz`)
 * - Optional updated OSM cache file (`osm_br_cache.json`)
 * - Optional user-imported MapaRadar/iGO `.txt` stored as normalized JSON (`imported_radars.json`)
 *
 * Uses atomic temp-file writes + rename and falls back safely to OSM seed on failure.
 */
class HybridRadarRepository(
    private val storageDir: File,
    private val seedStreamProvider: () -> InputStream?
) {
    constructor(context: Context) : this(
        storageDir = File(context.applicationContext.filesDir, "driveos_radars"),
        seedStreamProvider = createAssetStreamProvider(context.applicationContext)
    )

    private val osmCacheFile get() = File(storageDir, "osm_br_cache.json")
    private val importedFile get() = File(storageDir, "imported_radars.json")

    data class LoadedDatabase(
        val osmPoints: List<RadarPoint>,
        val importedPoints: List<RadarPoint>,
        val activePoints: List<RadarPoint>,
        val osmUpdatedAt: String?
    )

    suspend fun load(importMode: RadarImportMode): LoadedDatabase = withContext(Dispatchers.IO) {
        val (osmPoints, updatedAt) = loadOsmBase()
        val importedPoints = loadImportedBase()
        val active = mergeRadars(osmPoints, importedPoints, importMode)
        LoadedDatabase(
            osmPoints = osmPoints,
            importedPoints = importedPoints,
            activePoints = active,
            osmUpdatedAt = updatedAt
        )
    }

    suspend fun importMapaRadarTxt(
        rawContent: String,
        importMode: RadarImportMode
    ): Pair<RadarImportValidationResult, LoadedDatabase?> = withContext(Dispatchers.IO) {
        val validation = MapaRadarParser.parse(rawContent)
        if (!validation.isValid) {
            return@withContext validation to null
        }

        ensureDir()
        val json = serializeRadarJson(
            updatedAt = currentDateLabel(),
            source = "MapaRadar/iGO",
            radars = validation.points
        )
        writeAtomic(importedFile, json)
        validation to load(importMode)
    }

    suspend fun removeImportedDatabase(importMode: RadarImportMode): LoadedDatabase = withContext(Dispatchers.IO) {
        if (importedFile.exists()) {
            importedFile.delete()
        }
        load(importMode)
    }

    suspend fun saveUpdatedOsmRadars(
        points: List<RadarPoint>,
        importMode: RadarImportMode
    ): Pair<String, LoadedDatabase> = withContext(Dispatchers.IO) {
        require(points.isNotEmpty()) { "Lista de radares OSM vazia." }
        ensureDir()
        val dateLabel = currentDateLabel()
        val json = serializeRadarJson(
            updatedAt = dateLabel,
            source = "OpenStreetMap · Brasil",
            radars = points
        )
        writeAtomic(osmCacheFile, json)
        dateLabel to load(importMode)
    }

    private fun loadOsmBase(): Pair<List<RadarPoint>, String?> {
        if (osmCacheFile.exists()) {
            val fromCache = runCatching {
                val text = osmCacheFile.readText(Charsets.UTF_8)
                val updatedAt = JSONObject(text).optString("updatedAt", "").ifBlank { null }
                val list = parseStoredRadarJson(text, RadarPoint.SOURCE_OSM)
                if (list.isNotEmpty()) list to updatedAt else null
            }.getOrNull()
            if (fromCache != null) return fromCache
        }

        val fromSeed = runCatching {
            seedStreamProvider()?.use { stream ->
                GZIPInputStream(stream).bufferedReader(Charsets.UTF_8).use { reader ->
                    val text = reader.readText()
                    val updatedAt = JSONObject(text).optString("updatedAt", "").ifBlank { "Base embarcada" }
                    parseStoredRadarJson(text, RadarPoint.SOURCE_OSM) to updatedAt
                }
            }
        }.getOrNull()

        return fromSeed ?: (emptyList<RadarPoint>() to null)
    }

    private fun loadImportedBase(): List<RadarPoint> {
        if (!importedFile.exists()) return emptyList()
        return runCatching {
            parseStoredRadarJson(importedFile.readText(Charsets.UTF_8), RadarPoint.SOURCE_IMPORTED)
        }.getOrElse {
            // Automatic fallback: ignore/corrupted file without crashing.
            emptyList()
        }
    }

    private fun ensureDir() {
        if (!storageDir.exists()) storageDir.mkdirs()
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        const val SEED_ASSET_PATH = "radars/osm_br_seed.json.gz"

        private fun createAssetStreamProvider(appContext: Context): () -> InputStream? = {
            runCatching { appContext.assets.open(DEFAULT_SEED_ASSET_PATH) }.getOrNull()
        }

        fun mergeRadars(
            osmPoints: List<RadarPoint>,
            importedPoints: List<RadarPoint>,
            mode: RadarImportMode
        ): List<RadarPoint> = when {
            importedPoints.isEmpty() -> osmPoints
            mode == RadarImportMode.REPLACE -> importedPoints
            else -> RadarDeduplicator.merge(osmPoints, importedPoints)
        }

        internal fun serializeRadarJson(
            updatedAt: String,
            source: String,
            radars: List<RadarPoint>
        ): String {
            val arr = JSONArray()
            for (r in radars) {
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("lat", r.lat)
                        put("lng", r.lng)
                        put("type", r.type.name)
                        put("speedLimitKmh", r.speedLimitKmh)
                        put("dirType", r.dirType.name)
                        put("directionDeg", r.directionDeg.toDouble())
                    }
                )
            }
            return JSONObject().apply {
                put("version", 1)
                put("updatedAt", updatedAt)
                put("source", source)
                put("radars", arr)
            }.toString()
        }

        internal fun parseStoredRadarJson(jsonText: String, source: String): List<RadarPoint> {
            val root = JSONObject(jsonText)
            val arr = root.optJSONArray("radars") ?: return emptyList()
            val list = ArrayList<RadarPoint>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val lat = obj.optDouble("lat", Double.NaN)
                val lng = obj.optDouble("lng", Double.NaN)
                if (lat.isNaN() || lng.isNaN()) continue
                val typeName = obj.optString("type", RadarType.FIXED_SPEED.name)
                val type = RadarType.entries.firstOrNull { it.name == typeName } ?: RadarType.FIXED_SPEED
                val dirType = RadarDirType.fromId(obj.optString("dirType", RadarDirType.ALL_DIRECTIONS.name))
                list.add(
                    RadarPoint(
                        id = obj.optString("id", "${source}_$i"),
                        lat = lat,
                        lng = lng,
                        type = type,
                        speedLimitKmh = obj.optInt("speedLimitKmh", 0),
                        dirType = dirType,
                        directionDeg = obj.optDouble("directionDeg", 0.0).toFloat(),
                        source = source
                    )
                )
            }
            return list
        }

        private fun currentDateLabel(): String =
            SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
    }
}
