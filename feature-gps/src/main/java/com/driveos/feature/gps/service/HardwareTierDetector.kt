package com.driveos.feature.gps.service

import android.app.ActivityManager
import android.content.Context
import com.driveos.core.telemetry.GpsPerformanceProfile

/**
 * Resolves [GpsPerformanceProfile.AUTO] from the head unit's total RAM:
 * - <= 2.5 GB RAM -> 20 FPS (Light)
 * - <= 4.5 GB RAM -> 30 FPS (Balanced)
 * - > 4.5 GB RAM -> 60 FPS (Fluid)
 */
object HardwareTierDetector {

    private const val GB_BYTES = 1024L * 1024L * 1024L

    fun resolveMaxFps(context: Context, profile: GpsPerformanceProfile): Int {
        if (profile != GpsPerformanceProfile.AUTO) return profile.maxFps
        val totalRamBytes = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            info.totalMem
        }.getOrDefault(3L * GB_BYTES)

        return fpsForRamBytes(totalRamBytes)
    }

    internal fun fpsForRamBytes(totalRamBytes: Long): Int = when {
        totalRamBytes <= (2.5 * GB_BYTES).toLong() -> 20
        totalRamBytes <= (4.5 * GB_BYTES).toLong() -> 30
        else -> 60
    }
}
