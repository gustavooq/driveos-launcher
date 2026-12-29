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
import com.driveos.launcher.service.media.RadioNotificationParser
import com.driveos.launcher.service.navigation.GoogleMapsParser
import com.driveos.launcher.service.navigation.NavigationNotificationParser
import com.driveos.launcher.service.navigation.WazeParser
import com.driveos.launcher.service.navigation.extractLargeIconBitmap
import com.driveos.launcher.service.navigation.extractRemoteViewsContent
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
    val contentIntent: PendingIntent? = null,
    val sourceLabel: String? = null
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
            activeInstance?.get()?.refreshActiveNotifications()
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

        val parser = parsers.firstOrNull { it.canParse(sbn) }
        if (parser != null) {
            recordIfInteresting(sbn, emptyList())
            val parsed = parser.parse(this, sbn)
            if (parsed != null) {
                NotificationBridge.updateNavigation(parsed)
            }
            return
        }

        val notification = sbn.notification ?: return
        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val tickerText = notification.tickerText?.toString()

        val needsRemoteViews = title.isNullOrBlank() || text.isNullOrBlank() ||
            hasCustomRemoteViews(notification)
        val (remoteLines, remoteIcon) = if (needsRemoteViews) {
            extractRemoteViewsContent(this, notification)
        } else {
            emptyList<String>() to null
        }

        val allLines = buildList {
            listOf(title, text, subText, bigText, tickerText).forEach { value ->
                if (!value.isNullOrBlank()) add(value.trim())
            }
            addAll(remoteLines)
        }

        recordIfInteresting(sbn, allLines)

        val hasMediaSession = extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
        val template = extras?.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        val hasMediaStyle = template.contains("MediaStyle", ignoreCase = true)

        if (RadioNotificationParser.shouldCaptureAsMediaOrRadio(
                packageName = sbn.packageName.orEmpty(),
                ownPackageName = packageName,
                preferredMusicPackage = NotificationBridge.preferredMusicPackage,
                category = notification.category,
                hasMediaSessionExtra = hasMediaSession,
                hasMediaStyle = hasMediaStyle,
                isOngoing = sbn.isOngoing,
                allTextLines = allLines
            )
        ) {
            extractMediaFallback(
                sbn = sbn,
                title = title,
                text = text,
                subText = subText,
                bigText = bigText,
                tickerText = tickerText,
                remoteLines = remoteLines,
                remoteIcon = remoteIcon
            )?.let { fallback ->
                val current = NotificationBridge.notificationMedia.value
                val preferred = NotificationBridge.preferredMusicPackage
                // Prioritize the user's selected external player or an actively playing radio/media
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

    @Suppress("DEPRECATION")
    private fun hasCustomRemoteViews(notification: Notification): Boolean =
        notification.contentView != null || notification.bigContentView != null

    private fun extractMediaFallback(
        sbn: StatusBarNotification,
        title: String?,
        text: String?,
        subText: String?,
        bigText: String?,
        tickerText: String?,
        remoteLines: List<String>,
        remoteIcon: Bitmap?
    ): NotificationMediaFallback? {
        val notification = sbn.notification ?: return null
        val actionLabels = notification.actions?.mapNotNull { it.title?.toString() }.orEmpty()

        val parsed = RadioNotificationParser.parse(
            packageName = sbn.packageName.orEmpty(),
            title = title,
            text = text,
            subText = subText,
            bigText = bigText,
            tickerText = tickerText,
            remoteViewsLines = remoteLines,
            isOngoing = sbn.isOngoing,
            actionLabels = actionLabels
        ) ?: return null

        val art = extractLargeIconBitmap(this, notification.getLargeIcon()) ?: remoteIcon

        var playPause: PendingIntent? = null
        var prev: PendingIntent? = null
        var next: PendingIntent? = null

        notification.actions?.forEach { action ->
            val label = action.title?.toString()?.lowercase().orEmpty()
            val intent = action.actionIntent ?: return@forEach
            when {
                label.contains("pause") || label.contains("pausar") -> playPause = intent
                label.contains("play") || label.contains("reproduz") || label.contains("tocar") -> playPause = intent
                label.contains("prev") || label.contains("anterior") || label.contains("voltar") -> prev = intent
                label.contains("next") || label.contains("próxim") || label.contains("proxim") || label.contains("avanç") -> next = intent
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
            title = parsed.title,
            artist = parsed.artist,
            albumArt = art,
            isPlaying = parsed.isPlaying,
            playPauseIntent = playPause,
            prevIntent = prev,
            nextIntent = next,
            contentIntent = notification.contentIntent,
            sourceLabel = parsed.sourceLabel
        )
    }

    private fun recordIfInteresting(sbn: StatusBarNotification, allLines: List<String>) {
        val pkg = sbn.packageName
        if (pkg == packageName) return
        val notification = sbn.notification ?: return
        val lower = pkg.lowercase()
        val joined = allLines.joinToString(" • ")
        val isRelevant = pkg == LauncherSettings.MAPS_PACKAGE ||
            pkg == LauncherSettings.WAZE_PACKAGE ||
            pkg == NotificationBridge.preferredMusicPackage ||
            notification.category == Notification.CATEGORY_NAVIGATION ||
            notification.category == Notification.CATEGORY_TRANSPORT ||
            sbn.isOngoing ||
            RadioNotificationParser.isRadioText(joined) ||
            RadioNotificationParser.isKnownOemMediaPackage(pkg) ||
            mediaKeywords.any { lower.contains(it) }

        if (!isRelevant) return

        val extras = notification.extras
        NotificationBridge.recordDiagnostic(
            NotificationDiagnosticEntry(
                timestamp = timeFormat.format(Date()),
                packageName = pkg,
                category = notification.category,
                isOngoing = sbn.isOngoing,
                title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: allLines.firstOrNull(),
                text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: allLines.drop(1).firstOrNull(),
                subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
                bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
                hasLargeIcon = notification.getLargeIcon() != null,
                extraKeys = extras?.keySet()?.sorted()?.joinToString(", ").orEmpty()
            )
        )
    }
}
