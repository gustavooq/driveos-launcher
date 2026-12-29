package com.driveos.core.telemetry

import android.content.Intent

enum class DriveOsDeepLink {
    HOME,
    OBD_DASHBOARD,
    OBD_DIAGNOSTICS,
    MUSIC_PLAYER,
    MUSIC_LIBRARY,
    GPS
}

interface AppDeepLinkFactory {
    fun createIntent(target: DriveOsDeepLink): Intent
}

interface AppDeepLinkHost {
    val deepLinkFactory: AppDeepLinkFactory
}
