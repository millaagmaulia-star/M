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
import android.media.audiofx.PresetReverb
import android.media.audiofx.Visualizer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.model.AudioOutputDeviceInfo
import com.example.model.DspConnectionStatus
import com.example.model.DspState
import com.example.model.OutputRoute
import com.example.model.ReverbMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/**
 * Global Output Mix (audioSessionId = 0) Hardware DSP & Real-Time FFT Visualizer Manager.
 *
 * - Attaches DynamicsProcessing (API 28+) or Equalizer + BassBoost + PresetReverb (API < 28)
 *   directly to Global Mix (sessionId = 0) so BOTH YouTube WebView audio and Local Media3 audio
 *   are processed in real time.
 * - Uses android.media.audiofx.Visualizer(0) with RECORD_AUDIO permission to drive the 28-band
 *   logarithmic Gold-Amber spectrum analyzer & peak-hold gravity decay.
 */
class HardwareAudioEffectManager(private val context: Context) {

    companion object {
        private const val TAG = "RSPGlobalDsp"
        private const val GLOBAL_OUTPUT_MIX_SESSION_ID = 0
        private const val SPECTRUM_BANDS = 28
    }

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var legacyBassBoost: BassBoost? = null
    private var legacyPresetReverb: PresetReverb? = null
    private var legacyLoudness: LoudnessEnhancer? = null
    private var visualizer: Visualizer? = null

    private val _visualizerBands = MutableStateFlow(List(SPECTRUM_BANDS) { 0.04f })
    val visualizerBands: StateFlow<List<Float>> = _visualizerBands.asStateFlow()

    private val _visualizerPeakHold = MutableStateFlow(List(SPECTRUM_BANDS) { 0.04f })
    val visualizerPeakHold: StateFlow<List<Float>> = _visualizerPeakHold.asStateFlow()

    private val _visualizerPeakDb = MutableStateFlow(-60f)
    val visualizerPeakDb: StateFlow<Float> = _visualizerPeakDb.asStateFlow()

    private val _connectionStatus = MutableStateFlow(DspConnectionStatus.STANDBY)
    val connectionStatus: StateFlow<DspConnectionStatus> = _connectionStatus.asStateFlow()

    private val _standbyHint = MutableStateFlow<String?>(null)
    val standbyHint: StateFlow<String?> = _standbyHint.asStateFlow()

    private val _activeEngineLabel = MutableStateFlow("Global Mix (Session 0)")
    val activeEngineLabel: StateFlow<String> = _activeEngineLabel.asStateFlow()

    var isGlobalHardwareDspActive: Boolean = false
        private set

    private var lastAppliedState = DspState()

    fun attachToGlobalMix(state: DspState) {
        releaseEffectsOnly()
        lastAppliedState = state

        var initialized = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            initialized = attachDynamicsProcessingGlobal(state)
            if (!initialized) {
                initialized = attachLegacyEffectsGlobal(state)
            }
        } else {
            initialized = attachLegacyEffectsGlobal(state)
        }

        // Attach PresetReverb on Global Mix for real-time YouTube & Local Room/Hall acoustics
        attachPresetReverbGlobal(state)

        isGlobalHardwareDspActive = initialized
        updateStatusFromState(initialized, state)
        attachVisualizerGlobal()
    }

    private fun updateStatusFromState(initialized: Boolean, state: DspState) {
        when {
            !initialized -> {
                _connectionStatus.value = DspConnectionStatus.STANDBY
                _standbyHint.value = "Efek DSP sistem sedang tertahan. Matikan Dolby Atmos / SoundAlive di Pengaturan Suara HP agar DSP Global Mix (Session 0) aktif penuh."
            }
            state.isBypassed -> {
                _connectionStatus.value = DspConnectionStatus.BYPASSED
                _standbyHint.value = null
            }
            else -> {
                _connectionStatus.value = DspConnectionStatus.ACTIVE_24BIT
                _standbyHint.value = null
            }
        }
    }

    fun attachVisualizerGlobal() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission || visualizer != null) return

        try {
            val captureRange = Visualizer.getCaptureSizeRange()
            val targetSize = min(1024, max(captureRange[0], captureRange[1]))
            val vis = Visualizer(GLOBAL_OUTPUT_MIX_SESSION_ID).apply {
                enabled = false
                captureSize = targetSize
                try {
                    scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                } catch (_: Throwable) {
                }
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
                            val prevBands = _visualizerBands.value
                            val prevPeaks = _visualizerPeakHold.value
                            val newBands = FloatArray(SPECTRUM_BANDS)
                            val newPeaks = FloatArray(SPECTRUM_BANDS)

                            for (band in 0 until SPECTRUM_BANDS) {
                                // Logarithmic bin mapping: Sub-Bass left -> Vocals mid -> Treble right
                                val startFrac = band.toDouble() / SPECTRUM_BANDS
                                val endFrac = (band + 1).toDouble() / SPECTRUM_BANDS
                                val startIdx = (1 + (startFrac * startFrac) * (bins - 2)).toInt().coerceIn(1, bins - 1)
                                val endIdx = (1 + (endFrac * endFrac) * (bins - 2)).toInt().coerceIn(startIdx, bins - 1)

                                var sumMag = 0.0
                                var count = 0
                                for (k in startIdx..endIdx) {
                                    val real = fft[k * 2].toDouble()
                                    val imag = fft[k * 2 + 1].toDouble()
                                    sumMag += hypot(real, imag)
                                    count++
                                }

                                val avgMag = if (count > 0) sumMag / count else 0.0
                                val db = 20.0 * log10((avgMag / 96.0) + 1e-4)
                                val norm = ((db + 50.0) / 50.0).coerceIn(0.03, 1.0).toFloat()

                                // Smooth gravity decay
                                val prev = prevBands.getOrElse(band) { 0.04f }
                                val smoothed = if (norm >= prev) {
                                    prev * 0.30f + norm * 0.70f
                                } else {
                                    max(norm, prev - 0.042f).coerceAtLeast(0.03f)
                                }
                                newBands[band] = smoothed

                                // Peak-hold dot with gentle gravity drop
                                val prevPeak = prevPeaks.getOrElse(band) { 0.04f }
                                newPeaks[band] = if (smoothed >= prevPeak) {
                                    smoothed
                                } else {
                                    (prevPeak - 0.011f).coerceAtLeast(smoothed)
                                }
                            }

                            _visualizerBands.value = newBands.toList()
                            _visualizerPeakHold.value = newPeaks.toList()
                        }
                    },
                    Visualizer.getMaxCaptureRate(),
                    true,
                    true
                )
                enabled = true
            }
            visualizer = vis
        } catch (t: Throwable) {
            Log.w(TAG, "Visualizer(0) init caught safely: ${t.message}")
            try {
                visualizer?.release()
            } catch (_: Throwable) {
            }
            visualizer = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun attachDynamicsProcessingGlobal(state: DspState): Boolean {
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true, 10,
                true, 3,
                true, 10,
                true
            ).build()
            val dp = DynamicsProcessing(0, GLOBAL_OUTPUT_MIX_SESSION_ID, config).apply {
                enabled = !state.isBypassed
            }
            dynamicsProcessing = dp
            _activeEngineLabel.value = "Global Mix • DynamicsProcessing"
            applyDynamicsProcessingParams(dp, state)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Global Mix DynamicsProcessing unavailable, falling back: ${t.message}")
            try {
                dynamicsProcessing?.release()
            } catch (_: Throwable) {
            }
            dynamicsProcessing = null
            false
        }
    }

    private fun attachLegacyEffectsGlobal(state: DspState): Boolean {
        var anyInitialized = false
        try {
            legacyEqualizer = Equalizer(0, GLOBAL_OUTPUT_MIX_SESSION_ID).apply {
                enabled = !state.isBypassed
            }
            anyInitialized = true
        } catch (t: Throwable) {
            Log.w(TAG, "Global Equalizer(0) failed: ${t.message}")
            legacyEqualizer = null
        }

        try {
            legacyBassBoost = BassBoost(0, GLOBAL_OUTPUT_MIX_SESSION_ID).apply {
                enabled = !state.isBypassed
            }
            anyInitialized = true
        } catch (t: Throwable) {
            Log.w(TAG, "Global BassBoost(0) failed: ${t.message}")
            legacyBassBoost = null
        }

        try {
            legacyLoudness = LoudnessEnhancer(GLOBAL_OUTPUT_MIX_SESSION_ID).apply {
                enabled = !state.isBypassed && state.autoGainEnabled
            }
            anyInitialized = true
        } catch (t: Throwable) {
            Log.w(TAG, "Global LoudnessEnhancer(0) failed: ${t.message}")
            legacyLoudness = null
        }

        if (anyInitialized) {
            _activeEngineLabel.value = "Global Mix • EQ + BassBoost"
            applyLegacyParams(state)
        }
        return anyInitialized
    }

    private fun attachPresetReverbGlobal(state: DspState) {
        try {
            legacyPresetReverb = PresetReverb(0, GLOBAL_OUTPUT_MIX_SESSION_ID).apply {
                enabled = !state.isBypassed && state.reverbAmount > 0.04f
                preset = when {
                    state.reverbAmount <= 0.04f -> PresetReverb.PRESET_NONE
                    state.reverbMode == ReverbMode.STUDIO_ROOM -> PresetReverb.PRESET_SMALLROOM
                    else -> PresetReverb.PRESET_LARGEHALL
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Global PresetReverb(0) unavailable: ${t.message}")
            legacyPresetReverb = null
        }
    }

    fun applyDspState(state: DspState) {
        lastAppliedState = state
        updateStatusFromState(isGlobalHardwareDspActive, state)

        try {
            legacyPresetReverb?.let { rev ->
                val active = !state.isBypassed && state.reverbAmount > 0.04f
                rev.enabled = active
                rev.preset = when {
                    !active -> PresetReverb.PRESET_NONE
                    state.reverbMode == ReverbMode.STUDIO_ROOM -> {
                        if (state.reverbAmount > 0.45f) PresetReverb.PRESET_MEDIUMROOM else PresetReverb.PRESET_SMALLROOM
                    }
                    else -> {
                        if (state.reverbAmount > 0.55f) PresetReverb.PRESET_LARGEHALL else PresetReverb.PRESET_MEDIUMHALL
                    }
                }
            }
        } catch (_: Throwable) {
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                try {
                    dp.enabled = !state.isBypassed
                    if (!state.isBypassed) {
                        applyDynamicsProcessingParams(dp, state)
                    }
                    return
                } catch (t: Throwable) {
                    Log.w(TAG, "Error updating Global DynamicsProcessing: ${t.message}")
                    _connectionStatus.value = DspConnectionStatus.STANDBY
                    _standbyHint.value = "DSP terganggu efek audio sistem. Coba matikan Dolby Atmos / SoundAlive HP."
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
                0, 1 -> state.subBassBoostDb * 0.75f
                2 -> state.punchBassDb * 0.75f
                7, 8, 9 -> state.vocalTrebleClarityDb * 0.65f
                else -> 0f
            }
            val totalGain = (eqGain + extraGain).coerceIn(-15f, 15f)
            val preBand = DynamicsProcessing.EqBand(true, freqs[bandIdx], totalGain * 0.35f)
            val postBand = DynamicsProcessing.EqBand(true, freqs[bandIdx], totalGain * 0.65f)
            dp.setPreEqBandAllChannelsTo(bandIdx, preBand)
            dp.setPostEqBandAllChannelsTo(bandIdx, postBand)
        }

        val mbcLow = DynamicsProcessing.MbcBand(
            state.multibandEnabled, 200f, 8f, 90f, 2.2f, -18f, 3f,
            -60f, 1.0f, state.compLowDb * 0.5f, 1.5f
        )
        val mbcMid = DynamicsProcessing.MbcBand(
            state.multibandEnabled, 3500f, 12f, 110f, 1.8f, -16f, 3f,
            -60f, 1.0f, state.compMidDb * 0.45f, 1.2f
        )
        val mbcHigh = DynamicsProcessing.MbcBand(
            state.multibandEnabled, 20000f, 6f, 80f, 2.0f, -15f, 3f,
            -60f, 1.0f, state.compHighDb * 0.45f, 1.2f
        )
        dp.setMbcBandAllChannelsTo(0, mbcLow)
        dp.setMbcBandAllChannelsTo(1, mbcMid)
        dp.setMbcBandAllChannelsTo(2, mbcHigh)

        val autoMakeUpDb = if (state.autoGainEnabled) 1.5f else 0f
        val limiter = DynamicsProcessing.Limiter(
            true,
            true,
            0,
            2f,
            40f,
            4.5f,
            state.limiterCeilingDb.coerceIn(-6f, -0.1f),
            autoMakeUpDb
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
                        val baseDb = state.eqBandsDb.getOrElse(mappedIdx) { 0f }
                        val extraDb = when (mappedIdx) {
                            0, 1 -> state.subBassBoostDb * 0.6f
                            2 -> state.punchBassDb * 0.6f
                            7, 8, 9 -> state.vocalTrebleClarityDb * 0.5f
                            else -> 0f
                        }
                        val mb = ((baseDb + extraDb) * 100f).toInt().coerceIn(minMb, maxMb)
                        eq.setBandLevel(i.toShort(), mb.toShort())
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Legacy Equalizer update skipped: ${t.message}")
        }

        try {
            legacyBassBoost?.let { bb ->
                bb.enabled = !state.isBypassed && (state.subBassBoostDb > 0.2f || state.punchBassDb > 0.2f)
                if (bb.strengthSupported) {
                    val combined = ((state.subBassBoostDb + state.punchBassDb.coerceAtLeast(0f)) / 18f)
                    val strength = (combined * 1000f).toInt().coerceIn(0, 1000)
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
                    le.setTargetGain(180)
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
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired 3.5mm"
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB DAC"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth"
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
            legacyPresetReverb?.release()
        } catch (_: Throwable) {
        }
        legacyPresetReverb = null

        try {
            legacyLoudness?.release()
        } catch (_: Throwable) {
        }
        legacyLoudness = null
    }

    fun release() {
        releaseEffectsOnly()
        isGlobalHardwareDspActive = false
    }
}
