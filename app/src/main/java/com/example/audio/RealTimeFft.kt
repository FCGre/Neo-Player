package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-performance Radix-2 Cooley-Tukey FFT analyzer (512-point with Hann window)
 * with precomputed twiddle factors and cached logarithmic frequency bin tables.
 * Produces 32 perceptually spaced frequency bands + peak-hold ballistics with minimal GC overhead.
 */
class RealTimeFft(
    private val fftSize: Int = 512,
    val bandCount: Int = 32
) {
    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val window = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }
    private val bitReverse = IntArray(fftSize)
    private val smoothedBands = FloatArray(bandCount)
    private val peakHoldBands = FloatArray(bandCount)

    // Precomputed stage twiddle step factors (avoids cos/sin calls per frame)
    private val stageCount: Int
    private val stageCos: FloatArray
    private val stageSin: FloatArray

    // Precomputed perceptual frequency band bin bounds & tilt table (cached per sampleRate)
    private var cachedSampleRate: Int = -1
    private val bandBinStart = IntArray(bandCount)
    private val bandBinEnd = IntArray(bandCount)
    private val bandTilt = FloatArray(bandCount) { band ->
        1.0f + (band.toFloat() / bandCount) * 1.4f
    }
    private val invLn10 = (1.0 / ln(10.0)).toFloat()
    private val invNorm = 2.0f / fftSize

    init {
        var bits = 0
        var n = fftSize
        while (n > 1) {
            bits++
            n = n shr 1
        }
        stageCount = bits
        stageCos = FloatArray(bits)
        stageSin = FloatArray(bits)

        for (s in 0 until bits) {
            val len = 1 shl (s + 1)
            val angleStep = -2.0 * PI / len
            stageCos[s] = cos(angleStep).toFloat()
            stageSin[s] = sin(angleStep).toFloat()
        }

        for (i in 0 until fftSize) {
            var rev = 0
            var x = i
            for (b in 0 until bits) {
                rev = (rev shl 1) or (x and 1)
                x = x shr 1
            }
            bitReverse[i] = rev
        }
    }

    private fun ensureBinTable(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceAtLeast(8000)
        if (sr == cachedSampleRate) return
        cachedSampleRate = sr

        val nyquist = sr / 2.0
        val minFreq = 32.0
        val maxFreq = min(16500.0, nyquist * 0.92)
        val ratio = maxFreq / minFreq
        val halfFft = fftSize / 2

        for (band in 0 until bandCount) {
            val f0 = minFreq * ratio.pow(band.toDouble() / bandCount)
            val f1 = minFreq * ratio.pow((band + 1).toDouble() / bandCount)
            val start = ((f0 / nyquist) * halfFft).toInt().coerceIn(1, halfFft - 1)
            val end = ((f1 / nyquist) * halfFft).toInt().coerceIn(start, halfFft - 1)
            bandBinStart[band] = start
            bandBinEnd[band] = end
        }
    }

    /**
     * Zero-allocation fast FFT analysis writing directly into [outBands] and [outPeaks].
     * Uses ultra-snappy transient attack so kicks/snares register instantaneously on the visualizer,
     * while the UI Canvas handles 60-120fps VSync interpolation smoothly.
     */
    fun analyzeFast(
        monoSamples: FloatArray,
        sampleRateHz: Int,
        sensitivity: Float = 1.0f,
        outBands: FloatArray,
        outPeaks: FloatArray
    ): Float {
        ensureBinTable(sampleRateHz)

        val count = min(fftSize, monoSamples.size)
        for (i in 0 until fftSize) {
            val s = if (i < count) monoSamples[i] * window[i] else 0f
            val rev = bitReverse[i]
            real[rev] = s
            imag[rev] = 0f
        }

        for (stage in 0 until stageCount) {
            val len = 1 shl (stage + 1)
            val halfLen = len shr 1
            val wStepRe = stageCos[stage]
            val wStepIm = stageSin[stage]

            var start = 0
            while (start < fftSize) {
                var wRe = 1f
                var wIm = 0f
                for (j in 0 until halfLen) {
                    val idx1 = start + j
                    val idx2 = idx1 + halfLen
                    val r2 = real[idx2]
                    val i2 = imag[idx2]
                    val tRe = wRe * r2 - wIm * i2
                    val tIm = wRe * i2 + wIm * r2

                    real[idx2] = real[idx1] - tRe
                    imag[idx2] = imag[idx1] - tIm
                    real[idx1] += tRe
                    imag[idx1] += tIm

                    val nextWRe = wRe * wStepRe - wIm * wStepIm
                    wIm = wRe * wStepIm + wIm * wStepRe
                    wRe = nextWRe
                }
                start += len
            }
        }

        val sens = sensitivity.coerceIn(0.6f, 1.5f)
        val outLen = min(bandCount, min(outBands.size, outPeaks.size))
        var bassAccum = 0f
        for (band in 0 until bandCount) {
            val binStart = bandBinStart[band]
            val binEnd = bandBinEnd[band]

            var maxSq = 0f
            for (bin in binStart..binEnd) {
                val re = real[bin]
                val im = imag[bin]
                val sq = re * re + im * im
                if (sq > maxSq) maxSq = sq
            }
            val maxMag = sqrt(maxSq) * invNorm

            val tilted = maxMag * bandTilt[band] + 1e-6f
            val db = 20f * ln(tilted) * invLn10
            val normalized = ((db + 58f) * (1f / 52f)).coerceIn(0f, 1f)

            val prev = smoothedBands[band]
            // Ultra-responsive attack (90% immediate snap) & crisp release for zero perceived lag
            val next = if (normalized > prev) {
                prev * 0.10f + normalized * 0.90f
            } else {
                prev * 0.66f + normalized * 0.34f
            }
            smoothedBands[band] = next

            val prevPeak = peakHoldBands[band]
            peakHoldBands[band] = if (next >= prevPeak) {
                next
            } else {
                max(0f, prevPeak - 0.014f)
            }

            if (band < 5) {
                bassAccum += next
            }
            if (band < outLen) {
                outBands[band] = (next * sens).coerceIn(0f, 1f)
                outPeaks[band] = (peakHoldBands[band] * sens).coerceIn(0f, 1f)
            }
        }

        return (bassAccum * 0.2f).coerceIn(0f, 1f)
    }

    fun analyze(
        monoSamples: FloatArray,
        sampleRateHz: Int
    ): Triple<List<Float>, List<Float>, Float> {
        val tempBands = FloatArray(bandCount)
        val tempPeaks = FloatArray(bandCount)
        val bassEnergy = analyzeFast(
            monoSamples = monoSamples,
            sampleRateHz = sampleRateHz,
            sensitivity = 1.0f,
            outBands = tempBands,
            outPeaks = tempPeaks
        )
        val bandsSnapshot = ArrayList<Float>(bandCount)
        val peaksSnapshot = ArrayList<Float>(bandCount)
        for (i in 0 until bandCount) {
            bandsSnapshot.add(tempBands[i])
            peaksSnapshot.add(tempPeaks[i])
        }
        return Triple(bandsSnapshot, peaksSnapshot, bassEnergy)
    }

    fun decayToIdle(): Triple<List<Float>, List<Float>, Float> {
        var maxVal = 0f
        val bandsSnapshot = ArrayList<Float>(bandCount)
        val peaksSnapshot = ArrayList<Float>(bandCount)
        for (i in 0 until bandCount) {
            val b = max(0f, smoothedBands[i] * 0.84f - 0.005f)
            val p = max(0f, peakHoldBands[i] - 0.02f)
            smoothedBands[i] = b
            peakHoldBands[i] = p
            bandsSnapshot.add(b)
            peaksSnapshot.add(p)
            if (b > maxVal) maxVal = b
        }
        return Triple(bandsSnapshot, peaksSnapshot, maxVal * 0.5f)
    }
}
