package com.driveos.launcher.data.model

import com.driveos.core.ui.theme.DriveOsPalettes
import com.driveos.core.ui.theme.FontPreset
import com.driveos.core.ui.theme.ReadingScale
import com.driveos.core.ui.theme.ThemeColorMode

enum class PrimaryCardSlot(val id: String, val label: String) {
    GPS_VEHICLE("gps_vehicle", "GPS / Veículo"),
    PLAYER("player", "Player"),
    CLOCK("clock", "Relógio");

    companion object {
        fun fromId(id: String?): PrimaryCardSlot =
            entries.firstOrNull { it.id == id } ?: GPS_VEHICLE
    }
}

enum class HomeDisplayMode(val id: String, val label: String, val description: String) {
    DEFAULT("default", "Painel Completo", "Navegação/veículo + música + hora"),
    MUSIC_ONLY("music_only", "Somente Música", "Player em tela cheia com iluminação dinâmica"),
    GPS_ONLY("gps_only", "Somente GPS", "Navegação ou veículo ocupando toda a tela"),
    CLOCK_ONLY("clock_only", "Somente Hora", "Relógio gigante centralizado em tela cheia"),
    SPEED_ONLY("speed_only", "Somente Velocidade", "Velocímetro gigante em tela cheia");

    companion object {
        fun fromId(id: String?): HomeDisplayMode =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class SecondaryTopSlot(val id: String, val label: String) {
    MEDIA("media", "Música"),
    SPEEDOMETER("speedometer", "Velocímetro");

    companion object {
        fun fromId(id: String?): SecondaryTopSlot =
            entries.firstOrNull { it.id == id } ?: MEDIA
    }
}

enum class SecondaryBottomSlot(val id: String, val label: String) {
    CLOCK("clock", "Relógio"),
    MINI_MEDIA("mini_media", "Mini-player");

    companion object {
        fun fromId(id: String?): SecondaryBottomSlot =
            entries.firstOrNull { it.id == id } ?: CLOCK
    }
}

enum class ClockFormat(val id: String, val label: String) {
    H24("24h", "24h"),
    H12("12h", "12h");

    companion object {
        fun fromId(id: String?): ClockFormat =
            entries.firstOrNull { it.id == id } ?: H24
    }
}

enum class ClockAlignment(val id: String, val label: String) {
    LEFT("left", "Esquerda + Dia"),
    CENTER("center", "Centralizado");

    companion object {
        fun fromId(id: String?): ClockAlignment =
            entries.firstOrNull { it.id == id } ?: LEFT
    }
}

enum class ClockSize(val id: String, val label: String, val fontSp: Int) {
    NORMAL("normal", "Normal", 44),
    LARGE("large", "Grande", 56),
    EXTRA_LARGE("extra_large", "Extra Grande", 68);

    companion object {
        fun fromId(id: String?): ClockSize =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class DrawerIconSize(val id: String, val label: String, val sizeDp: Int) {
    SMALL("small", "Pequeno", 44),
    MEDIUM("medium", "Médio", 56),
    LARGE("large", "Grande", 72);

    companion object {
        fun fromId(id: String?): DrawerIconSize =
            entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

enum class BmwAccentPreset(val id: String, val label: String) {
    BLUE("blue", "Azul BMW"),
    AMBER("amber", "Âmbar"),
    M_SPORT("m_sport", "M Sport");

    companion object {
        fun fromId(id: String?): BmwAccentPreset =
            entries.firstOrNull { it.id == id } ?: BLUE
    }
}

enum class BmwClockCardMode(val id: String, val label: String) {
    WEATHER("weather", "Clima (GPS)"),
    OBD_SPEED("obd_speed", "Velocidade & OBD"),
    CLOCK_ONLY("clock_only", "Só Relógio");

    companion object {
        fun fromId(id: String?): BmwClockCardMode =
            entries.firstOrNull { it.id == id } ?: WEATHER
    }
}

enum class BmwVehicleMetric(val id: String, val label: String) {
    RANGE("range", "Autonomia"),
    COOLANT("coolant", "Temp. Água"),
    BATTERY("battery", "Bateria"),
    TANK_LITERS("tank", "Tanque (L)"),
    AVG_FUEL("avg_fuel", "Consumo"),
    STATUS("status", "Status ECU");

    companion object {
        fun fromId(id: String?): BmwVehicleMetric =
            entries.firstOrNull { it.id == id } ?: RANGE
    }
}

enum class WelcomeAnimationStyle(val id: String, val label: String) {
    DRIVEOS_SHIMMER("driveos_shimmer", "DriveOS (Reflexo)"),
    CLASSIC_LOGO("classic_logo", "Clássica (Carro/Logo)");

    companion object {
        fun fromId(id: String?): WelcomeAnimationStyle =
            entries.firstOrNull { it.id == id } ?: DRIVEOS_SHIMMER
    }
}

enum class DefaultMediaCoverStyle(val id: String, val label: String) {
    VINYL_DARK("vinyl_dark", "Vinil Dark"),
    NEON_WAVES("neon_waves", "Ondas Neon"),
    EQUALIZER_MINIMAL("equalizer_minimal", "Equalizador"),
    NIGHT_COCKPIT("night_cockpit", "Cockpit"),
    DRIVEOS_GRADIENT("driveos_gradient", "DriveOS");

    companion object {
        fun fromId(id: String?): DefaultMediaCoverStyle =
            entries.firstOrNull { it.id == id } ?: VINYL_DARK
    }
}

enum class FontScalePreset(val id: String, val label: String, val factor: Float) {
    COMPACT("compact", "Compacto", 0.86f),
    NORMAL("normal", "Normal", 1.0f),
    LARGE("large", "Grande", 1.15f);

    companion object {
        fun fromId(id: String?): FontScalePreset =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

data class LauncherSettings(
    val useAlbumAccentColor: Boolean = true,
    val fixedAccentColorHex: Long = DriveOsPalettes.DEFAULT_ACCENT,
    val fontPreset: FontPreset = FontPreset.OEM_CLEAN,
    val customFontPath: String? = null,
    val readingScale: ReadingScale = ReadingScale.NORMAL,
    val themeId: String = "oem_clean",
    val themeColorMode: ThemeColorMode = ThemeColorMode.DARK,
    val homeDisplayMode: HomeDisplayMode = HomeDisplayMode.DEFAULT,
    val swapHomeSides: Boolean = false,
    val useAudioControlsOnHome: Boolean = false,
    val primaryCardSlot: PrimaryCardSlot = PrimaryCardSlot.GPS_VEHICLE,
    val secondaryTopSlot: SecondaryTopSlot = SecondaryTopSlot.MEDIA,
    val secondaryBottomSlot: SecondaryBottomSlot = SecondaryBottomSlot.CLOCK,
    val clockFormat: ClockFormat = ClockFormat.H24,
    val clockAlignment: ClockAlignment = ClockAlignment.LEFT,
    val clockSize: ClockSize = ClockSize.NORMAL,
    val useOemIcons: Boolean = false,
    val drivingModeBlockPopups: Boolean = false,
    val fullscreenMode: Boolean = true,
    val homeAddress: String = "",
    val homeLat: Double? = null,
    val homeLng: Double? = null,
    val workAddress: String = "",
    val workLat: Double? = null,
    val workLng: Double? = null,
    val defaultNavPackage: String = MAPS_PACKAGE,
    val defaultMusicSource: String = NATIVE_MUSIC_TOKEN,
    val customFallbackCoverPath: String? = null,
    val lastMediaPackage: String? = null,
    val favoriteApps: Map<Int, String> = mapOf(0 to NATIVE_MUSIC_TOKEN),
    val hiddenApps: Set<String> = emptySet(),
    val drawerCustomOrder: List<String> = emptyList(),
    val drawerIconSize: DrawerIconSize = DrawerIconSize.MEDIUM,
    val bmwAccentPreset: BmwAccentPreset = BmwAccentPreset.BLUE,
    val bmwClockCardMode: BmwClockCardMode = BmwClockCardMode.WEATHER,
    val bmwVehicleSlot1: BmwVehicleMetric = BmwVehicleMetric.RANGE,
    val bmwVehicleSlot2: BmwVehicleMetric = BmwVehicleMetric.COOLANT,
    val bmwVehicleSlot3: BmwVehicleMetric = BmwVehicleMetric.STATUS,
    val pioneerMenuSlots: List<String> = DEFAULT_PIONEER_MENU_SLOTS,
    val welcomeAnimationStyle: WelcomeAnimationStyle = WelcomeAnimationStyle.DRIVEOS_SHIMMER,
    val defaultMediaCoverStyle: DefaultMediaCoverStyle = DefaultMediaCoverStyle.VINYL_DARK,
    val vwPlayFontScale: FontScalePreset = FontScalePreset.NORMAL,
    val playerFontScale: FontScalePreset = FontScalePreset.NORMAL,
    val telemetryConsentEnabled: Boolean = false,
    val onboardingCompleted: Boolean = true
) {
    val hasHomeDestination: Boolean
        get() = homeAddress.isNotBlank() || (homeLat != null && homeLng != null)

    val hasWorkDestination: Boolean
        get() = workAddress.isNotBlank() || (workLat != null && workLng != null)

    companion object {
        const val MAPS_PACKAGE = "com.google.android.apps.maps"
        const val WAZE_PACKAGE = "com.waze"
        const val NATIVE_MUSIC_TOKEN = "internal://driveos/music"
        const val NATIVE_GPS_TOKEN = "internal://driveos/gps"
        const val PIONEER_PHONE_TOKEN = "internal://driveos/phone"
        const val PIONEER_RADIO_TOKEN = "internal://driveos/radio"
        const val PIONEER_APPS_TOKEN = "internal://driveos/apps"
        const val PIONEER_SETTINGS_TOKEN = "internal://driveos/settings"
        const val MAX_PIONEER_MENU_SLOTS = 8
        val DEFAULT_PIONEER_MENU_SLOTS: List<String> = listOf(
            NATIVE_MUSIC_TOKEN,
            NATIVE_GPS_TOKEN,
            PIONEER_PHONE_TOKEN,
            PIONEER_RADIO_TOKEN,
            PIONEER_APPS_TOKEN,
            PIONEER_SETTINGS_TOKEN
        )
        const val MAX_FAVORITE_SLOTS = 7
    }
}
