package com.driveos.feature.music

import com.driveos.feature.music.data.LibraryLogic
import com.driveos.feature.music.model.MusicSettings
import com.driveos.feature.music.model.SortOrder
import com.driveos.feature.music.model.Track
import com.driveos.feature.music.model.TreeEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryLogicTest {

    private fun track(
        id: Long,
        title: String,
        artist: String = "Artista",
        album: String = "Álbum",
        durationMs: Long = 180_000L,
        folderPath: String = "Music/Rock",
        folderName: String = "Rock",
        storageLabel: String = LibraryLogic.INTERNAL_STORAGE_LABEL,
        dateAddedSec: Long = 100L
    ) = Track(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = id,
        artworkUri = "content://media/external/audio/albumart/$id",
        durationMs = durationMs,
        folderPath = folderPath,
        folderName = folderName,
        storageLabel = storageLabel,
        dateAddedSec = dateAddedSec,
        trackNumber = id.toInt()
    )

    @Test
    fun normalizeAndSearchIgnoresAccentsAndCase() {
        val sample = listOf(
            track(1, "Coração de Estrada", artist = "João & Mateus", album = "Sertão"),
            track(2, "Midnight Drive", artist = "Pulse 320", album = "Neon")
        )
        val filtered = LibraryLogic.filterTracks(sample, MusicSettings(), query = "CORACAO")
        assertEquals(listOf(1L), filtered.map { it.id })

        val byArtist = LibraryLogic.filterTracks(sample, MusicSettings(), query = "joao")
        assertEquals(listOf(1L), byArtist.map { it.id })
    }

    @Test
    fun shortAudio45sToggleFiltersCorrectly() {
        val sample = listOf(
            track(1, "Vinheta Curta", durationMs = 22_000L),
            track(2, "Música Completa", durationMs = 200_000L),
            track(3, "Exato 45s", durationMs = 45_000L)
        )
        val enabled = LibraryLogic.filterTracks(sample, MusicSettings(ignoreShortAudio45s = true))
        assertEquals(listOf(2L, 3L), enabled.map { it.id })

        val disabled = LibraryLogic.filterTracks(sample, MusicSettings(ignoreShortAudio45s = false))
        assertEquals(listOf(1L, 2L, 3L), disabled.map { it.id })
    }

    @Test
    fun excludesSystemPathsAndHiddenFolders() {
        val sample = listOf(
            track(1, "Toque", folderPath = "Ringtones", folderName = "Ringtones"),
            track(2, "Notificação", folderPath = "Media/Notifications", folderName = "Notifications"),
            track(3, "WhatsApp", folderPath = "WhatsApp/Media/WhatsApp Audio", folderName = "WhatsApp Audio"),
            track(4, "Rock", folderPath = "Music/Rock", folderName = "Rock")
        )
        assertTrue(LibraryLogic.isSystemAudioPath("Ringtones"))
        assertFalse(LibraryLogic.isSystemAudioPath("Music/Rock"))

        val settings = MusicSettings(hiddenFolders = setOf("WhatsApp/Media/WhatsApp Audio"))
        val filtered = LibraryLogic.filterTracks(sample, settings)
        assertEquals(listOf(4L), filtered.map { it.id })

        // Detected folders excludes system audio only, keeping hidden folders visible in Settings
        val detected = LibraryLogic.groupAllDetectedFolders(sample)
        assertEquals(setOf("Music/Rock", "WhatsApp/Media/WhatsApp Audio"), detected.map { it.path }.toSet())
    }

    @Test
    fun sortOrdersWorkDeterministically() {
        val sample = listOf(
            track(1, "Zebra", artist = "B", dateAddedSec = 10),
            track(2, "Alfa", artist = "C", dateAddedSec = 30),
            track(3, "Meio", artist = "A", dateAddedSec = 20)
        )
        assertEquals(listOf(2L, 3L, 1L), LibraryLogic.sortTracks(sample, SortOrder.TITLE).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), LibraryLogic.sortTracks(sample, SortOrder.ARTIST).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), LibraryLogic.sortTracks(sample, SortOrder.RECENT).map { it.id })
    }

    @Test
    fun buildsHierarchicalTreeEntries() {
        val sample = listOf(
            track(1, "A", folderPath = "Music/Rock", folderName = "Rock"),
            track(2, "B", folderPath = "Music/Pop", folderName = "Pop"),
            track(3, "C", folderPath = "Sertanejo", folderName = "Sertanejo", storageLabel = LibraryLogic.EXTERNAL_STORAGE_LABEL)
        )
        val folders = LibraryLogic.groupFolders(sample)

        val root = LibraryLogic.buildTreeEntries(folders, emptyList())
        assertEquals(2, root.size)
        assertTrue(root[0] is TreeEntry.DirectoryNode)

        val internal = LibraryLogic.buildTreeEntries(folders, listOf(LibraryLogic.INTERNAL_STORAGE_LABEL))
        assertEquals(1, internal.size)
        val musicDir = internal[0] as TreeEntry.DirectoryNode
        assertEquals("Music", musicDir.segment)
        assertEquals(2, musicDir.folderCount)

        val musicLeaves = LibraryLogic.buildTreeEntries(folders, listOf(LibraryLogic.INTERNAL_STORAGE_LABEL, "Music"))
        assertEquals(2, musicLeaves.size)
        assertTrue(musicLeaves.all { it is TreeEntry.LeafFolderNode })
    }

    @Test
    fun aggregatesDuplicateFolderPathsAcrossStorages() {
        val sample = listOf(
            track(1, "A", folderPath = "Music", folderName = "Music", storageLabel = LibraryLogic.INTERNAL_STORAGE_LABEL),
            track(2, "B", folderPath = "Music", folderName = "Music", storageLabel = LibraryLogic.INTERNAL_STORAGE_LABEL),
            track(3, "C", folderPath = "Music", folderName = "Music", storageLabel = LibraryLogic.EXTERNAL_STORAGE_LABEL),
            track(4, "D", folderPath = "Podcasts", folderName = "Podcasts", storageLabel = LibraryLogic.EXTERNAL_STORAGE_LABEL)
        )
        val rawFolders = LibraryLogic.groupAllDetectedFolders(sample)
        assertEquals(3, rawFolders.size)

        val aggregated = LibraryLogic.aggregateFoldersByPath(rawFolders)
        assertEquals(2, aggregated.size)
        assertEquals(listOf("Music", "Podcasts"), aggregated.map { it.path })

        val music = aggregated.first { it.path == "Music" }
        assertEquals(3, music.trackCount)
        assertEquals("${LibraryLogic.EXTERNAL_STORAGE_LABEL} • ${LibraryLogic.INTERNAL_STORAGE_LABEL}", music.storageLabel)
    }
}
