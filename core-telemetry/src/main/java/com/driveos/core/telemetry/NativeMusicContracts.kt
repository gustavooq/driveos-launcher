package com.driveos.core.telemetry

import kotlinx.coroutines.flow.StateFlow

data class NativeMusicSnapshot(
    val isPrepared: Boolean = false,
    val isFromCache: Boolean = false,
    val isQueueHydrating: Boolean = false,
    val isPlaying: Boolean = false,
    val hasTracks: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val trackId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUri: String? = null,
    val cachedArtworkPath: String? = null,
    val contentUri: String? = null,
    val accentColor: Int? = null,
    val secondaryAccentColor: Int? = null
)

interface NativeMusicController {
    val state: StateFlow<NativeMusicSnapshot>
    fun togglePlayPause()
    fun skipNext()
    fun skipPrevious()
    suspend fun resumeLastOrStart(): Boolean
    fun onDeviceBootOrWake(externalMediaCurrentlyPlaying: Boolean)
}
