package com.driveos.feature.music.playback

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.driveos.core.telemetry.AppDeepLinkHost
import com.driveos.core.telemetry.DriveOsDeepLink
import com.driveos.feature.music.data.AudioLibraryRepository
import com.driveos.feature.music.data.LibraryLogic
import com.driveos.feature.music.data.MusicPreferencesRepository
import com.driveos.feature.music.model.RepeatMode
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class MusicPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val openAppIntent = (application as? AppDeepLinkHost)
            ?.deepLinkFactory
            ?.createIntent(DriveOsDeepLink.MUSIC_PLAYER)
            ?: packageManager.getLaunchIntentForPackage(packageName)

        val sessionActivity = openAppIntent?.let { intent ->
            PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val audioRepo = AudioLibraryRepository(applicationContext)
        val prefsRepo = MusicPreferencesRepository(applicationContext)

        mediaSession = MediaSession.Builder(this, player)
            .apply { if (sessionActivity != null) setSessionActivity(sessionActivity) }
            .setBitmapLoader(TrackBitmapLoader(applicationContext))
            .setCallback(object : MediaSession.Callback {
                override fun onPlaybackResumption(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                    val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                    serviceScope.launch {
                        try {
                            val saved = prefsRepo.getSavedSession()
                            val validCached = saved.cachedTrack?.takeIf { File(it.cachedAudioPath).isFile }

                            if (!hasAudioPermission()) {
                                if (validCached != null) {
                                    applyPlaybackModes(player, saved.shuffleEnabled, saved.repeatMode)
                                    future.set(
                                        MediaSession.MediaItemsWithStartPosition(
                                            listOf(MediaItemMapper.toCachedMediaItem(validCached)),
                                            0,
                                            saved.positionMs.coerceAtLeast(0L)
                                        )
                                    )
                                } else {
                                    future.setException(SecurityException("Audio permission missing"))
                                }
                                return@launch
                            }

                            val settings = prefsRepo.getSettings()
                            val allTracks = audioRepo.loadAllTracks()
                            val byId = allTracks.associateBy { it.id }

                            val restoredTracks = saved.queueTrackIds
                                .mapNotNull { byId[it] }
                                .ifEmpty {
                                    LibraryLogic.filterTracks(allTracks, settings)
                                }

                            if (restoredTracks.isEmpty()) {
                                if (validCached != null) {
                                    applyPlaybackModes(player, saved.shuffleEnabled, saved.repeatMode)
                                    future.set(
                                        MediaSession.MediaItemsWithStartPosition(
                                            listOf(MediaItemMapper.toCachedMediaItem(validCached)),
                                            0,
                                            saved.positionMs.coerceAtLeast(0L)
                                        )
                                    )
                                } else {
                                    future.setException(IllegalStateException("No local audio tracks found"))
                                }
                                return@launch
                            }

                            val startIndex = saved.trackId
                                ?.let { id -> restoredTracks.indexOfFirst { it.id == id } }
                                ?.takeIf { it >= 0 }
                                ?: 0

                            applyPlaybackModes(player, saved.shuffleEnabled, saved.repeatMode)

                            val items = restoredTracks.map(MediaItemMapper::toMediaItem)
                            future.set(
                                MediaSession.MediaItemsWithStartPosition(
                                    items,
                                    startIndex,
                                    saved.positionMs.coerceAtLeast(0L)
                                )
                            )
                        } catch (t: Throwable) {
                            future.setException(t)
                        }
                    }
                    return future
                }
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    private fun applyPlaybackModes(player: Player, shuffleEnabled: Boolean, repeatMode: RepeatMode) {
        player.shuffleModeEnabled = shuffleEnabled
        player.repeatMode = when (repeatMode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    private fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }
}
