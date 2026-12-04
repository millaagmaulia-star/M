package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.AudioOutputDeviceInfo
import com.example.model.AudioTelemetry
import com.example.model.DspState
import com.example.model.DspTab
import com.example.model.EqPreset
import com.example.model.ExportStatus
import com.example.model.OutputRoute
import com.example.model.ReverbMode
import com.example.ui.theme.AmberTube
import com.example.ui.theme.CrimsonClip
import com.example.ui.theme.CyanPrecision
import com.example.ui.theme.EmeraldHeadroom
import com.example.ui.theme.StudioAbyss
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.RspMusicViewModel
import kotlinx.coroutines.launch

@Composable
fun DspControlTabs(
    dspState: DspState,
    selectedTab: DspTab,
    telemetry: AudioTelemetry,
    outputDevices: List<AudioOutputDeviceInfo>,
    exportStatus: ExportStatus,
    hasLocalMediaLoaded: Boolean,
    customPresetBanner: String?,
    viewModel: RspMusicViewModel,
    onTriggerExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = DspTab.entries
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(selectedTab)) { tabs.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedTab) {
        val target = tabs.indexOf(selectedTab)
        if (target != pagerState.currentPage) {
            pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        viewModel.selectTab(tabs[pagerState.currentPage])
    }

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = Color.Transparent,
            contentColor = CyanPrecision,
            edgePadding = 4.dp,
            divider = {},
            indicator = { tabPositions ->
                if (pagerState.currentPage < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                        height = 2.5.dp,
                        color = CyanPrecision
                    )
                }
            }
        ) {
            tabs.forEachIndexed { idx, tab ->
                val isSelected = pagerState.currentPage == idx
                Tab(
                    selected = isSelected,
                    onClick = {
                        coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                    },
                    modifier = Modifier.testTag("dsp_tab_${tab.name.lowercase()}"),
                    text = {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) CyanPrecision else TextSecondary
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            pageSpacing = 12.dp
        ) { page ->
            when (tabs[page]) {
                DspTab.SUB_BASS -> SubBassPrecisionTab(dspState, viewModel)
                DspTab.EQUALIZER -> InteractiveEqualizerTab(dspState, customPresetBanner, viewModel)
                DspTab.DYNAMICS -> DynamicsMultibandTab(dspState, telemetry, viewModel)
                DspTab.SPATIAL -> SpatialAcousticsTab(dspState, viewModel)
                DspTab.TIME_PITCH -> TimePhasePitchTab(dspState, viewModel)
                DspTab.OUTPUT_DAC -> OutputDacExportTab(
                    dspState = dspState,
                    outputDevices = outputDevices,
                    exportStatus = exportStatus,
                    hasLocalMediaLoaded = hasLocalMediaLoaded,
                    viewModel = viewModel,
                    onTriggerExport = onTriggerExport
                )
            }
        }
    }
}

@Composable
private fun SubBassPrecisionTab(
    state: DspState,
    viewModel: RspMusicViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RotaryKnob(
                    label = "Punch Bass",
                    value = state.punchBassDb,
                    valueRange = -6f..12f,
                    unitSuffix = "dB",
                    accentColor = AmberTube,
                    defaultValue = 1.5f,
                    onValueChange = viewModel::setPunchBass,
                    testTag = "knob_punch_bass"
                )
                RotaryKnob(
                    label = "Vocal & Treble Clarity",
                    value = state.vocalTrebleClarityDb,
                    valueRange = -6f..12f,
                    unitSuffix = "dB",
                    accentColor = CyanPrecision,
                    defaultValue = 2.2f,
                    onValueChange = viewModel::setVocalTrebleClarity,
                    testTag = "knob_vocal_clarity"
                )
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DspLabeledSlider(
                    title = "Sub-Bass Boost (20Hz - 80Hz)",
                    valueLabel = "+${String.format("%.1f", state.subBassBoostDb)} dB",
                    value = state.subBassBoostDb,
                    valueRange = 0f..12f,
                    accentColor = AmberTube,
                    onValueChange = viewModel::setSubBassBoost,
                    testTag = "slider_sub_bass_boost"
                )
                DspLabeledSlider(
                    title = "Sub-Harmonic Synthesizer",
                    valueLabel = "${(state.subHarmonicSynth * 100).toInt()}%",
                    value = state.subHarmonicSynth,
                    valueRange = 0f..1f,
                    accentColor = AmberTube,
                    onValueChange = viewModel::setSubHarmonicSynth,
                    testTag = "slider_sub_harmonic"
                )
                DspLabeledSlider(
                    title = "Low-Pass Crossover",
                    valueLabel = "${state.lowPassCrossoverHz.toInt()} Hz",
                    value = state.lowPassCrossoverHz,
                    valueRange = 50f..200f,
                    accentColor = CyanPrecision,
                    onValueChange = viewModel::setLowPassCrossover,
                    testTag = "slider_low_pass_crossover"
                )
            }
        }
    }
}

@Composable
private fun InteractiveEqualizerTab(
    state: DspState,
    customPresetBanner: String?,
    viewModel: RspMusicViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Quick Presets Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EqPreset.entries.forEach { preset ->
                val selected = state.activePreset == preset
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.applyEqPreset(preset) },
                    label = {
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanPrecision.copy(alpha = 0.22f),
                        selectedLabelColor = CyanPrecision,
                        containerColor = StudioSurfaceElevated.copy(alpha = 0.7f),
                        labelColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("preset_${preset.name.lowercase()}")
                )
            }
            OutlinedButton(
                onClick = viewModel::saveCurrentAsCustomPreset,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("save_custom_eq_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = "Save Custom EQ Preset",
                    modifier = Modifier.size(16.dp),
                    tint = AmberTube
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save", style = MaterialTheme.typography.labelMedium, color = AmberTube)
            }
        }

        if (customPresetBanner != null) {
            Text(
                text = customPresetBanner,
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldHeadroom
            )
        }

        // Interactive EQ Response Curve
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioAbyss.copy(alpha = 0.75f))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val midY = size.height / 2f
                        drawLine(
                            color = Color.White.copy(alpha = 0.16f),
                            start = Offset(0f, midY),
                            end = Offset(size.width, midY),
                            strokeWidth = 1.dp.toPx()
                        )
                        val bands = state.eqBandsDb
                        val stepX = size.width / (bands.size - 1).coerceAtLeast(1)
                        val points = bands.mapIndexed { i, db ->
                            val norm = (-db / 12f).coerceIn(-1f, 1f)
                            Offset(i * stepX, midY + norm * (size.height * 0.44f))
                        }
                        val curvePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 0 until points.size - 1) {
                                val p0 = points[i]
                                val p1 = points[i + 1]
                                val cx = (p0.x + p1.x) / 2f
                                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            }
                        }
                        val fillPath = Path().apply {
                            addPath(curvePath)
                            lineTo(points.last().x, midY)
                            lineTo(points.first().x, midY)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                listOf(CyanPrecision.copy(alpha = 0.28f), Color.Transparent)
                            )
                        )
                        drawPath(
                            path = curvePath,
                            color = CyanPrecision,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                        points.forEach { pt ->
                            drawCircle(color = AmberTube, radius = 3.5.dp.toPx(), center = pt)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 10 Touch-Draggable Vertical Faders
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DspState.EQ_LABELS.forEachIndexed { idx, freqLabel ->
                        val gain = state.eqBandsDb.getOrElse(idx) { 0f }
                        VerticalEqFader(
                            label = freqLabel,
                            gainDb = gain,
                            onGainChange = { viewModel.setEqBand(idx, it) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("eq_band_$idx")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalEqFader(
    label: String,
    gainDb: Float,
    onGainChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${if (gainDb >= 0) "+" else ""}${gainDb.toInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = if (kotlin.math.abs(gainDb) > 0.3f) CyanPrecision else TextMuted
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val h = size.height.coerceAtLeast(1)
                        val deltaDb = -(dragAmount / h.toFloat()) * 24f
                        onGainChange((gainDb + deltaDb).coerceIn(-12f, 12f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
                val cx = size.width / 2f
                val trackH = size.height
                drawLine(
                    color = Color.White.copy(alpha = 0.14f),
                    start = Offset(cx, 0f),
                    end = Offset(cx, trackH),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val norm = ((12f - gainDb) / 24f).coerceIn(0f, 1f)
                val thumbY = norm * trackH
                val midY = trackH / 2f
                drawLine(
                    color = CyanPrecision,
                    start = Offset(cx, midY),
                    end = Offset(cx, thumbY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = TextPrimary,
                    radius = 6.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
                drawCircle(
                    color = CyanPrecision,
                    radius = 3.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DynamicsMultibandTab(
    state: DspState,
    telemetry: AudioTelemetry,
    viewModel: RspMusicViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "3-Band Multi-Band Compressor",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Switch(
                        checked = state.multibandEnabled,
                        onCheckedChange = viewModel::setMultibandEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = StudioAbyss, checkedTrackColor = CyanPrecision),
                        modifier = Modifier.testTag("switch_multiband")
                    )
                }
                DspLabeledSlider(
                    title = "Low Band (<200 Hz)",
                    valueLabel = "+${String.format("%.1f", state.compLowDb)} dB",
                    value = state.compLowDb,
                    valueRange = 0f..12f,
                    accentColor = AmberTube,
                    onValueChange = viewModel::setCompLow,
                    testTag = "slider_comp_low"
                )
                DspLabeledSlider(
                    title = "Mid Band (200Hz - 3.5kHz)",
                    valueLabel = "+${String.format("%.1f", state.compMidDb)} dB",
                    value = state.compMidDb,
                    valueRange = 0f..12f,
                    accentColor = CyanPrecision,
                    onValueChange = viewModel::setCompMid,
                    testTag = "slider_comp_mid"
                )
                DspLabeledSlider(
                    title = "High Band (>3.5 kHz)",
                    valueLabel = "+${String.format("%.1f", state.compHighDb)} dB",
                    value = state.compHighDb,
                    valueRange = 0f..12f,
                    accentColor = EmeraldHeadroom,
                    onValueChange = viewModel::setCompHigh,
                    testTag = "slider_comp_high"
                )
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DspLabeledSlider(
                    title = "Anti-Clipping Limiter Ceiling",
                    valueLabel = "${String.format("%.1f", state.limiterCeilingDb)} dBFS",
                    value = state.limiterCeilingDb,
                    valueRange = -6f..-0.1f,
                    accentColor = CrimsonClip,
                    onValueChange = viewModel::setLimiterCeiling,
                    testTag = "slider_limiter"
                )
                Text(
                    text = "Gain Reduction: ${String.format("%.1f", telemetry.gainReductionDb)} dB",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberTube
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Gain / Loudness Normalizer",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Target -14 LUFS clean dynamic headroom",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Switch(
                        checked = state.autoGainEnabled,
                        onCheckedChange = viewModel::setAutoGainEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = StudioAbyss, checkedTrackColor = EmeraldHeadroom),
                        modifier = Modifier.testTag("switch_autogain")
                    )
                }
            }
        }
    }
}

@Composable
private fun SpatialAcousticsTab(
    state: DspState,
    viewModel: RspMusicViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Acoustic Reverb Space",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReverbMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.reverbMode == mode,
                                onClick = { viewModel.setReverbMode(mode) },
                                label = { Text(mode.displayName, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanPrecision.copy(alpha = 0.22f),
                                    selectedLabelColor = CyanPrecision
                                )
                            )
                        }
                    }
                }
                DspLabeledSlider(
                    title = "Reverb Mix",
                    valueLabel = "${(state.reverbAmount * 100).toInt()}%",
                    value = state.reverbAmount,
                    valueRange = 0f..1f,
                    accentColor = CyanPrecision,
                    onValueChange = viewModel::setReverbAmount,
                    testTag = "slider_reverb"
                )
                DspLabeledSlider(
                    title = "Stereo Widener (M/S Matrix)",
                    valueLabel = "${(state.stereoWidth * 100).toInt()}%",
                    value = state.stereoWidth,
                    valueRange = 0.5f..2.0f,
                    accentColor = AmberTube,
                    onValueChange = viewModel::setStereoWidth,
                    testTag = "slider_stereo_width"
                )
                DspLabeledSlider(
                    title = "Headphone Crossfeed (Studio Natural)",
                    valueLabel = "${(state.crossfeedAmount * 100).toInt()}%",
                    value = state.crossfeedAmount,
                    valueRange = 0f..1f,
                    accentColor = EmeraldHeadroom,
                    onValueChange = viewModel::setCrossfeedAmount,
                    testTag = "slider_crossfeed"
                )
            }
        }
    }
}

@Composable
private fun TimePhasePitchTab(
    state: DspState,
    viewModel: RspMusicViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Time Alignment & Phase Calibration",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                val cmL = state.delayLeftMs * 34.3f
                val cmR = state.delayRightMs * 34.3f
                DspLabeledSlider(
                    title = "Left Channel Delay",
                    valueLabel = "${String.format("%.1f", state.delayLeftMs)} ms (${cmL.toInt()} cm)",
                    value = state.delayLeftMs,
                    valueRange = 0f..20f,
                    accentColor = CyanPrecision,
                    onValueChange = viewModel::setDelayLeftMs,
                    testTag = "slider_delay_left"
                )
                DspLabeledSlider(
                    title = "Right Channel Delay",
                    valueLabel = "${String.format("%.1f", state.delayRightMs)} ms (${cmR.toInt()} cm)",
                    value = state.delayRightMs,
                    valueRange = 0f..20f,
                    accentColor = CyanPrecision,
                    onValueChange = viewModel::setDelayRightMs,
                    testTag = "slider_delay_right"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = viewModel::togglePhaseFlipLeft,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("phase_left_button")
                    ) {
                        Text(
                            text = if (state.phaseFlipLeft) "L Phase: 180°" else "L Phase: 0°",
                            color = if (state.phaseFlipLeft) AmberTube else TextPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::togglePhaseFlipRight,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("phase_right_button")
                    ) {
                        Text(
                            text = if (state.phaseFlipRight) "R Phase: 180°" else "R Phase: 0°",
                            color = if (state.phaseFlipRight) AmberTube else TextPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pitch (Key) & Tempo Control",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                viewModel.setPitchSemitones(0f)
                                viewModel.setTempoMultiplier(1f)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset Pitch & Tempo",
                            tint = CyanPrecision,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", style = MaterialTheme.typography.labelSmall, color = CyanPrecision)
                    }
                }
                DspLabeledSlider(
                    title = "Pitch Shift (Key Changer)",
                    valueLabel = "${if (state.pitchSemitones >= 0) "+" else ""}${String.format("%.1f", state.pitchSemitones)} st",
                    value = state.pitchSemitones,
                    valueRange = -12f..12f,
                    accentColor = AmberTube,
                    onValueChange = viewModel::setPitchSemitones,
                    testTag = "slider_pitch"
                )
                DspLabeledSlider(
                    title = "Playback Tempo",
                    valueLabel = "${String.format("%.2f", state.tempoMultiplier)}x",
                    value = state.tempoMultiplier,
                    valueRange = 0.5f..2.0f,
                    accentColor = CyanPrecision,
                    onValueChange = viewModel::setTempoMultiplier,
                    testTag = "slider_tempo"
                )
            }
        }
    }
}

@Composable
private fun OutputDacExportTab(
    dspState: DspState,
    outputDevices: List<AudioOutputDeviceInfo>,
    exportStatus: ExportStatus,
    hasLocalMediaLoaded: Boolean,
    viewModel: RspMusicViewModel,
    onTriggerExport: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Master Bypass Switch Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentHighlight = !dspState.isBypassed
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = viewModel::toggleBypass)
                    .padding(14.dp)
                    .testTag("master_bypass_card"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (dspState.isBypassed) "DSP Engine Bypassed (Direct)" else "Audiophile DSP Engine Active",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (dspState.isBypassed) TextMuted else CyanPrecision
                    )
                    Text(
                        text = "Tap to toggle clean A/B comparison",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = "Master DSP Bypass",
                    tint = if (dspState.isBypassed) TextMuted else CyanPrecision,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // Output Routing & DAC Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Output Routing & USB DAC",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutputRoute.entries.forEach { route ->
                        val icon = when (route) {
                            OutputRoute.AUTO -> Icons.Rounded.Headphones
                            OutputRoute.SPEAKER -> Icons.Rounded.Speaker
                            OutputRoute.WIRED_USB_DAC -> Icons.Rounded.Usb
                            OutputRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                        }
                        FilterChip(
                            selected = dspState.outputRoute == route,
                            onClick = { viewModel.setOutputRoute(route) },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(route.displayName, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanPrecision.copy(alpha = 0.22f),
                                selectedLabelColor = CyanPrecision,
                                selectedLeadingIconColor = CyanPrecision
                            ),
                            modifier = Modifier.testTag("route_${route.name.lowercase()}")
                        )
                    }
                }

                if (outputDevices.isNotEmpty()) {
                    Text(
                        text = "Detected: " + outputDevices.joinToString(" • ") { "${it.name} (${it.typeDescription})" },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hi-Res 24-bit / 96kHz Resampling", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("High-precision float internal processing", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(
                        checked = dspState.hiResResampling,
                        onCheckedChange = viewModel::setHiResResampling,
                        colors = SwitchDefaults.colors(checkedThumbColor = StudioAbyss, checkedTrackColor = CyanPrecision)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TPDF Audio Dithering", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("Eliminates quantization distortion on low-level tails", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(
                        checked = dspState.ditheringEnabled,
                        onCheckedChange = viewModel::setDitheringEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = StudioAbyss, checkedTrackColor = AmberTube)
                    )
                }
            }
        }

        // Studio 24-Bit WAV Export Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Hi-Res Mastering Export (24-Bit WAV)",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = if (hasLocalMediaLoaded) {
                        "Render the loaded local track through your live DSP chain into an uncompressed 24-bit WAV file."
                    } else {
                        "Open a local FLAC, WAV, MP3, or MP4 file first to enable offline 24-bit DSP mastering export."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )

                when (exportStatus) {
                    is ExportStatus.Exporting -> {
                        LinearProgressIndicator(
                            progress = { exportStatus.progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = CyanPrecision,
                            trackColor = Color.White.copy(alpha = 0.1f)
                        )
                        Text(
                            text = "${(exportStatus.progress * 100).toInt()}% • ${exportStatus.statusText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanPrecision
                        )
                    }
                    is ExportStatus.Success -> {
                        Text(
                            text = exportStatus.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldHeadroom
                        )
                    }
                    is ExportStatus.Error -> {
                        Text(
                            text = exportStatus.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = CrimsonClip
                        )
                    }
                    ExportStatus.Idle -> Unit
                }

                Button(
                    onClick = onTriggerExport,
                    enabled = hasLocalMediaLoaded && exportStatus !is ExportStatus.Exporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("export_wav_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberTube,
                        contentColor = StudioAbyss
                    )
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export 24-bit Mastered WAV", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun DspLabeledSlider(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
