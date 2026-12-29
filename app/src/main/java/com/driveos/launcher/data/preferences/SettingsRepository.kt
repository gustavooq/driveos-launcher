package com.driveos.launcher.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.driveos.core.ui.theme.DriveOsPalettes
import com.driveos.core.ui.theme.FontPreset
import com.driveos.core.ui.theme.ReadingScale
import com.driveos.core.ui.theme.ThemeColorMode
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "driveos_launcher_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val USE_ALBUM_ACCENT = booleanPreferencesKey("use_album_accent_color")
        val FIXED_ACCENT_HEX = longPreferencesKey("fixed_accent_color_hex")
        val FONT_PRESET = stringPreferencesKey("font_preset")
        val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
        val READING_SCALE = stringPreferencesKey("reading_scale")
        val THEME_ID = stringPreferencesKey("theme_id")
        val THEME_COLOR_MODE = stringPreferencesKey("theme_color_mode")
        val HOME_DISPLAY_MODE = stringPreferencesKey("home_display_mode")
        val SWAP_HOME_SIDES = booleanPreferencesKey("swap_home_sides")
        val USE_AUDIO_CONTROLS_ON_HOME = booleanPreferencesKey("use_audio_controls_on_home")
        val PRIMARY_CARD_SLOT = stringPreferencesKey("primary_card_slot")
        val SECONDARY_TOP_SLOT = stringPreferencesKey("secondary_top_slot")
        val SECONDARY_BOTTOM_SLOT = stringPreferencesKey("secondary_bottom_slot")
        val CLOCK_FORMAT = stringPreferencesKey("clock_format")
        val CLOCK_ALIGNMENT = stringPreferencesKey("clock_alignment")
        val CLOCK_SIZE = stringPreferencesKey("clock_size")
        val USE_OEM_ICONS = booleanPreferencesKey("use_oem_icons")
        val DRIVING_MODE_BLOCK_POPUPS = booleanPreferencesKey("driving_mode_block_popups")
        val FULLSCREEN_MODE = booleanPreferencesKey("fullscreen_mode")
        val HOME_ADDRESS = stringPreferencesKey("home_address")
        val HOME_LAT = doublePreferencesKey("home_lat")
        val HOME_LNG = doublePreferencesKey("home_lng")
        val WORK_ADDRESS = stringPreferencesKey("work_address")
        val WORK_LAT = doublePreferencesKey("work_lat")
        val WORK_LNG = doublePreferencesKey("work_lng")
        val DEFAULT_NAV_PACKAGE = stringPreferencesKey("default_nav_package")
        val DEFAULT_MUSIC_SOURCE = stringPreferencesKey("default_music_source")
        val CUSTOM_FALLBACK_COVER_PATH = stringPreferencesKey("custom_fallback_cover_path")
        val LAST_MEDIA_PACKAGE = stringPreferencesKey("last_media_package")
        val FAVORITE_APPS = stringPreferencesKey("favorite_apps_map")
        val HIDDEN_APPS = stringPreferencesKey("hidden_apps")
        val DRAWER_CUSTOM_ORDER = stringPreferencesKey("drawer_custom_order")
        val DRAWER_ICON_SIZE = stringPreferencesKey("drawer_icon_size")
        val BMW_ACCENT_PRESET = stringPreferencesKey("bmw_accent_preset")
        val BMW_CLOCK_CARD_MODE = stringPreferencesKey("bmw_clock_card_mode")
        val BMW_VEHICLE_SLOT_1 = stringPreferencesKey("bmw_vehicle_slot_1")
        val BMW_VEHICLE_SLOT_2 = stringPreferencesKey("bmw_vehicle_slot_2")
        val BMW_VEHICLE_SLOT_3 = stringPreferencesKey("bmw_vehicle_slot_3")
        val PIONEER_MENU_SLOTS = stringPreferencesKey("pioneer_menu_slots")
        val WELCOME_ANIMATION_STYLE = stringPreferencesKey("welcome_animation_style")
        val DEFAULT_MEDIA_COVER_STYLE = stringPreferencesKey("default_media_cover_style")
        val VW_PLAY_FONT_SCALE = stringPreferencesKey("vw_play_font_scale")
        val PLAYER_FONT_SCALE = stringPreferencesKey("player_font_scale")
        val TELEMETRY_CONSENT_ENABLED = booleanPreferencesKey("telemetry_consent_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        LauncherSettings(
            useAlbumAccentColor = prefs[Keys.USE_ALBUM_ACCENT] ?: true,
            fixedAccentColorHex = prefs[Keys.FIXED_ACCENT_HEX] ?: DriveOsPalettes.DEFAULT_ACCENT,
            fontPreset = FontPreset.fromId(prefs[Keys.FONT_PRESET]),
            customFontPath = prefs[Keys.CUSTOM_FONT_PATH],
            readingScale = ReadingScale.fromId(prefs[Keys.READING_SCALE]),
            themeId = prefs[Keys.THEME_ID] ?: "oem_clean",
            themeColorMode = ThemeColorMode.fromId(prefs[Keys.THEME_COLOR_MODE]),
            homeDisplayMode = HomeDisplayMode.fromId(prefs[Keys.HOME_DISPLAY_MODE]),
            swapHomeSides = prefs[Keys.SWAP_HOME_SIDES] ?: false,
            useAudioControlsOnHome = prefs[Keys.USE_AUDIO_CONTROLS_ON_HOME] ?: false,
            primaryCardSlot = PrimaryCardSlot.fromId(prefs[Keys.PRIMARY_CARD_SLOT]),
            secondaryTopSlot = SecondaryTopSlot.fromId(prefs[Keys.SECONDARY_TOP_SLOT]),
            secondaryBottomSlot = SecondaryBottomSlot.fromId(prefs[Keys.SECONDARY_BOTTOM_SLOT]),
            clockFormat = ClockFormat.fromId(prefs[Keys.CLOCK_FORMAT]),
            clockAlignment = ClockAlignment.fromId(prefs[Keys.CLOCK_ALIGNMENT]),
            clockSize = ClockSize.fromId(prefs[Keys.CLOCK_SIZE]),
            useOemIcons = prefs[Keys.USE_OEM_ICONS] ?: false,
            drivingModeBlockPopups = prefs[Keys.DRIVING_MODE_BLOCK_POPUPS] ?: false,
            fullscreenMode = prefs[Keys.FULLSCREEN_MODE] ?: true,
            homeAddress = prefs[Keys.HOME_ADDRESS] ?: "",
            homeLat = prefs[Keys.HOME_LAT],
            homeLng = prefs[Keys.HOME_LNG],
            workAddress = prefs[Keys.WORK_ADDRESS] ?: "",
            workLat = prefs[Keys.WORK_LAT],
            workLng = prefs[Keys.WORK_LNG],
            defaultNavPackage = prefs[Keys.DEFAULT_NAV_PACKAGE] ?: LauncherSettings.MAPS_PACKAGE,
            defaultMusicSource = prefs[Keys.DEFAULT_MUSIC_SOURCE]
                ?.takeIf { it.isNotBlank() }
                ?: LauncherSettings.NATIVE_MUSIC_TOKEN,
            customFallbackCoverPath = prefs[Keys.CUSTOM_FALLBACK_COVER_PATH],
            lastMediaPackage = prefs[Keys.LAST_MEDIA_PACKAGE],
            favoriteApps = decodeFavoriteMap(prefs[Keys.FAVORITE_APPS]).let { rawFavs ->
                FavoritesSlotManager.ensureInvariant(
                    raw = rawFavs,
                    includeNativeGps = rawFavs.values.any { it.trim() == LauncherSettings.NATIVE_GPS_TOKEN }
                )
            },
            hiddenApps = decodeList(prefs[Keys.HIDDEN_APPS]).toSet(),
            drawerCustomOrder = decodeList(prefs[Keys.DRAWER_CUSTOM_ORDER]),
            drawerIconSize = DrawerIconSize.fromId(prefs[Keys.DRAWER_ICON_SIZE]),
            bmwAccentPreset = BmwAccentPreset.fromId(prefs[Keys.BMW_ACCENT_PRESET]),
            bmwClockCardMode = BmwClockCardMode.fromId(prefs[Keys.BMW_CLOCK_CARD_MODE]),
            bmwVehicleSlot1 = BmwVehicleMetric.fromId(prefs[Keys.BMW_VEHICLE_SLOT_1] ?: BmwVehicleMetric.RANGE.id),
            bmwVehicleSlot2 = BmwVehicleMetric.fromId(prefs[Keys.BMW_VEHICLE_SLOT_2] ?: BmwVehicleMetric.COOLANT.id),
            bmwVehicleSlot3 = BmwVehicleMetric.fromId(prefs[Keys.BMW_VEHICLE_SLOT_3] ?: BmwVehicleMetric.STATUS.id),
            pioneerMenuSlots = decodeList(prefs[Keys.PIONEER_MENU_SLOTS])
                .take(LauncherSettings.MAX_PIONEER_MENU_SLOTS)
                .ifEmpty { LauncherSettings.DEFAULT_PIONEER_MENU_SLOTS },
            welcomeAnimationStyle = WelcomeAnimationStyle.fromId(prefs[Keys.WELCOME_ANIMATION_STYLE]),
            defaultMediaCoverStyle = DefaultMediaCoverStyle.fromId(prefs[Keys.DEFAULT_MEDIA_COVER_STYLE]),
            vwPlayFontScale = FontScalePreset.fromId(prefs[Keys.VW_PLAY_FONT_SCALE]),
            playerFontScale = FontScalePreset.fromId(prefs[Keys.PLAYER_FONT_SCALE]),
            telemetryConsentEnabled = prefs[Keys.TELEMETRY_CONSENT_ENABLED] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: true
        )
    }

    suspend fun setUseAlbumAccentColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_ALBUM_ACCENT] = enabled }
    }

    suspend fun setFixedAccentColorHex(colorHex: Long) {
        context.dataStore.edit { it[Keys.FIXED_ACCENT_HEX] = colorHex }
    }

    suspend fun setFontPreset(preset: FontPreset) {
        context.dataStore.edit { it[Keys.FONT_PRESET] = preset.id }
    }

    suspend fun setCustomFontPath(path: String?) {
        context.dataStore.edit {
            if (path == null) {
                it.remove(Keys.CUSTOM_FONT_PATH)
            } else {
                it[Keys.CUSTOM_FONT_PATH] = path
                it[Keys.FONT_PRESET] = FontPreset.CUSTOM.id
            }
        }
    }

    suspend fun setReadingScale(scale: ReadingScale) {
        context.dataStore.edit { it[Keys.READING_SCALE] = scale.id }
    }

    suspend fun setThemeId(themeId: String) {
        context.dataStore.edit { it[Keys.THEME_ID] = themeId }
    }

    suspend fun setBmwAccentPreset(preset: BmwAccentPreset) {
        context.dataStore.edit { it[Keys.BMW_ACCENT_PRESET] = preset.id }
    }

    suspend fun setBmwClockCardMode(mode: BmwClockCardMode) {
        context.dataStore.edit { it[Keys.BMW_CLOCK_CARD_MODE] = mode.id }
    }

    suspend fun setBmwVehicleSlot(slotIndex: Int, metric: BmwVehicleMetric) {
        context.dataStore.edit { prefs ->
            when (slotIndex) {
                0 -> prefs[Keys.BMW_VEHICLE_SLOT_1] = metric.id
                1 -> prefs[Keys.BMW_VEHICLE_SLOT_2] = metric.id
                2 -> prefs[Keys.BMW_VEHICLE_SLOT_3] = metric.id
            }
        }
    }

    suspend fun setPioneerMenuSlots(slots: List<String>) {
        val cleaned = slots
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(LauncherSettings.MAX_PIONEER_MENU_SLOTS)
        context.dataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.PIONEER_MENU_SLOTS)
            } else {
                prefs[Keys.PIONEER_MENU_SLOTS] = cleaned.joinToString("|")
            }
        }
    }

    suspend fun setThemeColorMode(mode: ThemeColorMode) {
        context.dataStore.edit { it[Keys.THEME_COLOR_MODE] = mode.id }
    }

    suspend fun setHomeDisplayMode(mode: HomeDisplayMode) {
        context.dataStore.edit { it[Keys.HOME_DISPLAY_MODE] = mode.id }
    }

    suspend fun setSwapHomeSides(swap: Boolean) {
        context.dataStore.edit { it[Keys.SWAP_HOME_SIDES] = swap }
    }

    suspend fun setPrimaryCardSlot(slot: PrimaryCardSlot) {
        context.dataStore.edit { it[Keys.PRIMARY_CARD_SLOT] = slot.id }
    }

    suspend fun setUseOemIcons(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_OEM_ICONS] = enabled }
    }

    suspend fun setDrivingModeBlockPopups(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DRIVING_MODE_BLOCK_POPUPS] = enabled }
    }

    suspend fun setSecondaryTopSlot(slot: SecondaryTopSlot) {
        context.dataStore.edit { it[Keys.SECONDARY_TOP_SLOT] = slot.id }
    }

    suspend fun setSecondaryBottomSlot(slot: SecondaryBottomSlot) {
        context.dataStore.edit { it[Keys.SECONDARY_BOTTOM_SLOT] = slot.id }
    }

    suspend fun setClockFormat(format: ClockFormat) {
        context.dataStore.edit { it[Keys.CLOCK_FORMAT] = format.id }
    }

    suspend fun setClockAlignment(alignment: ClockAlignment) {
        context.dataStore.edit { it[Keys.CLOCK_ALIGNMENT] = alignment.id }
    }

    suspend fun setClockSize(size: ClockSize) {
        context.dataStore.edit { it[Keys.CLOCK_SIZE] = size.id }
    }

    suspend fun setFullscreenMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FULLSCREEN_MODE] = enabled }
    }

    suspend fun setDefaultNavPackage(packageName: String) {
        context.dataStore.edit { it[Keys.DEFAULT_NAV_PACKAGE] = packageName }
    }

    suspend fun setHomeDestination(address: String, lat: Double?, lng: Double?) {
        context.dataStore.edit {
            it[Keys.HOME_ADDRESS] = address.trim()
            if (lat != null && lng != null) {
                it[Keys.HOME_LAT] = lat
                it[Keys.HOME_LNG] = lng
            } else {
                it.remove(Keys.HOME_LAT)
                it.remove(Keys.HOME_LNG)
            }
        }
    }

    suspend fun setWorkDestination(address: String, lat: Double?, lng: Double?) {
        context.dataStore.edit {
            it[Keys.WORK_ADDRESS] = address.trim()
            if (lat != null && lng != null) {
                it[Keys.WORK_LAT] = lat
                it[Keys.WORK_LNG] = lng
            } else {
                it.remove(Keys.WORK_LAT)
                it.remove(Keys.WORK_LNG)
            }
        }
    }

    suspend fun setDefaultMusicSource(source: String?) {
        context.dataStore.edit {
            if (source.isNullOrBlank()) {
                it[Keys.DEFAULT_MUSIC_SOURCE] = LauncherSettings.NATIVE_MUSIC_TOKEN
            } else {
                it[Keys.DEFAULT_MUSIC_SOURCE] = source
            }
        }
    }

    suspend fun setCustomFallbackCoverPath(path: String?) {
        context.dataStore.edit {
            if (path == null) it.remove(Keys.CUSTOM_FALLBACK_COVER_PATH)
            else it[Keys.CUSTOM_FALLBACK_COVER_PATH] = path
        }
    }

    suspend fun setUseAudioControlsOnHome(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_AUDIO_CONTROLS_ON_HOME] = enabled }
    }

    suspend fun setLastMediaPackage(packageName: String?) {
        context.dataStore.edit {
            if (packageName.isNullOrBlank()) it.remove(Keys.LAST_MEDIA_PACKAGE)
            else it[Keys.LAST_MEDIA_PACKAGE] = packageName
        }
    }

    suspend fun setFavoriteSlot(slot: Int, componentName: String?, includeNativeGps: Boolean = false) {
        context.dataStore.edit { prefs ->
            val updated = FavoritesSlotManager.setAppAtSlot(
                current = decodeFavoriteMap(prefs[Keys.FAVORITE_APPS]),
                slot = slot,
                componentName = componentName,
                includeNativeGps = includeNativeGps
            )
            prefs[Keys.FAVORITE_APPS] = encodeFavoriteMap(updated)
        }
    }

    suspend fun moveFavoriteSlot(fromSlot: Int, toSlot: Int, includeNativeGps: Boolean = false) {
        context.dataStore.edit { prefs ->
            val updated = FavoritesSlotManager.moveSlot(
                current = decodeFavoriteMap(prefs[Keys.FAVORITE_APPS]),
                fromSlot = fromSlot,
                toSlot = toSlot,
                includeNativeGps = includeNativeGps
            )
            prefs[Keys.FAVORITE_APPS] = encodeFavoriteMap(updated)
        }
    }

    suspend fun syncNativeGpsFavoriteSlot(includeNativeGps: Boolean) {
        context.dataStore.edit { prefs ->
            val current = decodeFavoriteMap(prefs[Keys.FAVORITE_APPS])
            val updated = FavoritesSlotManager.ensureInvariant(current, includeNativeGps = includeNativeGps)
            if (updated != current) {
                prefs[Keys.FAVORITE_APPS] = encodeFavoriteMap(updated)
            }
        }
    }

    suspend fun setHiddenApps(hidden: Set<String>) {
        context.dataStore.edit {
            if (hidden.isEmpty()) it.remove(Keys.HIDDEN_APPS)
            else it[Keys.HIDDEN_APPS] = hidden.joinToString("|")
        }
    }

    suspend fun setDrawerCustomOrder(order: List<String>) {
        context.dataStore.edit {
            if (order.isEmpty()) it.remove(Keys.DRAWER_CUSTOM_ORDER)
            else it[Keys.DRAWER_CUSTOM_ORDER] = order.joinToString("|")
        }
    }

    suspend fun setDrawerIconSize(size: DrawerIconSize) {
        context.dataStore.edit { it[Keys.DRAWER_ICON_SIZE] = size.id }
    }

    suspend fun getSettings(): LauncherSettings = settingsFlow.first()

    suspend fun restoreSettings(restored: LauncherSettings, includeNativeGps: Boolean = false) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_ALBUM_ACCENT] = restored.useAlbumAccentColor
            prefs[Keys.FIXED_ACCENT_HEX] = restored.fixedAccentColorHex
            prefs[Keys.FONT_PRESET] = restored.fontPreset.id
            if (restored.customFontPath.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_FONT_PATH)
            } else {
                prefs[Keys.CUSTOM_FONT_PATH] = restored.customFontPath
            }
            prefs[Keys.READING_SCALE] = restored.readingScale.id
            prefs[Keys.THEME_ID] = restored.themeId.ifBlank { "oem_clean" }
            prefs[Keys.THEME_COLOR_MODE] = restored.themeColorMode.id
            prefs[Keys.HOME_DISPLAY_MODE] = restored.homeDisplayMode.id
            prefs[Keys.SWAP_HOME_SIDES] = restored.swapHomeSides
            prefs[Keys.USE_AUDIO_CONTROLS_ON_HOME] = restored.useAudioControlsOnHome
            prefs[Keys.PRIMARY_CARD_SLOT] = restored.primaryCardSlot.id
            prefs[Keys.SECONDARY_TOP_SLOT] = restored.secondaryTopSlot.id
            prefs[Keys.SECONDARY_BOTTOM_SLOT] = restored.secondaryBottomSlot.id
            prefs[Keys.CLOCK_FORMAT] = restored.clockFormat.id
            prefs[Keys.CLOCK_ALIGNMENT] = restored.clockAlignment.id
            prefs[Keys.CLOCK_SIZE] = restored.clockSize.id
            prefs[Keys.USE_OEM_ICONS] = restored.useOemIcons
            prefs[Keys.DRIVING_MODE_BLOCK_POPUPS] = restored.drivingModeBlockPopups
            prefs[Keys.FULLSCREEN_MODE] = restored.fullscreenMode
            prefs[Keys.HOME_ADDRESS] = restored.homeAddress.trim()
            if (restored.homeLat != null && restored.homeLng != null) {
                prefs[Keys.HOME_LAT] = restored.homeLat
                prefs[Keys.HOME_LNG] = restored.homeLng
            } else {
                prefs.remove(Keys.HOME_LAT)
                prefs.remove(Keys.HOME_LNG)
            }
            prefs[Keys.WORK_ADDRESS] = restored.workAddress.trim()
            if (restored.workLat != null && restored.workLng != null) {
                prefs[Keys.WORK_LAT] = restored.workLat
                prefs[Keys.WORK_LNG] = restored.workLng
            } else {
                prefs.remove(Keys.WORK_LAT)
                prefs.remove(Keys.WORK_LNG)
            }
            prefs[Keys.DEFAULT_NAV_PACKAGE] = restored.defaultNavPackage.ifBlank { LauncherSettings.MAPS_PACKAGE }
            prefs[Keys.DEFAULT_MUSIC_SOURCE] = restored.defaultMusicSource.ifBlank { LauncherSettings.NATIVE_MUSIC_TOKEN }
            if (restored.customFallbackCoverPath.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_FALLBACK_COVER_PATH)
            } else {
                prefs[Keys.CUSTOM_FALLBACK_COVER_PATH] = restored.customFallbackCoverPath
            }
            val safeFavorites = FavoritesSlotManager.ensureInvariant(
                restored.favoriteApps,
                includeNativeGps = includeNativeGps
            )
            prefs[Keys.FAVORITE_APPS] = encodeFavoriteMap(safeFavorites)
            if (restored.hiddenApps.isEmpty()) {
                prefs.remove(Keys.HIDDEN_APPS)
            } else {
                prefs[Keys.HIDDEN_APPS] = restored.hiddenApps.joinToString("|")
            }
            if (restored.drawerCustomOrder.isEmpty()) {
                prefs.remove(Keys.DRAWER_CUSTOM_ORDER)
            } else {
                prefs[Keys.DRAWER_CUSTOM_ORDER] = restored.drawerCustomOrder.joinToString("|")
            }
            prefs[Keys.DRAWER_ICON_SIZE] = restored.drawerIconSize.id
            prefs[Keys.BMW_ACCENT_PRESET] = restored.bmwAccentPreset.id
            prefs[Keys.BMW_CLOCK_CARD_MODE] = restored.bmwClockCardMode.id
            prefs[Keys.BMW_VEHICLE_SLOT_1] = restored.bmwVehicleSlot1.id
            prefs[Keys.BMW_VEHICLE_SLOT_2] = restored.bmwVehicleSlot2.id
            prefs[Keys.BMW_VEHICLE_SLOT_3] = restored.bmwVehicleSlot3.id
            val safePioneerSlots = restored.pioneerMenuSlots
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(LauncherSettings.MAX_PIONEER_MENU_SLOTS)
            if (safePioneerSlots.isEmpty()) {
                prefs.remove(Keys.PIONEER_MENU_SLOTS)
            } else {
                prefs[Keys.PIONEER_MENU_SLOTS] = safePioneerSlots.joinToString("|")
            }
            prefs[Keys.WELCOME_ANIMATION_STYLE] = restored.welcomeAnimationStyle.id
            prefs[Keys.DEFAULT_MEDIA_COVER_STYLE] = restored.defaultMediaCoverStyle.id
            prefs[Keys.VW_PLAY_FONT_SCALE] = restored.vwPlayFontScale.id
            prefs[Keys.PLAYER_FONT_SCALE] = restored.playerFontScale.id
            prefs[Keys.TELEMETRY_CONSENT_ENABLED] = restored.telemetryConsentEnabled
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun setWelcomeAnimationStyle(style: WelcomeAnimationStyle) {
        context.dataStore.edit { it[Keys.WELCOME_ANIMATION_STYLE] = style.id }
    }

    suspend fun setDefaultMediaCoverStyle(style: DefaultMediaCoverStyle) {
        context.dataStore.edit { it[Keys.DEFAULT_MEDIA_COVER_STYLE] = style.id }
    }

    suspend fun setVwPlayFontScale(scale: FontScalePreset) {
        context.dataStore.edit { it[Keys.VW_PLAY_FONT_SCALE] = scale.id }
    }

    suspend fun setPlayerFontScale(scale: FontScalePreset) {
        context.dataStore.edit { it[Keys.PLAYER_FONT_SCALE] = scale.id }
    }

    suspend fun setTelemetryConsentEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TELEMETRY_CONSENT_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    private fun encodeFavoriteMap(map: Map<Int, String>): String =
        map.entries
            .sortedBy { it.key }
            .joinToString(separator = "|") { (slot, component) -> "$slot=$component" }

    private fun decodeFavoriteMap(raw: String?): Map<Int, String> {
        if (raw.isNullOrBlank()) return mapOf(0 to LauncherSettings.NATIVE_MUSIC_TOKEN)
        return buildMap {
            raw.split("|").forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    val slot = pair.substring(0, idx).toIntOrNull()
                    val component = pair.substring(idx + 1)
                    if (slot != null && slot in 0..FavoritesSlotManager.VALID_SLOT_RANGE_END && component.isNotBlank()) {
                        put(slot, component)
                    }
                }
            }
        }
    }

    private fun decodeList(raw: String?): List<String> =
        raw?.split("|")?.filter { it.isNotBlank() }.orEmpty()
}
