package com.driveos.feature.music.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size

object ArtworkLoader {
    private val cache = object : LruCache<String, Bitmap>(32) {}

    fun loadArtworkBitmap(
        context: Context,
        contentUri: Uri?,
        artworkUri: Uri?,
        sizePx: Int = 512
    ): Bitmap? {
        val key = "${contentUri?.toString().orEmpty()}|${artworkUri?.toString().orEmpty()}|$sizePx"
        if (key == "||$sizePx") return null

        synchronized(cache) {
            cache.get(key)?.let { cached ->
                if (!cached.isRecycled) return cached
                cache.remove(key)
            }
        }

        val bitmap = tryLoadThumbnail(context, contentUri, sizePx)
            ?: tryLoadArtworkUri(context, artworkUri, sizePx)
            ?: tryLoadEmbeddedArt(context, contentUri, sizePx)
            ?: return null

        val scaled = scaleDownIfNeeded(bitmap, sizePx)
        synchronized(cache) {
            cache.put(key, scaled)
        }
        return scaled
    }

    private fun tryLoadThumbnail(context: Context, contentUri: Uri?, sizePx: Int): Bitmap? {
        if (contentUri == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (contentUri.scheme == "file") return null
        return runCatching {
            context.contentResolver.loadThumbnail(contentUri, Size(sizePx, sizePx), null)
        }.getOrNull()
    }

    private fun tryLoadArtworkUri(context: Context, artworkUri: Uri?, sizePx: Int): Bitmap? {
        if (artworkUri == null) return null
        return runCatching {
            val decoded = if (artworkUri.scheme == "file") {
                artworkUri.path?.let(BitmapFactory::decodeFile)
            } else {
                context.contentResolver.openInputStream(artworkUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
            decoded?.let { scaleDownIfNeeded(it, sizePx) }
        }.getOrNull()
    }

    private fun tryLoadEmbeddedArt(context: Context, contentUri: Uri?, sizePx: Int): Bitmap? {
        if (contentUri == null) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, contentUri)
            val bytes = retriever.embeddedPicture ?: return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { scaleDownIfNeeded(it, sizePx) }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDim || largest <= 0) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }
}
