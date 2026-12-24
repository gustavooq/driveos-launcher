package com.driveos.launcher.data.backup

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.driveos.core.telemetry.VehicleProfileRepository
import com.driveos.feature.gps.data.preferences.GpsSettingsRepository
import com.driveos.feature.obd.data.preferences.ObdSettingsRepository
import com.driveos.launcher.data.preferences.SettingsRepository
import com.driveos.launcher.data.storage.InternalFileStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

class DriveOsBackupManager(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val vehicleProfileRepository: VehicleProfileRepository,
    private val obdSettingsRepository: ObdSettingsRepository,
    private val gpsSettingsRepository: GpsSettingsRepository,
    private val internalFileStorage: InternalFileStorage
) {

    suspend fun exportToUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = collectPayload()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                DriveOsBackupSerializer.writeZip(payload, out)
            } ?: error("Não foi possível abrir o arquivo selecionado para gravação.")
            "Backup exportado com sucesso!"
        }
    }

    suspend fun importFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = context.contentResolver.openInputStream(uri)?.use { input ->
                DriveOsBackupSerializer.readZip(input).getOrThrow()
            } ?: error("Não foi possível ler o arquivo selecionado.")
            applyPayload(payload)
            "Configurações restauradas com sucesso!"
        }
    }

    suspend fun exportToDefaultFolder(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = collectPayload()
            val targetFile = resolveWritableBackupFile()
            targetFile.outputStream().use { out: OutputStream ->
                DriveOsBackupSerializer.writeZip(payload, out)
            }
            "Backup salvo em: ${targetFile.absolutePath}"
        }
    }

    suspend fun importFromDefaultFolder(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val targetFile = findExistingDefaultBackupFile()
                ?: error("Nenhum backup encontrado em Download/DriveOS ($DEFAULT_FILE_NAME).")
            val payload = targetFile.inputStream().use { input: InputStream ->
                DriveOsBackupSerializer.readZip(input).getOrThrow()
            }
            applyPayload(payload)
            "Backup restaurado de: ${targetFile.absolutePath}"
        }
    }

    private suspend fun collectPayload(): DriveOsBackupPayload {
        val launcher = settingsRepository.getSettings()
        val vehicle = vehicleProfileRepository.getProfile()
        val obd = obdSettingsRepository.getSettings()
        val gps = gpsSettingsRepository.getSettings()

        val appVersion = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.0.0"

        return DriveOsBackupPayload(
            launcher = launcher,
            vehicle = vehicle,
            obd = obd,
            gps = gps,
            vehicleImageBytes = readFileBytesOrNull(vehicle.vehicleImagePath),
            brandLogoBytes = readFileBytesOrNull(vehicle.brandLogoPath),
            fallbackCoverBytes = readFileBytesOrNull(launcher.customFallbackCoverPath),
            appVersion = appVersion,
            exportedAtEpochMs = System.currentTimeMillis()
        )
    }

    private suspend fun applyPayload(payload: DriveOsBackupPayload) {
        val restoredVehicleImagePath = payload.vehicleImageBytes?.let {
            internalFileStorage.saveRestoredVehicleImageBytes(it)
        }
        val restoredBrandLogoPath = payload.brandLogoBytes?.let {
            internalFileStorage.saveRestoredBrandLogoBytes(it)
        }
        val restoredFallbackCoverPath = payload.fallbackCoverBytes?.let {
            internalFileStorage.saveRestoredFallbackCoverBytes(it)
        }

        if (restoredVehicleImagePath == null) {
            internalFileStorage.removeVehicleImage()
        }
        if (restoredBrandLogoPath == null) {
            internalFileStorage.removeBrandLogoImage()
        }
        if (restoredFallbackCoverPath == null) {
            internalFileStorage.removeFallbackCoverImage()
        }

        val vehicleToRestore = payload.vehicle.copy(
            vehicleImagePath = restoredVehicleImagePath,
            brandLogoPath = restoredBrandLogoPath
        )
        val launcherToRestore = payload.launcher.copy(
            customFallbackCoverPath = restoredFallbackCoverPath
        )

        gpsSettingsRepository.restoreSettings(payload.gps)
        obdSettingsRepository.restoreSettings(payload.obd)
        vehicleProfileRepository.restoreProfile(vehicleToRestore)
        settingsRepository.restoreSettings(
            restored = launcherToRestore,
            includeNativeGps = payload.gps.nativeGpsEnabled
        )
    }

    private fun resolveWritableBackupFile(): File {
        val publicDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            BACKUP_DIR_NAME
        )
        val publicCandidate = tryPrepareDir(publicDir)?.let { File(it, DEFAULT_FILE_NAME) }
        if (publicCandidate != null && canWriteFile(publicCandidate)) {
            return publicCandidate
        }

        val appExternalDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            BACKUP_DIR_NAME
        )
        appExternalDir.mkdirs()
        return File(appExternalDir, DEFAULT_FILE_NAME)
    }

    private fun findExistingDefaultBackupFile(): File? {
        val candidates = listOf(
            File(
                File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    BACKUP_DIR_NAME
                ),
                DEFAULT_FILE_NAME
            ),
            File(
                File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                    BACKUP_DIR_NAME
                ),
                DEFAULT_FILE_NAME
            )
        )
        return candidates.firstOrNull { it.isFile && it.canRead() && it.length() > 0L }
    }

    private fun tryPrepareDir(dir: File): File? = runCatching {
        if (dir.exists() || dir.mkdirs()) dir else null
    }.getOrNull()

    private fun canWriteFile(file: File): Boolean = runCatching {
        if (file.exists()) {
            file.canWrite()
        } else {
            val created = file.createNewFile()
            if (created) file.delete()
            created
        }
    }.getOrDefault(false)

    private fun readFileBytesOrNull(path: String?): ByteArray? {
        if (path.isNullOrBlank()) return null
        return runCatching {
            val file = File(path)
            if (file.isFile && file.canRead() && file.length() in 1L..MAX_READ_BYTES) {
                file.readBytes()
            } else {
                null
            }
        }.getOrNull()
    }

    companion object {
        const val DEFAULT_FILE_NAME = "driveos_backup.driveos"
        private const val BACKUP_DIR_NAME = "DriveOS"
        private const val MAX_READ_BYTES = 10L * 1024L * 1024L
    }
}
