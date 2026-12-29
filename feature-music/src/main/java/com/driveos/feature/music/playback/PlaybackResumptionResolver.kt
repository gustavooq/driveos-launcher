package com.driveos.feature.music.playback

import com.driveos.feature.music.model.CachedTrackMetadata
import com.driveos.feature.music.model.Track

sealed interface ResumptionPlan {
    data class LibraryQueue(
        val tracks: List<Track>,
        val startIndex: Int,
        val startPositionMs: Long
    ) : ResumptionPlan

    data class CachedSingle(
        val cachedTrack: CachedTrackMetadata,
        val startPositionMs: Long
    ) : ResumptionPlan

    data object Empty : ResumptionPlan
}

object PlaybackResumptionResolver {
    fun resolve(
        savedTrackId: Long?,
        savedPositionMs: Long,
        restoredQueue: List<Track>,
        validCached: CachedTrackMetadata?
    ): ResumptionPlan {
        val safePositionMs = savedPositionMs.coerceAtLeast(0L)
        if (restoredQueue.isEmpty()) {
            return if (validCached != null) {
                val cachedPositionMs = if (savedTrackId == null || validCached.trackId == savedTrackId) {
                    safePositionMs
                } else {
                    0L
                }
                ResumptionPlan.CachedSingle(validCached, cachedPositionMs)
            } else {
                ResumptionPlan.Empty
            }
        }

        if (savedTrackId != null) {
            val matchedIndex = restoredQueue.indexOfFirst { it.id == savedTrackId }
            if (matchedIndex >= 0) {
                return ResumptionPlan.LibraryQueue(restoredQueue, matchedIndex, safePositionMs)
            }
            if (validCached != null && validCached.trackId == savedTrackId) {
                return ResumptionPlan.CachedSingle(validCached, safePositionMs)
            }
        }

        // Do not seek into an unrelated track at index 0 when savedTrackId is absent or missing.
        return ResumptionPlan.LibraryQueue(restoredQueue, startIndex = 0, startPositionMs = 0L)
    }
}
