package com.example.audio

import com.example.model.DspConfig
import com.example.model.ParametricBand
import kotlin.math.ln
import kotlin.math.pow

/**
 * Pure-Kotlin logarithmic frequency response calculator for combined
 * 10-band Graphic EQ + 5-band Parametric AutoEQ biquad filters.
 */
object EqResponseCurveMath {

    const val MIN_FREQ_HZ = 20f
    const val MAX_FREQ_HZ = 20_000f

    private const val GEQ_Q = 1.41f

    /**
     * Converts `[0f..1f]` normalized horizontal coordinate to `[20 Hz .. 20,000 Hz]` logarithmically.
     */
    fun normToFreqHz(normX: Float): Float {
        val x = normX.coerceIn(0f, 1f)
        val ratio = MAX_FREQ_HZ / MIN_FREQ_HZ
        return (MIN_FREQ_HZ * ratio.pow(x)).coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ)
    }

    /**
     * Converts `[20 Hz .. 20,000 Hz]` to `[0f..1f]` normalized horizontal coordinate logarithmically.
     */
    fun freqHzToNorm(freqHz: Float): Float {
        val clamped = freqHz.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ)
        val num = ln((clamped / MIN_FREQ_HZ).toDouble())
        val den = ln((MAX_FREQ_HZ / MIN_FREQ_HZ).toDouble())
        return (num / den).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Peaking bell filter dB approximation at [freqHz] for center [centerHz], [gainDb], [q].
     */
    fun peakingBellDb(freqHz: Float, centerHz: Float, gainDb: Float, q: Float): Float {
        if (kotlin.math.abs(gainDb) < 0.01f || centerHz <= 0f || freqHz <= 0f) return 0f
        val safeQ = q.coerceIn(0.25f, 12f)
        val ratio = freqHz / centerHz
        val detune = ratio - (1f / ratio)
        return gainDb / (1f + safeQ * safeQ * detune * detune)
    }

    /**
     * Evaluates the 10-band GEQ curve contribution at [freqHz].
     */
    fun evaluateGeqDb(
        freqHz: Float,
        bandGainsDb: List<Float>,
        eqEnabled: Boolean
    ): Float {
        if (!eqEnabled) return 0f
        var sum = 0f
        val bands = DspConfig.EQ_FREQUENCIES_HZ
        for (i in bands.indices) {
            val gain = bandGainsDb.getOrElse(i) { 0f }
            if (kotlin.math.abs(gain) > 0.01f) {
                sum += peakingBellDb(freqHz, bands[i].toFloat(), gain, GEQ_Q)
            }
        }
        return sum.coerceIn(-16f, 16f)
    }

    /**
     * Evaluates the 5-band Parametric AutoEQ contribution at [freqHz].
     */
    fun evaluateParametricDb(
        freqHz: Float,
        parametricBands: List<ParametricBand>,
        parametricEnabled: Boolean
    ): Float {
        if (!parametricEnabled) return 0f
        var sum = 0f
        for (band in parametricBands) {
            if (band.enabled && kotlin.math.abs(band.gainDb) > 0.01f) {
                sum += peakingBellDb(freqHz, band.freqHz, band.gainDb, band.q)
            }
        }
        return sum.coerceIn(-16f, 16f)
    }

    /**
     * Combined GEQ + Parametric AutoEQ response at [freqHz] in dB.
     */
    fun evaluateCombinedDb(
        freqHz: Float,
        bandGainsDb: List<Float>,
        eqEnabled: Boolean,
        parametricBands: List<ParametricBand>,
        parametricEnabled: Boolean
    ): Float {
        val geq = evaluateGeqDb(freqHz, bandGainsDb, eqEnabled)
        val peq = evaluateParametricDb(freqHz, parametricBands, parametricEnabled)
        return (geq + peq).coerceIn(-18f, 18f)
    }

    /**
     * Finds the nearest 10-band GEQ index (`0..9`) for a normalized horizontal drag position.
     */
    fun nearestGeqBandIndex(normX: Float): Int {
        val targetFreq = normToFreqHz(normX)
        var bestIdx = 0
        var bestLogDist = Double.MAX_VALUE
        DspConfig.EQ_FREQUENCIES_HZ.forEachIndexed { idx, fc ->
            val dist = kotlin.math.abs(ln(targetFreq.toDouble() / fc.toDouble()))
            if (dist < bestLogDist) {
                bestLogDist = dist
                bestIdx = idx
            }
        }
        return bestIdx
    }
}
