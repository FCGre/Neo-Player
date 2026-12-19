package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rational polyphase sample-rate alignment engine for [CyberDspAudioProcessor].
 * Provides both an ultra-low-CPU linear path (for ECO / thermal guard) and an 8-tap
 * Blackman-Harris windowed polyphase sinc interpolator (~92 dB stopband attenuation).
 */
internal object DspResampler {

    const val SINC_TAPS = 8
    const val SINC_HALF = SINC_TAPS / 2 // 4
    const val SINC_PHASES = 128

    private const val BASE_CUTOFF = 0.92
    @Volatile private var cachedRatioKey: Int = 100
    @Volatile private var cachedTable: FloatArray = buildSincTable(BASE_CUTOFF)

    private fun buildSincTable(cutoff: Double): FloatArray {
        val c = cutoff.coerceIn(0.20, 0.95)
        return FloatArray((SINC_PHASES + 1) * SINC_TAPS).also { table ->
            for (p in 0..SINC_PHASES) {
                val frac = p.toDouble() / SINC_PHASES.toDouble()
                var sum = 0.0
                val base = p * SINC_TAPS
                for (k in 0 until SINC_TAPS) {
                    val x = (k - (SINC_HALF - 1)) - frac
                    val sinc = if (abs(x) < 1e-9) {
                        1.0
                    } else {
                        val pix = PI * x * c
                        sin(pix) / pix
                    }
                    // 4-term Blackman-Harris window (~92 dB stopband attenuation)
                    val wPos = ((k - frac + 0.5) / SINC_TAPS.toDouble()).coerceIn(0.0, 1.0)
                    val w = 0.35875 -
                        0.48829 * cos(2.0 * PI * wPos) +
                        0.14128 * cos(4.0 * PI * wPos) -
                        0.01168 * cos(6.0 * PI * wPos)
                    val coeff = sinc * w
                    table[base + k] = coeff.toFloat()
                    sum += coeff
                }
                if (sum > 1e-9) {
                    val inv = (1.0 / sum).toFloat()
                    for (k in 0 until SINC_TAPS) {
                        table[base + k] *= inv
                    }
                }
            }
        }
    }

    // Backwards-compatible default table for tests and upsampling
    val SINC_TABLE: FloatArray
        get() = cachedTable

    internal fun effectiveCutoffForRatio(inStep: Long, outDenom: Long): Double {
        val ratio = if (inStep > 0L && outDenom > 0L) outDenom.toDouble() / inStep.toDouble() else 1.0
        return (BASE_CUTOFF * ratio.coerceAtMost(1.0)).coerceIn(0.20, BASE_CUTOFF)
    }

    private fun tableForRatio(inStep: Long, outDenom: Long): FloatArray {
        val cutoff = effectiveCutoffForRatio(inStep, outDenom)
        val key = (cutoff * 100.0).toInt()
        if (key == cachedRatioKey) return cachedTable
        synchronized(this) {
            if (key != cachedRatioKey) {
                cachedTable = buildSincTable(cutoff)
                cachedRatioKey = key
            }
            return cachedTable
        }
    }

    fun gcd(a: Long, b: Long): Long {
        var x = abs(a)
        var y = abs(b)
        while (y != 0L) {
            val t = x % y
            x = y
            y = t
        }
        return if (x == 0L) 1L else x
    }

    /**
     * Resamples stereo float buffers from paddedIn[7..7+inFrames) into work[0..outFrames).
     * Shifts the 7-frame history tail back to paddedIn[0..6] and returns packed (outFrames, nextPhaseNum).
     */
    fun resampleStereo(
        paddedInL: FloatArray,
        paddedInR: FloatArray,
        workL: FloatArray,
        workR: FloatArray,
        frameCount: Int,
        decodeOffset: Int,
        phaseNum: Long,
        inStep: Long,
        outDenom: Long,
        lightweight: Boolean,
        onResult: (outFrames: Int, nextPhaseNum: Long) -> Unit
    ) {
        val invDen = 1.0f / outDenom.toFloat()
        val limitNum = frameCount.toLong() * outDenom
        var pNum = phaseNum
        var outIdx = 0

        if (lightweight) {
            while (pNum < limitNum && outIdx < workL.size) {
                val i = 3 + (pNum / outDenom).toInt()
                val t = (pNum % outDenom).toFloat() * invDen
                val l0 = paddedInL[i]
                val r0 = paddedInR[i]
                workL[outIdx] = l0 + (paddedInL[i + 1] - l0) * t
                workR[outIdx] = r0 + (paddedInR[i + 1] - r0) * t
                outIdx++
                pNum += inStep
            }
        } else {
            val table = tableForRatio(inStep, outDenom)
            while (pNum < limitNum && outIdx < workL.size) {
                val center = 3 + (pNum / outDenom).toInt()
                val t = (pNum % outDenom).toFloat() * invDen
                val scaledPhase = t * SINC_PHASES
                val phaseIdx = scaledPhase.toInt().coerceIn(0, SINC_PHASES - 1)
                val phaseFrac = scaledPhase - phaseIdx
                val base0 = phaseIdx * SINC_TAPS
                val base1 = base0 + SINC_TAPS
                val tapStart = center - 3

                var accL = 0f
                var accR = 0f
                for (k in 0 until SINC_TAPS) {
                    val c0 = table[base0 + k]
                    val w = c0 + (table[base1 + k] - c0) * phaseFrac
                    accL += paddedInL[tapStart + k] * w
                    accR += paddedInR[tapStart + k] * w
                }
                workL[outIdx] = accL
                workR[outIdx] = accR
                outIdx++
                pNum += inStep
            }
        }

        System.arraycopy(paddedInL, frameCount, paddedInL, 0, decodeOffset)
        System.arraycopy(paddedInR, frameCount, paddedInR, 0, decodeOffset)
        onResult(outIdx, pNum - limitNum)
    }
}
