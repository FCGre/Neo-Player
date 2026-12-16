package com.example.viewmodel

import android.content.Context
import android.net.Uri
import com.example.data.LocalLibraryScanner
import com.example.data.TrackTagOverrideHelper
import com.example.data.WalkmanBackupManager
import com.example.data.WalkmanBackupPayload
import com.example.data.db.WalkmanLibraryRepository
import com.example.model.AudioTrack
import com.example.model.TrackTagOverride
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Modular coordinator extracted from [KuroDeckViewModel] handling track metadata overrides,
 * batch tag editing, M3U8 export/import, and Room cache synchronization.
 */
internal class TrackMetadataCoordinator(
    private val context: Context,
    private val libraryRepository: WalkmanLibraryRepository
) {

    suspend fun buildSingleOverride(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        customArtworkUri: String?,
        existingCoverUri: String?,
        clearCover: Boolean,
        albumArtist: String,
        genre: String,
        year: String,
        trackNumber: String,
        composer: String,
        comment: String
    ): TrackTagOverride = withContext(Dispatchers.IO) {
        val persistedArtworkUri: String? = when {
            clearCover -> TrackTagOverrideHelper.CLEAR_ARTWORK_SENTINEL
            customArtworkUri.isNullOrBlank() -> existingCoverUri
                ?.takeUnless { it == TrackTagOverrideHelper.CLEAR_ARTWORK_SENTINEL }
            customArtworkUri.startsWith("file://") -> customArtworkUri
            else -> TrackTagOverrideHelper.persistCustomCoverLocally(
                context = context,
                trackId = trackId,
                sourceUriString = customArtworkUri
            ) ?: customArtworkUri
        }
        TrackTagOverride(
            trackId = trackId,
            title = title.trim().ifBlank { "UNTITLED" },
            artist = artist.trim().ifBlank { "UNKNOWN ARTIST" },
            album = album.trim().ifBlank { "UNKNOWN ALBUM" },
            customArtworkUri = persistedArtworkUri,
            albumArtist = albumArtist.trim(),
            genre = genre.trim(),
            year = year.filter { it.isDigit() }.take(4),
            trackNumber = trackNumber.filter { it.isDigit() }.take(3),
            composer = composer.trim(),
            comment = comment.trim()
        )
    }

    suspend fun saveSingleOverride(override: TrackTagOverride) = withContext(Dispatchers.IO) {
        libraryRepository.saveTagOverride(override)
    }

    suspend fun applyBatchOverrides(
        tracks: List<AudioTrack>,
        existingOverrides: Map<String, TrackTagOverride>,
        artist: String?,
        album: String?,
        genre: String?,
        year: String?,
        customArtworkUri: String?
    ): Map<String, TrackTagOverride> = withContext(Dispatchers.IO) {
        val cleanArtist = artist?.trim()?.takeIf { it.isNotBlank() }
        val cleanAlbum = album?.trim()?.takeIf { it.isNotBlank() }
        val cleanGenre = genre?.trim()?.takeIf { it.isNotBlank() }
        val cleanYear = year?.filter { it.isDigit() }?.take(4)?.takeIf { it.isNotBlank() }
        val sharedCoverUri: String? = if (!customArtworkUri.isNullOrBlank()) {
            if (customArtworkUri.startsWith("file://")) {
                customArtworkUri
            } else {
                TrackTagOverrideHelper.persistCustomCoverLocally(
                    context = context,
                    trackId = "batch_${UUID.randomUUID().toString().take(8)}",
                    sourceUriString = customArtworkUri
                ) ?: customArtworkUri
            }
        } else null

        val updated = existingOverrides.toMutableMap()
        tracks.forEach { t ->
            val prev = existingOverrides[t.id]
            val merged = TrackTagOverride(
                trackId = t.id,
                title = prev?.title ?: t.title,
                artist = cleanArtist ?: prev?.artist ?: t.artist,
                album = cleanAlbum ?: prev?.album ?: t.album,
                customArtworkUri = sharedCoverUri ?: prev?.customArtworkUri,
                albumArtist = prev?.albumArtist ?: t.albumArtist,
                genre = cleanGenre ?: prev?.genre ?: t.genre,
                year = cleanYear ?: prev?.year ?: t.year,
                trackNumber = prev?.trackNumber ?: t.trackNumber,
                composer = prev?.composer ?: t.composer,
                comment = prev?.comment ?: t.comment
            )
            libraryRepository.saveTagOverride(merged)
            updated[t.id] = merged
        }
        updated
    }

    suspend fun resetOverride(trackId: String) = withContext(Dispatchers.IO) {
        TrackTagOverrideHelper.deleteCustomCoversForTrack(context, trackId)
        libraryRepository.clearTagOverride(trackId)
    }

    suspend fun writeUtf8TextToUri(destinationUri: Uri, content: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(destinationUri)
                ?.bufferedWriter(Charsets.UTF_8)
                ?.use { it.write(content) }
            true
        }.getOrDefault(false)
    }

    suspend fun readBackupFromUri(sourceUri: Uri): WalkmanBackupPayload? = withContext(Dispatchers.IO) {
        val raw = LocalLibraryScanner.readTextFromUri(context, sourceUri)
        if (!raw.isNullOrBlank()) {
            WalkmanBackupManager.deserialize(raw)
        } else null
    }
}
