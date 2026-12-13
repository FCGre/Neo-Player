package com.example.data

import android.content.Context
import android.net.Uri
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

data class LosslessHeaderInfo(
    val format: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val channels: Int,
    val totalSamples: Long,
    val replayGainDb: Float? = null,
    val embeddedLyrics: String? = null,
    val bitrateKbps: Int = 0
)

/**
 * Direct binary header parser for:
 * - Native FLAC (`fLaC` STREAMINFO + `VORBIS_COMMENT` ReplayGain & embedded lyrics)
 * - RIFF/WAVE PCM headers
 * - MP3 (ID3v2.3/2.4 `TXXX` ReplayGain, `RVA2` volume gain, `USLT` embedded lyrics,
 *   plus MPEG-1/2/2.5 Layer III sync frame + Xing/Info/VBRI VBR bitrate & sample rate)
 */
object FlacHeaderParser {

    // MPEG Layer III bitrate tables (kbps)
    private val MPEG1_L3_BITRATES = intArrayOf(
        0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0
    )
    private val MPEG2_L3_BITRATES = intArrayOf(
        0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0
    )
    // Sample rates indexed by MPEG version (0 = 2.5, 2 = 2, 3 = 1)
    private val MPEG1_RATES = intArrayOf(44100, 48000, 32000)
    private val MPEG2_RATES = intArrayOf(22050, 24000, 16000)
    private val MPEG25_RATES = intArrayOf(11025, 12000, 8000)

    fun inspect(context: Context, uri: Uri): LosslessHeaderInfo? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(64)
                val read = readFully(stream, header)
                if (read < 10) return null

                when {
                    read >= 42 &&
                        header[0] == 'f'.code.toByte() &&
                        header[1] == 'L'.code.toByte() &&
                        header[2] == 'a'.code.toByte() &&
                        header[3] == 'C'.code.toByte() -> {
                        val base = parseFlacStreamInfo(header) ?: return null
                        val (rgDb, lyrics) = parseFlacVorbisComments(header, read, stream)
                        base.copy(replayGainDb = rgDb, embeddedLyrics = lyrics)
                    }
                    read >= 42 &&
                        header[0] == 'R'.code.toByte() &&
                        header[1] == 'I'.code.toByte() &&
                        header[2] == 'F'.code.toByte() &&
                        header[3] == 'F'.code.toByte() &&
                        header[8] == 'W'.code.toByte() &&
                        header[9] == 'A'.code.toByte() &&
                        header[10] == 'V'.code.toByte() &&
                        header[11] == 'E'.code.toByte() -> {
                        parseWavHeader(header)
                    }
                    header[0] == 'I'.code.toByte() &&
                        header[1] == 'D'.code.toByte() &&
                        header[2] == '3'.code.toByte() -> {
                        parseMp3WithId3v2(header, read, stream)
                    }
                    isMpegSyncAt(header, 0, read) -> {
                        parseMp3FramesFromStream(header, read, stream, replayGainDb = null, lyrics = null)
                    }
                    else -> null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses raw MP3 byte stream (ID3v2 + first MPEG Layer III frame) directly from an InputStream.
     * Exposed internally for unit testing without Android ContentResolver.
     */
    internal fun inspectMp3Stream(stream: InputStream): LosslessHeaderInfo? {
        val header = ByteArray(64)
        val read = readFully(stream, header)
        if (read < 10) return null
        return if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) {
            parseMp3WithId3v2(header, read, stream)
        } else {
            parseMp3FramesFromStream(header, read, stream, replayGainDb = null, lyrics = null)
        }
    }

    private fun parseMp3WithId3v2(
        initialHeader: ByteArray,
        initialRead: Int,
        stream: InputStream
    ): LosslessHeaderInfo? {
        val majorVersion = initialHeader[3].toInt() and 0xFF
        val flags = initialHeader[5].toInt() and 0xFF
        val tagSize = ((initialHeader[6].toInt() and 0x7F) shl 21) or
            ((initialHeader[7].toInt() and 0x7F) shl 14) or
            ((initialHeader[8].toInt() and 0x7F) shl 7) or
            (initialHeader[9].toInt() and 0x7F)
        val hasFooter = (flags and 0x10) != 0
        val totalTagBytes = 10 + tagSize + if (hasFooter) 10 else 0

        // Read up to 192KB of ID3v2 tag for TXXX ReplayGain, RVA2, and USLT lyrics; skip any large APIC art safely
        val inspectLimit = totalTagBytes.coerceAtMost(192 * 1024)
        val tagBuf = ByteArray(inspectLimit)
        val copyInit = initialRead.coerceAtMost(inspectLimit)
        System.arraycopy(initialHeader, 0, tagBuf, 0, copyInit)
        var tagRead = copyInit
        if (inspectLimit > copyInit) {
            tagRead += readFully(stream, tagBuf, copyInit, inspectLimit - copyInit)
        }

        var replayGainDb: Float? = null
        var lyrics: String? = null
        if (majorVersion == 3 || majorVersion == 4) {
            val parsed = parseId3v2Frames(tagBuf, tagRead, majorVersion, flags)
            replayGainDb = parsed.first
            lyrics = parsed.second
        }

        // Advance stream cleanly to the exact end of the ID3v2 tag before scanning MPEG frames
        val remainingTagToSkip = (totalTagBytes - tagRead).coerceAtLeast(0)
        val firstAudioChunk: ByteArray
        val firstAudioLen: Int
        if (totalTagBytes < initialRead) {
            // Tiny ID3v2 tag already completely inside initialHeader
            val rem = initialRead - totalTagBytes
            firstAudioChunk = ByteArray(rem)
            System.arraycopy(initialHeader, totalTagBytes, firstAudioChunk, 0, rem)
            firstAudioLen = rem
        } else {
            if (remainingTagToSkip > 0) {
                skipFully(stream, remainingTagToSkip.toLong())
            }
            firstAudioChunk = ByteArray(0)
            firstAudioLen = 0
        }

        return parseMp3FramesFromStream(firstAudioChunk, firstAudioLen, stream, replayGainDb, lyrics)
    }

    private fun parseId3v2Frames(
        buf: ByteArray,
        limit: Int,
        majorVersion: Int,
        headerFlags: Int
    ): Pair<Float?, String?> {
        var pos = 10
        // Skip optional extended header
        if ((headerFlags and 0x40) != 0 && pos + 4 <= limit) {
            val extSize = if (majorVersion == 4) {
                readSynchsafeInt(buf, pos)
            } else {
                4 + readBigEndianInt(buf, pos)
            }
            pos += extSize.coerceAtLeast(4)
        }

        var replayGainDb: Float? = null
        var lyrics: String? = null
        var framesVisited = 0

        while (pos + 10 <= limit && framesVisited < 96) {
            framesVisited++
            if (buf[pos].toInt() == 0) break // Padding reached
            val frameId = String(buf, pos, 4, StandardCharsets.ISO_8859_1)
            val frameSize = if (majorVersion == 4) {
                readSynchsafeInt(buf, pos + 4)
            } else {
                readBigEndianInt(buf, pos + 4)
            }
            pos += 10
            if (frameSize <= 0 || frameSize > 16 * 1024 * 1024) break
            if (pos + frameSize > limit) {
                // Frame truncated (e.g. huge APIC cover art) — stop scanning tag buffer safely
                break
            }

            when (frameId) {
                "TXXX" -> {
                    val parsedRg = parseTxxxReplayGain(buf, pos, frameSize)
                    if (parsedRg != null && replayGainDb == null) {
                        replayGainDb = parsedRg
                    }
                }
                "RVA2" -> {
                    val parsedRva = parseRva2Gain(buf, pos, frameSize)
                    if (parsedRva != null && replayGainDb == null) {
                        replayGainDb = parsedRva
                    }
                }
                "USLT" -> {
                    if (lyrics == null) {
                        val parsedLyrics = parseUsltLyrics(buf, pos, frameSize)
                        if (!parsedLyrics.isNullOrBlank()) {
                            lyrics = parsedLyrics
                        }
                    }
                }
            }
            pos += frameSize
        }
        return replayGainDb to lyrics
    }

    private fun parseTxxxReplayGain(buf: ByteArray, start: Int, len: Int): Float? {
        if (len < 4) return null
        val encoding = buf[start].toInt() and 0xFF
        val contentStart = start + 1
        val contentEnd = start + len
        val termIdx = findNullTerminator(buf, contentStart, contentEnd, encoding)
        if (termIdx <= contentStart) return null
        val termLen = if (encoding == 1 || encoding == 2) 2 else 1
        val desc = decodeId3Text(buf, contentStart, termIdx - contentStart, encoding).trim().uppercase()
        if (desc != "REPLAYGAIN_TRACK_GAIN" && desc != "R128_TRACK_GAIN") return null
        val valStart = termIdx + termLen
        if (valStart >= contentEnd) return null
        val rawVal = decodeId3Text(buf, valStart, contentEnd - valStart, encoding)
            .replace("\u0000", "")
            .replace("dB", "", ignoreCase = true)
            .trim()
        val parsed = rawVal.toFloatOrNull() ?: return null
        return if (desc == "R128_TRACK_GAIN") parsed / 256f else parsed
    }

    private fun parseRva2Gain(buf: ByteArray, start: Int, len: Int): Float? {
        // RVA2: <identification string>\0 + repeated [channelType(1), peakAdj(2 signed 1/512 dB), peakBits(1), ...]
        val end = start + len
        var pos = start
        while (pos < end && buf[pos].toInt() != 0) pos++
        pos++ // skip null terminator
        while (pos + 4 <= end) {
            val channelType = buf[pos].toInt() and 0xFF
            val gainFixed = ((buf[pos + 1].toInt() shl 8) or (buf[pos + 2].toInt() and 0xFF)).toShort().toInt()
            val peakBits = buf[pos + 3].toInt() and 0xFF
            val peakBytes = (peakBits + 7) / 8
            if (channelType == 1) { // Master volume channel
                return (gainFixed / 512.0f).coerceIn(-18f, 18f)
            }
            pos += 4 + peakBytes
        }
        return null
    }

    private fun parseUsltLyrics(buf: ByteArray, start: Int, len: Int): String? {
        if (len < 6) return null
        val encoding = buf[start].toInt() and 0xFF
        // Bytes [start+1 .. start+3] = 3-byte ISO-639-2 language code
        val descStart = start + 4
        val end = start + len
        val termIdx = findNullTerminator(buf, descStart, end, encoding)
        val termLen = if (encoding == 1 || encoding == 2) 2 else 1
        val textStart = if (termIdx in descStart until end) termIdx + termLen else descStart
        if (textStart >= end) return null
        return decodeId3Text(buf, textStart, end - textStart, encoding)
            .replace("\u0000", "")
            .trim()
            .takeIf { it.isNotBlank() }
    }

    private fun findNullTerminator(buf: ByteArray, start: Int, end: Int, encoding: Int): Int {
        if (encoding == 1 || encoding == 2) {
            var i = start
            while (i + 1 < end) {
                if (buf[i].toInt() == 0 && buf[i + 1].toInt() == 0) return i
                i += 2
            }
            return -1
        } else {
            for (i in start until end) {
                if (buf[i].toInt() == 0) return i
            }
            return -1
        }
    }

    private fun decodeId3Text(buf: ByteArray, offset: Int, length: Int, encoding: Int): String {
        if (length <= 0) return ""
        return try {
            when (encoding) {
                0 -> String(buf, offset, length, StandardCharsets.ISO_8859_1)
                1 -> {
                    // UTF-16 with BOM
                    if (length >= 2 && (buf[offset].toInt() and 0xFF) == 0xFF && (buf[offset + 1].toInt() and 0xFF) == 0xFE) {
                        String(buf, offset + 2, length - 2, StandardCharsets.UTF_16LE)
                    } else if (length >= 2 && (buf[offset].toInt() and 0xFF) == 0xFE && (buf[offset + 1].toInt() and 0xFF) == 0xFF) {
                        String(buf, offset + 2, length - 2, StandardCharsets.UTF_16BE)
                    } else {
                        String(buf, offset, length, StandardCharsets.UTF_16)
                    }
                }
                2 -> String(buf, offset, length, StandardCharsets.UTF_16BE)
                3 -> String(buf, offset, length, StandardCharsets.UTF_8)
                else -> String(buf, offset, length, Charset.defaultCharset())
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseMp3FramesFromStream(
        prefix: ByteArray,
        prefixLen: Int,
        stream: InputStream,
        replayGainDb: Float?,
        lyrics: String?
    ): LosslessHeaderInfo? {
        val scanBuf = ByteArray(16 * 1024)
        val pCopy = prefixLen.coerceAtMost(scanBuf.size)
        if (pCopy > 0) System.arraycopy(prefix, 0, scanBuf, 0, pCopy)
        val extra = if (pCopy < scanBuf.size) readFully(stream, scanBuf, pCopy, scanBuf.size - pCopy) else 0
        val totalLen = pCopy + extra
        if (totalLen < 4) return null

        var offset = 0
        while (offset + 4 <= totalLen) {
            if (isMpegSyncAt(scanBuf, offset, totalLen)) {
                val b1 = scanBuf[offset + 1].toInt() and 0xFF
                val b2 = scanBuf[offset + 2].toInt() and 0xFF
                val b3 = scanBuf[offset + 3].toInt() and 0xFF

                val versionId = (b1 ushr 3) and 0x03 // 3 = MPEG1, 2 = MPEG2, 0 = MPEG2.5
                val layer = (b1 ushr 1) and 0x03     // 1 = Layer III
                val bitrateIdx = (b2 ushr 4) and 0x0F
                val rateIdx = (b2 ushr 2) and 0x03
                val channelMode = (b3 ushr 6) and 0x03

                if (versionId != 1 && layer == 1 && bitrateIdx in 1..14 && rateIdx in 0..2) {
                    val sampleRate = when (versionId) {
                        3 -> MPEG1_RATES[rateIdx]
                        2 -> MPEG2_RATES[rateIdx]
                        else -> MPEG25_RATES[rateIdx]
                    }
                    val frameBitrateKbps = if (versionId == 3) {
                        MPEG1_L3_BITRATES[bitrateIdx]
                    } else {
                        MPEG2_L3_BITRATES[bitrateIdx]
                    }
                    val channels = if (channelMode == 3) 1 else 2

                    // Inspect optional Xing / Info / VBRI VBR header for accurate average VBR bitrate
                    val sideInfoSize = when {
                        versionId == 3 && channels == 1 -> 17
                        versionId == 3 -> 32
                        channels == 1 -> 9
                        else -> 17
                    }
                    val samplesPerFrame = if (versionId == 3) 1152 else 576
                    var effectiveBitrateKbps = frameBitrateKbps

                    val xingPos = offset + 4 + sideInfoSize
                    if (xingPos + 16 <= totalLen) {
                        val tag = String(scanBuf, xingPos, 4, StandardCharsets.ISO_8859_1)
                        if (tag == "Xing" || tag == "Info") {
                            val xingFlags = readBigEndianInt(scanBuf, xingPos + 4)
                            var cur = xingPos + 8
                            var vbrFrames = 0L
                            var vbrBytes = 0L
                            if ((xingFlags and 0x01) != 0 && cur + 4 <= totalLen) {
                                vbrFrames = readBigEndianInt(scanBuf, cur).toLong() and 0xFFFFFFFFL
                                cur += 4
                            }
                            if ((xingFlags and 0x02) != 0 && cur + 4 <= totalLen) {
                                vbrBytes = readBigEndianInt(scanBuf, cur).toLong() and 0xFFFFFFFFL
                            }
                            if (vbrFrames > 0L && vbrBytes > 0L) {
                                val durationSec = (vbrFrames.toDouble() * samplesPerFrame) / sampleRate.toDouble()
                                if (durationSec > 0.5) {
                                    val avgKbps = ((vbrBytes * 8.0) / (durationSec * 1000.0)).toInt()
                                    if (avgKbps in 32..320) {
                                        effectiveBitrateKbps = avgKbps
                                    }
                                }
                            }
                        }
                    }

                    val vbriPos = offset + 4 + 32
                    if (effectiveBitrateKbps == frameBitrateKbps && vbriPos + 18 <= totalLen) {
                        val tag = String(scanBuf, vbriPos, 4, StandardCharsets.ISO_8859_1)
                        if (tag == "VBRI") {
                            val vbrBytes = readBigEndianInt(scanBuf, vbriPos + 10).toLong() and 0xFFFFFFFFL
                            val vbrFrames = readBigEndianInt(scanBuf, vbriPos + 14).toLong() and 0xFFFFFFFFL
                            if (vbrFrames > 0L && vbrBytes > 0L) {
                                val durationSec = (vbrFrames.toDouble() * samplesPerFrame) / sampleRate.toDouble()
                                if (durationSec > 0.5) {
                                    val avgKbps = ((vbrBytes * 8.0) / (durationSec * 1000.0)).toInt()
                                    if (avgKbps in 32..320) {
                                        effectiveBitrateKbps = avgKbps
                                    }
                                }
                            }
                        }
                    }

                    return LosslessHeaderInfo(
                        format = "MP3",
                        sampleRateHz = sampleRate,
                        bitDepth = 0,
                        channels = channels,
                        totalSamples = 0L,
                        replayGainDb = replayGainDb,
                        embeddedLyrics = lyrics,
                        bitrateKbps = effectiveBitrateKbps
                    )
                }
            }
            offset++
        }

        // If we found ID3v2 ReplayGain/lyrics even without sync frame in first 16KB, preserve them
        return if (replayGainDb != null || lyrics != null) {
            LosslessHeaderInfo(
                format = "MP3",
                sampleRateHz = 44100,
                bitDepth = 0,
                channels = 2,
                totalSamples = 0L,
                replayGainDb = replayGainDb,
                embeddedLyrics = lyrics,
                bitrateKbps = 0
            )
        } else null
    }

    private fun isMpegSyncAt(buf: ByteArray, offset: Int, limit: Int): Boolean {
        if (offset + 4 > limit) return false
        val b0 = buf[offset].toInt() and 0xFF
        val b1 = buf[offset + 1].toInt() and 0xFF
        val b2 = buf[offset + 2].toInt() and 0xFF
        if (b0 != 0xFF || (b1 and 0xE0) != 0xE0) return false
        val versionId = (b1 ushr 3) and 0x03
        val layer = (b1 ushr 1) and 0x03
        val bitrateIdx = (b2 ushr 4) and 0x0F
        val rateIdx = (b2 ushr 2) and 0x03
        return versionId != 1 && layer == 1 && bitrateIdx in 1..14 && rateIdx in 0..2
    }

    private fun readBigEndianInt(buf: ByteArray, pos: Int): Int {
        return ((buf[pos].toInt() and 0xFF) shl 24) or
            ((buf[pos + 1].toInt() and 0xFF) shl 16) or
            ((buf[pos + 2].toInt() and 0xFF) shl 8) or
            (buf[pos + 3].toInt() and 0xFF)
    }

    private fun readSynchsafeInt(buf: ByteArray, pos: Int): Int {
        return ((buf[pos].toInt() and 0x7F) shl 21) or
            ((buf[pos + 1].toInt() and 0x7F) shl 14) or
            ((buf[pos + 2].toInt() and 0x7F) shl 7) or
            (buf[pos + 3].toInt() and 0x7F)
    }

    private fun parseFlacStreamInfo(bytes: ByteArray): LosslessHeaderInfo? {
        val blockType = bytes[4].toInt() and 0x7F
        if (blockType != 0) return null

        val b18 = bytes[18].toLong() and 0xFF
        val b19 = bytes[19].toLong() and 0xFF
        val b20 = bytes[20].toLong() and 0xFF
        val b21 = bytes[21].toLong() and 0xFF
        val b22 = bytes[22].toLong() and 0xFF
        val b23 = bytes[23].toLong() and 0xFF
        val b24 = bytes[24].toLong() and 0xFF
        val b25 = bytes[25].toLong() and 0xFF

        val sampleRate = ((b18 shl 12) or (b19 shl 4) or (b20 ushr 4)).toInt()
        val channels = (((b20 ushr 1) and 0x07L) + 1L).toInt()
        val bitDepth = ((((b20 and 0x01L) shl 4) or (b21 ushr 4)) + 1L).toInt()
        val totalSamples = ((b21 and 0x0FL) shl 32) or
            (b22 shl 24) or (b23 shl 16) or (b24 shl 8) or b25

        if (sampleRate <= 0) return null
        return LosslessHeaderInfo(
            format = "FLAC",
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            channels = channels,
            totalSamples = totalSamples
        )
    }

    /**
     * Walks subsequent FLAC metadata blocks (capped safely at 192KB) looking for
     * VORBIS_COMMENT (type 4) containing REPLAYGAIN_TRACK_GAIN and LYRICS/UNSYNCEDLYRICS.
     */
    private fun parseFlacVorbisComments(
        initialHeader: ByteArray,
        initialRead: Int,
        stream: InputStream
    ): Pair<Float?, String?> {
        var replayGainDb: Float? = null
        var lyrics: String? = null
        try {
            val isLastFirst = (initialHeader[4].toInt() and 0x80) != 0
            if (isLastFirst) return null to null

            val firstLen = ((initialHeader[5].toInt() and 0xFF) shl 16) or
                ((initialHeader[6].toInt() and 0xFF) shl 8) or
                (initialHeader[7].toInt() and 0xFF)

            val extraBuf = ByteArray(192 * 1024)
            val extraRead = readFully(stream, extraBuf)
            val combined = ByteArray(initialRead + extraRead)
            System.arraycopy(initialHeader, 0, combined, 0, initialRead)
            if (extraRead > 0) {
                System.arraycopy(extraBuf, 0, combined, initialRead, extraRead)
            }

            var pos = 8 + firstLen
            var blocksVisited = 0
            while (pos + 4 <= combined.size && blocksVisited < 12) {
                blocksVisited++
                val headerByte = combined[pos].toInt() and 0xFF
                val isLast = (headerByte and 0x80) != 0
                val type = headerByte and 0x7F
                val blockLen = ((combined[pos + 1].toInt() and 0xFF) shl 16) or
                    ((combined[pos + 2].toInt() and 0xFF) shl 8) or
                    (combined[pos + 3].toInt() and 0xFF)
                pos += 4

                if (blockLen < 0 || pos + blockLen > combined.size) break

                if (type == 4) {
                    val parsed = decodeVorbisCommentBlock(combined, pos, blockLen)
                    replayGainDb = parsed.first ?: replayGainDb
                    lyrics = parsed.second ?: lyrics
                    break
                }
                pos += blockLen
                if (isLast) break
            }
        } catch (_: Exception) {
        }
        return replayGainDb to lyrics
    }

    private fun decodeVorbisCommentBlock(
        data: ByteArray,
        start: Int,
        length: Int
    ): Pair<Float?, String?> {
        var replayGainDb: Float? = null
        var lyrics: String? = null
        val end = start + length
        val bb = ByteBuffer.wrap(data, start, length).order(ByteOrder.LITTLE_ENDIAN)
        if (bb.remaining() < 8) return null to null

        val vendorLen = bb.int
        if (vendorLen < 0 || bb.position() + vendorLen + 4 > end) return null to null
        bb.position(bb.position() + vendorLen)

        val commentCount = bb.int.coerceIn(0, 256)
        for (i in 0 until commentCount) {
            if (bb.remaining() < 4) break
            val cLen = bb.int
            if (cLen < 0 || cLen > 65_536 || bb.position() + cLen > end) break
            val commentStr = String(data, bb.position(), cLen, StandardCharsets.UTF_8)
            bb.position(bb.position() + cLen)

            val eqIdx = commentStr.indexOf('=')
            if (eqIdx <= 0) continue
            val key = commentStr.substring(0, eqIdx).trim().uppercase()
            val value = commentStr.substring(eqIdx + 1).trim()
            when (key) {
                "REPLAYGAIN_TRACK_GAIN", "R128_TRACK_GAIN" -> {
                    val cleaned = value.replace("dB", "", ignoreCase = true).trim()
                    cleaned.toFloatOrNull()?.let { parsedVal ->
                        replayGainDb = if (key == "R128_TRACK_GAIN") parsedVal / 256f else parsedVal
                    }
                }
                "LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS" -> {
                    if (value.isNotBlank() && lyrics == null) {
                        lyrics = value
                    }
                }
            }
        }
        return replayGainDb to lyrics
    }

    private fun parseWavHeader(bytes: ByteArray): LosslessHeaderInfo? {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        while (pos + 24 <= bytes.size) {
            val id0 = bytes[pos].toInt().toChar()
            val id1 = bytes[pos + 1].toInt().toChar()
            val id2 = bytes[pos + 2].toInt().toChar()
            val id3 = bytes[pos + 3].toInt().toChar()
            val chunkSize = bb.getInt(pos + 4)
            if (id0 == 'f' && id1 == 'm' && id2 == 't' && id3 == ' ') {
                val channels = bb.getShort(pos + 10).toInt() and 0xFFFF
                val sampleRate = bb.getInt(pos + 12)
                val bitsPerSample = bb.getShort(pos + 22).toInt() and 0xFFFF
                if (sampleRate > 0) {
                    return LosslessHeaderInfo(
                        format = "WAV",
                        sampleRateHz = sampleRate,
                        bitDepth = bitsPerSample,
                        channels = channels.coerceAtLeast(1),
                        totalSamples = 0L
                    )
                }
                return null
            }
            pos += 8 + chunkSize.coerceAtLeast(0)
        }
        return null
    }

    private fun readFully(stream: InputStream, target: ByteArray, startOffset: Int = 0, length: Int = target.size - startOffset): Int {
        var readTotal = 0
        while (readTotal < length) {
            val count = stream.read(target, startOffset + readTotal, length - readTotal)
            if (count <= 0) break
            readTotal += count
        }
        return readTotal
    }

    private fun skipFully(stream: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val scratch = ByteArray(4096)
        while (remaining > 0L) {
            val skipped = stream.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val n = stream.read(scratch, 0, remaining.coerceAtMost(scratch.size.toLong()).toInt())
                if (n <= 0) break
                remaining -= n
            }
        }
    }
}
