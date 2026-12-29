package com.driveos.feature.music.playback

import com.driveos.feature.music.model.Track

data class QueueStitchPlan(
    val beforeTracks: List<Track>,
    val afterTracks: List<Track>,
    val activeTrackFoundInLibrary: Boolean
)

object QueueHydrationPlanner {
    fun planAroundActive(
        activeTrackId: Long?,
        savedQueueIds: List<Long>,
        libraryTracks: List<Track>
    ): QueueStitchPlan {
        if (libraryTracks.isEmpty()) {
            return QueueStitchPlan(
                beforeTracks = emptyList(),
                afterTracks = emptyList(),
                activeTrackFoundInLibrary = false
            )
        }

        val byId = libraryTracks.associateBy { it.id }
        val activeInLibrary = activeTrackId != null && byId.containsKey(activeTrackId)
        val restoredQueue = savedQueueIds
            .distinct()
            .mapNotNull { byId[it] }
            .ifEmpty { libraryTracks }

        val activeIndex = if (activeTrackId != null) {
            restoredQueue.indexOfFirst { it.id == activeTrackId }
        } else {
            -1
        }

        if (activeIndex >= 0) {
            return QueueStitchPlan(
                beforeTracks = restoredQueue.subList(0, activeIndex).toList(),
                afterTracks = restoredQueue.subList(activeIndex + 1, restoredQueue.size).toList(),
                activeTrackFoundInLibrary = true
            )
        }

        val afterWithoutActive = if (activeTrackId != null) {
            restoredQueue.filterNot { it.id == activeTrackId }
        } else {
            restoredQueue
        }

        return QueueStitchPlan(
            beforeTracks = emptyList(),
            afterTracks = afterWithoutActive,
            activeTrackFoundInLibrary = activeInLibrary
        )
    }
}

object WakeAutoPlayDecider {
    fun shouldAutoPlay(
        autoPlayEnabled: Boolean,
        hasValidCache: Boolean,
        externalMediaPlaying: Boolean,
        wakeAlreadyInFlight: Boolean = false,
        hasAudioPermission: Boolean = false
    ): Boolean = autoPlayEnabled &&
        (hasValidCache || hasAudioPermission) &&
        !externalMediaPlaying &&
        !wakeAlreadyInFlight
}

class WakeAutoPlayGuard(
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS
) {
    private var startedAtMs: Long? = null

    @Synchronized
    fun markStarted(nowMs: Long) {
        startedAtMs = nowMs
    }

    @Synchronized
    fun isInFlight(nowMs: Long): Boolean {
        val start = startedAtMs ?: return false
        val elapsed = nowMs - start
        if (elapsed < 0L || elapsed >= timeoutMs) {
            startedAtMs = null
            return false
        }
        return true
    }

    @Synchronized
    fun clear() {
        startedAtMs = null
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS: Long = 15_000L
    }
}
