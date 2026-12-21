package com.driveos.feature.music

import com.driveos.feature.music.data.LastTrackCacheManager
import com.driveos.feature.music.model.Track
import com.driveos.feature.music.playback.QueueHydrationPlanner
import com.driveos.feature.music.playback.QueueStitchPlan
import com.driveos.feature.music.playback.WakeAutoPlayDecider
import com.driveos.feature.music.playback.WakeAutoPlayGuard
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LastTrackCacheAndQueueHydrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun track(id: Long) = Track(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = "Track $id",
        artist = "Artist $id",
        album = "Album",
        albumId = id,
        artworkUri = "content://media/external/audio/albumart/$id",
        durationMs = 180_000L,
        folderPath = "Music",
        folderName = "Music",
        storageLabel = "Armazenamento Externo",
        dateAddedSec = 100L + id,
        trackNumber = id.toInt()
    )

    @Test
    fun cacheAudioStreamCopiesValidFileAndReplacesPreviousExtension() {
        val cacheDir = tempFolder.newFolder("audio-cache")
        val manager = LastTrackCacheManager(cacheDir)
        val firstPayload = ByteArray(1024) { index -> (index % 127).toByte() }
        val secondPayload = ByteArray(1024) { index -> ((index + 17) % 127).toByte() }

        val firstFile = manager.cacheAudioStream(
            extension = "flac",
            sourceSizeBytes = firstPayload.size.toLong(),
            openInput = { ByteArrayInputStream(firstPayload) }
        )
        assertNotNull(firstFile)
        assertEquals("active_track.flac", firstFile!!.name)
        assertArrayEquals(firstPayload, firstFile.readBytes())

        val secondFile = manager.cacheAudioStream(
            extension = "mp3",
            sourceSizeBytes = secondPayload.size.toLong(),
            openInput = { ByteArrayInputStream(secondPayload) }
        )
        assertNotNull(secondFile)
        assertEquals("active_track.mp3", secondFile!!.name)
        assertArrayEquals(secondPayload, secondFile.readBytes())

        val remainingFiles = cacheDir.listFiles().orEmpty().toList()
        assertEquals(listOf("active_track.mp3"), remainingFiles.map(File::getName))
        assertFalse(firstFile.exists())
        assertTrue(secondFile.exists())
    }

    @Test
    fun cacheAudioStreamRejectsOversizeAndMidStreamIoExceptionWithoutCorruptingCache() {
        val cacheDir = tempFolder.newFolder("audio-cache-errors")
        val maxBytes = 1024L
        val manager = LastTrackCacheManager(cacheDir, maxFileBytes = maxBytes)
        val initialPayload = ByteArray(512) { 0x2A }

        val validFile = manager.cacheAudioStream(
            extension = "mp3",
            sourceSizeBytes = initialPayload.size.toLong(),
            openInput = { ByteArrayInputStream(initialPayload) }
        )
        assertNotNull(validFile)

        // Declared size exceeds maxFileBytes
        val oversizeDeclared = manager.cacheAudioStream(
            extension = "flac",
            sourceSizeBytes = maxBytes + 1L,
            openInput = { error("Stream should not be opened when declared size exceeds cap") }
        )
        assertNull(oversizeDeclared)

        // Undeclared / underestimated size exceeds maxFileBytes while streaming
        val oversizeStreamed = manager.cacheAudioStream(
            extension = "m4a",
            sourceSizeBytes = 100L,
            openInput = { ByteArrayInputStream(ByteArray(maxBytes.toInt() + 128)) }
        )
        assertNull(oversizeStreamed)

        // Mid-stream IOException after partial bytes written
        val failingStream = object : InputStream() {
            private var emitted = 0
            override fun read(): Int {
                if (emitted >= 256) throw IOException("USB disconnected")
                emitted++
                return 0x55
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (emitted >= 256) throw IOException("USB disconnected")
                val toWrite = minOf(len, 256 - emitted)
                for (i in 0 until toWrite) b[off + i] = 0x55
                emitted += toWrite
                return toWrite
            }
        }
        val ioFailed = manager.cacheAudioStream(
            extension = "wav",
            sourceSizeBytes = null,
            openInput = { failingStream }
        )
        assertNull(ioFailed)

        val remainingFiles = cacheDir.listFiles().orEmpty().toList()
        assertEquals(listOf("active_track.mp3"), remainingFiles.map(File::getName))
        assertTrue(remainingFiles.none { it.name.endsWith(".tmp") })
        assertArrayEquals(initialPayload, validFile!!.readBytes())
    }

    @Test
    fun cacheAudioStreamRejectsEmptyStreamAndDefaultCapIsThirtyMegabytes() {
        val cacheDir = tempFolder.newFolder("audio-cache-empty")
        val manager = LastTrackCacheManager(cacheDir)
        val initialPayload = ByteArray(256) { 0x11 }
        val validFile = manager.cacheAudioStream("mp3", initialPayload.size.toLong()) {
            ByteArrayInputStream(initialPayload)
        }
        assertNotNull(validFile)

        val emptyResult = manager.cacheAudioStream("ogg", 0L) { ByteArrayInputStream(ByteArray(0)) }
        assertNull(emptyResult)

        val thirtyMbPlusOne = manager.cacheAudioStream("flac", 30L * 1024L * 1024L + 1L) {
            error("Stream should not open when exceeding 30 MB default cap")
        }
        assertNull(thirtyMbPlusOne)

        assertEquals(listOf("active_track.mp3"), cacheDir.listFiles().orEmpty().map(File::getName))
        assertArrayEquals(initialPayload, validFile!!.readBytes())
    }

    @Test
    fun saveArtworkBytesAndResolveValidAudioFileWorkSafely() {
        val cacheDir = tempFolder.newFolder("artwork-and-resolve")
        val manager = LastTrackCacheManager(cacheDir)
        val artworkBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

        val artFile = manager.saveArtworkBytes(artworkBytes)
        assertNotNull(artFile)
        assertArrayEquals(artworkBytes, artFile!!.readBytes())
        assertTrue(cacheDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })

        val emptyFile = File(cacheDir, "empty.mp3").apply { createNewFile() }
        assertNull(manager.resolveValidAudioFile(null))
        assertNull(manager.resolveValidAudioFile(""))
        assertNull(manager.resolveValidAudioFile(File(cacheDir, "missing.mp3").absolutePath))
        assertNull(manager.resolveValidAudioFile(emptyFile.absolutePath))

        val audioFile = manager.cacheAudioStream("mp3", 12L) {
            ByteArrayInputStream(ByteArray(12) { 0x07 })
        }
        assertEquals(audioFile?.absolutePath, manager.resolveValidAudioFile(audioFile?.absolutePath)?.absolutePath)
    }

    @Test
    fun planAroundActiveSplitsSurroundingTracksWithoutDuplicatingActive() {
        val t10 = track(10L)
        val t20 = track(20L)
        val t30 = track(30L)
        val t40 = track(40L)

        val plan = QueueHydrationPlanner.planAroundActive(
            activeTrackId = 20L,
            savedQueueIds = listOf(10L, 20L, 30L, 40L),
            libraryTracks = listOf(t10, t20, t30, t40)
        )

        assertEquals(
            QueueStitchPlan(
                beforeTracks = listOf(t10),
                afterTracks = listOf(t30, t40),
                activeTrackFoundInLibrary = true
            ),
            plan
        )
    }

    @Test
    fun planAroundActivePlacesAvailableTracksAfterWhenCachedTrackDeletedFromLibrary() {
        val t10 = track(10L)
        val t30 = track(30L)

        val plan = QueueHydrationPlanner.planAroundActive(
            activeTrackId = 99L,
            savedQueueIds = listOf(10L, 99L, 30L),
            libraryTracks = listOf(t10, t30)
        )

        assertEquals(
            QueueStitchPlan(
                beforeTracks = emptyList(),
                afterTracks = listOf(t10, t30),
                activeTrackFoundInLibrary = false
            ),
            plan
        )
    }

    @Test
    fun planAroundActiveFallsBackToLibraryOrderWhenSavedIdsUnavailable() {
        val t1 = track(1L)
        val t2 = track(2L)
        val t3 = track(3L)

        val plan = QueueHydrationPlanner.planAroundActive(
            activeTrackId = 2L,
            savedQueueIds = listOf(500L, 600L),
            libraryTracks = listOf(t1, t2, t3)
        )

        assertEquals(
            QueueStitchPlan(
                beforeTracks = listOf(t1),
                afterTracks = listOf(t3),
                activeTrackFoundInLibrary = true
            ),
            plan
        )
    }

    @Test
    fun wakeAutoPlayDeciderEnforcesAllGuards() {
        assertTrue(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = false
            )
        )
        assertFalse(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = false,
                hasValidCache = true,
                externalMediaPlaying = false
            )
        )
        assertFalse(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = false,
                externalMediaPlaying = false
            )
        )
        assertFalse(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = true
            )
        )
        assertFalse(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = true
            )
        )
    }

    @Test
    fun cacheAudioStreamAbortsWhenCancelledMidStreamOrBeforeMoveWithoutTouchingPriorCache() {
        val cacheDir = tempFolder.newFolder("audio-cache-cancelled")
        val manager = LastTrackCacheManager(cacheDir)
        val initialPayload = ByteArray(512) { 0x33 }
        val validFile = manager.cacheAudioStream("flac", initialPayload.size.toLong()) {
            ByteArrayInputStream(initialPayload)
        }
        assertNotNull(validFile)

        // Cancelled mid-stream after emitting first chunk
        var cancelledMidStream = false
        val chunkedStream = object : InputStream() {
            private var reads = 0
            override fun read(): Int = -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                return when (reads++) {
                    0 -> {
                        val size = minOf(len, 128)
                        for (i in 0 until size) b[off + i] = 0x77
                        cancelledMidStream = true
                        size
                    }
                    else -> {
                        val size = minOf(len, 128)
                        for (i in 0 until size) b[off + i] = 0x77
                        size
                    }
                }
            }
        }
        val midStreamResult = manager.cacheAudioStream(
            extension = "mp3",
            sourceSizeBytes = 256L,
            openInput = { chunkedStream },
            isCancelled = { cancelledMidStream }
        )
        assertNull(midStreamResult)
        assertEquals(listOf("active_track.flac"), cacheDir.listFiles().orEmpty().map(File::getName))
        assertArrayEquals(initialPayload, validFile!!.readBytes())

        // Cancelled right after EOF, immediately before atomic move
        var readCount = 0
        var eofReturned = false
        val eofCancelStream = object : InputStream() {
            override fun read(): Int = -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (readCount == 0) {
                    readCount++
                    val size = minOf(len, 128)
                    for (i in 0 until size) b[off + i] = 0x44
                    return size
                }
                eofReturned = true
                return -1
            }
        }
        val beforeMoveResult = manager.cacheAudioStream(
            extension = "mp3",
            sourceSizeBytes = 128L,
            openInput = { eofCancelStream },
            isCancelled = { eofReturned }
        )
        assertNull(beforeMoveResult)
        val remainingFiles = cacheDir.listFiles().orEmpty().toList()
        assertEquals(listOf("active_track.flac"), remainingFiles.map(File::getName))
        assertTrue(remainingFiles.none { it.name.endsWith(".tmp") })
        assertArrayEquals(initialPayload, validFile.readBytes())
    }

    @Test
    fun wakeAutoPlayGuardTracksLifecycleAndExpiresAfterTimeout() {
        val guard = WakeAutoPlayGuard(timeoutMs = 15_000L)

        // Initially not in flight -> wake auto-play allowed
        assertFalse(guard.isInFlight(1_000L))
        assertTrue(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = guard.isInFlight(1_000L)
            )
        )

        // Marked started -> duplicate wake blocked until cleared or expired
        guard.markStarted(1_000L)
        assertTrue(guard.isInFlight(1_000L))
        assertTrue(guard.isInFlight(15_999L))
        assertFalse(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = guard.isInFlight(15_999L)
            )
        )

        // Cleared on playback start, source/manual change, or async failure
        guard.clear()
        assertFalse(guard.isInFlight(2_000L))
        assertTrue(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = guard.isInFlight(2_000L)
            )
        )

        // Expires automatically after timeoutMs and stays cleared
        guard.markStarted(20_000L)
        assertTrue(guard.isInFlight(34_999L))
        assertFalse(guard.isInFlight(35_000L))
        assertFalse(guard.isInFlight(20_500L))
        assertTrue(
            WakeAutoPlayDecider.shouldAutoPlay(
                autoPlayEnabled = true,
                hasValidCache = true,
                externalMediaPlaying = false,
                wakeAlreadyInFlight = guard.isInFlight(35_000L)
            )
        )
    }
}
