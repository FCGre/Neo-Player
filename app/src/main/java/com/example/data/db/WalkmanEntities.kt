package com.example.data.db

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.PrimaryKey
import com.example.R
import com.example.data.RealWaveformExtractor
import com.example.model.AudioTrack
import com.example.model.TrackBookmark
import com.example.model.TrackPlayStat
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist
import kotlin.math.abs
import kotlin.math.sin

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

@Entity(tableName = "cached_tracks")
data class CachedTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val uri: String,
    val durationMs: Long,
    val formatLabel: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val bitrateKbps: Int,
    val channels: Int,
    val isLossless: Boolean,
    val artworkUri: String?,
    val folderName: String,
    val replayGainDb: Float?,
    val albumArtist: String,
    val genre: String,
    val year: String,
    val trackNumber: String,
    val composer: String,
    val comment: String,
    val updatedAtMs: Long
) {
    fun toDomain(waveformOverride: List<Float>? = null): AudioTrack {
        val seed = id.hashCode()
        val waveform = waveformOverride ?: RealWaveformExtractor.getCached(uri) ?: List(64) { idx ->
            val v1 = abs(sin((idx * 0.29) + (seed % 19)))
            val v2 = abs(sin((idx * 0.67) + (seed % 11))) * 0.42
            ((v1 * 0.65 + v2) * 0.85 + 0.15).toFloat().coerceIn(0.15f, 1f)
        }
        return AudioTrack(
            id = id,
            title = title,
            artist = artist,
            album = album,
            uri = uri,
            durationMs = durationMs,
            formatLabel = formatLabel,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            bitrateKbps = bitrateKbps,
            channels = channels,
            isLossless = isLossless,
            coverResId = R.drawable.img_walkman_cover_hd,
            artworkUri = artworkUri,
            waveformPeaks = waveform,
            folderName = folderName,
            replayGainDb = replayGainDb,
            albumArtist = albumArtist,
            genre = genre,
            year = year,
            trackNumber = trackNumber,
            composer = composer,
            comment = comment
        )
    }

    companion object {
        fun fromDomain(track: AudioTrack, updatedAtMs: Long = System.currentTimeMillis()) = CachedTrackEntity(
            id = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            uri = track.uri,
            durationMs = track.durationMs,
            formatLabel = track.formatLabel,
            sampleRateHz = track.sampleRateHz,
            bitDepth = track.bitDepth,
            bitrateKbps = track.bitrateKbps,
            channels = track.channels,
            isLossless = track.isLossless,
            artworkUri = track.artworkUri,
            folderName = track.folderName,
            replayGainDb = track.replayGainDb,
            albumArtist = track.albumArtist,
            genre = track.genre,
            year = track.year,
            trackNumber = track.trackNumber,
            composer = track.composer,
            comment = track.comment,
            updatedAtMs = updatedAtMs
        )
    }
}

@Fts4(contentEntity = CachedTrackEntity::class)
@Entity(tableName = "cached_tracks_fts")
data class CachedTrackFtsEntity(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val folderName: String
)
