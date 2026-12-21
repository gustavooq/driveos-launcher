package com.driveos.feature.music.data

import com.driveos.feature.music.model.AlbumGroup
import com.driveos.feature.music.model.ArtistGroup
import com.driveos.feature.music.model.MusicFolder
import com.driveos.feature.music.model.MusicSettings
import com.driveos.feature.music.model.SortOrder
import com.driveos.feature.music.model.Track
import com.driveos.feature.music.model.TreeEntry
import java.text.Normalizer
import java.util.Locale

data class FolderPathInfo(
    val folderPath: String,
    val folderName: String,
    val storageLabel: String
)

object LibraryLogic {
    const val SHORT_AUDIO_THRESHOLD_MS: Long = 45_000L
    const val INTERNAL_STORAGE_LABEL = "Armazenamento Interno"
    const val EXTERNAL_STORAGE_LABEL = "Armazenamento Externo"

    private val SYSTEM_SEGMENTS = setOf("notifications", "ringtones", "alarms")
    private val COMBINING_MARKS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun normalizeForSearch(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        return COMBINING_MARKS_REGEX.replace(decomposed, "").lowercase(Locale.ROOT).trim()
    }

    fun isSystemAudioPath(folderPath: String): Boolean {
        val segments = folderPath.replace('\\', '/')
            .split('/')
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
        return segments.any { it in SYSTEM_SEGMENTS }
    }

    fun extractFolderInfo(relativePath: String?, legacyDataPath: String?): FolderPathInfo {
        val normalizedLegacy = legacyDataPath?.replace('\\', '/').orEmpty()
        val isExternal = normalizedLegacy.startsWith("/storage/", ignoreCase = true) &&
            !normalizedLegacy.startsWith("/storage/emulated/", ignoreCase = true) &&
            !normalizedLegacy.startsWith("/storage/self/", ignoreCase = true)
        val storageLabel = if (isExternal) EXTERNAL_STORAGE_LABEL else INTERNAL_STORAGE_LABEL

        val cleanedRelative = relativePath
            ?.replace('\\', '/')
            ?.trim('/')
            ?.takeIf { it.isNotEmpty() }

        val folderPath = cleanedRelative ?: run {
            val parent = normalizedLegacy.substringBeforeLast('/', "")
            when {
                parent.contains("/emulated/", ignoreCase = true) -> {
                    val afterEmulated = parent.substringAfter("/emulated/")
                    afterEmulated.substringAfter('/', "").trim('/')
                }
                isExternal -> {
                    val afterStorage = parent.removePrefix("/storage/")
                    afterStorage.substringAfter('/', "").trim('/')
                }
                else -> parent.trim('/')
            }
        }.ifEmpty { "Raiz" }

        val folderName = folderPath.substringAfterLast('/').ifEmpty { folderPath }
        return FolderPathInfo(
            folderPath = folderPath,
            folderName = folderName,
            storageLabel = storageLabel
        )
    }

    fun filterTracks(
        tracks: List<Track>,
        settings: MusicSettings,
        query: String = "",
        favoritesOnly: Boolean = false,
        favoriteIds: Set<Long> = emptySet()
    ): List<Track> {
        val normalizedQuery = normalizeForSearch(query)
        return tracks.filter { track ->
            if (isSystemAudioPath(track.folderPath)) return@filter false
            if (track.folderPath in settings.hiddenFolders) return@filter false
            if (settings.ignoreShortAudio45s && track.durationMs < SHORT_AUDIO_THRESHOLD_MS) return@filter false
            if (favoritesOnly && track.id !in favoriteIds) return@filter false
            if (normalizedQuery.isNotEmpty()) {
                val matches = normalizeForSearch(track.title).contains(normalizedQuery) ||
                    normalizeForSearch(track.artist).contains(normalizedQuery) ||
                    normalizeForSearch(track.album).contains(normalizedQuery) ||
                    normalizeForSearch(track.folderName).contains(normalizedQuery)
                if (!matches) return@filter false
            }
            true
        }
    }

    fun sortTracks(tracks: List<Track>, sortOrder: SortOrder): List<Track> {
        return when (sortOrder) {
            SortOrder.TITLE -> tracks.sortedWith(
                compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
            SortOrder.ARTIST -> tracks.sortedWith(
                compareBy<Track, String>(String.CASE_INSENSITIVE_ORDER) { it.artist }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
                    .thenBy { it.trackNumber }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
            SortOrder.RECENT -> tracks.sortedWith(
                compareByDescending<Track> { it.dateAddedSec }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
        }
    }

    fun groupFolders(tracks: List<Track>): List<MusicFolder> {
        return tracks
            .groupBy { it.storageLabel to it.folderPath }
            .values
            .map { folderTracks ->
                val sample = folderTracks.first()
                MusicFolder(
                    path = sample.folderPath,
                    name = sample.folderName,
                    storageLabel = sample.storageLabel,
                    trackCount = folderTracks.size,
                    sampleTrackId = sample.id,
                    sampleContentUri = sample.contentUri,
                    sampleArtworkUri = sample.artworkUri
                )
            }
            .sortedWith(
                compareBy<MusicFolder, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.path }
            )
    }

    /**
     * Groups all non-system folders detected on the device regardless of hidden/duration filters,
     * so Settings can display folders to hide or restore.
     */
    fun groupAllDetectedFolders(rawTracks: List<Track>): List<MusicFolder> {
        val nonSystem = rawTracks.filterNot { isSystemAudioPath(it.folderPath) }
        return groupFolders(nonSystem)
    }

    /**
     * Aggregates folders sharing the same relative path across storages (e.g., internal + USB),
     * matching hidden-folder persistence which is keyed by path.
     */
    fun aggregateFoldersByPath(folders: List<MusicFolder>): List<MusicFolder> {
        return folders
            .groupBy { it.path }
            .values
            .map { group ->
                val first = group.first()
                val storages = group
                    .map { it.storageLabel }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .sortedWith(String.CASE_INSENSITIVE_ORDER)
                    .joinToString(" • ")
                first.copy(
                    storageLabel = storages,
                    trackCount = group.sumOf { it.trackCount }
                )
            }
            .sortedWith(
                compareBy<MusicFolder, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.path }
            )
    }

    fun groupAlbums(tracks: List<Track>): List<AlbumGroup> {
        return tracks
            .groupBy { it.album }
            .values
            .map { albumTracks ->
                val sample = albumTracks.first()
                AlbumGroup(
                    name = sample.album,
                    artist = sample.artist,
                    sampleTrackId = sample.id,
                    sampleContentUri = sample.contentUri,
                    sampleArtworkUri = sample.artworkUri,
                    trackCount = albumTracks.size
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    fun groupArtists(tracks: List<Track>): List<ArtistGroup> {
        return tracks
            .groupBy { it.artist }
            .map { (artist, artistTracks) ->
                ArtistGroup(name = artist, trackCount = artistTracks.size)
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    /**
     * Builds hierarchical navigation entries for Pastas tree mode.
     * - Depth 0: distinct storage labels (e.g., "Armazenamento Interno", "Armazenamento Externo").
     * - Depth >= 1: relative directory segments or leaf MusicFolder items under the current path.
     */
    fun buildTreeEntries(folders: List<MusicFolder>, treePath: List<String>): List<TreeEntry> {
        if (folders.isEmpty()) return emptyList()

        if (treePath.isEmpty()) {
            return folders
                .groupBy { it.storageLabel }
                .entries
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.key })
                .map { (storage, storageFolders) ->
                    TreeEntry.DirectoryNode(
                        segment = storage,
                        folderCount = storageFolders.size,
                        trackCount = storageFolders.sumOf { it.trackCount }
                    )
                }
        }

        val storage = treePath.first()
        val subSegments = treePath.drop(1)
        val prefix = if (subSegments.isEmpty()) "" else subSegments.joinToString("/") + "/"

        val matchingFolders = folders.filter { folder ->
            folder.storageLabel == storage && (prefix.isEmpty() || folder.path.startsWith(prefix))
        }

        val directLeaves = mutableListOf<TreeEntry.LeafFolderNode>()
        val childDirs = linkedMapOf<String, MutableList<MusicFolder>>()

        for (folder in matchingFolders) {
            val remainder = if (prefix.isEmpty()) folder.path else folder.path.removePrefix(prefix)
            if (remainder.isEmpty() || !remainder.contains('/')) {
                directLeaves.add(TreeEntry.LeafFolderNode(folder))
            } else {
                val nextSeg = remainder.substringBefore('/')
                childDirs.getOrPut(nextSeg) { mutableListOf() }.add(folder)
            }
        }

        val directoryNodes = childDirs.entries
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.key })
            .map { (segment, list) ->
                TreeEntry.DirectoryNode(
                    segment = segment,
                    folderCount = list.size,
                    trackCount = list.sumOf { it.trackCount }
                )
            }

        val sortedLeaves = directLeaves.sortedWith(
            compareBy(String.CASE_INSENSITIVE_ORDER) { it.folder.name }
        )

        return directoryNodes + sortedLeaves
    }
}
