package com.driveos.feature.music.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.driveos.feature.music.model.CachedTrackMetadata
import com.driveos.feature.music.model.FolderViewMode
import com.driveos.feature.music.model.MusicSettings
import com.driveos.feature.music.model.RepeatMode
import com.driveos.feature.music.model.SavedPlaybackSession
import com.driveos.feature.music.model.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.driveOsMusicDataStore: DataStore<Preferences> by preferencesDataStore(name = "driveos_music_prefs")

class MusicPreferencesRepository(private val context: Context) {

    private object Keys {
        val IGNORE_SHORT_AUDIO_45S = booleanPreferencesKey("ignore_short_audio_45s")
        val FOLDER_VIEW_MODE = stringPreferencesKey("folder_view_mode")
        val HIDDEN_FOLDERS = stringSetPreferencesKey("hidden_folders")
        val AUTO_PLAY_ON_WAKE = booleanPreferencesKey("auto_play_on_wake")
        val ALBUM_GRADIENT_IN_PLAYER = booleanPreferencesKey("album_gradient_in_player")
        val KEEP_SCREEN_ON_IN_PLAYER = booleanPreferencesKey("keep_screen_on_in_player")

        val FAVORITES = stringSetPreferencesKey("favorites")
        val SORT_ORDER = stringPreferencesKey("sort_order")

        val LAST_TRACK_ID = longPreferencesKey("last_track_id")
        val LAST_QUEUE_IDS = stringPreferencesKey("last_queue_ids")
        val LAST_CONTEXT_LABEL = stringPreferencesKey("last_context_label")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")

        val CACHED_TRACK_ID = longPreferencesKey("cached_track_id")
        val CACHED_TRACK_TITLE = stringPreferencesKey("cached_track_title")
        val CACHED_TRACK_ARTIST = stringPreferencesKey("cached_track_artist")
        val CACHED_TRACK_ALBUM = stringPreferencesKey("cached_track_album")
        val CACHED_TRACK_DURATION_MS = longPreferencesKey("cached_track_duration_ms")
        val CACHED_TRACK_ORIGINAL_URI = stringPreferencesKey("cached_track_original_uri")
        val CACHED_TRACK_AUDIO_PATH = stringPreferencesKey("cached_track_audio_path")
        val CACHED_TRACK_ARTWORK_PATH = stringPreferencesKey("cached_track_artwork_path")
        val CACHED_TRACK_ACCENT_COLOR = intPreferencesKey("cached_track_accent_color")
        val CACHED_TRACK_SECONDARY_ACCENT_COLOR = intPreferencesKey("cached_track_secondary_accent_color")
    }

    val settingsFlow: Flow<MusicSettings> = context.driveOsMusicDataStore.data.map { prefs ->
        MusicSettings(
            ignoreShortAudio45s = prefs[Keys.IGNORE_SHORT_AUDIO_45S] ?: true,
            folderViewMode = prefs[Keys.FOLDER_VIEW_MODE]
                ?.let { runCatching { FolderViewMode.valueOf(it) }.getOrNull() }
                ?: FolderViewMode.DIRECT,
            hiddenFolders = prefs[Keys.HIDDEN_FOLDERS] ?: emptySet(),
            autoPlayOnWake = prefs[Keys.AUTO_PLAY_ON_WAKE] ?: true,
            albumGradientInPlayer = prefs[Keys.ALBUM_GRADIENT_IN_PLAYER] ?: true,
            keepScreenOnInPlayer = prefs[Keys.KEEP_SCREEN_ON_IN_PLAYER] ?: true
        )
    }

    val favoritesFlow: Flow<Set<Long>> = context.driveOsMusicDataStore.data.map { prefs ->
        (prefs[Keys.FAVORITES] ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()
    }

    val sortOrderFlow: Flow<SortOrder> = context.driveOsMusicDataStore.data.map { prefs ->
        prefs[Keys.SORT_ORDER]
            ?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() }
            ?: SortOrder.TITLE
    }

    val savedSessionFlow: Flow<SavedPlaybackSession> = context.driveOsMusicDataStore.data.map { prefs ->
        val rawQueue = prefs[Keys.LAST_QUEUE_IDS].orEmpty()
        val queueIds = if (rawQueue.isBlank()) {
            emptyList()
        } else {
            rawQueue.split(',').mapNotNull { it.trim().toLongOrNull() }
        }
        SavedPlaybackSession(
            trackId = prefs[Keys.LAST_TRACK_ID]?.takeIf { it > 0L },
            queueTrackIds = queueIds,
            contextLabel = prefs[Keys.LAST_CONTEXT_LABEL] ?: "Todas as músicas",
            positionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = prefs[Keys.REPEAT_MODE]
                ?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
                ?: RepeatMode.OFF,
            cachedTrack = readCachedTrack(prefs)
        )
    }

    suspend fun getSettings(): MusicSettings = settingsFlow.first()

    suspend fun getSavedSession(): SavedPlaybackSession = savedSessionFlow.first()

    suspend fun setIgnoreShortAudio45s(enabled: Boolean) {
        context.driveOsMusicDataStore.edit { it[Keys.IGNORE_SHORT_AUDIO_45S] = enabled }
    }

    suspend fun setFolderViewMode(mode: FolderViewMode) {
        context.driveOsMusicDataStore.edit { it[Keys.FOLDER_VIEW_MODE] = mode.name }
    }

    suspend fun hideFolder(path: String) {
        context.driveOsMusicDataStore.edit { prefs ->
            val updated = (prefs[Keys.HIDDEN_FOLDERS] ?: emptySet()) + path
            prefs[Keys.HIDDEN_FOLDERS] = updated
        }
    }

    suspend fun restoreFolder(path: String) {
        context.driveOsMusicDataStore.edit { prefs ->
            val updated = (prefs[Keys.HIDDEN_FOLDERS] ?: emptySet()) - path
            prefs[Keys.HIDDEN_FOLDERS] = updated
        }
    }

    suspend fun setAutoPlayOnWake(enabled: Boolean) {
        context.driveOsMusicDataStore.edit { it[Keys.AUTO_PLAY_ON_WAKE] = enabled }
    }

    suspend fun setAlbumGradientInPlayer(enabled: Boolean) {
        context.driveOsMusicDataStore.edit { it[Keys.ALBUM_GRADIENT_IN_PLAYER] = enabled }
    }

    suspend fun setKeepScreenOnInPlayer(enabled: Boolean) {
        context.driveOsMusicDataStore.edit { it[Keys.KEEP_SCREEN_ON_IN_PLAYER] = enabled }
    }

    suspend fun toggleFavorite(trackId: Long) {
        val key = trackId.toString()
        context.driveOsMusicDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES] ?: emptySet()
            prefs[Keys.FAVORITES] = if (key in current) current - key else current + key
        }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.driveOsMusicDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun savePlaybackSession(session: SavedPlaybackSession) {
        context.driveOsMusicDataStore.edit { prefs ->
            if (session.trackId != null && session.trackId > 0L) {
                prefs[Keys.LAST_TRACK_ID] = session.trackId
            }
            prefs[Keys.LAST_QUEUE_IDS] = session.queueTrackIds.joinToString(",")
            prefs[Keys.LAST_CONTEXT_LABEL] = session.contextLabel
            prefs[Keys.LAST_POSITION_MS] = session.positionMs.coerceAtLeast(0L)
            prefs[Keys.SHUFFLE_ENABLED] = session.shuffleEnabled
            prefs[Keys.REPEAT_MODE] = session.repeatMode.name
            // Preserve existing cached track metadata on routine session/position saves unless explicitly provided.
            session.cachedTrack?.let { writeCachedTrack(prefs, it) }
        }
    }

    suspend fun saveCachedTrack(meta: CachedTrackMetadata?) {
        context.driveOsMusicDataStore.edit { prefs ->
            if (meta != null) {
                writeCachedTrack(prefs, meta)
            } else {
                clearCachedTrack(prefs)
            }
        }
    }

    private fun readCachedTrack(prefs: Preferences): CachedTrackMetadata? {
        val trackId = prefs[Keys.CACHED_TRACK_ID]?.takeIf { it > 0L } ?: return null
        val audioPath = prefs[Keys.CACHED_TRACK_AUDIO_PATH]?.takeIf { it.isNotBlank() } ?: return null
        return CachedTrackMetadata(
            trackId = trackId,
            title = prefs[Keys.CACHED_TRACK_TITLE].orEmpty(),
            artist = prefs[Keys.CACHED_TRACK_ARTIST].orEmpty(),
            album = prefs[Keys.CACHED_TRACK_ALBUM].orEmpty(),
            durationMs = (prefs[Keys.CACHED_TRACK_DURATION_MS] ?: 0L).coerceAtLeast(0L),
            originalContentUri = prefs[Keys.CACHED_TRACK_ORIGINAL_URI].orEmpty(),
            cachedAudioPath = audioPath,
            cachedArtworkPath = prefs[Keys.CACHED_TRACK_ARTWORK_PATH]?.takeIf { it.isNotBlank() },
            accentColor = prefs[Keys.CACHED_TRACK_ACCENT_COLOR],
            secondaryAccentColor = prefs[Keys.CACHED_TRACK_SECONDARY_ACCENT_COLOR]
        )
    }

    private fun writeCachedTrack(prefs: MutablePreferences, meta: CachedTrackMetadata) {
        prefs[Keys.CACHED_TRACK_ID] = meta.trackId
        prefs[Keys.CACHED_TRACK_TITLE] = meta.title
        prefs[Keys.CACHED_TRACK_ARTIST] = meta.artist
        prefs[Keys.CACHED_TRACK_ALBUM] = meta.album
        prefs[Keys.CACHED_TRACK_DURATION_MS] = meta.durationMs.coerceAtLeast(0L)
        prefs[Keys.CACHED_TRACK_ORIGINAL_URI] = meta.originalContentUri
        prefs[Keys.CACHED_TRACK_AUDIO_PATH] = meta.cachedAudioPath
        if (!meta.cachedArtworkPath.isNullOrBlank()) {
            prefs[Keys.CACHED_TRACK_ARTWORK_PATH] = meta.cachedArtworkPath
        } else {
            prefs.remove(Keys.CACHED_TRACK_ARTWORK_PATH)
        }
        if (meta.accentColor != null) {
            prefs[Keys.CACHED_TRACK_ACCENT_COLOR] = meta.accentColor
        } else {
            prefs.remove(Keys.CACHED_TRACK_ACCENT_COLOR)
        }
        if (meta.secondaryAccentColor != null) {
            prefs[Keys.CACHED_TRACK_SECONDARY_ACCENT_COLOR] = meta.secondaryAccentColor
        } else {
            prefs.remove(Keys.CACHED_TRACK_SECONDARY_ACCENT_COLOR)
        }
    }

    private fun clearCachedTrack(prefs: MutablePreferences) {
        prefs.remove(Keys.CACHED_TRACK_ID)
        prefs.remove(Keys.CACHED_TRACK_TITLE)
        prefs.remove(Keys.CACHED_TRACK_ARTIST)
        prefs.remove(Keys.CACHED_TRACK_ALBUM)
        prefs.remove(Keys.CACHED_TRACK_DURATION_MS)
        prefs.remove(Keys.CACHED_TRACK_ORIGINAL_URI)
        prefs.remove(Keys.CACHED_TRACK_AUDIO_PATH)
        prefs.remove(Keys.CACHED_TRACK_ARTWORK_PATH)
        prefs.remove(Keys.CACHED_TRACK_ACCENT_COLOR)
        prefs.remove(Keys.CACHED_TRACK_SECONDARY_ACCENT_COLOR)
    }
}
