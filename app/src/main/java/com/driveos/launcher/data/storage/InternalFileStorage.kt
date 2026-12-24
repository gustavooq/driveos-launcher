package com.driveos.launcher.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class InternalFileStorage(private val context: Context) {

    suspend fun importVehicleImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            } ?: return@withContext null

            val processed = VehicleImageProcessor.processBitmap(decoded)
            if (decoded !== processed) {
                decoded.recycle()
            }

            // Delete previous vehicle image files to avoid Coil cache collisions
            removeVehicleImage()

            val dest = File(context.filesDir, "${VEHICLE_IMAGE_PREFIX}${System.currentTimeMillis()}.png")
            dest.outputStream().use { out ->
                processed.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            processed.recycle()

            if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
        }.getOrNull()
    }

    fun removeVehicleImage() {
        context.filesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(VEHICLE_IMAGE_PREFIX)) {
                file.delete()
            }
        }
    }

    suspend fun importFallbackCoverImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            } ?: return@withContext null

            val maxDim = 720
            val largest = maxOf(decoded.width, decoded.height)
            val scaled = if (largest > maxDim) {
                val ratio = maxDim.toFloat() / largest.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            removeFallbackCoverImage()

            val dest = File(context.filesDir, "${FALLBACK_COVER_PREFIX}${System.currentTimeMillis()}.png")
            dest.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
        }.getOrNull()
    }

    fun removeFallbackCoverImage() {
        context.filesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(FALLBACK_COVER_PREFIX)) {
                file.delete()
            }
        }
    }

    suspend fun importBrandLogoImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            } ?: return@withContext null

            val processed = VehicleImageProcessor.processBitmap(decoded)
            if (decoded !== processed) decoded.recycle()

            removeBrandLogoImage()

            val dest = File(context.filesDir, "${BRAND_LOGO_PREFIX}${System.currentTimeMillis()}.png")
            dest.outputStream().use { out ->
                processed.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            processed.recycle()

            if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
        }.getOrNull()
    }

    fun removeBrandLogoImage() {
        context.filesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(BRAND_LOGO_PREFIX)) {
                file.delete()
            }
        }
    }

    suspend fun importCustomFont(uri: Uri): String? = withContext(Dispatchers.IO) {
        val target = copyUriToInternalFile(uri, CUSTOM_FONT_FILE) ?: return@withContext null
        // Validate the copied file is a readable Typeface
        val valid = runCatching {
            android.graphics.Typeface.createFromFile(target)
        }.isSuccess
        if (!valid) {
            File(target).delete()
            null
        } else {
            target
        }
    }

    fun removeCustomFont() {
        val file = File(context.filesDir, CUSTOM_FONT_FILE)
        if (file.exists()) file.delete()
    }

    suspend fun saveRestoredVehicleImageBytes(bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        runCatching {
            removeVehicleImage()
            val dest = File(context.filesDir, "${VEHICLE_IMAGE_PREFIX}${System.currentTimeMillis()}.png")
            dest.writeBytes(bytes)
            if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
        }.getOrNull()
    }

    suspend fun saveRestoredBrandLogoBytes(bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        runCatching {
            removeBrandLogoImage()
            val dest = File(context.filesDir, "${BRAND_LOGO_PREFIX}${System.currentTimeMillis()}.png")
            dest.writeBytes(bytes)
            if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
        }.getOrNull()
    }

    suspend fun saveRestoredFallbackCoverBytes(bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        runCatching {
            removeFallbackCoverImage()
            val dest = File(context.filesDir, "${FALLBACK_COVER_PREFIX}${System.currentTimeMillis()}.png")
            dest.writeBytes(bytes)
            if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
        }.getOrNull()
    }

    private fun copyUriToInternalFile(uri: Uri, fileName: String): String? {
        return runCatching {
            val dest = File(context.filesDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
        }.getOrNull()
    }

    companion object {
        private const val VEHICLE_IMAGE_PREFIX = "vehicle_image"
        private const val BRAND_LOGO_PREFIX = "brand_logo"
        private const val FALLBACK_COVER_PREFIX = "fallback_cover"
        private const val CUSTOM_FONT_FILE = "custom_font.ttf"
    }
}
