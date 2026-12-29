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
        const val MAX_FAVORITE_SLOTS = 7
    }
}
