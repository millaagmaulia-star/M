package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Visualizer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.model.AudioOutputDeviceInfo
import com.example.model.DspState
import com.example.model.OutputRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/**
 * Zero-crash hardware AudioEffect & Visualizer manager.
 * - Uses DynamicsProcessing on Android API 28+ (PreEQ + Multi-Band Compressor + PostEQ + Limiter)
 * - Automatically falls back to Equalizer + BassBoost + LoudnessEnhancer on API < 28
 * - Validates audioSessionId (> 0) and wraps all native AudioEffect/Visualizer calls in try-catch
 */
class HardwareAudioEffectManager(private val context: Context) {

    private var currentSessionId: Int = -1
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var legacyBassBoost: BassBoost? = null
    private var legacyLoudness: LoudnessEnhancer? = null
    private var visualizer: Visualizer? = null

    private val _visualizerBands = MutableStateFlow(List(32) { 0.04f })
    val visualizerBands: StateFlow<List<Float>> = _visualizerBands.asStateFlow()

    private val _visualizerPeakDb = MutableStateFlow(-60f)
    val visualizerPeakDb: StateFlow<Float> = _visualizerPeakDb.asStateFlow()

    private val _activeEngineLabel = MutableStateFlow(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) "DynamicsProcessing API 28+" else "Legacy EQ + BassBoost"
    )
    val activeEngineLabel: StateFlow<String> = _activeEngineLabel.asStateFlow()

    private var lastAppliedState = DspState()

    fun attachToSession(audioSessionId: Int, state: DspState) {
        // Guard strictly against invalid session IDs (0 or -1)
        if (audioSessionId <= 0) {
            Log.w(TAG, "Ignoring invalid audioSessionId=$audioSessionId")
            return
        }
        if (currentSessionId == audioSessionId) {
            applyDspState(state)
            attachVisualizerIfPermitted(audioSessionId)
            return
        }

        releaseEffectsOnly()
        currentSessionId = audioSessionId
        lastAppliedState = state

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attached = attachDynamicsProcessingApi28(audioSessionId, state)
            if (!attached) {
                attachLegacyEffects(audioSessionId, state)
            }
        } else {
            attachLegacyEffects(audioSessionId, state)
        }

        attachVisualizerIfPermitted(audioSessionId)
    }

    fun attachVisualizerIfPermitted(audioSessionId: Int = currentSessionId) {
        if (audioSessionId <= 0) return
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return
        if (visualizer != null) return

        try {
            val captureSizes = Visualizer.getCaptureSizeRange()
            val targetSize = min(1024, max(captureSizes[0], captureSizes[1]))
            val vis = Visualizer(audioSessionId).apply {
                enabled = false
                captureSize = targetSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            waveform ?: return
                            var maxAbs = 0f
                            for (b in waveform) {
                                val sample = ((b.toInt() and 0xFF) - 128) / 128f
                                val absVal = kotlin.math.abs(sample)
                                if (absVal > maxAbs) maxAbs = absVal
                            }
                            val db = (20.0 * log10(maxAbs.coerceAtLeast(1e-4f).toDouble())).toFloat()
                            _visualizerPeakDb.value = db.coerceIn(-60f, 0f)
                        }

                        override fun onFftDataCapture(
                            v: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            fft ?: return
                            if (fft.size < 4) return
                            val bins = fft.size / 2
                            val bands = FloatArray(32)
                            for (band in 0 until 32) {
                                val startFrac = (band.toDouble() / 32.0)
                                val endFrac = ((band + 1).toDouble() / 32.0)
                                val startIdx = (1 + (startFrac * startFrac) * (bins - 2)).toInt().coerceIn(1, bins - 1)
                                val endIdx = (1 + (endFrac * endFrac) * (bins - 2)).toInt().coerceIn(startIdx, bins - 1)
                                var sumMag = 0.0
                                var count = 0
                                for (k in startIdx..endIdx) {
                                    val re = fft[k * 2].toDouble()
                                    val im = fft[k * 2 + 1].toDouble()
                                    sumMag += hypot(re, im)
                                    count++
                                }
                                val avg = if (count > 0) sumMag / count else 0.0
                                val db = 20.0 * log10((avg / 128.0) + 1e-4)
                                val norm = ((db + 52.0) / 52.0).coerceIn(0.03, 1.0).toFloat()
                                val prev = _visualizerBands.value.getOrElse(band) { 0.04f }
                                bands[band] = if (norm > prev) prev * 0.35f + norm * 0.65f else prev * 0.72f + norm * 0.28f
                            }
                            _visualizerBands.value = bands.toList()
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    true,
                    true
                )
                enabled = true
            }
            visualizer = vis
        } catch (t: Throwable) {
            Log.w(TAG, "Visualizer init skipped safely: ${t.message}")
            try {
                visualizer?.release()
            } catch (_: Throwable) {
            }
            visualizer = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun attachDynamicsProcessingApi28(sessionId: Int, state: DspState): Boolean {
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true, 10,
                true, 3,
                true, 10,
                true
            ).build()
            val dp = DynamicsProcessing(0, sessionId, config).apply {
                enabled = !state.isBypassed
            }
            dynamicsProcessing = dp
            _activeEngineLabel.value = "DynamicsProcessing (API 28+)"
            applyDynamicsProcessingParams(dp, state)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "DynamicsProcessing fallback to legacy EQ: ${t.message}")
            try {
                dynamicsProcessing?.release()
            } catch (_: Throwable) {
            }
            dynamicsProcessing = null
            false
        }
    }

    private fun attachLegacyEffects(sessionId: Int, state: DspState) {
        try {
            legacyEqualizer = Equalizer(0, sessionId).apply {
                enabled = !state.isBypassed
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Equalizer init fallback failed safely: ${t.message}")
            legacyEqualizer = null
        }

        try {
            legacyBassBoost = BassBoost(0, sessionId).apply {
                enabled = !state.isBypassed
            }
        } catch (t: Throwable) {
            Log.w(TAG, "BassBoost init failed safely: ${t.message}")
            legacyBassBoost = null
        }

        try {
            legacyLoudness = LoudnessEnhancer(sessionId).apply {
                enabled = !state.isBypassed && state.autoGainEnabled
            }
        } catch (t: Throwable) {
            Log.w(TAG, "LoudnessEnhancer init failed safely: ${t.message}")
            legacyLoudness = null
        }

        _activeEngineLabel.value = "Legacy Equalizer + BassBoost"
        applyLegacyParams(state)
    }

    fun applyDspState(state: DspState) {
        lastAppliedState = state
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                try {
                    dp.enabled = !state.isBypassed
                    if (!state.isBypassed) {
                        applyDynamicsProcessingParams(dp, state)
                    }
                    return
                } catch (t: Throwable) {
                    Log.w(TAG, "Error updating DynamicsProcessing: ${t.message}")
                }
            }
        }
        applyLegacyParams(state)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyDynamicsProcessingParams(dp: DynamicsProcessing, state: DspState) {
        val freqs = DspState.EQ_FREQUENCIES_HZ
        for (bandIdx in 0 until 10) {
            val eqGain = state.eqBandsDb.getOrElse(bandIdx) { 0f }
            val extraGain = when (bandIdx) {
                0, 1 -> state.subBassBoostDb * 0.35f
                2 -> state.punchBassDb * 0.3f
                7, 8 -> state.vocalTrebleClarityDb * 0.3f
                else -> 0f
            }
            val band = DynamicsProcessing.EqBand(true, freqs[bandIdx], (eqGain + extraGain).coerceIn(-15f, 15f))
            dp.setPostEqBandAllChannelsTo(bandIdx, band)
        }

        // 3-Band Multi-Band Compressor (enabled, cutoff, attack, release, ratio, threshold, knee, noiseGate, expanderRatio, preGain, postGain)
        val mbcLow = DynamicsProcessing.MbcBand(
            state.multibandEnabled, 200f, 8f, 90f, 2.2f, -18f, 3f,
            -60f, 1.0f, state.compLowDb * 0.4f, 1.5f
        )
        val mbcMid = DynamicsProcessing.MbcBand(
            state.multibandEnabled, 3500f, 12f, 110f, 1.8f, -16f, 3f,
            -60f, 1.0f, state.compMidDb * 0.35f, 1.2f
        )
        val mbcHigh = DynamicsProcessing.MbcBand(
            state.multibandEnabled, 20000f, 6f, 80f, 2.0f, -15f, 3f,
            -60f, 1.0f, state.compHighDb * 0.35f, 1.2f
        )
        dp.setMbcBandAllChannelsTo(0, mbcLow)
        dp.setMbcBandAllChannelsTo(1, mbcMid)
        dp.setMbcBandAllChannelsTo(2, mbcHigh)

        // Precision Output Limiter
        val limiter = DynamicsProcessing.Limiter(
            true,
            true,
            0,
            2f,
            40f,
            4.5f,
            state.limiterCeilingDb.coerceIn(-6f, -0.1f),
            0f
        )
        dp.setLimiterAllChannelsTo(limiter)
    }

    private fun applyLegacyParams(state: DspState) {
        try {
            legacyEqualizer?.let { eq ->
                eq.enabled = !state.isBypassed
                if (!state.isBypassed) {
                    val bands = eq.numberOfBands.toInt()
                    val range = eq.bandLevelRange
                    val minMb = range[0].toInt()
                    val maxMb = range[1].toInt()
                    for (i in 0 until bands) {
                        val centerHz = eq.getCenterFreq(i.toShort()) / 1000f
                        val mappedIdx = DspState.EQ_FREQUENCIES_HZ.indices.minByOrNull { idx ->
                            kotlin.math.abs(DspState.EQ_FREQUENCIES_HZ[idx] - centerHz)
                        } ?: 0
                        val db = state.eqBandsDb.getOrElse(mappedIdx) { 0f }
                        val mb = (db * 100f).toInt().coerceIn(minMb, maxMb)
                        eq.setBandLevel(i.toShort(), mb.toShort())
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Legacy Equalizer update skipped: ${t.message}")
        }

        try {
            legacyBassBoost?.let { bb ->
                bb.enabled = !state.isBypassed && state.subBassBoostDb > 0.2f
                if (bb.strengthSupported) {
                    val strength = ((state.subBassBoostDb / 12f) * 1000f).toInt().coerceIn(0, 1000)
                    bb.setStrength(strength.toShort())
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Legacy BassBoost update skipped: ${t.message}")
        }

        try {
            legacyLoudness?.let { le ->
                le.enabled = !state.isBypassed && state.autoGainEnabled
                if (le.enabled) {
                    le.setTargetGain(150) // subtle +1.5dB clarity headroom
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Legacy Loudness update skipped: ${t.message}")
        }
    }

    fun getAvailableOutputDevices(): List<AudioOutputDeviceInfo> {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return emptyList()
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).mapNotNull { info ->
            val route = when (info.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
                AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> OutputRoute.SPEAKER
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_ACCESSORY,
                AudioDeviceInfo.TYPE_USB_HEADSET -> OutputRoute.WIRED_USB_DAC
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> OutputRoute.BLUETOOTH
                else -> return@mapNotNull null
            }
            val label = when (info.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker HP"
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "3.5mm Wired Audio"
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB Hi-Res DAC"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth Audio"
                else -> "Output"
            }
            AudioOutputDeviceInfo(
                id = info.id,
                name = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: label,
                route = route,
                typeDescription = label
            )
        }.distinctBy { it.id }
    }

    fun findAudioDeviceForRoute(route: OutputRoute): AudioDeviceInfo? {
        if (route == OutputRoute.AUTO) return null
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return null
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.firstOrNull { info ->
            when (route) {
                OutputRoute.SPEAKER -> info.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                OutputRoute.WIRED_USB_DAC -> info.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    info.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    info.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    info.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                OutputRoute.BLUETOOTH -> info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                OutputRoute.AUTO -> false
            }
        }
    }

    private fun releaseEffectsOnly() {
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (_: Throwable) {
        }
        visualizer = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                dynamicsProcessing?.release()
            } catch (_: Throwable) {
            }
            dynamicsProcessing = null
        }

        try {
            legacyEqualizer?.release()
        } catch (_: Throwable) {
        }
        legacyEqualizer = null

        try {
            legacyBassBoost?.release()
        } catch (_: Throwable) {
        }
        legacyBassBoost = null

        try {
            legacyLoudness?.release()
        } catch (_: Throwable) {
        }
        legacyLoudness = null
    }

    fun release() {
        releaseEffectsOnly()
        currentSessionId = -1
    }

    companion object {
        private const val TAG = "RSPHardwareDsp"
    }
}
