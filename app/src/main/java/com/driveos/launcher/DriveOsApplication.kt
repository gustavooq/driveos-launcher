package com.driveos.launcher

import android.app.Application
import android.content.Intent
import com.driveos.core.telemetry.AppDeepLinkFactory
import com.driveos.core.telemetry.AppDeepLinkHost
import com.driveos.core.telemetry.DriveOsDeepLink
import com.driveos.core.telemetry.VehicleProfileRepository
import com.driveos.feature.gps.coordinator.GpsCoordinatorHost
import com.driveos.feature.gps.coordinator.GpsFeatureCoordinator
import com.driveos.feature.gps.data.preferences.GpsSettingsRepository
import com.driveos.feature.music.coordinator.MusicCoordinatorHost
import com.driveos.feature.music.coordinator.MusicFeatureCoordinator
import com.driveos.feature.obd.data.preferences.ObdSettingsRepository
import com.driveos.feature.obd.domain.dtc.OfflineDtcRepository
import com.driveos.feature.obd.service.AlertOverlayController
import com.driveos.feature.obd.service.ObdCoordinatorHost
import com.driveos.feature.obd.service.ObdRuntimeCoordinator

class DriveOsApplication :
    Application(),
    AppDeepLinkHost,
    MusicCoordinatorHost,
    ObdCoordinatorHost,
    GpsCoordinatorHost {

    lateinit var vehicleProfileRepository: VehicleProfileRepository
        private set

    lateinit var obdSettingsRepository: ObdSettingsRepository
        private set

    lateinit var gpsSettingsRepository: GpsSettingsRepository
        private set

    lateinit var alertOverlayController: AlertOverlayController
        private set

    override lateinit var musicCoordinator: MusicFeatureCoordinator
        private set

    override lateinit var obdCoordinator: ObdRuntimeCoordinator
        private set

    override lateinit var gpsCoordinator: GpsFeatureCoordinator
        private set

    override val deepLinkFactory: AppDeepLinkFactory = object : AppDeepLinkFactory {
        override fun createIntent(target: DriveOsDeepLink): Intent {
            return Intent(this@DriveOsApplication, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_DEEP_LINK, target.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        vehicleProfileRepository = VehicleProfileRepository(this)
        obdSettingsRepository = ObdSettingsRepository(this)
        alertOverlayController = AlertOverlayController(this)
        musicCoordinator = MusicFeatureCoordinator(this)
        obdCoordinator = ObdRuntimeCoordinator(
            context = this,
            settingsRepository = obdSettingsRepository,
            vehicleProfileRepository = vehicleProfileRepository,
            dtcRepository = OfflineDtcRepository.fromAssets(this),
            alertOverlayController = alertOverlayController
        )
        // MapLibre is NEVER initialized here — strictly lazy inside MonochromeMapSurface.
        gpsSettingsRepository = GpsSettingsRepository(this)
        gpsCoordinator = GpsFeatureCoordinator(
            context = this,
            settingsRepository = gpsSettingsRepository
        )
    }

    override fun onTerminate() {
        if (::musicCoordinator.isInitialized) {
            musicCoordinator.release()
        }
        super.onTerminate()
    }
}
