package com.driveos.launcher.data.telemetry

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class DeviceHardwareSpecs(
    val deviceHash: String,
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val totalRamMb: Int,
    val cpuCores: Int,
    val cpuAbi: String,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val screenDensityDpi: Int,
    val appVersion: String
)

/**
 * Opt-in anonymous hardware telemetry reporter (model, RAM, CPU, resolution, Android version).
 * Never collects personal data, identifiers in clear text, or location.
 */
object DeviceTelemetryReporter {

    fun collectSpecs(context: Context, rawDeviceId: String): DeviceHardwareSpecs {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        val totalRamMb = if (am != null) {
            am.getMemoryInfo(memInfo)
            (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(0)
        } else {
            0
        }
        val dm = context.resources.displayMetrics
        val appVersion = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        }.getOrDefault("1.0")
        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()

        return DeviceHardwareSpecs(
            deviceHash = sha256Hex("driveos-hw:$rawDeviceId"),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            totalRamMb = totalRamMb,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            cpuAbi = primaryAbi,
            screenWidthPx = dm.widthPixels,
            screenHeightPx = dm.heightPixels,
            screenDensityDpi = dm.densityDpi,
            appVersion = appVersion
        )
    }

    suspend fun sendIfConfigured(
        specs: DeviceHardwareSpecs,
        endpointUrl: String,
        apiKey: String
    ): Boolean = withContext(Dispatchers.IO) {
        val urlStr = endpointUrl.trim()
        if (urlStr.isEmpty()) return@withContext false

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6_000
                readTimeout = 6_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (apiKey.isNotBlank()) {
                    setRequestProperty("apikey", apiKey.trim())
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
            }
            val payload = JSONObject().apply {
                put("device_hash", specs.deviceHash)
                put("manufacturer", specs.manufacturer)
                put("model", specs.model)
                put("android_version", specs.androidVersion)
                put("sdk_int", specs.sdkInt)
                put("total_ram_mb", specs.totalRamMb)
                put("cpu_cores", specs.cpuCores)
                put("cpu_abi", specs.cpuAbi)
                put("screen_width_px", specs.screenWidthPx)
                put("screen_height_px", specs.screenHeightPx)
                put("screen_density_dpi", specs.screenDensityDpi)
                put("app_version", specs.appVersion)
            }.toString()

            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
