package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.HardwareAudioEffectManager
import com.example.data.DspPreferencesRepository
import com.example.model.AudioOutputDeviceInfo
import com.example.model.AudioTelemetry
import com.example.model.DspConnectionStatus
import com.example.model.DspState
import com.example.model.DspTab
import com.example.model.EqPreset
import com.example.model.OutputRoute
import com.example.model.ReverbMode
import com.example.player.YouTubePlayerUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RspMusicViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = DspPreferencesRepository(application)
    private val hardwareEffectManager = HardwareAudioEffectManager(application)

    private val _dspState = MutableStateFlow(DspState())
    val dspState: StateFlow<DspState> = _dspState.asStateFlow()

    private val _selectedTab = MutableStateFlow(DspTab.SUB_BASS)
    val selectedTab: StateFlow<DspTab> = _selectedTab.asStateFlow()

    private val _isPanelVisible = MutableStateFlow(true)
    val isPanelVisible: StateFlow<Boolean> = _isPanelVisible.asStateFlow()

    private val _isSearchBarOpen = MutableStateFlow(false)
    val isSearchBarOpen: StateFlow<Boolean> = _isSearchBarOpen.asStateFlow()

    private val _youtubeInputText = MutableStateFlow("")
    val youtubeInputText: StateFlow<String> = _youtubeInputText.asStateFlow()

    // Immediately load built-in embed-enabled test video on startup
    private val _activeYouTubeVideoId = MutableStateFlow(YouTubePlayerUtils.DEFAULT_TEST_VIDEO_ID)
    val activeYouTubeVideoId: StateFlow<String> = _activeYouTubeVideoId.asStateFlow()

    private val _youtubeErrorMessage = MutableStateFlow<String?>(null)
    val youtubeErrorMessage: StateFlow<String?> = _youtubeErrorMessage.asStateFlow()

    private val _outputDevices = MutableStateFlow<List<AudioOutputDeviceInfo>>(emptyList())
    val outputDevices: StateFlow<List<AudioOutputDeviceInfo>> = _outputDevices.asStateFlow()

    private val _hasRecordAudioPermission = MutableStateFlow(
        ContextCompat.checkSelfPermission(
            application,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    )
    val hasRecordAudioPermission: StateFlow<Boolean> = _hasRecordAudioPermission.asStateFlow()

    private val _showVisualizerPermissionDialog = MutableStateFlow(false)
    val showVisualizerPermissionDialog: StateFlow<Boolean> = _showVisualizerPermissionDialog.asStateFlow()

    private val _showStandbyHelpDialog = MutableStateFlow(false)
    val showStandbyHelpDialog: StateFlow<Boolean> = _showStandbyHelpDialog.asStateFlow()

    private val _customPresetSavedBanner = MutableStateFlow<String?>(null)
    val customPresetSavedBanner: StateFlow<String?> = _customPresetSavedBanner.asStateFlow()

    val telemetry: StateFlow<AudioTelemetry> = combine(
        hardwareEffectManager.visualizerBands,
        hardwareEffectManager.visualizerPeakHold,
        hardwareEffectManager.visualizerPeakDb,
        hardwareEffectManager.connectionStatus,
        hardwareEffectManager.standbyHint,
        hardwareEffectManager.activeEngineLabel,
        _dspState
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val visBands = arr[0] as List<Float>
        @Suppress("UNCHECKED_CAST")
        val visPeakHold = arr[1] as List<Float>
        val visPeakDb = arr[2] as Float
        val connStatus = arr[3] as DspConnectionStatus
        val standbyHint = arr[4] as String?
        val hwLabel = arr[5] as String
        val state = arr[6] as DspState

        val peak = visPeakDb.coerceIn(-60f, 0f)
        AudioTelemetry(
            spectrumBands = visBands,
            peakHoldBands = visPeakHold,
            peakDb = peak,
            rmsDb = (peak - 6f).coerceIn(-60f, 0f),
            isClipping = peak >= -0.35f,
            gainReductionDb = 0f,
            sampleRateHz = if (state.hiResResampling) 96000 else 48000,
            bitDepth = if (state.hiResResampling) 24 else 16,
            dspBackendLabel = hwLabel,
            connectionStatus = connStatus,
            standbyHint = standbyHint
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = AudioTelemetry()
    )

    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            val savedState = prefsRepo.dspStateFlow.first()
            _dspState.value = savedState
            hardwareEffectManager.attachToGlobalMix(savedState)

            val lastInput = prefsRepo.lastYoutubeInputFlow.first()
            if (lastInput.isNotBlank()) {
                _youtubeInputText.value = lastInput
                YouTubePlayerUtils.extractYouTubeVideoId(lastInput)?.let { id ->
                    _activeYouTubeVideoId.value = id
                }
            }
        }
        refreshOutputDevices()
    }

    fun refreshOutputDevices() {
        _outputDevices.value = hardwareEffectManager.getAvailableOutputDevices()
    }

    fun retryGlobalMixAttachment() {
        hardwareEffectManager.attachToGlobalMix(_dspState.value)
    }

    fun requestShowVisualizerPermissionDialog() {
        _showVisualizerPermissionDialog.value = true
    }

    fun dismissVisualizerPermissionDialog() {
        _showVisualizerPermissionDialog.value = false
    }

    fun openStandbyHelpDialog() {
        _showStandbyHelpDialog.value = true
    }

    fun dismissStandbyHelpDialog() {
        _showStandbyHelpDialog.value = false
    }

    fun onRecordAudioPermissionResult(granted: Boolean) {
        _hasRecordAudioPermission.value = granted
        _showVisualizerPermissionDialog.value = false
        if (granted) {
            hardwareEffectManager.attachVisualizerGlobal()
        }
    }

    fun selectTab(tab: DspTab) {
        _selectedTab.value = tab
    }

    fun togglePanelVisibility() {
        _isPanelVisible.value = !_isPanelVisible.value
    }

    fun toggleSearchBar() {
        _isSearchBarOpen.value = !_isSearchBarOpen.value
    }

    fun closeSearchBar() {
        _isSearchBarOpen.value = false
    }

    fun updateYoutubeInputText(text: String) {
        _youtubeInputText.value = text
    }

    fun submitYoutubeLink(raw: String = _youtubeInputText.value) {
        val videoId = YouTubePlayerUtils.extractYouTubeVideoId(raw)
        if (videoId == null) {
            _youtubeErrorMessage.value = "Link YouTube tidak valid. Gunakan format youtu.be/, youtube.com/watch?v=, shorts/, atau live/."
            return
        }

        _youtubeErrorMessage.value = null
        _activeYouTubeVideoId.value = videoId
        _isSearchBarOpen.value = false

        viewModelScope.launch {
            prefsRepo.saveLastYoutubeInput(raw.trim())
        }
    }

    private fun updateDsp(transform: (DspState) -> DspState) {
        val updated = transform(_dspState.value)
        _dspState.value = updated
        hardwareEffectManager.applyDspState(updated)
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(250L)
            prefsRepo.saveDspState(updated)
        }
    }

    fun toggleBypass() = updateDsp { it.copy(isBypassed = !it.isBypassed) }

    fun setSubBassBoost(db: Float) = updateDsp { it.copy(subBassBoostDb = db.coerceIn(0f, 12f)) }
    fun setSubHarmonicSynth(amount: Float) = updateDsp { it.copy(subHarmonicSynth = amount.coerceIn(0f, 1f)) }
    fun setLowPassCrossover(hz: Float) = updateDsp { it.copy(lowPassCrossoverHz = hz.coerceIn(50f, 200f)) }
    fun setPunchBass(db: Float) = updateDsp { it.copy(punchBassDb = db.coerceIn(-6f, 12f)) }
    fun setVocalTrebleClarity(db: Float) = updateDsp { it.copy(vocalTrebleClarityDb = db.coerceIn(-6f, 12f)) }

    fun setEqBand(index: Int, db: Float) {
        if (index !in 0..9) return
        updateDsp { state ->
            val mutable = state.eqBandsDb.toMutableList()
            mutable[index] = db.coerceIn(-12f, 12f)
            state.copy(eqBandsDb = mutable, activePreset = EqPreset.CUSTOM)
        }
    }

    fun applyEqPreset(preset: EqPreset) {
        if (preset == EqPreset.CUSTOM) {
            viewModelScope.launch {
                val customBands = prefsRepo.loadCustomPresetBands()
                updateDsp { it.copy(eqBandsDb = customBands, activePreset = EqPreset.CUSTOM) }
            }
        } else {
            updateDsp { it.copy(eqBandsDb = preset.bandsDb, activePreset = preset) }
        }
    }

    fun saveCurrentAsCustomPreset() {
        val currentBands = _dspState.value.eqBandsDb
        viewModelScope.launch {
            prefsRepo.saveCustomPresetBands(currentBands)
            updateDsp { it.copy(activePreset = EqPreset.CUSTOM) }
            _customPresetSavedBanner.value = "Preset Custom tersimpan"
            delay(2200L)
            _customPresetSavedBanner.value = null
        }
    }

    fun setMultibandEnabled(enabled: Boolean) = updateDsp { it.copy(multibandEnabled = enabled) }
    fun setCompLow(db: Float) = updateDsp { it.copy(compLowDb = db.coerceIn(0f, 12f)) }
    fun setCompMid(db: Float) = updateDsp { it.copy(compMidDb = db.coerceIn(0f, 12f)) }
    fun setCompHigh(db: Float) = updateDsp { it.copy(compHighDb = db.coerceIn(0f, 12f)) }
    fun setLimiterCeiling(db: Float) = updateDsp { it.copy(limiterCeilingDb = db.coerceIn(-6f, -0.1f)) }
    fun setAutoGainEnabled(enabled: Boolean) = updateDsp { it.copy(autoGainEnabled = enabled) }

    fun setReverbAmount(amount: Float) = updateDsp { it.copy(reverbAmount = amount.coerceIn(0f, 1f)) }
    fun setReverbMode(mode: ReverbMode) = updateDsp { it.copy(reverbMode = mode) }
    fun setStereoWidth(width: Float) = updateDsp { it.copy(stereoWidth = width.coerceIn(0.5f, 2.0f)) }
    fun setCrossfeedAmount(amount: Float) = updateDsp { it.copy(crossfeedAmount = amount.coerceIn(0f, 1f)) }

    fun setDelayLeftMs(ms: Float) = updateDsp { it.copy(delayLeftMs = ms.coerceIn(0f, 20f)) }
    fun setDelayRightMs(ms: Float) = updateDsp { it.copy(delayRightMs = ms.coerceIn(0f, 20f)) }
    fun togglePhaseFlipLeft() = updateDsp { it.copy(phaseFlipLeft = !it.phaseFlipLeft) }
    fun togglePhaseFlipRight() = updateDsp { it.copy(phaseFlipRight = !it.phaseFlipRight) }
    fun setPitchSemitones(semi: Float) = updateDsp { it.copy(pitchSemitones = semi.coerceIn(-12f, 12f)) }
    fun setTempoMultiplier(tempo: Float) = updateDsp { it.copy(tempoMultiplier = tempo.coerceIn(0.5f, 2.0f)) }

    fun setOutputRoute(route: OutputRoute) {
        updateDsp { it.copy(outputRoute = route) }
        refreshOutputDevices()
    }

    override fun onCleared() {
        super.onCleared()
        hardwareEffectManager.release()
    }
}
