package com.example.viewmodel

import android.content.Context
import com.example.data.MetadataSourceFilter
import com.example.data.OnlineMetadataFetcher
import com.example.data.TrackTagOverrideHelper
import com.example.data.db.WalkmanLibraryRepository
import com.example.model.AudioTrack
import com.example.model.TrackTagOverride
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

data class BatchSyncProgress(
    val isRunning: Boolean = false,
    val total: Int = 0,
    val processed: Int = 0,
    val updated: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val currentTitle: String = "",
    val isDone: Boolean = false
)

/**
 * Modular coordinator handling batch online metadata & high-resolution cover art syncing
 * across missing-art or multi-selected tracks via Tidal / Spotify / iTunes / Deezer / MusicBrainz.
 */
internal class BatchMetadataSyncCoordinator(
    private val context: Context,
    private val libraryRepository: WalkmanLibraryRepository
) {

    fun needsArtworkOrMetadata(track: AudioTrack): Boolean {
        val uri = track.artworkUri
        val missingArt = uri.isNullOrBlank() ||
            uri == TrackTagOverrideHelper.CLEAR_ARTWORK_SENTINEL ||
            uri.startsWith("embedded_art://")
        val unknownArtist = track.artist.isBlank() ||
            track.artist.equals("UNKNOWN ARTIST", ignoreCase = true) ||
            track.artist.equals("<unknown>", ignoreCase = true) ||
            track.artist.equals("UNKNOWN OPERATOR", ignoreCase = true)
        return missingArt || unknownArtist
    }

    suspend fun syncTracks(
        targets: List<AudioTrack>,
        existingOverrides: Map<String, TrackTagOverride>,
        sourceFilter: MetadataSourceFilter,
        onlyMissingCoverOrArtist: Boolean,
        onProgress: (BatchSyncProgress) -> Unit,
        onTrackUpdated: (TrackTagOverride) -> Unit
    ): BatchSyncProgress = withContext(Dispatchers.IO) {
        val eligible = if (onlyMissingCoverOrArtist) {
            targets.filter { needsArtworkOrMetadata(it) }
        } else {
            targets
        }

        if (eligible.isEmpty()) {
            val done = BatchSyncProgress(
                isRunning = false,
                total = 0,
                processed = 0,
                updated = 0,
                skipped = targets.size,
                failed = 0,
                isDone = true
            )
            onProgress(done)
            return@withContext done
        }

        var processed = 0
        var updated = 0
        var skipped = 0
        var failed = 0

        onProgress(
            BatchSyncProgress(
                isRunning = true,
                total = eligible.size,
                processed = 0,
                currentTitle = eligible.first().title
            )
        )

        for (track in eligible) {
            coroutineContext.ensureActive()
            onProgress(
                BatchSyncProgress(
                    isRunning = true,
                    total = eligible.size,
                    processed = processed,
                    updated = updated,
                    skipped = skipped,
                    failed = failed,
                    currentTitle = track.title
                )
            )

            try {
                val matches = OnlineMetadataFetcher.searchTrack(
                    queryTitle = track.title,
                    queryArtist = track.artist,
                    queryAlbum = track.album,
                    sourceFilter = sourceFilter
                )
                val best = matches.firstOrNull { !it.artworkUrl.isNullOrBlank() } ?: matches.firstOrNull()
                if (best == null) {
                    skipped++
                } else {
                    val savedCoverUri = if (!best.artworkUrl.isNullOrBlank()) {
                        OnlineMetadataFetcher.downloadCoverToLocal(context, best.artworkUrl, track.id)
                    } else null

                    val prev = existingOverrides[track.id]
                    val merged = TrackTagOverride(
                        trackId = track.id,
                        title = best.title.takeIf { it.isNotBlank() } ?: (prev?.title ?: track.title),
                        artist = best.artist.takeIf { it.isNotBlank() } ?: (prev?.artist ?: track.artist),
                        album = best.album.takeIf { it.isNotBlank() } ?: (prev?.album ?: track.album),
                        customArtworkUri = savedCoverUri ?: prev?.customArtworkUri,
                        albumArtist = prev?.albumArtist ?: track.albumArtist,
                        genre = best.genre.takeIf { it.isNotBlank() } ?: (prev?.genre ?: track.genre),
                        year = best.year.takeIf { it.isNotBlank() } ?: (prev?.year ?: track.year),
                        trackNumber = best.trackNumber.takeIf { it.isNotBlank() } ?: (prev?.trackNumber ?: track.trackNumber),
                        composer = prev?.composer ?: track.composer,
                        comment = prev?.comment ?: track.comment
                    )
                    libraryRepository.saveTagOverride(merged)
                    onTrackUpdated(merged)
                    updated++
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                throw kotlinx.coroutines.CancellationException()
            } catch (_: Exception) {
                failed++
            }

            processed++
            // Polite pacing to respect free catalog API rate limits
            if (processed < eligible.size) {
                delay(220L)
            }
        }

        val finalState = BatchSyncProgress(
            isRunning = false,
            total = eligible.size,
            processed = processed,
            updated = updated,
            skipped = skipped,
            failed = failed,
            currentTitle = "",
            isDone = true
        )
        onProgress(finalState)
        finalState
    }
}
