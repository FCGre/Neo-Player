package com.example.viewmodel

import com.example.model.AudioTrack
import java.util.Locale
import kotlin.random.Random

/**
 * Multi-tier Balanced Non-Repeating Shuffle Engine combining:
 * 1. **Fisher-Yates (Knuth) unbiased permutation** within each artist bucket.
 * 2. **Martin Fiedler's Stratified Artist-Spread Algorithm** across `[0.0, 1.0)`.
 * 3. **Recency Cooldown Bias**: tracks in [recentTrackIds] are shifted away from immediate
 *    replay slots (`0.42..0.98`) so reshuffling avoids repeating recently heard songs right away.
 * 4. **Multi-Attribute Windowed Diversity Optimization**: penalizes artist collisions within a
 *    3-track lookback window, album collisions within 2 tracks, and adjacent identical folders,
 *    performing strictly improving swaps without breaking exact 1-to-1 bijection or pinning of [anchorTrackId].
 */
object WalkmanShuffleEngine {

    private data class AttrKeys(
        val artist: String,
        val album: String,
        val folder: String
    )

    fun generateBalancedShuffle(
        tracks: List<AudioTrack>,
        anchorTrackId: String? = null,
        recentTrackIds: Set<String> = emptySet(),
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

        // 1. Bucket by normalized artist
        val buckets = LinkedHashMap<String, MutableList<AudioTrack>>()
        for (track in pool) {
            buckets.getOrPut(normalizedArtistKey(track)) { mutableListOf() }.add(track)
        }

        data class PlacedTrack(
            val position: Double,
            val keys: AttrKeys,
            val track: AudioTrack
        )

        val applyRecencyBias = pool.size >= 8 && recentTrackIds.isNotEmpty()
        val placed = ArrayList<PlacedTrack>(pool.size)
        for ((artistKey, group) in buckets) {
            // 2. Unbiased Fisher-Yates inside bucket
            fisherYatesShuffle(group, random)

            // 3. Fiedler stratified spread + random phase + recency cooldown shift
            val k = group.size
            val phaseOffset = random.nextDouble()
            for (i in 0 until k) {
                val track = group[i]
                val base = (i.toDouble() + phaseOffset) / k.toDouble()
                val jitter = (random.nextDouble() - 0.5) * (0.44 / k.toDouble())
                var pos = base + jitter
                if (pos < 0.0) pos += 1.0
                if (pos >= 1.0) pos -= 1.0

                // Gently nudge recently-heard songs away from the very front of the queue
                if (applyRecencyBias && track.id in recentTrackIds && pos < 0.38) {
                    pos = 0.42 + (pos * 1.35)
                    if (pos >= 1.0) pos -= 0.05
                }

                placed.add(
                    PlacedTrack(
                        position = pos,
                        keys = AttrKeys(
                            artist = artistKey,
                            album = normalizedAlbumKey(track),
                            folder = track.folderName.trim().lowercase(Locale.US)
                        ),
                        track = track
                    )
                )
            }
        }

        // 4. Sort by timeline coordinate
        placed.sortBy { it.position }

        val result = ArrayList<AudioTrack>(tracks.size)
        val keys = ArrayList<AttrKeys>(tracks.size)
        if (anchor != null) {
            result.add(anchor)
            keys.add(
                AttrKeys(
                    artist = normalizedArtistKey(anchor),
                    album = normalizedAlbumKey(anchor),
                    folder = anchor.folderName.trim().lowercase(Locale.US)
                )
            )
        }
        for (p in placed) {
            result.add(p.track)
            keys.add(p.keys)
        }

        // 5. Windowed multi-attribute diversity pass (strictly reduces artist/album/folder clumping)
        val startIdx = if (anchor != null) 1 else 0
        val maxLookahead = minOf(keys.size, startIdx + 400)
        for (i in (startIdx + 1) until keys.size) {
            val currentPenalty = localCollisionPenalty(keys, i)
            if (currentPenalty == 0) continue

            val bestSwap = findBestImprovingSwap(
                keys = keys,
                conflictIdx = i,
                minIdx = startIdx,
                scanLimit = maxLookahead
            )
            if (bestSwap >= 0) {
                val tmpTrack = result[i]
                result[i] = result[bestSwap]
                result[bestSwap] = tmpTrack

                val tmpKeys = keys[i]
                keys[i] = keys[bestSwap]
                keys[bestSwap] = tmpKeys
            }
        }

        return result
    }

    private fun findBestImprovingSwap(
        keys: MutableList<AttrKeys>,
        conflictIdx: Int,
        minIdx: Int,
        scanLimit: Int
    ): Int {
        val currentTotal = localCollisionPenalty(keys, conflictIdx)
        var bestIdx = -1
        var bestGain = 0

        // Check candidates forward first (spread across future timeline)
        val upperBound = minOf(keys.size, conflictIdx + scanLimit)
        for (j in (conflictIdx + 2) until upperBound) {
            val gain = evaluateSwapGain(keys, conflictIdx, j, currentTotal)
            if (gain > bestGain) {
                bestGain = gain
                bestIdx = j
                if (gain >= currentTotal) return j // clean resolution found
            }
        }
        if (bestIdx >= 0) return bestIdx

        // Fallback backward check (never touch anchor index < minIdx)
        for (j in (conflictIdx - 2) downTo minIdx) {
            val gain = evaluateSwapGain(keys, conflictIdx, j, currentTotal)
            if (gain > bestGain) {
                bestGain = gain
                bestIdx = j
                if (gain >= currentTotal) return j
            }
        }
        return bestIdx
    }

    private fun evaluateSwapGain(
        keys: MutableList<AttrKeys>,
        i: Int,
        j: Int,
        beforeI: Int
    ): Int {
        val beforeJ = localCollisionPenalty(keys, j)
        val ki = keys[i]
        val kj = keys[j]
        keys[i] = kj
        keys[j] = ki
        val afterI = localCollisionPenalty(keys, i)
        val afterJ = localCollisionPenalty(keys, j)
        keys[i] = ki
        keys[j] = kj
        return (beforeI + beforeJ) - (afterI + afterJ)
    }

    private fun localCollisionPenalty(keys: List<AttrKeys>, idx: Int): Int {
        val k = keys[idx]
        var penalty = 0
        for (d in 1..3) {
            val prev = keys.getOrNull(idx - d)
            if (prev != null) {
                if (prev.artist == k.artist) {
                    penalty += when (d) {
                        1 -> 12
                        2 -> 4
                        else -> 2
                    }
                }
                if (d <= 2 && k.album.isNotEmpty() && prev.album == k.album) {
                    penalty += if (d == 1) 6 else 2
                }
                if (d == 1 && k.folder.isNotEmpty() && prev.folder == k.folder) {
                    penalty += 1
                }
            }
            val next = keys.getOrNull(idx + d)
            if (next != null) {
                if (next.artist == k.artist) {
                    penalty += when (d) {
                        1 -> 12
                        2 -> 4
                        else -> 2
                    }
                }
                if (d <= 2 && k.album.isNotEmpty() && next.album == k.album) {
                    penalty += if (d == 1) 6 else 2
                }
                if (d == 1 && k.folder.isNotEmpty() && next.folder == k.folder) {
                    penalty += 1
                }
            }
        }
        return penalty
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
        val album = normalizedAlbumKey(track)
        if (album.isNotEmpty()) return "alb:$album"
        return "id:${track.id}"
    }

    private fun normalizedAlbumKey(track: AudioTrack): String {
        val album = track.album.trim().lowercase(Locale.US)
        if (album.isBlank() || album == "unknown album" || album == "<unknown>") return ""
        return album
    }
}
