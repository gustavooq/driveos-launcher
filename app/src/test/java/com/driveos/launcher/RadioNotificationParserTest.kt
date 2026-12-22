package com.driveos.launcher

import com.driveos.core.telemetry.NativeMusicSnapshot
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.service.media.RadioNotificationParser
import com.driveos.launcher.service.media.UnifiedMediaResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioNotificationParserTest {

    @Test
    fun capturesOemRadioWithFrequencyOnlyInRemoteViews() {
        val remoteLines = listOf("FM1", "98.5 MHz", "Jovem Pan")
        val shouldCapture = RadioNotificationParser.shouldCaptureAsMediaOrRadio(
            packageName = "com.ts.MainUI",
            ownPackageName = "com.driveos.launcher",
            preferredMusicPackage = null,
            category = null,
            hasMediaSessionExtra = false,
            hasMediaStyle = false,
            isOngoing = true,
            allTextLines = remoteLines
        )
        assertTrue(shouldCapture)

        val parsed = RadioNotificationParser.parse(
            packageName = "com.ts.MainUI",
            title = null,
            text = null,
            subText = null,
            bigText = null,
            tickerText = null,
            remoteViewsLines = remoteLines,
            isOngoing = true,
            actionLabels = emptyList()
        )
        assertNotNull(parsed)
        assertTrue(parsed!!.isRadio)
        assertTrue(parsed.isPlaying)
        assertEquals("Rádio FM", parsed.sourceLabel)
        assertEquals("98.5 MHz", parsed.title)
        assertEquals("Jovem Pan", parsed.artist)
    }

    @Test
    fun capturesNonOngoingRadioNotificationAsPlaying() {
        val shouldCapture = RadioNotificationParser.shouldCaptureAsMediaOrRadio(
            packageName = "com.android.customui",
            ownPackageName = "com.driveos.launcher",
            preferredMusicPackage = null,
            category = null,
            hasMediaSessionExtra = false,
            hasMediaStyle = false,
            isOngoing = false,
            allTextLines = listOf("FM 102.1")
        )
        assertTrue(shouldCapture)

        val parsed = RadioNotificationParser.parse(
            packageName = "com.android.customui",
            title = "FM 102.1",
            text = "Rádio Mix",
            subText = null,
            bigText = null,
            tickerText = null,
            remoteViewsLines = emptyList(),
            isOngoing = false,
            actionLabels = emptyList()
        )
        assertNotNull(parsed)
        assertTrue(parsed!!.isRadio)
        assertTrue(parsed.isPlaying)
        assertEquals("Rádio FM", parsed.sourceLabel)
    }

    @Test
    fun rejectsNonRadioMessagingNotification() {
        val shouldCapture = RadioNotificationParser.shouldCaptureAsMediaOrRadio(
            packageName = "com.whatsapp",
            ownPackageName = "com.driveos.launcher",
            preferredMusicPackage = null,
            category = "msg",
            hasMediaSessionExtra = false,
            hasMediaStyle = false,
            isOngoing = false,
            allTextLines = listOf("Chego em 10 min")
        )
        assertFalse(shouldCapture)
    }

    @Test
    fun unifiedMediaResolver_playingRadioNotificationBeatsPausedNativeMusic() {
        val pausedNative = NativeMusicSnapshot(
            isPlaying = false,
            isPrepared = true,
            title = "Faixa Pausada",
            artist = "Artista Local"
        )
        val radioNotif = MediaState(
            isActive = true,
            isPlaying = true,
            title = "98.5 MHz",
            artist = "Jovem Pan",
            packageName = "com.ts.MainUI",
            sourceLabel = "Rádio FM",
            isFromNotificationFallback = true
        )

        val resolved = UnifiedMediaResolver.resolve(
            native = pausedNative,
            externalSession = MediaState(),
            notifFallback = radioNotif,
            radio = null,
            lastSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            defaultSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            ownPackageName = "com.driveos.launcher"
        )

        assertTrue(resolved.isPlaying)
        assertEquals("98.5 MHz", resolved.title)
        assertEquals("Rádio FM", resolved.sourceLabel)
    }
}
