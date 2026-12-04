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
import com.example.ui.components.DspControlTabs
import com.example.ui.components.GlassCard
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
    val isSearchBarOpen by viewModel.isSearchBarOpen.collectAsStateWithLifecycle()
    val youtubeInput by viewModel.youtubeInputText.collectAsStateWithLifecycle()
    val isPanelVisible by viewModel.isPanelVisible.collectAsStateWithLifecycle()
    val showPermissionDialog by viewModel.showVisualizerPermissionDialog.collectAsStateWithLifecycle()
    val showStandbyHelpDialog by viewModel.showStandbyHelpDialog.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onRecordAudioPermissionResult(granted)
    }

    BackHandler(enabled = isSearchBarOpen) {
        viewModel.closeSearchBar()
    }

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

    if (showStandbyHelpDialog) {
        StandbyHelpDialogSection(viewModel = viewModel)
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = StudioAbyss
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscape = maxWidth > maxHeight || maxWidth >= 700.dp

            if (isLandscape) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Isolated YouTube WebView stage (never recomposes on DSP slider/telemetry updates)
                    IsolatedYouTubeStage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize()
                    )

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
                        HeaderBarSection(
                            viewModel = viewModel,
                            isSearchOpen = isSearchBarOpen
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
                                    DspConsoleBody(viewModel = viewModel)
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeaderBarSection(
                        viewModel = viewModel,
                        isSearchOpen = isSearchBarOpen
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

                    // Isolated 16:9 YouTube Player (immune to DSP slider/telemetry recompositions)
                    IsolatedYouTubeStage(
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        DspConsoleBody(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

/**
 * Isolated composable observing ONLY activeYouTubeVideoId & youtubeErrorMessage so DSP edits
 * or 30fps RTA meter updates never trigger WebView recomposition or reload.
 */
@Composable
private fun IsolatedYouTubeStage(
    viewModel: RspMusicViewModel,
    modifier: Modifier = Modifier
) {
    val videoId by viewModel.activeYouTubeVideoId.collectAsStateWithLifecycle()
    val errorMessage by viewModel.youtubeErrorMessage.collectAsStateWithLifecycle()

    YouTubeWebPlayer(
        videoId = videoId,
        errorMessage = errorMessage,
        modifier = modifier
    )
}

@Composable
private fun StandbyHelpDialogSection(viewModel: RspMusicViewModel) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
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

@Composable
private fun HeaderBarSection(
    viewModel: RspMusicViewModel,
    isSearchOpen: Boolean
) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    MinimalistTopHeader(
        connectionStatus = telemetry.connectionStatus,
        isSearchOpen = isSearchOpen,
        onStatusPillClick = viewModel::openStandbyHelpDialog,
        onSearchIconClick = viewModel::toggleSearchBar
    )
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
private fun DspConsoleBody(viewModel: RspMusicViewModel) {
    val dspState by viewModel.dspState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val hasRecordAudioPermission by viewModel.hasRecordAudioPermission.collectAsStateWithLifecycle()
    val outputDevices by viewModel.outputDevices.collectAsStateWithLifecycle()
    val customPresetBanner by viewModel.customPresetSavedBanner.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
    ) {
        SpectrumAnalyzerHeader(
            telemetry = telemetry,
            isBypassed = dspState.isBypassed,
            hasRecordAudioPermission = hasRecordAudioPermission,
            onRequestVisualizerPermission = viewModel::requestShowVisualizerPermissionDialog
        )
        Spacer(modifier = Modifier.height(8.dp))
        DspControlTabs(
            dspState = dspState,
            selectedTab = selectedTab,
            telemetry = telemetry,
            outputDevices = outputDevices,
            customPresetBanner = customPresetBanner,
            viewModel = viewModel,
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
