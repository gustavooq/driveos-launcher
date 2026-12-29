package com.driveos.launcher.service.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.data.model.NotificationDiagnosticEntry
import com.driveos.launcher.service.NotificationBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HeadUnitRadioReceiver(private val context: Context) {

    private val _radioState = MutableStateFlow<MediaState?>(null)
    val radioState: StateFlow<MediaState?> = _radioState.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private var registered = false

    private val actions = listOf(
        "com.android.music.metachanged",
        "com.android.music.playstatechanged",
        "com.android.music.playbackcomplete",
        "com.android.radio.metachanged",
        "com.syu.ms",
        "com.tw.radio.action",
        "com.xyauto.broadcast.radio",
        "com.microntek.radio",
        "action.fm.freq",
        "com.qf.action.RADIO_INFO",
        "com.ts.MainUI.RADIO_INFO"
    )

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            if (intent.`package` == context.packageName) return
            val action = intent.action ?: return
            val extras = intent.extras

            val rawKeys = extras?.keySet()?.sorted()?.joinToString(", ").orEmpty()
            val freq = extras?.getString("freq")
                ?: extras?.getString("frequency")
                ?: extras?.getFloat("freq")?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1f MHz", it) }
                ?: extras?.getInt("freq")?.takeIf { it > 0 }?.let {
                    if (it > 1000) String.format(Locale.US, "%.1f MHz", it / 1000f) else "$it kHz"
                }
            val station = extras?.getString("station")
                ?: extras?.getString("ps")
                ?: extras?.getString("title")
                ?: extras?.getString("track")
            val artist = extras?.getString("artist")
                ?: extras?.getString("album")
                ?: extras?.getString("rt")
                ?: ""
            val isPlaying = when {
                extras?.containsKey("playing") == true -> extras.getBoolean("playing", true)
                extras?.containsKey("isplaying") == true -> extras.getBoolean("isplaying", true)
                action.contains("playbackcomplete") -> false
                else -> true
            }

            val isRadio = action.contains("radio", ignoreCase = true) ||
                action.contains("fm", ignoreCase = true) ||
                action.contains("syu", ignoreCase = true) ||
                freq != null

            NotificationBridge.recordDiagnostic(
                NotificationDiagnosticEntry(
                    timestamp = timeFormat.format(Date()),
                    packageName = "broadcast:$action",
                    category = if (isRadio) "RADIO_FM" else "NATIVE_MUSIC",
                    isOngoing = isPlaying,
                    title = station ?: freq,
                    text = artist.ifBlank { freq },
                    subText = null,
                    bigText = null,
                    hasLargeIcon = false,
                    extraKeys = rawKeys
                )
            )

            val titleText = when {
                !station.isNullOrBlank() -> station
                !freq.isNullOrBlank() -> "FM $freq"
                else -> return
            }
            val subtitleText = when {
                artist.isNotBlank() -> artist
                isRadio && !freq.isNullOrBlank() && titleText != "FM $freq" -> "FM $freq"
                isRadio -> "Rádio FM"
                else -> ""
            }

            _radioState.value = MediaState(
                isActive = isPlaying || titleText.isNotBlank(),
                isPlaying = isPlaying,
                title = titleText,
                artist = subtitleText,
                albumArt = null,
                albumArtUri = null,
                packageName = intent.`package`,
                sourceLabel = if (isRadio) "Rádio FM" else "Player Nativo"
            )
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            actions.forEach { addAction(it) }
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(receiver, filter)
            }
            registered = true
        }
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
    }
}
