package com.driveos.feature.gps.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import com.driveos.feature.gps.domain.routing.NavigationAudioCue
import com.driveos.feature.gps.domain.routing.NavigationSoundPack

/**
 * Extensible audio provider for turn-by-turn navigation guidance.
 * Default implementation uses clean short alert tones with transient ducking;
 * future installable voice packs (.zip or TTS) can implement this interface directly.
 */
interface NavigationAudioProvider {
    fun playCue(cue: NavigationAudioCue, pack: NavigationSoundPack)
}

class AlertToneNavigationAudioProvider(context: Context) : NavigationAudioProvider {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun playCue(cue: NavigationAudioCue, pack: NavigationSoundPack) {
        if (pack == NavigationSoundPack.SILENT) return

        val (toneType, durationMs, volume) = when (cue) {
            NavigationAudioCue.APPROACHING_MANEUVER -> Triple(ToneGenerator.TONE_PROP_BEEP, 130, 62)
            NavigationAudioCue.IMMINENT_MANEUVER -> Triple(ToneGenerator.TONE_PROP_BEEP2, 220, 78)
            NavigationAudioCue.RECALCULATING -> Triple(ToneGenerator.TONE_PROP_NACK, 200, 65)
            NavigationAudioCue.ARRIVED -> Triple(ToneGenerator.TONE_PROP_ACK, 260, 75)
        }

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .build()

        runCatching {
            audioManager.requestAudioFocus(focusRequest)
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, volume)
            toneGen.startTone(toneType, durationMs)
            mainHandler.postDelayed({
                runCatching { toneGen.release() }
                runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
            }, durationMs.toLong() + 140L)
        }
    }
}
