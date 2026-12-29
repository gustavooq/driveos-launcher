package com.driveos.launcher.data.backup

import com.driveos.core.telemetry.FuelType
import com.driveos.core.telemetry.GpsPerformanceProfile
import com.driveos.core.telemetry.RadarSoundMode
import com.driveos.core.telemetry.SpeedSourcePreference
import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.core.ui.theme.DriveOsPalettes
import com.driveos.core.ui.theme.FontPreset
import com.driveos.core.ui.theme.ReadingScale
import com.driveos.core.ui.theme.ThemeColorMode
import com.driveos.feature.gps.data.preferences.GpsSettings
import com.driveos.feature.gps.domain.radar.RadarImportMode
import com.driveos.feature.obd.data.preferences.ClusterFontScale
import com.driveos.feature.obd.data.preferences.ObdSettings
import com.driveos.feature.obd.data.preferences.RangeCalculationMode
import com.driveos.feature.obd.domain.model.AlertType
import com.driveos.feature.obd.domain.model.DashboardLayoutPreset
import com.driveos.feature.obd.obd.model.ObdPidCatalog
import com.driveos.feature.obd.obd.model.ObdPidId
import com.driveos.feature.obd.obd.model.SimulatorScenario
import com.driveos.launcher.data.apps.FavoritesSlotManager
import com.driveos.launcher.data.model.BmwAccentPreset
import com.driveos.launcher.data.model.BmwClockCardMode
import com.driveos.launcher.data.model.BmwVehicleMetric
import com.driveos.launcher.data.model.ClockAlignment
import com.driveos.launcher.data.model.ClockFormat
import com.driveos.launcher.data.model.ClockSize
import com.driveos.launcher.data.model.DefaultMediaCoverStyle
import com.driveos.launcher.data.model.DrawerIconSize
import com.driveos.launcher.data.model.FontScalePreset
import com.driveos.launcher.data.model.HomeDisplayMode
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.PrimaryCardSlot
import com.driveos.launcher.data.model.SecondaryBottomSlot
import com.driveos.launcher.data.model.SecondaryTopSlot
import com.driveos.launcher.data.model.WelcomeAnimationStyle
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class DriveOsBackupPayload(
    val launcher: LauncherSettings,
    val vehicle: UnifiedVehicleProfile,
    val obd: ObdSettings,
    val gps: GpsSettings,
    val vehicleImageBytes: ByteArray? = null,
    val brandLogoBytes: ByteArray? = null,
    val fallbackCoverBytes: ByteArray? = null,
    val appVersion: String = "1.0.0",
    val exportedAtEpochMs: Long = System.currentTimeMillis()
)

object DriveOsBackupSerializer {

    const val SCHEMA_VERSION = 1
    private const val MAX_ASSET_BYTES = 10 * 1024 * 1024 // 10 MB per image asset

    private const val ENTRY_MANIFEST = "manifest.json"
    private const val ENTRY_LAUNCHER = "launcher.json"
    private const val ENTRY_VEHICLE = "vehicle.json"
    private const val ENTRY_OBD = "obd.json"
    private const val ENTRY_GPS = "gps.json"
    private const val ENTRY_VEHICLE_IMAGE = "assets/vehicle_image.bin"
    private const val ENTRY_BRAND_LOGO = "assets/brand_logo.bin"
    private const val ENTRY_FALLBACK_COVER = "assets/fallback_cover.bin"

    fun writeZip(payload: DriveOsBackupPayload, output: OutputStream) {
        ZipOutputStream(output).use { zip ->
            val manifest = JSONObject().apply {
                put("schemaVersion", SCHEMA_VERSION)
                put("appVersion", payload.appVersion)
                put("exportedAtEpochMs", payload.exportedAtEpochMs)
            }
            writeUtf8Entry(zip, ENTRY_MANIFEST, manifest.toString(2))
            writeUtf8Entry(zip, ENTRY_LAUNCHER, encodeLauncher(payload.launcher).toString(2))
            writeUtf8Entry(zip, ENTRY_VEHICLE, encodeVehicle(payload.vehicle).toString(2))
            writeUtf8Entry(zip, ENTRY_OBD, encodeObd(payload.obd).toString(2))
            writeUtf8Entry(zip, ENTRY_GPS, encodeGps(payload.gps).toString(2))

            payload.vehicleImageBytes?.takeIf { it.isNotEmpty() && it.size <= MAX_ASSET_BYTES }?.let {
                writeBinaryEntry(zip, ENTRY_VEHICLE_IMAGE, it)
            }
            payload.brandLogoBytes?.takeIf { it.isNotEmpty() && it.size <= MAX_ASSET_BYTES }?.let {
                writeBinaryEntry(zip, ENTRY_BRAND_LOGO, it)
            }
            payload.fallbackCoverBytes?.takeIf { it.isNotEmpty() && it.size <= MAX_ASSET_BYTES }?.let {
                writeBinaryEntry(zip, ENTRY_FALLBACK_COVER, it)
            }
        }
    }

    fun readZip(input: InputStream): Result<DriveOsBackupPayload> = runCatching {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name
                    if (name in ALLOWED_ENTRIES) {
                        val bytes = readBounded(zip, MAX_ASSET_BYTES)
                        entries[name] = bytes
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val manifestBytes = entries[ENTRY_MANIFEST]
            ?: error("Arquivo inválido: não é um backup do DriveOS.")
        val manifest = JSONObject(String(manifestBytes, Charsets.UTF_8))
        val schema = manifest.optInt("schemaVersion", -1)
        if (schema !in 1..SCHEMA_VERSION) {
            error("Versão de backup não suportada (schema $schema).")
        }

        val launcherBytes = entries[ENTRY_LAUNCHER]
            ?: error("Backup incompleto: configurações do Launcher ausentes.")
        val vehicleBytes = entries[ENTRY_VEHICLE]
            ?: error("Backup incompleto: dados do veículo ausentes.")
        val obdBytes = entries[ENTRY_OBD]
            ?: error("Backup incompleto: configurações do OBD-II ausentes.")
        val gpsBytes = entries[ENTRY_GPS]
            ?: error("Backup incompleto: configurações do GPS ausentes.")

        DriveOsBackupPayload(
            launcher = decodeLauncher(JSONObject(String(launcherBytes, Charsets.UTF_8))),
            vehicle = decodeVehicle(JSONObject(String(vehicleBytes, Charsets.UTF_8))),
            obd = decodeObd(JSONObject(String(obdBytes, Charsets.UTF_8))),
            gps = decodeGps(JSONObject(String(gpsBytes, Charsets.UTF_8))),
            vehicleImageBytes = entries[ENTRY_VEHICLE_IMAGE]?.takeIf { it.isNotEmpty() },
            brandLogoBytes = entries[ENTRY_BRAND_LOGO]?.takeIf { it.isNotEmpty() },
            fallbackCoverBytes = entries[ENTRY_FALLBACK_COVER]?.takeIf { it.isNotEmpty() },
            appVersion = manifest.optString("appVersion", "1.0.0"),
            exportedAtEpochMs = manifest.optLong("exportedAtEpochMs", 0L)
        )
    }

    private fun encodeLauncher(s: LauncherSettings): JSONObject = JSONObject().apply {
        put("useAlbumAccentColor", s.useAlbumAccentColor)
        put("fixedAccentColorHex", s.fixedAccentColorHex)
        put("fontPreset", s.fontPreset.id)
        put("readingScale", s.readingScale.id)
        put("themeId", s.themeId)
        put("themeColorMode", s.themeColorMode.id)
        put("homeDisplayMode", s.homeDisplayMode.id)
        put("swapHomeSides", s.swapHomeSides)
        put("useAudioControlsOnHome", s.useAudioControlsOnHome)
        put("primaryCardSlot", s.primaryCardSlot.id)
        put("secondaryTopSlot", s.secondaryTopSlot.id)
        put("secondaryBottomSlot", s.secondaryBottomSlot.id)
        put("clockFormat", s.clockFormat.id)
        put("clockAlignment", s.clockAlignment.id)
        put("clockSize", s.clockSize.id)
        put("useOemIcons", s.useOemIcons)
        put("drivingModeBlockPopups", s.drivingModeBlockPopups)
        put("fullscreenMode", s.fullscreenMode)
        put("homeAddress", s.homeAddress)
        if (s.homeLat != null) put("homeLat", s.homeLat)
        if (s.homeLng != null) put("homeLng", s.homeLng)
        put("workAddress", s.workAddress)
        if (s.workLat != null) put("workLat", s.workLat)
        if (s.workLng != null) put("workLng", s.workLng)
        put("defaultNavPackage", s.defaultNavPackage)
        put("defaultMusicSource", s.defaultMusicSource)
        put("drawerIconSize", s.drawerIconSize.id)
        put("bmwAccentPreset", s.bmwAccentPreset.id)
        put("bmwClockCardMode", s.bmwClockCardMode.id)
        put("bmwVehicleSlot1", s.bmwVehicleSlot1.id)
        put("bmwVehicleSlot2", s.bmwVehicleSlot2.id)
        put("bmwVehicleSlot3", s.bmwVehicleSlot3.id)
        put("pioneerMenuSlots", JSONArray(s.pioneerMenuSlots))
        put("welcomeAnimationStyle", s.welcomeAnimationStyle.id)
        put("defaultMediaCoverStyle", s.defaultMediaCoverStyle.id)
        put("vwPlayFontScale", s.vwPlayFontScale.id)
        put("playerFontScale", s.playerFontScale.id)
        put("telemetryConsentEnabled", s.telemetryConsentEnabled)
        put("favoriteApps", JSONObject().apply {
            s.favoriteApps.forEach { (slot, component) -> put(slot.toString(), component) }
        })
        put("hiddenApps", JSONArray(s.hiddenApps.toList()))
        put("drawerCustomOrder", JSONArray(s.drawerCustomOrder))
    }

    private fun decodeLauncher(obj: JSONObject): LauncherSettings {
        val favMap = mutableMapOf<Int, String>()
        val favObj = obj.optJSONObject("favoriteApps")
        if (favObj != null) {
            val keys = favObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val slot = key.toIntOrNull()
                val value = favObj.optString(key, "")
                if (slot != null && slot in 0..FavoritesSlotManager.VALID_SLOT_RANGE_END && value.isNotBlank()) {
                    favMap[slot] = value
                }
            }
        }
        val hidden = decodeStringArray(obj.optJSONArray("hiddenApps")).toSet()
        val drawerOrder = decodeStringArray(obj.optJSONArray("drawerCustomOrder"))
        val pioneerSlots = decodeStringArray(obj.optJSONArray("pioneerMenuSlots"))
            .take(LauncherSettings.MAX_PIONEER_MENU_SLOTS)
            .ifEmpty { LauncherSettings.DEFAULT_PIONEER_MENU_SLOTS }

        val rawFontPreset = FontPreset.fromId(obj.optString("fontPreset", FontPreset.OEM_CLEAN.id))
        val safeFontPreset = if (rawFontPreset == FontPreset.CUSTOM) FontPreset.OEM_CLEAN else rawFontPreset

        return LauncherSettings(
            useAlbumAccentColor = obj.optBoolean("useAlbumAccentColor", true),
            fixedAccentColorHex = obj.optLong("fixedAccentColorHex", DriveOsPalettes.DEFAULT_ACCENT),
            fontPreset = safeFontPreset,
            customFontPath = null,
            readingScale = ReadingScale.fromId(obj.optString("readingScale")),
            themeId = obj.optString("themeId", "oem_clean").ifBlank { "oem_clean" },
            themeColorMode = ThemeColorMode.fromId(obj.optString("themeColorMode")),
            homeDisplayMode = HomeDisplayMode.fromId(obj.optString("homeDisplayMode")),
            swapHomeSides = obj.optBoolean("swapHomeSides", false),
            useAudioControlsOnHome = obj.optBoolean("useAudioControlsOnHome", false),
            primaryCardSlot = PrimaryCardSlot.fromId(obj.optString("primaryCardSlot")),
            secondaryTopSlot = SecondaryTopSlot.fromId(obj.optString("secondaryTopSlot")),
            secondaryBottomSlot = SecondaryBottomSlot.fromId(obj.optString("secondaryBottomSlot")),
            clockFormat = ClockFormat.fromId(obj.optString("clockFormat")),
            clockAlignment = ClockAlignment.fromId(obj.optString("clockAlignment")),
            clockSize = ClockSize.fromId(obj.optString("clockSize")),
            useOemIcons = obj.optBoolean("useOemIcons", false),
            drivingModeBlockPopups = obj.optBoolean("drivingModeBlockPopups", false),
            fullscreenMode = obj.optBoolean("fullscreenMode", true),
            homeAddress = obj.optString("homeAddress", ""),
            homeLat = if (obj.has("homeLat") && !obj.isNull("homeLat")) obj.optDouble("homeLat") else null,
            homeLng = if (obj.has("homeLng") && !obj.isNull("homeLng")) obj.optDouble("homeLng") else null,
            workAddress = obj.optString("workAddress", ""),
            workLat = if (obj.has("workLat") && !obj.isNull("workLat")) obj.optDouble("workLat") else null,
            workLng = if (obj.has("workLng") && !obj.isNull("workLng")) obj.optDouble("workLng") else null,
            defaultNavPackage = obj.optString("defaultNavPackage", LauncherSettings.MAPS_PACKAGE)
                .ifBlank { LauncherSettings.MAPS_PACKAGE },
            defaultMusicSource = obj.optString("defaultMusicSource", LauncherSettings.NATIVE_MUSIC_TOKEN)
                .ifBlank { LauncherSettings.NATIVE_MUSIC_TOKEN },
            customFallbackCoverPath = null,
            favoriteApps = FavoritesSlotManager.ensureInvariant(favMap),
            hiddenApps = hidden,
            drawerCustomOrder = drawerOrder,
            drawerIconSize = DrawerIconSize.fromId(obj.optString("drawerIconSize")),
            bmwAccentPreset = BmwAccentPreset.fromId(obj.optString("bmwAccentPreset")),
            bmwClockCardMode = BmwClockCardMode.fromId(obj.optString("bmwClockCardMode")),
            bmwVehicleSlot1 = BmwVehicleMetric.fromId(obj.optString("bmwVehicleSlot1", BmwVehicleMetric.RANGE.id)),
            bmwVehicleSlot2 = BmwVehicleMetric.fromId(obj.optString("bmwVehicleSlot2", BmwVehicleMetric.COOLANT.id)),
            bmwVehicleSlot3 = BmwVehicleMetric.fromId(obj.optString("bmwVehicleSlot3", BmwVehicleMetric.STATUS.id)),
            pioneerMenuSlots = pioneerSlots,
            welcomeAnimationStyle = WelcomeAnimationStyle.fromId(obj.optString("welcomeAnimationStyle")),
            defaultMediaCoverStyle = DefaultMediaCoverStyle.fromId(obj.optString("defaultMediaCoverStyle")),
            vwPlayFontScale = FontScalePreset.fromId(obj.optString("vwPlayFontScale")),
            playerFontScale = FontScalePreset.fromId(obj.optString("playerFontScale")),
            telemetryConsentEnabled = obj.optBoolean("telemetryConsentEnabled", false),
            onboardingCompleted = true
        )
    }

    private fun encodeVehicle(v: UnifiedVehicleProfile): JSONObject = JSONObject().apply {
        put("name", v.name)
        put("hideDefaultVehicleImage", v.hideDefaultVehicleImage)
        put("welcomeEnabled", v.welcomeEnabled)
        put("vehicleReturnDelaySeconds", v.vehicleReturnDelaySeconds)
        put("displacementLiters", v.displacementLiters)
        put("tankCapacityLiters", v.tankCapacityLiters)
        put("fuelType", v.fuelType.name)
        put("fuelCalibrationPercent", v.fuelCalibrationPercent)
        put("volumetricEfficiency", v.volumetricEfficiency)
        put("coolantWarningC", v.coolantWarningC)
        put("coolantCriticalC", v.coolantCriticalC)
        put("coldEngineRpmLimit", v.coldEngineRpmLimit)
        put("redlineRpm", v.redlineRpm)
    }

    private fun decodeVehicle(obj: JSONObject): UnifiedVehicleProfile = UnifiedVehicleProfile(
        name = obj.optString("name", UnifiedVehicleProfile.DEFAULT_NAME),
        vehicleImagePath = null,
        brandLogoPath = null,
        hideDefaultVehicleImage = obj.optBoolean("hideDefaultVehicleImage", false),
        welcomeEnabled = obj.optBoolean("welcomeEnabled", true),
        vehicleReturnDelaySeconds = obj.optInt(
            "vehicleReturnDelaySeconds",
            UnifiedVehicleProfile.DEFAULT_VEHICLE_RETURN_DELAY_SECONDS
        ),
        displacementLiters = obj.optDouble("displacementLiters", 1.6),
        tankCapacityLiters = obj.optDouble(
            "tankCapacityLiters",
            UnifiedVehicleProfile.DEFAULT_TANK_CAPACITY_LITERS
        ),
        fuelType = FuelType.fromName(obj.optString("fuelType", FuelType.GASOLINE_E27.name)),
        fuelCalibrationPercent = obj.optInt("fuelCalibrationPercent", 100),
        volumetricEfficiency = obj.optDouble("volumetricEfficiency", 0.82),
        coolantWarningC = obj.optInt("coolantWarningC", 105),
        coolantCriticalC = obj.optInt("coolantCriticalC", 112),
        coldEngineRpmLimit = obj.optInt("coldEngineRpmLimit", 3500),
        redlineRpm = obj.optInt("redlineRpm", 6500)
    ).sanitized()

    private fun encodeObd(o: ObdSettings): JSONObject = JSONObject().apply {
        put("showObdOnHome", o.showObdOnHome)
        put("layoutPreset", o.layoutPreset.name)
        put("clusterSlots", JSONArray(o.clusterSlots.map { it.name }))
        put("techGridSlots", JSONArray(o.techGridSlots.map { it.name }))
        put("minimalSlots", JSONArray(o.minimalSlots.map { it.name }))
        put("lastDeviceAddress", o.lastDeviceAddress)
        put("lastDeviceName", o.lastDeviceName)
        put("autoReconnectOnStart", o.autoReconnectOnStart)
        put("cloneCompatMode", o.cloneCompatMode)
        put("backgroundMonitoringEnabled", o.backgroundMonitoringEnabled)
        put("criticalAlertAudioEnabled", o.criticalAlertAudioEnabled)
        put("disabledAlertTypes", JSONArray(o.disabledAlertTypes.map { it.name }))
        put("simulatorEnabled", o.simulatorEnabled)
        put("simulatorScenario", o.simulatorScenario.name)
        put("speedSourcePreference", o.speedSourcePreference.id)
        put("rangeCalculationMode", o.rangeCalculationMode.id)
        put("clusterFontScale", o.clusterFontScale.id)
    }

    private fun decodeObd(obj: JSONObject): ObdSettings {
        val layout = obj.optString("layoutPreset").let { raw ->
            runCatching { DashboardLayoutPreset.valueOf(raw) }.getOrNull()
        } ?: DashboardLayoutPreset.CLUSTER
        val scenario = obj.optString("simulatorScenario").let { raw ->
            runCatching { SimulatorScenario.valueOf(raw) }.getOrNull()
        } ?: SimulatorScenario.NORMAL_DRIVE
        val disabledAlerts = decodeStringArray(obj.optJSONArray("disabledAlertTypes"))
            .mapNotNull { token -> AlertType.entries.firstOrNull { it.name == token } }
            .toSet()

        return ObdSettings(
            showObdOnHome = obj.optBoolean("showObdOnHome", true),
            layoutPreset = layout,
            clusterSlots = decodePidSlots(obj.optJSONArray("clusterSlots"), ObdSettings.DEFAULT_CLUSTER_SLOTS),
            techGridSlots = decodePidSlots(obj.optJSONArray("techGridSlots"), ObdSettings.DEFAULT_TECH_GRID_SLOTS),
            minimalSlots = decodePidSlots(obj.optJSONArray("minimalSlots"), ObdSettings.DEFAULT_MINIMAL_SLOTS),
            lastDeviceAddress = obj.optString("lastDeviceAddress", ""),
            lastDeviceName = obj.optString("lastDeviceName", ""),
            autoReconnectOnStart = obj.optBoolean("autoReconnectOnStart", true),
            cloneCompatMode = obj.optBoolean("cloneCompatMode", false),
            backgroundMonitoringEnabled = obj.optBoolean("backgroundMonitoringEnabled", true),
            criticalAlertAudioEnabled = obj.optBoolean("criticalAlertAudioEnabled", true),
            disabledAlertTypes = disabledAlerts,
            simulatorEnabled = obj.optBoolean("simulatorEnabled", false),
            simulatorScenario = scenario,
            speedSourcePreference = SpeedSourcePreference.fromId(obj.optString("speedSourcePreference")),
            rangeCalculationMode = RangeCalculationMode.fromId(obj.optString("rangeCalculationMode")),
            clusterFontScale = ClusterFontScale.fromId(obj.optString("clusterFontScale"))
        )
    }

    private fun encodeGps(g: GpsSettings): JSONObject = JSONObject().apply {
        put("nativeGpsEnabled", g.nativeGpsEnabled)
        put("homeCardCleanMode", g.homeCardCleanMode)
        put("radarAlertsEnabled", g.radarAlertsEnabled)
        put("performanceProfile", g.performanceProfile.id)
        put("radarAlertDistanceMeters", g.radarAlertDistanceMeters)
        put("radarSoundMode", g.radarSoundMode.id)
        put("offlineCacheMaxMb", g.offlineCacheMaxMb)
        put("radarImportMode", g.radarImportMode.id)
        put("osmFallbackMirrorUrl", g.osmFallbackMirrorUrl)
    }

    private fun decodeGps(obj: JSONObject): GpsSettings {
        val rawDist = obj.optInt("radarAlertDistanceMeters", 500)
        val rawCache = obj.optInt("offlineCacheMaxMb", 150)
        return GpsSettings(
            nativeGpsEnabled = obj.optBoolean("nativeGpsEnabled", false),
            homeCardCleanMode = obj.optBoolean("homeCardCleanMode", false),
            radarAlertsEnabled = obj.optBoolean("radarAlertsEnabled", true),
            performanceProfile = GpsPerformanceProfile.fromId(obj.optString("performanceProfile")),
            radarAlertDistanceMeters = if (rawDist in GpsSettings.ALLOWED_ALERT_DISTANCES) rawDist else 500,
            radarSoundMode = RadarSoundMode.fromId(obj.optString("radarSoundMode")),
            offlineCacheMaxMb = if (rawCache in GpsSettings.ALLOWED_CACHE_LIMITS_MB) rawCache else 150,
            radarImportMode = RadarImportMode.fromId(obj.optString("radarImportMode")),
            osmFallbackMirrorUrl = obj.optString("osmFallbackMirrorUrl", "")
        )
    }

    private fun decodePidSlots(array: JSONArray?, defaults: List<ObdPidId>): List<ObdPidId> {
        if (array == null) return defaults
        val parsed = decodeStringArray(array).mapNotNull { ObdPidCatalog.byNameOrNull(it) }
        return if (parsed.size == defaults.size) parsed else defaults
    }

    private fun decodeStringArray(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val value = array.optString(i, "")
                if (value.isNotBlank()) add(value)
            }
        }
    }

    private fun writeUtf8Entry(zip: ZipOutputStream, name: String, content: String) {
        writeBinaryEntry(zip, name, content.toByteArray(Charsets.UTF_8))
    }

    private fun writeBinaryEntry(zip: ZipOutputStream, name: String, data: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(data)
        zip.closeEntry()
    }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error("Arquivo de backup excede o limite permitido.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private val ALLOWED_ENTRIES = setOf(
        ENTRY_MANIFEST,
        ENTRY_LAUNCHER,
        ENTRY_VEHICLE,
        ENTRY_OBD,
        ENTRY_GPS,
        ENTRY_VEHICLE_IMAGE,
        ENTRY_BRAND_LOGO,
        ENTRY_FALLBACK_COVER
    )
}
