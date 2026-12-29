package com.driveos.launcher

import com.driveos.core.telemetry.NativeMusicController
import com.driveos.core.telemetry.NativeMusicSnapshot
import com.driveos.launcher.data.model.LauncherSettings
import com.driveos.launcher.data.model.MediaState
import com.driveos.launcher.service.media.UnifiedMediaRepository
import com.driveos.launcher.service.media.UnifiedMediaResolver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UnifiedMediaRepositoryTest {

    private val ownPkg = "com.driveos.launcher"
    private val spotifyPkg = "com.spotify.music"

    @Test
    fun ownPackageInExternalSources_isIgnoredAndNeverOverridesNative() {
        val native = NativeMusicSnapshot(
            isPrepared = true,
            isPlaying = true,
            title = "DriveOS Track",
            artist = "USB Artist",
            cachedArtworkPath = "/files/art.jpg",
            accentColor = 0xFF112233.toInt(),
            secondaryAccentColor = 0xFF445566.toInt()
        )
        val selfEchoSession = MediaState(
            isActive = true,
            isPlaying = true,
            title = "Echoed Title",
            artist = "Echoed Artist",
            packageName = ownPkg
        )
        val selfNotif = MediaState(
            isActive = true,
            isPlaying = true,
            title = "Self Notif",
            packageName = ownPkg,
            isFromNotificationFallback = true
        )
        val selfRadio = MediaState(
            isActive = true,
            isPlaying = true,
            title = "Self Radio",
            packageName = ownPkg
        )

        val resolved = UnifiedMediaResolver.resolve(
            native = native,
            externalSession = selfEchoSession,
            notifFallback = selfNotif,
            radio = selfRadio,
            lastSourceKey = ownPkg,
            defaultSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            ownPackageName = ownPkg
        )

        assertEquals(LauncherSettings.NATIVE_MUSIC_TOKEN, resolved.packageName)
        assertEquals("DriveOS Track", resolved.title)
        assertEquals("USB Artist", resolved.artist)
        assertEquals("/files/art.jpg", resolved.cachedArtworkPath)
        assertEquals(0xFF112233.toInt(), resolved.accentColor)
        assertEquals(0xFF445566.toInt(), resolved.secondaryAccentColor)
        assertTrue(resolved.isPlaying)
        assertFalse(resolved.isFromNotificationFallback)
    }

    @Test
    fun activePlayingSource_winsDynamically() {
        val pausedNative = NativeMusicSnapshot(
            isPrepared = true,
            isPlaying = false,
            title = "Native Track",
            artist = "USB"
        )
        val playingSpotify = MediaState(
            isActive = true,
            isPlaying = true,
            title = "Spotify Song",
            artist = "Spotify Artist",
            packageName = spotifyPkg
        )
        val spotifyWins = UnifiedMediaResolver.resolve(
            native = pausedNative,
            externalSession = playingSpotify,
            notifFallback = null,
            radio = null,
            lastSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            defaultSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            ownPackageName = ownPkg
        )
        assertEquals(spotifyPkg, spotifyWins.packageName)
        assertEquals("Spotify Song", spotifyWins.title)

        val playingNative = pausedNative.copy(isPlaying = true)
        val pausedSpotify = playingSpotify.copy(isPlaying = false)
        val nativeWins = UnifiedMediaResolver.resolve(
            native = playingNative,
            externalSession = pausedSpotify,
            notifFallback = null,
            radio = null,
            lastSourceKey = spotifyPkg,
            defaultSourceKey = spotifyPkg,
            ownPackageName = ownPkg
        )
        assertEquals(LauncherSettings.NATIVE_MUSIC_TOKEN, nativeWins.packageName)
        assertEquals("Native Track", nativeWins.title)

        val playingRadio = MediaState(
            isActive = true,
            isPlaying = true,
            title = "FM 102.9 MHz",
            artist = "Rádio FM",
            packageName = "com.syu.radio",
            sourceLabel = "Rádio FM"
        )
        val radioWins = UnifiedMediaResolver.resolve(
            native = pausedNative,
            externalSession = pausedSpotify,
            notifFallback = null,
            radio = playingRadio,
            lastSourceKey = spotifyPkg,
            defaultSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            ownPackageName = ownPkg
        )
        assertEquals("com.syu.radio", radioWins.packageName)
        assertEquals("FM 102.9 MHz", radioWins.title)
    }

    @Test
    fun coldStartWithCachedNativeTrack_returnsCachedMetadataAndCover() {
        val cachedNative = NativeMusicSnapshot(
            isPrepared = false,
            isFromCache = true,
            isPlaying = false,
            title = "Cached Song",
            artist = "Cached Artist",
            artworkUri = "file:///files/cover.jpg",
            cachedArtworkPath = "/files/cover.jpg",
            accentColor = 0xFFAA0000.toInt(),
            secondaryAccentColor = 0xFF220000.toInt()
        )

        val resolved = UnifiedMediaResolver.resolve(
            native = cachedNative,
            externalSession = MediaState(),
            notifFallback = null,
            radio = null,
            lastSourceKey = null,
            defaultSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            ownPackageName = ownPkg
        )

        assertEquals(LauncherSettings.NATIVE_MUSIC_TOKEN, resolved.packageName)
        assertTrue(resolved.isActive)
        assertFalse(resolved.isPlaying)
        assertEquals("Cached Song", resolved.title)
        assertEquals("Cached Artist", resolved.artist)
        assertEquals("file:///files/cover.jpg", resolved.albumArtUri)
        assertEquals("/files/cover.jpg", resolved.cachedArtworkPath)
        assertEquals(0xFFAA0000.toInt(), resolved.accentColor)
        assertEquals(0xFF220000.toInt(), resolved.secondaryAccentColor)
    }

    @Test
    fun nothingPlayingAndNoCache_fallsBackToIdleTargetingDefaultSource() {
        val resolved = UnifiedMediaResolver.resolve(
            native = NativeMusicSnapshot(),
            externalSession = MediaState(),
            notifFallback = null,
            radio = null,
            lastSourceKey = null,
            defaultSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            ownPackageName = ownPkg
        )

        assertFalse(resolved.isActive)
        assertFalse(resolved.isPlaying)
        assertEquals(LauncherSettings.NATIVE_MUSIC_TOKEN, resolved.packageName)
    }

    @Test
    fun repositoryRoutesCommandsToNativeOrExternalBasedOnActiveSource() = runTest {
        val fakeNative = FakeNativeMusicController()
        val externalFlow = MutableStateFlow(MediaState())
        val notifFlow = MutableStateFlow<MediaState?>(null)
        val radioFlow = MutableStateFlow<MediaState?>(null)
        val lastSourceFlow = MutableStateFlow<String?>(null)
        val defaultSourceFlow = MutableStateFlow(LauncherSettings.NATIVE_MUSIC_TOKEN)

        var extToggle = 0
        var extNext = 0
        var extPrev = 0

        val repo = UnifiedMediaRepository(
            nativeController = fakeNative,
            externalSessionFlow = externalFlow,
            notificationFallbackFlow = notifFlow,
            radioMediaFlow = radioFlow,
            lastSourceKeyFlow = lastSourceFlow,
            defaultSourceKeyFlow = defaultSourceFlow,
            ownPackageName = ownPkg,
            externalTogglePlayPause = { extToggle++ },
            externalSkipNext = { extNext++ },
            externalSkipPrevious = { extPrev++ },
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        repo.start()
        runCurrent()

        assertTrue(repo.isNativeMediaActiveOrDefault())
        repo.togglePlayPause()
        repo.skipNext()
        repo.skipPrevious()
        assertEquals(1, fakeNative.toggles)
        assertEquals(1, fakeNative.nexts)
        assertEquals(1, fakeNative.prevs)
        assertEquals(0, extToggle)

        externalFlow.value = MediaState(
            isActive = true,
            isPlaying = true,
            title = "External Track",
            packageName = spotifyPkg
        )
        runCurrent()

        assertFalse(repo.isNativeMediaActiveOrDefault())
        repo.togglePlayPause()
        repo.skipNext()
        repo.skipPrevious()
        assertEquals(1, extToggle)
        assertEquals(1, extNext)
        assertEquals(1, extPrev)
        assertEquals(1, fakeNative.toggles)

        repo.stop()
    }

    @Test
    fun nullPackageRadioWithNullLastKey_doesNotHijackNativeOrExternalPlayback() {
        val nullPkgRadioPlaying = MediaState(
            isActive = true,
            isPlaying = true,
            title = "FM 98.5",
            packageName = null,
            sourceLabel = "Rádio FM"
        )
        val playingNative = NativeMusicSnapshot(
            isPrepared = true,
            isPlaying = true,
            title = "Native Song"
        )
        val playingSpotify = MediaState(
            isActive = true,
            isPlaying = true,
            title = "Spotify Song",
            packageName = spotifyPkg
        )

        val winnerOverNativeAndSpotify = UnifiedMediaResolver.resolve(
            native = playingNative,
            externalSession = playingSpotify,
            notifFallback = null,
            radio = nullPkgRadioPlaying,
            lastSourceKey = null,
            defaultSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            ownPackageName = ownPkg
        )
        assertEquals(spotifyPkg, winnerOverNativeAndSpotify.packageName)

        val winnerOverNativeOnly = UnifiedMediaResolver.resolve(
            native = playingNative,
            externalSession = MediaState(),
            notifFallback = null,
            radio = nullPkgRadioPlaying,
            lastSourceKey = null,
            defaultSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            ownPackageName = ownPkg
        )
        assertEquals(LauncherSettings.NATIVE_MUSIC_TOKEN, winnerOverNativeOnly.packageName)

        val pausedNative = playingNative.copy(isPlaying = false)
        val pausedRadio = nullPkgRadioPlaying.copy(isPlaying = false)
        val pausedWinner = UnifiedMediaResolver.resolve(
            native = pausedNative,
            externalSession = MediaState(),
            notifFallback = null,
            radio = pausedRadio,
            lastSourceKey = null,
            defaultSourceKey = LauncherSettings.NATIVE_MUSIC_TOKEN,
            ownPackageName = ownPkg
        )
        assertEquals(LauncherSettings.NATIVE_MUSIC_TOKEN, pausedWinner.packageName)
    }

    @Test
    fun activeNullPackageRadio_routesControlsToExternalNotNative() = runTest {
        val fakeNative = FakeNativeMusicController()
        val radioFlow = MutableStateFlow<MediaState?>(
            MediaState(
                isActive = true,
                isPlaying = true,
                title = "FM 102.9",
                packageName = null,
                sourceLabel = "Rádio FM"
            )
        )
        var extToggle = 0
        var extNext = 0
        var extPrev = 0

        val repo = UnifiedMediaRepository(
            nativeController = fakeNative,
            externalSessionFlow = MutableStateFlow(MediaState()),
            notificationFallbackFlow = MutableStateFlow(null),
            radioMediaFlow = radioFlow,
            lastSourceKeyFlow = MutableStateFlow(null),
            defaultSourceKeyFlow = MutableStateFlow(LauncherSettings.NATIVE_MUSIC_TOKEN),
            ownPackageName = ownPkg,
            externalTogglePlayPause = { extToggle++ },
            externalSkipNext = { extNext++ },
            externalSkipPrevious = { extPrev++ },
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        repo.start()
        runCurrent()

        assertTrue(repo.mediaState.value.isActive)
        assertFalse(repo.isNativeMediaActiveOrDefault())
        repo.togglePlayPause()
        repo.skipNext()
        repo.skipPrevious()
        assertEquals(0, fakeNative.toggles)
        assertEquals(0, fakeNative.nexts)
        assertEquals(0, fakeNative.prevs)
        assertEquals(1, extToggle)
        assertEquals(1, extNext)
        assertEquals(1, extPrev)

        repo.stop()
    }

    private class FakeNativeMusicController : NativeMusicController {
        override val state: StateFlow<NativeMusicSnapshot> = MutableStateFlow(NativeMusicSnapshot())
        var toggles = 0
        var nexts = 0
        var prevs = 0

        override fun togglePlayPause() {
            toggles++
        }

        override fun skipNext() {
            nexts++
        }

        override fun skipPrevious() {
            prevs++
        }

        override suspend fun resumeLastOrStart(): Boolean = true

        override fun onDeviceBootOrWake(externalMediaCurrentlyPlaying: Boolean) = Unit
    }
}
