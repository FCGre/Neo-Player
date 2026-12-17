package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WalkmanDao {

    // --- Playlists ---
    @Query("SELECT * FROM user_playlists ORDER BY LOWER(name) ASC")
    fun observePlaylists(): Flow<List<UserPlaylistEntity>>

    @Query("SELECT * FROM user_playlists ORDER BY LOWER(name) ASC")
    suspend fun getAllPlaylists(): List<UserPlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(entity: UserPlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylists(entities: List<UserPlaylistEntity>)

    @Query("DELETE FROM user_playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("DELETE FROM user_playlists")
    suspend fun clearPlaylists()

    @Transaction
    suspend fun replaceAllPlaylists(entities: List<UserPlaylistEntity>) {
        clearPlaylists()
        if (entities.isNotEmpty()) upsertPlaylists(entities)
    }

    // --- Bookmarks ---
    @Query("SELECT * FROM track_bookmarks ORDER BY positionMs ASC")
    fun observeBookmarks(): Flow<List<TrackBookmarkEntity>>

    @Query("SELECT * FROM track_bookmarks ORDER BY positionMs ASC")
    suspend fun getAllBookmarks(): List<TrackBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(entity: TrackBookmarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmarks(entities: List<TrackBookmarkEntity>)

    @Query("DELETE FROM track_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: String)

    @Query("DELETE FROM track_bookmarks")
    suspend fun clearBookmarks()

    @Transaction
    suspend fun replaceAllBookmarks(entities: List<TrackBookmarkEntity>) {
        clearBookmarks()
        if (entities.isNotEmpty()) upsertBookmarks(entities)
    }

    // --- Tag Overrides ---
    @Query("SELECT * FROM track_tag_overrides")
    fun observeTagOverrides(): Flow<List<TrackTagOverrideEntity>>

    @Query("SELECT * FROM track_tag_overrides")
    suspend fun getAllTagOverrides(): List<TrackTagOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTagOverride(entity: TrackTagOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTagOverrides(entities: List<TrackTagOverrideEntity>)

    @Query("DELETE FROM track_tag_overrides WHERE trackId = :trackId")
    suspend fun deleteTagOverride(trackId: String)

    @Query("DELETE FROM track_tag_overrides")
    suspend fun clearTagOverrides()

    @Transaction
    suspend fun replaceAllTagOverrides(entities: List<TrackTagOverrideEntity>) {
        clearTagOverrides()
        if (entities.isNotEmpty()) upsertTagOverrides(entities)
    }

    // --- Listening Stats ---
    @Query("SELECT * FROM track_play_stats")
    fun observePlayStats(): Flow<List<TrackPlayStatEntity>>

    @Query("SELECT * FROM track_play_stats")
    suspend fun getAllPlayStats(): List<TrackPlayStatEntity>

    @Query("SELECT * FROM track_play_stats WHERE trackId = :trackId LIMIT 1")
    suspend fun getPlayStat(trackId: String): TrackPlayStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayStat(entity: TrackPlayStatEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayStats(entities: List<TrackPlayStatEntity>)

    @Query("SELECT * FROM track_play_stats ORDER BY playCount DESC, totalListenedMs DESC LIMIT :limit")
    suspend fun getMostPlayed(limit: Int = 25): List<TrackPlayStatEntity>

    // --- Cached Online / Custom Lyrics ---
    @Query("SELECT * FROM cached_lyrics WHERE trackId = :trackId LIMIT 1")
    suspend fun getCachedLyrics(trackId: String): CachedLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedLyrics(entity: CachedLyricsEntity)

    @Query("DELETE FROM cached_lyrics")
    suspend fun clearCachedLyrics()

    // --- Cached Track Index & FTS4 Search ---
    @Query("SELECT * FROM cached_tracks")
    suspend fun getAllCachedTracks(): List<CachedTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedTrack(entity: CachedTrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedTracks(entities: List<CachedTrackEntity>)

    @Query("DELETE FROM cached_tracks")
    suspend fun clearCachedTracks()

    @Transaction
    suspend fun replaceAllCachedTracks(entities: List<CachedTrackEntity>) {
        clearCachedTracks()
        if (entities.isNotEmpty()) upsertCachedTracks(entities)
    }

    @Query("DELETE FROM cached_tracks WHERE id IN (:ids)")
    suspend fun deleteCachedTracksByIds(ids: List<String>)

    @Query(
        "SELECT cached_tracks.* FROM cached_tracks " +
            "JOIN cached_tracks_fts ON cached_tracks.rowid = cached_tracks_fts.docid " +
            "WHERE cached_tracks_fts MATCH :ftsQuery LIMIT 250"
    )
    suspend fun searchCachedTracksFts(ftsQuery: String): List<CachedTrackEntity>
}
