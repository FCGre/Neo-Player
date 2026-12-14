package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.TrackBookmark
import com.example.model.TrackPlayStat
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist

@Entity(tableName = "user_playlists")
data class UserPlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val trackIdsCsv: String
) {
    fun toDomain(): UserPlaylist = UserPlaylist(
        id = id,
        name = name,
        trackIds = if (trackIdsCsv.isBlank()) emptyList() else trackIdsCsv.split(",").filter { it.isNotBlank() }
    )

    companion object {
        fun fromDomain(playlist: UserPlaylist) = UserPlaylistEntity(
            id = playlist.id,
            name = playlist.name,
            trackIdsCsv = playlist.trackIds.joinToString(",")
        )
    }
}

@Entity(tableName = "track_bookmarks")
data class TrackBookmarkEntity(
    @PrimaryKey val id: String,
    val trackId: String,
    val positionMs: Long,
    val label: String
) {
    fun toDomain(): TrackBookmark = TrackBookmark(
        id = id,
        trackId = trackId,
        positionMs = positionMs,
        label = label
    )

    companion object {
        fun fromDomain(bm: TrackBookmark) = TrackBookmarkEntity(
            id = bm.id,
            trackId = bm.trackId,
            positionMs = bm.positionMs,
            label = bm.label
        )
    }
}

@Entity(tableName = "track_tag_overrides")
data class TrackTagOverrideEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val customArtworkUri: String?,
    val albumArtist: String,
    val genre: String,
    val year: String,
    val trackNumber: String,
    val composer: String,
    val comment: String
) {
    fun toDomain(): TrackTagOverride = TrackTagOverride(
        trackId = trackId,
        title = title,
        artist = artist,
        album = album,
        customArtworkUri = customArtworkUri,
        albumArtist = albumArtist,
        genre = genre,
        year = year,
        trackNumber = trackNumber,
        composer = composer,
        comment = comment
    )

    companion object {
        fun fromDomain(o: TrackTagOverride) = TrackTagOverrideEntity(
            trackId = o.trackId,
            title = o.title,
            artist = o.artist,
            album = o.album,
            customArtworkUri = o.customArtworkUri,
            albumArtist = o.albumArtist,
            genre = o.genre,
            year = o.year,
            trackNumber = o.trackNumber,
            composer = o.composer,
            comment = o.comment
        )
    }
}

@Entity(tableName = "track_play_stats")
data class TrackPlayStatEntity(
    @PrimaryKey val trackId: String,
    val playCount: Int,
    val totalListenedMs: Long,
    val lastPlayedEpochMs: Long
) {
    fun toDomain(): TrackPlayStat = TrackPlayStat(
        trackId = trackId,
        playCount = playCount,
        totalListenedMs = totalListenedMs,
        lastPlayedEpochMs = lastPlayedEpochMs
    )

    companion object {
        fun fromDomain(s: TrackPlayStat) = TrackPlayStatEntity(
            trackId = s.trackId,
            playCount = s.playCount,
            totalListenedMs = s.totalListenedMs,
            lastPlayedEpochMs = s.lastPlayedEpochMs
        )
    }
}

@Entity(tableName = "cached_lyrics")
data class CachedLyricsEntity(
    @PrimaryKey val trackId: String,
    val rawLrc: String,
    val sourceLabel: String,
    val fetchedAtEpochMs: Long
)
