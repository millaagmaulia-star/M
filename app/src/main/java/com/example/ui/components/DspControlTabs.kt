package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.rounded.FolderOpen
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
import com.example.ui.theme.CrimsonClip
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.GlowingAmber
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.LuxuryGold
import com.example.ui.theme.StudioAbyss
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.RspMusicViewModel
import kotlinx.coroutines.launch

/**
 * Clean 4-Tab Studio Gold & Obsidian DSP Console:
 * 1. SUB & BASS
 * 2. EQUALIZER
 * 3. PRO DSP
 * 4. OUTPUT & TIME
 */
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
    onPickLocalMedia: () -> Unit,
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
            contentColor = LuxuryGold,
            edgePadding = 4.dp,
            divider = {},
            indicator = { tabPositions ->
                if (pagerState.currentPage < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                        height = 2.5.dp,
                        color = LuxuryGold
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
                            color = if (isSelected) LuxuryGold else TextSecondary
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
                DspTab.SUB_BASS -> SubBassTab(dspState, viewModel)
                DspTab.EQUALIZER -> EqualizerTab(dspState, customPresetBanner, viewModel)
                DspTab.PRO_DSP -> ProDspTab(dspState, telemetry, viewModel)
                DspTab.OUTPUT_TIME -> OutputAndTimeTab(
                    dspState = dspState,
                    outputDevices = outputDevices,
                    exportStatus = exportStatus,
                    hasLocalMediaLoaded = hasLocalMediaLoaded,
                    viewModel = viewModel,
                    onPickLocalMedia = onPickLocalMedia,
                    onTriggerExport = onTriggerExport
                )
            }
        }
    }
}

@Composable
private fun SubBassTab(
    state: DspState,
    viewModel: RspMusicViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Master DSP Bypass Switch Card (ON/OFF)
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentHighlight = !state.isBypassed
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = viewModel::toggleBypass)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("master_bypass_switch"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "DSP Bypass",
                        tint = if (state.isBypassed) TextMuted else LuxuryGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = if (state.isBypassed) "Master Bypass: BYPASSED" else "Master DSP Engine: ACTIVE",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (state.isBypassed) TextMuted else LuxuryGold
                        )
                        Text(
                            text = "Sakelar utama ON/OFF pemrosesan audio real-time",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Switch(
                    checked = !state.isBypassed,
                    onCheckedChange = { viewModel.toggleBypass() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioAbyss,
                        checkedTrackColor = LuxuryGold,
                        uncheckedThumbColor = TextMuted,
                        uncheckedTrackColor = StudioCardElevated
                    )
                )
            }
        }

        // 2 Large Metallic Rotary Knobs: Sub-Bass Boost (20-80Hz) & Punch Bass
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RotaryKnob(
                    label = "Sub-Bass 20-80Hz",
                    value = state.subBassBoostDb,
                    valueRange = 0f..12f,
                    unitSuffix = "dB",
                    accentColor = GlowingAmber,
                    defaultValue = 3.0f,
                    onValueChange = viewModel::setSubBassBoost,
                    testTag = "knob_sub_bass_boost"
                )
                RotaryKnob(
                    label = "Punch Bass",
                    value = state.punchBassDb,
                    valueRange = -6f..12f,
                    unitSuffix = "dB",
                    accentColor = LuxuryGold,
                    defaultValue = 2.0f,
                    onValueChange = viewModel::setPunchBass,
                    testTag = "knob_punch_bass"
                )
            }
        }

        // Treble Clarity & Low-Pass Crossover Sliders
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GoldSlider(
                    title = "Treble Clarity",
                    valueLabel = "${if (state.vocalTrebleClarityDb >= 0) "+" else ""}${String.format("%.1f", state.vocalTrebleClarityDb)} dB",
                    value = state.vocalTrebleClarityDb,
                    valueRange = -6f..12f,
                    accentColor = LuxuryGold,
                    onValueChange = viewModel::setVocalTrebleClarity,
                    testTag = "slider_treble_clarity"
                )
                GoldSlider(
                    title = "Low-Pass Crossover",
                    valueLabel = "${state.lowPassCrossoverHz.toInt()} Hz",
                    value = state.lowPassCrossoverHz,
                    valueRange = 50f..200f,
                    accentColor = GlowingAmber,
                    onValueChange = viewModel::setLowPassCrossover,
                    testTag = "slider_low_pass_crossover"
                )
                GoldSlider(
                    title = "Sub-Harmonic Synthesizer",
                    valueLabel = "${(state.subHarmonicSynth * 100).toInt()}%",
                    value = state.subHarmonicSynth,
                    valueRange = 0f..1f,
                    accentColor = GlowingAmber,
                    onValueChange = viewModel::setSubHarmonicSynth,
                    testTag = "slider_sub_harmonic"
                )
            }
        }
    }
}

@Composable
private fun EqualizerTab(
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
        // Preset Chips Row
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
                        selectedContainerColor = LuxuryGold.copy(alpha = 0.24f),
                        selectedLabelColor = LuxuryGold,
                        containerColor = StudioCard,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = GoldBorder,
                        selectedBorderColor = LuxuryGold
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
                    tint = GlowingAmber
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save", style = MaterialTheme.typography.labelMedium, color = GlowingAmber)
            }
        }

        if (customPresetBanner != null) {
            Text(
                text = customPresetBanner,
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldActive
            )
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Sentuh & geser kurva atau fader 10-Band (31Hz - 16kHz)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))

                // Directly Touch-Interactive Parametric/Graphic EQ Curve Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioAbyss.copy(alpha = 0.85f))
                        .border(1.dp, GoldBorder.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val band = ((offset.x / size.width.coerceAtLeast(1)) * 10f).toInt().coerceIn(0, 9)
                                val db = (12f - (offset.y / size.height.coerceAtLeast(1)) * 24f).coerceIn(-12f, 12f)
                                viewModel.setEqBand(band, db)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val pos = change.position
                                val band = ((pos.x / size.width.coerceAtLeast(1)) * 10f).toInt().coerceIn(0, 9)
                                val db = (12f - (pos.y / size.height.coerceAtLeast(1)) * 24f).coerceIn(-12f, 12f)
                                viewModel.setEqBand(band, db)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("interactive_eq_curve")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val midY = size.height / 2f
                        drawLine(
                            color = GoldBorder.copy(alpha = 0.65f),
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
                                listOf(LuxuryGold.copy(alpha = 0.34f), Color.Transparent)
                            )
                        )
                        drawPath(
                            path = curvePath,
                            color = LuxuryGold,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                        points.forEach { pt ->
                            drawCircle(color = GlowingAmber, radius = 4.dp.toPx(), center = pt)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 10 Touch-Draggable Vertical Faders
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(166.dp),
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
            color = if (kotlin.math.abs(gainDb) > 0.3f) GlowingAmber else TextMuted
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
                    color = GoldBorder.copy(alpha = 0.65f),
                    start = Offset(cx, 0f),
                    end = Offset(cx, trackH),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val norm = ((12f - gainDb) / 24f).coerceIn(0f, 1f)
                val thumbY = norm * trackH
                val midY = trackH / 2f
                drawLine(
                    color = LuxuryGold,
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
                    color = GlowingAmber,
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
private fun ProDspTab(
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
        // Multi-Band Compressor + Limiter + Auto-Gain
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
                        text = "Multi-Band Compressor (3-Band)",
                        style = MaterialTheme.typography.titleSmall,
                        color = LuxuryGold
                    )
                    Switch(
                        checked = state.multibandEnabled,
                        onCheckedChange = viewModel::setMultibandEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = StudioAbyss, checkedTrackColor = LuxuryGold),
                        modifier = Modifier.testTag("switch_multiband")
                    )
                }
                GoldSlider(
                    title = "Low Band (<200 Hz)",
                    valueLabel = "+${String.format("%.1f", state.compLowDb)} dB",
                    value = state.compLowDb,
                    valueRange = 0f..12f,
                    accentColor = GlowingAmber,
                    onValueChange = viewModel::setCompLow,
                    testTag = "slider_comp_low"
                )
                GoldSlider(
                    title = "Mid Band (200Hz - 3.5kHz)",
                    valueLabel = "+${String.format("%.1f", state.compMidDb)} dB",
                    value = state.compMidDb,
                    valueRange = 0f..12f,
                    accentColor = LuxuryGold,
                    onValueChange = viewModel::setCompMid,
                    testTag = "slider_comp_mid"
                )
                GoldSlider(
                    title = "High Band (>3.5 kHz)",
                    valueLabel = "+${String.format("%.1f", state.compHighDb)} dB",
                    value = state.compHighDb,
                    valueRange = 0f..12f,
                    accentColor = LuxuryGold,
                    onValueChange = viewModel::setCompHigh,
                    testTag = "slider_comp_high"
                )
                GoldSlider(
                    title = "Precision Limiter Anti-Clipping",
                    valueLabel = "${String.format("%.1f", state.limiterCeilingDb)} dBFS",
                    value = state.limiterCeilingDb,
                    valueRange = -6f..-0.1f,
                    accentColor = CrimsonClip,
                    onValueChange = viewModel::setLimiterCeiling,
                    testTag = "slider_limiter"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Gain Normalizer",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "GR: ${String.format("%.1f", telemetry.gainReductionDb)} dB • -14 LUFS",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.autoGainEnabled,
                        onCheckedChange = viewModel::setAutoGainEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = StudioAbyss, checkedTrackColor = EmeraldActive),
                        modifier = Modifier.testTag("switch_autogain")
                    )
                }
            }
        }

        // Spatial: Stereo Widener, Crossfeed Headphone & Reverb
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
                        text = "Spatial & Headphone Acoustics",
                        style = MaterialTheme.typography.titleSmall,
                        color = LuxuryGold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReverbMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.reverbMode == mode,
                                onClick = { viewModel.setReverbMode(mode) },
                                label = { Text(mode.displayName, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = LuxuryGold.copy(alpha = 0.24f),
                                    selectedLabelColor = LuxuryGold
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = state.reverbMode == mode,
                                    borderColor = GoldBorder,
                                    selectedBorderColor = LuxuryGold
                                )
                            )
                        }
                    }
                }
                GoldSlider(
                    title = "Stereo Widener (M/S)",
                    valueLabel = "${(state.stereoWidth * 100).toInt()}%",
                    value = state.stereoWidth,
                    valueRange = 0.5f..2.0f,
                    accentColor = LuxuryGold,
                    onValueChange = viewModel::setStereoWidth,
                    testTag = "slider_stereo_width"
                )
                GoldSlider(
                    title = "Headphone Crossfeed",
                    valueLabel = "${(state.crossfeedAmount * 100).toInt()}%",
                    value = state.crossfeedAmount,
                    valueRange = 0f..1f,
                    accentColor = GlowingAmber,
                    onValueChange = viewModel::setCrossfeedAmount,
                    testTag = "slider_crossfeed"
                )
                GoldSlider(
                    title = "Reverb Halus (${state.reverbMode.displayName})",
                    valueLabel = "${(state.reverbAmount * 100).toInt()}%",
                    value = state.reverbAmount,
                    valueRange = 0f..1f,
                    accentColor = LuxuryGold,
                    onValueChange = viewModel::setReverbAmount,
                    testTag = "slider_reverb"
                )
            }
        }
    }
}

@Composable
private fun OutputAndTimeTab(
    dspState: DspState,
    outputDevices: List<AudioOutputDeviceInfo>,
    exportStatus: ExportStatus,
    hasLocalMediaLoaded: Boolean,
    viewModel: RspMusicViewModel,
    onPickLocalMedia: () -> Unit,
    onTriggerExport: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Prominent Local Media File Picker Button
        Button(
            onClick = onPickLocalMedia,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("pick_local_music_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LuxuryGold,
                contentColor = StudioAbyss
            )
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Pilih File Musik Lokal (FLAC / WAV / MP3 / MP4)", style = MaterialTheme.typography.titleSmall)
        }

        // Output Routing & DAC
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Jalur Output Audio",
                    style = MaterialTheme.typography.titleSmall,
                    color = LuxuryGold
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
                        val selected = dspState.outputRoute == route
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setOutputRoute(route) },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(route.displayName, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuxuryGold.copy(alpha = 0.24f),
                                selectedLabelColor = LuxuryGold,
                                selectedLeadingIconColor = LuxuryGold
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = GoldBorder,
                                selectedBorderColor = LuxuryGold
                            ),
                            modifier = Modifier.testTag("route_${route.name.lowercase()}")
                        )
                    }
                }
                if (outputDevices.isNotEmpty()) {
                    Text(
                        text = "Terdeteksi: " + outputDevices.joinToString(" • ") { "${it.name} (${it.typeDescription})" },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Time Alignment Delay (ms/cm), Phase Flip (0°/180°), Pitch & Tempo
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
                        text = "Time Alignment, Phase & Pitch",
                        style = MaterialTheme.typography.titleSmall,
                        color = LuxuryGold
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(GoldBorder.copy(alpha = 0.4f))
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
                            tint = GlowingAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", style = MaterialTheme.typography.labelSmall, color = GlowingAmber)
                    }
                }

                val cmL = dspState.delayLeftMs * 34.3f
                val cmR = dspState.delayRightMs * 34.3f
                GoldSlider(
                    title = "Delay Kiri",
                    valueLabel = "${String.format("%.1f", dspState.delayLeftMs)} ms (${cmL.toInt()} cm)",
                    value = dspState.delayLeftMs,
                    valueRange = 0f..20f,
                    accentColor = LuxuryGold,
                    onValueChange = viewModel::setDelayLeftMs,
                    testTag = "slider_delay_left"
                )
                GoldSlider(
                    title = "Delay Kanan",
                    valueLabel = "${String.format("%.1f", dspState.delayRightMs)} ms (${cmR.toInt()} cm)",
                    value = dspState.delayRightMs,
                    valueRange = 0f..20f,
                    accentColor = LuxuryGold,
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
                            text = if (dspState.phaseFlipLeft) "Phase L: 180°" else "Phase L: 0°",
                            color = if (dspState.phaseFlipLeft) GlowingAmber else TextPrimary,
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
                            text = if (dspState.phaseFlipRight) "Phase R: 180°" else "Phase R: 0°",
                            color = if (dspState.phaseFlipRight) GlowingAmber else TextPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                GoldSlider(
                    title = "Pitch (Key Changer)",
                    valueLabel = "${if (dspState.pitchSemitones >= 0) "+" else ""}${String.format("%.1f", dspState.pitchSemitones)} st",
                    value = dspState.pitchSemitones,
                    valueRange = -12f..12f,
                    accentColor = GlowingAmber,
                    onValueChange = viewModel::setPitchSemitones,
                    testTag = "slider_pitch"
                )
                GoldSlider(
                    title = "Tempo Playback",
                    valueLabel = "${String.format("%.2f", dspState.tempoMultiplier)}x",
                    value = dspState.tempoMultiplier,
                    valueRange = 0.5f..2.0f,
                    accentColor = LuxuryGold,
                    onValueChange = viewModel::setTempoMultiplier,
                    testTag = "slider_tempo"
                )
            }
        }

        // Optional 24-bit WAV Export when local file is loaded
        if (hasLocalMediaLoaded) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (exportStatus) {
                        is ExportStatus.Exporting -> {
                            LinearProgressIndicator(
                                progress = { exportStatus.progress },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = LuxuryGold,
                                trackColor = GoldBorder
                            )
                            Text(
                                text = "${(exportStatus.progress * 100).toInt()}% • ${exportStatus.statusText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LuxuryGold
                            )
                        }
                        is ExportStatus.Success -> {
                            Text(exportStatus.message, style = MaterialTheme.typography.labelMedium, color = EmeraldActive)
                        }
                        is ExportStatus.Error -> {
                            Text(exportStatus.message, style = MaterialTheme.typography.labelMedium, color = CrimsonClip)
                        }
                        ExportStatus.Idle -> Unit
                    }

                    OutlinedButton(
                        onClick = onTriggerExport,
                        enabled = exportStatus !is ExportStatus.Exporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_wav_button")
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = GlowingAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ekspor Mastered 24-Bit WAV", style = MaterialTheme.typography.labelMedium, color = GlowingAmber)
                    }
                }
            }
        }
    }
}

@Composable
private fun GoldSlider(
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
                inactiveTrackColor = GoldBorder.copy(alpha = 0.65f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
