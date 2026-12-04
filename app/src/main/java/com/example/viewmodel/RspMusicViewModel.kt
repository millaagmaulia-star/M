package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.audio.AudioExportEngine
import com.example.audio.DspAudioProcessor
import com.example.audio.HardwareAudioEffectManager
import com.example.data.DspPreferencesRepository
import com.example.model.AudioOutputDeviceInfo
import com.example.model.AudioTelemetry
import com.example.model.DspState
import com.example.model.DspTab
import com.example.model.EqPreset
import com.example.model.ExportStatus
import com.example.model.LocalMediaItem
import com.example.model.OutputRoute
import com.example.model.PlaybackSourceMode
import com.example.model.ReverbMode
import com.example.player.LocalMediaController
import com.example.player.YouTubePlayerUtils
import com.example.player.YouTubeTarget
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

@OptIn(UnstableApi::class)
class RspMusicViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = DspPreferencesRepository(application)
    private val dspAudioProcessor = DspAudioProcessor()
    private val hardwareEffectManager = HardwareAudioEffectManager(application)
    private val localMediaController = LocalMediaController(
        context = application,
        dspAudioProcessor = dspAudioProcessor,
        hardwareEffectManager = hardwareEffectManager
    )
    private val exportEngine = AudioExportEngine(application)

    private val _dspState = MutableStateFlow(DspState())
    val dspState: StateFlow<DspState> = _dspState.asStateFlow()

    private val _selectedTab = MutableStateFlow(DspTab.SUB_BASS)
    val selectedTab: StateFlow<DspTab> = _selectedTab.asStateFlow()

    private val _isPanelVisible = MutableStateFlow(true)
    val isPanelVisible: StateFlow<Boolean> = _isPanelVisible.asStateFlow()

    private val _sourceMode = MutableStateFlow(PlaybackSourceMode.YOUTUBE)
    val sourceMode: StateFlow<PlaybackSourceMode> = _sourceMode.asStateFlow()

    private val _youtubeInputText = MutableStateFlow("")
    val youtubeInputText: StateFlow<String> = _youtubeInputText.asStateFlow()

    private val _activeYouTubeVideoId = MutableStateFlow<String?>(null)
    val activeYouTubeVideoId: StateFlow<String?> = _activeYouTubeVideoId.asStateFlow()

    private val _activeYouTubeSearchUrl = MutableStateFlow<String?>(null)
    val activeYouTubeSearchUrl: StateFlow<String?> = _activeYouTubeSearchUrl.asStateFlow()

    private val _youtubeVideoTitle = MutableStateFlow<String?>(null)
    val youtubeVideoTitle: StateFlow<String?> = _youtubeVideoTitle.asStateFlow()

    private val _youtubeIsPlaying = MutableStateFlow(false)
    val youtubeIsPlaying: StateFlow<Boolean> = _youtubeIsPlaying.asStateFlow()

    private val _youtubeErrorMessage = MutableStateFlow<String?>(null)
    val youtubeErrorMessage: StateFlow<String?> = _youtubeErrorMessage.asStateFlow()

    private val _localMediaItem = MutableStateFlow<LocalMediaItem?>(null)
    val localMediaItem: StateFlow<LocalMediaItem?> = _localMediaItem.asStateFlow()

    private val _outputDevices = MutableStateFlow<List<AudioOutputDeviceInfo>>(emptyList())
    val outputDevices: StateFlow<List<AudioOutputDeviceInfo>> = _outputDevices.asStateFlow()

    private val _exportStatus = MutableStateFlow<ExportStatus>(ExportStatus.Idle)
    val exportStatus: StateFlow<ExportStatus> = _exportStatus.asStateFlow()

    private val _hasRecordAudioPermission = MutableStateFlow(
        ContextCompat.checkSelfPermission(
            application,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    )
    val hasRecordAudioPermission: StateFlow<Boolean> = _hasRecordAudioPermission.asStateFlow()

    private val _customPresetSavedBanner = MutableStateFlow<String?>(null)
    val customPresetSavedBanner: StateFlow<String?> = _customPresetSavedBanner.asStateFlow()

    val isLocalPlaying: StateFlow<Boolean> = localMediaController.isPlaying
    val localPositionMs: StateFlow<Long> = localMediaController.positionMs
    val localDurationMs: StateFlow<Long> = localMediaController.durationMs
    val localPlayerError: StateFlow<String?> = localMediaController.playerError

    val telemetry: StateFlow<AudioTelemetry> = combine(
        _sourceMode,
        dspAudioProcessor.telemetry,
        hardwareEffectManager.visualizerBands,
        hardwareEffectManager.visualizerPeakDb,
        hardwareEffectManager.activeEngineLabel,
        _dspState
    ) { arr ->
        val mode = arr[0] as PlaybackSourceMode
        val processorTelemetry = arr[1] as AudioTelemetry
        @Suppress("UNCHECKED_CAST")
        val visBands = arr[2] as List<Float>
        val visPeakDb = arr[3] as Float
        val hwLabel = arr[4] as String
        val state = arr[5] as DspState

        if (mode == PlaybackSourceMode.LOCAL_MEDIA) {
            processorTelemetry.copy(
                sampleRateHz = if (state.hiResResampling) 96000 else processorTelemetry.sampleRateHz,
                bitDepth = if (state.hiResResampling) 24 else processorTelemetry.bitDepth,
                dspBackendLabel = if (state.isBypassed) "BYPASSED (Bit-Perfect)" else "${processorTelemetry.dspBackendLabel} + $hwLabel"
            )
        } else {
            val peak = visPeakDb.coerceIn(-60f, 0f)
            AudioTelemetry(
                spectrumBands = visBands,
                peakDb = peak,
                rmsDb = (peak - 6f).coerceIn(-60f, 0f),
                isClipping = peak >= -0.4f,
                gainReductionDb = 0f,
                sampleRateHz = if (state.hiResResampling) 96000 else 48000,
                bitDepth = if (state.hiResResampling) 24 else 16,
                dspBackendLabel = if (state.isBypassed) "BYPASSED" else "WebAudio + $hwLabel"
            )
        }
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
            localMediaController.applyDspState(savedState)
            val lastInput = prefsRepo.lastYoutubeInputFlow.first()
            if (lastInput.isNotBlank()) {
                _youtubeInputText.value = lastInput
            }
        }
        refreshOutputDevices()
    }

    fun getExoPlayer(): ExoPlayer = localMediaController.getOrCreatePlayer()

    fun refreshOutputDevices() {
        _outputDevices.value = hardwareEffectManager.getAvailableOutputDevices()
    }

    fun onRecordAudioPermissionResult(granted: Boolean) {
        _hasRecordAudioPermission.value = granted
        if (granted) {
            hardwareEffectManager.attachVisualizerIfPermitted()
        }
    }

    fun selectTab(tab: DspTab) {
        _selectedTab.value = tab
    }

    fun togglePanelVisibility() {
        _isPanelVisible.value = !_isPanelVisible.value
    }

    fun setPanelVisibility(visible: Boolean) {
        _isPanelVisible.value = visible
    }

    fun updateYoutubeInputText(text: String) {
        _youtubeInputText.value = text
    }

    fun submitYoutubeQueryOrUrl(raw: String = _youtubeInputText.value) {
        val target = YouTubePlayerUtils.parseInput(raw) ?: return
        _youtubeErrorMessage.value = null
        localMediaController.pause()
        _sourceMode.value = PlaybackSourceMode.YOUTUBE

        viewModelScope.launch {
            prefsRepo.saveLastYoutubeInput(raw.trim())
        }

        when (target) {
            is YouTubeTarget.VideoId -> {
                _activeYouTubeSearchUrl.value = null
                _activeYouTubeVideoId.value = target.id
            }
            is YouTubeTarget.SearchQuery -> {
                _activeYouTubeVideoId.value = null
                _activeYouTubeSearchUrl.value = YouTubePlayerUtils.buildSearchUrl(target.query)
            }
        }
    }

    fun onYouTubeVideoSelectedFromBrowser(videoId: String) {
        _activeYouTubeSearchUrl.value = null
        _activeYouTubeVideoId.value = videoId
        _youtubeErrorMessage.value = null
    }

    fun onYouTubeTitleUpdated(title: String) {
        _youtubeVideoTitle.value = title
    }

    fun onYouTubePlaybackStateChanged(ytState: Int) {
        // YT.PlayerState.PLAYING == 1
        _youtubeIsPlaying.value = (ytState == 1)
    }

    fun onYouTubeError(code: Int) {
        _youtubeErrorMessage.value = when (code) {
            2 -> "Invalid YouTube video ID."
            5 -> "HTML5 player error on this stream."
            100 -> "Video unavailable or private."
            101, 150, 153 -> "Video owner restricted embedded playback."
            else -> "YouTube playback error ($code)."
        }
    }

    fun openLocalMedia(uri: Uri) {
        val app = getApplication<Application>()
        try {
            app.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Throwable) {
        }

        val mime = app.contentResolver.getType(uri) ?: "audio/*"
        val title = queryDisplayName(uri) ?: "Local Hi-Res Track"
        val isVideo = mime.startsWith("video/") || title.endsWith(".mp4", ignoreCase = true)

        _activeYouTubeVideoId.value = null
        _activeYouTubeSearchUrl.value = null
        _youtubeIsPlaying.value = false
        _sourceMode.value = PlaybackSourceMode.LOCAL_MEDIA
        _localMediaItem.value = LocalMediaItem(
            uri = uri,
            title = title,
            mimeType = mime,
            isVideo = isVideo
        )
        localMediaController.loadAndPlay(uri)
    }

    fun toggleLocalPlayPause() {
        localMediaController.togglePlayPause()
    }

    fun seekLocalTo(positionMs: Long) {
        localMediaController.seekTo(positionMs)
    }

    // --- DSP State Mutations with Instant Audio Apply + Debounced DataStore Persist ---

    private fun updateDsp(transform: (DspState) -> DspState) {
        val updated = transform(_dspState.value)
        _dspState.value = updated
        localMediaController.applyDspState(updated)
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
            _customPresetSavedBanner.value = "Custom EQ preset saved"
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
        val device = hardwareEffectManager.findAudioDeviceForRoute(route)
        localMediaController.setPreferredAudioDevice(device)
        refreshOutputDevices()
    }

    fun setHiResResampling(enabled: Boolean) = updateDsp { it.copy(hiResResampling = enabled) }
    fun setDitheringEnabled(enabled: Boolean) = updateDsp { it.copy(ditheringEnabled = enabled) }

    fun exportCurrentLocalMedia(destinationUri: Uri) {
        val item = _localMediaItem.value ?: run {
            _exportStatus.value = ExportStatus.Error("Load a local audio/video file first to export.")
            return
        }
        viewModelScope.launch {
            _exportStatus.value = ExportStatus.Exporting(0.02f, "Starting Hi-Res DSP render...")
            val result = exportEngine.exportProcessedWav(
                sourceUri = item.uri,
                outputUri = destinationUri,
                dspState = _dspState.value
            ) { progress, label ->
                _exportStatus.value = ExportStatus.Exporting(progress, label)
            }
            _exportStatus.value = result.fold(
                onSuccess = { ExportStatus.Success(it) },
                onFailure = { ExportStatus.Error(it.localizedMessage ?: "Export failed") }
            )
        }
    }

    fun clearExportStatus() {
        _exportStatus.value = ExportStatus.Idle
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            getApplication<Application>().contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        localMediaController.release()
        hardwareEffectManager.release()
    }
}
