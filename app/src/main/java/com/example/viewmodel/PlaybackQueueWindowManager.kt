package com.example.viewmodel

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import com.example.audio.AudioEngineBus
import com.example.audio.CyberPlaybackService
import com.example.audio.WalkmanBitmapLoader
import com.example.model.AudioTrack

/**
 * Manages the bounded Media3 IPC playlist window (max 150 items) to prevent Android Binder
 * TransactionTooLargeException on massive libraries while supporting seamless automatic
 * sliding when playback approaches either window boundary.
 */
class PlaybackQueueWindowManager {

    companion object {
        const val MAX_IPC_PLAYLIST_WINDOW = 100
        private const val SLIDE_EDGE_MARGIN = 15
    }

    var activeWindowIds: List<String> = emptyList()
        private set

    @OptIn(UnstableApi::class)
    fun buildMediaItem(track: AudioTrack): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
        if (track.albumArtist.isNotBlank()) metadataBuilder.setAlbumArtist(track.albumArtist)
        if (track.genre.isNotBlank()) metadataBuilder.setGenre(track.genre)
        track.year.toIntOrNull()?.takeIf { it in 1900..2100 }?.let { metadataBuilder.setRecordingYear(it) }
        track.trackNumber.toIntOrNull()?.takeIf { it > 0 }?.let { metadataBuilder.setTrackNumber(it) }
        if (track.composer.isNotBlank()) metadataBuilder.setComposer(track.composer)
        if (track.comment.isNotBlank()) metadataBuilder.setDescription(track.comment)
        val resolvedArtUri = track.artworkUri
            ?.let { artStr -> runCatching { artStr.toUri() }.getOrNull() }
            ?: WalkmanBitmapLoader.DEFAULT_COVER_URI
        metadataBuilder.setArtworkUri(resolvedArtUri)
        val trackUri = runCatching { track.uri.toUri() }.getOrNull()
        val requestExtras = Bundle().apply {
            putString(CyberPlaybackService.EXTRA_MEDIA_URI, track.uri)
        }
        val requestMetadata = MediaItem.RequestMetadata.Builder()
            .apply {
                if (trackUri != null) setMediaUri(trackUri)
            }
            .setExtras(requestExtras)
            .build()
        val itemBuilder = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(track.uri)
            .setRequestMetadata(requestMetadata)
            .setMediaMetadata(metadataBuilder.build())
        if (track.isCueChapter) {
            val clipBuilder = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(track.clipStartMs.coerceAtLeast(0L))
            track.clipEndMs?.let { clipBuilder.setEndPositionMs(it) }
            itemBuilder.setClippingConfiguration(clipBuilder.build())
        }
        return itemBuilder.build()
    }

    fun syncWindow(
        controller: MediaController?,
        tracks: List<AudioTrack>,
        startTrackId: String?,
        autoPlay: Boolean,
        startPositionMs: Long = 0L,
        forceReset: Boolean = false
    ) {
        if (controller == null || !controller.isConnected || tracks.isEmpty()) return

        val fullIndex = tracks.indexOfFirst { it.id == startTrackId }.coerceAtLeast(0)
        val windowTracks = computeWindow(tracks, fullIndex)
        val newIds = windowTracks.map { it.id }

        if (!forceReset &&
            activeWindowIds == newIds &&
            controller.mediaItemCount == newIds.size &&
            controller.currentMediaItem?.mediaId == startTrackId &&
            !autoPlay
        ) {
            return
        }

        val items = windowTracks.map { buildMediaItem(it) }
        val startIndex = windowTracks.indexOfFirst { it.id == startTrackId }.coerceAtLeast(0)

        activeWindowIds = newIds
        controller.setMediaItems(items, startIndex, startPositionMs.coerceAtLeast(0L))
        controller.prepare()
        if (autoPlay) {
            AudioEngineBus.sleepFadeGain = 1.0f
            AudioEngineBus.crossfadeGain = 1.0f
            controller.play()
        }
    }

    /**
     * Updates a single track's live Media3 MediaMetadata (title, artist, album, cover art) inside
     * the active playlist window so system notifications & lockscreen refresh immediately without
     * stopping or stuttering playback.
     */
    fun updateTrackMetadataInWindow(
        controller: MediaController?,
        updatedTrack: AudioTrack
    ) {
        if (controller == null || !controller.isConnected) return
        val winIdx = activeWindowIds.indexOf(updatedTrack.id)
        if (winIdx < 0 || winIdx >= controller.mediaItemCount) return
        val updatedItem = buildMediaItem(updatedTrack)
        val isCurrent = controller.currentMediaItemIndex == winIdx
        if (!isCurrent) {
            controller.replaceMediaItem(winIdx, updatedItem)
            return
        }
        // Replacing current item while preserving exact position & play state refreshes notification metadata immediately
        val pos = controller.currentPosition.coerceAtLeast(0L)
        val shouldPlay = controller.isPlaying || controller.playWhenReady
        controller.replaceMediaItem(winIdx, updatedItem)
        if (pos > 0L) {
            controller.seekTo(winIdx, pos)
        }
        if (shouldPlay && !controller.isPlaying) {
            controller.play()
        }
    }

    /**
     * Automatically slides the 150-item IPC window forward or backward when playback reaches
     * within [SLIDE_EDGE_MARGIN] items of a boundary in a larger queue, keeping playback seamless
     * by adding/removing only items outside the currently playing index.
     */
    fun maybeSlideWindow(
        controller: MediaController?,
        fullQueue: List<AudioTrack>,
        currentTrackId: String
    ) {
        if (controller == null || fullQueue.size <= MAX_IPC_PLAYLIST_WINDOW) return
        if (controller.mediaItemCount != activeWindowIds.size || activeWindowIds.isEmpty()) return

        val winIdx = activeWindowIds.indexOf(currentTrackId)
        val fullIdx = fullQueue.indexOfFirst { it.id == currentTrackId }
        if (winIdx < 0 || fullIdx < 0) return

        val nearEnd = winIdx >= activeWindowIds.lastIndex - SLIDE_EDGE_MARGIN &&
            fullIdx < fullQueue.lastIndex - SLIDE_EDGE_MARGIN
        val nearStart = winIdx <= SLIDE_EDGE_MARGIN && fullIdx > SLIDE_EDGE_MARGIN
        if (!nearEnd && !nearStart) return

        val desiredWindow = computeWindow(fullQueue, fullIdx)
        val desiredIds = desiredWindow.map { it.id }
        if (desiredIds == activeWindowIds) return

        val curPos = controller.currentPosition.coerceAtLeast(0L)
        val wasPlaying = controller.isPlaying
        syncWindow(
            controller = controller,
            tracks = fullQueue,
            startTrackId = currentTrackId,
            autoPlay = wasPlaying,
            startPositionMs = curPos
        )
    }

    fun playOrSyncTrack(
        controller: MediaController?,
        queue: List<AudioTrack>,
        trackId: String,
        forceResync: Boolean
    ) {
        if (controller == null) return
        val windowIdx = activeWindowIds.indexOf(trackId)
        if (forceResync || windowIdx < 0 || controller.mediaItemCount != activeWindowIds.size) {
            syncWindow(controller, queue, startTrackId = trackId, autoPlay = true)
        } else {
            controller.seekToDefaultPosition(windowIdx)
            controller.prepare()
            controller.play()
        }
    }

    fun applyPlayNext(
        controller: MediaController?,
        currentTrackId: String?,
        track: AudioTrack
    ) {
        if (controller == null) return
        val curWindowIdx = activeWindowIds.indexOf(currentTrackId)
        if (curWindowIdx < 0 || controller.mediaItemCount != activeWindowIds.size) return

        val oldWindowIdx = activeWindowIds.indexOf(track.id)
        val mutableWin = activeWindowIds.toMutableList()
        if (oldWindowIdx >= 0) {
            val targetWin = if (oldWindowIdx < curWindowIdx) curWindowIdx else curWindowIdx + 1
            val safeTarget = targetWin.coerceIn(0, mutableWin.lastIndex)
            val moved = mutableWin.removeAt(oldWindowIdx)
            mutableWin.add(safeTarget, moved)
            activeWindowIds = mutableWin
            controller.moveMediaItem(oldWindowIdx, safeTarget)
        } else {
            val targetWin = (curWindowIdx + 1).coerceIn(0, mutableWin.size)
            mutableWin.add(targetWin, track.id)
            activeWindowIds = mutableWin
            controller.addMediaItem(targetWin, buildMediaItem(track))
        }
    }

    fun applyAppend(controller: MediaController?, track: AudioTrack) {
        if (controller == null) return
        if (activeWindowIds.size < MAX_IPC_PLAYLIST_WINDOW && controller.mediaItemCount == activeWindowIds.size) {
            activeWindowIds = activeWindowIds + track.id
            controller.addMediaItem(buildMediaItem(track))
        }
    }

    fun applyMove(
        controller: MediaController?,
        movedId: String,
        neighborAfterId: String?
    ) {
        if (controller == null || controller.mediaItemCount != activeWindowIds.size) return
        val fromWin = activeWindowIds.indexOf(movedId)
        val toWin = when {
            neighborAfterId != null -> {
                val nIdx = activeWindowIds.indexOf(neighborAfterId)
                if (nIdx >= 0) if (fromWin < nIdx) nIdx - 1 else nIdx else -1
            }
            else -> activeWindowIds.lastIndex
        }
        if (fromWin >= 0 && toWin >= 0 && fromWin != toWin) {
            val mutableWin = activeWindowIds.toMutableList()
            val item = mutableWin.removeAt(fromWin)
            mutableWin.add(toWin.coerceIn(0, mutableWin.size), item)
            activeWindowIds = mutableWin
            controller.moveMediaItem(fromWin, toWin)
        }
    }

    fun applyRemove(controller: MediaController?, removedId: String) {
        if (controller == null || controller.mediaItemCount != activeWindowIds.size) return
        val winIdx = activeWindowIds.indexOf(removedId)
        if (winIdx >= 0) {
            val mutableWin = activeWindowIds.toMutableList()
            mutableWin.removeAt(winIdx)
            activeWindowIds = mutableWin
            controller.removeMediaItem(winIdx)
        }
    }

    fun clear(controller: MediaController?) {
        activeWindowIds = emptyList()
        controller?.clearMediaItems()
    }

    private fun computeWindow(tracks: List<AudioTrack>, centerIndex: Int): List<AudioTrack> {
        if (tracks.size <= MAX_IPC_PLAYLIST_WINDOW) return tracks
        val half = MAX_IPC_PLAYLIST_WINDOW / 2
        val start = (centerIndex - half).coerceIn(0, tracks.size - MAX_IPC_PLAYLIST_WINDOW)
        return tracks.subList(start, start + MAX_IPC_PLAYLIST_WINDOW)
    }
}
