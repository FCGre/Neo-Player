package com.example.viewmodel

import com.example.model.AudioTrack
import java.util.Locale
import kotlin.random.Random

/**
 * Balanced non-repeating Shuffle Engine combining the **Fisher-Yates (Knuth) Shuffle**
 * with **Martin Fiedler's Stratified Artist-Spread Algorithm** (the famous Spotify Shuffle algorithm).
 *
 * Guarantees:
 * 1. Exact bijection (every track in the source queue appears **strictly once** — zero repeats).
 * 2. Produces a **single fixed deterministic order** for the entire shuffle session so Next/Previous
 *    and the Queue view stay 100% consistent without re-rolling tracks.
 * 3. Evenly distributes songs by the same artist/album across the timeline with natural random jitter
 *    so identical artists don't clump back-to-back.
 * 4. Pins the currently playing anchor track at index 0 so toggling Shuffle never interrupts playback.
 */
object WalkmanShuffleEngine {

    fun generateBalancedShuffle(
        tracks: List<AudioTrack>,
        anchorTrackId: String? = null,
        random: Random = Random.Default
    ): List<AudioTrack> {
        if (tracks.size <= 1) return tracks

        val anchor = anchorTrackId?.let { id -> tracks.firstOrNull { it.id == id } }
        val pool = if (anchor != null) {
            tracks.filterNot { it.id == anchor.id }
        } else {
            tracks
        }
        if (pool.size <= 1) {
            return if (anchor != null) listOf(anchor) + pool else pool
        }

        // 1. Group tracks by normalized artist (or album fallback if artist is unknown)
        val buckets = LinkedHashMap<String, MutableList<AudioTrack>>()
        for (track in pool) {
            val key = normalizedArtistKey(track)
            buckets.getOrPut(key) { mutableListOf() }.add(track)
        }

        data class PlacedTrack(val position: Double, val artistKey: String, val track: AudioTrack)

        val placed = ArrayList<PlacedTrack>(pool.size)
        for ((artistKey, group) in buckets) {
            // 2. Unbiased Fisher-Yates (Knuth) shuffle inside each artist bucket
            fisherYatesShuffle(group, random)

            // 3. Fiedler stratified spread across [0.0, 1.0) with random phase offset & ±22% jitter
            val k = group.size
            val phaseOffset = random.nextDouble() // shifts entire artist comb randomly
            for (i in 0 until k) {
                val base = (i.toDouble() + phaseOffset) / k.toDouble()
                val jitter = (random.nextDouble() - 0.5) * (0.44 / k.toDouble())
                var pos = base + jitter
                if (pos < 0.0) pos += 1.0
                if (pos >= 1.0) pos -= 1.0
                placed.add(PlacedTrack(position = pos, artistKey = artistKey, track = group[i]))
            }
        }

        // 4. Sort by stratified timeline coordinate
        placed.sortBy { it.position }

        // 5. Final anti-adjacency pass: break any accidental back-to-back same-artist neighbors
        val result = ArrayList<AudioTrack>(tracks.size)
        val keys = ArrayList<String>(tracks.size)
        if (anchor != null) {
            result.add(anchor)
            keys.add(normalizedArtistKey(anchor))
        }
        for (p in placed) {
            result.add(p.track)
            keys.add(p.artistKey)
        }

        val startIdx = if (anchor != null) 1 else 0
        for (i in (startIdx + 1) until result.size) {
            if (keys[i] == keys[i - 1]) {
                val swapIdx = findBestNonAdjacentSwap(keys, i, startIdx)
                if (swapIdx >= 0) {
                    val tmpTrack = result[i]
                    result[i] = result[swapIdx]
                    result[swapIdx] = tmpTrack

                    val tmpKey = keys[i]
                    keys[i] = keys[swapIdx]
                    keys[swapIdx] = tmpKey
                }
            }
        }

        return result
    }

    private fun findBestNonAdjacentSwap(keys: List<String>, conflictIdx: Int, minIdx: Int): Int {
        val targetKey = keys[conflictIdx]
        val prevKey = keys[conflictIdx - 1]
        val nextKey = keys.getOrNull(conflictIdx + 1)

        // Prefer swapping forward first, then backward (never touching anchor index < minIdx)
        for (j in (conflictIdx + 2) until keys.size) {
            if (canSwapCleanly(keys, conflictIdx, j, targetKey, prevKey, nextKey)) return j
        }
        for (j in (conflictIdx - 2) downTo minIdx) {
            if (canSwapCleanly(keys, conflictIdx, j, targetKey, prevKey, nextKey)) return j
        }
        return -1
    }

    private fun canSwapCleanly(
        keys: List<String>,
        i: Int,
        j: Int,
        keyI: String,
        prevI: String,
        nextI: String?
    ): Boolean {
        val keyJ = keys[j]
        if (keyJ == keyI || keyJ == prevI || keyJ == nextI) return false
        val prevJ = keys.getOrNull(j - 1)
        val nextJ = keys.getOrNull(j + 1)
        if (keyI == prevJ || keyI == nextJ) return false
        return true
    }

    private fun <T> fisherYatesShuffle(list: MutableList<T>, random: Random) {
        for (i in list.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            if (i != j) {
                val tmp = list[i]
                list[i] = list[j]
                list[j] = tmp
            }
        }
    }

    private fun normalizedArtistKey(track: AudioTrack): String {
        val artist = track.artist.trim().lowercase(Locale.US)
        if (artist.isNotBlank() && artist != "unknown artist" && artist != "<unknown>") {
            return artist
        }
        val album = track.album.trim().lowercase(Locale.US)
        if (album.isNotBlank() && album != "unknown album") {
            return "alb:$album"
        }
        return "id:${track.id}"
    }
}
