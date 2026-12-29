package com.driveos.feature.music.model

data class Track(
    val id: Long,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val artworkUri: String,
    val durationMs: Long,
    val folderPath: String,
    val folderName: String,
    val storageLabel: String,
    val dateAddedSec: Long,
    val trackNumber: Int
)

data class MusicFolder(
    val path: String,
    val name: String,
    val storageLabel: String,
    val trackCount: Int,
    val sampleTrackId: Long?,
    val sampleContentUri: String?,
    val sampleArtworkUri: String?
)

data class AlbumGroup(
    val name: String,
    val artist: String,
    val sampleTrackId: Long?,
    val sampleContentUri: String?,
    val sampleArtworkUri: String?,
    val trackCount: Int
)

data class ArtistGroup(
    val name: String,
    val trackCount: Int
)

enum class LibraryTab(val label: String) {
    SONGS("Músicas"),
    FOLDERS("Pastas"),
    ALBUMS("Álbuns"),
    FAVORITES("Favoritos"),
    ARTISTS("Artistas")
}

enum class SortOrder(val label: String) {
    TITLE("Título"),
    ARTIST("Artista"),
    RECENT("Recentes")
}

enum class FolderViewMode {
    DIRECT,
    TREE
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE;

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}

enum class AppScreen {
    PLAYER,
    LIBRARY
}

data class MusicSettings(
    val ignoreShortAudio45s: Boolean = true,
    val folderViewMode: FolderViewMode = FolderViewMode.DIRECT,
    val hiddenFolders: Set<String> = emptySet(),
    val autoPlayOnWake: Boolean = true,
    val albumGradientInPlayer: Boolean = true,
    val keepScreenOnInPlayer: Boolean = true
)

data class CachedTrackMetadata(
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val originalContentUri: String,
    val cachedAudioPath: String,
    val cachedArtworkPath: String?,
    val accentColor: Int?,
    val secondaryAccentColor: Int?
)

data class SavedPlaybackSession(
    val trackId: Long? = null,
    val queueTrackIds: List<Long> = emptyList(),
    val contextLabel: String = "Todas as músicas",
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val cachedTrack: CachedTrackMetadata? = null
)

sealed interface TreeEntry {
    data class DirectoryNode(
        val segment: String,
        val folderCount: Int,
        val trackCount: Int
    ) : TreeEntry

    data class LeafFolderNode(
        val folder: MusicFolder
    ) : TreeEntry
}

sealed interface LibraryDrillDown {
    val label: String

    data class Folder(val path: String, override val label: String) : LibraryDrillDown
    data class Album(val name: String, override val label: String = name) : LibraryDrillDown
    data class Artist(val name: String, override val label: String = name) : LibraryDrillDown
}
