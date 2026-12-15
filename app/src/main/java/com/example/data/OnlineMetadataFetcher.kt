package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OnlineTrackMetadataMatch(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "",
    val year: String = "",
    val trackNumber: String = "",
    val artworkUrl: String? = null,
    val source: String = "ITUNES"
)

/**
 * Zero-dependency online track metadata & high-resolution cover art fetcher.
 * Queries the public iTunes Search API first (fast, 600x600 cover art + rich metadata)
 * with automatic fallback to MusicBrainz + Cover Art Archive.
 */
object OnlineMetadataFetcher {

    private const val CONNECT_TIMEOUT_MS = 7000
    private const val READ_TIMEOUT_MS = 9000
    private const val USER_AGENT = "WalkmanAudioPlayer/1.4.0 (Android; Audio Metadata Lookup)"

    suspend fun searchTrack(
        queryTitle: String,
        queryArtist: String = "",
        queryAlbum: String = ""
    ): List<OnlineTrackMetadataMatch> = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQueryToken(queryTitle)
        val cleanArtist = cleanQueryToken(queryArtist)
            .takeUnless { it.equals("unknown artist", ignoreCase = true) || it.equals("<unknown>", ignoreCase = true) }
            .orEmpty()
        val combined = listOf(cleanArtist, cleanTitle)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { cleanQueryToken(queryAlbum) }
        if (combined.isBlank()) return@withContext emptyList()

        val itunes = runCatching { queryItunes(combined) }.getOrDefault(emptyList())
        if (itunes.isNotEmpty()) return@withContext itunes

        runCatching { queryMusicBrainz(cleanTitle.ifBlank { combined }, cleanArtist) }
            .getOrDefault(emptyList())
    }

    /**
     * Downloads a remote album cover URL and stores a crisp downscaled JPEG (<= 800px) in Walkman's
     * persistent internal cover folder, returning a local `file://` URI string.
     */
    suspend fun downloadCoverToLocal(
        context: Context,
        imageUrl: String,
        trackId: String
    ): String? = withContext(Dispatchers.IO) {
        if (imageUrl.isBlank()) return@withContext null
        runCatching {
            val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
            }
            val bytes = try {
                if (conn.responseCode !in 200..299) return@runCatching null
                conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
            if (bytes.isEmpty()) return@runCatching null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (maxDim / (sampleSize * 2) >= 800) {
                sampleSize *= 2
            }
            val decoded = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return@runCatching null

            try {
                val dir = File(context.filesDir, "custom_covers").apply { mkdirs() }
                val safeHash = trackId.hashCode().toUInt().toString(16)
                val outFile = File(dir, "online_${safeHash}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                }
                Uri.fromFile(outFile).toString()
            } finally {
                decoded.recycle()
            }
        }.getOrNull()
    }

    private fun queryItunes(term: String): List<OnlineTrackMetadataMatch> {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&entity=song&limit=6"
        val body = httpGetString(url) ?: return emptyList()
        val root = JSONObject(body)
        val arr = root.optJSONArray("results") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("trackName").trim()
                val artist = obj.optString("artistName").trim()
                if (title.isBlank() || artist.isBlank()) continue
                val album = obj.optString("collectionName").trim()
                val genre = obj.optString("primaryGenreName").trim()
                val releaseDate = obj.optString("releaseDate").trim()
                val year = releaseDate.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()
                val trackNo = obj.optInt("trackNumber", 0).takeIf { it > 0 }?.toString().orEmpty()
                val art100 = obj.optString("artworkUrl100").trim()
                val highResArt = art100
                    .takeIf { it.startsWith("http") }
                    ?.replace("100x100bb", "600x600bb")
                    ?.replace("100x100", "600x600")
                add(
                    OnlineTrackMetadataMatch(
                        title = title,
                        artist = artist,
                        album = album,
                        genre = genre,
                        year = year,
                        trackNumber = trackNo,
                        artworkUrl = highResArt,
                        source = "ITUNES"
                    )
                )
            }
        }
    }

    private fun queryMusicBrainz(title: String, artist: String): List<OnlineTrackMetadataMatch> {
        val query = buildString {
            append("recording:\"").append(title.replace("\"", "")).append("\"")
            if (artist.isNotBlank()) {
                append(" AND artist:\"").append(artist.replace("\"", "")).append("\"")
            }
        }
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://musicbrainz.org/ws/2/recording/?query=$encoded&fmt=json&limit=5"
        val body = httpGetString(url) ?: return emptyList()
        val root = JSONObject(body)
        val recs = root.optJSONArray("recordings") ?: return emptyList()
        return buildList(recs.length()) {
            for (i in 0 until recs.length()) {
                val rec = recs.optJSONObject(i) ?: continue
                val recTitle = rec.optString("title").trim().ifBlank { continue }
                val credits = rec.optJSONArray("artist-credit")
                val recArtist = credits?.optJSONObject(0)?.optString("name")?.trim().orEmpty()
                if (recArtist.isBlank()) continue
                val releases = rec.optJSONArray("releases")
                val firstRelease = releases?.optJSONObject(0)
                val album = firstRelease?.optString("title")?.trim().orEmpty()
                val releaseId = firstRelease?.optString("id")?.trim().orEmpty()
                val date = firstRelease?.optString("date")?.trim().orEmpty()
                val year = date.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()
                val coverUrl = if (releaseId.isNotBlank()) {
                    "https://coverartarchive.org/release/$releaseId/front-500"
                } else null
                add(
                    OnlineTrackMetadataMatch(
                        title = recTitle,
                        artist = recArtist,
                        album = album,
                        year = year,
                        artworkUrl = coverUrl,
                        source = "MUSICBRAINZ"
                    )
                )
            }
        }
    }

    private fun httpGetString(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun cleanQueryToken(raw: String): String {
        return raw
            .replace(Regex("""\.(mp3|flac|wav|m4a|ogg|opus|aac|alac)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[\[\(].*?(official|audio|video|lyrics|hq|hd|320kbps|flac|remaster).*?[\]\)]""", RegexOption.IGNORE_CASE), " ")
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
