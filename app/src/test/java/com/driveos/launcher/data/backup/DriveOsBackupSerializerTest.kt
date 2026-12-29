package com.driveos.launcher.data.backup

import com.driveos.core.telemetry.FuelType
import com.driveos.core.telemetry.GpsPerformanceProfile
import com.driveos.core.telemetry.RadarSoundMode
import com.driveos.core.telemetry.SpeedSourcePreference
import com.driveos.core.telemetry.UnifiedVehicleProfile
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
import com.driveos.feature.obd.obd.model.SimulatorScenario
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
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class DriveOsBackupSerializerTest {

    @Test
    fun `writeZip and readZip round-trip all settings and binary images`() {
        val original = DriveOsBackupPayload(
            launcher = LauncherSettings(
                useAlbumAccentColor = false,
                fixedAccentColorHex = 0xFF00AAFFL,
                fontPreset = FontPreset.TECH,
                readingScale = ReadingScale.LARGE,
                themeId = "oem_clean",
                themeColorMode = ThemeColorMode.LIGHT,
                homeDisplayMode = HomeDisplayMode.DEFAULT,
                swapHomeSides = true,
                useAudioControlsOnHome = true,
                primaryCardSlot = PrimaryCardSlot.PLAYER,
                secondaryTopSlot = SecondaryTopSlot.SPEEDOMETER,
                secondaryBottomSlot = SecondaryBottomSlot.MINI_MEDIA,
                clockFormat = ClockFormat.H12,
                clockAlignment = ClockAlignment.CENTER,
                clockSize = ClockSize.LARGE,
                useOemIcons = true,
                drivingModeBlockPopups = true,
                fullscreenMode = false,
                homeAddress = "Av. Paulista, 1000",
                homeLat = -23.5614,
                homeLng = -46.6559,
                workAddress = "Rua Augusta, 500",
                workLat = -23.5535,
                workLng = -46.6522,
                defaultNavPackage = LauncherSettings.WAZE_PACKAGE,
                defaultMusicSource = LauncherSettings.NATIVE_MUSIC_TOKEN,
                favoriteApps = mapOf(
                    0 to LauncherSettings.NATIVE_MUSIC_TOKEN,
                    1 to "com.waze/com.waze.FreeMapAppActivity"
                ),
                hiddenApps = setOf("com.example.hidden"),
                drawerCustomOrder = listOf("com.waze/com.waze.FreeMapAppActivity"),
                drawerIconSize = DrawerIconSize.LARGE,
                bmwAccentPreset = BmwAccentPreset.M_SPORT,
                bmwClockCardMode = BmwClockCardMode.OBD_SPEED,
                bmwVehicleSlot1 = BmwVehicleMetric.TANK_LITERS,
                bmwVehicleSlot2 = BmwVehicleMetric.BATTERY,
                bmwVehicleSlot3 = BmwVehicleMetric.AVG_FUEL,
                welcomeAnimationStyle = WelcomeAnimationStyle.CLASSIC_LOGO,
                defaultMediaCoverStyle = DefaultMediaCoverStyle.NEON_WAVES,
                vwPlayFontScale = FontScalePreset.LARGE,
                playerFontScale = FontScalePreset.COMPACT,
                telemetryConsentEnabled = true,
                onboardingCompleted = true
            ),
            vehicle = UnifiedVehicleProfile(
                name = "Civic Touring",
                hideDefaultVehicleImage = true,
                welcomeEnabled = false,
                vehicleReturnDelaySeconds = 30,
                displacementLiters = 1.5,
                tankCapacityLiters = 58.0,
                fuelType = FuelType.ETHANOL_E100,
                fuelCalibrationPercent = 104,
                volumetricEfficiency = 0.86,
                coolantWarningC = 103,
                coolantCriticalC = 110,
                coldEngineRpmLimit = 3200,
                redlineRpm = 6800
            ),
            obd = ObdSettings(
                showObdOnHome = false,
                layoutPreset = DashboardLayoutPreset.TECH_GRID,
                lastDeviceAddress = "00:1D:A5:68:98:8B",
                lastDeviceName = "OBDII ELM327",
                autoReconnectOnStart = false,
                cloneCompatMode = true,
                backgroundMonitoringEnabled = false,
                criticalAlertAudioEnabled = false,
                disabledAlertTypes = setOf(AlertType.OVERVOLTAGE, AlertType.LOW_BATTERY_OFF),
                simulatorEnabled = true,
                simulatorScenario = SimulatorScenario.COLD_HIGH_RPM,
                speedSourcePreference = SpeedSourcePreference.GPS_ONLY,
                rangeCalculationMode = RangeCalculationMode.INSTANT_CONSUMPTION,
                clusterFontScale = ClusterFontScale.LARGE
            ),
            gps = GpsSettings(
                nativeGpsEnabled = true,
                homeCardCleanMode = true,
                radarAlertsEnabled = false,
                performanceProfile = GpsPerformanceProfile.BALANCED_30FPS,
                radarAlertDistanceMeters = 800,
                radarSoundMode = RadarSoundMode.ALWAYS,
                offlineCacheMaxMb = 300,
                radarImportMode = RadarImportMode.REPLACE,
                osmFallbackMirrorUrl = "https://example.com/radars.json"
            ),
            vehicleImageBytes = byteArrayOf(1, 2, 3, 4, 5),
            brandLogoBytes = byteArrayOf(9, 8, 7),
            fallbackCoverBytes = byteArrayOf(42, 43, 44, 45),
            appVersion = "1.0.0",
            exportedAtEpochMs = 1_735_000_000_000L
        )

        val out = ByteArrayOutputStream()
        DriveOsBackupSerializer.writeZip(original, out)

        val parsed = DriveOsBackupSerializer.readZip(ByteArrayInputStream(out.toByteArray())).getOrThrow()

        assertEquals(original.launcher.homeAddress, parsed.launcher.homeAddress)
        assertEquals(original.launcher.homeLat, parsed.launcher.homeLat)
        assertEquals(original.launcher.workAddress, parsed.launcher.workAddress)
        assertEquals(original.launcher.swapHomeSides, parsed.launcher.swapHomeSides)
        assertEquals(original.launcher.useAudioControlsOnHome, parsed.launcher.useAudioControlsOnHome)
        assertEquals(original.launcher.primaryCardSlot, parsed.launcher.primaryCardSlot)
        assertEquals(original.launcher.themeColorMode, parsed.launcher.themeColorMode)
        assertEquals(original.launcher.favoriteApps, parsed.launcher.favoriteApps)
        assertEquals(original.launcher.hiddenApps, parsed.launcher.hiddenApps)
        assertEquals(original.launcher.bmwAccentPreset, parsed.launcher.bmwAccentPreset)
        assertEquals(original.launcher.bmwClockCardMode, parsed.launcher.bmwClockCardMode)
        assertEquals(original.launcher.bmwVehicleSlot1, parsed.launcher.bmwVehicleSlot1)
        assertEquals(original.launcher.bmwVehicleSlot2, parsed.launcher.bmwVehicleSlot2)
        assertEquals(original.launcher.bmwVehicleSlot3, parsed.launcher.bmwVehicleSlot3)

        assertEquals(original.vehicle.name, parsed.vehicle.name)
        assertEquals(original.vehicle.vehicleReturnDelaySeconds, parsed.vehicle.vehicleReturnDelaySeconds)
        assertEquals(original.vehicle.displacementLiters, parsed.vehicle.displacementLiters, 0.001)
        assertEquals(original.vehicle.tankCapacityLiters, parsed.vehicle.tankCapacityLiters, 0.001)
        assertEquals(original.vehicle.fuelType, parsed.vehicle.fuelType)
        assertEquals(original.vehicle.coolantWarningC, parsed.vehicle.coolantWarningC)

        assertEquals(original.obd.showObdOnHome, parsed.obd.showObdOnHome)
        assertEquals(original.obd.layoutPreset, parsed.obd.layoutPreset)
        assertEquals(original.obd.lastDeviceAddress, parsed.obd.lastDeviceAddress)
        assertEquals(original.obd.disabledAlertTypes, parsed.obd.disabledAlertTypes)
        assertEquals(original.obd.speedSourcePreference, parsed.obd.speedSourcePreference)

        assertEquals(original.gps.nativeGpsEnabled, parsed.gps.nativeGpsEnabled)
        assertEquals(original.gps.homeCardCleanMode, parsed.gps.homeCardCleanMode)
        assertEquals(original.gps.radarAlertsEnabled, parsed.gps.radarAlertsEnabled)
        assertEquals(original.gps.performanceProfile, parsed.gps.performanceProfile)
        assertEquals(original.gps.radarAlertDistanceMeters, parsed.gps.radarAlertDistanceMeters)
        assertEquals(original.gps.radarSoundMode, parsed.gps.radarSoundMode)
        assertEquals(original.gps.offlineCacheMaxMb, parsed.gps.offlineCacheMaxMb)
        assertEquals(original.gps.osmFallbackMirrorUrl, parsed.gps.osmFallbackMirrorUrl)

        assertArrayEquals(original.vehicleImageBytes, parsed.vehicleImageBytes)
        assertArrayEquals(original.brandLogoBytes, parsed.brandLogoBytes)
        assertArrayEquals(original.fallbackCoverBytes, parsed.fallbackCoverBytes)
    }

    @Test
    fun `readZip fails safely on corrupt non-zip payload`() {
        val result = DriveOsBackupSerializer.readZip(ByteArrayInputStream("not a zip".toByteArray()))
        assertTrue(result.isFailure)
    }
}
