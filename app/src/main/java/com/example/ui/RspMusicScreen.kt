package com.example.ui

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.DspConnectionStatus
import com.example.model.PlaybackSourceMode
import com.example.ui.components.DspControlTabs
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalMediaPlayerSurface
import com.example.ui.components.SpectrumAnalyzerHeader
import com.example.ui.components.YouTubeWebPlayer
import com.example.ui.theme.CrimsonClip
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.GlowingAmber
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.LuxuryGold
import com.example.ui.theme.StudioAbyss
import com.example.ui.theme.StudioCard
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
    val isSearchBarOpen by viewModel.isSearchBarOpen.collectAsStateWithLifecycle()
    val sourceMode by viewModel.sourceMode.collectAsStateWithLifecycle()
    val youtubeInput by viewModel.youtubeInputText.collectAsStateWithLifecycle()
    val youtubeVideoId by viewModel.activeYouTubeVideoId.collectAsStateWithLifecycle()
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
    val showPermissionDialog by viewModel.showVisualizerPermissionDialog.collectAsStateWithLifecycle()
    val showStandbyHelpDialog by viewModel.showStandbyHelpDialog.collectAsStateWithLifecycle()
    val customPresetBanner by viewModel.customPresetSavedBanner.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val localFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.openLocalMedia(it) }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        uri?.let { viewModel.exportCurrentLocalMedia(it) }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onRecordAudioPermissionResult(granted)
    }

    BackHandler(enabled = isSearchBarOpen) {
        viewModel.closeSearchBar()
    }

    // Friendly explanation dialog before requesting RECORD_AUDIO exclusively for internal FFT visuals
    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissVisualizerPermissionDialog,
            containerColor = StudioCard,
            titleContentColor = LuxuryGold,
            textContentColor = TextPrimary,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = LuxuryGold
                )
            },
            title = {
                Text(
                    text = "Izin Visualisasi Spektrum FFT",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = "RSPmusic membutuhkan izin audio sistem semata-mata untuk membaca data spektrum frekuensi (FFT) dari output suara internal agar 28 batang VU Meter emas bergerak real-time. Aplikasi TIDAK pernah merekam suara mikrofon luar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissVisualizerPermissionDialog()
                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LuxuryGold,
                        contentColor = StudioAbyss
                    )
                ) {
                    Text("Izinkan FFT")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissVisualizerPermissionDialog) {
                    Text("Nanti", color = TextSecondary)
                }
            }
        )
    }

    // Helpful guidance dialog if DSP is in STANDBY due to OEM audio enhancements
    if (showStandbyHelpDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissStandbyHelpDialog,
            containerColor = StudioCard,
            titleContentColor = GlowingAmber,
            textContentColor = TextPrimary,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = GlowingAmber
                )
            },
            title = {
                Text(
                    text = "Status Mesin Suara: ${telemetry.connectionStatus.badgeText}",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = telemetry.standbyHint
                        ?: "Jika efek EQ atau Sub-Bass kurang terasa pada perangkat tertentu, nonaktifkan Dolby Atmos, SoundAlive, atau Mi Sound Enhancer di Pengaturan Suara HP lalu ketuk Hubungkan Ulang.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.retryGlobalMixAttachment()
                        viewModel.dismissStandbyHelpDialog()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LuxuryGold,
                        contentColor = StudioAbyss
                    )
                ) {
                    Text("Hubungkan Ulang")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissStandbyHelpDialog) {
                    Text("Tutup", color = TextSecondary)
                }
            }
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = StudioAbyss
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscape = maxWidth > maxHeight || maxWidth >= 700.dp

            if (isLandscape) {
                // LANDSCAPE: Fullscreen video background + top overlay header + floating right DSP panel
                Box(modifier = Modifier.fillMaxSize()) {
                    if (sourceMode == PlaybackSourceMode.YOUTUBE) {
                        YouTubeWebPlayer(
                            videoId = youtubeVideoId,
                            errorMessage = youtubeError,
                            onOpenSearchClicked = viewModel::toggleSearchBar,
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

                    // Overlay Minimalist Header + Collapsible Search
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(StudioAbyss.copy(alpha = 0.85f), Color.Transparent)
                                )
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        MinimalistTopHeader(
                            connectionStatus = telemetry.connectionStatus,
                            isSearchOpen = isSearchBarOpen,
                            onStatusPillClick = viewModel::openStandbyHelpDialog,
                            onSearchIconClick = viewModel::toggleSearchBar
                        )
                        CollapsibleYoutubeUrlBar(
                            visible = isSearchBarOpen,
                            inputText = youtubeInput,
                            onInputChange = viewModel::updateYoutubeInputText,
                            onPasteClick = {
                                pasteFromClipboard(context)?.let { pasted ->
                                    viewModel.updateYoutubeInputText(pasted)
                                    viewModel.submitYoutubeLink(pasted)
                                }
                            },
                            onSubmit = {
                                focusManager.clearFocus()
                                viewModel.submitYoutubeLink()
                            }
                        )
                    }

                    // Right Floating Translucent DSP Panel + Hide/Show Arrow
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(top = 56.dp, bottom = 10.dp, end = 10.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FloatingPanelToggleArrow(
                                isPanelVisible = isPanelVisible,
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
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    DspConsoleBody(
                                        dspState = dspState,
                                        selectedTab = selectedTab,
                                        telemetry = telemetry,
                                        hasRecordAudioPermission = hasRecordAudioPermission,
                                        outputDevices = outputDevices,
                                        exportStatus = exportStatus,
                                        hasLocalMediaLoaded = localMediaItem != null,
                                        customPresetBanner = customPresetBanner,
                                        viewModel = viewModel,
                                        onRequestVisualizerPermission = viewModel::requestShowVisualizerPermissionDialog,
                                        onPickLocalMedia = {
                                            localFileLauncher.launch(arrayOf("audio/*", "video/*"))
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
            } else {
                // PORTRAIT: Minimalist Header -> Clean 16:9 Video Stage -> 28-Band RTA + 4-Tab DSP Panel
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MinimalistTopHeader(
                        connectionStatus = telemetry.connectionStatus,
                        isSearchOpen = isSearchBarOpen,
                        onStatusPillClick = viewModel::openStandbyHelpDialog,
                        onSearchIconClick = viewModel::toggleSearchBar
                    )

                    CollapsibleYoutubeUrlBar(
                        visible = isSearchBarOpen,
                        inputText = youtubeInput,
                        onInputChange = viewModel::updateYoutubeInputText,
                        onPasteClick = {
                            pasteFromClipboard(context)?.let { pasted ->
                                viewModel.updateYoutubeInputText(pasted)
                                viewModel.submitYoutubeLink(pasted)
                            }
                        },
                        onSubmit = {
                            focusManager.clearFocus()
                            viewModel.submitYoutubeLink()
                        }
                    )

                    // 16:9 Rounded Container with Soft Gold Glow
                    val stageModifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                    if (sourceMode == PlaybackSourceMode.YOUTUBE) {
                        YouTubeWebPlayer(
                            videoId = youtubeVideoId,
                            errorMessage = youtubeError,
                            onOpenSearchClicked = viewModel::toggleSearchBar,
                            modifier = stageModifier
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
                            modifier = stageModifier
                        )
                    }

                    // DSP Panel (28-band RTA + 4 clean tabs)
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        DspConsoleBody(
                            dspState = dspState,
                            selectedTab = selectedTab,
                            telemetry = telemetry,
                            hasRecordAudioPermission = hasRecordAudioPermission,
                            outputDevices = outputDevices,
                            exportStatus = exportStatus,
                            hasLocalMediaLoaded = localMediaItem != null,
                            customPresetBanner = customPresetBanner,
                            viewModel = viewModel,
                            onRequestVisualizerPermission = viewModel::requestShowVisualizerPermissionDialog,
                            onPickLocalMedia = {
                                localFileLauncher.launch(arrayOf("audio/*", "video/*"))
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

@Composable
private fun MinimalistTopHeader(
    connectionStatus: DspConnectionStatus,
    isSearchOpen: Boolean,
    onStatusPillClick: () -> Unit,
    onSearchIconClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Minimalist "RSPmusic" Logo
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "RSP",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = LuxuryGold
            )
            Text(
                text = "music",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Normal,
                color = TextPrimary
            )
        }

        // Center: "DSP ON • 24-BIT" (gold/green) or "DSP STANDBY" pill
        val (pillBg, pillBorder, dotColor, textColor) = when (connectionStatus) {
            DspConnectionStatus.ACTIVE_24BIT -> listOf(
                LuxuryGold.copy(alpha = 0.16f),
                LuxuryGold.copy(alpha = 0.72f),
                EmeraldActive,
                LuxuryGold
            )
            DspConnectionStatus.STANDBY -> listOf(
                GlowingAmber.copy(alpha = 0.14f),
                CrimsonClip.copy(alpha = 0.55f),
                GlowingAmber,
                GlowingAmber
            )
            DspConnectionStatus.BYPASSED -> listOf(
                StudioCard,
                GoldBorder,
                TextMuted,
                TextMuted
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(pillBg)
                .border(1.dp, pillBorder, RoundedCornerShape(50))
                .clickable(onClick = onStatusPillClick)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("dsp_status_pill")
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = connectionStatus.badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = textColor
            )
        }

        // Right: Magnifying Glass Search Icon Button
        IconButton(
            onClick = onSearchIconClick,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(StudioCard)
                .border(1.dp, if (isSearchOpen) LuxuryGold else GoldBorder, CircleShape)
                .testTag("header_search_icon_button")
        ) {
            Icon(
                imageVector = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = if (isSearchOpen) "Tutup pencarian YouTube" else "Buka input URL YouTube",
                tint = LuxuryGold
            )
        }
    }
}

@Composable
private fun CollapsibleYoutubeUrlBar(
    visible: Boolean,
    inputText: String,
    onInputChange: (String) -> Unit,
    onPasteClick: () -> Unit,
    onSubmit: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(StudioCard)
                .border(1.dp, LuxuryGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = "Tempel link youtu.be / watch?v= / shorts/...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                    cursorBrush = SolidColor(LuxuryGold),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("youtube_url_input")
                )
            }

            // Automatic Clipboard "Paste Link" Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LuxuryGold.copy(alpha = 0.16f))
                    .border(1.dp, GoldBorder, RoundedCornerShape(10.dp))
                    .clickable(onClick = onPasteClick)
                    .padding(horizontal = 8.dp)
                    .testTag("paste_link_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentPaste,
                    contentDescription = "Paste Link dari Clipboard",
                    tint = GlowingAmber,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Paste Link",
                    style = MaterialTheme.typography.labelSmall,
                    color = GlowingAmber
                )
            }

            FilledIconButton(
                onClick = onSubmit,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("youtube_play_button"),
                shape = RoundedCornerShape(10.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = LuxuryGold,
                    contentColor = StudioAbyss
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Putar Video YouTube",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DspConsoleBody(
    dspState: com.example.model.DspState,
    selectedTab: com.example.model.DspTab,
    telemetry: com.example.model.AudioTelemetry,
    hasRecordAudioPermission: Boolean,
    outputDevices: List<com.example.model.AudioOutputDeviceInfo>,
    exportStatus: com.example.model.ExportStatus,
    hasLocalMediaLoaded: Boolean,
    customPresetBanner: String?,
    viewModel: RspMusicViewModel,
    onRequestVisualizerPermission: () -> Unit,
    onPickLocalMedia: () -> Unit,
    onTriggerExport: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
    ) {
        SpectrumAnalyzerHeader(
            telemetry = telemetry,
            isBypassed = dspState.isBypassed,
            hasRecordAudioPermission = hasRecordAudioPermission,
            onRequestVisualizerPermission = onRequestVisualizerPermission
        )
        Spacer(modifier = Modifier.height(8.dp))
        DspControlTabs(
            dspState = dspState,
            selectedTab = selectedTab,
            telemetry = telemetry,
            outputDevices = outputDevices,
            exportStatus = exportStatus,
            hasLocalMediaLoaded = hasLocalMediaLoaded,
            customPresetBanner = customPresetBanner,
            viewModel = viewModel,
            onPickLocalMedia = onPickLocalMedia,
            onTriggerExport = onTriggerExport,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FloatingPanelToggleArrow(
    isPanelVisible: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(StudioCard.copy(alpha = 0.88f))
            .border(1.dp, LuxuryGold.copy(alpha = 0.65f), CircleShape)
            .clickable(onClick = onClick)
            .testTag("toggle_dsp_panel_button"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPanelVisible) Icons.AutoMirrored.Rounded.KeyboardArrowRight else Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = if (isPanelVisible) "Sembunyikan panel DSP" else "Tampilkan panel DSP",
            tint = LuxuryGold,
            modifier = Modifier.size(26.dp)
        )
    }
}

private fun pasteFromClipboard(context: Context): String? {
    return try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip
        if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
    } catch (_: Throwable) {
        null
    }
}
