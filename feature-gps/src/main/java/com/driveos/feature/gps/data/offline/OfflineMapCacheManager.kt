package com.driveos.feature.gps.data.offline

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.driveos.feature.gps.domain.routing.GeoPoint
import com.driveos.feature.gps.ui.MapLibreInitializer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineGeometryRegionDefinition
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

enum class OfflineRadiusOption(
    val radiusKm: Int,
    val label: String,
    val estimatedSizeLabel: String,
    val estimatedMb: Int
) {
    KM_10(10, "10 km", "~12 MB", 12),
    KM_20(20, "20 km", "~35 MB", 35),
    KM_30(30, "30 km", "~75 MB", 75),
    KM_50(50, "50 km", "~160 MB", 160)
}

data class GeoBounds(
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double
) {
    fun contains(lat: Double, lng: Double): Boolean =
        lat in south..north && lng in west..east
}

data class SavedOfflineRegion(
    val id: Long,
    val name: String,
    val radiusKm: Int,
    val centerLat: Double,
    val centerLng: Double,
    val sizeBytes: Long,
    val isRouteCorridor: Boolean = false,
    val createdAtEpochMs: Long = 0L
) {
    val sizeMb: Double get() = sizeBytes / (1024.0 * 1024.0)
}

data class OfflineCacheUiState(
    val regions: List<SavedOfflineRegion> = emptyList(),
    val totalSizeBytes: Long = 0L,
    val isDownloading: Boolean = false,
    val downloadLabel: String = "",
    val downloadProgressPercent: Int = 0,
    val statusMessage: String? = null,
    val isClearing: Boolean = false
)

/**
 * Pure JVM-testable geometry helpers for offline region bounding boxes and route coverage checks.
 */
object OfflineMapGeometry {
    private const val KM_PER_DEGREE_LAT = 111.32

    fun computeBoundingBox(centerLat: Double, centerLng: Double, radiusKm: Double): GeoBounds {
        val safeRadius = radiusKm.coerceIn(1.0, 200.0)
        val latDelta = safeRadius / KM_PER_DEGREE_LAT
        val cosLat = cos(Math.toRadians(centerLat)).let { abs(it).coerceAtLeast(0.1) }
        val lngDelta = safeRadius / (KM_PER_DEGREE_LAT * cosLat)
        return GeoBounds(
            north = (centerLat + latDelta).coerceIn(-85.0, 85.0),
            south = (centerLat - latDelta).coerceIn(-85.0, 85.0),
            east = (centerLng + lngDelta).coerceIn(-180.0, 180.0),
            west = (centerLng - lngDelta).coerceIn(-180.0, 180.0)
        )
    }

    fun isPointInsideRegion(point: GeoPoint, region: SavedOfflineRegion): Boolean {
        if (region.isRouteCorridor || region.radiusKm <= 0) return false
        val bounds = computeBoundingBox(region.centerLat, region.centerLng, region.radiusKm.toDouble())
        return bounds.contains(point.lat, point.lng)
    }

    /**
     * Returns true if every sampled point along [geometry] is already covered by at least one
     * saved regional offline map (non-corridor).
     */
    fun isRouteCoveredByRegions(geometry: List<GeoPoint>, regions: List<SavedOfflineRegion>): Boolean {
        if (geometry.isEmpty()) return true
        val regionalMaps = regions.filter { !it.isRouteCorridor && it.radiusKm > 0 }
        if (regionalMaps.isEmpty()) return false
        val step = max(1, geometry.size / 20)
        var idx = 0
        while (idx < geometry.size) {
            val pt = geometry[idx]
            if (regionalMaps.none { isPointInsideRegion(pt, it) }) {
                return false
            }
            idx += step
        }
        val last = geometry.last()
        return regionalMaps.any { isPointInsideRegion(last, it) }
    }

    /**
     * Downsamples a route polyline to at most [maxPoints] vertices so MapLibre's
     * OfflineGeometryRegionDefinition stays lightweight and fast.
     */
    fun simplifyRouteForOffline(geometry: List<GeoPoint>, maxPoints: Int = 80): List<GeoPoint> {
        if (geometry.size <= maxPoints) return geometry
        val step = geometry.size.toDouble() / (maxPoints - 1)
        val out = ArrayList<GeoPoint>(maxPoints)
        for (i in 0 until maxPoints - 1) {
            out.add(geometry[min(geometry.lastIndex, (i * step).toInt())])
        }
        out.add(geometry.last())
        return out
    }
}

/**
 * Manages MapLibre offline vector-tile regions (10/20/30/50 km accumulated regions),
 * automatic route-corridor caching when travelling outside saved regions, and full cache clearing.
 *
 * Lazily initializes MapLibre ONLY when invoked (never at app startup).
 */
class OfflineMapCacheManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(OfflineCacheUiState())
    val state: StateFlow<OfflineCacheUiState> = _state.asStateFlow()

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun getOfflineManager(): OfflineManager {
        MapLibreInitializer.ensureInitialized(context)
        return OfflineManager.getInstance(context).apply {
            setOfflineMapboxTileCountLimit(TILE_COUNT_LIMIT)
        }
    }

    fun refreshRegions() {
        runOnMain {
            runCatching {
                val manager = getOfflineManager()
                manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                    override fun onList(offlineRegions: Array<OfflineRegion>?) {
                        val list = offlineRegions?.toList().orEmpty()
                        if (list.isEmpty()) {
                            _state.update { it.copy(regions = emptyList(), totalSizeBytes = 0L) }
                            return
                        }
                        val collected = mutableListOf<SavedOfflineRegion>()
                        var remaining = list.size
                        list.forEach { region ->
                            val meta = decodeMetadata(region.metadata)
                            region.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                                override fun onStatus(status: OfflineRegionStatus?) {
                                    collected.add(
                                        SavedOfflineRegion(
                                            id = region.id,
                                            name = meta.name,
                                            radiusKm = meta.radiusKm,
                                            centerLat = meta.centerLat,
                                            centerLng = meta.centerLng,
                                            sizeBytes = status?.completedResourceSize ?: 0L,
                                            isRouteCorridor = meta.isRouteCorridor,
                                            createdAtEpochMs = meta.createdAtEpochMs
                                        )
                                    )
                                    remaining--
                                    if (remaining == 0) {
                                        val sorted = collected.sortedByDescending { it.createdAtEpochMs }
                                        _state.update {
                                            it.copy(
                                                regions = sorted,
                                                totalSizeBytes = sorted.sumOf { r -> r.sizeBytes }
                                            )
                                        }
                                    }
                                }

                                override fun onError(error: String?) {
                                    collected.add(
                                        SavedOfflineRegion(
                                            id = region.id,
                                            name = meta.name,
                                            radiusKm = meta.radiusKm,
                                            centerLat = meta.centerLat,
                                            centerLng = meta.centerLng,
                                            sizeBytes = 0L,
                                            isRouteCorridor = meta.isRouteCorridor,
                                            createdAtEpochMs = meta.createdAtEpochMs
                                        )
                                    )
                                    remaining--
                                    if (remaining == 0) {
                                        val sorted = collected.sortedByDescending { it.createdAtEpochMs }
                                        _state.update {
                                            it.copy(
                                                regions = sorted,
                                                totalSizeBytes = sorted.sumOf { r -> r.sizeBytes }
                                            )
                                        }
                                    }
                                }
                            })
                        }
                    }

                    override fun onError(error: String) {
                        _state.update { it.copy(statusMessage = "Erro ao listar mapas offline: $error") }
                    }
                })
            }.onFailure { err ->
                _state.update { it.copy(statusMessage = "Cache offline indisponível: ${err.message}") }
            }
        }
    }

    fun downloadRegion(
        label: String,
        centerLat: Double,
        centerLng: Double,
        option: OfflineRadiusOption
    ) {
        if (_state.value.isDownloading) return
        val bounds = OfflineMapGeometry.computeBoundingBox(centerLat, centerLng, option.radiusKm.toDouble())
        val latLngBounds = LatLngBounds.Builder()
            .include(LatLng(bounds.north, bounds.east))
            .include(LatLng(bounds.south, bounds.west))
            .build()
        val pixelRatio = context.resources.displayMetrics.density.coerceIn(1f, 2f)
        val definition = OfflineTilePyramidRegionDefinition(
            STYLE_ASSET_URL,
            latLngBounds,
            REGION_MIN_ZOOM,
            REGION_MAX_ZOOM,
            pixelRatio
        )
        val metadata = encodeMetadata(
            RegionMeta(
                name = label.ifBlank { "Região ${option.label}" },
                radiusKm = option.radiusKm,
                centerLat = centerLat,
                centerLng = centerLng,
                isRouteCorridor = false,
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
        startOfflineDownload(
            definition = definition,
            metadata = metadata,
            displayLabel = "Baixando ${option.label} (${option.estimatedSizeLabel})..."
        )
    }

    fun downloadRouteCorridorIfNeeded(
        destinationName: String,
        geometry: List<GeoPoint>
    ) {
        if (geometry.size < 2 || _state.value.isDownloading) return
        val currentRegions = _state.value.regions
        if (OfflineMapGeometry.isRouteCoveredByRegions(geometry, currentRegions)) {
            return
        }
        val simplified = OfflineMapGeometry.simplifyRouteForOffline(geometry)
        val points = simplified.map { Point.fromLngLat(it.lng, it.lat) }
        val lineString = LineString.fromLngLats(points)
        val pixelRatio = context.resources.displayMetrics.density.coerceIn(1f, 2f)
        val definition = OfflineGeometryRegionDefinition(
            STYLE_ASSET_URL,
            lineString,
            ROUTE_MIN_ZOOM,
            ROUTE_MAX_ZOOM,
            pixelRatio
        )
        val mid = simplified[simplified.size / 2]
        val metadata = encodeMetadata(
            RegionMeta(
                name = "Rota: ${destinationName.take(28)}",
                radiusKm = 0,
                centerLat = mid.lat,
                centerLng = mid.lng,
                isRouteCorridor = true,
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
        startOfflineDownload(
            definition = definition,
            metadata = metadata,
            displayLabel = "Salvando rota: ${destinationName.take(22)}..."
        )
    }

    fun deleteRegion(regionId: Long) {
        runOnMain {
            runCatching {
                val manager = getOfflineManager()
                manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                    override fun onList(offlineRegions: Array<OfflineRegion>?) {
                        val target = offlineRegions?.firstOrNull { it.id == regionId } ?: return
                        target.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                            override fun onDelete() {
                                _state.update { it.copy(statusMessage = "Mapa offline removido.") }
                                refreshRegions()
                            }

                            override fun onError(error: String) {
                                _state.update { it.copy(statusMessage = "Erro ao remover região: $error") }
                            }
                        })
                    }

                    override fun onError(error: String) {
                        _state.update { it.copy(statusMessage = "Erro ao listar regiões: $error") }
                    }
                })
            }
        }
    }

    fun clearAllCache() {
        if (_state.value.isClearing) return
        _state.update { it.copy(isClearing = true, statusMessage = "Apagando cache do GPS...") }
        runOnMain {
            runCatching {
                val manager = getOfflineManager()
                val previousBytes = _state.value.totalSizeBytes
                manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                    override fun onList(offlineRegions: Array<OfflineRegion>?) {
                        val list = offlineRegions?.toList().orEmpty()
                        if (list.isEmpty()) {
                            clearAmbientCacheInternal(manager, previousBytes)
                            return
                        }
                        var remaining = list.size
                        list.forEach { region ->
                            region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                                override fun onDelete() {
                                    remaining--
                                    if (remaining == 0) {
                                        clearAmbientCacheInternal(manager, previousBytes)
                                    }
                                }

                                override fun onError(error: String) {
                                    remaining--
                                    if (remaining == 0) {
                                        clearAmbientCacheInternal(manager, previousBytes)
                                    }
                                }
                            })
                        }
                    }

                    override fun onError(error: String) {
                        clearAmbientCacheInternal(manager, previousBytes)
                    }
                })
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isClearing = false,
                        statusMessage = "Falha ao limpar cache: ${err.message}"
                    )
                }
            }
        }
    }

    private fun clearAmbientCacheInternal(manager: OfflineManager, previousBytes: Long) {
        manager.clearAmbientCache(object : OfflineManager.FileSourceCallback {
            override fun onSuccess() {
                val freedLabel = formatBytesMb(previousBytes)
                _state.update {
                    it.copy(
                        regions = emptyList(),
                        totalSizeBytes = 0L,
                        isClearing = false,
                        statusMessage = if (previousBytes > 0L) {
                            "Cache do GPS apagado ($freedLabel liberados)."
                        } else {
                            "Cache do GPS apagado com sucesso."
                        }
                    )
                }
            }

            override fun onError(message: String) {
                _state.update {
                    it.copy(
                        regions = emptyList(),
                        totalSizeBytes = 0L,
                        isClearing = false,
                        statusMessage = "Regiões removidas; aviso no cache: $message"
                    )
                }
            }
        })
    }

    private fun startOfflineDownload(
        definition: org.maplibre.android.offline.OfflineRegionDefinition,
        metadata: ByteArray,
        displayLabel: String
    ) {
        _state.update {
            it.copy(
                isDownloading = true,
                downloadLabel = displayLabel,
                downloadProgressPercent = 0,
                statusMessage = null
            )
        }
        runOnMain {
            runCatching {
                val manager = getOfflineManager()
                manager.createOfflineRegion(
                    definition,
                    metadata,
                    object : OfflineManager.CreateOfflineRegionCallback {
                        override fun onCreate(offlineRegion: OfflineRegion) {
                            offlineRegion.setObserver(object : OfflineRegion.OfflineRegionObserver {
                                override fun onStatusChanged(status: OfflineRegionStatus) {
                                    val required = status.requiredResourceCount.coerceAtLeast(1L)
                                    val pct = ((status.completedResourceCount * 100L) / required)
                                        .toInt()
                                        .coerceIn(0, 100)
                                    if (status.isComplete) {
                                        offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                        offlineRegion.setObserver(null)
                                        _state.update {
                                            it.copy(
                                                isDownloading = false,
                                                downloadProgressPercent = 100,
                                                statusMessage = "Mapa offline salvo (${formatBytesMb(status.completedResourceSize)})."
                                            )
                                        }
                                        refreshRegions()
                                    } else {
                                        _state.update {
                                            it.copy(
                                                isDownloading = true,
                                                downloadProgressPercent = pct
                                            )
                                        }
                                    }
                                }

                                override fun onError(error: OfflineRegionError) {
                                    offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                    offlineRegion.setObserver(null)
                                    _state.update {
                                        it.copy(
                                            isDownloading = false,
                                            statusMessage = "Erro no download: ${error.message}"
                                        )
                                    }
                                }

                                override fun mapboxTileCountLimitExceeded(limit: Long) {
                                    offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                    offlineRegion.setObserver(null)
                                    _state.update {
                                        it.copy(
                                            isDownloading = false,
                                            statusMessage = "Limite de tiles offline atingido ($limit)."
                                        )
                                    }
                                }
                            })
                            offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                        }

                        override fun onError(error: String) {
                            _state.update {
                                it.copy(
                                    isDownloading = false,
                                    statusMessage = "Não foi possível iniciar o download: $error"
                                )
                            }
                        }
                    }
                )
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isDownloading = false,
                        statusMessage = "Erro ao preparar mapa offline: ${err.message}"
                    )
                }
            }
        }
    }

    private data class RegionMeta(
        val name: String,
        val radiusKm: Int,
        val centerLat: Double,
        val centerLng: Double,
        val isRouteCorridor: Boolean,
        val createdAtEpochMs: Long
    )

    private fun encodeMetadata(meta: RegionMeta): ByteArray {
        val json = JSONObject().apply {
            put("name", meta.name)
            put("radiusKm", meta.radiusKm)
            put("centerLat", meta.centerLat)
            put("centerLng", meta.centerLng)
            put("isRouteCorridor", meta.isRouteCorridor)
            put("createdAtEpochMs", meta.createdAtEpochMs)
        }
        return json.toString().toByteArray(Charsets.UTF_8)
    }

    private fun decodeMetadata(bytes: ByteArray?): RegionMeta {
        if (bytes == null || bytes.isEmpty()) {
            return RegionMeta("Região salva", 0, 0.0, 0.0, false, 0L)
        }
        return runCatching {
            val obj = JSONObject(String(bytes, Charsets.UTF_8))
            RegionMeta(
                name = obj.optString("name", "Região salva"),
                radiusKm = obj.optInt("radiusKm", 0),
                centerLat = obj.optDouble("centerLat", 0.0),
                centerLng = obj.optDouble("centerLng", 0.0),
                isRouteCorridor = obj.optBoolean("isRouteCorridor", false),
                createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L)
            )
        }.getOrElse {
            RegionMeta("Região salva", 0, 0.0, 0.0, false, 0L)
        }
    }

    companion object {
        private const val STYLE_ASSET_URL = "asset://map_styles/driveos_mono_dark.json"
        private const val REGION_MIN_ZOOM = 9.0
        private const val REGION_MAX_ZOOM = 14.5
        private const val ROUTE_MIN_ZOOM = 10.0
        private const val ROUTE_MAX_ZOOM = 14.5
        private const val TILE_COUNT_LIMIT = 20_000L

        fun formatBytesMb(bytes: Long): String {
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 10.0) {
                String.format(Locale.US, "%.0f MB", mb)
            } else {
                String.format(Locale.US, "%.1f MB", mb).replace('.', ',')
            }
        }
    }
}
