package com.driveos.launcher.data.model

import android.graphics.Bitmap

data class MediaState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val albumArtUri: String? = null,
    val cachedArtworkPath: String? = null,
    val packageName: String? = null,
    val accentColor: Int? = null,
    val secondaryAccentColor: Int? = null,
    val sourceLabel: String? = null,
    val isFromNotificationFallback: Boolean = false
)
