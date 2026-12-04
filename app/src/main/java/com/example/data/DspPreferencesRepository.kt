package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.DspState
import com.example.model.EqPreset
import com.example.model.OutputRoute
import com.example.model.ReverbMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dspDataStore: DataStore<Preferences> by preferencesDataStore(name = "rspmusic_dsp_prefs")

class DspPreferencesRepository(private val context: Context) {

    private object Keys {
        val BYPASSED = booleanPreferencesKey("dsp_bypassed")
        val SUB_BASS_BOOST = floatPreferencesKey("sub_bass_boost")
        val SUB_HARMONIC = floatPreferencesKey("sub_harmonic_synth")
        val LOW_PASS_CROSSOVER = floatPreferencesKey("low_pass_crossover")
        val PUNCH_BASS = floatPreferencesKey("punch_bass")
        val VOCAL_CLARITY = floatPreferencesKey("vocal_clarity")
        val EQ_BANDS = stringPreferencesKey("eq_bands_csv")
        val ACTIVE_PRESET = stringPreferencesKey("active_preset")
        val CUSTOM_PRESET_BANDS = stringPreferencesKey("custom_preset_bands_csv")
        val MULTIBAND_ENABLED = booleanPreferencesKey("multiband_enabled")
        val COMP_LOW = floatPreferencesKey("comp_low")
        val COMP_MID = floatPreferencesKey("comp_mid")
        val COMP_HIGH = floatPreferencesKey("comp_high")
        val LIMITER_CEILING = floatPreferencesKey("limiter_ceiling")
        val AUTO_GAIN = booleanPreferencesKey("auto_gain")
        val REVERB_AMOUNT = floatPreferencesKey("reverb_amount")
        val REVERB_MODE = stringPreferencesKey("reverb_mode")
        val STEREO_WIDTH = floatPreferencesKey("stereo_width")
        val CROSSFEED = floatPreferencesKey("crossfeed")
        val DELAY_LEFT = floatPreferencesKey("delay_left_ms")
        val DELAY_RIGHT = floatPreferencesKey("delay_right_ms")
        val PHASE_LEFT = booleanPreferencesKey("phase_flip_left")
        val PHASE_RIGHT = booleanPreferencesKey("phase_flip_right")
        val PITCH_SEMITONES = floatPreferencesKey("pitch_semitones")
        val TEMPO_MULTIPLIER = floatPreferencesKey("tempo_multiplier")
        val OUTPUT_ROUTE = stringPreferencesKey("output_route")
        val HIRES_RESAMPLING = booleanPreferencesKey("hires_resampling")
        val DITHERING = booleanPreferencesKey("dithering_enabled")
        val LAST_YOUTUBE_INPUT = stringPreferencesKey("last_youtube_input")
    }

    val dspStateFlow: Flow<DspState> = context.dspDataStore.data.map { prefs ->
        val default = DspState()
        val bands = parseBands(prefs[Keys.EQ_BANDS]) ?: default.eqBandsDb
        val preset = prefs[Keys.ACTIVE_PRESET]?.let { name ->
            EqPreset.entries.firstOrNull { it.name == name }
        } ?: default.activePreset
        val reverbMode = prefs[Keys.REVERB_MODE]?.let { name ->
            ReverbMode.entries.firstOrNull { it.name == name }
        } ?: default.reverbMode
        val outputRoute = prefs[Keys.OUTPUT_ROUTE]?.let { name ->
            OutputRoute.entries.firstOrNull { it.name == name }
        } ?: default.outputRoute

        DspState(
            isBypassed = prefs[Keys.BYPASSED] ?: default.isBypassed,
            subBassBoostDb = prefs[Keys.SUB_BASS_BOOST] ?: default.subBassBoostDb,
            subHarmonicSynth = prefs[Keys.SUB_HARMONIC] ?: default.subHarmonicSynth,
            lowPassCrossoverHz = prefs[Keys.LOW_PASS_CROSSOVER] ?: default.lowPassCrossoverHz,
            punchBassDb = prefs[Keys.PUNCH_BASS] ?: default.punchBassDb,
            vocalTrebleClarityDb = prefs[Keys.VOCAL_CLARITY] ?: default.vocalTrebleClarityDb,
            eqBandsDb = bands,
            activePreset = preset,
            multibandEnabled = prefs[Keys.MULTIBAND_ENABLED] ?: default.multibandEnabled,
            compLowDb = prefs[Keys.COMP_LOW] ?: default.compLowDb,
            compMidDb = prefs[Keys.COMP_MID] ?: default.compMidDb,
            compHighDb = prefs[Keys.COMP_HIGH] ?: default.compHighDb,
            limiterCeilingDb = prefs[Keys.LIMITER_CEILING] ?: default.limiterCeilingDb,
            autoGainEnabled = prefs[Keys.AUTO_GAIN] ?: default.autoGainEnabled,
            reverbAmount = prefs[Keys.REVERB_AMOUNT] ?: default.reverbAmount,
            reverbMode = reverbMode,
            stereoWidth = prefs[Keys.STEREO_WIDTH] ?: default.stereoWidth,
            crossfeedAmount = prefs[Keys.CROSSFEED] ?: default.crossfeedAmount,
            delayLeftMs = prefs[Keys.DELAY_LEFT] ?: default.delayLeftMs,
            delayRightMs = prefs[Keys.DELAY_RIGHT] ?: default.delayRightMs,
            phaseFlipLeft = prefs[Keys.PHASE_LEFT] ?: default.phaseFlipLeft,
            phaseFlipRight = prefs[Keys.PHASE_RIGHT] ?: default.phaseFlipRight,
            pitchSemitones = prefs[Keys.PITCH_SEMITONES] ?: default.pitchSemitones,
            tempoMultiplier = prefs[Keys.TEMPO_MULTIPLIER] ?: default.tempoMultiplier,
            outputRoute = outputRoute,
            hiResResampling = prefs[Keys.HIRES_RESAMPLING] ?: default.hiResResampling,
            ditheringEnabled = prefs[Keys.DITHERING] ?: default.ditheringEnabled
        )
    }

    val lastYoutubeInputFlow: Flow<String> = context.dspDataStore.data.map { prefs ->
        prefs[Keys.LAST_YOUTUBE_INPUT] ?: ""
    }

    suspend fun saveDspState(state: DspState) {
        context.dspDataStore.edit { prefs ->
            prefs[Keys.BYPASSED] = state.isBypassed
            prefs[Keys.SUB_BASS_BOOST] = state.subBassBoostDb
            prefs[Keys.SUB_HARMONIC] = state.subHarmonicSynth
            prefs[Keys.LOW_PASS_CROSSOVER] = state.lowPassCrossoverHz
            prefs[Keys.PUNCH_BASS] = state.punchBassDb
            prefs[Keys.VOCAL_CLARITY] = state.vocalTrebleClarityDb
            prefs[Keys.EQ_BANDS] = state.eqBandsDb.joinToString(",")
            prefs[Keys.ACTIVE_PRESET] = state.activePreset.name
            prefs[Keys.MULTIBAND_ENABLED] = state.multibandEnabled
            prefs[Keys.COMP_LOW] = state.compLowDb
            prefs[Keys.COMP_MID] = state.compMidDb
            prefs[Keys.COMP_HIGH] = state.compHighDb
            prefs[Keys.LIMITER_CEILING] = state.limiterCeilingDb
            prefs[Keys.AUTO_GAIN] = state.autoGainEnabled
            prefs[Keys.REVERB_AMOUNT] = state.reverbAmount
            prefs[Keys.REVERB_MODE] = state.reverbMode.name
            prefs[Keys.STEREO_WIDTH] = state.stereoWidth
            prefs[Keys.CROSSFEED] = state.crossfeedAmount
            prefs[Keys.DELAY_LEFT] = state.delayLeftMs
            prefs[Keys.DELAY_RIGHT] = state.delayRightMs
            prefs[Keys.PHASE_LEFT] = state.phaseFlipLeft
            prefs[Keys.PHASE_RIGHT] = state.phaseFlipRight
            prefs[Keys.PITCH_SEMITONES] = state.pitchSemitones
            prefs[Keys.TEMPO_MULTIPLIER] = state.tempoMultiplier
            prefs[Keys.OUTPUT_ROUTE] = state.outputRoute.name
            prefs[Keys.HIRES_RESAMPLING] = state.hiResResampling
            prefs[Keys.DITHERING] = state.ditheringEnabled
        }
    }

    suspend fun saveCustomPresetBands(bandsDb: List<Float>) {
        context.dspDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_PRESET_BANDS] = bandsDb.joinToString(",")
        }
    }

    suspend fun loadCustomPresetBands(): List<Float> {
        val prefs = context.dspDataStore.data.first()
        return parseBands(prefs[Keys.CUSTOM_PRESET_BANDS]) ?: EqPreset.CUSTOM.bandsDb
    }

    suspend fun saveLastYoutubeInput(input: String) {
        context.dspDataStore.edit { prefs ->
            prefs[Keys.LAST_YOUTUBE_INPUT] = input
        }
    }

    private fun parseBands(csv: String?): List<Float>? {
        if (csv.isNullOrBlank()) return null
        val parsed = csv.split(",").mapNotNull { it.trim().toFloatOrNull() }
        return if (parsed.size == 10) parsed else null
    }
}
