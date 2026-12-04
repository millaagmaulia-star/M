package com.example.audio

import com.example.model.AudioTelemetry
import com.example.model.DspState
import com.example.model.ReverbMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Real-time high-precision 64-bit internal / 32-bit float audiophile DSP kernel.
 * Uses pre-allocated buffers and linear parameter smoothing to prevent audio clicks/glitches.
 */
class AudiophileDspKernel {

    private var sampleRate = 48000.0
    @Volatile
    private var targetState = DspState()

    // Smoothed scalar parameters (linearly interpolated per audio frame)
    private var smoothBypassMix = 1.0 // 1.0 = DSP active, 0.0 = bypassed
    private var smoothSubBoostDb = 2.5
    private var smoothSubHarmonic = 0.25
    private var smoothCrossoverHz = 95.0
    private var smoothPunchBassDb = 1.5
    private var smoothVocalClarityDb = 2.2
    private var smoothStereoWidth = 1.15
    private var smoothCrossfeed = 0.22
    private var smoothReverbAmount = 0.10
    private var smoothLimiterCeilingLin = 0.966
    private var smoothDelayLeftSamples = 0.0
    private var smoothDelayRightSamples = 0.0
    private var smoothEqBands = DoubleArray(10) { 0.0 }

    private var lastFilterUpdateCounter = 0

    // Sub & Clarity filters
    private val subLowShelf = BiquadFilter()
    private val subSynthBandpassLpf = BiquadFilter()
    private val subSynthCrossoverLpf = BiquadFilter()
    private val punchBassFilter = BiquadFilter()
    private val vocalPresenceFilter = BiquadFilter()
    private val airTrebleFilter = BiquadFilter()

    // 10-Band EQ filters
    private val eqFilters = Array(10) { BiquadFilter() }

    // 3-Band Multi-Band Compressor crossovers
    private val mbLowLpf = BiquadFilter()
    private val mbHighHpf = BiquadFilter()
    private val mbMidHpf = BiquadFilter()
    private val mbMidLpf = BiquadFilter()

    private var envLow = 0.0
    private var envMid = 0.0
    private var envHigh = 0.0

    // Sub-harmonic synthesizer state (octave divider + envelope follower)
    private var subPrevSign = false
    private var subOctaveFlip = 1.0
    private var subEnv = 0.0

    // Crossfeed filter + delay
    private val crossfeedLpfL = BiquadFilter()
    private val crossfeedLpfR = BiquadFilter()
    private val crossfeedDelayBufL = DoubleArray(128)
    private val crossfeedDelayBufR = DoubleArray(128)
    private var crossfeedIdx = 0

    // Time alignment delay buffers (up to 4096 samples = ~85ms at 48kHz)
    private val delayBufL = DoubleArray(4096)
    private val delayBufR = DoubleArray(4096)
    private var delayWriteIdx = 0

    // Schroeder-style stereo reverb (4 parallel comb filters + 2 allpass filters per channel)
    private val combDelays = intArrayOf(1116, 1188, 1277, 1356)
    private val combBuffersL = Array(4) { DoubleArray(2048) }
    private val combBuffersR = Array(4) { DoubleArray(2048) }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val combFilterStoreL = DoubleArray(4)
    private val combFilterStoreR = DoubleArray(4)

    private val allpassDelays = intArrayOf(225, 341)
    private val allpassBuffersL = Array(2) { DoubleArray(512) }
    private val allpassBuffersR = Array(2) { DoubleArray(512) }
    private val allpassIdxL = IntArray(2)
    private val allpassIdxR = IntArray(2)

    // Auto-Gain RMS tracker & Limiter envelope
    private var autoGainRms = 0.1
    private var autoGainMultiplier = 1.0
    private var limiterEnv = 1.0
    private var lastGainReductionDb = 0.0

    // Real-time 32-band analyzer (Goertzel / bank of 32 resonant band detectors)
    private val spectrumCenterFreqs = DoubleArray(32) { i ->
        25.0 * (18000.0 / 25.0).pow(i / 31.0)
    }
    private val spectrumCoefs = DoubleArray(32)
    private val spectrumS1 = DoubleArray(32)
    private val spectrumS2 = DoubleArray(32)
    private val spectrumLevels = FloatArray(32) { 0.04f }
    private var spectrumSampleCount = 0
    private var framePeak = 0.0
    private var frameRmsAccum = 0.0
    private var frameRmsCount = 0
    private var clipHoldFrames = 0

    // TPDF Dithering PRNG state
    private var lastTriangularNoise = 0.0

    fun configure(sampleRateHz: Int) {
        sampleRate = sampleRateHz.coerceIn(8000, 192000).toDouble()
        resetState()
        recomputeAllFilters(force = true)
        recomputeAnalyzerCoeffs()
    }

    fun updateState(newState: DspState) {
        targetState = newState
    }

    fun resetState() {
        subLowShelf.reset()
        subSynthBandpassLpf.reset()
        subSynthCrossoverLpf.reset()
        punchBassFilter.reset()
        vocalPresenceFilter.reset()
        airTrebleFilter.reset()
        eqFilters.forEach { it.reset() }
        mbLowLpf.reset()
        mbHighHpf.reset()
        mbMidHpf.reset()
        mbMidLpf.reset()
        crossfeedLpfL.reset()
        crossfeedLpfR.reset()
        delayBufL.fill(0.0)
        delayBufR.fill(0.0)
        crossfeedDelayBufL.fill(0.0)
        crossfeedDelayBufR.fill(0.0)
        combBuffersL.forEach { it.fill(0.0) }
        combBuffersR.forEach { it.fill(0.0) }
        allpassBuffersL.forEach { it.fill(0.0) }
        allpassBuffersR.forEach { it.fill(0.0) }
        combFilterStoreL.fill(0.0)
        combFilterStoreR.fill(0.0)
        spectrumS1.fill(0.0)
        spectrumS2.fill(0.0)
        envLow = 0.0
        envMid = 0.0
        envHigh = 0.0
        subEnv = 0.0
        limiterEnv = 1.0
        autoGainMultiplier = 1.0
    }

    private fun recomputeAnalyzerCoeffs() {
        for (i in 0 until 32) {
            val w = 2.0 * PI * min(spectrumCenterFreqs[i], sampleRate * 0.45) / sampleRate
            spectrumCoefs[i] = 2.0 * cos(w)
        }
    }

    private fun recomputeAllFilters(force: Boolean = false) {
        val st = targetState
        subLowShelf.configure(BiquadFilter.Type.LOW_SHELF, sampleRate, 55.0, 0.707, smoothSubBoostDb)
        subSynthBandpassLpf.configure(BiquadFilter.Type.LOW_PASS, sampleRate, 110.0, 0.707)
        subSynthCrossoverLpf.configure(BiquadFilter.Type.LOW_PASS, sampleRate, smoothCrossoverHz, 0.707)
        punchBassFilter.configure(BiquadFilter.Type.PEAKING, sampleRate, 105.0, 1.1, smoothPunchBassDb)
        vocalPresenceFilter.configure(BiquadFilter.Type.PEAKING, sampleRate, 3200.0, 0.85, smoothVocalClarityDb * 0.75)
        airTrebleFilter.configure(BiquadFilter.Type.HIGH_SHELF, sampleRate, 9500.0, 0.707, smoothVocalClarityDb * 0.65)

        val freqs = DspState.EQ_FREQUENCIES_HZ
        for (i in 0 until 10) {
            eqFilters[i].configure(BiquadFilter.Type.PEAKING, sampleRate, freqs[i].toDouble(), 1.41, smoothEqBands[i])
        }

        if (force) {
            mbLowLpf.configure(BiquadFilter.Type.LOW_PASS, sampleRate, 200.0, 0.707)
            mbMidHpf.configure(BiquadFilter.Type.HIGH_PASS, sampleRate, 200.0, 0.707)
            mbMidLpf.configure(BiquadFilter.Type.LOW_PASS, sampleRate, 3500.0, 0.707)
            mbHighHpf.configure(BiquadFilter.Type.HIGH_PASS, sampleRate, 3500.0, 0.707)
            crossfeedLpfL.configure(BiquadFilter.Type.LOW_PASS, sampleRate, 700.0, 0.707)
            crossfeedLpfR.configure(BiquadFilter.Type.LOW_PASS, sampleRate, 700.0, 0.707)
        }
    }

    /**
     * Processes interleaved stereo float buffer in-place (`samples.size >= frameCount * 2`).
     */
    fun processStereoFloatBuffer(samples: FloatArray, frameCount: Int, applyDitherFor16Bit: Boolean = false) {
        val st = targetState
        val smoothCoeff = (1.0 / (sampleRate * 0.015)).coerceIn(0.0005, 0.02) // ~15ms smooth glide
        val targetBypassMix = if (st.isBypassed) 0.0 else 1.0
        val targetCeilingLin = 10.0.pow(st.limiterCeilingDb.toDouble() / 20.0).coerceIn(0.25, 0.995)
        val targetDelayL = (st.delayLeftMs * 0.001 * sampleRate).coerceIn(0.0, 3800.0)
        val targetDelayR = (st.delayRightMs * 0.001 * sampleRate).coerceIn(0.0, 3800.0)

        val crossfeedSamples = (0.0003 * sampleRate).toInt().coerceIn(4, 120)
        val phaseSignL = if (st.phaseFlipLeft && !st.isBypassed) -1.0 else 1.0
        val phaseSignR = if (st.phaseFlipRight && !st.isBypassed) -1.0 else 1.0

        val combFeedback = if (st.reverbMode == ReverbMode.CONCERT_HALL) 0.84 else 0.72
        val combDamp = if (st.reverbMode == ReverbMode.CONCERT_HALL) 0.25 else 0.42

        for (frame in 0 until frameCount) {
            // Linear parameter interpolation per sample (zero zipper/popping)
            smoothBypassMix += (targetBypassMix - smoothBypassMix) * smoothCoeff
            smoothSubBoostDb += (st.subBassBoostDb - smoothSubBoostDb) * smoothCoeff
            smoothSubHarmonic += (st.subHarmonicSynth - smoothSubHarmonic) * smoothCoeff
            smoothCrossoverHz += (st.lowPassCrossoverHz - smoothCrossoverHz) * smoothCoeff
            smoothPunchBassDb += (st.punchBassDb - smoothPunchBassDb) * smoothCoeff
            smoothVocalClarityDb += (st.vocalTrebleClarityDb - smoothVocalClarityDb) * smoothCoeff
            smoothStereoWidth += (st.stereoWidth - smoothStereoWidth) * smoothCoeff
            smoothCrossfeed += (st.crossfeedAmount - smoothCrossfeed) * smoothCoeff
            smoothReverbAmount += (st.reverbAmount - smoothReverbAmount) * smoothCoeff
            smoothLimiterCeilingLin += (targetCeilingLin - smoothLimiterCeilingLin) * smoothCoeff
            smoothDelayLeftSamples += (targetDelayL - smoothDelayLeftSamples) * smoothCoeff
            smoothDelayRightSamples += (targetDelayR - smoothDelayRightSamples) * smoothCoeff

            for (b in 0 until 10) {
                val targetBand = st.eqBandsDb.getOrElse(b) { 0f }.toDouble()
                smoothEqBands[b] += (targetBand - smoothEqBands[b]) * smoothCoeff
            }

            // Recompute biquad coefficients every 64 frames (~1.3ms) for ultra-smooth automation
            if ((lastFilterUpdateCounter++ and 63) == 0) {
                recomputeAllFilters(force = false)
            }

            val idxL = frame * 2
            val idxR = idxL + 1
            val dryL = samples[idxL].toDouble()
            val dryR = samples[idxR].toDouble()

            var wetL = dryL
            var wetR = dryR

            // 1. Sub-Harmonic Synthesizer + Sub-Bass Boost + Punch Bass + Vocal Clarity
            val monoSubIn = 0.5 * (wetL + wetR)
            val subDetect = subSynthBandpassLpf.processLeft(monoSubIn)
            val currSign = subDetect >= 0.0
            if (currSign != subPrevSign && currSign) {
                subOctaveFlip = -subOctaveFlip
            }
            subPrevSign = currSign
            val absDetect = abs(subDetect)
            subEnv += (absDetect - subEnv) * 0.008
            val generatedSub = tanh(subOctaveFlip * subEnv * 2.2) * 0.55
            val filteredSub = subSynthCrossoverLpf.processLeft(generatedSub) * smoothSubHarmonic

            wetL = subLowShelf.processLeft(wetL) + filteredSub
            wetR = subLowShelf.processRight(wetR) + filteredSub

            wetL = punchBassFilter.processLeft(wetL)
            wetR = punchBassFilter.processRight(wetR)

            wetL = vocalPresenceFilter.processLeft(wetL)
            wetR = vocalPresenceFilter.processRight(wetR)
            wetL = airTrebleFilter.processLeft(wetL)
            wetR = airTrebleFilter.processRight(wetR)

            // 2. 10-Band Parametric/Graphic EQ
            for (b in 0 until 10) {
                wetL = eqFilters[b].processLeft(wetL)
                wetR = eqFilters[b].processRight(wetR)
            }

            // 3. 3-Band Multi-Band Compressor
            if (st.multibandEnabled) {
                val lowL = mbLowLpf.processLeft(wetL)
                val lowR = mbLowLpf.processRight(wetR)
                val highL = mbHighHpf.processLeft(wetL)
                val highR = mbHighHpf.processRight(wetR)
                val midL = mbMidLpf.processLeft(mbMidHpf.processLeft(wetL))
                val midR = mbMidLpf.processRight(mbMidHpf.processRight(wetR))

                envLow = updateEnvelope(envLow, max(abs(lowL), abs(lowR)), 0.004, 0.0004)
                envMid = updateEnvelope(envMid, max(abs(midL), abs(midR)), 0.008, 0.0007)
                envHigh = updateEnvelope(envHigh, max(abs(highL), abs(highR)), 0.012, 0.001)

                val gLow = computeBandGain(envLow, st.compLowDb.toDouble())
                val gMid = computeBandGain(envMid, st.compMidDb.toDouble())
                val gHigh = computeBandGain(envHigh, st.compHighDb.toDouble())

                wetL = lowL * gLow + midL * gMid + highL * gHigh
                wetR = lowR * gLow + midR * gMid + highR * gHigh
            }

            // 4. Spatial & Headphone Acoustics (Crossfeed + Stereo Widener + Room/Hall Reverb)
            if (smoothCrossfeed > 0.001) {
                val readIdx = (crossfeedIdx - crossfeedSamples + 128) and 127
                val delayedR = crossfeedDelayBufR[readIdx]
                val delayedL = crossfeedDelayBufL[readIdx]
                crossfeedDelayBufL[crossfeedIdx] = crossfeedLpfL.processLeft(wetL)
                crossfeedDelayBufR[crossfeedIdx] = crossfeedLpfR.processRight(wetR)
                crossfeedIdx = (crossfeedIdx + 1) and 127

                val cf = smoothCrossfeed * 0.35
                val outL = wetL * (1.0 - cf * 0.4) + delayedR * cf
                val outR = wetR * (1.0 - cf * 0.4) + delayedL * cf
                wetL = outL
                wetR = outR
            }

            // Mid/Side Stereo Widening
            val mid = 0.5 * (wetL + wetR)
            val side = 0.5 * (wetL - wetR) * smoothStereoWidth
            wetL = mid + side
            wetR = mid - side

            // Room / Hall Reverb
            if (smoothReverbAmount > 0.002) {
                val revL = processReverbLeft(wetL, combFeedback, combDamp)
                val revR = processReverbRight(wetR, combFeedback, combDamp)
                val mix = smoothReverbAmount * 0.38
                wetL = wetL * (1.0 - mix * 0.25) + revL * mix
                wetR = wetR * (1.0 - mix * 0.25) + revR * mix
            }

            // 5. Time Alignment Delay & Phase Flip (0° / 180°)
            delayBufL[delayWriteIdx] = wetL
            delayBufR[delayWriteIdx] = wetR
            wetL = readFractionalDelay(delayBufL, delayWriteIdx, smoothDelayLeftSamples) * phaseSignL
            wetR = readFractionalDelay(delayBufR, delayWriteIdx, smoothDelayRightSamples) * phaseSignR
            delayWriteIdx = (delayWriteIdx + 1) and 4095

            // 6. Auto-Gain / Loudness Normalizer
            if (st.autoGainEnabled) {
                val energy = 0.5 * (wetL * wetL + wetR * wetR)
                autoGainRms += (energy - autoGainRms) * 0.00015
                val rms = sqrt(autoGainRms.coerceAtLeast(1e-7))
                val targetRms = 0.20 // ~ -14 LUFS musical target
                val desired = (targetRms / rms).coerceIn(0.65, 1.85)
                autoGainMultiplier += (desired - autoGainMultiplier) * 0.0004
                wetL *= autoGainMultiplier
                wetR *= autoGainMultiplier
            }

            // 7. Smooth Bypass Crossfade
            var outL = dryL + (wetL - dryL) * smoothBypassMix
            var outR = dryR + (wetR - dryR) * smoothBypassMix

            // 8. Precision Anti-Distortion Limiter
            val peakSample = max(abs(outL), abs(outR))
            val targetGain = if (peakSample > smoothLimiterCeilingLin) {
                smoothLimiterCeilingLin / peakSample
            } else {
                1.0
            }
            val limCoeff = if (targetGain < limiterEnv) 0.45 else 0.0012
            limiterEnv += (targetGain - limiterEnv) * limCoeff
            lastGainReductionDb = if (limiterEnv < 0.999) {
                20.0 * log10(limiterEnv.coerceAtLeast(0.01))
            } else {
                0.0
            }

            outL = tanh((outL * limiterEnv) / smoothLimiterCeilingLin.coerceAtLeast(0.1)) * smoothLimiterCeilingLin
            outR = tanh((outR * limiterEnv) / smoothLimiterCeilingLin.coerceAtLeast(0.1)) * smoothLimiterCeilingLin

            // Optional TPDF Dithering (24-bit or 16-bit target)
            if (st.ditheringEnabled && !st.isBypassed) {
                val lsb = if (applyDitherFor16Bit) 1.0 / 32768.0 else 1.0 / 8388608.0
                val rnd = Random.nextDouble() - 0.5
                val tpdf = (rnd - lastTriangularNoise) * lsb
                lastTriangularNoise = rnd
                outL += tpdf
                outR += tpdf
            }

            val finalL = outL.coerceIn(-1.0, 1.0)
            val finalR = outR.coerceIn(-1.0, 1.0)

            samples[idxL] = finalL.toFloat()
            samples[idxR] = finalR.toFloat()

            // Feed post-DSP signal into real-time spectrum & metering
            analyzeSample(0.5 * (finalL + finalR), max(abs(finalL), abs(finalR)))
        }
    }

    private fun updateEnvelope(current: Double, input: Double, attack: Double, release: Double): Double {
        val coeff = if (input > current) attack else release
        return current + (input - current) * coeff
    }

    private fun computeBandGain(env: Double, driveDb: Double): Double {
        val driveLin = 10.0.pow(driveDb / 20.0)
        val driven = env * driveLin
        val threshold = 0.28
        return if (driven > threshold) {
            val ratio = 0.45 // ~2.2:1 musical glue compression
            val compressed = threshold + (driven - threshold) * ratio
            (compressed / driven.coerceAtLeast(1e-6)) * (1.0 + driveDb * 0.035)
        } else {
            1.0 + driveDb * 0.035
        }
    }

    private fun readFractionalDelay(buffer: DoubleArray, writeIdx: Int, delaySamples: Double): Double {
        if (delaySamples < 0.05) return buffer[writeIdx]
        val intDelay = delaySamples.toInt()
        val frac = delaySamples - intDelay
        val idx0 = (writeIdx - intDelay + 4096) and 4095
        val idx1 = (idx0 - 1 + 4096) and 4095
        return buffer[idx0] * (1.0 - frac) + buffer[idx1] * frac
    }

    private fun processReverbLeft(input: Double, feedback: Double, damp: Double): Double {
        var acc = 0.0
        for (i in 0 until 4) {
            val idx = combIdxL[i]
            val out = combBuffersL[i][idx]
            combFilterStoreL[i] = out * (1.0 - damp) + combFilterStoreL[i] * damp
            combBuffersL[i][idx] = input + combFilterStoreL[i] * feedback
            combIdxL[i] = (idx + 1) % combDelays[i]
            acc += out
        }
        var y = acc * 0.25
        for (i in 0 until 2) {
            val idx = allpassIdxL[i]
            val bufOut = allpassBuffersL[i][idx]
            allpassBuffersL[i][idx] = y + bufOut * 0.5
            allpassIdxL[i] = (idx + 1) % allpassDelays[i]
            y = bufOut - y * 0.5
        }
        return y
    }

    private fun processReverbRight(input: Double, feedback: Double, damp: Double): Double {
        var acc = 0.0
        for (i in 0 until 4) {
            val delay = combDelays[i] + 23 // Stereo decorrelation offset
            val idx = combIdxR[i]
            val out = combBuffersR[i][idx]
            combFilterStoreR[i] = out * (1.0 - damp) + combFilterStoreR[i] * damp
            combBuffersR[i][idx] = input + combFilterStoreR[i] * feedback
            combIdxR[i] = (idx + 1) % delay
            acc += out
        }
        var y = acc * 0.25
        for (i in 0 until 2) {
            val delay = allpassDelays[i] + 17
            val idx = allpassIdxR[i]
            val bufOut = allpassBuffersR[i][idx]
            allpassBuffersR[i][idx] = y + bufOut * 0.5
            allpassIdxR[i] = (idx + 1) % delay
            y = bufOut - y * 0.5
        }
        return y
    }

    private fun analyzeSample(mono: Double, absPeak: Double) {
        if (absPeak > framePeak) framePeak = absPeak
        frameRmsAccum += mono * mono
        frameRmsCount++

        for (i in 0 until 32) {
            val s0 = mono + spectrumCoefs[i] * spectrumS1[i] - spectrumS2[i]
            spectrumS2[i] = spectrumS1[i]
            spectrumS1[i] = s0
        }
        spectrumSampleCount++
        if (spectrumSampleCount >= 512) {
            val invN = 1.0 / spectrumSampleCount
            for (i in 0 until 32) {
                val s1 = spectrumS1[i]
                val s2 = spectrumS2[i]
                val power = (s1 * s1 + s2 * s2 - spectrumCoefs[i] * s1 * s2).coerceAtLeast(0.0)
                val mag = sqrt(power) * invN * 2.8
                val dbNorm = ((20.0 * log10(mag + 1e-5) + 54.0) / 54.0).coerceIn(0.03, 1.0).toFloat()
                // Fast attack, smooth decay
                spectrumLevels[i] = if (dbNorm > spectrumLevels[i]) {
                    spectrumLevels[i] * 0.35f + dbNorm * 0.65f
                } else {
                    spectrumLevels[i] * 0.78f + dbNorm * 0.22f
                }
                spectrumS1[i] = 0.0
                spectrumS2[i] = 0.0
            }
            spectrumSampleCount = 0
        }
    }

    fun snapshotTelemetry(bitDepth: Int, backendLabel: String): AudioTelemetry {
        val peak = framePeak.coerceAtLeast(1e-5)
        val peakDb = (20.0 * log10(peak)).toFloat().coerceIn(-60f, 0f)
        val rms = if (frameRmsCount > 0) sqrt(frameRmsAccum / frameRmsCount).coerceAtLeast(1e-5) else 1e-5
        val rmsDb = (20.0 * log10(rms)).toFloat().coerceIn(-60f, 0f)

        if (peak >= 0.96) {
            clipHoldFrames = 12
        } else if (clipHoldFrames > 0) {
            clipHoldFrames--
        }

        framePeak = 0.0
        frameRmsAccum = 0.0
        frameRmsCount = 0

        return AudioTelemetry(
            spectrumBands = spectrumLevels.toList(),
            peakDb = peakDb,
            rmsDb = rmsDb,
            isClipping = clipHoldFrames > 0,
            gainReductionDb = lastGainReductionDb.toFloat(),
            sampleRateHz = sampleRate.toInt(),
            bitDepth = bitDepth,
            dspBackendLabel = backendLabel
        )
    }
}
