package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Low-latency mechanical Walkman / Replaced-inspired analog hardware sound effects engine.
 *
 * Synthesizes 5 physically modeled 44.1 kHz 16-bit PCM cassette-deck foley clips once into cache
 * and plays them via [SoundPool] with [AudioAttributes.USAGE_ASSISTANCE_SONIFICATION] so transport
 * sounds mix seamlessly alongside ExoPlayer music without ever stealing or ducking AudioFocus.
 */
object WalkmanSfxEngine {

    enum class SfxType(val fileName: String, val volume: Float) {
        PLAY_ENGAGE("sfx_play_engage_v1.wav", 0.78f),
        STOP_RELEASE("sfx_stop_release_v1.wav", 0.76f),
        SKIP_NEXT("sfx_skip_next_v1.wav", 0.68f),
        SKIP_PREV("sfx_skip_prev_v1.wav", 0.68f),
        SWITCH_CLICK("sfx_switch_click_v1.wav", 0.62f)
    }

    private const val SAMPLE_RATE = 44_100
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var initialized = false

    @Volatile
    private var soundPool: SoundPool? = null

    private val soundIds = HashMap<SfxType, Int>(SfxType.entries.size)
    private val loadedSet = HashSet<Int>(SfxType.entries.size)
    private val lock = Any()

    fun init(context: Context) {
        if (initialized) return
        val appContext = context.applicationContext
        synchronized(lock) {
            if (initialized) return
            initialized = true
        }
        initScope.launch {
            runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val pool = SoundPool.Builder()
                    .setMaxStreams(4)
                    .setAudioAttributes(attrs)
                    .build()

                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        synchronized(lock) {
                            loadedSet.add(sampleId)
                        }
                    }
                }

                val dir = File(appContext.cacheDir, "walkman_sfx").apply { mkdirs() }
                val loadedMap = HashMap<SfxType, Int>(SfxType.entries.size)
                for (type in SfxType.entries) {
                    val wavFile = File(dir, type.fileName)
                    if (!wavFile.exists() || wavFile.length() < 64L) {
                        val pcm = synthesizePcm(type)
                        writeWavFile(wavFile, pcm)
                    }
                    val id = pool.load(wavFile.absolutePath, 1)
                    if (id > 0) {
                        loadedMap[type] = id
                    }
                }
                synchronized(lock) {
                    soundPool = pool
                    soundIds.clear()
                    soundIds.putAll(loadedMap)
                }
            }
        }
    }

    fun playEngage() = play(SfxType.PLAY_ENGAGE)

    fun stopRelease() = play(SfxType.STOP_RELEASE)

    fun skipNext() = play(SfxType.SKIP_NEXT)

    fun skipPrevious() = play(SfxType.SKIP_PREV)

    fun switchClick() = play(SfxType.SWITCH_CLICK)

    fun play(type: SfxType, forcePreview: Boolean = false) {
        if (!forcePreview && !AudioEngineBus.mechanicalSfxEnabled) return
        val pool: SoundPool
        val sampleId: Int
        val ready: Boolean
        synchronized(lock) {
            pool = soundPool ?: return
            sampleId = soundIds[type] ?: return
            ready = sampleId in loadedSet
        }
        if (!ready) return
        runCatching {
            pool.play(sampleId, type.volume, type.volume, 1, 0, 1.0f)
        }
    }

    /**
     * Synthesizes a 16-bit mono PCM buffer for the requested Walkman mechanical foley event.
     * Exposed internally so unit tests can validate waveform generation and envelope bounds.
     */
    internal fun synthesizePcm(type: SfxType): ShortArray {
        return when (type) {
            SfxType.PLAY_ENGAGE -> buildPlayEngagePcm()
            SfxType.STOP_RELEASE -> buildStopReleasePcm()
            SfxType.SKIP_NEXT -> buildSkipPcm(rising = true)
            SfxType.SKIP_PREV -> buildSkipPcm(rising = false)
            SfxType.SWITCH_CLICK -> buildSwitchClickPcm()
        }
    }

    /**
     * Heavy cassette Play-key latch:
     * 0–9ms crisp micro-switch contact -> 10–44ms damped mechanical head-carriage clunk -> 32–84ms soft capstan spin-up.
     */
    private fun buildPlayEngagePcm(): ShortArray {
        val durationMs = 86
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var rng = 0x51A7F321
        var lpNoise = 0f
        var hpPrev = 0f
        var bodyPhase = 0.0
        var servoPhase = 0.0

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            rng = rng * 1664525 + 1013904223
            val white = (((rng ushr 16) and 0x7FFF) / 16384f) - 1f
            lpNoise += 0.24f * (white - lpNoise)
            val bpNoise = white - hpPrev
            hpPrev += 0.35f * (white - hpPrev)

            // 1. Initial tactile switch contact snap (0..10ms)
            val snapEnv = if (t < 0.012f) exp(-t * 420f) else 0f
            val snap = snapEnv * (0.48f * sin(2.0 * PI * 2450.0 * t).toFloat() + 0.52f * bpNoise)

            // 2. Heavy cassette head-carriage latch CLUNK (starts at 9ms)
            val tClunk = t - 0.009f
            var clunk = 0f
            if (tClunk >= 0f) {
                val clunkEnv = exp(-tClunk * 88f) * (1f - exp(-tClunk * 1600f))
                val bodyFreq = 64.0 + 135.0 * exp(-tClunk * 95.0)
                bodyPhase += 2.0 * PI * bodyFreq / SAMPLE_RATE
                val chassisKnock = sin(2.0 * PI * 420.0 * tClunk).toFloat() * exp(-tClunk * 210f) * 0.32f
                val mechGrit = lpNoise * exp(-tClunk * 140f) * 0.42f
                clunk = clunkEnv * (0.85f * sin(bodyPhase).toFloat() + mechGrit) + chassisKnock
            }

            // 3. Subtle analog capstan servo engagement whir (30..86ms)
            val tServo = t - 0.028f
            var servo = 0f
            if (tServo >= 0f) {
                val fadeIn = (tServo / 0.014f).coerceIn(0f, 1f)
                val fadeOut = ((durationMs / 1000f - t) / 0.024f).coerceIn(0f, 1f)
                val servoFreq = 240.0 + 130.0 * (tServo / 0.058).coerceIn(0.0, 1.0)
                servoPhase += 2.0 * PI * servoFreq / SAMPLE_RATE
                servo = fadeIn * fadeOut * (0.09f * sin(servoPhase).toFloat() + 0.06f * lpNoise)
            }

            val sample = (snap * 0.58f + clunk * 0.88f + servo).coerceIn(-0.98f, 0.98f)
            out[i] = (sample * 32767f).roundToInt().toShort()
        }
        return out
    }

    /**
     * Spring-loaded cassette Stop/Pause release:
     * 0–10ms crisp steel catch release -> 18–58ms spring-back ka-clack into the Walkman chassis.
     */
    private fun buildStopReleasePcm(): ShortArray {
        val durationMs = 66
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var rng = 0x2B49C107
        var lpNoise = 0f
        var bodyPhase = 0.0

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            rng = rng * 1664525 + 1013904223
            val white = (((rng ushr 16) and 0x7FFF) / 16384f) - 1f
            lpNoise += 0.28f * (white - lpNoise)

            // 1. Sharp metallic catch release "ka-" (0..12ms)
            val releaseEnv = exp(-t * 360f)
            val release = releaseEnv * (
                0.55f * sin(2.0 * PI * 3150.0 * t).toFloat() +
                    0.35f * sin(2.0 * PI * 1420.0 * t).toFloat() +
                    0.40f * white
                )

            // 2. Spring-loaded button recoil "-clack" (17..66ms)
            val tRecoil = t - 0.017f
            var recoil = 0f
            if (tRecoil >= 0f) {
                val env = exp(-tRecoil * 108f) * (1f - exp(-tRecoil * 1900f))
                val freq = 96.0 + 165.0 * exp(-tRecoil * 115.0)
                bodyPhase += 2.0 * PI * freq / SAMPLE_RATE
                val metallicPing = sin(2.0 * PI * 1880.0 * tRecoil).toFloat() * exp(-tRecoil * 260f) * 0.34f
                recoil = env * (0.76f * sin(bodyPhase).toFloat() + 0.36f * lpNoise) + metallicPing
            }

            val sample = (release * 0.56f + recoil * 0.86f).coerceIn(-0.98f, 0.98f)
            out[i] = (sample * 32767f).roundToInt().toShort()
        }
        return out
    }

    /**
     * Snappy double-ratchet solenoid transport tick for Next (rising) or Previous (falling).
     */
    private fun buildSkipPcm(rising: Boolean): ShortArray {
        val durationMs = 52
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var rng = if (rising) 0x6C912A53 else 0x3A17E90F
        var lpNoise = 0f
        var sweepPhase = 0.0

        val fStart = if (rising) 1380.0 else 2420.0
        val fEnd = if (rising) 2520.0 else 1280.0
        val bodyStart = if (rising) 260.0 else 410.0
        val bodyEnd = if (rising) 420.0 else 220.0

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val progress = (t / (durationMs / 1000f)).coerceIn(0f, 1f)
            rng = rng * 1664525 + 1013904223
            val white = (((rng ushr 16) and 0x7FFF) / 16384f) - 1f
            lpNoise += 0.30f * (white - lpNoise)

            // First micro-detent tick at 0ms
            val tick1Env = exp(-t * 420f)
            val tick1 = tick1Env * (0.62f * sin(2.0 * PI * fStart * t).toFloat() + 0.38f * white)

            // Second transport advance click at 18ms
            val t2 = t - 0.018f
            val tick2 = if (t2 >= 0f) {
                val env2 = exp(-t2 * 340f)
                env2 * (0.68f * sin(2.0 * PI * fEnd * t2).toFloat() + 0.34f * lpNoise)
            } else 0f

            // Subtle reel gear body sweep
            val bodyFreq = bodyStart + (bodyEnd - bodyStart) * progress
            sweepPhase += 2.0 * PI * bodyFreq / SAMPLE_RATE
            val sweepEnv = sin(progress * PI).toFloat() * exp(-t * 42f)
            val body = sweepEnv * 0.32f * sin(sweepPhase).toFloat()

            val sample = (tick1 * 0.52f + tick2 * 0.64f + body).coerceIn(-0.98f, 0.98f)
            out[i] = (sample * 32767f).roundToInt().toShort()
        }
        return out
    }

    /**
     * Crisp retro hardware toggle switch click (Shuffle, Repeat, Direct, Speed, EQ).
     */
    private fun buildSwitchClickPcm(): ShortArray {
        val durationMs = 30
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var rng = 0x19E4B72D

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            rng = rng * 1664525 + 1013904223
            val white = (((rng ushr 16) and 0x7FFF) / 16384f) - 1f

            val crispEnv = exp(-t * 520f)
            val bodyEnv = exp(-t * 240f)
            val s = crispEnv * (0.58f * sin(2.0 * PI * 2780.0 * t).toFloat() + 0.36f * white) +
                bodyEnv * 0.34f * sin(2.0 * PI * 520.0 * t).toFloat()
            out[i] = (s.coerceIn(-0.95f, 0.95f) * 32767f).roundToInt().toShort()
        }
        return out
    }

    private fun writeWavFile(target: File, pcm: ShortArray) {
        val dataBytes = pcm.size * 2
        val byteRate = SAMPLE_RATE * 2
        val baos = ByteArrayOutputStream(44 + dataBytes)

        fun writeStr(s: String) = baos.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            baos.write(v and 0xFF)
            baos.write((v ushr 8) and 0xFF)
            baos.write((v ushr 16) and 0xFF)
            baos.write((v ushr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            baos.write(v and 0xFF)
            baos.write((v ushr 8) and 0xFF)
        }

        writeStr("RIFF")
        writeIntLE(36 + dataBytes)
        writeStr("WAVE")
        writeStr("fmt ")
        writeIntLE(16)          // PCM subchunk size
        writeShortLE(1)         // PCM format
        writeShortLE(1)         // Mono
        writeIntLE(SAMPLE_RATE)
        writeIntLE(byteRate)
        writeShortLE(2)         // Block align
        writeShortLE(16)        // Bits per sample
        writeStr("data")
        writeIntLE(dataBytes)
        for (sample in pcm) {
            writeShortLE(sample.toInt())
        }

        FileOutputStream(target).use { fos ->
            fos.write(baos.toByteArray())
        }
    }
}
