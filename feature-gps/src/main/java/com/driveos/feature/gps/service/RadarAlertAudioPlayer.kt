package com.driveos.feature.gps.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import com.driveos.core.telemetry.ActiveRadarAlert
import com.driveos.core.telemetry.RadarSoundMode

/**
 * Plays concise radar alert tones with transient audio ducking so music lowers briefly
 * rather than cutting out completely. Enforces per-radar cooldown to avoid repetitive alerts.
 */
class RadarAlertAudioPlayer(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastAlertedRadarId: String? = null
    private var lastOverspeedAlerted: Boolean = false
    private var lastAlertTimeMs: Long = 0L

    fun maybePlay(alert: ActiveRadarAlert?, mode: RadarSoundMode) {
        if (alert == null || mode == RadarSoundMode.SILENT) {
            if (alert == null) {
                lastAlertedRadarId = null
                lastOverspeedAlerted = false
            }
            return
        }
        if (mode == RadarSoundMode.OVERSPEED_ONLY && !alert.isOverspeeding) return

        val now = System.currentTimeMillis()
        val sameRadar = alert.radarId == lastAlertedRadarId
        val escalatedToOverspeed = alert.isOverspeeding && !lastOverspeedAlerted
        val cooldownMs = if (alert.isOverspeeding) 4_000L else 12_000L
        if (sameRadar && !escalatedToOverspeed && (now - lastAlertTimeMs) < cooldownMs) {
            return
        }

        lastAlertedRadarId = alert.radarId
        lastOverspeedAlerted = alert.isOverspeeding
        lastAlertTimeMs = now

        playToneWithDucking(overspeed = alert.isOverspeeding)
    }

    private fun playToneWithDucking(overspeed: Boolean) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .build()

        runCatching {
            audioManager.requestAudioFocus(focusRequest)
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, if (overspeed) 90 else 65)
            val toneType = if (overspeed) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_ACK
            val durationMs = if (overspeed) 280 else 160
            toneGen.startTone(toneType, durationMs)
            mainHandler.postDelayed({
                runCatching { toneGen.release() }
                runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
            }, durationMs.toLong() + 120L)
        }
    }
}
