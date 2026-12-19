package com.example.data

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.net.toUri
import java.io.File
import com.example.R
import com.example.model.AudioTrack
import com.example.util.HardwareProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin

data class LosslessInspectJob(
    val trackId: String,
    val uri: Uri,
    val cacheKey: String
)

data class DeviceLibraryScanResult(
    val tracks: List<AudioTrack>,
    val uncachedLosslessJobs: List<LosslessInspectJob>
)

/**
 * Two-phase high-speed device audio loader:
 * - Phase 1 (`loadDeviceAudioFast`): Queries MediaStore + instant RAM hit on FlacMetadataCache & RealWaveformExtractor.
 *   Completes in <100ms even for 1,000+ tracks so the UI is immediately interactive.
 * - Phase 2 (`inspectUncachedLosslessParallel`): Concurrently inspects only uncached/modified FLAC & WAV headers
 *   on bounded I/O parallelism (4 workers) and persists the binary cache to disk.
 */
object MediaStoreAudioLoader {

    private val FALLBACK_COVERS = listOf(
        R.drawable.img_walkman_cover_hd
    )

    suspend fun loadDeviceAudio(context: Context): List<AudioTrack> {
        val fast = loadDeviceAudioFast(context)
        if (fast.uncachedLosslessJobs.isEmpty()) return fast.tracks
        val inspected = inspectUncachedLosslessParallel(context, fast.uncachedLosslessJobs)
        if (inspected.isEmpty()) return fast.tracks
        return applyLosslessMetadata(fast.tracks, inspected)
    }

    suspend fun loadDeviceAudioFast(context: Context): DeviceLibraryScanResult = withContext(Dispatchers.IO) {
        FlacMetadataCache.ensureLoaded(context)
        RealWaveformExtractor.ensureLoaded(context)

        val result = mutableListOf<AudioTrack>()
        val uncachedJobs = mutableListOf<LosslessInspectJob>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.COMPOSER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
                add(MediaStore.Audio.Media.GENRE)
            }
        }.toTypedArray()

        val minDurationMs = if (com.example.audio.AudioEngineBus.hideShortClips) 30_000 else 3_000
        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Audio.Media.DURATION} >= $minDurationMs AND ${MediaStore.Audio.Media.IS_PENDING} = 0"
        } else {
            "${MediaStore.Audio.Media.DURATION} >= $minDurationMs"
        }
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val modifiedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val composerCol = cursor.getColumnIndex(MediaStore.Audio.Media.COMPOSER)
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1
                val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
                } else -1
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else -1

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol).orEmpty()
                    val mime = cursor.getString(mimeCol).orEmpty().lowercase()
                    val ext = displayName.substringAfterLast('.', "").lowercase()

                    if (ext == "amr" || mime.contains("3gpp")) continue

                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val uriStr = contentUri.toString()
                    val albumId = cursor.getLong(albumIdCol)
                    val albumArtUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(
                            "content://media/external/audio/albumart".toUri(),
                            albumId
                        ).toString()
                    } else {
                        "embedded_art://${Uri.encode(uriStr)}"
                    }

                    val rawTitle = cursor.getString(titleCol).orEmpty()
                    val title = rawTitle.ifBlank {
                        displayName.substringBeforeLast('.').ifBlank { "TRACK_$mediaId" }
                    }
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                        "UNKNOWN ARTIST"
                    } else rawArtist
                    val rawAlbum = cursor.getString(albumCol).orEmpty()
                    val album = if (rawAlbum.isBlank() || rawAlbum.equals("<unknown>", ignoreCase = true)) {
                        "INTERNAL STORAGE"
                    } else rawAlbum
                    val folderName = if (bucketCol >= 0) {
                        cursor.getString(bucketCol)?.takeIf { it.isNotBlank() } ?: "INTERNAL"
                    } else "INTERNAL"
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(1000L)
                    val dateModified = if (modifiedCol >= 0) cursor.getLong(modifiedCol) else 0L
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L

                    val trackId = "ms_$mediaId"
                    val isMp3 = ext == "mp3" || mime.contains("mpeg") || mime == "audio/mp3"
                    val isPotentialLossless = ext in setOf("flac", "wav", "alac", "aiff", "aif") ||
                        mime.contains("flac") || mime.contains("wav") || mime.contains("pcm")
                    val shouldInspectHeader = isPotentialLossless || isMp3

                    var cachedHeader: LosslessHeaderInfo? = null
                    if (shouldInspectHeader) {
                        val cacheKey = FlacMetadataCache.buildKey(uriStr, dateModified, sizeBytes)
                        cachedHeader = FlacMetadataCache.get(cacheKey)
                        if (cachedHeader == null) {
                            uncachedJobs.add(LosslessInspectJob(trackId, contentUri, cacheKey))
                        }
                    }

                    val formatLabel = when {
                        cachedHeader != null -> cachedHeader.format
                        ext == "flac" || mime.contains("flac") -> "FLAC"
                        ext == "wav" || mime.contains("wav") -> "WAV"
                        ext == "alac" -> "ALAC"
                        ext == "opus" || mime.contains("opus") -> "OPUS"
                        ext == "ogg" || mime.contains("ogg") -> "OGG"
                        ext == "m4a" || ext == "aac" || mime.contains("aac") || mime.contains("mp4") -> "AAC"
                        isMp3 -> "MP3"
                        else -> ext.uppercase().ifBlank { "AUDIO" }
                    }

                    val isLossless = formatLabel in setOf("FLAC", "WAV", "ALAC", "AIFF")
                    val sampleRate = cachedHeader?.sampleRateHz ?: 44100
                    val bitDepth = cachedHeader?.bitDepth ?: 0
                    val channels = cachedHeader?.channels ?: 2

                    val mediaStoreBitrateKbps = if (bitrateCol >= 0) {
                        (cursor.getInt(bitrateCol) / 1000).takeIf { it in 16..9999 } ?: 0
                    } else 0
                    val estimatedLossyKbps = if (!isLossless && sizeBytes > 0L && durationMs > 1000L) {
                        ((sizeBytes * 8L) / durationMs).toInt().coerceIn(32, 512)
                    } else 0
                    val bitrateKbps = cachedHeader?.bitrateKbps?.takeIf { it > 0 }
                        ?: mediaStoreBitrateKbps.takeIf { it > 0 }
                        ?: estimatedLossyKbps

                    val seed = mediaId.toInt()
                    val waveform = RealWaveformExtractor.getCached(uriStr) ?: List(64) { idx ->
                        val v1 = abs(sin((idx * 0.29) + (seed % 19)))
                        val v2 = abs(sin((idx * 0.67) + (seed % 11))) * 0.42
                        ((v1 * 0.65 + v2) * 0.85 + 0.15).toFloat().coerceIn(0.15f, 1f)
                    }

                    val rawYear = if (yearCol >= 0) cursor.getInt(yearCol) else 0
                    val yearText = rawYear.takeIf { it in 1900..2100 }?.toString().orEmpty()
                    val rawTrackNum = if (trackCol >= 0) cursor.getInt(trackCol) else 0
                    val trackNumNormalized = if (rawTrackNum > 1000) rawTrackNum % 1000 else rawTrackNum
                    val trackNumberText = trackNumNormalized.takeIf { it in 1..999 }?.toString().orEmpty()
                    val composerText = if (composerCol >= 0) {
                        cursor.getString(composerCol)?.trim().orEmpty()
                    } else ""
                    val albumArtistText = if (albumArtistCol >= 0) {
                        cursor.getString(albumArtistCol)?.trim().orEmpty()
                    } else ""
                    val genreText = if (genreCol >= 0) {
                        cursor.getString(genreCol)?.trim().orEmpty()
                    } else ""

                    result.add(
                        AudioTrack(
                            id = trackId,
                            title = title,
                            artist = artist,
                            album = album,
                            uri = uriStr,
                            durationMs = durationMs,
                            formatLabel = formatLabel,
                            sampleRateHz = sampleRate,
                            bitDepth = bitDepth,
                            bitrateKbps = bitrateKbps,
                            channels = channels,
                            isLossless = isLossless,
                            coverResId = FALLBACK_COVERS[abs(seed) % FALLBACK_COVERS.size],
                            artworkUri = albumArtUri,
                            isBuiltIn = false,
                            waveformPeaks = waveform,
                            folderName = folderName,
                            replayGainDb = cachedHeader?.replayGainDb,
                            embeddedLyrics = cachedHeader?.embeddedLyrics,
                            albumArtist = albumArtistText,
                            genre = genreText,
                            year = yearText,
                            trackNumber = trackNumberText,
                            composer = composerText
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext DeviceLibraryScanResult(emptyList(), emptyList())
        } catch (_: Exception) {
            return@withContext DeviceLibraryScanResult(emptyList(), emptyList())
        }
        DeviceLibraryScanResult(result, uncachedJobs)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun inspectUncachedLosslessParallel(
        context: Context,
        jobs: List<LosslessInspectJob>
    ): Map<String, LosslessHeaderInfo> = withContext(Dispatchers.IO) {
        if (jobs.isEmpty()) return@withContext emptyMap()
        val parallelIo = Dispatchers.IO.limitedParallelism(HardwareProfile.current.ioParallelism.coerceIn(1, 4))
        val results = coroutineScope {
            jobs.map { job ->
                async(parallelIo) {
                    val info = FlacHeaderParser.inspect(context, job.uri)
                    if (info != null) {
                        FlacMetadataCache.put(job.cacheKey, info)
                        job.trackId to info
                    } else {
                        null
                    }
                }
            }.awaitAll().filterNotNull().toMap()
        }
        FlacMetadataCache.flushIfDirty(context)
        results
    }

    fun applyLosslessMetadata(
        tracks: List<AudioTrack>,
        inspected: Map<String, LosslessHeaderInfo>
    ): List<AudioTrack> {
        if (inspected.isEmpty()) return tracks
        return tracks.map { track ->
            val info = inspected[track.id] ?: return@map track
            track.copy(
                formatLabel = info.format,
                sampleRateHz = info.sampleRateHz,
                bitDepth = info.bitDepth,
                bitrateKbps = info.bitrateKbps.takeIf { it > 0 } ?: track.bitrateKbps,
                channels = info.channels,
                isLossless = info.format in setOf("FLAC", "WAV", "ALAC", "AIFF"),
                replayGainDb = info.replayGainDb ?: track.replayGainDb,
                embeddedLyrics = info.embeddedLyrics ?: track.embeddedLyrics
            )
        }
    }

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "alac", "aiff", "aif"
    )

    /**
     * Nudges Android's MediaScanner on standard public audio directories so newly downloaded
     * or copied songs are indexed immediately into [MediaStore] before a manual rescan.
     * Scoped-Storage friendly — skips silently if a folder is inaccessible.
     */
    suspend fun triggerMediaRescan(context: Context): Int = withContext(Dispatchers.IO) {
        val dirs = listOf(
            Environment.DIRECTORY_MUSIC,
            Environment.DIRECTORY_DOWNLOADS,
            Environment.DIRECTORY_PODCASTS,
            Environment.DIRECTORY_AUDIOBOOKS
        ).mapNotNull { dirType ->
            try {
                @Suppress("DEPRECATION")
                Environment.getExternalStoragePublicDirectory(dirType)
            } catch (_: Throwable) {
                null
            }
        }.filter { it.exists() && it.isDirectory && it.canRead() }

        val paths = ArrayList<String>()
        for (root in dirs) {
            collectAudioPaths(root, paths, depth = 0, maxDepth = 4, maxFiles = 1200)
        }
        if (paths.isEmpty()) return@withContext 0

        try {
            kotlinx.coroutines.withTimeoutOrNull(3500L) {
                kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                    var remaining = paths.size
                    val lock = Any()
                    MediaScannerConnection.scanFile(
                        context.applicationContext,
                        paths.toTypedArray(),
                        null
                    ) { _, _ ->
                        val done = synchronized(lock) {
                            remaining--
                            remaining <= 0
                        }
                        if (done && cont.isActive) {
                            cont.resumeWith(Result.success(paths.size))
                        }
                    }
                }
            } ?: paths.size
        } catch (_: Throwable) {
            0
        }
    }

    private fun collectAudioPaths(
        dir: File,
        out: MutableList<String>,
        depth: Int,
        maxDepth: Int,
        maxFiles: Int
    ) {
        if (depth > maxDepth || out.size >= maxFiles) return
        val children = try {
            dir.listFiles()
        } catch (_: Throwable) {
            null
        } ?: return
        for (child in children) {
            if (out.size >= maxFiles) break
            if (child.isDirectory) {
                if (!child.name.startsWith(".")) {
                    collectAudioPaths(child, out, depth + 1, maxDepth, maxFiles)
                }
            } else if (child.isFile) {
                val ext = child.extension.lowercase()
                if (ext in AUDIO_EXTENSIONS && child.length() > 16_384L) {
                    out.add(child.absolutePath)
                }
            }
        }
    }

    /**
     * Registers a debounced [ContentObserver] on [MediaStore.Audio.Media.EXTERNAL_CONTENT_URI]
     * so newly downloaded or copied tracks appear automatically while Walkman is running.
     */
    fun registerAudioStoreObserver(
        context: Context,
        debounceMs: Long = 1800L,
        onChanged: () -> Unit
    ): ContentObserver {
        val handler = Handler(Looper.getMainLooper())
        val triggerRunnable = Runnable { onChanged() }
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                super.onChange(selfChange)
                handler.removeCallbacks(triggerRunnable)
                handler.postDelayed(triggerRunnable, debounceMs)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                handler.removeCallbacks(triggerRunnable)
                handler.postDelayed(triggerRunnable, debounceMs)
            }
        }
        try {
            context.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        } catch (_: Throwable) {
            // Safe no-op if OS blocks observer registration
        }
        return observer
    }
}
