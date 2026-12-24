package com.driveos.feature.music.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeAutoPlayDeciderTest {

    @Test
    fun `allows auto-play when valid cache exists and no external media is playing`() {
        assertTrue(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = false,
                hasAudioPermission = false
            )
        )
    }

    @Test
    fun `allows library fallback auto-play when cache is missing but audio permission is granted`() {
        assertTrue(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = false,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = false,
                hasAudioPermission = true
            )
        )
    }

    @Test
    fun `blocks auto-play when external media or radio is already playing`() {
        assertFalse(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = true,
                wakeAlreadyInFlight = false,
                hasAudioPermission = true
            )
        )
    }

    @Test
    fun `blocks auto-play when disabled or wake is already in flight or neither cache nor permission exists`() {
        assertFalse(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = false,
                hasValidCache = true,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = false,
                hasAudioPermission = true
            )
        )
        assertFalse(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = true,
                hasAudioPermission = true
            )
        )
        assertFalse(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = false,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = false,
                hasAudioPermission = false
            )
        )
    }
}
