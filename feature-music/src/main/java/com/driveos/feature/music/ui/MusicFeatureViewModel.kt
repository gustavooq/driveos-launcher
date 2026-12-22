package com.driveos.feature.music.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.driveos.core.telemetry.NativeMusicSnapshot
import com.driveos.feature.music.coordinator.MusicCoordinatorHost
import com.driveos.feature.music.coordinator.MusicFeatureCoordinator
import com.driveos.feature.music.data.LibraryLogic
import com.driveos.feature.music.model.AlbumGroup
import com.driveos.feature.music.model.AppScreen
import com.driveos.feature.music.model.ArtistGroup
import com.driveos.feature.music.model.FolderViewMode
import com.driveos.feature.music.model.LibraryDrillDown
import com.driveos.feature.music.model.LibraryTab
import com.driveos.feature.music.model.MusicFolder
import com.driveos.feature.music.model.MusicSettings
import com.driveos.feature.music.model.SavedPlaybackSession
import com.driveos.feature.music.model.SortOrder
import com.driveos.feature.music.model.Track
import com.driveos.feature.music.playback.PlaybackUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MusicUiState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = true,
    val currentScreen: AppScreen = AppScreen.LIBRARY,
    val libraryTab: LibraryTab = LibraryTab.SONGS,
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.TITLE,
    val drillDown: LibraryDrillDown? = null,
    val treePath: List<String> = emptyList(),
    val allRawTracks: List<Track> = emptyList(),
    val visibleTracks: List<Track> = emptyList(),
    val allDetectedFolders: List<MusicFolder> = emptyList(),
    val visibleFolders: List<MusicFolder> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val settings: MusicSettings = MusicSettings(),
    val playback: PlaybackUiState = PlaybackUiState(),
    val contextLabel: String = "Todas as músicas",
    val playerAccentColor: Int? = null
)

class MusicFeatureViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedCoordinator: MusicFeatureCoordinator? =
        (application as? MusicCoordinatorHost)?.musicCoordinator
    private val ownedCoordinator: MusicFeatureCoordinator? =
        if (sharedCoordinator == null) MusicFeatureCoordinator(application.applicationContext) else null
    private val coordinator: MusicFeatureCoordinator = sharedCoordinator ?: ownedCoordinator!!

    private val prefsRepo = coordinator.preferencesRepository
    private val audioRepo = coordinator.audioLibraryRepository

    private var latestPlayback: PlaybackUiState = PlaybackUiState()
    private var latestSnapshot: NativeMusicSnapshot = coordinator.state.value
    private var restoredSessionMeta: SavedPlaybackSession? = null
    private var hasUserSelectedContext: Boolean = false

    private val _uiState = MutableStateFlow(
        MusicUiState(
            hasPermission = latestSnapshot.hasAudioPermission,
            playback = MusicSessionUiResolver.mergeSnapshotFallback(latestPlayback, latestSnapshot, restoredSessionMeta),
            playerAccentColor = MusicSessionUiResolver.resolveAccentColor(latestPlayback, latestSnapshot)
        )
    )
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

    private var playbackCollectJob: Job? = null
    private var observeChangesJob: Job? = null
    private var routingJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepo.settingsFlow.collectLatest { settings ->
                _uiState.update { recompute(it.copy(settings = settings)) }
            }
        }
        viewModelScope.launch {
            prefsRepo.favoritesFlow.collectLatest { favs ->
                _uiState.update { recompute(it.copy(favoriteIds = favs)) }
            }
        }
        viewModelScope.launch {
            prefsRepo.sortOrderFlow.collectLatest { sort ->
                _uiState.update { recompute(it.copy(sortOrder = sort)) }
            }
        }
        viewModelScope.launch {
            coordinator.libraryTracks.collectLatest { tracks ->
                if (tracks.isNotEmpty() && tracks != _uiState.value.allRawTracks) {
                    _uiState.update { recompute(it.copy(allRawTracks = tracks, isLoading = false)) }
                }
            }
        }
        viewModelScope.launch {
            coordinator.state.collectLatest { snapshot ->
                latestSnapshot = snapshot
                val merged = MusicSessionUiResolver.mergeSnapshotFallback(latestPlayback, snapshot, restoredSessionMeta)
                val accent = MusicSessionUiResolver.resolveAccentColor(latestPlayback, snapshot)
                _uiState.update { current ->
                    current.copy(
                        playback = merged,
                        playerAccentColor = accent
                    )
                }
            }
        }
    }

    fun ensurePlaybackConnected() {
        if (playbackCollectJob?.isActive == true) return
        val controller = coordinator.playbackController
        latestPlayback = controller.state.value
        playbackCollectJob = viewModelScope.launch {
            controller.state.collectLatest { playback ->
                latestPlayback = playback
                val merged = MusicSessionUiResolver.mergeSnapshotFallback(playback, latestSnapshot, restoredSessionMeta)
                val accent = MusicSessionUiResolver.resolveAccentColor(playback, latestSnapshot)
                _uiState.update { current ->
                    current.copy(
                        playback = merged,
                        playerAccentColor = accent
                    )
                }
            }
        }
    }

    fun onPermissionStatus(granted: Boolean) {
        val wasGranted = _uiState.value.hasPermission
        _uiState.update { it.copy(hasPermission = granted) }
        if (granted) {
            startObservingMediaStore()
            if (!wasGranted || _uiState.value.allRawTracks.isEmpty()) {
                loadLibrary()
            }
        } else {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun refreshFoldersForSettings() {
        val granted = MusicPermissionHelper.hasAudioPermission(getApplication())
        onPermissionStatus(granted)
    }

    fun loadLibrary() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val tracks = coordinator.ensureLibraryLoaded()
            coordinator.updateLibraryTracks(tracks)
            _uiState.update { recompute(it.copy(allRawTracks = tracks, isLoading = false)) }
        }
    }

    private fun startObservingMediaStore() {
        if (observeChangesJob?.isActive == true) return
        observeChangesJob = viewModelScope.launch {
            audioRepo.observeAudioChanges().collectLatest {
                if (_uiState.value.hasPermission) {
                    val tracks = audioRepo.loadAllTracks()
                    coordinator.updateLibraryTracks(tracks)
                    _uiState.update { recompute(it.copy(allRawTracks = tracks, isLoading = false)) }
                }
            }
        }
    }

    fun applyEntryScreen(entryScreen: MusicEntryScreen) {
        routingJob?.cancel()
        when (entryScreen) {
            MusicEntryScreen.LIBRARY -> {
                _uiState.update { it.copy(currentScreen = AppScreen.LIBRARY) }
            }
            MusicEntryScreen.PLAYER -> {
                _uiState.update { it.copy(currentScreen = AppScreen.PLAYER) }
                routingJob = viewModelScope.launch {
                    restoreIdleSessionIfNeeded(routeToPlayerIfFound = false)
                }
            }
            MusicEntryScreen.AUTO -> {
                routingJob = viewModelScope.launch {
                    val hasActivePlayback = latestPlayback.isPlaying || latestPlayback.currentTrackId != null
                    if (hasActivePlayback) {
                        _uiState.update { it.copy(currentScreen = AppScreen.PLAYER) }
                        if (!hasUserSelectedContext) {
                            val saved = prefsRepo.getSavedSession()
                            applyRestoredSessionMeta(saved)
                        }
                        return@launch
                    }
                    val hasCached = latestSnapshot.isFromCache || latestSnapshot.trackId != null
                    if (hasCached) {
                        _uiState.update { it.copy(currentScreen = AppScreen.PLAYER) }
                    }
                    restoreIdleSessionIfNeeded(routeToPlayerIfFound = true)
                }
            }
        }
    }

    private fun applyRestoredSessionMeta(saved: SavedPlaybackSession) {
        restoredSessionMeta = saved
        val resolvedLabel = MusicSessionUiResolver.resolveRestoredContextLabel(
            currentLabel = _uiState.value.contextLabel,
            savedLabel = saved.contextLabel,
            hasUserSelectedContext = hasUserSelectedContext
        )
        coordinator.setContextLabel(resolvedLabel)
        _uiState.update { current ->
            current.copy(
                contextLabel = resolvedLabel,
                playback = MusicSessionUiResolver.mergeSnapshotFallback(latestPlayback, latestSnapshot, saved)
            )
        }
    }

    private suspend fun restoreIdleSessionIfNeeded(routeToPlayerIfFound: Boolean) {
        val saved = prefsRepo.getSavedSession()
        applyRestoredSessionMeta(saved)

        val hasActive = latestPlayback.isPlaying || latestPlayback.currentTrackId != null
        if (hasActive) {
            if (routeToPlayerIfFound) {
                _uiState.update { it.copy(currentScreen = AppScreen.PLAYER) }
            }
            return
        }

        val hasCached = latestSnapshot.isFromCache || latestSnapshot.trackId != null
        val tracks = if (_uiState.value.hasPermission) {
            coordinator.ensureLibraryLoaded().also { loaded ->
                _uiState.update { recompute(it.copy(allRawTracks = loaded, isLoading = false)) }
            }
        } else {
            emptyList()
        }

        val canRestoreFromLibrary = saved.trackId != null && tracks.any { it.id == saved.trackId }
        if (canRestoreFromLibrary) {
            val state = _uiState.value
            coordinator.playbackController.prepareSessionIfIdle(
                tracks = state.visibleTracks.ifEmpty { tracks },
                session = saved
            )
        }

        if (routeToPlayerIfFound) {
            val target = if (hasCached || canRestoreFromLibrary) AppScreen.PLAYER else AppScreen.LIBRARY
            _uiState.update { it.copy(currentScreen = target) }
        }
    }

    private fun recompute(state: MusicUiState): MusicUiState {
        val baseVisible = LibraryLogic.filterTracks(
            tracks = state.allRawTracks,
            settings = state.settings,
            query = "",
            favoritesOnly = false,
            favoriteIds = state.favoriteIds
        )
        val sortedVisible = LibraryLogic.sortTracks(baseVisible, state.sortOrder)
        return state.copy(
            visibleTracks = sortedVisible,
            allDetectedFolders = LibraryLogic.groupAllDetectedFolders(state.allRawTracks),
            visibleFolders = LibraryLogic.groupFolders(baseVisible),
            albums = LibraryLogic.groupAlbums(baseVisible),
            artists = LibraryLogic.groupArtists(baseVisible)
        )
    }

    // Navigation & Library UI actions
    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(currentScreen = screen) }
    }

    fun selectLibraryTab(tab: LibraryTab) {
        _uiState.update {
            it.copy(
                libraryTab = tab,
                drillDown = null,
                treePath = emptyList(),
                currentScreen = AppScreen.LIBRARY
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleSearch() {
        _uiState.update { current ->
            if (current.isSearchOpen) {
                current.copy(isSearchOpen = false, searchQuery = "")
            } else {
                current.copy(isSearchOpen = true, currentScreen = AppScreen.LIBRARY)
            }
        }
    }

    fun closeSearch() {
        _uiState.update { it.copy(isSearchOpen = false, searchQuery = "") }
    }

    fun cycleSortOrder() {
        val next = when (_uiState.value.sortOrder) {
            SortOrder.TITLE -> SortOrder.ARTIST
            SortOrder.ARTIST -> SortOrder.RECENT
            SortOrder.RECENT -> SortOrder.TITLE
        }
        viewModelScope.launch { prefsRepo.setSortOrder(next) }
    }

    fun openDrillDown(drillDown: LibraryDrillDown) {
        _uiState.update { it.copy(drillDown = drillDown) }
    }

    fun closeDrillDown() {
        _uiState.update { it.copy(drillDown = null) }
    }

    fun enterTreeSegment(segment: String) {
        _uiState.update { it.copy(treePath = it.treePath + segment) }
    }

    fun jumpToTreeDepth(depth: Int) {
        _uiState.update { current ->
            val clamped = depth.coerceIn(0, current.treePath.size)
            current.copy(treePath = current.treePath.take(clamped))
        }
    }

    // Playback actions routed through the shared coordinator
    fun playFromContext(tracks: List<Track>, startIndex: Int, contextLabel: String) {
        if (tracks.isEmpty()) return
        hasUserSelectedContext = true
        coordinator.setContextLabel(contextLabel)
        _uiState.update {
            it.copy(
                contextLabel = contextLabel,
                currentScreen = AppScreen.PLAYER
            )
        }
        coordinator.playbackController.playQueue(tracks, startIndex)
    }

    fun togglePlayPause() {
        coordinator.togglePlayPause()
    }

    fun skipNext() {
        coordinator.skipNext()
    }

    fun skipPrevious() {
        coordinator.skipPrevious()
    }

    fun skipToNextFolder() {
        val current = _uiState.value
        val next = MusicSessionUiResolver.resolveAdjacentFolder(
            currentTrackId = current.playback.currentTrackId,
            visibleTracks = current.visibleTracks,
            visibleFolders = current.visibleFolders,
            step = 1
        ) ?: return
        playFromContext(next.second, 0, "Pasta: ${next.first.name}")
    }

    fun skipToPreviousFolder() {
        val current = _uiState.value
        val prev = MusicSessionUiResolver.resolveAdjacentFolder(
            currentTrackId = current.playback.currentTrackId,
            visibleTracks = current.visibleTracks,
            visibleFolders = current.visibleFolders,
            step = -1
        ) ?: return
        playFromContext(prev.second, 0, "Pasta: ${prev.first.name}")
    }

    fun seekTo(positionMs: Long) {
        coordinator.playbackController.seekTo(positionMs)
    }

    fun toggleShuffle() {
        coordinator.playbackController.setShuffle(!_uiState.value.playback.shuffleEnabled)
    }

    fun cycleRepeatMode() {
        coordinator.playbackController.setRepeatMode(_uiState.value.playback.repeatMode.next())
    }

    fun jumpToQueueIndex(index: Int) {
        if (latestPlayback.queueTrackIds.isNotEmpty()) {
            coordinator.playbackController.jumpToQueueIndex(index)
            return
        }
        val fallbackQueue = tracksForQueue(_uiState.value.playback.queueTrackIds)
        if (fallbackQueue.isNotEmpty() && index in fallbackQueue.indices) {
            playFromContext(fallbackQueue, index, _uiState.value.contextLabel)
        }
    }

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch { prefsRepo.toggleFavorite(trackId) }
    }

    // Settings actions persisted in shared DataStore
    fun setAutoPlayOnWake(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoPlayOnWake(enabled) }
    }

    fun setIgnoreShortAudio45s(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setIgnoreShortAudio45s(enabled) }
    }

    fun setFolderViewMode(mode: FolderViewMode) {
        viewModelScope.launch { prefsRepo.setFolderViewMode(mode) }
        _uiState.update { it.copy(treePath = emptyList(), drillDown = null) }
    }

    fun hideFolder(path: String) {
        viewModelScope.launch { prefsRepo.hideFolder(path) }
    }

    fun restoreFolder(path: String) {
        viewModelScope.launch { prefsRepo.restoreFolder(path) }
    }

    fun setAlbumGradientInPlayer(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAlbumGradientInPlayer(enabled) }
    }

    fun setKeepScreenOnInPlayer(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setKeepScreenOnInPlayer(enabled) }
    }

    fun tracksForQueue(queueIds: List<Long>): List<Track> {
        val byId = _uiState.value.allRawTracks.associateBy { it.id }
        return queueIds.mapNotNull { byId[it] }
    }

    override fun onCleared() {
        routingJob?.cancel()
        playbackCollectJob?.cancel()
        observeChangesJob?.cancel()
        ownedCoordinator?.release()
        super.onCleared()
    }
}

internal object MusicSessionUiResolver {
    fun resolveRestoredContextLabel(
        currentLabel: String,
        savedLabel: String,
        hasUserSelectedContext: Boolean
    ): String {
        if (hasUserSelectedContext) return currentLabel
        return savedLabel.ifBlank { currentLabel }
    }

    fun mergeSnapshotFallback(
        playback: PlaybackUiState,
        snapshot: NativeMusicSnapshot,
        savedSession: SavedPlaybackSession? = null
    ): PlaybackUiState {
        if (playback.currentTrackId != null) {
            val trackId = playback.currentTrackId
            val artwork = if (
                playback.artworkUri.isNullOrBlank() &&
                !snapshot.artworkUri.isNullOrBlank() &&
                snapshot.trackId == trackId
            ) {
                snapshot.artworkUri
            } else {
                playback.artworkUri
            }
            val duration = if (playback.durationMs <= 0L) {
                savedSession?.cachedTrack?.takeIf { it.trackId == trackId }?.durationMs ?: 0L
            } else {
                playback.durationMs
            }
            val queueIds = if (playback.queueTrackIds.isEmpty() && savedSession?.trackId == trackId) {
                savedSession.queueTrackIds
            } else {
                playback.queueTrackIds
            }
            val queueIndex = if (playback.currentQueueIndex < 0 && queueIds.isNotEmpty()) {
                queueIds.indexOf(trackId)
            } else {
                playback.currentQueueIndex
            }
            return playback.copy(
                artworkUri = artwork,
                durationMs = duration,
                queueTrackIds = queueIds,
                currentQueueIndex = queueIndex
            )
        }
        val trackId = snapshot.trackId ?: return playback
        val matchingSaved = savedSession?.takeIf { it.trackId == trackId || it.cachedTrack?.trackId == trackId }
        val fallbackDuration = matchingSaved?.cachedTrack?.takeIf { it.trackId == trackId }?.durationMs ?: 0L
        val fallbackQueue = matchingSaved?.queueTrackIds.orEmpty()
        return playback.copy(
            isFromCache = snapshot.isFromCache,
            currentTrackId = trackId,
            title = snapshot.title,
            artist = snapshot.artist,
            album = snapshot.album,
            contentUri = snapshot.contentUri,
            artworkUri = snapshot.artworkUri,
            isPlaying = snapshot.isPlaying,
            positionMs = matchingSaved?.takeIf { it.trackId == trackId }?.positionMs?.coerceAtLeast(0L) ?: 0L,
            durationMs = fallbackDuration,
            shuffleEnabled = matchingSaved?.shuffleEnabled ?: playback.shuffleEnabled,
            repeatMode = matchingSaved?.repeatMode ?: playback.repeatMode,
            queueTrackIds = fallbackQueue,
            currentQueueIndex = fallbackQueue.indexOf(trackId)
        )
    }

    fun resolveAdjacentFolder(
        currentTrackId: Long?,
        visibleTracks: List<Track>,
        visibleFolders: List<MusicFolder>,
        step: Int
    ): Pair<MusicFolder, List<Track>>? {
        if (visibleFolders.isEmpty()) return null
        val currentFolderPath = visibleTracks.firstOrNull { it.id == currentTrackId }?.folderPath
        val currentIdx = visibleFolders.indexOfFirst { it.path == currentFolderPath }
        val targetIdx = if (currentIdx >= 0) {
            Math.floorMod(currentIdx + step, visibleFolders.size)
        } else if (step >= 0) {
            0
        } else {
            visibleFolders.lastIndex
        }
        val targetFolder = visibleFolders[targetIdx]
        val folderTracks = visibleTracks.filter { it.folderPath == targetFolder.path }
        return if (folderTracks.isEmpty()) null else targetFolder to folderTracks
    }

    fun resolveAccentColor(
        playback: PlaybackUiState,
        snapshot: NativeMusicSnapshot
    ): Int? {
        val snapId = snapshot.trackId ?: return null
        return if (playback.currentTrackId == null || playback.currentTrackId == snapId) {
            snapshot.accentColor
        } else {
            null
        }
    }
}
