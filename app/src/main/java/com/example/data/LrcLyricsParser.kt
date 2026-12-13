package com.example.data

import com.example.model.LyricLine

/**
 * Parses standard synced .LRC lyrics ([mm:ss.xx] or [mm:ss.xxx]) with offset tags,
 * as well as plain unsynced embedded lyrics from FLAC Vorbis comments.
 */
object LrcLyricsParser {

    private val TIME_TAG_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val OFFSET_REGEX = Regex("\\[offset:([+-]?\\d+)]", RegexOption.IGNORE_CASE)

    fun parse(rawText: String?): List<LyricLine> {
        if (rawText.isNullOrBlank()) return emptyList()
        var offsetMs = 0L
        val synced = mutableListOf<LyricLine>()

        rawText.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            OFFSET_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
                offsetMs = it
                return@forEach
            }

            val matches = TIME_TAG_REGEX.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricText = TIME_TAG_REGEX.replace(trimmed, "").trim()
                if (lyricText.isNotEmpty()) {
                    matches.forEach { match ->
                        val min = match.groupValues[1].toLongOrNull() ?: 0L
                        val sec = match.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = match.groupValues[3]
                        val millis = when (fracStr.length) {
                            0 -> 0L
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            else -> (fracStr.take(3).toLongOrNull() ?: 0L)
                        }
                        val timeMs = (min * 60_000L + sec * 1_000L + millis + offsetMs).coerceAtLeast(0L)
                        synced.add(LyricLine(timeMs = timeMs, text = lyricText))
                    }
                }
            }
        }

        if (synced.isNotEmpty()) {
            return synced.sortedBy { it.timeMs }
        }

        // Fallback for unsynced plain lyrics (timestamp = -1L marks static display)
        return rawText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("[") }
            .map { LyricLine(timeMs = -1L, text = it) }
            .toList()
    }

    fun isSynced(lines: List<LyricLine>): Boolean = lines.any { it.timeMs >= 0L }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || !isSynced(lines)) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
