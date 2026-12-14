package com.example.data

import com.example.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OnlineLyricsResult(
    val rawLrc: String,
    val isSynced: Boolean,
    val sourceLabel: String
)

/**
 * Keyless HTTPS client for LRCLIB (https://lrclib.net) that fetches synchronized .LRC lyrics
 * (or plain fallback lyrics) using standard HttpURLConnection on Dispatchers.IO with zero
 * third-party network library bloat.
 */
object LrcLibOnlineFetcher {

    private const val BASE_URL = "https://lrclib.net/api"
    private const val CONNECT_TIMEOUT_MS = 7000
    private const val READ_TIMEOUT_MS = 9000
    private const val USER_AGENT = "Walkman-Android/1.2.0 (https://github.com/FCGre/Walkman)"

    suspend fun fetchLyrics(track: AudioTrack): OnlineLyricsResult? = withContext(Dispatchers.IO) {
        val cleanTitle = sanitizeQueryPart(track.title)
        val cleanArtist = sanitizeQueryPart(track.artist)
        if (cleanTitle.isBlank()) return@withContext null

        val durationSec = (track.durationMs / 1000L).coerceAtLeast(0L)
        val cleanAlbum = sanitizeQueryPart(track.album).takeUnless {
            it.equals("unknown album", ignoreCase = true)
        }.orEmpty()

        // 1. Exact metadata match via /api/get
        if (cleanArtist.isNotBlank() && !cleanArtist.equals("unknown artist", ignoreCase = true)) {
            val getUrl = buildString {
                append("$BASE_URL/get?track_name=${encode(cleanTitle)}")
                append("&artist_name=${encode(cleanArtist)}")
                if (cleanAlbum.isNotBlank()) append("&album_name=${encode(cleanAlbum)}")
                if (durationSec > 0L) append("&duration=$durationSec")
            }
            fetchJson(getUrl)?.let { body ->
                parseSingleResult(body)?.let { return@withContext it }
            }
        }

        // 2. Fallback fuzzy search via /api/search
        val query = if (cleanArtist.isNotBlank() && !cleanArtist.equals("unknown artist", ignoreCase = true)) {
            "$cleanArtist $cleanTitle"
        } else {
            cleanTitle
        }
        val searchUrl = "$BASE_URL/search?q=${encode(query)}"
        val searchBody = fetchJson(searchUrl) ?: return@withContext null
        parseSearchResults(searchBody, durationSec)
    }

    internal fun sanitizeQueryPart(raw: String): String {
        return raw
            .replace(Regex("\\.(flac|mp3|wav|m4a|ogg|opus|aac|alac)$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*\\([^)]*(official|audio|lyric|lyrics|remaster|remastered|hd|hq|mv|video)[^)]*\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*\\[[^]]*(official|audio|lyric|lyrics|remaster|remastered|hd|hq|mv|video)[^]]*]", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    internal fun parseSingleResult(jsonBody: String): OnlineLyricsResult? {
        return runCatching {
            val obj = JSONObject(jsonBody)
            val synced = obj.optString("syncedLyrics", "").trim()
            if (synced.isNotBlank() && synced != "null") {
                return@runCatching OnlineLyricsResult(
                    rawLrc = synced,
                    isSynced = true,
                    sourceLabel = "LRCLIB SYNCED"
                )
            }
            val plain = obj.optString("plainLyrics", "").trim()
            if (plain.isNotBlank() && plain != "null") {
                return@runCatching OnlineLyricsResult(
                    rawLrc = plain,
                    isSynced = false,
                    sourceLabel = "LRCLIB PLAIN"
                )
            }
            null
        }.getOrNull()
    }

    internal fun parseSearchResults(jsonBody: String, targetDurationSec: Long): OnlineLyricsResult? {
        return runCatching {
            val array = JSONArray(jsonBody)
            if (array.length() == 0) return@runCatching null

            var bestSynced: Pair<Long, String>? = null
            var bestPlain: Pair<Long, String>? = null

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val dur = obj.optDouble("duration", -1.0).toLong()
                val diff = if (targetDurationSec > 0L && dur > 0L) {
                    kotlin.math.abs(dur - targetDurationSec)
                } else {
                    i.toLong() * 5L
                }
                val synced = obj.optString("syncedLyrics", "").trim()
                if (synced.isNotBlank() && synced != "null") {
                    if (bestSynced == null || diff < bestSynced.first) {
                        bestSynced = diff to synced
                    }
                }
                val plain = obj.optString("plainLyrics", "").trim()
                if (plain.isNotBlank() && plain != "null") {
                    if (bestPlain == null || diff < bestPlain.first) {
                        bestPlain = diff to plain
                    }
                }
            }

            bestSynced?.let {
                OnlineLyricsResult(rawLrc = it.second, isSynced = true, sourceLabel = "LRCLIB SYNCED")
            } ?: bestPlain?.let {
                OnlineLyricsResult(rawLrc = it.second, isSynced = false, sourceLabel = "LRCLIB PLAIN")
            }
        }.getOrNull()
    }

    private fun fetchJson(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
