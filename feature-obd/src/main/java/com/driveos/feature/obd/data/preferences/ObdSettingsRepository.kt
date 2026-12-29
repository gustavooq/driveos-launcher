package com.driveos.feature.obd.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.driveos.core.telemetry.SpeedSourcePreference
import com.driveos.feature.obd.domain.model.AlertType
import com.driveos.feature.obd.domain.model.DashboardLayoutPreset
import com.driveos.feature.obd.domain.model.TripSnapshot
import com.driveos.feature.obd.domain.model.TripSummaryRecord
import com.driveos.feature.obd.obd.model.ObdPidCatalog
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.obd.model.SimulatorScenario
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.obdDataStore: DataStore<Preferences> by preferencesDataStore(name = "driveos_obd_prefs")

class ObdSettingsRepository(private val context: Context) {

    private object Keys {
        val SHOW_OBD_ON_HOME = booleanPreferencesKey("show_obd_on_home")
        val LAYOUT_PRESET = stringPreferencesKey("layout_preset")
        val CLUSTER_SLOTS = stringPreferencesKey("cluster_slots")
        val TECH_SLOTS = stringPreferencesKey("tech_slots")
        val MINIMAL_SLOTS = stringPreferencesKey("minimal_slots")

        val LAST_BT_ADDRESS = stringPreferencesKey("last_bt_address")
        val LAST_BT_NAME = stringPreferencesKey("last_bt_name")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val CLONE_COMPAT = booleanPreferencesKey("clone_compat")
        val BG_MONITORING = booleanPreferencesKey("bg_monitoring")
        val CRITICAL_AUDIO = booleanPreferencesKey("critical_audio")
        val DISABLED_ALERT_TYPES = stringPreferencesKey("disabled_alert_types")
        val SIMULATOR_ENABLED = booleanPreferencesKey("simulator_enabled")
        val SIMULATOR_SCENARIO = stringPreferencesKey("simulator_scenario")
        val SPEED_SOURCE_PREFERENCE = stringPreferencesKey("speed_source_preference")
        val RANGE_CALCULATION_MODE = stringPreferencesKey("range_calculation_mode")
        val CLUSTER_FONT_SCALE = stringPreferencesKey("cluster_font_scale")

        val TRIP_DISTANCE = doublePreferencesKey("trip_distance_km")
        val TRIP_ELAPSED = doublePreferencesKey("trip_elapsed_s")
        val TRIP_MOVING = doublePreferencesKey("trip_moving_s")
        val TRIP_FUEL_USED = doublePreferencesKey("trip_fuel_l")
        val TRIP_MAX_SPEED = doublePreferencesKey("trip_max_speed")
        val TRIP_MAX_COOLANT = doublePreferencesKey("trip_max_coolant")
        val TRIP_HAS_MAX_COOLANT = booleanPreferencesKey("trip_has_max_coolant")
        val TRIP_UPDATED_MS = longPreferencesKey("trip_updated_ms")
        val TRIP_HISTORY_JSON = stringPreferencesKey("trip_history_json")
    }

    val settingsFlow: Flow<ObdSettings> = context.obdDataStore.data.map { prefs ->
        val layoutPreset = prefs[Keys.LAYOUT_PRESET]?.let {
            runCatching { DashboardLayoutPreset.valueOf(it) }.getOrNull()
        } ?: DashboardLayoutPreset.CLUSTER

        val scenario = prefs[Keys.SIMULATOR_SCENARIO]?.let {
            runCatching { SimulatorScenario.valueOf(it) }.getOrNull()
        } ?: SimulatorScenario.NORMAL_DRIVE

        val speedSourcePreference = SpeedSourcePreference.fromId(prefs[Keys.SPEED_SOURCE_PREFERENCE])

        val tripSnapshot = TripSnapshot(
            distanceKm = prefs[Keys.TRIP_DISTANCE] ?: 0.0,
            elapsedSeconds = prefs[Keys.TRIP_ELAPSED] ?: 0.0,
            movingSeconds = prefs[Keys.TRIP_MOVING] ?: 0.0,
            fuelUsedLiters = prefs[Keys.TRIP_FUEL_USED] ?: 0.0,
            maxSpeedKmh = prefs[Keys.TRIP_MAX_SPEED] ?: 0.0,
            maxCoolantC = if (prefs[Keys.TRIP_HAS_MAX_COOLANT] == true) prefs[Keys.TRIP_MAX_COOLANT] else null,
            lastUpdatedEpochMs = prefs[Keys.TRIP_UPDATED_MS] ?: 0L
        )

        ObdSettings(
            showObdOnHome = prefs[Keys.SHOW_OBD_ON_HOME] ?: true,
            layoutPreset = layoutPreset,
            clusterSlots = decodeSlots(prefs[Keys.CLUSTER_SLOTS], ObdSettings.DEFAULT_CLUSTER_SLOTS),
            techGridSlots = decodeSlots(prefs[Keys.TECH_SLOTS], ObdSettings.DEFAULT_TECH_GRID_SLOTS),
            minimalSlots = decodeSlots(prefs[Keys.MINIMAL_SLOTS], ObdSettings.DEFAULT_MINIMAL_SLOTS),
            lastDeviceAddress = prefs[Keys.LAST_BT_ADDRESS] ?: "",
            lastDeviceName = prefs[Keys.LAST_BT_NAME] ?: "",
            autoReconnectOnStart = prefs[Keys.AUTO_RECONNECT] ?: true,
            cloneCompatMode = prefs[Keys.CLONE_COMPAT] ?: false,
            backgroundMonitoringEnabled = prefs[Keys.BG_MONITORING] ?: true,
            criticalAlertAudioEnabled = prefs[Keys.CRITICAL_AUDIO] ?: true,
            disabledAlertTypes = decodeDisabledAlertTypes(prefs[Keys.DISABLED_ALERT_TYPES]),
            simulatorEnabled = prefs[Keys.SIMULATOR_ENABLED] ?: false,
            simulatorScenario = scenario,
            speedSourcePreference = speedSourcePreference,
            rangeCalculationMode = RangeCalculationMode.fromId(prefs[Keys.RANGE_CALCULATION_MODE]),
            clusterFontScale = ClusterFontScale.fromId(prefs[Keys.CLUSTER_FONT_SCALE]),
            savedTripSnapshot = tripSnapshot,
            tripHistory = decodeTripHistory(prefs[Keys.TRIP_HISTORY_JSON])
        )
    }

    suspend fun getSettings(): ObdSettings = settingsFlow.first()

    suspend fun restoreSettings(restored: ObdSettings) {
        context.obdDataStore.edit { prefs ->
            prefs[Keys.SHOW_OBD_ON_HOME] = restored.showObdOnHome
            prefs[Keys.LAYOUT_PRESET] = restored.layoutPreset.name
            prefs[Keys.CLUSTER_SLOTS] = encodeSlots(
                if (restored.clusterSlots.size == ObdSettings.DEFAULT_CLUSTER_SLOTS.size) restored.clusterSlots
                else ObdSettings.DEFAULT_CLUSTER_SLOTS
            )
            prefs[Keys.TECH_SLOTS] = encodeSlots(
                if (restored.techGridSlots.size == ObdSettings.DEFAULT_TECH_GRID_SLOTS.size) restored.techGridSlots
                else ObdSettings.DEFAULT_TECH_GRID_SLOTS
            )
            prefs[Keys.MINIMAL_SLOTS] = encodeSlots(
                if (restored.minimalSlots.size == ObdSettings.DEFAULT_MINIMAL_SLOTS.size) restored.minimalSlots
                else ObdSettings.DEFAULT_MINIMAL_SLOTS
            )
            prefs[Keys.LAST_BT_ADDRESS] = restored.lastDeviceAddress
            prefs[Keys.LAST_BT_NAME] = restored.lastDeviceName
            prefs[Keys.AUTO_RECONNECT] = restored.autoReconnectOnStart
            prefs[Keys.CLONE_COMPAT] = restored.cloneCompatMode
            prefs[Keys.BG_MONITORING] = restored.backgroundMonitoringEnabled
            prefs[Keys.CRITICAL_AUDIO] = restored.criticalAlertAudioEnabled
            if (restored.disabledAlertTypes.isEmpty()) {
                prefs.remove(Keys.DISABLED_ALERT_TYPES)
            } else {
                prefs[Keys.DISABLED_ALERT_TYPES] = restored.disabledAlertTypes.joinToString(",") { it.name }
            }
            prefs[Keys.SIMULATOR_ENABLED] = restored.simulatorEnabled
            prefs[Keys.SIMULATOR_SCENARIO] = restored.simulatorScenario.name
            prefs[Keys.SPEED_SOURCE_PREFERENCE] = restored.speedSourcePreference.id
            prefs[Keys.RANGE_CALCULATION_MODE] = restored.rangeCalculationMode.id
            prefs[Keys.CLUSTER_FONT_SCALE] = restored.clusterFontScale.id
        }
    }

    suspend fun setRangeCalculationMode(mode: RangeCalculationMode) {
        context.obdDataStore.edit { it[Keys.RANGE_CALCULATION_MODE] = mode.id }
    }

    suspend fun setClusterFontScale(scale: ClusterFontScale) {
        context.obdDataStore.edit { it[Keys.CLUSTER_FONT_SCALE] = scale.id }
    }

    suspend fun setShowObdOnHome(enabled: Boolean) {
        context.obdDataStore.edit { it[Keys.SHOW_OBD_ON_HOME] = enabled }
    }

    suspend fun setLayoutPreset(preset: DashboardLayoutPreset) {
        context.obdDataStore.edit { it[Keys.LAYOUT_PRESET] = preset.name }
    }

    suspend fun updateSlotPid(preset: DashboardLayoutPreset, slotIndex: Int, pidId: ObdPidId) {
        context.obdDataStore.edit { prefs ->
            val key = when (preset) {
                DashboardLayoutPreset.CLUSTER -> Keys.CLUSTER_SLOTS
                DashboardLayoutPreset.TECH_GRID -> Keys.TECH_SLOTS
                DashboardLayoutPreset.MINIMAL_ROAD -> Keys.MINIMAL_SLOTS
            }
            val defaults = when (preset) {
                DashboardLayoutPreset.CLUSTER -> ObdSettings.DEFAULT_CLUSTER_SLOTS
                DashboardLayoutPreset.TECH_GRID -> ObdSettings.DEFAULT_TECH_GRID_SLOTS
                DashboardLayoutPreset.MINIMAL_ROAD -> ObdSettings.DEFAULT_MINIMAL_SLOTS
            }
            val list = decodeSlots(prefs[key], defaults).toMutableList()
            if (slotIndex in list.indices) {
                list[slotIndex] = pidId
                prefs[key] = encodeSlots(list)
            }
        }
    }

    suspend fun resetLayoutSlots(preset: DashboardLayoutPreset) {
        context.obdDataStore.edit { prefs ->
            when (preset) {
                DashboardLayoutPreset.CLUSTER -> prefs.remove(Keys.CLUSTER_SLOTS)
                DashboardLayoutPreset.TECH_GRID -> prefs.remove(Keys.TECH_SLOTS)
                DashboardLayoutPreset.MINIMAL_ROAD -> prefs.remove(Keys.MINIMAL_SLOTS)
            }
        }
    }

    suspend fun setLastBluetoothDevice(address: String, name: String) {
        context.obdDataStore.edit {
            it[Keys.LAST_BT_ADDRESS] = address
            it[Keys.LAST_BT_NAME] = name
        }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.obdDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setCloneCompatMode(enabled: Boolean) {
        context.obdDataStore.edit { it[Keys.CLONE_COMPAT] = enabled }
    }

    suspend fun setBackgroundMonitoring(enabled: Boolean) {
        context.obdDataStore.edit { it[Keys.BG_MONITORING] = enabled }
    }

    suspend fun setCriticalAlertAudio(enabled: Boolean) {
        context.obdDataStore.edit { it[Keys.CRITICAL_AUDIO] = enabled }
    }

    suspend fun setAlertTypeEnabled(type: AlertType, enabled: Boolean) {
        context.obdDataStore.edit { prefs ->
            val current = decodeDisabledAlertTypes(prefs[Keys.DISABLED_ALERT_TYPES]).toMutableSet()
            if (enabled) {
                current.remove(type)
            } else {
                current.add(type)
            }
            if (current.isEmpty()) {
                prefs.remove(Keys.DISABLED_ALERT_TYPES)
            } else {
                prefs[Keys.DISABLED_ALERT_TYPES] = current.joinToString(",") { it.name }
            }
        }
    }

    suspend fun setSimulatorEnabled(enabled: Boolean) {
        context.obdDataStore.edit { it[Keys.SIMULATOR_ENABLED] = enabled }
    }

    suspend fun setSimulatorScenario(scenario: SimulatorScenario) {
        context.obdDataStore.edit { it[Keys.SIMULATOR_SCENARIO] = scenario.name }
    }

    suspend fun setSpeedSourcePreference(preference: SpeedSourcePreference) {
        context.obdDataStore.edit { it[Keys.SPEED_SOURCE_PREFERENCE] = preference.id }
    }

    suspend fun saveTripSnapshot(snapshot: TripSnapshot) {
        context.obdDataStore.edit {
            it[Keys.TRIP_DISTANCE] = snapshot.distanceKm
            it[Keys.TRIP_ELAPSED] = snapshot.elapsedSeconds
            it[Keys.TRIP_MOVING] = snapshot.movingSeconds
            it[Keys.TRIP_FUEL_USED] = snapshot.fuelUsedLiters
            it[Keys.TRIP_MAX_SPEED] = snapshot.maxSpeedKmh
            if (snapshot.maxCoolantC != null) {
                it[Keys.TRIP_HAS_MAX_COOLANT] = true
                it[Keys.TRIP_MAX_COOLANT] = snapshot.maxCoolantC
            } else {
                it[Keys.TRIP_HAS_MAX_COOLANT] = false
                it.remove(Keys.TRIP_MAX_COOLANT)
            }
            it[Keys.TRIP_UPDATED_MS] = snapshot.lastUpdatedEpochMs
        }
    }

    suspend fun appendTripSummary(summary: TripSummaryRecord, maxItems: Int = MAX_TRIP_HISTORY) {
        context.obdDataStore.edit { prefs ->
            val current = decodeTripHistory(prefs[Keys.TRIP_HISTORY_JSON])
            val updated = (listOf(summary) + current.filterNot { it.id == summary.id })
                .take(maxItems.coerceAtLeast(1))
            prefs[Keys.TRIP_HISTORY_JSON] = encodeTripHistory(updated)
        }
    }

    companion object {
        const val MAX_TRIP_HISTORY = 30
    }

    suspend fun clearTripHistory() {
        context.obdDataStore.edit { it.remove(Keys.TRIP_HISTORY_JSON) }
    }

    private fun encodeTripHistory(items: List<TripSummaryRecord>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("endedAtEpochMs", item.endedAtEpochMs)
                put("distanceKm", item.distanceKm)
                put("elapsedSeconds", item.elapsedSeconds)
                put("movingSeconds", item.movingSeconds)
                put("averageSpeedKmh", item.averageSpeedKmh)
                put("maxSpeedKmh", item.maxSpeedKmh)
                if (item.averageKmPerL != null) put("averageKmPerL", item.averageKmPerL)
                if (item.maxCoolantC != null) put("maxCoolantC", item.maxCoolantC)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeTripHistory(raw: String?): List<TripSummaryRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        TripSummaryRecord(
                            id = obj.optLong("id", 0L),
                            endedAtEpochMs = obj.optLong("endedAtEpochMs", 0L),
                            distanceKm = obj.optDouble("distanceKm", 0.0),
                            elapsedSeconds = obj.optDouble("elapsedSeconds", 0.0),
                            movingSeconds = obj.optDouble("movingSeconds", 0.0),
                            averageSpeedKmh = obj.optDouble("averageSpeedKmh", 0.0),
                            maxSpeedKmh = obj.optDouble("maxSpeedKmh", 0.0),
                            averageKmPerL = if (obj.has("averageKmPerL") && !obj.isNull("averageKmPerL")) {
                                obj.optDouble("averageKmPerL")
                            } else {
                                null
                            },
                            maxCoolantC = if (obj.has("maxCoolantC") && !obj.isNull("maxCoolantC")) {
                                obj.optDouble("maxCoolantC")
                            } else {
                                null
                            }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeSlots(slots: List<ObdPidId>): String = slots.joinToString(",") { it.name }

    private fun decodeSlots(raw: String?, defaults: List<ObdPidId>): List<ObdPidId> {
        if (raw.isNullOrBlank()) return defaults
        val parsed = raw.split(",").mapNotNull { ObdPidCatalog.byNameOrNull(it.trim()) }
        return if (parsed.size == defaults.size) parsed else defaults
    }

    private fun decodeDisabledAlertTypes(raw: String?): Set<AlertType> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",")
            .mapNotNull { token ->
                val clean = token.trim()
                AlertType.entries.firstOrNull { it.name == clean }
            }
            .toSet()
    }
}
