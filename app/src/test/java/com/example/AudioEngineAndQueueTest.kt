package com.example

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.audio.AudioEngineBus
import com.example.audio.BiquadFilter
import com.example.audio.CyberDspAudioProcessor
import com.example.audio.RealTimeFft
import com.example.data.LrcLibOnlineFetcher
import com.example.data.M3u8PlaylistCodec
import com.example.data.TrackTagOverrideHelper
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.TrackPlayStat
import com.example.model.TrackTagOverride
import com.example.ui.screens.VaultBrowseMode
import com.example.ui.screens.VaultFilter
import com.example.ui.screens.VaultQueryEngine
import com.example.ui.screens.VaultSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Fast pure-JVM unit tests verifying DSP math integrity, FFT spectral detection,
 * Vault filtering/sorting/grouping, and tag override resolution.
 */
@OptIn(UnstableApi::class)
class AudioEngineAndQueueTest {

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String = "Kuro Artist",
        album: String = "Neo Album",
        format: String = "FLAC",
        sampleRateHz: Int = 96000,
        bitDepth: Int = 24,
        isLossless: Boolean = true,
        isFavorite: Boolean = false,
        artworkUri: String? = "content://art/$id"
    ) = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = 215_000L,
        uri = "content://media/audio/$id",
        formatLabel = format,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        bitrateKbps = if (isLossless) 2400 else 320,
        isLossless = isLossless,
        artworkUri = artworkUri,
        folderName = if (isLossless) "HiRes" else "MP3s",
        isFavorite = isFavorite
    )

    @Test
    fun biquadFilter_allFilterModesProduceFiniteStableOutput() {
        val sampleRate = 48_000.0
        val modes = listOf(
            BiquadFilter.FilterType.LOW_SHELF to 80.0,
            BiquadFilter.FilterType.PEAKING to 1000.0,
            BiquadFilter.FilterType.HIGH_SHELF to 8000.0,
            BiquadFilter.FilterType.LOW_PASS to 12000.0
        )

        for ((type, freq) in modes) {
            val filter = BiquadFilter()
            filter.configure(type = type, sampleRate = sampleRate, frequencyHz = freq, gainDb = 6.0, q = 1.414)
            var peak = 0f
            for (i in 0 until 2048) {
                val input = (0.5 * sin(2.0 * PI * 440.0 * i / sampleRate)).toFloat()
                val out = filter.process(input)
                assertTrue("Filter $type emitted non-finite sample at $i", out.isFinite())
                peak = maxOf(peak, abs(out))
            }
            assertTrue("Filter $type should pass signal with non-zero energy", peak > 0.05f)
            assertTrue("Filter $type output should stay bounded (< 4.0)", peak < 4.0f)
        }
    }

    @Test
    fun biquadFilter_zeroGainPeakingActsAsUnityPassThrough() {
        val filter = BiquadFilter()
        filter.configure(BiquadFilter.FilterType.PEAKING, 48_000.0, 1000.0, gainDb = 0.0, q = 1.414)
        for (i in 0 until 256) {
            val x = (0.4 * sin(2.0 * PI * 1000.0 * i / 48_000.0)).toFloat()
            val y = filter.process(x)
            assertEquals(x, y, 1e-5f)
        }
    }

    @Test
    fun realTimeFft_detectsToneEnergyAndProducesBoundedBands() {
        val fft = RealTimeFft(fftSize = 512, bandCount = 32)
        val samples = FloatArray(512) { i ->
            val bass = 0.55 * sin(2.0 * PI * 90.0 * i / 48_000.0)
            val mid = 0.45 * sin(2.0 * PI * 1000.0 * i / 48_000.0)
            (bass + mid).toFloat()
        }
        val bands = FloatArray(32)
        val peaks = FloatArray(32)

        val bassEnergy = fft.analyzeFast(
            monoSamples = samples,
            sampleRateHz = 48_000,
            sensitivity = 1.0f,
            outBands = bands,
            outPeaks = peaks
        )

        assertTrue("FFT bassEnergy should be finite and positive", bassEnergy.isFinite() && bassEnergy > 0.05f)
        var maxBand = 0f
        for (b in bands.indices) {
            assertTrue("Band $b must be finite", bands[b].isFinite())
            assertTrue("Band $b must be in [0, 1]", bands[b] in 0f..1f)
            assertTrue("Peak $b must be >= band", peaks[b] >= bands[b] - 1e-4f)
            maxBand = maxOf(maxBand, bands[b])
        }
        assertTrue("Composite tone should strongly excite spectral bands", maxBand > 0.25f)
    }

    @Test
    fun cyberDspAudioProcessor_pureDirectAndEqProduceCleanFiniteStereoFrames() {
        val processor = CyberDspAudioProcessor(preferFloatOutput = false, targetOutputSampleRateHz = 0)
        val format = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)
        val outFormat = processor.configure(format)
        assertEquals(48_000, outFormat.sampleRate)
        assertEquals(2, outFormat.channelCount)
        assertEquals(C.ENCODING_PCM_16BIT, outFormat.encoding)
        processor.flush()

        val frameCount = 512
        val inputBuffer = ByteBuffer.allocateDirect(frameCount * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frameCount) {
            val s = (sin(2.0 * PI * 440.0 * i / 48_000.0) * 14_000.0).toInt().toShort()
            inputBuffer.putShort(s)
            inputBuffer.putShort(s)
        }
        inputBuffer.flip()

        // 1. Pure Direct pass-through
        AudioEngineBus.updateDspConfig { DspConfig(pureDirectBypass = true) }
        processor.queueInput(inputBuffer)
        val directOut = processor.output
        assertEquals(frameCount * 4, directOut.remaining())
        var nonZeroDirect = 0
        while (directOut.remaining() >= 2) {
            if (directOut.short.toInt() != 0) nonZeroDirect++
        }
        assertTrue("Pure direct output should contain audio samples", nonZeroDirect > 100)

        // 2. Active EQ + Stereo Width + Limiter safety
        inputBuffer.rewind()
        AudioEngineBus.updateDspConfig {
            DspConfig(
                pureDirectBypass = false,
                eqEnabled = true,
                bandGainsDb = listOf(4f, 3f, 1f, 0f, -1f, 0f, 1f, 2f, 3f, 2f),
                preampDb = 2f,
                stereoWidth = 1.25f,
                tapeWarmth = 0.25f
            )
        }
        processor.queueInput(inputBuffer)
        val eqOut = processor.output
        assertEquals(frameCount * 4, eqOut.remaining())
        var nonZeroEq = 0
        while (eqOut.remaining() >= 2) {
            if (eqOut.short.toInt() != 0) nonZeroEq++
        }
        assertTrue("EQ-processed output should contain audio samples", nonZeroEq > 100)

        // Reset shared DSP bus to clean default
        AudioEngineBus.updateDspConfig { DspConfig() }
        processor.reset()
    }

    @Test
    fun vaultQueryEngine_filtersSortsAndGroupsAccurately() {
        val t1 = sampleTrack(id = "1", title = "Zeta Wave", artist = "Beta", album = "Signals", format = "FLAC", sampleRateHz = 192000, bitDepth = 24, isLossless = true, isFavorite = true)
        val t2 = sampleTrack(id = "2", title = "Alpha Tape", artist = "Alpha", album = "Signals", format = "MP3", sampleRateHz = 44100, bitDepth = 16, isLossless = false, isFavorite = false)
        val t3 = sampleTrack(id = "3", title = "Mono Pulse", artist = "Beta", album = "Archive", format = "WAV", sampleRateHz = 96000, bitDepth = 24, isLossless = true, isFavorite = false)
        val library = listOf(t1, t2, t3)

        val flacOnly = VaultQueryEngine.filterAndSortTracks(library, "", VaultFilter.FLAC, VaultSort.TITLE)
        assertEquals(listOf("3", "1"), flacOnly.map { it.id })

        val favs = VaultQueryEngine.filterAndSortTracks(library, "", VaultFilter.FAVORITES, VaultSort.RECENT)
        assertEquals(listOf("1"), favs.map { it.id })

        val searchBeta = VaultQueryEngine.filterAndSortTracks(library, "beta", VaultFilter.ALL, VaultSort.HIRES)
        assertEquals(listOf("1", "3"), searchBeta.map { it.id })

        val albumGroups = VaultQueryEngine.buildGroups(
            filteredTracks = library,
            playlists = emptyList(),
            allTracks = library,
            playStats = mapOf("1" to TrackPlayStat("1", playCount = 5, totalListenedMs = 500_000L, lastPlayedEpochMs = 1000L)),
            browseMode = VaultBrowseMode.ALBUMS
        )
        assertEquals(listOf("Archive", "Signals"), albumGroups.map { it.title })
        assertEquals(2, albumGroups.first { it.title == "Signals" }.tracks.size)
    }

    @Test
    fun trackTagOverrideHelper_appliesOverridesAndClearCoverSentinel() {
        val original = sampleTrack(id = "trk_9", title = "Raw Name", artist = "Raw Artist", artworkUri = "content://art/original")

        val override = TrackTagOverride(
            trackId = "trk_9",
            title = "Mastered Cut",
            artist = "Kuro Synth",
            album = "Midnight Cassette",
            customArtworkUri = TrackTagOverrideHelper.CLEAR_ARTWORK_SENTINEL,
            genre = "Synthwave",
            year = "2026"
        )

        val applied = TrackTagOverrideHelper.applyTagOverride(original, override)
        assertEquals("Mastered Cut", applied.title)
        assertEquals("Kuro Synth", applied.artist)
        assertEquals("Midnight Cassette", applied.album)
        assertEquals("Synthwave", applied.genre)
        assertEquals("2026", applied.year)
        assertNull("Clear artwork sentinel must clear artworkUri", applied.artworkUri)
        assertFalse(applied.title == original.title)
    }

    @Test
    fun m3u8PlaylistCodec_encodesAndMatchesByUriStemAndExtInf() {
        val t1 = sampleTrack(id = "10", title = "Neon Drive", artist = "Kuro")
        val t2 = sampleTrack(id = "20", title = "Tape Echo", artist = "Shiori")
        val library = listOf(t1, t2)

        val encoded = M3u8PlaylistCodec.encode("Night Mix", library)
        assertTrue(encoded.startsWith("#EXTM3U"))
        assertTrue(encoded.contains("#PLAYLIST:Night Mix"))
        assertTrue(encoded.contains("Kuro - Neon Drive"))

        val roundTrip = M3u8PlaylistCodec.decodeAndMatch(encoded, "fallback.m3u8", library)
        assertEquals("Night Mix", roundTrip.playlistName)
        assertEquals(listOf("10", "20"), roundTrip.matchedTrackIds)
        assertEquals(2, roundTrip.totalEntries)

        // External player M3U8 referencing local paths & #EXTINF metadata
        val externalM3u = """
            #EXTM3U
            #EXTINF:215,Shiori - Tape Echo
            /storage/emulated/0/Music/unknown_file_name.flac
            /Music/Neon Drive.flac
        """.trimIndent()
        val imported = M3u8PlaylistCodec.decodeAndMatch(externalM3u, "RoadTrip.m3u8", library)
        assertEquals("RoadTrip", imported.playlistName)
        assertEquals(listOf("20", "10"), imported.matchedTrackIds)
        assertEquals(2, imported.totalEntries)
    }

    @Test
    fun lrcLibOnlineFetcher_sanitizesExtensionsAndTagNoise() {
        assertEquals("Midnight City", LrcLibOnlineFetcher.sanitizeQueryPart("Midnight City (Official Video).flac"))
        assertEquals("Blade Runner", LrcLibOnlineFetcher.sanitizeQueryPart("Blade Runner [2024 Remastered]"))
        assertEquals("Analog Pulse", LrcLibOnlineFetcher.sanitizeQueryPart("Analog Pulse.mp3"))
    }

    @Test
    fun biquadFilter_processBlockAndOrfanidisHighFreqRemainStableAndAccurate() {
        val sr = 48_000.0
        val highFreqs = listOf(8_000.0, 12_000.0, 16_000.0)
        for (freq in highFreqs) {
            val blockFilter = BiquadFilter()
            val singleFilter = BiquadFilter()
            blockFilter.configure(BiquadFilter.FilterType.PEAKING, sr, freq, gainDb = 6.0, q = 1.414)
            singleFilter.configure(BiquadFilter.FilterType.PEAKING, sr, freq, gainDb = 6.0, q = 1.414)

            val n = 1024
            val blockBuf = FloatArray(n) { i -> (0.35 * sin(2.0 * PI * freq * i / sr)).toFloat() }
            val expected = FloatArray(n) { i -> singleFilter.process(blockBuf[i]) }
            blockFilter.processBlock(blockBuf, 0, n)

            var peak = 0f
            for (i in 0 until n) {
                assertTrue("High-freq Orfanidis filter at $freq Hz emitted non-finite", blockBuf[i].isFinite())
                assertEquals("processBlock must match sample-by-sample at $freq Hz", expected[i], blockBuf[i], 1e-5f)
                peak = maxOf(peak, abs(blockBuf[i]))
            }
            assertTrue("Orfanidis +6 dB boost at $freq Hz should amplify target tone (peak=$peak)", peak > 0.50f)
        }
    }

    @Test
    fun cyberDspAudioProcessor_lookAheadTruePeakLimiterAndUsbDacDirectRate() {
        AudioEngineBus.uiTelemetryActive = false
        AudioEngineBus.usbDacDirectRateEnabled = true
        AudioEngineBus.floatOutputEnabled = true
        try {
            val processor = CyberDspAudioProcessor(preferFloatOutput = true, targetOutputSampleRateHz = 48_000)
            // Advertise USB DAC native rates: 96kHz track must pass straight through without downsampling to 48kHz!
            processor.updateOutputCapabilities(
                targetRateHz = 48_000,
                hardwareRates = intArrayOf(44_100, 48_000, 96_000, 192_000),
                preferFloat = true
            )
            val dacOutFmt = processor.configure(AudioProcessor.AudioFormat(96_000, 2, C.ENCODING_PCM_24BIT))
            assertEquals("USB DAC direct mode must preserve 96kHz native rate", 96_000, dacOutFmt.sampleRate)
            assertEquals("Float32 output must emit ENCODING_PCM_FLOAT", C.ENCODING_PCM_FLOAT, dacOutFmt.encoding)
            processor.flush()

            // Feed hot +6 dB boosted sine wave into Look-Ahead True-Peak Limiter
            AudioEngineBus.setDspConfig(
                DspConfig(
                    pureDirectBypass = false,
                    eqEnabled = true,
                    bandGainsDb = List(10) { 6f },
                    preampDb = 6f,
                    softClipLimiter = true
                )
            )
            val frames = 1024
            val buf24 = ByteBuffer.allocateDirect(frames * 6).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until frames) {
                val s = (sin(2.0 * PI * 1000.0 * i / 96_000.0) * 7_500_000.0).toInt()
                repeat(2) {
                    buf24.put((s and 0xFF).toByte())
                    buf24.put(((s shr 8) and 0xFF).toByte())
                    buf24.put(((s shr 16) and 0xFF).toByte())
                }
            }
            buf24.flip()
            processor.queueInput(buf24)
            val out = processor.output
            assertEquals(frames * 8, out.remaining())
            var maxAbs = 0f
            while (out.remaining() >= 4) {
                val v = out.float
                assertTrue("Look-ahead limiter sample must be finite", v.isFinite())
                maxAbs = maxOf(maxAbs, abs(v))
            }
            assertTrue("Look-ahead true-peak limiter must hold peaks <= 0.999f (got $maxAbs)", maxAbs <= 0.999f)
            assertTrue("Output signal must remain audible (got $maxAbs)", maxAbs > 0.25f)
            processor.reset()
        } finally {
            AudioEngineBus.setDspConfig(DspConfig())
            AudioEngineBus.uiTelemetryActive = true
        }
    }

    @Test
    fun replayGainTagParser_extractsId3v2VorbisAndOpusR128() {
        // 1. ID3v2.3 TXXX REPLAYGAIN_TRACK_GAIN
        val payload = byteArrayOf(0x03) + "REPLAYGAIN_TRACK_GAIN\u0000-7.25 dB".toByteArray(Charsets.UTF_8)
        val frame = "TXXX".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(0, 0, 0, payload.size.toByte(), 0, 0) +
            payload
        val id3 = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0,
            0, 0, 0, frame.size.toByte()
        ) + frame + ByteArray(32)
        val mp3Gain = com.example.data.ReplayGainTagParser.parseFromHeaderBytes(id3, "MP3")
        assertEquals(-7.25f, mp3Gain!!, 0.01f)

        // 2. Ogg Vorbis comment REPLAYGAIN_TRACK_GAIN
        val oggBytes = ("OggS" + "xxxxREPLAYGAIN_TRACK_GAIN=-4.80 dB\u0000").toByteArray(Charsets.ISO_8859_1)
        val oggGain = com.example.data.ReplayGainTagParser.parseFromHeaderBytes(oggBytes, "OGG")
        assertEquals(-4.80f, oggGain!!, 0.01f)

        // 3. Opus R128_TRACK_GAIN (Q7.8 fixed point: -1280 / 256 = -5.0 dB relative to -23 LUFS -> +0.0 dB RG18)
        val opusBytes = ("OggS" + "OpusTagsR128_TRACK_GAIN=-1280\u0000").toByteArray(Charsets.ISO_8859_1)
        val opusGain = com.example.data.ReplayGainTagParser.parseFromHeaderBytes(opusBytes, "OPUS")
        assertEquals(0.0f, opusGain!!, 0.01f)
    }
}
