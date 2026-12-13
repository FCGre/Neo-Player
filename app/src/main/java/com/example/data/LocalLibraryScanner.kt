package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.R
import com.example.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.sin

/**
 * Zero-permission Storage Access Framework (SAF) audio scanner & metadata extractor.
 * Supports FLAC, WAV, ALAC, OPUS, OGG, MP3, M4A, AAC with direct FLAC STREAMINFO bit-depth inspection.
 */
object LocalLibraryScanner {

    private val SUPPORTED_EXTENSIONS = setOf(
        "flac", "wav", "mp3", "ogg", "opus", "m4a", "aac", "alac", "aiff", "aif"
    )

    private val FALLBACK_COVERS = listOf(
        R.drawable.img_cover_neon_rain_1797107785339,
        R.drawable.img_cover_chronos_tape_1797107786283,
        R.drawable.img_cover_chrome_overdrive_1797107786284
    )

    suspend fun importAudioUris(context: Context, uris: List<Uri>): List<AudioTrack> =
        withContext(Dispatchers.IO) {
            uris.mapNotNull { uri ->
                extractTrackMetadata(context, uri)
            }
        }

    suspend fun scanFolderTree(context: Context, treeUri: Uri): List<AudioTrack> =
        withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
            val found = mutableListOf<AudioTrack>()
            collectAudioRecursive(context, root, found, depth = 0)
            found
        }

    private fun collectAudioRecursive(
        context: Context,
        dir: DocumentFile,
        out: MutableList<AudioTrack>,
        depth: Int
    ) {
        if (depth > 4 || out.size >= 250) return
        val folderLabel = dir.name?.takeIf { it.isNotBlank() } ?: "IMPORTED"
        val children = dir.listFiles()

        val lrcMap = mutableMapOf<String, DocumentFile>()
        val cueFiles = mutableListOf<DocumentFile>()
        val audioDocs = mutableListOf<Pair<String, DocumentFile>>()

        for (child in children) {
            if (child.isDirectory) {
                collectAudioRecursive(context, child, out, depth + 1)
            } else if (child.isFile) {
                val name = child.name.orEmpty()
                val ext = name.substringAfterLast('.', "").lowercase()
                val mime = child.type.orEmpty().lowercase()
                when {
                    ext == "lrc" -> lrcMap[name.substringBeforeLast('.').lowercase()] = child
                    ext == "cue" -> cueFiles.add(child)
                    ext in SUPPORTED_EXTENSIONS || mime.startsWith("audio/") -> {
                        audioDocs.add(name to child)
                    }
                }
            }
        }

        // Parse any .cue sheets in this directory to split monolithic FLAC/WAV albums into chapters
        val cueSheets = cueFiles.mapNotNull { cueDoc ->
            readTextFromUri(context, cueDoc.uri)?.let { text ->
                val parsed = CueSheetParser.parse(text)
                if (parsed.chapters.isNotEmpty()) cueDoc.name.orEmpty().substringBeforeLast('.').lowercase() to parsed else null
            }
        }

        for ((name, doc) in audioDocs) {
            if (out.size >= 250) break
            val baseKey = name.substringBeforeLast('.').lowercase()
            val siblingLrcText = lrcMap[baseKey]?.let { readTextFromUri(context, it.uri) }
            val track = extractTrackMetadata(
                context = context,
                uri = doc.uri,
                displayNameHint = name,
                folderName = folderLabel,
                externalLrcText = siblingLrcText
            ) ?: continue

            val matchingCue = cueSheets.firstOrNull { (cueBase, sheet) ->
                cueBase == baseKey ||
                    sheet.chapters.any { ch -> ch.referencedFile.equals(name, ignoreCase = true) } ||
                    (audioDocs.size == 1 && cueSheets.size == 1 && track.isLossless)
            }?.second

            if (matchingCue != null) {
                out.addAll(CueSheetParser.expandTrackWithCue(track, matchingCue))
            } else {
                out.add(track)
            }
        }
    }

    fun readTextFromUri(context: Context, uri: Uri, maxBytes: Int = 512 * 1024): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(maxBytes)
                var total = 0
                while (total < maxBytes) {
                    val count = stream.read(buffer, total, maxBytes - total)
                    if (count <= 0) break
                    total += count
                }
                if (total > 0) String(buffer, 0, total, Charsets.UTF_8) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun extractTrackMetadata(
        context: Context,
        uri: Uri,
        displayNameHint: String? = null,
        folderName: String = "IMPORTED",
        externalLrcText: String? = null
    ): AudioTrack? {
        val displayName = displayNameHint ?: queryDisplayName(context, uri) ?: "UNKNOWN_SIGNAL"
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()

        // First inspect native FLAC/WAV headers for exact audiophile bit-depth, sample rate, ReplayGain & lyrics
        val losslessInfo = FlacHeaderParser.inspect(context, uri)

        var title = displayName.substringBeforeLast('.').ifBlank { displayName }
        var artist = "UNKNOWN OPERATOR"
        var album = "LOCAL ARCHIVE"
        var durationMs = 0L
        var bitrateKbps = 0
        var sampleRateHz = losslessInfo?.sampleRateHz ?: 44100
        var bitDepth = losslessInfo?.bitDepth ?: 0
        var channels = losslessInfo?.channels ?: 2
        var artworkUri: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }?.let { album = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { durationMs = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.let { bitrateKbps = it / 1000 }

            if (losslessInfo == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull()?.takeIf { it > 0 }?.let { sampleRateHz = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                    ?.toIntOrNull()?.takeIf { it > 0 }?.let { bitDepth = it }
            }

            // Cache embedded album art cleanly for Coil
            val picBytes = retriever.embeddedPicture
            if (picBytes != null && picBytes.isNotEmpty()) {
                val artDir = File(context.cacheDir, "track_art")
                if (!artDir.exists()) artDir.mkdirs()
                val artFile = File(artDir, "art_${uri.toString().hashCode()}.jpg")
                if (!artFile.exists()) {
                    FileOutputStream(artFile).use { it.write(picBytes) }
                }
                artworkUri = Uri.fromFile(artFile).toString()
            }
        } catch (_: Exception) {
            // Keep filename + FLAC header fallback even if platform retriever misses tags
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        if (durationMs <= 0L && losslessInfo != null && losslessInfo.totalSamples > 0L && losslessInfo.sampleRateHz > 0) {
            durationMs = (losslessInfo.totalSamples * 1000L) / losslessInfo.sampleRateHz
        }

        val formatLabel = when {
            losslessInfo != null -> losslessInfo.format
            ext == "flac" || mime.contains("flac") -> "FLAC"
            ext == "wav" || mime.contains("wav") || mime.contains("pcm") -> "WAV"
            ext == "alac" -> "ALAC"
            ext == "opus" || mime.contains("opus") -> "OPUS"
            ext == "ogg" || mime.contains("ogg") || mime.contains("vorbis") -> "OGG"
            ext == "m4a" || ext == "aac" || mime.contains("aac") || mime.contains("mp4") -> "AAC"
            ext == "mp3" || mime.contains("mpeg") -> "MP3"
            else -> ext.uppercase().ifBlank { "AUDIO" }
        }

        val isLossless = formatLabel in setOf("FLAC", "WAV", "ALAC", "AIFF")
        val idHash = uri.toString().hashCode()
        val fallbackCover = FALLBACK_COVERS[abs(idHash) % FALLBACK_COVERS.size]

        // Deterministic textured waveform preview seeded by URI
        val waveform = List(64) { idx ->
            val v1 = abs(sin((idx * 0.27) + (idHash % 17)))
            val v2 = abs(sin((idx * 0.63) + (idHash % 9))) * 0.45
            ((v1 * 0.65 + v2) * 0.85 + 0.15).toFloat().coerceIn(0.15f, 1f)
        }

        return AudioTrack(
            id = "local_${uri.toString().hashCode()}",
            title = title,
            artist = artist,
            album = album,
            uri = uri.toString(),
            durationMs = durationMs.coerceAtLeast(1000L),
            formatLabel = formatLabel,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            bitrateKbps = bitrateKbps,
            channels = channels,
            isLossless = isLossless,
            coverResId = fallbackCover,
            artworkUri = artworkUri,
            isBuiltIn = false,
            waveformPeaks = waveform,
            folderName = folderName,
            replayGainDb = losslessInfo?.replayGainDb,
            embeddedLyrics = losslessInfo?.embeddedLyrics ?: externalLrcText
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (col >= 0) cursor.getString(col) else null
                } else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }
}
