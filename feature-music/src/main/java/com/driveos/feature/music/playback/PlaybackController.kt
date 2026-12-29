package com.driveos.feature.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.driveos.feature.music.model.CachedTrackMetadata
import com.driveos.feature.music.model.RepeatMode
import com.driveos.feature.music.model.SavedPlaybackSession
import com.driveos.feature.music.model.Track
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val isFromCache: Boolean = false,
    val currentTrackId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val contentUri: String? = null,
    val artworkUri: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val queueTrackIds: List<Long> = emptyList(),
    val currentQueueIndex: Int = -1
)

class PlaybackController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var fadeInJob: Job? = null
    private var pendingPlaybackCommand: ((MediaController) -> Unit)? = null
    private var pendingQueueStitch: Pair<List<Track>, List<Track>>? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    var onStateUpdated: ((PlaybackUiState) -> Unit)? = null
    var onPlaybackError: (() -> Unit)? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            pushStateFromController()
        }

        override fun onPlayerError(error: PlaybackException) {
            onPlaybackError?.invoke()
            pushStateFromController()
        }
    }

    init {
        connect()
    }

    private fun connect() {
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { controller ->
                    mediaController = controller
                    controller.addListener(playerListener)
                    pendingPlaybackCommand?.let { command ->
                        pendingPlaybackCommand = null
                        command(controller)
                    }
                    pendingQueueStitch?.let { (beforeTracks, afterTracks) ->
                        pendingQueueStitch = null
                        if (controller.mediaItemCount > 0) {
                            applyQueueStitch(controller, beforeTracks, afterTracks)
                        }
                    }
                    pushStateFromController()
                    startProgressPolling()
                }.onFailure {
                    onPlaybackError?.invoke()
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun playQueue(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val controller = mediaController
        if (controller == null) {
            pendingQueueStitch = null
            pendingPlaybackCommand = { connected ->
                playQueueInternal(connected, tracks, safeIndex)
            }
            return
        }
        playQueueInternal(controller, tracks, safeIndex)
    }

    private fun playQueueInternal(
        controller: MediaController,
        tracks: List<Track>,
        safeIndex: Int,
        startPositionMs: Long = 0L,
        fadeInMs: Long = 0L
    ) {
        cancelFadeInAndRestoreVolume(controller)
        val items = tracks.map(MediaItemMapper::toMediaItem)
        controller.setMediaItems(items, safeIndex, startPositionMs.coerceAtLeast(0L))
        controller.prepare()
        if (fadeInMs > 0L) {
            controller.volume = FADE_IN_START_VOLUME
        }
        controller.play()
        if (fadeInMs > 0L) {
            startVolumeFadeIn(controller, fadeInMs)
        }
        pushStateFromController()
    }

    fun playResumedQueue(
        tracks: List<Track>,
        startIndex: Int,
        startPositionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode,
        fadeInMs: Long = 0L
    ) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val controller = mediaController
        if (controller == null) {
            pendingQueueStitch = null
            pendingPlaybackCommand = { connected ->
                connected.shuffleModeEnabled = shuffle
                connected.repeatMode = toMedia3RepeatMode(repeatMode)
                playQueueInternal(connected, tracks, safeIndex, startPositionMs, fadeInMs)
            }
            return
        }
        controller.shuffleModeEnabled = shuffle
        controller.repeatMode = toMedia3RepeatMode(repeatMode)
        playQueueInternal(controller, tracks, safeIndex, startPositionMs, fadeInMs)
    }

    fun playCachedTrack(
        meta: CachedTrackMetadata,
        startPositionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode,
        autoPlay: Boolean,
        fadeInMs: Long = 0L
    ) {
        if (!File(meta.cachedAudioPath).isFile) {
            onPlaybackError?.invoke()
            return
        }
        val controller = mediaController
        if (controller == null) {
            pendingPlaybackCommand = { connected ->
                playCachedTrackInternal(connected, meta, startPositionMs, shuffle, repeatMode, autoPlay, fadeInMs)
            }
            return
        }
        playCachedTrackInternal(controller, meta, startPositionMs, shuffle, repeatMode, autoPlay, fadeInMs)
    }

    private fun playCachedTrackInternal(
        controller: MediaController,
        meta: CachedTrackMetadata,
        startPositionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode,
        autoPlay: Boolean,
        fadeInMs: Long = 0L
    ) {
        cancelFadeInAndRestoreVolume(controller)
        val item = MediaItemMapper.toCachedMediaItem(meta)
        controller.shuffleModeEnabled = shuffle
        controller.repeatMode = toMedia3RepeatMode(repeatMode)
        controller.setMediaItems(listOf(item), 0, startPositionMs.coerceAtLeast(0L))
        controller.prepare()
        if (autoPlay) {
            if (fadeInMs > 0L) {
                controller.volume = FADE_IN_START_VOLUME
            }
            controller.play()
            if (fadeInMs > 0L) {
                startVolumeFadeIn(controller, fadeInMs)
            }
        } else {
            controller.pause()
        }
        pushStateFromController()
    }

    fun stitchQueueAroundCurrent(beforeTracks: List<Track>, afterTracks: List<Track>) {
        if (beforeTracks.isEmpty() && afterTracks.isEmpty()) return
        val controller = mediaController
        if (controller == null) {
            pendingQueueStitch = beforeTracks to afterTracks
            return
        }
        if (controller.mediaItemCount == 0) return
        applyQueueStitch(controller, beforeTracks, afterTracks)
        pushStateFromController()
    }

    private fun applyQueueStitch(
        controller: MediaController,
        beforeTracks: List<Track>,
        afterTracks: List<Track>
    ) {
        val currentIndex = controller.currentMediaItemIndex
        if (currentIndex !in 0 until controller.mediaItemCount) return

        val desiredBeforeIds = beforeTracks.map { it.id.toString() }
        val desiredAfterIds = afterTracks.map { it.id.toString() }
        val existingBeforeIds = (0 until currentIndex).map { controller.getMediaItemAt(it).mediaId }
        val existingAfterIds = (currentIndex + 1 until controller.mediaItemCount).map {
            controller.getMediaItemAt(it).mediaId
        }
        if (existingBeforeIds == desiredBeforeIds && existingAfterIds == desiredAfterIds) {
            return
        }

        // Remove stale surrounding items while keeping the active item playing uninterrupted.
        if (currentIndex + 1 < controller.mediaItemCount) {
            controller.removeMediaItems(currentIndex + 1, controller.mediaItemCount)
        }
        if (currentIndex > 0) {
            controller.removeMediaItems(0, currentIndex)
        }

        if (beforeTracks.isNotEmpty()) {
            controller.addMediaItems(0, beforeTracks.map(MediaItemMapper::toMediaItem))
        }
        if (afterTracks.isNotEmpty()) {
            controller.addMediaItems(afterTracks.map(MediaItemMapper::toMediaItem))
        }
    }

    fun prepareSessionIfIdle(tracks: List<Track>, session: SavedPlaybackSession) {
        val controller = mediaController ?: return
        if (controller.mediaItemCount > 0 || tracks.isEmpty()) return

        val byId = tracks.associateBy { it.id }
        val restoredQueue = session.queueTrackIds.mapNotNull { byId[it] }.ifEmpty { tracks }
        if (restoredQueue.isEmpty()) return

        val plan = PlaybackResumptionResolver.resolve(
            savedTrackId = session.trackId,
            savedPositionMs = session.positionMs,
            restoredQueue = restoredQueue,
            validCached = null
        ) as? ResumptionPlan.LibraryQueue ?: return

        controller.shuffleModeEnabled = session.shuffleEnabled
        controller.repeatMode = toMedia3RepeatMode(session.repeatMode)
        controller.setMediaItems(
            plan.tracks.map(MediaItemMapper::toMediaItem),
            plan.startIndex,
            plan.startPositionMs
        )
        controller.prepare()
        pushStateFromController()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        cancelFadeInAndRestoreVolume(controller)
        if (controller.isPlaying || controller.playWhenReady) {
            controller.pause()
        } else {
            controller.play()
        }
        pushStateFromController()
    }

    fun skipNext() {
        val controller = mediaController ?: return
        cancelFadeInAndRestoreVolume(controller)
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(0)
        }
        pushStateFromController()
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        cancelFadeInAndRestoreVolume(controller)
        if (controller.currentPosition > 4_000L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(0)
        }
        pushStateFromController()
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        controller.seekTo(positionMs.coerceAtLeast(0L))
        pushStateFromController()
    }

    fun setShuffle(enabled: Boolean) {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = enabled
        pushStateFromController()
    }

    fun setRepeatMode(mode: RepeatMode) {
        val controller = mediaController ?: return
        controller.repeatMode = toMedia3RepeatMode(mode)
        pushStateFromController()
    }

    fun jumpToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            cancelFadeInAndRestoreVolume(controller)
            controller.seekToDefaultPosition(index)
            controller.play()
            pushStateFromController()
        }
    }

    private fun startVolumeFadeIn(controller: MediaController, durationMs: Long) {
        fadeInJob?.cancel()
        val steps = FADE_IN_STEPS
        val stepDelayMs = (durationMs / steps).coerceAtLeast(30L)
        fadeInJob = scope.launch {
            try {
                for (step in 1..steps) {
                    delay(stepDelayMs)
                    if (mediaController !== controller) return@launch
                    val fraction = step.toFloat() / steps.toFloat()
                    controller.volume = (FADE_IN_START_VOLUME + (1f - FADE_IN_START_VOLUME) * fraction)
                        .coerceIn(FADE_IN_START_VOLUME, 1f)
                }
                if (mediaController === controller) {
                    controller.volume = 1f
                }
            } finally {
                if (mediaController === controller && !controller.isPlaying) {
                    controller.volume = 1f
                }
            }
        }
    }

    private fun cancelFadeInAndRestoreVolume(controller: MediaController?) {
        fadeInJob?.cancel()
        fadeInJob = null
        if (controller != null) {
            runCatching { controller.volume = 1f }
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    _state.value = _state.value.copy(positionMs = pos, durationMs = dur)
                }
                delay(300L)
            }
        }
    }

    private fun pushStateFromController() {
        val controller = mediaController ?: return
        val currentItem: MediaItem? = controller.currentMediaItem
        val metadata = currentItem?.mediaMetadata
        val extras = metadata?.extras
        val queueIds = buildList {
            for (i in 0 until controller.mediaItemCount) {
                controller.getMediaItemAt(i).mediaId.toLongOrNull()?.let(::add)
            }
        }

        val updated = PlaybackUiState(
            isConnected = true,
            isFromCache = extras?.getBoolean(MediaItemMapper.EXTRA_IS_CACHED) == true,
            currentTrackId = currentItem?.mediaId?.toLongOrNull(),
            title = metadata?.title?.toString().orEmpty(),
            artist = metadata?.artist?.toString().orEmpty(),
            album = metadata?.albumTitle?.toString().orEmpty(),
            contentUri = extras?.getString(MediaItemMapper.EXTRA_CONTENT_URI),
            artworkUri = extras?.getString(MediaItemMapper.EXTRA_ARTWORK_URI)
                ?: metadata?.artworkUri?.toString(),
            isPlaying = controller.isPlaying,
            positionMs = controller.currentPosition.coerceAtLeast(0L),
            durationMs = controller.duration.takeIf { it > 0L } ?: 0L,
            shuffleEnabled = controller.shuffleModeEnabled,
            repeatMode = fromMedia3RepeatMode(controller.repeatMode),
            queueTrackIds = queueIds,
            currentQueueIndex = controller.currentMediaItemIndex
        )
        _state.value = updated
        onStateUpdated?.invoke(updated)
    }

    private fun toMedia3RepeatMode(mode: RepeatMode): Int = when (mode) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun fromMedia3RepeatMode(mode: Int): RepeatMode = when (mode) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }

    fun release() {
        pendingPlaybackCommand = null
        pendingQueueStitch = null
        cancelFadeInAndRestoreVolume(mediaController)
        progressJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
        scope.cancel()
    }

    companion object {
        private const val FADE_IN_START_VOLUME = 0.05f
        private const val FADE_IN_STEPS = 25
    }
}
