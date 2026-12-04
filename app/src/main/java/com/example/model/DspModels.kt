package com.example.model

import android.net.Uri
import kotlin.math.pow

enum class EqPreset(val displayName: String, val bandsDb: List<Float>) {
    PURE_FLAT(
        "Pure Flat",
        listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    ),
    AUDIOPHILE_CLEAR(
        "Audiophile Clear",
        listOf(1.5f, 1.0f, 0.5f, -0.5f, 0.0f, 1.0f, 2.2f, 2.8f, 2.5f, 2.0f)
    ),
    DEEP_SUB_CLEAN(
        "Deep Sub Clean",
        listOf(5.5f, 4.0f, 2.0f, 0.0f, -0.5f, 0.5f, 1.5f, 2.0f, 1.5f, 1.0f)
    ),
    CINEMA(
        "Cinema",
        listOf(4.5f, 3.5f, 1.5f, -1.0f, 0.5f, 2.0f, 2.5f, 1.5f, 2.0f, 2.5f)
    ),
    CUSTOM(
        "Custom Save",
        listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    )
}

enum class ReverbMode(val displayName: String) {
    STUDIO_ROOM("Room"),
    CONCERT_HALL("Hall")
}

enum class OutputRoute(val displayName: String) {
    AUTO("Auto"),
    SPEAKER("Speaker HP"),
    WIRED_USB_DAC("Cable / USB DAC"),
    BLUETOOTH("Bluetooth Audio")
}

enum class PlaybackSourceMode {
    YOUTUBE,
    LOCAL_MEDIA
}

enum class DspTab(val title: String, val shortTitle: String) {
    SUB_BASS("Sub & Bass", "Bass"),
    EQUALIZER("10-Band EQ", "EQ"),
    DYNAMICS("Multi-Band", "Dynamics"),
    SPATIAL("Spatial Lab", "Spatial"),
    TIME_PITCH("Phase & Pitch", "Phase"),
    OUTPUT_DAC("Hi-Res & DAC", "Output")
}

data class DspState(
    val isBypassed: Boolean = false,
    // 1. Sub & Bass Precision Engine
    val subBassBoostDb: Float = 2.5f,
    val subHarmonicSynth: Float = 0.25f,
    val lowPassCrossoverHz: Float = 95f,
    val punchBassDb: Float = 1.5f,
    val vocalTrebleClarityDb: Float = 2.2f,
    // 2. 10-Band EQ (31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz)
    val eqBandsDb: List<Float> = EqPreset.AUDIOPHILE_CLEAR.bandsDb,
    val activePreset: EqPreset = EqPreset.AUDIOPHILE_CLEAR,
    // 3. Dynamics, Multi-Band & Anti-Distortion
    val multibandEnabled: Boolean = true,
    val compLowDb: Float = 2.5f,
    val compMidDb: Float = 1.5f,
    val compHighDb: Float = 2.0f,
    val limiterCeilingDb: Float = -0.3f,
    val autoGainEnabled: Boolean = true,
    // 4. Spatial & Headphone Acoustics
    val reverbAmount: Float = 0.10f,
    val reverbMode: ReverbMode = ReverbMode.STUDIO_ROOM,
    val stereoWidth: Float = 1.15f,
    val crossfeedAmount: Float = 0.22f,
    // 5. Time Alignment, Phase & Pitch
    val delayLeftMs: Float = 0f,
    val delayRightMs: Float = 0f,
    val phaseFlipLeft: Boolean = false,
    val phaseFlipRight: Boolean = false,
    val pitchSemitones: Float = 0f,
    val tempoMultiplier: Float = 1.0f,
    // 6. Output Hi-Res, DAC & Routing
    val outputRoute: OutputRoute = OutputRoute.AUTO,
    val hiResResampling: Boolean = true,
    val ditheringEnabled: Boolean = true
) {
    val pitchFactor: Float
        get() = 2f.pow(pitchSemitones / 12f)

    companion object {
        val EQ_FREQUENCIES_HZ = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
        val EQ_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    }
}

data class AudioTelemetry(
    val spectrumBands: List<Float> = List(32) { 0.04f },
    val peakDb: Float = -60f,
    val rmsDb: Float = -60f,
    val isClipping: Boolean = false,
    val gainReductionDb: Float = 0f,
    val sampleRateHz: Int = 48000,
    val bitDepth: Int = 24,
    val dspBackendLabel: String = "32-bit Float DSP Engine"
)

data class LocalMediaItem(
    val uri: Uri,
    val title: String,
    val mimeType: String,
    val isVideo: Boolean
)

data class AudioOutputDeviceInfo(
    val id: Int,
    val name: String,
    val route: OutputRoute,
    val typeDescription: String
)

sealed interface ExportStatus {
    data object Idle : ExportStatus
    data class Exporting(val progress: Float, val statusText: String) : ExportStatus
    data class Success(val message: String) : ExportStatus
    data class Error(val message: String) : ExportStatus
}
