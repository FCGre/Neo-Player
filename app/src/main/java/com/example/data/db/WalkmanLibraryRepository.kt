package com.example.data.db

import android.content.Context
import com.example.data.KuroDeckPreferences
import com.example.data.RealWaveformExtractor
import com.example.data.TrackIndexCache
import com.example.data.WalkmanBackupPayload
import com.example.model.AudioTrack
import com.example.model.TrackBookmark
import com.example.model.TrackPlayStat
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist
import com.example.util.WalkmanDiagnostics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Unified local Room SQLite repository for structured Walkman library data
 * (playlists, bookmarks, tag overrides, listening stats, and cached LRCLIB lyrics).
 * Automatically migrates legacy DataStore string-sets on first run with zero data loss.
 */
class WalkmanLibraryRepository(
    private val dao: WalkmanDao,
    private val legacyPrefs: KuroDeckPreferences? = null
) {

    val playlistsFlow: Flow<List<UserPlaylist>> =
        dao.observePlaylists().map { list -> list.map { it.toDomain() } }

    val bookmarksFlow: Flow<List<TrackBookmark>> =
        dao.observeBookmarks().map { list -> list.map { it.toDomain() } }

    val tagOverridesFlow: Flow<Map<String, TrackTagOverride>> =
        dao.observeTagOverrides().map { list -> list.associate { it.trackId to it.toDomain() } }

    val playStatsFlow: Flow<Map<String, TrackPlayStat>> =
        dao.observePlayStats().map { list -> list.associate { it.trackId to it.toDomain() } }

    suspend fun migrateFromDataStoreIfNeeded() {
        val prefs = legacyPrefs ?: return
        if (prefs.isRoomMigrationCompleted()) return

        runCatching {
            val legacyPlaylists = prefs.userPlaylistsFlow.first()
            if (legacyPlaylists.isNotEmpty() && dao.getAllPlaylists().isEmpty()) {
                dao.upsertPlaylists(legacyPlaylists.map(UserPlaylistEntity::fromDomain))
            }

            val legacyBookmarks = prefs.bookmarksFlow.first()
            if (legacyBookmarks.isNotEmpty() && dao.getAllBookmarks().isEmpty()) {
                dao.upsertBookmarks(legacyBookmarks.map(TrackBookmarkEntity::fromDomain))
            }

            val legacyOverrides = prefs.tagOverridesFlow.first().values.toList()
            if (legacyOverrides.isNotEmpty() && dao.getAllTagOverrides().isEmpty()) {
                dao.upsertTagOverrides(legacyOverrides.map(TrackTagOverrideEntity::fromDomain))
            }

            val legacyStats = prefs.playStatsFlow.first().values.toList()
            if (legacyStats.isNotEmpty() && dao.getAllPlayStats().isEmpty()) {
                dao.upsertPlayStats(legacyStats.map(TrackPlayStatEntity::fromDomain))
            }

            prefs.markRoomMigrationCompleted()
            WalkmanDiagnostics.log(
                "ROOM",
                "Migrated legacy DataStore -> SQLite (${legacyPlaylists.size} playlists, ${legacyBookmarks.size} bookmarks, ${legacyOverrides.size} tags, ${legacyStats.size} stats)"
            )
        }.onFailure { err ->
            WalkmanDiagnostics.log("ROOM", "Migration warning: ${err.message}")
        }
    }

    suspend fun getAllPlaylists(): List<UserPlaylist> = dao.getAllPlaylists().map { it.toDomain() }

    suspend fun saveAllPlaylists(playlists: List<UserPlaylist>) {
        dao.replaceAllPlaylists(playlists.map(UserPlaylistEntity::fromDomain))
    }

    suspend fun upsertPlaylist(playlist: UserPlaylist) {
        dao.upsertPlaylist(UserPlaylistEntity.fromDomain(playlist))
    }

    suspend fun deletePlaylist(playlistId: String) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun getAllBookmarks(): List<TrackBookmark> = dao.getAllBookmarks().map { it.toDomain() }

    suspend fun saveAllBookmarks(bookmarks: List<TrackBookmark>) {
        dao.replaceAllBookmarks(bookmarks.map(TrackBookmarkEntity::fromDomain))
    }

    suspend fun upsertBookmark(bookmark: TrackBookmark) {
        dao.upsertBookmark(TrackBookmarkEntity.fromDomain(bookmark))
    }

    suspend fun deleteBookmark(bookmarkId: String) {
        dao.deleteBookmark(bookmarkId)
    }

    suspend fun getAllTagOverrides(): Map<String, TrackTagOverride> =
        dao.getAllTagOverrides().associate { it.trackId to it.toDomain() }

    suspend fun saveTagOverride(override: TrackTagOverride) {
        dao.upsertTagOverride(TrackTagOverrideEntity.fromDomain(override))
    }

    suspend fun clearTagOverride(trackId: String) {
        dao.deleteTagOverride(trackId)
    }

    suspend fun getAllPlayStats(): Map<String, TrackPlayStat> =
        dao.getAllPlayStats().associate { it.trackId to it.toDomain() }

    suspend fun recordTrackPlayStat(
        trackId: String,
        incrementPlay: Boolean,
        addListenedMs: Long
    ): TrackPlayStat {
        val prev = dao.getPlayStat(trackId)?.toDomain() ?: TrackPlayStat(trackId = trackId)
        val updated = prev.copy(
            playCount = prev.playCount + if (incrementPlay) 1 else 0,
            totalListenedMs = prev.totalListenedMs + addListenedMs.coerceAtLeast(0L),
            lastPlayedEpochMs = if (incrementPlay || prev.lastPlayedEpochMs == 0L) {
                System.currentTimeMillis()
            } else {
                prev.lastPlayedEpochMs
            }
        )
        dao.upsertPlayStat(TrackPlayStatEntity.fromDomain(updated))
        return updated
    }

    suspend fun getCachedLyrics(trackId: String): CachedLyricsEntity? = dao.getCachedLyrics(trackId)

    suspend fun saveCachedLyrics(trackId: String, rawLrc: String, sourceLabel: String) {
        dao.upsertCachedLyrics(
            CachedLyricsEntity(
                trackId = trackId,
                rawLrc = rawLrc,
                sourceLabel = sourceLabel,
                fetchedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearCachedLyrics() {
        dao.clearCachedLyrics()
    }

    suspend fun loadCachedTracks(context: Context): List<AudioTrack> {
        return runCatching {
            RealWaveformExtractor.ensureLoaded(context)
            val fromRoom = dao.getAllCachedTracks()
            if (fromRoom.isNotEmpty()) {
                return@runCatching fromRoom.map { it.toDomain() }
            }
            val legacy = TrackIndexCache.loadCachedTracks(context)
            if (legacy.isNotEmpty()) {
                dao.replaceAllCachedTracks(
                    legacy.filter { !it.isCueChapter }.take(5000).map { CachedTrackEntity.fromDomain(it) }
                )
                TrackIndexCache.clear(context)
                WalkmanDiagnostics.log("ROOM", "Migrated ${legacy.size} tracks from binary cache -> SQLite FTS4")
            }
            legacy
        }.getOrElse { TrackIndexCache.loadCachedTracks(context) }
    }

    suspend fun saveCachedTracks(tracks: List<AudioTrack>) {
        runCatching {
            val entities = tracks
                .asSequence()
                .filter { !it.isCueChapter }
                .take(5000)
                .map { CachedTrackEntity.fromDomain(it) }
                .toList()
            dao.replaceAllCachedTracks(entities)
        }
    }

    suspend fun patchCachedTrack(track: AudioTrack) {
        if (track.isCueChapter) return
        runCatching {
            dao.upsertCachedTrack(CachedTrackEntity.fromDomain(track))
        }
    }

    suspend fun searchCachedTracksFts(query: String): List<AudioTrack> {
        val tokens = query.trim()
            .split(Regex("\\s+"))
            .map { token -> token.replace(Regex("[^\\p{L}\\p{N}_]"), "") }
            .filter { it.length >= 2 }
        if (tokens.isEmpty()) return emptyList()
        val ftsExpr = tokens.joinToString(" AND ") { "$it*" }
        return runCatching {
            dao.searchCachedTracksFts(ftsExpr).map { it.toDomain() }
        }.getOrDefault(emptyList())
    }

    suspend fun deleteCachedTracksByIds(trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        runCatching {
            trackIds.chunked(200).forEach { chunk ->
                dao.deleteCachedTracksByIds(chunk)
            }
        }
    }

    suspend fun clearCachedTracks() {
        runCatching { dao.clearCachedTracks() }
    }

    suspend fun restoreFromBackup(payload: WalkmanBackupPayload) {
        dao.replaceAllPlaylists(payload.playlists.map(UserPlaylistEntity::fromDomain))
        dao.replaceAllBookmarks(payload.bookmarks.map(TrackBookmarkEntity::fromDomain))
        dao.replaceAllTagOverrides(payload.tagOverrides.values.map(TrackTagOverrideEntity::fromDomain))
    }
}
