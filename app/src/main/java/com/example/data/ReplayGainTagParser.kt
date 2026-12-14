package com.example.data

import android.content.Context
import android.net.Uri
import java.io.InputStream
import java.nio.charset.StandardCharsets

/**
 * Zero-dependency ReplayGain metadata extractor supporting:
 * - MP3 ID3v2.3 / ID3v2.4 `TXXX` frames (`REPLAYGAIN_TRACK_GAIN`, `REPLAYGAIN_ALBUM_GAIN`)
 * - Ogg Vorbis / Opus comment headers (`REPLAYGAIN_TRACK_GAIN=...`, `R128_TRACK_GAIN=...`)
 * - MP4 / M4A `----` freeform iTunes atoms (`replaygain_track_gain`)
 *
 * Reads only a small bounded header window (<= 192 KB) so library scans stay fast and memory-safe.
 */
object ReplayGainTagParser {

    private const val MAX_SCAN_BYTES = 196_608

    fun extractReplayGainDb(context: Context, uriString: String, formatLabel: String): Float? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = readBounded(stream, MAX_SCAN_BYTES)
                if (header.isEmpty()) return@use null
                parseFromHeaderBytes(header, formatLabel)
            }
        }.getOrNull()
    }

    internal fun parseFromHeaderBytes(bytes: ByteArray, formatLabel: String): Float? {
        if (bytes.size < 16) return null
        val fmt = formatLabel.uppercase()

        // 1. MP3 / ID3v2 TXXX frames
        if (bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
            parseId3v2ReplayGain(bytes)?.let { return it }
        }

        // 2. Ogg Opus / Vorbis comment tags & R128_TRACK_GAIN (Q7.8 fixed-point dB relative to -23 LUFS)
        if (fmt == "OPUS" || fmt == "OGG" ||
            (bytes[0] == 'O'.code.toByte() && bytes[1] == 'g'.code.toByte() && bytes[2] == 'g'.code.toByte() && bytes[3] == 'S'.code.toByte())
        ) {
            parseVorbisOrOpusComment(bytes)?.let { return it }
        }

        // 3. MP4 / M4A / ALAC freeform atoms or ASCII fallback
        return parseAsciiKeyValueFallback(bytes)
    }

    internal fun parseId3v2ReplayGain(bytes: ByteArray): Float? {
        if (bytes.size < 10) return null
        val versionMajor = bytes[3].toInt() and 0xFF
        val flags = bytes[5].toInt() and 0xFF
        val tagSize = syncSafeInt(bytes, 6)
        val endLimit = minOf(bytes.size, 10 + tagSize)
        var pos = 10

        // Skip optional extended header
        if ((flags and 0x40) != 0 && pos + 4 <= endLimit) {
            val extSize = if (versionMajor == 4) syncSafeInt(bytes, pos) else bigEndianInt(bytes, pos)
            pos += if (versionMajor == 4) extSize.coerceAtLeast(6) else (extSize + 4).coerceAtLeast(4)
        }

        var albumFallback: Float? = null
        while (pos + 10 <= endLimit) {
            val f0 = bytes[pos].toInt() and 0xFF
            if (f0 == 0) break
            val frameId = String(bytes, pos, 4, StandardCharsets.ISO_8859_1)
            val frameSize = if (versionMajor == 4) syncSafeInt(bytes, pos + 4) else bigEndianInt(bytes, pos + 4)
            if (frameSize <= 0 || pos + 10 + frameSize > endLimit) break

            if (frameId == "TXXX") {
                val payloadStart = pos + 10
                val encoding = bytes[payloadStart].toInt() and 0xFF
                val text = decodeId3Text(bytes, payloadStart + 1, frameSize - 1, encoding)
                val parts = text.split('\u0000').filter { it.isNotEmpty() }
                if (parts.size >= 2) {
                    val key = parts[0].trim().uppercase()
                    val value = parts[1].trim()
                    if (key == "REPLAYGAIN_TRACK_GAIN") {
                        parseDbFloat(value)?.let { return it }
                    } else if (key == "REPLAYGAIN_ALBUM_GAIN" && albumFallback == null) {
                        albumFallback = parseDbFloat(value)
                    }
                }
            }
            pos += 10 + frameSize
        }
        return albumFallback
    }

    internal fun parseVorbisOrOpusComment(bytes: ByteArray): Float? {
        val text = String(bytes, StandardCharsets.ISO_8859_1)
        val trackMatch = Regex("""REPLAYGAIN_TRACK_GAIN\s*=\s*([+-]?\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
            .find(text)
        if (trackMatch != null) {
            trackMatch.groupValues[1].toFloatOrNull()?.coerceIn(-18f, 18f)?.let { return it }
        }
        // Opus R128_TRACK_GAIN is stored in 1/256 dB increments relative to -23 LUFS (+5 dB offset vs ReplayGain -18 LUFS)
        val r128Match = Regex("""R128_TRACK_GAIN\s*=\s*([+-]?\d+)""", RegexOption.IGNORE_CASE)
            .find(text)
        if (r128Match != null) {
            val q78 = r128Match.groupValues[1].toIntOrNull()
            if (q78 != null) {
                return ((q78 / 256.0f) + 5.0f).coerceIn(-18f, 18f)
            }
        }
        val albumMatch = Regex("""REPLAYGAIN_ALBUM_GAIN\s*=\s*([+-]?\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
            .find(text)
        return albumMatch?.groupValues?.get(1)?.toFloatOrNull()?.coerceIn(-18f, 18f)
    }

    private fun parseAsciiKeyValueFallback(bytes: ByteArray): Float? {
        val text = String(bytes, StandardCharsets.ISO_8859_1)
        val match = Regex(
            """replaygain_track_gain[\u0000-\u0020:=a-zA-Z]{0,24}([+-]?\d+(?:\.\d+)?)\s*dB""",
            RegexOption.IGNORE_CASE
        ).find(text)
        return match?.groupValues?.get(1)?.toFloatOrNull()?.coerceIn(-18f, 18f)
    }

    private fun decodeId3Text(bytes: ByteArray, offset: Int, length: Int, encoding: Int): String {
        if (length <= 0 || offset + length > bytes.size) return ""
        return when (encoding) {
            1 -> runCatching { String(bytes, offset, length, StandardCharsets.UTF_16) }.getOrDefault("")
            2 -> runCatching { String(bytes, offset, length, StandardCharsets.UTF_16BE) }.getOrDefault("")
            3 -> runCatching { String(bytes, offset, length, StandardCharsets.UTF_8) }.getOrDefault("")
            else -> runCatching { String(bytes, offset, length, StandardCharsets.ISO_8859_1) }.getOrDefault("")
        }
    }

    private fun parseDbFloat(raw: String): Float? {
        val m = Regex("""([+-]?\d+(?:\.\d+)?)""").find(raw) ?: return null
        return m.groupValues[1].toFloatOrNull()?.coerceIn(-18f, 18f)
    }

    private fun syncSafeInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)

    private fun bigEndianInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun readBounded(stream: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val read = stream.read(out, total, maxBytes - total)
            if (read <= 0) break
            total += read
        }
        return if (total == maxBytes) out else out.copyOf(total)
    }
}
