package com.driveos.feature.music.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.driveos.feature.music.model.CachedTrackMetadata
import com.driveos.feature.music.model.Track
import java.io.File

object MediaItemMapper {
    const val EXTRA_CONTENT_URI = "com.driveos.feature.music.CONTENT_URI"
    const val EXTRA_ARTWORK_URI = "com.driveos.feature.music.ARTWORK_URI"
    const val EXTRA_IS_CACHED = "com.driveos.feature.music.IS_CACHED"

    fun toMediaItem(track: Track): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_CONTENT_URI, track.contentUri)
            putString(EXTRA_ARTWORK_URI, track.artworkUri)
            putBoolean(EXTRA_IS_CACHED, false)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(Uri.parse(track.artworkUri))
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(Uri.parse(track.contentUri))
            .setMediaMetadata(metadata)
            .build()
    }

    fun toCachedMediaItem(meta: CachedTrackMetadata): MediaItem {
        val audioUri = Uri.fromFile(File(meta.cachedAudioPath))
        val artworkUri = meta.cachedArtworkPath
            ?.takeIf { it.isNotBlank() }
            ?.let { Uri.fromFile(File(it)) }
        val extras = Bundle().apply {
            putString(EXTRA_CONTENT_URI, meta.originalContentUri)
            artworkUri?.let { putString(EXTRA_ARTWORK_URI, it.toString()) }
            putBoolean(EXTRA_IS_CACHED, true)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(meta.title)
            .setArtist(meta.artist)
            .setAlbumTitle(meta.album)
            .apply { artworkUri?.let(::setArtworkUri) }
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(meta.trackId.toString())
            .setUri(audioUri)
            .setMediaMetadata(metadata)
            .build()
    }
}
