package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AudioTelemetry
import com.example.model.PlaybackSourceMode
import com.example.ui.theme.AmberTube
import com.example.ui.theme.CrimsonClip
import com.example.ui.theme.CyanPrecision
import com.example.ui.theme.EmeraldHeadroom
import com.example.ui.theme.StudioAbyss
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Top of the DSP panel: Real-Time 32-band RTA Spectrum Analyzer, Peak/RMS Clipping Meter,
 * Hi-Res badge, and quick Master Bypass toggle.
 */
@Composable
fun SpectrumAnalyzerHeader(
    telemetry: AudioTelemetry,
    isBypassed: Boolean,
    sourceMode: PlaybackSourceMode,
    hasRecordAudioPermission: Boolean,
    onToggleBypass: () -> Unit,
    onRequestVisualizerPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val peakCaps = remember { mutableStateListOf<Float>().apply { repeat(32) { add(0.05f) } } }

    LaunchedEffect(telemetry.spectrumBands) {
        telemetry.spectrumBands.forEachIndexed { idx, level ->
            if (idx < peakCaps.size) {
                peakCaps[idx] = if (level >= peakCaps[idx]) level else (peakCaps[idx] - 0.018f).coerceAtLeast(0.04f)
            }
        }
    }

    val clipLedColor by animateColorAsState(
        targetValue = if (telemetry.isClipping) CrimsonClip else EmeraldHeadroom.copy(alpha = 0.45f),
        label = "clipLed"
    )

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        accentHighlight = !isBypassed,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "RTA Spectrum Analyzer",
                        tint = if (isBypassed) TextMuted else CyanPrecision,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "RTA SPECTRUM",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${telemetry.bitDepth}B/${telemetry.sampleRateHz / 1000}kHz",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberTube
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Red Clipping Meter LED
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (telemetry.isClipping) CrimsonClip.copy(alpha = 0.2f)
                                else Color.White.copy(alpha = 0.05f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (telemetry.isClipping) CrimsonClip else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(clipLedColor)
                        )
                        Text(
                            text = if (telemetry.isClipping) "CLIP!" else "${String.format("%.1f", telemetry.peakDb)}dB",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (telemetry.isClipping) CrimsonClip else TextSecondary
                        )
                    }

                    // Quick DSP Bypass pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isBypassed) Color.White.copy(alpha = 0.08f)
                                else CyanPrecision.copy(alpha = 0.18f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isBypassed) Color.White.copy(alpha = 0.16f) else CyanPrecision.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable(onClick = onToggleBypass)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("bypass_header_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = "Toggle DSP Bypass",
                            tint = if (isBypassed) TextMuted else CyanPrecision,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isBypassed) "BYPASS" else "DSP ON",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBypassed) TextMuted else CyanPrecision
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 32-Band Interactive Spectrum Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioAbyss.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = 32
                    val totalW = size.width
                    val totalH = size.height
                    val gap = 3.dp.toPx()
                    val barW = ((totalW - gap * (count - 1)) / count).coerceAtLeast(2f)

                    // Subtle horizontal dB grid lines
                    for (g in 1..3) {
                        val y = totalH * (g / 4f)
                        drawLine(
                            color = Color.White.copy(alpha = 0.06f),
                            start = Offset(0f, y),
                            end = Offset(totalW, y),
                            strokeWidth = 1f
                        )
                    }

                    val barBrush = Brush.verticalGradient(
                        colors = listOf(CrimsonClip, AmberTube, CyanPrecision, Color(0xFF0057FF))
                    )

                    for (i in 0 until count) {
                        val level = telemetry.spectrumBands.getOrElse(i) { 0.04f }.coerceIn(0.03f, 1f)
                        val cap = peakCaps.getOrElse(i) { level }.coerceIn(0.04f, 1f)
                        val x = i * (barW + gap)
                        val barH = totalH * level
                        val y = totalH - barH

                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(3f, 3f),
                            alpha = if (isBypassed) 0.35f else 0.92f
                        )

                        val capY = (totalH - totalH * cap).coerceIn(0f, totalH - 2.dp.toPx())
                        drawRect(
                            color = if (cap > 0.88f) CrimsonClip else Color.White.copy(alpha = 0.85f),
                            topLeft = Offset(x, capY),
                            size = Size(barW, 2.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Horizontal Output Peak/Clipping Meter Bar + optional FFT permission prompt
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "OUT",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                ) {
                    drawRect(color = Color.White.copy(alpha = 0.08f))
                    val normPeak = ((telemetry.peakDb + 60f) / 60f).coerceIn(0.02f, 1f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(EmeraldHeadroom, CyanPrecision, AmberTube, CrimsonClip)
                        ),
                        size = Size(size.width * normPeak, size.height)
                    )
                }
                if (sourceMode == PlaybackSourceMode.YOUTUBE && !hasRecordAudioPermission) {
                    Text(
                        text = "Enable FFT",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPrecision,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(CyanPrecision.copy(alpha = 0.14f))
                            .clickable(onClick = onRequestVisualizerPermission)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("enable_fft_permission_button")
                    )
                } else {
                    Text(
                        text = telemetry.dspBackendLabel.take(22),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }
    }
}
