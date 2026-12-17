package com.example.data

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.example.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Google Play-compliant Scoped Storage audio file deletion helper.
 *
 * - Android 11+ (`API 30+`): Uses `MediaStore.createDeleteRequest()` system consent sheet
 *   (requires zero write storage permissions).
 * - Android 10 (`API 29`): Attempts `ContentResolver.delete()` and handles
 *   `RecoverableSecurityException` via system consent `IntentSender`.
 * - SAF / Imported (`local_*`) & `file://` URIs: Deletes via `DocumentFile` / `File.delete()`.
 */
object TrackDeletionHelper {

    sealed interface DeleteOutcome {
        data class Completed(
            val deletedTracks: List<AudioTrack>,
            val failedCount: Int
        ) : DeleteOutcome

        data class RequiresSystemConsent(
            val intentSender: IntentSender,
            val pendingConsentTracks: List<AudioTrack>,
            val alreadyDeletedTracks: List<AudioTrack>
        ) : DeleteOutcome
    }

    suspend fun deleteTracks(
        context: Context,
        tracks: List<AudioTrack>
    ): DeleteOutcome = withContext(Dispatchers.IO) {
        if (tracks.isEmpty()) return@withContext DeleteOutcome.Completed(emptyList(), 0)

        val directDeleted = mutableListOf<AudioTrack>()
        val mediaStoreTracks = mutableListOf<AudioTrack>()
        var failedCount = 0

        for (track in tracks) {
            // Virtual CUE chapters reference a parent album file; only unlink from library safely
            if (track.isCueChapter) {
                directDeleted.add(track)
                continue
            }
            val uri = runCatching { track.uri.toUri() }.getOrNull()
            if (uri == null) {
                failedCount++
                continue
            }
            when {
                uri.scheme == "file" -> {
                    val file = uri.path?.let(::File)
                    if (file != null && (!file.exists() || file.delete())) {
                        directDeleted.add(track)
                    } else {
                        failedCount++
                    }
                }
                isMediaStoreAudioUri(uri) -> {
                    mediaStoreTracks.add(track)
                }
                else -> {
                    // SAF document URI (local imported tracks / folders)
                    val deletedDoc = runCatching {
                        DocumentFile.fromSingleUri(context, uri)?.delete() == true ||
                            context.contentResolver.delete(uri, null, null) > 0
                    }.getOrDefault(false)
                    if (deletedDoc) {
                        directDeleted.add(track)
                    } else {
                        failedCount++
                    }
                }
            }
        }

        if (mediaStoreTracks.isEmpty()) {
            return@withContext DeleteOutcome.Completed(directDeleted, failedCount)
        }

        val mediaUris = mediaStoreTracks.map { it.uri.toUri() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pendingIntent = runCatching {
                MediaStore.createDeleteRequest(context.contentResolver, mediaUris)
            }.getOrNull()
            if (pendingIntent != null) {
                return@withContext DeleteOutcome.RequiresSystemConsent(
                    intentSender = pendingIntent.intentSender,
                    pendingConsentTracks = mediaStoreTracks,
                    alreadyDeletedTracks = directDeleted
                )
            }
        }

        // Android 10 (API 29) & API 24-28 direct ContentResolver deletion
        val remainingFailed = mutableListOf<AudioTrack>()
        for (track in mediaStoreTracks) {
            val uri = track.uri.toUri()
            try {
                val rows = context.contentResolver.delete(uri, null, null)
                if (rows > 0) {
                    directDeleted.add(track)
                } else {
                    failedCount++
                }
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                    return@withContext DeleteOutcome.RequiresSystemConsent(
                        intentSender = sec.userAction.actionIntent.intentSender,
                        pendingConsentTracks = listOf(track),
                        alreadyDeletedTracks = directDeleted
                    )
                } else {
                    remainingFailed.add(track)
                    failedCount++
                }
            }
        }

        DeleteOutcome.Completed(directDeleted, failedCount)
    }

    private fun isMediaStoreAudioUri(uri: Uri): Boolean =
        uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY
}
