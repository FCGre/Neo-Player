package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 64-bit double-precision RBJ Audio EQ Cookbook Biquad filter (Transposed Direct Form II).
 * Designed for artifact-free audiophile 32-bit float audio processing.
 */
class BiquadFilter {

    enum class FilterType {
        LOW_SHELF,
        PEAKING,
        HIGH_SHELF,
        LOW_PASS
    }

    @Volatile private var b0: Double = 1.0
    @Volatile private var b1: Double = 0.0
    @Volatile private var b2: Double = 0.0
    @Volatile private var a1: Double = 0.0
    @Volatile private var a2: Double = 0.0

    private var z1: Double = 0.0
    private var z2: Double = 0.0

    fun configure(
        type: FilterType,
        sampleRate: Double,
        frequencyHz: Double,
        gainDb: Double,
        q: Double = 1.414
    ) {
        if (sampleRate <= 0.0) return
        if (type != FilterType.LOW_PASS &&
            (kotlin.math.abs(gainDb) < 0.01 || frequencyHz >= sampleRate * 0.46)
        ) {
            b0 = 1.0
            b1 = 0.0
            b2 = 0.0
            a1 = 0.0
            a2 = 0.0
            z1 = 0.0
            z2 = 0.0
            return
        }

        val clampedFreq = frequencyHz.coerceIn(18.0, sampleRate * 0.45)
        val clampedQ = q.coerceIn(0.2, 8.0)
        val a = 10.0.pow(gainDb.coerceIn(-18.0, 18.0) / 40.0)
        val omega = 2.0 * PI * clampedFreq / sampleRate
        val sn = sin(omega)
        val cs = cos(omega)
        val alpha = sn / (2.0 * clampedQ)

        val rawB0: Double
        val rawB1: Double
        val rawB2: Double
        val rawA0: Double
        val rawA1: Double
        val rawA2: Double

        when (type) {
            FilterType.PEAKING -> {
                rawB0 = 1.0 + alpha * a
                rawB1 = -2.0 * cs
                rawB2 = 1.0 - alpha * a
                rawA0 = 1.0 + alpha / a
                rawA1 = -2.0 * cs
                rawA2 = 1.0 - alpha / a
            }
            FilterType.LOW_SHELF -> {
                val beta = sqrt(a) * 2.0 * alpha
                rawB0 = a * ((a + 1.0) - (a - 1.0) * cs + beta)
                rawB1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cs)
                rawB2 = a * ((a + 1.0) - (a - 1.0) * cs - beta)
                rawA0 = (a + 1.0) + (a - 1.0) * cs + beta
                rawA1 = -2.0 * ((a - 1.0) + (a + 1.0) * cs)
                rawA2 = (a + 1.0) + (a - 1.0) * cs - beta
            }
            FilterType.HIGH_SHELF -> {
                val beta = sqrt(a) * 2.0 * alpha
                rawB0 = a * ((a + 1.0) + (a - 1.0) * cs + beta)
                rawB1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cs)
                rawB2 = a * ((a + 1.0) + (a - 1.0) * cs - beta)
                rawA0 = (a + 1.0) - (a - 1.0) * cs + beta
                rawA1 = 2.0 * ((a - 1.0) - (a + 1.0) * cs)
                rawA2 = (a + 1.0) - (a - 1.0) * cs - beta
            }
            FilterType.LOW_PASS -> {
                val oneMinusCos = 1.0 - cs
                rawB0 = oneMinusCos * 0.5
                rawB1 = oneMinusCos
                rawB2 = oneMinusCos * 0.5
                rawA0 = 1.0 + alpha
                rawA1 = -2.0 * cs
                rawA2 = 1.0 - alpha
            }
        }

        if (!rawA0.isFinite() || kotlin.math.abs(rawA0) < 1e-12) {
            b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
            reset()
            return
        }

        val invA0 = 1.0 / rawA0
        b0 = rawB0 * invA0
        b1 = rawB1 * invA0
        b2 = rawB2 * invA0
        a1 = rawA1 * invA0
        a2 = rawA2 * invA0
    }

    fun process(input: Float): Float {
        val x = input.toDouble()
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        // Prevent denormal accumulation
        if (kotlin.math.abs(z1) < 1e-24) z1 = 0.0
        if (kotlin.math.abs(z2) < 1e-24) z2 = 0.0
        return y.toFloat()
    }

    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }
}
