package com.driveos.launcher.service.media

import com.driveos.core.telemetry.NativeMusicController
import com.driveos.core.telemetry.NativeMusicSnapshot
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.service.NotificationBridge
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

object UnifiedMediaResolver {

    fun resolve(
        native: NativeMusicSnapshot,
        externalSession: MediaState,
        notifFallback: MediaState?,
        radio: MediaState?,
        lastSourceKey: String?,
        defaultSourceKey: String,
        ownPackageName: String
    ): MediaState {
        val safeExternal = externalSession.takeIf {
            it.isActive && it.packageName != ownPackageName
        }
        val safeNotif = notifFallback?.takeIf {
            it.isActive && it.packageName != ownPackageName
        }
        val safeRadio = radio?.takeIf {
            it.isActive && it.packageName != ownPackageName
        }

        val nativeHasContent = native.isPlaying ||
            native.isPrepared ||
            native.isFromCache ||
            native.title.isNotBlank() ||
            native.artist.isNotBlank() ||
            native.cachedArtworkPath != null ||
            native.artworkUri != null

        val nativeMedia = if (nativeHasContent) {
            MediaState(
                isActive = true,
                isPlaying = native.isPlaying,
                title = native.title.ifBlank { if (native.isPlaying) "Reproduzindo mídia" else "Música" },
                artist = native.artist,
                albumArt = null,
                albumArtUri = native.artworkUri,
                cachedArtworkPath = native.cachedArtworkPath,
                packageName = LauncherSettings.NATIVE_MUSIC_TOKEN,
                accentColor = native.accentColor,
                secondaryAccentColor = native.secondaryAccentColor,
                sourceLabel = "Música",
                isFromNotificationFallback = false
            )
        } else {
            null
        }

        val safeLastKey = lastSourceKey?.takeIf { it.isNotBlank() && it != ownPackageName }
        val safeDefaultKey = defaultSourceKey.takeIf { it.isNotBlank() && it != ownPackageName }

        // Real playback sources (active MediaSession or native DriveOS player) ALWAYS outrank
        // notification/radio fallbacks so a stray notification can never hijack active playback.
        val realPlayingCandidates = listOfNotNull(
            safeExternal?.takeIf { it.isPlaying },
            nativeMedia?.takeIf { it.isPlaying }
        )
        if (realPlayingCandidates.isNotEmpty()) {
            return safeLastKey?.let { key -> realPlayingCandidates.firstOrNull { it.packageName == key } }
                ?: realPlayingCandidates.first()
        }

        val fallbackPlayingCandidates = listOfNotNull(
            safeNotif?.takeIf { it.isPlaying },
            safeRadio?.takeIf { it.isPlaying }
        )
        if (fallbackPlayingCandidates.isNotEmpty()) {
            return safeLastKey?.let { key -> fallbackPlayingCandidates.firstOrNull { it.packageName == key } }
                ?: fallbackPlayingCandidates.first()
        }

        val activeCandidates = listOfNotNull(
            nativeMedia,
            safeExternal,
            safeNotif,
            safeRadio
        )
        if (activeCandidates.isNotEmpty()) {
            return safeLastKey?.let { key -> activeCandidates.firstOrNull { it.packageName == key } }
                ?: safeDefaultKey?.let { key -> activeCandidates.firstOrNull { it.packageName == key } }
                ?: activeCandidates.first()
        }

        val normalizedDefault = defaultSourceKey
            .takeIf { it.isNotBlank() && it != ownPackageName }
            ?: LauncherSettings.NATIVE_MUSIC_TOKEN
        return MediaState(
            isActive = false,
            isPlaying = false,
            packageName = normalizedDefault,
            sourceLabel = if (normalizedDefault == LauncherSettings.NATIVE_MUSIC_TOKEN) "Música" else null
        )
    }
}

class UnifiedMediaRepository(
    private val nativeController: NativeMusicController,
    private val externalSessionFlow: StateFlow<MediaState>,
    private val notificationFallbackFlow: StateFlow<MediaState?>,
    private val radioMediaFlow: StateFlow<MediaState?>,
    private val lastSourceKeyFlow: StateFlow<String?>,
    private val defaultSourceKeyFlow: StateFlow<String>,
    private val ownPackageName: String,
    private val externalTogglePlayPause: (preferFallback: Boolean) -> Unit,
    private val externalSkipNext: (preferFallback: Boolean) -> Unit,
    private val externalSkipPrevious: (preferFallback: Boolean) -> Unit,
    private val onStart: () -> Unit = {},
    private val onStop: () -> Unit = {},
    private val onRelease: () -> Unit = {},
    private val onActiveSourceKeyChanged: (String) -> Unit = {},
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) {

    constructor(
        nativeController: NativeMusicController,
        mediaSessionController: MediaSessionController,
        lastSourceKeyFlow: StateFlow<String?>,
        defaultSourceKeyFlow: StateFlow<String>,
        ownPackageName: String,
        onActiveSourceKeyChanged: (String) -> Unit = {},
        scopeForMapping: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    ) : this(
        nativeController = nativeController,
        externalSessionFlow = mediaSessionController.sessionMediaState,
        notificationFallbackFlow = NotificationBridge.notificationMedia
            .map { fallback ->
                fallback?.takeIf { it.packageName != ownPackageName }?.let {
                    MediaState(
                        isActive = true,
                        isPlaying = it.isPlaying,
                        title = it.title,
                        artist = it.artist,
                        albumArt = it.albumArt,
                        packageName = it.packageName,
                        sourceLabel = it.sourceLabel,
                        isFromNotificationFallback = true
                    )
                }
            }
            .stateIn(scopeForMapping, SharingStarted.Eagerly, null),
        radioMediaFlow = mediaSessionController.radioMediaState,
        lastSourceKeyFlow = lastSourceKeyFlow,
        defaultSourceKeyFlow = defaultSourceKeyFlow,
        ownPackageName = ownPackageName,
        externalTogglePlayPause = { preferFallback ->
            mediaSessionController.togglePlayPause(
                fallback = NotificationBridge.notificationMedia.value?.takeIf { it.packageName != ownPackageName },
                preferFallback = preferFallback
            )
        },
        externalSkipNext = { preferFallback ->
            mediaSessionController.skipToNext(
                fallback = NotificationBridge.notificationMedia.value?.takeIf { it.packageName != ownPackageName },
                preferFallback = preferFallback
            )
        },
        externalSkipPrevious = { preferFallback ->
            mediaSessionController.skipToPrevious(
                fallback = NotificationBridge.notificationMedia.value?.takeIf { it.packageName != ownPackageName },
                preferFallback = preferFallback
            )
        },
        onStart = { mediaSessionController.start() },
        onStop = { mediaSessionController.stop() },
        onRelease = {
            mediaSessionController.release()
            scopeForMapping.cancel()
        },
        onActiveSourceKeyChanged = onActiveSourceKeyChanged
    )

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var observeJob: Job? = null
    private var lastReportedSourceKey: String? = null

    private val _mediaState = MutableStateFlow(resolveCurrent())
    val mediaState: StateFlow<MediaState> = _mediaState.asStateFlow()

    fun start() {
        if (observeJob != null) return
        onStart()
        _mediaState.value = resolveCurrent()
        observeJob = scope.launch {
            combine(
                combine(
                    nativeController.state,
                    externalSessionFlow,
                    notificationFallbackFlow
                ) { native, external, notif -> Triple(native, external, notif) },
                combine(
                    radioMediaFlow,
                    lastSourceKeyFlow,
                    defaultSourceKeyFlow
                ) { radio, lastKey, defaultKey -> Triple(radio, lastKey, defaultKey) }
            ) { (native, external, notif), (radio, lastKey, defaultKey) ->
                val resolved = UnifiedMediaResolver.resolve(
                    native = native,
                    externalSession = external,
                    notifFallback = notif,
                    radio = radio,
                    lastSourceKey = lastKey,
                    defaultSourceKey = defaultKey,
                    ownPackageName = ownPackageName
                )
                val externalDefault = defaultKey
                    .takeUnless { it == LauncherSettings.NATIVE_MUSIC_TOKEN || it == ownPackageName }
                NotificationBridge.preferredMusicPackage = externalDefault
                resolved
            }.collect { resolved ->
                _mediaState.value = resolved
                val key = resolved.packageName
                // Never persist a notification fallback as lastMediaPackage so stray
                // notifications cannot hijack future source resolution or tap-to-open.
                if (resolved.isActive &&
                    !resolved.isFromNotificationFallback &&
                    !key.isNullOrBlank() &&
                    key != ownPackageName &&
                    key != lastReportedSourceKey
                ) {
                    lastReportedSourceKey = key
                    onActiveSourceKeyChanged(key)
                }
            }
        }
    }

    fun stop() {
        observeJob?.cancel()
        observeJob = null
        onStop()
    }

    fun release() {
        stop()
        onRelease()
        scope.cancel()
    }

    fun isNativeMediaActiveOrDefault(): Boolean {
        val current = _mediaState.value
        val currentPkg = current.packageName
        return currentPkg == LauncherSettings.NATIVE_MUSIC_TOKEN ||
            (!current.isActive && currentPkg.isNullOrBlank() && defaultSourceKeyFlow.value == LauncherSettings.NATIVE_MUSIC_TOKEN)
    }

    fun togglePlayPause() {
        if (isNativeMediaActiveOrDefault()) {
            nativeController.togglePlayPause()
        } else {
            externalTogglePlayPause(_mediaState.value.isFromNotificationFallback)
        }
    }

    fun skipNext() {
        if (isNativeMediaActiveOrDefault()) {
            nativeController.skipNext()
        } else {
            externalSkipNext(_mediaState.value.isFromNotificationFallback)
        }
    }

    fun skipPrevious() {
        if (isNativeMediaActiveOrDefault()) {
            nativeController.skipPrevious()
        } else {
            externalSkipPrevious(_mediaState.value.isFromNotificationFallback)
        }
    }

    private fun resolveCurrent(): MediaState = UnifiedMediaResolver.resolve(
        native = nativeController.state.value,
        externalSession = externalSessionFlow.value,
        notifFallback = notificationFallbackFlow.value,
        radio = radioMediaFlow.value,
        lastSourceKey = lastSourceKeyFlow.value,
        defaultSourceKey = defaultSourceKeyFlow.value,
        ownPackageName = ownPackageName
    )
}
