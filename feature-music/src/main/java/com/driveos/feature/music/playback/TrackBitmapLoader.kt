package com.driveos.feature.music.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.driveos.feature.music.data.ArtworkLoader
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.google.common.util.concurrent.SettableFuture
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class TrackBitmapLoader(private val context: Context) : BitmapLoader {

    private val executor = MoreExecutors.listeningDecorator(Executors.newFixedThreadPool(2))

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/")
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        return executor.submit<Bitmap> {
            BitmapFactory.decodeByteArray(data, 0, data.size)
                ?: throw IllegalArgumentException("Could not decode bitmap data")
        }
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        return executor.submit<Bitmap> {
            ArtworkLoader.loadArtworkBitmap(
                context = context,
                contentUri = uri,
                artworkUri = uri,
                sizePx = 512
            ) ?: throw IllegalStateException("No bitmap available for $uri")
        }
    }

    override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap>? {
        val extras = metadata.extras
        val isCached = extras?.getBoolean(MediaItemMapper.EXTRA_IS_CACHED) == true
        val contentUri = extras?.getString(MediaItemMapper.EXTRA_CONTENT_URI)
            ?.takeIf { it.isNotBlank() }
            ?.let(Uri::parse)
        val artworkUri = extras?.getString(MediaItemMapper.EXTRA_ARTWORK_URI)
            ?.takeIf { it.isNotBlank() }
            ?.let(Uri::parse)
            ?: metadata.artworkUri

        val rawData = metadata.artworkData
        if (contentUri == null && artworkUri == null && rawData == null) {
            return null
        }

        // For cached tracks with a local cover file, skip probing the original USB content URI first.
        val effectiveContentUri = if (isCached && artworkUri != null) null else contentUri

        val future = SettableFuture.create<Bitmap>()
        executor.execute {
            try {
                val bitmap = ArtworkLoader.loadArtworkBitmap(
                    context = context,
                    contentUri = effectiveContentUri,
                    artworkUri = artworkUri,
                    sizePx = 512
                ) ?: rawData?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }

                if (bitmap != null) {
                    future.set(bitmap)
                } else {
                    future.setException(IllegalStateException("Artwork not found"))
                }
            } catch (t: Throwable) {
                future.setException(t)
            }
        }
        return future
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}
