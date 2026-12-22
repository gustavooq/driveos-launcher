package com.driveos.launcher.service

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.NavigationState
import com.driveos.launcher.data.model.NotificationDiagnosticEntry
import com.driveos.launcher.service.navigation.GoogleMapsParser
import com.driveos.launcher.service.navigation.NavigationNotificationParser
import com.driveos.launcher.service.navigation.WazeParser
import com.driveos.launcher.service.navigation.extractLargeIconBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NotificationMediaFallback(
    val packageName: String,
    val title: String,
    val artist: String,
    val albumArt: Bitmap?,
    val isPlaying: Boolean,
    val playPauseIntent: PendingIntent? = null,
    val prevIntent: PendingIntent? = null,
    val nextIntent: PendingIntent? = null,
    val contentIntent: PendingIntent? = null
)

object NotificationBridge {
    private val _activeNavigation = MutableStateFlow<NavigationState.Active?>(null)
    val activeNavigation: StateFlow<NavigationState.Active?> = _activeNavigation.asStateFlow()

    private val _notificationMedia = MutableStateFlow<NotificationMediaFallback?>(null)
    val notificationMedia: StateFlow<NotificationMediaFallback?> = _notificationMedia.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _diagnosticLogs = MutableStateFlow<List<NotificationDiagnosticEntry>>(emptyList())
    val diagnosticLogs: StateFlow<List<NotificationDiagnosticEntry>> = _diagnosticLogs.asStateFlow()

    @Volatile
    var preferredMusicPackage: String? = null

    fun updateNavigation(state: NavigationState.Active?) {
        _activeNavigation.value = state
    }

    fun clearNavigationIfSource(packageName: String) {
        if (_activeNavigation.value?.sourcePackage == packageName) {
            _activeNavigation.value = null
        }
    }

    fun updateNotificationMedia(state: NotificationMediaFallback?) {
        _notificationMedia.value = state
    }

    fun clearNotificationMediaIfSource(packageName: String) {
        if (_notificationMedia.value?.packageName == packageName) {
            _notificationMedia.value = null
        }
    }

    fun setConnected(connected: Boolean) {
        _isConnected.value = connected
    }

    fun recordDiagnostic(entry: NotificationDiagnosticEntry) {
        val current = _diagnosticLogs.value
        _diagnosticLogs.value = (listOf(entry) + current).take(40)
    }

    fun clearDiagnostics() {
        _diagnosticLogs.value = emptyList()
    }

    fun hasNotificationAccess(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val target = ComponentName(context, CarNotificationListener::class.java).flattenToString()
        return flat.split(":").any { it.equals(target, ignoreCase = true) }
    }
}

class CarNotificationListener : NotificationListenerService() {

    private val parsers: List<NavigationNotificationParser> = listOf(
        GoogleMapsParser(),
        WazeParser()
    )

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val mediaKeywords = listOf(
        "radio", "fm", "music", "audio", "player", "media", "syu", "tw", "xyauto", "microntek"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = WeakReference(this)
        NotificationBridge.setConnected(true)
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        NotificationBridge.setConnected(false)
        NotificationBridge.updateNavigation(null)
        NotificationBridge.updateNotificationMedia(null)
        super.onListenerDisconnected()
    }

    private fun refreshActiveNotifications() {
        runCatching {
            activeNotifications?.forEach { processNotification(it) }
        }
    }

    companion object {
        @Volatile
        private var activeInstance: WeakReference<CarNotificationListener>? = null

        fun requestRebindIfNeeded(context: Context) {
            if (NotificationBridge.hasNotificationAccess(context) && !NotificationBridge.isConnected.value) {
                runCatching {
                    NotificationListenerService.requestRebind(
                        ComponentName(context, CarNotificationListener::class.java)
                    )
                }
            }
        }

        fun refreshActiveIfConnected() {
            if (NotificationBridge.activeNavigation.value == null) {
                activeInstance?.get()?.refreshActiveNotifications()
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        processNotification(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName
        if (pkg == packageName) return
        if (pkg == LauncherSettings.MAPS_PACKAGE || pkg == LauncherSettings.WAZE_PACKAGE) {
            NotificationBridge.clearNavigationIfSource(pkg)
        }
        NotificationBridge.clearNotificationMediaIfSource(pkg)
    }

    private fun processNotification(sbn: StatusBarNotification) {
        // Never process or echo our own notifications (e.g. native MusicPlaybackService)
        if (sbn.packageName == packageName) return

        recordIfInteresting(sbn)

        val parser = parsers.firstOrNull { it.canParse(sbn) }
        if (parser != null) {
            val parsed = parser.parse(this, sbn)
            if (parsed != null) {
                NotificationBridge.updateNavigation(parsed)
            }
            return
        }

        if (isMediaOrRadioNotification(sbn)) {
            extractMediaFallback(sbn)?.let { fallback ->
                val current = NotificationBridge.notificationMedia.value
                val preferred = NotificationBridge.preferredMusicPackage
                // Prioritize the user's selected external player if present
                if (current == null ||
                    fallback.packageName == preferred ||
                    current.packageName != preferred ||
                    fallback.isPlaying
                ) {
                    NotificationBridge.updateNotificationMedia(fallback)
                }
            }
        }
    }

    private fun isMediaOrRadioNotification(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName ?: return false
        if (pkg == packageName || pkg == LauncherSettings.MAPS_PACKAGE || pkg == LauncherSettings.WAZE_PACKAGE) {
            return false
        }
        val notification = sbn.notification ?: return false
        if (pkg == NotificationBridge.preferredMusicPackage) return true
        if (notification.category == Notification.CATEGORY_TRANSPORT) return true
        if (notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) return true
        val lower = pkg.lowercase()
        return sbn.isOngoing && mediaKeywords.any { lower.contains(it) }
    }

    private fun extractMediaFallback(sbn: StatusBarNotification): NotificationMediaFallback? {
        val notification = sbn.notification ?: return null
        val extras = notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val artist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
            ?: ""
        if (title.isBlank() && artist.isBlank()) return null

        val art = extractLargeIconBitmap(this, notification.getLargeIcon())

        var playPause: PendingIntent? = null
        var prev: PendingIntent? = null
        var next: PendingIntent? = null
        var inferredPlaying = sbn.isOngoing

        notification.actions?.forEach { action ->
            val label = action.title?.toString()?.lowercase().orEmpty()
            val intent = action.actionIntent ?: return@forEach
            when {
                label.contains("pause") || label.contains("pausar") -> {
                    playPause = intent
                    inferredPlaying = true
                }
                label.contains("play") || label.contains("reproduz") || label.contains("tocar") -> {
                    playPause = intent
                    inferredPlaying = false
                }
                label.contains("prev") || label.contains("anterior") || label.contains("voltar") -> {
                    prev = intent
                }
                label.contains("next") || label.contains("próxim") || label.contains("proxim") || label.contains("avanç") -> {
                    next = intent
                }
            }
        }

        // If actions exist without clear text labels (common on OEM head units), map standard 3-button order
        val actions = notification.actions
        if (actions != null && actions.size >= 3 && playPause == null && prev == null && next == null) {
            prev = actions[0].actionIntent
            playPause = actions[1].actionIntent
            next = actions[2].actionIntent
        } else if (actions != null && actions.size == 1 && playPause == null) {
            playPause = actions[0].actionIntent
        }

        return NotificationMediaFallback(
            packageName = sbn.packageName,
            title = title.ifBlank { artist },
            artist = if (title.isBlank()) "" else artist,
            albumArt = art,
            isPlaying = inferredPlaying,
            playPauseIntent = playPause,
            prevIntent = prev,
            nextIntent = next,
            contentIntent = notification.contentIntent
        )
    }

    private fun recordIfInteresting(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg == packageName) return
        val notification = sbn.notification ?: return
        val lower = pkg.lowercase()
        val isRelevant = pkg == LauncherSettings.MAPS_PACKAGE ||
            pkg == LauncherSettings.WAZE_PACKAGE ||
            pkg == NotificationBridge.preferredMusicPackage ||
            notification.category == Notification.CATEGORY_NAVIGATION ||
            notification.category == Notification.CATEGORY_TRANSPORT ||
            mediaKeywords.any { lower.contains(it) }

        if (!isRelevant) return

        val extras = notification.extras
        NotificationBridge.recordDiagnostic(
            NotificationDiagnosticEntry(
                timestamp = timeFormat.format(Date()),
                packageName = pkg,
                category = notification.category,
                isOngoing = sbn.isOngoing,
                title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
                subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
                bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
                hasLargeIcon = notification.getLargeIcon() != null,
                extraKeys = extras?.keySet()?.sorted()?.joinToString(", ").orEmpty()
            )
        )
    }
}
