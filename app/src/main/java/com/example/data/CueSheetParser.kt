package com.example.data

import com.example.model.AudioTrack

data class CueChapterEntry(
    val trackNumber: Int,
    val title: String,
    val performer: String?,
    val startMs: Long,
    val referencedFile: String?
)

data class ParsedCueSheet(
    val albumTitle: String?,
    val albumPerformer: String?,
    val chapters: List<CueChapterEntry>
)

/**
 * Standard Red-Book CDDA .CUE sheet parser for multi-chapter single-file FLAC/WAV albums.
 * Parses PERFORMER, TITLE, FILE, TRACK NN AUDIO, and INDEX 01 MM:SS:FF (75 frames/sec).
 */
object CueSheetParser {

    fun parse(cueText: String): ParsedCueSheet {
        var albumTitle: String? = null
        var albumPerformer: String? = null
        var currentFile: String? = null

        val chapters = mutableListOf<CueChapterEntry>()
        var inTrack = false
        var trackNum = 0
        var trackTitle: String? = null
        var trackPerformer: String? = null
        var trackStartMs: Long? = null

        fun flushTrack() {
            if (inTrack && trackStartMs != null) {
                chapters.add(
                    CueChapterEntry(
                        trackNumber = trackNum,
                        title = trackTitle ?: "CHAPTER ${String.format(java.util.Locale.US, "%02d", trackNum)}",
                        performer = trackPerformer ?: albumPerformer,
                        startMs = trackStartMs ?: 0L,
                        referencedFile = currentFile
                    )
                )
            }
        }

        cueText.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("REM ", ignoreCase = true)) return@forEach

            val upper = line.uppercase()
            when {
                upper.startsWith("FILE ") -> {
                    currentFile = extractQuotedOrToken(line.substring(5))
                }
                upper.startsWith("TRACK ") -> {
                    flushTrack()
                    val parts = line.split(Regex("\\s+"))
                    trackNum = parts.getOrNull(1)?.toIntOrNull() ?: (chapters.size + 1)
                    inTrack = true
                    trackTitle = null
                    trackPerformer = null
                    trackStartMs = null
                }
                upper.startsWith("TITLE ") -> {
                    val value = extractQuotedOrToken(line.substring(6))
                    if (inTrack) trackTitle = value else albumTitle = value
                }
                upper.startsWith("PERFORMER ") -> {
                    val value = extractQuotedOrToken(line.substring(10))
                    if (inTrack) trackPerformer = value else albumPerformer = value
                }
                upper.startsWith("INDEX 01 ") && inTrack -> {
                    val timeToken = line.substring(9).trim().substringBefore(" ")
                    trackStartMs = parseCueTimestampMs(timeToken)
                }
            }
        }
        flushTrack()

        return ParsedCueSheet(
            albumTitle = albumTitle,
            albumPerformer = albumPerformer,
            chapters = chapters.sortedBy { it.startMs }
        )
    }

    /**
     * Expands a single-file FLAC/WAV AudioTrack into chapter AudioTracks clipped by exact CUE timestamps.
     */
    fun expandTrackWithCue(baseTrack: AudioTrack, sheet: ParsedCueSheet): List<AudioTrack> {
        if (sheet.chapters.isEmpty()) return emptyList()
        return sheet.chapters.mapIndexed { idx, ch ->
            val nextStart = sheet.chapters.getOrNull(idx + 1)?.startMs
            val endMs = nextStart ?: baseTrack.durationMs
            val chapterDur = (endMs - ch.startMs).coerceAtLeast(1000L)
            baseTrack.copy(
                id = "${baseTrack.id}_cue_${ch.trackNumber}",
                title = ch.title,
                artist = ch.performer ?: baseTrack.artist,
                album = sheet.albumTitle ?: baseTrack.album,
                durationMs = chapterDur,
                clipStartMs = ch.startMs,
                clipEndMs = nextStart
            )
        }
    }

    private fun parseCueTimestampMs(mmssff: String): Long {
        val parts = mmssff.split(":")
        if (parts.size != 3) return 0L
        val minutes = parts[0].toLongOrNull() ?: 0L
        val seconds = parts[1].toLongOrNull() ?: 0L
        val frames = parts[2].toLongOrNull() ?: 0L // 75 frames per second in CDDA CUE format
        return (minutes * 60_000L) + (seconds * 1_000L) + ((frames * 1_000L) / 75L)
    }

    private fun extractQuotedOrToken(raw: String): String {
        val trimmed = raw.trim()
        val firstQuote = trimmed.indexOf('"')
        val lastQuote = trimmed.lastIndexOf('"')
        if (firstQuote >= 0 && lastQuote > firstQuote) {
            return trimmed.substring(firstQuote + 1, lastQuote)
        }
        return trimmed.substringBefore(" ")
    }
}
