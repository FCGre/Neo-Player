package com.example.data

import com.example.model.AudioTrack
import java.net.URLDecoder

data class M3u8ImportResult(
    val playlistName: String,
    val matchedTrackIds: List<String>,
    val totalEntries: Int
)

/**
 * Standard UTF-8 #EXTM3U / #EXTINF playlist serializer and smart library matcher.
 * Supports exporting playlists/queues to .m3u8 and importing .m3u/.m3u8 files from other players
 * by matching exact URIs, filenames, or #EXTINF artist/title tags against the scanned library.
 */
object M3u8PlaylistCodec {

    fun encode(playlistName: String, tracks: List<AudioTrack>): String {
        val sb = StringBuilder(tracks.size * 128 + 64)
        sb.append("#EXTM3U\n")
        sb.append("#PLAYLIST:").append(playlistName.replace("\n", " ").trim()).append('\n')
        for (track in tracks) {
            val durSec = (track.durationMs / 1000L).coerceAtLeast(-1L)
            val safeArtist = track.artist.replace("\n", " ").trim()
            val safeTitle = track.title.replace("\n", " ").trim()
            sb.append("#EXTINF:")
                .append(durSec)
                .append(',')
                .append(safeArtist)
                .append(" - ")
                .append(safeTitle)
                .append('\n')
            sb.append(track.uri).append('\n')
        }
        return sb.toString()
    }

    fun decodeAndMatch(
        rawContent: String,
        fallbackName: String,
        library: List<AudioTrack>
    ): M3u8ImportResult {
        val lines = rawContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
        var detectedName = fallbackName
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .trim()
            .ifBlank { "IMPORTED M3U8" }

        val byUri = library.associateBy { it.uri.lowercase() }
        val byFileStem = library.associateBy { extractFileStem(it.uri).lowercase() }
        val byArtistTitle = library.associateBy {
            "${it.artist.trim().lowercase()} - ${it.title.trim().lowercase()}"
        }
        val byTitle = library.associateBy { it.title.trim().lowercase() }

        var pendingExtInfTitle: String? = null
        val matched = LinkedHashSet<String>()
        var totalEntries = 0

        for (line in lines) {
            when {
                line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    val headerName = line.substringAfter(':').trim()
                    if (headerName.isNotBlank()) detectedName = headerName
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    pendingExtInfTitle = line.substringAfter(',', "").trim().ifBlank { null }
                }
                line.startsWith("#") -> Unit
                else -> {
                    totalEntries++
                    val normalizedLine = line.lowercase()
                    val stem = extractFileStem(line).lowercase()
                    val extInfo = pendingExtInfTitle?.lowercase()
                    val extTitleOnly = extInfo?.substringAfter(" - ", extInfo)?.trim()

                    val hit = byUri[normalizedLine]
                        ?: stem.takeIf { it.isNotBlank() }?.let { byFileStem[it] }
                        ?: extInfo?.let { byArtistTitle[it] }
                        ?: extTitleOnly?.let { byTitle[it] }
                        ?: stem.takeIf { it.isNotBlank() }?.let { byTitle[it] }
                        ?: extTitleOnly?.takeIf { it.length >= 4 }?.let { needle ->
                            library.firstOrNull { it.title.contains(needle, ignoreCase = true) }
                        }

                    if (hit != null) {
                        matched.add(hit.id)
                    }
                    pendingExtInfTitle = null
                }
            }
        }

        return M3u8ImportResult(
            playlistName = detectedName.take(40),
            matchedTrackIds = matched.toList(),
            totalEntries = totalEntries
        )
    }

    private fun extractFileStem(rawPathOrUri: String): String {
        val decoded = runCatching { URLDecoder.decode(rawPathOrUri, "UTF-8") }.getOrDefault(rawPathOrUri)
        val leaf = decoded.substringAfterLast('/').substringAfterLast('\\').substringAfterLast(':')
        return leaf.substringBeforeLast('.').trim()
    }
}
