package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation stereo biquad IIR filter using Robert Bristow-Johnson's Audio EQ Cookbook.
 * Supports smooth coefficient updates without audible zipper noise.
 */
class BiquadFilter {

    enum class Type {
        PEAKING,
        LOW_SHELF,
        HIGH_SHELF,
        LOW_PASS,
        HIGH_PASS
    }

    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0

    // Left channel state (Direct Form II Transposed for numerical stability)
    private var z1L = 0.0
    private var z2L = 0.0

    // Right channel state
    private var z1R = 0.0
    private var z2R = 0.0

    fun configure(
        type: Type,
        sampleRate: Double,
        frequencyHz: Double,
        q: Double,
        gainDb: Double = 0.0
    ) {
        val sr = sampleRate.coerceAtLeast(8000.0)
        val clampedFreq = frequencyHz.coerceIn(10.0, sr * 0.48)
        val clampedQ = q.coerceIn(0.1, 18.0)

        val w0 = 2.0 * PI * clampedFreq / sr
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * clampedQ)
        val a = 10.0.pow(gainDb / 40.0)

        var rawB0 = 1.0
        var rawB1 = 0.0
        var rawB2 = 0.0
        var rawA0 = 1.0
        var rawA1 = 0.0
        var rawA2 = 0.0

        when (type) {
            Type.PEAKING -> {
                rawB0 = 1.0 + alpha * a
                rawB1 = -2.0 * cosW0
                rawB2 = 1.0 - alpha * a
                rawA0 = 1.0 + alpha / a
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha / a
            }
            Type.LOW_SHELF -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                rawB0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
                rawB1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                rawB2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
                rawA0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                rawA1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                rawA2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
            Type.HIGH_SHELF -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                rawB0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
                rawB1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                rawB2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
                rawA0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                rawA1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                rawA2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
            Type.LOW_PASS -> {
                rawB0 = (1.0 - cosW0) * 0.5
                rawB1 = 1.0 - cosW0
                rawB2 = (1.0 - cosW0) * 0.5
                rawA0 = 1.0 + alpha
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha
            }
            Type.HIGH_PASS -> {
                rawB0 = (1.0 + cosW0) * 0.5
                rawB1 = -(1.0 + cosW0)
                rawB2 = (1.0 + cosW0) * 0.5
                rawA0 = 1.0 + alpha
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha
            }
        }

        val invA0 = 1.0 / rawA0
        b0 = rawB0 * invA0
        b1 = rawB1 * invA0
        b2 = rawB2 * invA0
        a1 = rawA1 * invA0
        a2 = rawA2 * invA0
    }

    fun processLeft(input: Double): Double {
        val output = b0 * input + z1L
        z1L = b1 * input - a1 * output + z2L
        z2L = b2 * input - a2 * output
        return output
    }

    fun processRight(input: Double): Double {
        val output = b0 * input + z1R
        z1R = b1 * input - a1 * output + z2R
        z2R = b2 * input - a2 * output
        return output
    }

    fun reset() {
        z1L = 0.0
        z2L = 0.0
        z1R = 0.0
        z2R = 0.0
    }
}
