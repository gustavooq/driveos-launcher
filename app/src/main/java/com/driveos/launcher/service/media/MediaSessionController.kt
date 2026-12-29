package com.driveos.launcher.service.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.session.MediaControllerCompat
import android.view.KeyEvent
import androidx.palette.graphics.Palette
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.service.CarNotificationListener
import com.driveos.launcher.service.NotificationBridge
import com.driveos.launcher.service.NotificationMediaFallback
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
import kotlinx.coroutines.withContext

class MediaSessionController(
    private val context: Context,
    private val preferredPackageProvider: () -> String?,
    private val onActivePackageChanged: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerComponent = ComponentName(context, CarNotificationListener::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val radioReceiver = HeadUnitRadioReceiver(context)

    private val _sessionMediaState = MutableStateFlow(MediaState())
    val sessionMediaState: StateFlow<MediaState> = _sessionMediaState.asStateFlow()

    val radioMediaState: StateFlow<MediaState?> = radioReceiver.radioState

    private var activeController: MediaController? = null
    private var lastArtHash: Int = 0
    private var lastAccentColor: Int? = null
    private var lastSecondaryAccentColor: Int? = null
    private var paletteJob: Job? = null
    private var registered = false

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            updateFromControllers(controllers.orEmpty())
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushState(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushState(activeController)
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    fun start() {
        radioReceiver.start()
        if (registered) return
        if (!NotificationBridge.hasNotificationAccess(context)) {
            _sessionMediaState.value = MediaState()
            return
        }
        runCatching {
            mediaSessionManager.addOnActiveSessionsChangedListener(
                sessionsChangedListener,
                listenerComponent,
                mainHandler
            )
            registered = true
            refreshSessions()
        }.onFailure {
            registered = false
            _sessionMediaState.value = MediaState()
        }
    }

    fun stop() {
        radioReceiver.stop()
        if (registered) {
            runCatching {
                mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            }
            registered = false
        }
        detachController()
    }

    fun release() {
        stop()
        paletteJob?.cancel()
        scope.cancel()
    }

    fun refreshSessions() {
        if (!NotificationBridge.hasNotificationAccess(context)) {
            detachController()
            _sessionMediaState.value = MediaState()
            return
        }
        val controllers = runCatching {
            mediaSessionManager.getActiveSessions(listenerComponent)
        }.getOrElse { emptyList() }
        updateFromControllers(controllers)
    }

    fun togglePlayPause(
        fallback: NotificationMediaFallback? = null,
        preferFallback: Boolean = false
    ) {
        if (preferFallback && fallback != null) {
            if (fallback.playPauseIntent != null && runCatching { fallback.playPauseIntent.send() }.isSuccess) {
                return
            }
            sendMediaKey(fallback.packageName, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            return
        }
        val controller = activeController
        if (controller != null && _sessionMediaState.value.isActive) {
            val state = controller.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
            return
        }
        if (fallback != null) {
            if (fallback.playPauseIntent != null && runCatching { fallback.playPauseIntent.send() }.isSuccess) {
                return
            }
            sendMediaKey(fallback.packageName, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            return
        }
        sendMediaKey(preferredPackageProvider(), KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun skipToNext(
        fallback: NotificationMediaFallback? = null,
        preferFallback: Boolean = false
    ) {
        if (preferFallback && fallback != null) {
            if (fallback.nextIntent != null && runCatching { fallback.nextIntent.send() }.isSuccess) {
                return
            }
            sendMediaKey(fallback.packageName, KeyEvent.KEYCODE_MEDIA_NEXT)
            return
        }
        val controller = activeController
        if (controller != null && _sessionMediaState.value.isActive) {
            controller.transportControls.skipToNext()
            return
        }
        if (fallback != null) {
            if (fallback.nextIntent != null && runCatching { fallback.nextIntent.send() }.isSuccess) {
                return
            }
            sendMediaKey(fallback.packageName, KeyEvent.KEYCODE_MEDIA_NEXT)
            return
        }
        sendMediaKey(preferredPackageProvider(), KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun skipToPrevious(
        fallback: NotificationMediaFallback? = null,
        preferFallback: Boolean = false
    ) {
        if (preferFallback && fallback != null) {
            if (fallback.prevIntent != null && runCatching { fallback.prevIntent.send() }.isSuccess) {
                return
            }
            sendMediaKey(fallback.packageName, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            return
        }
        val controller = activeController
        if (controller != null && _sessionMediaState.value.isActive) {
            controller.transportControls.skipToPrevious()
            return
        }
        if (fallback != null) {
            if (fallback.prevIntent != null && runCatching { fallback.prevIntent.send() }.isSuccess) {
                return
            }
            sendMediaKey(fallback.packageName, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            return
        }
        sendMediaKey(preferredPackageProvider(), KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    fun playIdleApp(packageName: String, onFallbackOpenApp: (String) -> Unit) {
        if (packageName == LauncherSettings.NATIVE_MUSIC_TOKEN || packageName == context.packageName) {
            return
        }
        scope.launch {
            val started = tryResumeViaMediaBrowser(packageName)
            if (!started) {
                sendMediaKey(packageName, KeyEvent.KEYCODE_MEDIA_PLAY)
            }
            delay(2000L)
            refreshSessions()
            if (!_sessionMediaState.value.isPlaying &&
                NotificationBridge.notificationMedia.value?.isPlaying != true
            ) {
                onFallbackOpenApp(packageName)
            }
        }
    }

    private suspend fun tryResumeViaMediaBrowser(packageName: String): Boolean {
        val intent = Intent("android.media.browse.MediaBrowserService").setPackage(packageName)
        val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentServices(intent, 0)
        }
        val serviceInfo = services.firstOrNull()?.serviceInfo ?: return false
        val serviceComponent = ComponentName(serviceInfo.packageName, serviceInfo.name)

        return kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            var browser: MediaBrowserCompat? = null
            var finished = false
            val finish: (Boolean) -> Unit = { result ->
                if (!finished) {
                    finished = true
                    runCatching { browser?.disconnect() }
                    if (cont.isActive) cont.resumeWith(Result.success(result))
                }
            }

            val callback = object : MediaBrowserCompat.ConnectionCallback() {
                override fun onConnected() {
                    val token = browser?.sessionToken
                    if (token != null) {
                        runCatching {
                            val compat = MediaControllerCompat(context, token)
                            compat.transportControls.play()
                            finish(true)
                        }.onFailure { finish(false) }
                    } else {
                        finish(false)
                    }
                }

                override fun onConnectionFailed() = finish(false)
                override fun onConnectionSuspended() = finish(false)
            }

            runCatching {
                browser = MediaBrowserCompat(context, serviceComponent, callback, null)
                browser?.connect()
            }.onFailure { finish(false) }

            mainHandler.postDelayed({ finish(false) }, 1200L)
            cont.invokeOnCancellation { runCatching { browser?.disconnect() } }
        }
    }

    private fun sendMediaKey(packageName: String?, keyCode: Int) {
        if (packageName == LauncherSettings.NATIVE_MUSIC_TOKEN || packageName == context.packageName) {
            return
        }
        runCatching {
            val down = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
            val up = KeyEvent(KeyEvent.ACTION_UP, keyCode)
            listOf(down, up).forEach { event ->
                val intent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                    if (!packageName.isNullOrBlank()) setPackage(packageName)
                    putExtra(Intent.EXTRA_KEY_EVENT, event)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    private fun updateFromControllers(controllers: List<MediaController>) {
        // Explicitly exclude our own app's Media3 session so native Music never echoes as external
        val externalControllers = controllers.filter { it.packageName != context.packageName }
        val preferredPkg = preferredPackageProvider()
        val preferred = externalControllers.firstOrNull {
            it.packageName == preferredPkg &&
                it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: externalControllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: externalControllers.firstOrNull {
            it.packageName == preferredPkg && it.metadata != null
        } ?: externalControllers.firstOrNull {
            it.metadata != null
        } ?: externalControllers.firstOrNull()

        if (preferred?.sessionToken != activeController?.sessionToken) {
            detachController()
            activeController = preferred
            preferred?.registerCallback(controllerCallback, mainHandler)
        }
        pushState(preferred)
    }

    private fun detachController() {
        activeController?.let {
            runCatching { it.unregisterCallback(controllerCallback) }
        }
        activeController = null
    }

    private fun pushState(controller: MediaController?) {
        if (controller == null) {
            paletteJob?.cancel()
            paletteJob = null
            lastArtHash = 0
            lastAccentColor = null
            lastSecondaryAccentColor = null
            _sessionMediaState.value = MediaState()
            return
        }

        val metadata = controller.metadata
        val playback = controller.playbackState
        val isPlaying = playback?.state == PlaybackState.STATE_PLAYING ||
            playback?.state == PlaybackState.STATE_BUFFERING
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val bitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val artUri = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
        val pkg = controller.packageName

        if (isPlaying && pkg.isNotBlank() && pkg != context.packageName) {
            onActivePackageChanged(pkg)
        }

        val artHash = bitmap?.let { System.identityHashCode(it) xor it.generationId } ?: 0
        if (bitmap == null) {
            paletteJob?.cancel()
            paletteJob = null
            lastArtHash = 0
            lastAccentColor = null
            lastSecondaryAccentColor = null
        }

        _sessionMediaState.value = MediaState(
            isActive = title.isNotBlank() || isPlaying || bitmap != null || artUri != null,
            isPlaying = isPlaying,
            title = title.ifBlank { "Reproduzindo mídia" },
            artist = artist,
            albumArt = bitmap,
            albumArtUri = artUri,
            packageName = pkg,
            accentColor = lastAccentColor,
            secondaryAccentColor = lastSecondaryAccentColor
        )

        if (bitmap != null && artHash != lastArtHash) {
            lastArtHash = artHash
            extractAccentColors(bitmap, artHash)
        }
    }

    private fun extractAccentColors(bitmap: Bitmap, artHash: Int) {
        paletteJob?.cancel()
        paletteJob = scope.launch {
            val (primary, secondary) = withContext(Dispatchers.Default) {
                runCatching {
                    val maxDim = 160
                    val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                        val ratio = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)
                        Bitmap.createScaledBitmap(
                            bitmap,
                            (bitmap.width * ratio).toInt().coerceAtLeast(1),
                            (bitmap.height * ratio).toInt().coerceAtLeast(1),
                            true
                        )
                    } else {
                        bitmap
                    }
                    val palette = Palette.from(scaled).generate()
                    if (scaled !== bitmap) {
                        scaled.recycle()
                    }
                    val c1 = palette.vibrantSwatch?.rgb
                        ?: palette.lightVibrantSwatch?.rgb
                        ?: palette.dominantSwatch?.rgb
                        ?: palette.mutedSwatch?.rgb
                    val c2 = palette.darkVibrantSwatch?.rgb
                        ?: palette.darkMutedSwatch?.rgb
                        ?: palette.mutedSwatch?.rgb
                        ?: c1
                    c1 to c2
                }.getOrElse { null to null }
            }
            if (artHash != lastArtHash) return@launch
            lastAccentColor = primary
            lastSecondaryAccentColor = secondary
            _sessionMediaState.value = _sessionMediaState.value.copy(
                accentColor = primary,
                secondaryAccentColor = secondary
            )
        }
    }
}
