package com.example.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.PlaybackSourceMode
import com.example.ui.components.DspControlTabs
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalMediaPlayerSurface
import com.example.ui.components.SpectrumAnalyzerHeader
import com.example.ui.components.YouTubeWebPlayer
import com.example.ui.theme.AmberTube
import com.example.ui.theme.CyanPrecision
import com.example.ui.theme.StudioAbyss
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.RspMusicViewModel

@Composable
fun RspMusicScreen(
    viewModel: RspMusicViewModel,
    modifier: Modifier = Modifier
) {
    val dspState by viewModel.dspState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isPanelVisible by viewModel.isPanelVisible.collectAsStateWithLifecycle()
    val sourceMode by viewModel.sourceMode.collectAsStateWithLifecycle()
    val youtubeInput by viewModel.youtubeInputText.collectAsStateWithLifecycle()
    val youtubeVideoId by viewModel.activeYouTubeVideoId.collectAsStateWithLifecycle()
    val youtubeSearchUrl by viewModel.activeYouTubeSearchUrl.collectAsStateWithLifecycle()
    val youtubeTitle by viewModel.youtubeVideoTitle.collectAsStateWithLifecycle()
    val youtubeError by viewModel.youtubeErrorMessage.collectAsStateWithLifecycle()
    val localMediaItem by viewModel.localMediaItem.collectAsStateWithLifecycle()
    val isLocalPlaying by viewModel.isLocalPlaying.collectAsStateWithLifecycle()
    val localPosMs by viewModel.localPositionMs.collectAsStateWithLifecycle()
    val localDurMs by viewModel.localDurationMs.collectAsStateWithLifecycle()
    val localError by viewModel.localPlayerError.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val outputDevices by viewModel.outputDevices.collectAsStateWithLifecycle()
    val exportStatus by viewModel.exportStatus.collectAsStateWithLifecycle()
    val hasRecordAudioPermission by viewModel.hasRecordAudioPermission.collectAsStateWithLifecycle()
    val customPresetBanner by viewModel.customPresetSavedBanner.collectAsStateWithLifecycle()

    val focusManager = LocalFocusManager.current

    // Zero-permission Storage Access Framework picker for FLAC, WAV, MP3, MP4
    val localFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.openLocalMedia(it) }
    }

    // Export 24-bit WAV destination picker
    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        uri?.let { viewModel.exportCurrentLocalMedia(it) }
    }

    // Safe runtime RECORD_AUDIO permission request exclusively for Visualizer FFT reading
    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onRecordAudioPermissionResult(granted)
    }

    BackHandler(enabled = isPanelVisible && (youtubeVideoId != null || localMediaItem != null)) {
        viewModel.setPanelVisibility(false)
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = StudioAbyss
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscapeOrWide = maxWidth > maxHeight || maxWidth >= 700.dp
            val availableHeight = maxHeight

            // 1. Primary Fullscreen Media Stage (YouTube or Local Media3)
            Box(modifier = Modifier.fillMaxSize()) {
                if (sourceMode == PlaybackSourceMode.YOUTUBE) {
                    YouTubeWebPlayer(
                        videoId = youtubeVideoId,
                        searchUrl = youtubeSearchUrl,
                        tempoMultiplier = dspState.tempoMultiplier,
                        isBypassed = dspState.isBypassed,
                        errorMessage = youtubeError,
                        onVideoPickedFromSearch = viewModel::onYouTubeVideoSelectedFromBrowser,
                        onTitleUpdated = viewModel::onYouTubeTitleUpdated,
                        onPlaybackStateChanged = viewModel::onYouTubePlaybackStateChanged,
                        onPlayerError = viewModel::onYouTubeError,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LocalMediaPlayerSurface(
                        exoPlayer = viewModel.getExoPlayer(),
                        mediaItem = localMediaItem,
                        isPlaying = isLocalPlaying,
                        positionMs = localPosMs,
                        durationMs = localDurMs,
                        telemetry = telemetry,
                        playerError = localError,
                        onTogglePlayPause = viewModel::toggleLocalPlayPause,
                        onSeekTo = viewModel::seekLocalTo,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 2. Top Minimalist Branding ("RSPmusic") + Clean URL/Search & Local File Bar (NO mic input)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                StudioAbyss.copy(alpha = 0.88f),
                                StudioAbyss.copy(alpha = 0.45f),
                                Color.Transparent
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Minimalist RSPmusic Corner Brand
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioSurface.copy(alpha = 0.72f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "RSP",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CyanPrecision
                        )
                        Text(
                            text = "music",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Normal,
                            color = TextPrimary
                        )
                    }

                    // Clean YouTube URL / Search Field (No microphone icon/channel)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioSurface.copy(alpha = 0.78f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search or paste YouTube URL",
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (youtubeInput.isEmpty()) {
                                Text(
                                    text = "Paste YouTube URL or search...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = youtubeInput,
                                onValueChange = viewModel::updateYoutubeInputText,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                                cursorBrush = SolidColor(CyanPrecision),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        viewModel.submitYoutubeQueryOrUrl()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("youtube_url_input")
                            )
                        }
                        FilledIconButton(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.submitYoutubeQueryOrUrl()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("youtube_play_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = CyanPrecision.copy(alpha = 0.22f),
                                contentColor = CyanPrecision
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Load YouTube",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Local Hi-Res File Picker Button (FLAC, WAV, MP3, MP4)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(AmberTube.copy(alpha = 0.16f))
                            .border(1.dp, AmberTube.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable {
                                localFileLauncher.launch(arrayOf("audio/*", "video/*"))
                            }
                            .padding(horizontal = 12.dp)
                            .testTag("open_local_media_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Open Local FLAC/WAV/MP3/MP4",
                            tint = AmberTube,
                            modifier = Modifier.size(18.dp)
                        )
                        if (isLandscapeOrWide) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Local Hi-Res",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberTube
                            )
                        }
                    }
                }

                // Active track/video title pill when playing
                val nowPlayingTitle = when (sourceMode) {
                    PlaybackSourceMode.YOUTUBE -> youtubeTitle
                    PlaybackSourceMode.LOCAL_MEDIA -> localMediaItem?.title
                }
                if (!nowPlayingTitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = nowPlayingTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // 3. Adaptive DSP Control Panel (Right in Landscape, Bottom in Portrait) + Floating Toggle Arrow
            if (isLandscapeOrWide) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = 64.dp, bottom = 10.dp, end = 10.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Floating Hide/Show Arrow on left edge of Landscape DSP panel
                        FloatingPanelToggleArrow(
                            isPanelVisible = isPanelVisible,
                            isLandscape = true,
                            onClick = viewModel::togglePanelVisibility
                        )

                        AnimatedVisibility(
                            visible = isPanelVisible,
                            enter = slideInHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                initialOffsetX = { it }
                            ) + fadeIn(),
                            exit = slideOutHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                targetOffsetX = { it }
                            ) + fadeOut()
                        ) {
                            GlassCard(
                                modifier = Modifier
                                    .width(410.dp)
                                    .fillMaxHeight()
                                    .padding(start = 6.dp),
                                shape = RoundedCornerShape(22.dp)
                            ) {
                                DspPanelContent(
                                    dspState = dspState,
                                    selectedTab = selectedTab,
                                    telemetry = telemetry,
                                    sourceMode = sourceMode,
                                    hasRecordAudioPermission = hasRecordAudioPermission,
                                    outputDevices = outputDevices,
                                    exportStatus = exportStatus,
                                    hasLocalMediaLoaded = localMediaItem != null,
                                    customPresetBanner = customPresetBanner,
                                    viewModel = viewModel,
                                    onRequestVisualizerPermission = {
                                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onTriggerExport = {
                                        val baseName = localMediaItem?.title?.substringBeforeLast('.') ?: "RSPmusic_Master"
                                        exportFileLauncher.launch("${baseName}_RSP_24bit.wav")
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Portrait Mode: Bottom DSP Panel with Floating Arrow on Top Edge
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FloatingPanelToggleArrow(
                        isPanelVisible = isPanelVisible,
                        isLandscape = false,
                        onClick = viewModel::togglePanelVisibility
                    )

                    AnimatedVisibility(
                        visible = isPanelVisible,
                        enter = slideInVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            initialOffsetY = { it }
                        ) + fadeIn(),
                        exit = slideOutVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            targetOffsetY = { it }
                        ) + fadeOut()
                    ) {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(availableHeight * 0.56f)
                                .padding(top = 6.dp),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            DspPanelContent(
                                dspState = dspState,
                                selectedTab = selectedTab,
                                telemetry = telemetry,
                                sourceMode = sourceMode,
                                hasRecordAudioPermission = hasRecordAudioPermission,
                                outputDevices = outputDevices,
                                exportStatus = exportStatus,
                                hasLocalMediaLoaded = localMediaItem != null,
                                customPresetBanner = customPresetBanner,
                                viewModel = viewModel,
                                onRequestVisualizerPermission = {
                                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onTriggerExport = {
                                    val baseName = localMediaItem?.title?.substringBeforeLast('.') ?: "RSPmusic_Master"
                                    exportFileLauncher.launch("${baseName}_RSP_24bit.wav")
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DspPanelContent(
    dspState: com.example.model.DspState,
    selectedTab: com.example.model.DspTab,
    telemetry: com.example.model.AudioTelemetry,
    sourceMode: PlaybackSourceMode,
    hasRecordAudioPermission: Boolean,
    outputDevices: List<com.example.model.AudioOutputDeviceInfo>,
    exportStatus: com.example.model.ExportStatus,
    hasLocalMediaLoaded: Boolean,
    customPresetBanner: String?,
    viewModel: RspMusicViewModel,
    onRequestVisualizerPermission: () -> Unit,
    onTriggerExport: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        SpectrumAnalyzerHeader(
            telemetry = telemetry,
            isBypassed = dspState.isBypassed,
            sourceMode = sourceMode,
            hasRecordAudioPermission = hasRecordAudioPermission,
            onToggleBypass = viewModel::toggleBypass,
            onRequestVisualizerPermission = onRequestVisualizerPermission
        )
        Spacer(modifier = Modifier.height(10.dp))
        DspControlTabs(
            dspState = dspState,
            selectedTab = selectedTab,
            telemetry = telemetry,
            outputDevices = outputDevices,
            exportStatus = exportStatus,
            hasLocalMediaLoaded = hasLocalMediaLoaded,
            customPresetBanner = customPresetBanner,
            viewModel = viewModel,
            onTriggerExport = onTriggerExport,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FloatingPanelToggleArrow(
    isPanelVisible: Boolean,
    isLandscape: Boolean,
    onClick: () -> Unit
) {
    val icon = when {
        isLandscape && isPanelVisible -> Icons.AutoMirrored.Rounded.KeyboardArrowRight
        isLandscape && !isPanelVisible -> Icons.AutoMirrored.Rounded.KeyboardArrowLeft
        !isLandscape && isPanelVisible -> Icons.Rounded.KeyboardArrowDown
        else -> Icons.Rounded.KeyboardArrowUp
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(StudioSurface.copy(alpha = 0.85f))
            .border(1.dp, CyanPrecision.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick)
            .testTag("toggle_dsp_panel_button"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (isPanelVisible) "Hide DSP panel" else "Show DSP panel",
            tint = CyanPrecision,
            modifier = Modifier.size(26.dp)
        )
    }
}
