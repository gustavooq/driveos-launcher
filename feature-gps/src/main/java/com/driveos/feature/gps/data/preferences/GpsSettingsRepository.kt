package com.driveos.feature.gps.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.driveos.core.telemetry.GpsPerformanceProfile
import com.driveos.core.telemetry.RadarSoundMode
import com.driveos.feature.gps.domain.radar.RadarImportMode
import com.driveos.feature.gps.domain.routing.NavigationSoundPack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.gpsDataStore: DataStore<Preferences> by preferencesDataStore(name = "driveos_gps_prefs")

data class GpsSettings(
    val nativeGpsEnabled: Boolean = false,
    val performanceProfile: GpsPerformanceProfile = GpsPerformanceProfile.AUTO,
    val radarAlertDistanceMeters: Int = 500,
    val radarSoundMode: RadarSoundMode = RadarSoundMode.OVERSPEED_ONLY,
    val navigationSoundPack: NavigationSoundPack = NavigationSoundPack.ALERT_SOUNDS,
    val offlineCacheMaxMb: Int = 150,
    val radarImportMode: RadarImportMode = RadarImportMode.COMPLEMENT,
    val osmUpdatedAt: String = "Base embarcada",
    val importedRadarFileName: String? = null,
    val importedRadarCount: Int = 0,
    val osmFallbackMirrorUrl: String = ""
) {
    companion object {
        val ALLOWED_ALERT_DISTANCES = listOf(300, 500, 800)
        val ALLOWED_CACHE_LIMITS_MB = listOf(50, 150, 300)
    }
}

class GpsSettingsRepository(private val context: Context) {

    private object Keys {
        val NATIVE_GPS_ENABLED = booleanPreferencesKey("native_gps_enabled")
        val PERFORMANCE_PROFILE = stringPreferencesKey("performance_profile")
        val RADAR_ALERT_DISTANCE_METERS = intPreferencesKey("radar_alert_distance_meters")
        val RADAR_SOUND_MODE = stringPreferencesKey("radar_sound_mode")
        val NAVIGATION_SOUND_PACK = stringPreferencesKey("navigation_sound_pack")
        val OFFLINE_CACHE_MAX_MB = intPreferencesKey("offline_cache_max_mb")
        val RADAR_IMPORT_MODE = stringPreferencesKey("radar_import_mode")
        val OSM_UPDATED_AT = stringPreferencesKey("osm_updated_at")
        val IMPORTED_RADAR_FILE_NAME = stringPreferencesKey("imported_radar_file_name")
        val IMPORTED_RADAR_COUNT = intPreferencesKey("imported_radar_count")
        val OSM_FALLBACK_MIRROR_URL = stringPreferencesKey("osm_fallback_mirror_url")
    }

    val settingsFlow: Flow<GpsSettings> = context.gpsDataStore.data.map { prefs ->
        val rawDist = prefs[Keys.RADAR_ALERT_DISTANCE_METERS] ?: 500
        val rawCache = prefs[Keys.OFFLINE_CACHE_MAX_MB] ?: 150
        GpsSettings(
            nativeGpsEnabled = prefs[Keys.NATIVE_GPS_ENABLED] ?: false,
            performanceProfile = GpsPerformanceProfile.fromId(prefs[Keys.PERFORMANCE_PROFILE]),
            radarAlertDistanceMeters = if (rawDist in GpsSettings.ALLOWED_ALERT_DISTANCES) rawDist else 500,
            radarSoundMode = RadarSoundMode.fromId(prefs[Keys.RADAR_SOUND_MODE]),
            navigationSoundPack = NavigationSoundPack.fromId(prefs[Keys.NAVIGATION_SOUND_PACK]),
            offlineCacheMaxMb = if (rawCache in GpsSettings.ALLOWED_CACHE_LIMITS_MB) rawCache else 150,
            radarImportMode = RadarImportMode.fromId(prefs[Keys.RADAR_IMPORT_MODE]),
            osmUpdatedAt = prefs[Keys.OSM_UPDATED_AT]?.takeIf { it.isNotBlank() } ?: "Base embarcada",
            importedRadarFileName = prefs[Keys.IMPORTED_RADAR_FILE_NAME]?.takeIf { it.isNotBlank() },
            importedRadarCount = prefs[Keys.IMPORTED_RADAR_COUNT] ?: 0,
            osmFallbackMirrorUrl = prefs[Keys.OSM_FALLBACK_MIRROR_URL].orEmpty()
        )
    }

    suspend fun getSettings(): GpsSettings = settingsFlow.first()

    suspend fun restoreSettings(restored: GpsSettings) {
        val safeDist = if (restored.radarAlertDistanceMeters in GpsSettings.ALLOWED_ALERT_DISTANCES) {
            restored.radarAlertDistanceMeters
        } else {
            500
        }
        val safeCache = if (restored.offlineCacheMaxMb in GpsSettings.ALLOWED_CACHE_LIMITS_MB) {
            restored.offlineCacheMaxMb
        } else {
            150
        }
        context.gpsDataStore.edit { prefs ->
            prefs[Keys.NATIVE_GPS_ENABLED] = restored.nativeGpsEnabled
            prefs[Keys.PERFORMANCE_PROFILE] = restored.performanceProfile.id
            prefs[Keys.RADAR_ALERT_DISTANCE_METERS] = safeDist
            prefs[Keys.RADAR_SOUND_MODE] = restored.radarSoundMode.id
            prefs[Keys.NAVIGATION_SOUND_PACK] = restored.navigationSoundPack.id
            prefs[Keys.OFFLINE_CACHE_MAX_MB] = safeCache
            prefs[Keys.RADAR_IMPORT_MODE] = restored.radarImportMode.id
            prefs[Keys.OSM_FALLBACK_MIRROR_URL] = restored.osmFallbackMirrorUrl.trim()
        }
    }

    suspend fun setNativeGpsEnabled(enabled: Boolean) {
        context.gpsDataStore.edit { it[Keys.NATIVE_GPS_ENABLED] = enabled }
    }

    suspend fun setPerformanceProfile(profile: GpsPerformanceProfile) {
        context.gpsDataStore.edit { it[Keys.PERFORMANCE_PROFILE] = profile.id }
    }

    suspend fun setRadarAlertDistanceMeters(meters: Int) {
        val safe = if (meters in GpsSettings.ALLOWED_ALERT_DISTANCES) meters else 500
        context.gpsDataStore.edit { it[Keys.RADAR_ALERT_DISTANCE_METERS] = safe }
    }

    suspend fun setRadarSoundMode(mode: RadarSoundMode) {
        context.gpsDataStore.edit { it[Keys.RADAR_SOUND_MODE] = mode.id }
    }

    suspend fun setNavigationSoundPack(pack: NavigationSoundPack) {
        context.gpsDataStore.edit { it[Keys.NAVIGATION_SOUND_PACK] = pack.id }
    }

    suspend fun setOfflineCacheMaxMb(maxMb: Int) {
        val safe = if (maxMb in GpsSettings.ALLOWED_CACHE_LIMITS_MB) maxMb else 150
        context.gpsDataStore.edit { it[Keys.OFFLINE_CACHE_MAX_MB] = safe }
    }

    suspend fun setRadarImportMode(mode: RadarImportMode) {
        context.gpsDataStore.edit { it[Keys.RADAR_IMPORT_MODE] = mode.id }
    }

    suspend fun setOsmUpdatedAt(label: String) {
        context.gpsDataStore.edit { it[Keys.OSM_UPDATED_AT] = label }
    }

    suspend fun setImportedRadarMetadata(fileName: String?, count: Int) {
        context.gpsDataStore.edit { prefs ->
            if (fileName.isNullOrBlank() || count <= 0) {
                prefs.remove(Keys.IMPORTED_RADAR_FILE_NAME)
                prefs[Keys.IMPORTED_RADAR_COUNT] = 0
            } else {
                prefs[Keys.IMPORTED_RADAR_FILE_NAME] = fileName
                prefs[Keys.IMPORTED_RADAR_COUNT] = count
            }
        }
    }

    suspend fun setOsmFallbackMirrorUrl(url: String) {
        context.gpsDataStore.edit { it[Keys.OSM_FALLBACK_MIRROR_URL] = url.trim() }
    }
}
