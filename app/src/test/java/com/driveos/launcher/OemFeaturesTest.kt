package com.driveos.launcher

import com.driveos.core.telemetry.UnifiedVehicleProfile
import com.driveos.core.ui.theme.FontPreset
import com.driveos.core.ui.theme.ReadingScale
import com.driveos.core.ui.theme.ThemeColorMode
import com.driveos.launcher.data.model.ClockAlignment
import com.driveos.launcher.data.model.ClockFormat
import com.driveos.launcher.data.model.ClockSize
import com.driveos.launcher.data.model.DrawerIconSize
import com.driveos.launcher.data.model.HomeDisplayMode
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.data.model.PrimaryCardSlot
import com.driveos.launcher.data.model.SecondaryBottomSlot
import com.driveos.launcher.data.model.SecondaryTopSlot
import com.driveos.launcher.ui.components.OemIconType
import com.driveos.launcher.ui.components.resolveOemIconType
import com.driveos.launcher.ui.welcome.greetingForHour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OemFeaturesTest {

    @Test
    fun coreThemeEnumsAndSlotEnums_resolveProperly() {
        assertEquals(ReadingScale.HUGE, ReadingScale.fromId("huge"))
        assertEquals(1.30f, ReadingScale.HUGE.factor, 0.001f)
        assertEquals(FontPreset.TECH, FontPreset.fromId("tech"))
        assertEquals(ThemeColorMode.AUTO, ThemeColorMode.fromId("auto"))
        assertEquals(PrimaryCardSlot.PLAYER, PrimaryCardSlot.fromId("player"))
        assertEquals(PrimaryCardSlot.CLOCK, PrimaryCardSlot.fromId("clock"))
        assertEquals(PrimaryCardSlot.GPS_VEHICLE, PrimaryCardSlot.fromId("unknown"))
        assertEquals(HomeDisplayMode.SPEED_ONLY, HomeDisplayMode.fromId("speed_only"))
        assertEquals(SecondaryTopSlot.SPEEDOMETER, SecondaryTopSlot.fromId("speedometer"))
        assertEquals(SecondaryBottomSlot.MINI_MEDIA, SecondaryBottomSlot.fromId("mini_media"))
        assertEquals(ClockFormat.H12, ClockFormat.fromId("12h"))
        assertEquals(ClockAlignment.CENTER, ClockAlignment.fromId("center"))
        assertEquals(ClockSize.EXTRA_LARGE, ClockSize.fromId("extra_large"))
        assertEquals(DrawerIconSize.LARGE, DrawerIconSize.fromId("large"))
    }

    @Test
    fun launcherSettings_defaultsToNativeMusicAndValidDestinations() {
        val defaults = LauncherSettings()
        assertEquals("internal://driveos/music", LauncherSettings.NATIVE_MUSIC_TOKEN)
        assertEquals(LauncherSettings.NATIVE_MUSIC_TOKEN, defaults.defaultMusicSource)
        assertEquals(mapOf(0 to LauncherSettings.NATIVE_MUSIC_TOKEN), defaults.favoriteApps)
        assertEquals(7, LauncherSettings.MAX_FAVORITE_SLOTS)
        assertFalse(defaults.hasHomeDestination)
        assertFalse(defaults.hasWorkDestination)

        val withDestinations = defaults.copy(
            homeAddress = "Av. Paulista, 1000",
            workLat = -23.56,
            workLng = -46.65
        )
        assertTrue(withDestinations.hasHomeDestination)
        assertTrue(withDestinations.hasWorkDestination)
    }

    @Test
    fun vehicleProfileAndMediaState_holdSingleSourceOfTruthDefaults() {
        val sanitized = UnifiedVehicleProfile(name = "   ", coolantWarningC = 115, coolantCriticalC = 110).sanitized()
        assertEquals(UnifiedVehicleProfile.DEFAULT_NAME, sanitized.name)
        assertEquals(119, sanitized.coolantCriticalC)

        val media = MediaState()
        assertFalse(media.isActive)
        assertFalse(media.isPlaying)
        assertFalse(media.isFromNotificationFallback)
        assertNull(media.cachedArtworkPath)
        assertNull(media.albumArtUri)
    }

    @Test
    fun resolveOemIconType_andGreetingForHour_mapExpectedValues() {
        assertEquals(
            OemIconType.NATIVE_MUSIC,
            resolveOemIconType(LauncherSettings.NATIVE_MUSIC_TOKEN, "Música")
        )
        assertEquals(
            OemIconType.MAPS,
            resolveOemIconType("com.google.android.apps.maps", "Maps")
        )
        assertEquals(
            OemIconType.WAZE,
            resolveOemIconType("com.waze", "Waze")
        )
        assertEquals(
            OemIconType.SPOTIFY,
            resolveOemIconType("com.spotify.music", "Spotify")
        )
        assertNull(resolveOemIconType("com.unknown.app", "Custom"))

        assertEquals("Bom dia", greetingForHour(5))
        assertEquals("Bom dia", greetingForHour(11))
        assertEquals("Boa tarde", greetingForHour(12))
        assertEquals("Boa tarde", greetingForHour(17))
        assertEquals("Boa noite", greetingForHour(18))
        assertEquals("Boa noite", greetingForHour(3))
    }
}
