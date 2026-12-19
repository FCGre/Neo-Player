package com.example.viewmodel

import com.example.model.AudioTrack

/**
 * Pure diff/merge logic extracted from [KuroDeckViewModel] for fast, reliable library rescans.
 * Detects newly added tracks, removed tracks, and modified track metadata (e.g., replaced files
 * or newly edited ID3/FLAC tags) so the UI and queue update deterministically without cutting playback.
 */
data class LibraryScanDelta(
    val addedIds: Set<String>,
    val removedIds: Set<String>,
    val modifiedIds: Set<String>
) {
    val addedCount: Int get() = addedIds.size
    val removedCount: Int get() = removedIds.size
    val modifiedCount: Int get() = modifiedIds.size
    val hasChanges: Boolean get() = addedIds.isNotEmpty() || removedIds.isNotEmpty() || modifiedIds.isNotEmpty()
}

internal object LibraryRefreshCoordinator {

    fun computeDelta(
        previous: List<AudioTrack>,
        next: List<AudioTrack>
    ): LibraryScanDelta {
        val prevById = previous.associateBy { it.id }
        val nextById = next.associateBy { it.id }

        val added = nextById.keys.filterTo(HashSet()) { it !in prevById }
        val removed = prevById.keys.filterTo(HashSet()) { it !in nextById }
        val modified = HashSet<String>()

        for ((id, newTrack) in nextById) {
            val oldTrack = prevById[id] ?: continue
            if (oldTrack.durationMs != newTrack.durationMs ||
                oldTrack.title != newTrack.title ||
                oldTrack.artist != newTrack.artist ||
                oldTrack.album != newTrack.album ||
                oldTrack.artworkUri != newTrack.artworkUri ||
                oldTrack.formatLabel != newTrack.formatLabel ||
                oldTrack.sampleRateHz != newTrack.sampleRateHz ||
                oldTrack.bitrateKbps != newTrack.bitrateKbps
            ) {
                modified.add(id)
            }
        }

        return LibraryScanDelta(
            addedIds = added,
            removedIds = removed,
            modifiedIds = modified
        )
    }

    /**
     * Merges queue ordering after a library rescan:
     * - Preserves active user queue order.
     * - Automatically appends newly discovered tracks when playing the full library queue.
     */
    fun buildUpdatedQueueIds(
        existingQueueIds: List<String>,
        previousTracks: List<AudioTrack>,
        mergedTracks: List<AudioTrack>,
        delta: LibraryScanDelta
    ): List<String> {
        val validIds = mergedTracks.mapTo(HashSet(mergedTracks.size)) { it.id }
        val survivingQueue = existingQueueIds.filter { it in validIds }
        if (survivingQueue.isEmpty()) return mergedTracks.map { it.id }

        val wasFullLibraryQueue = survivingQueue.size == (previousTracks.size - delta.removedCount).coerceAtLeast(0)
        return if (delta.addedCount > 0 && wasFullLibraryQueue) {
            val existingSet = survivingQueue.toHashSet()
            val newlyAdded = mergedTracks.map { it.id }.filter { it in delta.addedIds && it !in existingSet }
            survivingQueue + newlyAdded
        } else {
            survivingQueue
        }
    }

    fun buildStatusBanner(
        delta: LibraryScanDelta,
        totalTracks: Int,
        hasPermission: Boolean,
        silentBackground: Boolean,
        currentBanner: String?,
        isPersian: Boolean
    ): String? {
        return when {
            delta.addedCount > 0 -> {
                if (isPersian) {
                    "+${delta.addedCount} آهنگ جدید اضافه شد"
                } else {
                    "+${delta.addedCount} NEW TRACK${if (delta.addedCount == 1) "" else "S"} ADDED"
                }
            }
            delta.removedCount > 0 || delta.modifiedCount > 0 -> {
                if (isPersian) {
                    "کتابخانه همگام شد // $totalTracks آهنگ"
                } else {
                    "LIBRARY SYNCED // $totalTracks TRACKS"
                }
            }
            silentBackground -> currentBanner
            totalTracks > 0 -> {
                if (isPersian) {
                    "$totalTracks آهنگ آماده پخش"
                } else {
                    "LOADED $totalTracks TRACKS"
                }
            }
            hasPermission -> {
                if (isPersian) "فایل صوتی در حافظه یافت نشد" else "NO AUDIO FILES FOUND IN STORAGE"
            }
            else -> {
                if (isPersian) "نیاز به دسترسی به حافظه" else "STORAGE PERMISSION REQUIRED"
            }
        }
    }
}
