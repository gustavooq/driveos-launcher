package com.driveos.feature.gps.coordinator

import android.content.Context
import com.driveos.core.telemetry.GpsHomeTelemetry
import com.driveos.core.telemetry.GpsPerformanceProfile
import com.driveos.core.telemetry.LocationSnapshot
import com.driveos.core.telemetry.RadarSoundMode
import com.driveos.feature.gps.data.offline.OfflineCacheUiState
import com.driveos.feature.gps.data.offline.OfflineMapCacheManager
import com.driveos.feature.gps.data.offline.OfflineRadiusOption
import com.driveos.feature.gps.data.preferences.GpsSettings
import com.driveos.feature.gps.data.preferences.GpsSettingsRepository
import com.driveos.feature.gps.data.radar.HybridRadarRepository
import com.driveos.feature.gps.data.radar.OverpassRadarUpdater
import com.driveos.feature.gps.data.routing.AddressSearchClient
import com.driveos.feature.gps.data.routing.OsrmRoutingClient
import com.driveos.feature.gps.domain.radar.RadarDatabaseStatus
import com.driveos.feature.gps.domain.radar.RadarImportMode
import com.driveos.feature.gps.domain.radar.RadarImportValidationResult
import com.driveos.feature.gps.domain.radar.RadarPoint
import com.driveos.feature.gps.domain.radar.RadarProximityEngine
import com.driveos.feature.gps.domain.routing.GeoPoint
import com.driveos.feature.gps.domain.routing.NavigationProgressState
import com.driveos.feature.gps.domain.routing.NavigationSoundPack
import com.driveos.feature.gps.domain.routing.PlaceSearchResult
import com.driveos.feature.gps.domain.routing.RouteProgressEngine
import com.driveos.feature.gps.service.AlertToneNavigationAudioProvider
import com.driveos.feature.gps.service.HardwareTierDetector
import com.driveos.feature.gps.service.NavigationAudioProvider
import com.driveos.feature.gps.service.RadarAlertAudioPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

interface GpsCoordinatorHost {
    val gpsCoordinator: GpsFeatureCoordinator
}

enum class GpsMapOwner {
    NONE,
    HOME_CARD,
    FULLSCREEN
}

/**
 * Coordinates `:feature-gps` settings, offline radar database, location updates,
 * audio alerts, and strict single-MapView ownership mutex.
 *
 * IMPORTANT: Never initializes MapLibre in its constructor or at app boot.
 */
class GpsFeatureCoordinator(
    private val context: Context,
    val settingsRepository: GpsSettingsRepository,
    private val radarRepository: HybridRadarRepository = HybridRadarRepository(context)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioPlayer = RadarAlertAudioPlayer(context)
    private val navigationAudioProvider: NavigationAudioProvider = AlertToneNavigationAudioProvider(context)
    private val routeProgressEngine = RouteProgressEngine()
    private val offlineCacheManager = OfflineMapCacheManager(context)
    private var routingJob: Job? = null

    val offlineCacheState: StateFlow<OfflineCacheUiState> = offlineCacheManager.state

    val settings: StateFlow<GpsSettings> = settingsRepository.settingsFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = GpsSettings()
    )

    private val _databaseStatus = MutableStateFlow(RadarDatabaseStatus())
    val databaseStatus: StateFlow<RadarDatabaseStatus> = _databaseStatus.asStateFlow()

    private val _latestLocation = MutableStateFlow(LocationSnapshot())
    val latestLocation: StateFlow<LocationSnapshot> = _latestLocation.asStateFlow()

    private val _gpsTelemetry = MutableStateFlow(GpsHomeTelemetry())
    val gpsTelemetry: StateFlow<GpsHomeTelemetry> = _gpsTelemetry.asStateFlow()

    private val _activeMapOwner = MutableStateFlow(GpsMapOwner.NONE)
    val activeMapOwner: StateFlow<GpsMapOwner> = _activeMapOwner.asStateFlow()

    private val _isOfflineFallback = MutableStateFlow(false)
    val isOfflineFallback: StateFlow<Boolean> = _isOfflineFallback.asStateFlow()

    private val _navigationState = MutableStateFlow(NavigationProgressState())
    val navigationState: StateFlow<NavigationProgressState> = _navigationState.asStateFlow()

    @Volatile
    private var activeRadars: List<RadarPoint> = emptyList()

    init {
        scope.launch {
            settings.collect { current ->
                reloadDatabaseInternal(current)
                recomputeTelemetry()
            }
        }
    }

    fun onLocationUpdate(snapshot: LocationSnapshot) {
        _latestLocation.value = snapshot
        recomputeTelemetry()
        updateActiveRouteProgress(snapshot)
    }

    suspend fun searchAddress(query: String): Result<List<PlaceSearchResult>> {
        val loc = _latestLocation.value
        return AddressSearchClient.search(
            query = query,
            biasLat = if (loc.hasFix) loc.latitude else null,
            biasLng = if (loc.hasFix) loc.longitude else null
        )
    }

    fun startRouteTo(place: PlaceSearchResult) {
        scope.launch { settingsRepository.addRecentDestination(place) }
        startRouteTo(place.displayName, place.lat, place.lng)
    }

    fun startRouteTo(destinationName: String, destLat: Double, destLng: Double) {
        val loc = _latestLocation.value
        val origin = if (loc.hasFix) {
            GeoPoint(loc.latitude, loc.longitude)
        } else {
            _navigationState.update {
                it.copy(lastError = "Aguardando sinal GPS para calcular a rota.")
            }
            return
        }
        val dest = GeoPoint(destLat, destLng)
        requestRouteFetch(origin, dest, destinationName, isRecalculation = false)
    }

    fun refreshOfflineCache() {
        offlineCacheManager.refreshRegions()
    }

    fun downloadOfflineRegion(option: OfflineRadiusOption, label: String? = null) {
        val loc = _latestLocation.value
        if (!loc.hasFix) {
            _navigationState.update {
                it.copy(lastError = "Aguardando sinal GPS para salvar o mapa da sua região.")
            }
            return
        }
        val regionLabel = label?.takeIf { it.isNotBlank() } ?: "Região atual (${option.label})"
        offlineCacheManager.downloadRegion(
            label = regionLabel,
            centerLat = loc.latitude,
            centerLng = loc.longitude,
            option = option
        )
    }

    fun deleteOfflineRegion(regionId: Long) {
        offlineCacheManager.deleteRegion(regionId)
    }

    fun clearOfflineMapCache() {
        offlineCacheManager.clearAllCache()
    }

    fun setHomeCardCleanMode(enabled: Boolean) {
        scope.launch { settingsRepository.setHomeCardCleanMode(enabled) }
    }

    fun setRadarAlertsEnabled(enabled: Boolean) {
        scope.launch { settingsRepository.setRadarAlertsEnabled(enabled) }
    }

    fun clearRecentDestinations() {
        scope.launch { settingsRepository.clearRecentDestinations() }
    }

    fun cancelRoute() {
        routingJob?.cancel()
        routingJob = null
        _navigationState.value = routeProgressEngine.clearRoute()
    }

    fun setNavigationSoundPack(pack: NavigationSoundPack) {
        scope.launch { settingsRepository.setNavigationSoundPack(pack) }
    }

    private fun requestRouteFetch(
        origin: GeoPoint,
        destination: GeoPoint,
        destinationName: String,
        isRecalculation: Boolean
    ) {
        routingJob?.cancel()
        _navigationState.update {
            it.copy(isRecalculating = true, lastError = null)
        }
        routingJob = scope.launch {
            val result = OsrmRoutingClient.fetchRoute(origin, destination, destinationName)
            result.onSuccess { route ->
                _navigationState.value = routeProgressEngine.setRoute(route, System.currentTimeMillis())
                // Auto-cache only the route corridor when driving outside saved offline regions
                if (!isRecalculation && route.geometry.size >= 2) {
                    offlineCacheManager.downloadRouteCorridorIfNeeded(
                        destinationName = route.destinationName,
                        geometry = route.geometry
                    )
                }
            }.onFailure { err ->
                _navigationState.update { current ->
                    current.copy(
                        isRecalculating = false,
                        lastError = if (isRecalculation) {
                            "Recálculo falhou — mantendo rota atual."
                        } else {
                            err.message ?: "Não foi possível traçar a rota agora."
                        }
                    )
                }
            }
        }
    }

    private fun updateActiveRouteProgress(location: LocationSnapshot) {
        val current = _navigationState.value
        val activeRoute = current.activeRoute ?: return
        val tick = routeProgressEngine.onLocation(location, System.currentTimeMillis())
        _navigationState.value = tick.state.copy(
            isRecalculating = tick.state.isRecalculating || (routingJob?.isActive == true)
        )
        tick.audioCue?.let { cue ->
            navigationAudioProvider.playCue(cue, settings.value.navigationSoundPack)
        }
        if (tick.shouldRecalculate && location.hasFix && routingJob?.isActive != true) {
            requestRouteFetch(
                origin = GeoPoint(location.latitude, location.longitude),
                destination = activeRoute.destination,
                destinationName = activeRoute.destinationName,
                isRecalculation = true
            )
        }
    }

    fun setOfflineFallback(offline: Boolean) {
        if (_isOfflineFallback.value != offline) {
            _isOfflineFallback.value = offline
            recomputeTelemetry()
        }
    }

    fun acquireMapOwner(owner: GpsMapOwner) {
        if (owner == GpsMapOwner.FULLSCREEN) {
            _activeMapOwner.value = GpsMapOwner.FULLSCREEN
        } else if (owner == GpsMapOwner.HOME_CARD && _activeMapOwner.value != GpsMapOwner.FULLSCREEN) {
            _activeMapOwner.value = GpsMapOwner.HOME_CARD
        }
    }

    fun releaseMapOwner(owner: GpsMapOwner) {
        if (_activeMapOwner.value == owner) {
            _activeMapOwner.value = GpsMapOwner.NONE
        }
    }

    fun resolvedMaxFps(): Int =
        HardwareTierDetector.resolveMaxFps(context, settings.value.performanceProfile)

    fun radarsWithin5Km(lat: Double, lng: Double): List<RadarPoint> =
        RadarProximityEngine.filterWithinRadius(lat, lng, activeRadars, radiusMeters = 5_000.0)

    fun setNativeGpsEnabled(enabled: Boolean) {
        scope.launch { settingsRepository.setNativeGpsEnabled(enabled) }
    }

    fun setPerformanceProfile(profile: GpsPerformanceProfile) {
        scope.launch { settingsRepository.setPerformanceProfile(profile) }
    }

    fun setRadarAlertDistanceMeters(meters: Int) {
        scope.launch { settingsRepository.setRadarAlertDistanceMeters(meters) }
    }

    fun setRadarSoundMode(mode: RadarSoundMode) {
        scope.launch { settingsRepository.setRadarSoundMode(mode) }
    }

    fun setOfflineCacheMaxMb(maxMb: Int) {
        scope.launch { settingsRepository.setOfflineCacheMaxMb(maxMb) }
    }

    fun setRadarImportMode(mode: RadarImportMode) {
        scope.launch { settingsRepository.setRadarImportMode(mode) }
    }

    fun setOsmFallbackMirrorUrl(url: String) {
        scope.launch { settingsRepository.setOsmFallbackMirrorUrl(url) }
    }

    suspend fun importMapaRadarContent(
        fileName: String,
        rawContent: String
    ): RadarImportValidationResult {
        val current = settings.value
        val (validation, loaded) = radarRepository.importMapaRadarTxt(rawContent, current.radarImportMode)
        if (validation.isValid && loaded != null) {
            activeRadars = loaded.activePoints
            settingsRepository.setImportedRadarMetadata(fileName, validation.points.size)
            _databaseStatus.update {
                it.copy(
                    osmCount = loaded.osmPoints.size,
                    importedCount = loaded.importedPoints.size,
                    activeCount = loaded.activePoints.size,
                    importedFileName = fileName,
                    importMode = current.radarImportMode,
                    lastError = null
                )
            }
            recomputeTelemetry()
        } else {
            _databaseStatus.update { it.copy(lastError = validation.errorMessage) }
        }
        return validation
    }

    fun removeImportedDatabase() {
        scope.launch {
            val mode = settings.value.radarImportMode
            val loaded = radarRepository.removeImportedDatabase(mode)
            activeRadars = loaded.activePoints
            settingsRepository.setImportedRadarMetadata(null, 0)
            _databaseStatus.update {
                it.copy(
                    osmCount = loaded.osmPoints.size,
                    importedCount = 0,
                    activeCount = loaded.activePoints.size,
                    importedFileName = null,
                    lastError = null
                )
            }
            recomputeTelemetry()
        }
    }

    fun refreshOsmDatabaseOnline(onComplete: (Result<Int>) -> Unit = {}) {
        if (_databaseStatus.value.isUpdating) return
        scope.launch {
            val current = settings.value
            _databaseStatus.update { it.copy(isUpdating = true, lastError = null) }
            val result = OverpassRadarUpdater.fetchBrazilRadars(
                fallbackMirrorUrl = current.osmFallbackMirrorUrl
            )
            result.onSuccess { points ->
                val (dateLabel, loaded) = radarRepository.saveUpdatedOsmRadars(points, current.radarImportMode)
                activeRadars = loaded.activePoints
                settingsRepository.setOsmUpdatedAt(dateLabel)
                _databaseStatus.update {
                    it.copy(
                        osmCount = loaded.osmPoints.size,
                        importedCount = loaded.importedPoints.size,
                        activeCount = loaded.activePoints.size,
                        osmUpdatedAt = dateLabel,
                        isUpdating = false,
                        lastError = null
                    )
                }
                recomputeTelemetry()
                onComplete(Result.success(points.size))
            }.onFailure { err ->
                _databaseStatus.update {
                    it.copy(
                        isUpdating = false,
                        lastError = err.message ?: "Não foi possível atualizar a base OSM."
                    )
                }
                onComplete(Result.failure(err))
            }
        }
    }

    private suspend fun reloadDatabaseInternal(current: GpsSettings) {
        val loaded = radarRepository.load(current.radarImportMode)
        activeRadars = loaded.activePoints
        _databaseStatus.update {
            it.copy(
                osmCount = loaded.osmPoints.size,
                importedCount = loaded.importedPoints.size,
                activeCount = loaded.activePoints.size,
                osmUpdatedAt = loaded.osmUpdatedAt ?: current.osmUpdatedAt,
                importedFileName = if (loaded.importedPoints.isNotEmpty()) current.importedRadarFileName else null,
                importMode = current.radarImportMode
            )
        }
    }

    private fun recomputeTelemetry() {
        val currentSettings = settings.value
        val loc = _latestLocation.value
        if (!currentSettings.nativeGpsEnabled) {
            _gpsTelemetry.value = GpsHomeTelemetry(
                enabled = false,
                hasFix = loc.hasFix,
                currentSpeedKmh = loc.speedKmh,
                activeRadar = null,
                isOfflineFallback = _isOfflineFallback.value,
                radarCount = activeRadars.size
            )
            audioPlayer.maybePlay(null, RadarSoundMode.SILENT)
            return
        }

        val activeAlert = if (currentSettings.radarAlertsEnabled) {
            RadarProximityEngine.findClosestAlert(
                location = loc,
                radars = activeRadars,
                alertDistanceMeters = currentSettings.radarAlertDistanceMeters
            )
        } else {
            null
        }
        _gpsTelemetry.value = GpsHomeTelemetry(
            enabled = true,
            hasFix = loc.hasFix,
            currentSpeedKmh = loc.speedKmh,
            activeRadar = activeAlert,
            isOfflineFallback = _isOfflineFallback.value,
            radarCount = activeRadars.size
        )
        audioPlayer.maybePlay(
            activeAlert,
            if (currentSettings.radarAlertsEnabled) currentSettings.radarSoundMode else RadarSoundMode.SILENT
        )
    }
}
