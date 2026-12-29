package com.driveos.feature.music

import com.driveos.core.telemetry.NativeMusicSnapshot
import com.driveos.feature.music.model.CachedTrackMetadata
import com.driveos.feature.music.model.MusicFolder
import com.driveos.feature.music.model.RepeatMode
import com.driveos.feature.music.model.SavedPlaybackSession
import com.driveos.feature.music.model.Track
import com.driveos.feature.music.playback.PlaybackUiState
import com.driveos.feature.music.ui.MusicSessionUiResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MusicSessionUiResolverTest {

    @Test
    fun restoresSavedContextLabelUnlessUserSelectedNewContext() {
        assertEquals(
            "Pasta: Rock",
            MusicSessionUiResolver.resolveRestoredContextLabel(
                currentLabel = "Todas as músicas",
                savedLabel = "Pasta: Rock",
                hasUserSelectedContext = false
            )
        )
        assertEquals(
            "Favoritos",
            MusicSessionUiResolver.resolveRestoredContextLabel(
                currentLabel = "Favoritos",
                savedLabel = "Pasta: Rock",
                hasUserSelectedContext = true
            )
        )
        assertEquals(
            "Todas as músicas",
            MusicSessionUiResolver.resolveRestoredContextLabel(
                currentLabel = "Todas as músicas",
                savedLabel = "",
                hasUserSelectedContext = false
            )
        )
    }

    @Test
    fun mergesCachedDurationPositionAndQueueWhenPlaybackIsCold() {
        val cached = CachedTrackMetadata(
            trackId = 42L,
            title = "Road Song",
            artist = "Band",
            album = "Drive",
            durationMs = 215_000L,
            originalContentUri = "content://media/42",
            cachedAudioPath = "/cache/42.mp3",
            cachedArtworkPath = "/cache/42.jpg",
            accentColor = 0xFF123456.toInt(),
            secondaryAccentColor = null
        )
        val saved = SavedPlaybackSession(
            trackId = 42L,
            queueTrackIds = listOf(10L, 42L, 99L),
            contextLabel = "Pasta: Rock",
            positionMs = 64_000L,
            shuffleEnabled = true,
            repeatMode = RepeatMode.ALL,
            cachedTrack = cached
        )
        val snapshot = NativeMusicSnapshot(
            isPrepared = false,
            isFromCache = true,
            trackId = 42L,
            title = "Road Song",
            artist = "Band",
            album = "Drive",
            artworkUri = "file:///cache/42.jpg",
            contentUri = "content://media/42",
            accentColor = 0xFF123456.toInt()
        )

        val merged = MusicSessionUiResolver.mergeSnapshotFallback(
            playback = PlaybackUiState(),
            snapshot = snapshot,
            savedSession = saved
        )
        assertEquals(42L, merged.currentTrackId)
        assertEquals(64_000L, merged.positionMs)
        assertEquals(215_000L, merged.durationMs)
        assertEquals(listOf(10L, 42L, 99L), merged.queueTrackIds)
        assertEquals(1, merged.currentQueueIndex)
        assertEquals(true, merged.shuffleEnabled)
        assertEquals(RepeatMode.ALL, merged.repeatMode)
    }

    @Test
    fun fillsMissingDurationAndQueueForActiveTrackWithoutOverridingLiveValues() {
        val saved = SavedPlaybackSession(
            trackId = 42L,
            queueTrackIds = listOf(10L, 42L),
            positionMs = 5_000L,
            cachedTrack = CachedTrackMetadata(
                trackId = 42L,
                title = "Road Song",
                artist = "Band",
                album = "Drive",
                durationMs = 215_000L,
                originalContentUri = "content://media/42",
                cachedAudioPath = "/cache/42.mp3",
                cachedArtworkPath = null,
                accentColor = null,
                secondaryAccentColor = null
            )
        )
        val live = PlaybackUiState(
            isConnected = true,
            currentTrackId = 42L,
            title = "Road Song",
            artist = "Band",
            positionMs = 12_000L,
            durationMs = 0L,
            queueTrackIds = emptyList(),
            currentQueueIndex = -1
        )
        val merged = MusicSessionUiResolver.mergeSnapshotFallback(
            playback = live,
            snapshot = NativeMusicSnapshot(trackId = 42L, artworkUri = "file:///cache/42.jpg"),
            savedSession = saved
        )
        assertEquals(12_000L, merged.positionMs)
        assertEquals(215_000L, merged.durationMs)
        assertEquals("file:///cache/42.jpg", merged.artworkUri)
        assertEquals(listOf(10L, 42L), merged.queueTrackIds)
        assertEquals(1, merged.currentQueueIndex)
    }

    @Test
    fun resolveAdjacentFolder_advancesWrapsAndHandlesEmpty() {
        val folderA = MusicFolder("/music/a", "A", "Interno", 2, 1L, null, null)
        val folderB = MusicFolder("/music/b", "B", "Interno", 1, 3L, null, null)
        val tracks = listOf(
            Track(1L, "content://1", "T1", "Art", "Alb", 1L, "", 1000L, "/music/a", "A", "Interno", 1L, 1),
            Track(2L, "content://2", "T2", "Art", "Alb", 1L, "", 1000L, "/music/a", "A", "Interno", 2L, 2),
            Track(3L, "content://3", "T3", "Art", "Alb", 2L, "", 1000L, "/music/b", "B", "Interno", 3L, 1)
        )
        val folders = listOf(folderA, folderB)

        val nextFromA = MusicSessionUiResolver.resolveAdjacentFolder(1L, tracks, folders, step = 1)
        assertNotNull(nextFromA)
        assertEquals("B", nextFromA!!.first.name)
        assertEquals(listOf(3L), nextFromA.second.map { it.id })

        val nextWrapFromB = MusicSessionUiResolver.resolveAdjacentFolder(3L, tracks, folders, step = 1)
        assertNotNull(nextWrapFromB)
        assertEquals("A", nextWrapFromB!!.first.name)

        val prevWrapFromA = MusicSessionUiResolver.resolveAdjacentFolder(1L, tracks, folders, step = -1)
        assertNotNull(prevWrapFromA)
        assertEquals("B", prevWrapFromA!!.first.name)

        val prevFromB = MusicSessionUiResolver.resolveAdjacentFolder(3L, tracks, folders, step = -1)
        assertNotNull(prevFromB)
        assertEquals("A", prevFromB!!.first.name)
        assertEquals(listOf(1L, 2L), prevFromB.second.map { it.id })

        assertNull(MusicSessionUiResolver.resolveAdjacentFolder(1L, tracks, emptyList(), step = 1))
    }
}
