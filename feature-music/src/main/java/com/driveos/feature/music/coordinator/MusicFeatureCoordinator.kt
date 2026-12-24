package com.driveos.feature.music.coordinator

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.palette.graphics.Palette
import com.driveos.core.telemetry.NativeMusicController
import com.driveos.core.telemetry.NativeMusicSnapshot
import com.driveos.feature.music.data.ArtworkLoader
import com.driveos.feature.music.data.AudioLibraryRepository
import com.driveos.feature.music.data.LastTrackCacheManager
import com.driveos.feature.music.data.MusicPreferencesRepository
import com.driveos.feature.music.model.CachedTrackMetadata
import com.driveos.feature.music.model.RepeatMode
import com.driveos.feature.music.model.SavedPlaybackSession
import com.driveos.feature.music.model.Track
import com.driveos.feature.music.playback.PlaybackController
import com.driveos.feature.music.playback.PlaybackResumptionResolver
import com.driveos.feature.music.playback.PlaybackUiState
import com.driveos.feature.music.playback.QueueHydrationPlanner
import com.driveos.feature.music.playback.ResumptionPlan
import com.driveos.feature.music.playback.WakeAutoPlayDecider
import com.driveos.feature.music.playback.WakeAutoPlayGuard
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

interface MusicCoordinatorHost {
    val musicCoordinator: MusicFeatureCoordinator
}

class MusicFeatureCoordinator(context: Context) : NativeMusicController {

    private val appContext: Context = context.applicationContext ?: context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    internal val preferencesRepository = MusicPreferencesRepository(appContext)
    internal val audioLibraryRepository = AudioLibraryRepository(appContext)
    private val lastTrackCacheManager = LastTrackCacheManager(File(appContext.filesDir, CACHE_DIR_NAME))

    @Volatile
    private var _playbackController: PlaybackController? = null

    internal val playbackController: PlaybackController
        get() = _playbackController ?: synchronized(this) {
            _playbackController ?: PlaybackController(appContext).also { controller ->
                controller.onStateUpdated = ::onPlaybackStateUpdated
                controller.onPlaybackError = ::clearWakeInFlight
                _playbackController = controller
            }
        }

    private val _state = MutableStateFlow(
        NativeMusicSnapshot(hasAudioPermission = hasAudioPermission())
    )
    override val state: StateFlow<NativeMusicSnapshot> = _state.asStateFlow()

    private val _libraryTracks = MutableStateFlow<List<Track>>(emptyList())
    internal val libraryTracks: StateFlow<List<Track>> = _libraryTracks.asStateFlow()

    private var savedSessionLoaded = false
    private var lastKnownQueueIds: List<Long> = emptyList()
    private var lastContextLabel: String = DEFAULT_CONTEXT_LABEL
    private var loadedCachedMeta: CachedTrackMetadata? = null

    private var currentMetaTrackId: Long? = null
    private var currentAccentColor: Int? = null
    private var currentSecondaryAccentColor: Int? = null
    private var currentCachedArtworkPath: String? = null

    private var lastSavedTrackId: Long? = null
    private var lastSavedQueueIds: List<Long> = emptyList()
    private var lastSavedShuffle: Boolean = false
    private var lastSavedRepeat: RepeatMode = RepeatMode.OFF
    private var lastSavedIsPlaying: Boolean = false
    private var lastSessionPersistElapsedMs: Long = 0L

    private var lastCacheRequestedTrackId: Long? = null
    private val wakeAutoPlayGuard = WakeAutoPlayGuard()
    private var wakeJob: Job? = null
    private var hydrationJob: Job? = null
    private var cacheTrackJob: Job? = null

    init {
        loadInitialCachedSnapshot()
    }

    private fun loadInitialCachedSnapshot() {
        scope.launch {
            val session = preferencesRepository.getSavedSession()
            val cached = session.cachedTrack
            val (validAudio, validArtwork) = withContext(Dispatchers.IO) {
                val audio = lastTrackCacheManager.resolveValidAudioFile(cached?.cachedAudioPath)
                val artwork = resolveValidFile(cached?.cachedArtworkPath)?.absolutePath
                audio to artwork
            }

            if (!savedSessionLoaded) {
                lastKnownQueueIds = session.queueTrackIds
                lastContextLabel = session.contextLabel
                savedSessionLoaded = true
            }
            if (cached != null && validAudio != null) {
                loadedCachedMeta = cached.copy(cachedArtworkPath = validArtwork)
                if (!_state.value.isPrepared) {
                    currentMetaTrackId = cached.trackId
                    currentAccentColor = cached.accentColor
                    currentSecondaryAccentColor = cached.secondaryAccentColor
                    currentCachedArtworkPath = validArtwork
                    _state.value = NativeMusicSnapshot(
                        isPrepared = false,
                        isFromCache = true,
                        isQueueHydrating = _state.value.isQueueHydrating,
                        isPlaying = false,
                        hasTracks = true,
                        hasAudioPermission = hasAudioPermission(),
                        trackId = cached.trackId,
                        title = cached.title,
                        artist = cached.artist,
                        album = cached.album,
                        artworkUri = validArtwork?.let { Uri.fromFile(File(it)).toString() },
                        cachedArtworkPath = validArtwork,
                        contentUri = cached.originalContentUri.ifBlank { null },
                        accentColor = cached.accentColor,
                        secondaryAccentColor = cached.secondaryAccentColor
                    )
                }
            } else {
                _state.update { it.copy(hasAudioPermission = hasAudioPermission()) }
            }
        }
    }

    override fun togglePlayPause() {
        clearWakeInFlight()
        val controller = _playbackController
        if (controller != null && controller.state.value.let { it.isConnected && it.queueTrackIds.isNotEmpty() }) {
            controller.togglePlayPause()
            return
        }
        scope.launch {
            resumeLastOrStart()
        }
    }

    override fun skipNext() {
        val controller = _playbackController
        if (controller != null && controller.state.value.let { it.isConnected && it.queueTrackIds.isNotEmpty() }) {
            controller.skipNext()
            return
        }
        scope.launch {
            resumeLastOrStart()
        }
    }

    override fun skipPrevious() {
        val controller = _playbackController
        if (controller != null && controller.state.value.let { it.isConnected && it.queueTrackIds.isNotEmpty() }) {
            controller.skipPrevious()
            return
        }
        scope.launch {
            resumeLastOrStart()
        }
    }

    override suspend fun resumeLastOrStart(): Boolean {
        val hasPerm = hasAudioPermission()
        _state.update { it.copy(hasAudioPermission = hasPerm) }

        val activeController = _playbackController
        if (activeController != null && activeController.state.value.let { it.isConnected && it.queueTrackIds.isNotEmpty() }) {
            if (!activeController.state.value.isPlaying) {
                activeController.togglePlayPause()
            }
            return true
        }

        val session = preferencesRepository.getSavedSession()
        val (validAudio, validArtwork) = withContext(Dispatchers.IO) {
            val audio = lastTrackCacheManager.resolveValidAudioFile(session.cachedTrack?.cachedAudioPath)
            val artwork = resolveValidFile(session.cachedTrack?.cachedArtworkPath)?.absolutePath
            audio to artwork
        }
        val validCached = session.cachedTrack?.takeIf { validAudio != null }?.copy(
            cachedArtworkPath = validArtwork
        )

        lastKnownQueueIds = session.queueTrackIds
        lastContextLabel = session.contextLabel
        savedSessionLoaded = true

        val existingTracks = _libraryTracks.value
        if (existingTracks.isNotEmpty()) {
            val byId = existingTracks.associateBy { it.id }
            val restoredQueue = session.queueTrackIds.mapNotNull { byId[it] }.ifEmpty { existingTracks }
            return when (
                val plan = PlaybackResumptionResolver.resolve(
                    savedTrackId = session.trackId,
                    savedPositionMs = session.positionMs,
                    restoredQueue = restoredQueue,
                    validCached = validCached
                )
            ) {
                is ResumptionPlan.LibraryQueue -> {
                    clearWakeInFlight()
                    playbackController.playResumedQueue(
                        tracks = plan.tracks,
                        startIndex = plan.startIndex,
                        startPositionMs = plan.startPositionMs,
                        shuffle = session.shuffleEnabled,
                        repeatMode = session.repeatMode
                    )
                    true
                }
                is ResumptionPlan.CachedSingle -> {
                    startCachedPlayback(plan.cachedTrack, plan.startPositionMs, session)
                    hydrateQueueWithRetries()
                    true
                }
                ResumptionPlan.Empty -> false
            }
        }

        // Cold start path: play valid local cache immediately when it matches the saved track.
        if (validCached != null && (session.trackId == null || validCached.trackId == session.trackId)) {
            startCachedPlayback(validCached, safeStartPositionForCache(session, validCached), session)
            hydrateQueueWithRetries()
            return true
        }

        val tracks = ensureLibraryLoaded()
        if (tracks.isEmpty()) {
            return if (validCached != null) {
                startCachedPlayback(validCached, safeStartPositionForCache(session, validCached), session)
                hydrateQueueWithRetries()
                true
            } else {
                false
            }
        }

        val byId = tracks.associateBy { it.id }
        val restoredQueue = session.queueTrackIds.mapNotNull { byId[it] }.ifEmpty { tracks }
        return when (
            val plan = PlaybackResumptionResolver.resolve(
                savedTrackId = session.trackId,
                savedPositionMs = session.positionMs,
                restoredQueue = restoredQueue,
                validCached = validCached
            )
        ) {
            is ResumptionPlan.LibraryQueue -> {
                clearWakeInFlight()
                playbackController.playResumedQueue(
                    tracks = plan.tracks,
                    startIndex = plan.startIndex,
                    startPositionMs = plan.startPositionMs,
                    shuffle = session.shuffleEnabled,
                    repeatMode = session.repeatMode
                )
                true
            }
            is ResumptionPlan.CachedSingle -> {
                startCachedPlayback(plan.cachedTrack, plan.startPositionMs, session)
                hydrateQueueWithRetries()
                true
            }
            ResumptionPlan.Empty -> false
        }
    }

    override fun onDeviceBootOrWake(externalMediaCurrentlyPlaying: Boolean) {
        if (wakeJob?.isActive == true || wakeAutoPlayGuard.isInFlight(SystemClock.elapsedRealtime())) return
        if (_playbackController?.state?.value?.isPlaying == true) return

        wakeJob = scope.launch {
            val settings = preferencesRepository.getSettings()
            val session = preferencesRepository.getSavedSession()
            val cached = session.cachedTrack
            val (validAudio, validArtwork) = withContext(Dispatchers.IO) {
                val audio = lastTrackCacheManager.resolveValidAudioFile(cached?.cachedAudioPath)
                val artwork = resolveValidFile(cached?.cachedArtworkPath)?.absolutePath
                audio to artwork
            }

            lastKnownQueueIds = session.queueTrackIds
            lastContextLabel = session.contextLabel
            savedSessionLoaded = true

            val hasAudioPerm = hasAudioPermission()
            val hasValidCache = cached != null && validAudio != null
            val shouldAutoPlay = WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = settings.autoPlayOnWake,
                hasValidCache = hasValidCache,
                externalMediaPlaying = externalMediaCurrentlyPlaying,
                wakeAlreadyInFlight = wakeAutoPlayGuard.isInFlight(SystemClock.elapsedRealtime()),
                hasAudioPermission = hasAudioPerm
            )
            if (!shouldAutoPlay) return@launch
            if (_playbackController?.state?.value?.isPlaying == true) return@launch

            wakeAutoPlayGuard.markStarted(SystemClock.elapsedRealtime())
            if (cached != null && validAudio != null) {
                val validCached = cached.copy(cachedArtworkPath = validArtwork)
                try {
                    startCachedPlayback(
                        meta = validCached,
                        startPositionMs = safeStartPositionForCache(session, validCached),
                        session = session,
                        fadeInMs = WAKE_FADE_IN_MS
                    )
                    hydrateQueueWithRetries()
                } catch (error: Throwable) {
                    clearWakeInFlight()
                    throw error
                }
                return@launch
            }

            // Fallback when local cache is absent/expired: scan library (with USB mount retries)
            // and resume the last saved session or first available track with smooth fade-in.
            var startedFromLibrary = false
            try {
                for (delayMs in WAKE_LIBRARY_RETRY_DELAYS_MS) {
                    if (delayMs > 0L) delay(delayMs)
                    if (_playbackController?.state?.value?.isPlaying == true) {
                        startedFromLibrary = true
                        break
                    }
                    if (!hasAudioPermission()) break
                    val tracks = audioLibraryRepository.loadAllTracks()
                    if (tracks.isEmpty()) continue

                    updateLibraryTracks(tracks)
                    val byId = tracks.associateBy { it.id }
                    val restoredQueue = session.queueTrackIds.mapNotNull { byId[it] }.ifEmpty { tracks }
                    val plan = PlaybackResumptionResolver.resolve(
                        savedTrackId = session.trackId,
                        savedPositionMs = session.positionMs,
                        restoredQueue = restoredQueue,
                        validCached = null
                    )
                    if (plan is ResumptionPlan.LibraryQueue) {
                        playbackController.playResumedQueue(
                            tracks = plan.tracks,
                            startIndex = plan.startIndex,
                            startPositionMs = plan.startPositionMs,
                            shuffle = session.shuffleEnabled,
                            repeatMode = session.repeatMode,
                            fadeInMs = WAKE_FADE_IN_MS
                        )
                        startedFromLibrary = true
                        break
                    }
                }
            } finally {
                if (!startedFromLibrary) {
                    clearWakeInFlight()
                }
            }
        }
    }

    private fun clearWakeInFlight() {
        wakeAutoPlayGuard.clear()
    }

    private fun safeStartPositionForCache(
        session: SavedPlaybackSession,
        cached: CachedTrackMetadata
    ): Long = if (session.trackId == null || cached.trackId == session.trackId) {
        session.positionMs.coerceAtLeast(0L)
    } else {
        0L
    }

    private fun startCachedPlayback(
        meta: CachedTrackMetadata,
        startPositionMs: Long,
        session: SavedPlaybackSession,
        fadeInMs: Long = 0L
    ) {
        loadedCachedMeta = meta
        currentMetaTrackId = meta.trackId
        currentAccentColor = meta.accentColor
        currentSecondaryAccentColor = meta.secondaryAccentColor
        currentCachedArtworkPath = meta.cachedArtworkPath

        playbackController.playCachedTrack(
            meta = meta,
            startPositionMs = startPositionMs,
            shuffle = session.shuffleEnabled,
            repeatMode = session.repeatMode,
            autoPlay = true,
            fadeInMs = fadeInMs
        )
        _state.update {
            it.copy(
                isPrepared = true,
                isFromCache = true,
                isQueueHydrating = true,
                hasTracks = true,
                hasAudioPermission = hasAudioPermission(),
                trackId = meta.trackId,
                title = meta.title,
                artist = meta.artist,
                album = meta.album,
                artworkUri = meta.cachedArtworkPath?.let { path -> Uri.fromFile(File(path)).toString() },
                cachedArtworkPath = meta.cachedArtworkPath,
                contentUri = meta.originalContentUri.ifBlank { null },
                accentColor = meta.accentColor,
                secondaryAccentColor = meta.secondaryAccentColor
            )
        }
    }

    internal suspend fun ensureLibraryLoaded(): List<Track> {
        if (!hasAudioPermission()) {
            _state.update { it.copy(hasAudioPermission = false) }
            return emptyList()
        }
        val current = _libraryTracks.value
        if (current.isNotEmpty()) return current

        val tracks = audioLibraryRepository.loadAllTracks()
        _libraryTracks.value = tracks
        _state.update {
            it.copy(
                hasAudioPermission = true,
                hasTracks = it.hasTracks || tracks.isNotEmpty()
            )
        }
        return tracks
    }

    internal fun updateLibraryTracks(tracks: List<Track>) {
        _libraryTracks.value = tracks
        _state.update {
            it.copy(
                hasAudioPermission = hasAudioPermission(),
                hasTracks = tracks.isNotEmpty() || it.trackId != null
            )
        }
    }

    internal fun hydrateQueueWithRetries() {
        if (hydrationJob?.isActive == true) return
        hydrationJob = scope.launch {
            _state.update { it.copy(isQueueHydrating = true) }
            val completedSignal = CompletableDeferred<Unit>()

            val observerJob = launch {
                audioLibraryRepository.observeAudioChanges()
                    .conflate()
                    .collect {
                        if (completedSignal.isCompleted || !hasAudioPermission()) return@collect
                        val tracks = audioLibraryRepository.loadAllTracks()
                        if (tracks.isNotEmpty() && onLibraryTracksHydrated(tracks)) {
                            completedSignal.complete(Unit)
                        }
                    }
            }

            val retryJob = launch {
                for (delayMs in HYDRATION_RETRY_DELAYS_MS) {
                    if (completedSignal.isCompleted) break
                    if (delayMs > 0L) delay(delayMs)
                    if (completedSignal.isCompleted || !hasAudioPermission()) continue
                    val tracks = audioLibraryRepository.loadAllTracks()
                    if (tracks.isNotEmpty() && onLibraryTracksHydrated(tracks)) {
                        completedSignal.complete(Unit)
                        break
                    }
                }
                if (!completedSignal.isCompleted) {
                    completedSignal.complete(Unit)
                }
            }

            try {
                completedSignal.await()
            } finally {
                retryJob.cancel()
                observerJob.cancel()
                _state.update { it.copy(isQueueHydrating = false) }
            }
        }
    }

    internal fun setContextLabel(label: String) {
        if (label.isNotBlank()) {
            lastContextLabel = label
        }
    }

    private suspend fun onLibraryTracksHydrated(tracks: List<Track>): Boolean {
        _libraryTracks.value = tracks
        _state.update { it.copy(hasTracks = true, hasAudioPermission = true) }

        val controller = _playbackController
        val session = preferencesRepository.getSavedSession()
        val savedQueueIds = if (lastKnownQueueIds.isNotEmpty()) {
            lastKnownQueueIds
        } else {
            session.queueTrackIds
        }

        if (controller != null) {
            val controllerState = controller.state.value
            // Do not clobber a new library queue started manually by the user while wake hydration ran.
            if (controllerState.isConnected && !controllerState.isFromCache && controllerState.queueTrackIds.isNotEmpty()) {
                return true
            }

            val activeTrackId = controllerState.currentTrackId
                ?: session.trackId
                ?: session.cachedTrack?.trackId
            val plan = QueueHydrationPlanner.planAroundActive(
                activeTrackId = activeTrackId,
                savedQueueIds = savedQueueIds,
                libraryTracks = tracks
            )

            if (!controllerState.isConnected || controllerState.queueTrackIds.isNotEmpty()) {
                controller.stitchQueueAroundCurrent(plan.beforeTracks, plan.afterTracks)
            } else {
                controller.prepareSessionIfIdle(tracks, session)
            }
            return plan.activeTrackFoundInLibrary
        }

        val activeTrackId = session.trackId ?: session.cachedTrack?.trackId
        return activeTrackId != null && tracks.any { it.id == activeTrackId }
    }

    private fun onPlaybackStateUpdated(uiState: PlaybackUiState) {
        val trackId = uiState.currentTrackId
        if (uiState.isPlaying || (!uiState.isFromCache && trackId != null)) {
            clearWakeInFlight()
        }
        if (trackId != currentMetaTrackId) {
            val cached = loadedCachedMeta
            if (uiState.isFromCache && cached != null && cached.trackId == trackId) {
                currentMetaTrackId = trackId
                currentAccentColor = cached.accentColor
                currentSecondaryAccentColor = cached.secondaryAccentColor
                currentCachedArtworkPath = cached.cachedArtworkPath
            } else {
                currentMetaTrackId = trackId
                currentAccentColor = null
                currentSecondaryAccentColor = null
                currentCachedArtworkPath = null
            }
        }

        val resolvedArtworkUri = uiState.artworkUri
            ?: currentCachedArtworkPath?.let { Uri.fromFile(File(it)).toString() }

        _state.update { current ->
            current.copy(
                isPrepared = trackId != null,
                isFromCache = uiState.isFromCache,
                isPlaying = uiState.isPlaying,
                hasTracks = uiState.queueTrackIds.isNotEmpty() || _libraryTracks.value.isNotEmpty() || trackId != null,
                hasAudioPermission = hasAudioPermission(),
                trackId = trackId,
                title = uiState.title,
                artist = uiState.artist,
                album = uiState.album,
                artworkUri = resolvedArtworkUri,
                cachedArtworkPath = currentCachedArtworkPath,
                contentUri = uiState.contentUri,
                accentColor = currentAccentColor,
                secondaryAccentColor = currentSecondaryAccentColor
            )
        }

        persistSessionIfNeeded(uiState)
        maybeCacheActiveLibraryTrack(uiState)
    }

    private fun persistSessionIfNeeded(uiState: PlaybackUiState) {
        val trackId = uiState.currentTrackId ?: return
        if (!savedSessionLoaded) return

        val shouldUpdateQueueIds = !uiState.isFromCache || uiState.queueTrackIds.size > 1
        val queueIdsToPersist = if (shouldUpdateQueueIds && uiState.queueTrackIds.isNotEmpty()) {
            lastKnownQueueIds = uiState.queueTrackIds
            uiState.queueTrackIds
        } else {
            lastKnownQueueIds
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val metadataChanged = trackId != lastSavedTrackId ||
            queueIdsToPersist != lastSavedQueueIds ||
            uiState.shuffleEnabled != lastSavedShuffle ||
            uiState.repeatMode != lastSavedRepeat
        val pausedTransition = lastSavedIsPlaying && !uiState.isPlaying
        val periodicDue = nowElapsed - lastSessionPersistElapsedMs >= SESSION_PERSIST_INTERVAL_MS

        lastSavedIsPlaying = uiState.isPlaying
        if (!metadataChanged && !pausedTransition && !periodicDue) return

        lastSavedTrackId = trackId
        lastSavedQueueIds = queueIdsToPersist
        lastSavedShuffle = uiState.shuffleEnabled
        lastSavedRepeat = uiState.repeatMode
        lastSessionPersistElapsedMs = nowElapsed

        val snapshotSession = SavedPlaybackSession(
            trackId = trackId,
            queueTrackIds = queueIdsToPersist,
            contextLabel = lastContextLabel,
            positionMs = uiState.positionMs.coerceAtLeast(0L),
            shuffleEnabled = uiState.shuffleEnabled,
            repeatMode = uiState.repeatMode,
            cachedTrack = null
        )
        scope.launch {
            preferencesRepository.savePlaybackSession(snapshotSession)
        }
    }

    private fun maybeCacheActiveLibraryTrack(uiState: PlaybackUiState) {
        val trackId = uiState.currentTrackId ?: return
        val contentUriStr = uiState.contentUri?.takeIf { it.isNotBlank() } ?: return
        if (uiState.isFromCache) return
        if (trackId == lastCacheRequestedTrackId) return

        lastCacheRequestedTrackId = trackId
        cacheTrackJob?.cancel()
        cacheTrackJob = scope.launch(Dispatchers.IO) {
            val contentUri = Uri.parse(contentUriStr)
            val artworkUri = uiState.artworkUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
            val (extension, sourceSizeBytes) = resolveExtensionAndSize(contentUri)

            val bitmap = ArtworkLoader.loadArtworkBitmap(
                context = appContext,
                contentUri = contentUri,
                artworkUri = artworkUri,
                sizePx = ARTWORK_CACHE_SIZE_PX
            )
            val accents = bitmap?.let { bmp ->
                withContext(Dispatchers.Default) {
                    extractPaletteAccents(bmp)
                }
            }

            if (isActive && accents != null) {
                withContext(Dispatchers.Main.immediate) {
                    if (isActive && _state.value.trackId == trackId) {
                        currentMetaTrackId = trackId
                        currentAccentColor = accents.first
                        currentSecondaryAccentColor = accents.second
                        _state.update { current ->
                            if (current.trackId == trackId) {
                                current.copy(
                                    accentColor = accents.first,
                                    secondaryAccentColor = accents.second
                                )
                            } else {
                                current
                            }
                        }
                    }
                }
            }

            if (!isActive) return@launch
            val cachedAudioFile = lastTrackCacheManager.cacheAudioStream(
                extension = extension,
                sourceSizeBytes = sourceSizeBytes,
                openInput = { runCatching { appContext.contentResolver.openInputStream(contentUri) }.getOrNull() },
                isCancelled = { !isActive }
            ) ?: return@launch

            if (!isActive) return@launch
            // Save artwork only after audio cache succeeds so audio and artwork never represent different tracks.
            val cachedArtworkPath = bitmap?.let { bmp ->
                compressJpegBytes(bmp)?.let(lastTrackCacheManager::saveArtworkBytes)?.absolutePath
            }
            if (!isActive) return@launch

            val libraryDuration = _libraryTracks.value.firstOrNull { it.id == trackId }?.durationMs
            val meta = CachedTrackMetadata(
                trackId = trackId,
                title = uiState.title,
                artist = uiState.artist,
                album = uiState.album,
                durationMs = (libraryDuration ?: uiState.durationMs).coerceAtLeast(0L),
                originalContentUri = contentUriStr,
                cachedAudioPath = cachedAudioFile.absolutePath,
                cachedArtworkPath = cachedArtworkPath,
                accentColor = accents?.first,
                secondaryAccentColor = accents?.second
            )
            preferencesRepository.saveCachedTrack(meta)

            withContext(Dispatchers.Main.immediate) {
                if (!isActive) return@withContext
                loadedCachedMeta = meta
                if (_state.value.trackId == trackId) {
                    currentMetaTrackId = trackId
                    currentCachedArtworkPath = cachedArtworkPath
                    _state.update { current ->
                        if (current.trackId == trackId) {
                            current.copy(
                                cachedArtworkPath = cachedArtworkPath,
                                accentColor = accents?.first ?: current.accentColor,
                                secondaryAccentColor = accents?.second ?: current.secondaryAccentColor
                            )
                        } else {
                            current
                        }
                    }
                }
            }
        }
    }

    private fun resolveExtensionAndSize(contentUri: Uri): Pair<String, Long?> {
        val mimeType = runCatching { appContext.contentResolver.getType(contentUri) }.getOrNull()
        val mimeExt = mimeType?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        var displayName: String? = null
        var sizeBytes: Long? = null

        runCatching {
            appContext.contentResolver.query(
                contentUri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx)
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx).takeIf { it > 0L }
                    }
                }
            }
        }

        val nameExt = displayName?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
        return (mimeExt ?: nameExt ?: "mp3") to sizeBytes
    }

    private fun extractPaletteAccents(bitmap: Bitmap): Pair<Int?, Int?> {
        val palette = Palette.from(bitmap).maximumColorCount(12).generate()
        val primary = palette.vibrantSwatch?.rgb
            ?: palette.lightVibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
        val secondary = palette.mutedSwatch?.rgb
            ?: palette.darkVibrantSwatch?.rgb
            ?: palette.darkMutedSwatch?.rgb
            ?: primary
        return primary to secondary
    }

    private fun compressJpegBytes(bitmap: Bitmap): ByteArray? = runCatching {
        ByteArrayOutputStream().use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, ARTWORK_JPEG_QUALITY, output)) {
                return null
            }
            output.toByteArray()
        }
    }.getOrNull()

    private fun resolveValidFile(path: String?): File? {
        if (path.isNullOrBlank()) return null
        return File(path).takeIf { it.isFile && it.canRead() && it.length() > 0L }
    }

    private fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun release() {
        clearWakeInFlight()
        wakeJob?.cancel()
        hydrationJob?.cancel()
        cacheTrackJob?.cancel()
        _playbackController?.release()
        _playbackController = null
        scope.cancel()
    }

    companion object {
        private const val CACHE_DIR_NAME = "last_track_cache"
        private const val DEFAULT_CONTEXT_LABEL = "Todas as músicas"
        private const val ARTWORK_CACHE_SIZE_PX = 512
        private const val ARTWORK_JPEG_QUALITY = 82
        private const val SESSION_PERSIST_INTERVAL_MS = 5_000L
        private const val WAKE_FADE_IN_MS = 2_500L
        private val HYDRATION_RETRY_DELAYS_MS = listOf(0L, 2_000L, 5_000L, 10_000L, 18_000L)
        private val WAKE_LIBRARY_RETRY_DELAYS_MS = listOf(0L, 1_500L, 3_000L, 5_000L)
    }
}
