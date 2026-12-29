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
import com.driveos.feature.gps.domain.routing.PlaceSearchResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.gpsDataStore: DataStore<Preferences> by preferencesDataStore(name = "driveos_gps_prefs")

data class GpsSettings(
    val nativeGpsEnabled: Boolean = false,
    val homeCardCleanMode: Boolean = false,
    val radarAlertsEnabled: Boolean = true,
    val performanceProfile: GpsPerformanceProfile = GpsPerformanceProfile.AUTO,
    val radarAlertDistanceMeters: Int = 500,
    val radarSoundMode: RadarSoundMode = RadarSoundMode.OVERSPEED_ONLY,
    val navigationSoundPack: NavigationSoundPack = NavigationSoundPack.ALERT_SOUNDS,
    val offlineCacheMaxMb: Int = 150,
    val radarImportMode: RadarImportMode = RadarImportMode.COMPLEMENT,
    val osmUpdatedAt: String = "Base embarcada",
    val importedRadarFileName: String? = null,
    val importedRadarCount: Int = 0,
    val osmFallbackMirrorUrl: String = "",
    val recentDestinations: List<PlaceSearchResult> = emptyList()
) {
    companion object {
        val ALLOWED_ALERT_DISTANCES = listOf(300, 500, 800)
        val ALLOWED_CACHE_LIMITS_MB = listOf(50, 150, 300)
        const val MAX_RECENT_DESTINATIONS = 5
    }
}

class GpsSettingsRepository(private val context: Context) {

    private object Keys {
        val NATIVE_GPS_ENABLED = booleanPreferencesKey("native_gps_enabled")
        val HOME_CARD_CLEAN_MODE = booleanPreferencesKey("home_card_clean_mode")
        val RADAR_ALERTS_ENABLED = booleanPreferencesKey("radar_alerts_enabled")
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
        val RECENT_DESTINATIONS_JSON = stringPreferencesKey("recent_destinations_json")
    }

    val settingsFlow: Flow<GpsSettings> = context.gpsDataStore.data.map { prefs ->
        val rawDist = prefs[Keys.RADAR_ALERT_DISTANCE_METERS] ?: 500
        val rawCache = prefs[Keys.OFFLINE_CACHE_MAX_MB] ?: 150
        GpsSettings(
            nativeGpsEnabled = prefs[Keys.NATIVE_GPS_ENABLED] ?: false,
            homeCardCleanMode = prefs[Keys.HOME_CARD_CLEAN_MODE] ?: false,
            radarAlertsEnabled = prefs[Keys.RADAR_ALERTS_ENABLED] ?: true,
            performanceProfile = GpsPerformanceProfile.fromId(prefs[Keys.PERFORMANCE_PROFILE]),
            radarAlertDistanceMeters = if (rawDist in GpsSettings.ALLOWED_ALERT_DISTANCES) rawDist else 500,
            radarSoundMode = RadarSoundMode.fromId(prefs[Keys.RADAR_SOUND_MODE]),
            navigationSoundPack = NavigationSoundPack.fromId(prefs[Keys.NAVIGATION_SOUND_PACK]),
            offlineCacheMaxMb = if (rawCache in GpsSettings.ALLOWED_CACHE_LIMITS_MB) rawCache else 150,
            radarImportMode = RadarImportMode.fromId(prefs[Keys.RADAR_IMPORT_MODE]),
            osmUpdatedAt = prefs[Keys.OSM_UPDATED_AT]?.takeIf { it.isNotBlank() } ?: "Base embarcada",
            importedRadarFileName = prefs[Keys.IMPORTED_RADAR_FILE_NAME]?.takeIf { it.isNotBlank() },
            importedRadarCount = prefs[Keys.IMPORTED_RADAR_COUNT] ?: 0,
            osmFallbackMirrorUrl = prefs[Keys.OSM_FALLBACK_MIRROR_URL].orEmpty(),
            recentDestinations = decodeRecentDestinations(prefs[Keys.RECENT_DESTINATIONS_JSON])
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
            prefs[Keys.HOME_CARD_CLEAN_MODE] = restored.homeCardCleanMode
            prefs[Keys.RADAR_ALERTS_ENABLED] = restored.radarAlertsEnabled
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

    suspend fun setHomeCardCleanMode(enabled: Boolean) {
        context.gpsDataStore.edit { it[Keys.HOME_CARD_CLEAN_MODE] = enabled }
    }

    suspend fun setRadarAlertsEnabled(enabled: Boolean) {
        context.gpsDataStore.edit { it[Keys.RADAR_ALERTS_ENABLED] = enabled }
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

    suspend fun addRecentDestination(place: PlaceSearchResult) {
        context.gpsDataStore.edit { prefs ->
            val current = decodeRecentDestinations(prefs[Keys.RECENT_DESTINATIONS_JSON])
            val updated = mergeRecentDestination(current, place, GpsSettings.MAX_RECENT_DESTINATIONS)
            prefs[Keys.RECENT_DESTINATIONS_JSON] = encodeRecentDestinations(updated)
        }
    }

    suspend fun clearRecentDestinations() {
        context.gpsDataStore.edit { it.remove(Keys.RECENT_DESTINATIONS_JSON) }
    }

    companion object {
        fun mergeRecentDestination(
            existing: List<PlaceSearchResult>,
            added: PlaceSearchResult,
            maxItems: Int = GpsSettings.MAX_RECENT_DESTINATIONS
        ): List<PlaceSearchResult> {
            val cleanName = added.displayName.trim()
            if (cleanName.isBlank()) return existing.take(maxItems.coerceAtLeast(1))
            val normalized = added.copy(displayName = cleanName)
            val filtered = existing.filterNot { item ->
                item.displayName.equals(cleanName, ignoreCase = true) ||
                    (kotlin.math.abs(item.lat - normalized.lat) < 0.0005 &&
                        kotlin.math.abs(item.lng - normalized.lng) < 0.0005)
            }
            return (listOf(normalized) + filtered).take(maxItems.coerceAtLeast(1))
        }

        private fun encodeRecentDestinations(items: List<PlaceSearchResult>): String {
            val array = JSONArray()
            items.forEach { item ->
                array.put(
                    JSONObject().apply {
                        put("displayName", item.displayName)
                        put("subtitle", item.subtitle)
                        put("lat", item.lat)
                        put("lng", item.lng)
                    }
                )
            }
            return array.toString()
        }

        private fun decodeRecentDestinations(raw: String?): List<PlaceSearchResult> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val name = obj.optString("displayName", "").trim()
                        if (name.isBlank()) continue
                        add(
                            PlaceSearchResult(
                                displayName = name,
                                subtitle = obj.optString("subtitle", ""),
                                lat = obj.optDouble("lat", 0.0),
                                lng = obj.optDouble("lng", 0.0)
                            )
                        )
                    }
                }.take(GpsSettings.MAX_RECENT_DESTINATIONS)
            }.getOrDefault(emptyList())
        }
    }
}
