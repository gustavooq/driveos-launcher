package com.driveos.feature.gps.coordinator

import android.content.Context
import com.driveos.core.telemetry.GpsHomeTelemetry
import com.driveos.core.telemetry.GpsPerformanceProfile
import com.driveos.core.telemetry.LocationSnapshot
import com.driveos.core.telemetry.RadarSoundMode
import com.driveos.feature.gps.data.preferences.GpsSettings
import com.driveos.feature.gps.data.preferences.GpsSettingsRepository
import com.driveos.feature.gps.data.radar.HybridRadarRepository
import com.driveos.feature.gps.data.radar.OverpassRadarUpdater
import com.driveos.feature.gps.domain.radar.RadarDatabaseStatus
import com.driveos.feature.gps.domain.radar.RadarImportMode
import com.driveos.feature.gps.domain.radar.RadarImportValidationResult
import com.driveos.feature.gps.domain.radar.RadarPoint
import com.driveos.feature.gps.domain.radar.RadarProximityEngine
import com.driveos.feature.gps.service.HardwareTierDetector
import com.driveos.feature.gps.service.RadarAlertAudioPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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

        val activeAlert = RadarProximityEngine.findClosestAlert(
            location = loc,
            radars = activeRadars,
            alertDistanceMeters = currentSettings.radarAlertDistanceMeters
        )
        _gpsTelemetry.value = GpsHomeTelemetry(
            enabled = true,
            hasFix = loc.hasFix,
            currentSpeedKmh = loc.speedKmh,
            activeRadar = activeAlert,
            isOfflineFallback = _isOfflineFallback.value,
            radarCount = activeRadars.size
        )
        audioPlayer.maybePlay(activeAlert, currentSettings.radarSoundMode)
    }
}
