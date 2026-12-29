package com.driveos.feature.music.data

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Manages a single-track local cache inside app-private storage so playback can
 * resume instantly on cold boot or USB mount delays without losing the previous
 * valid cached file when a copy fails or exceeds [maxFileBytes].
 *
 * All methods perform blocking disk I/O and must be called off the main thread.
 */
class LastTrackCacheManager(
    private val cacheDir: File,
    private val maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES
) {

    private val audioLock = Any()
    private val artworkLock = Any()

    fun cacheAudioStream(
        extension: String,
        sourceSizeBytes: Long?,
        isCancelled: () -> Boolean = { false },
        openInput: () -> InputStream?
    ): File? = synchronized(audioLock) {
        if (maxFileBytes <= 0L) return null
        if (sourceSizeBytes != null && sourceSizeBytes > maxFileBytes) return null
        if (isCancelled()) return null
        if (!ensureCacheDir()) return null

        val safeExt = sanitizeExtension(extension)
        val tempFile = File(cacheDir, AUDIO_TEMP_NAME)
        val targetFile = File(cacheDir, "$AUDIO_BASE_NAME.$safeExt")

        return try {
            val input = openInput() ?: return null
            var totalBytes = 0L
            input.use { stream ->
                FileOutputStream(tempFile, false).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        if (isCancelled()) return null
                        val read = stream.read(buffer)
                        if (read == -1) break
                        if (read == 0) continue
                        if (read.toLong() > maxFileBytes - totalBytes) {
                            return null
                        }
                        if (isCancelled()) return null
                        output.write(buffer, 0, read)
                        totalBytes += read
                    }
                    output.flush()
                }
            }

            if (totalBytes <= 0L || isCancelled()) return null

            moveAtomically(tempFile, targetFile)
            deleteOtherAudioFiles(keepFileName = targetFile.name)
            targetFile
        } catch (_: Exception) {
            null
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    fun saveArtworkBytes(bytes: ByteArray): File? = synchronized(artworkLock) {
        if (bytes.isEmpty() || maxFileBytes <= 0L || bytes.size.toLong() > maxFileBytes) {
            return null
        }
        if (!ensureCacheDir()) return null

        val tempFile = File(cacheDir, ARTWORK_TEMP_NAME)
        val targetFile = File(cacheDir, ARTWORK_FILE_NAME)

        return try {
            FileOutputStream(tempFile, false).use { output ->
                output.write(bytes)
                output.flush()
            }
            moveAtomically(tempFile, targetFile)
            targetFile
        } catch (_: Exception) {
            null
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    fun resolveValidAudioFile(path: String?): File? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        return file.takeIf { it.isFile && it.canRead() && it.length() > 0L }
    }

    private fun ensureCacheDir(): Boolean {
        return cacheDir.isDirectory || cacheDir.mkdirs()
    }

    private fun sanitizeExtension(extension: String): String {
        val cleaned = extension
            .trim()
            .trimStart('.')
            .lowercase()
            .filter(Char::isLetterOrDigit)
        return cleaned.ifEmpty { DEFAULT_AUDIO_EXTENSION }
    }

    private fun moveAtomically(source: File, destination: File) {
        try {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    private fun deleteOtherAudioFiles(keepFileName: String) {
        val prefix = "$AUDIO_BASE_NAME."
        cacheDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.startsWith(prefix) && file.name != keepFileName) {
                file.delete()
            }
        }
    }

    companion object {
        const val DEFAULT_MAX_FILE_BYTES: Long = 30L * 1024L * 1024L
        private const val AUDIO_BASE_NAME = "active_track"
        private const val AUDIO_TEMP_NAME = "active_track.tmp"
        private const val ARTWORK_FILE_NAME = "active_artwork.jpg"
        private const val ARTWORK_TEMP_NAME = "active_artwork.tmp"
        private const val DEFAULT_AUDIO_EXTENSION = "mp3"
        private const val COPY_BUFFER_BYTES = 16 * 1024
    }
}
