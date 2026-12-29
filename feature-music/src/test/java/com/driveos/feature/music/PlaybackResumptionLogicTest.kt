package com.driveos.feature.music

import com.driveos.feature.music.model.CachedTrackMetadata
import com.driveos.feature.music.model.Track
import com.driveos.feature.music.playback.PlaybackResumptionResolver
import com.driveos.feature.music.playback.ResumptionPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResumptionLogicTest {

    private fun track(id: Long) = Track(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = "Track $id",
        artist = "Artist",
        album = "Album",
        albumId = id,
        artworkUri = "content://media/external/audio/albumart/$id",
        durationMs = 180_000L,
        folderPath = "Music",
        folderName = "Music",
        storageLabel = "Armazenamento Interno",
        dateAddedSec = 100L,
        trackNumber = id.toInt()
    )

    private fun cached(trackId: Long) = CachedTrackMetadata(
        trackId = trackId,
        title = "Cached $trackId",
        artist = "Artist",
        album = "Album",
        durationMs = 180_000L,
        originalContentUri = "content://media/external/audio/media/$trackId",
        cachedAudioPath = "/tmp/active_track.mp3",
        cachedArtworkPath = null,
        accentColor = null,
        secondaryAccentColor = null
    )

    @Test
    fun usesLibraryIndexAndSavedPositionWhenTrackFound() {
        val queue = listOf(track(10L), track(20L), track(30L))
        val plan = PlaybackResumptionResolver.resolve(
            savedTrackId = 20L,
            savedPositionMs = 45_000L,
            restoredQueue = queue,
            validCached = cached(20L)
        )

        assertTrue(plan is ResumptionPlan.LibraryQueue)
        val libraryPlan = plan as ResumptionPlan.LibraryQueue
        assertEquals(1, libraryPlan.startIndex)
        assertEquals(45_000L, libraryPlan.startPositionMs)
    }

    @Test
    fun prefersMatchingCachedTrackWhenSavedTrackMissingDuringPartialMount() {
        val internalOnlyQueue = listOf(track(10L), track(30L))
        val cachedTrack = cached(20L)
        val plan = PlaybackResumptionResolver.resolve(
            savedTrackId = 20L,
            savedPositionMs = 62_500L,
            restoredQueue = internalOnlyQueue,
            validCached = cachedTrack
        )

        assertTrue(plan is ResumptionPlan.CachedSingle)
        val cachedPlan = plan as ResumptionPlan.CachedSingle
        assertEquals(cachedTrack, cachedPlan.cachedTrack)
        assertEquals(62_500L, cachedPlan.startPositionMs)
    }

    @Test
    fun resetsPositionToZeroWhenSavedTrackMissingAndNoMatchingCache() {
        val internalOnlyQueue = listOf(track(10L), track(30L))
        val noCachePlan = PlaybackResumptionResolver.resolve(
            savedTrackId = 20L,
            savedPositionMs = 62_500L,
            restoredQueue = internalOnlyQueue,
            validCached = null
        )

        assertTrue(noCachePlan is ResumptionPlan.LibraryQueue)
        val libraryNoCache = noCachePlan as ResumptionPlan.LibraryQueue
        assertEquals(0, libraryNoCache.startIndex)
        assertEquals(0L, libraryNoCache.startPositionMs)

        val mismatchedCachePlan = PlaybackResumptionResolver.resolve(
            savedTrackId = 20L,
            savedPositionMs = 62_500L,
            restoredQueue = internalOnlyQueue,
            validCached = cached(99L)
        )

        assertTrue(mismatchedCachePlan is ResumptionPlan.LibraryQueue)
        val libraryMismatch = mismatchedCachePlan as ResumptionPlan.LibraryQueue
        assertEquals(0, libraryMismatch.startIndex)
        assertEquals(0L, libraryMismatch.startPositionMs)
    }

    @Test
    fun returnsCachedSingleWhenLibraryEmptyOrEmptyWhenBothUnavailable() {
        val cachedTrack = cached(20L)
        val cachedPlan = PlaybackResumptionResolver.resolve(
            savedTrackId = 20L,
            savedPositionMs = 12_000L,
            restoredQueue = emptyList(),
            validCached = cachedTrack
        )
        assertEquals(ResumptionPlan.CachedSingle(cachedTrack, 12_000L), cachedPlan)

        val mismatchedCachedPlan = PlaybackResumptionResolver.resolve(
            savedTrackId = 20L,
            savedPositionMs = 12_000L,
            restoredQueue = emptyList(),
            validCached = cached(99L)
        )
        assertEquals(ResumptionPlan.CachedSingle(cached(99L), 0L), mismatchedCachedPlan)

        val emptyPlan = PlaybackResumptionResolver.resolve(
            savedTrackId = 20L,
            savedPositionMs = 12_000L,
            restoredQueue = emptyList(),
            validCached = null
        )
        assertEquals(ResumptionPlan.Empty, emptyPlan)
    }
}
