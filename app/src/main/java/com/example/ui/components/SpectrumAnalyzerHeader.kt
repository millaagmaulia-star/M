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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.ui.theme.CrimsonClip
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.GlowingAmber
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.GoldMuted
import com.example.ui.theme.LuxuryGold
import com.example.ui.theme.StudioAbyss
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * 28-Band Real-Time Gold-Amber Spectrum Analyzer (Sub-Bass left -> Vocals mid -> Treble right)
 * with peak-hold dots, smooth gravity decay, and Clipping VU meter.
 */
@Composable
fun SpectrumAnalyzerHeader(
    telemetry: AudioTelemetry,
    isBypassed: Boolean,
    hasRecordAudioPermission: Boolean,
    onRequestVisualizerPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipLedColor by animateColorAsState(
        targetValue = if (telemetry.isClipping) CrimsonClip else EmeraldActive.copy(alpha = 0.5f),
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Real-Time FFT Spectrum",
                        tint = if (isBypassed) TextMuted else LuxuryGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "RTA 28-BAND FFT",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!hasRecordAudioPermission) {
                        Text(
                            text = "Aktifkan FFT",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlowingAmber,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(LuxuryGold.copy(alpha = 0.16f))
                                .border(1.dp, LuxuryGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .clickable(onClick = onRequestVisualizerPermission)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("enable_fft_permission_button")
                        )
                    }

                    // Peak / Clipping LED pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (telemetry.isClipping) CrimsonClip.copy(alpha = 0.22f)
                                else StudioAbyss.copy(alpha = 0.65f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (telemetry.isClipping) CrimsonClip else GoldBorder,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 3.dp)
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
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 28-Band Gold-Amber Spectrum Canvas with Peak-Hold Indicators
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioAbyss.copy(alpha = 0.85f))
                    .border(1.dp, GoldBorder.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 7.dp, vertical = 6.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = 28
                    val totalW = size.width
                    val totalH = size.height
                    val gap = 3.dp.toPx()
                    val barW = ((totalW - gap * (count - 1)) / count).coerceAtLeast(2f)

                    // Subtle gold reference grid lines
                    for (g in 1..3) {
                        val y = totalH * (g / 4f)
                        drawLine(
                            color = GoldBorder.copy(alpha = 0.35f),
                            start = Offset(0f, y),
                            end = Offset(totalW, y),
                            strokeWidth = 1f
                        )
                    }

                    val goldAmberBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFE082),
                            GlowingAmber,
                            LuxuryGold,
                            GoldMuted
                        )
                    )

                    for (i in 0 until count) {
                        val level = telemetry.spectrumBands.getOrElse(i) { 0.04f }.coerceIn(0.03f, 1f)
                        val cap = telemetry.peakHoldBands.getOrElse(i) { level }.coerceIn(0.04f, 1f)
                        val x = i * (barW + gap)
                        val barH = totalH * level
                        val y = totalH - barH

                        drawRoundRect(
                            brush = goldAmberBrush,
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(3f, 3f),
                            alpha = if (isBypassed) 0.30f else 0.94f
                        )

                        // Peak-hold glowing cap indicator
                        val capY = (totalH - totalH * cap).coerceIn(0f, totalH - 2.5.dp.toPx())
                        drawRoundRect(
                            color = if (cap > 0.90f) CrimsonClip else Color(0xFFFFF3C4),
                            topLeft = Offset(x, capY),
                            size = Size(barW, 2.2.dp.toPx()),
                            cornerRadius = CornerRadius(1.5f, 1.5f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            // Band labels + VU Horizontal Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SUB", style = MaterialTheme.typography.labelSmall, color = GoldMuted)
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                ) {
                    drawRect(color = GoldBorder.copy(alpha = 0.4f))
                    val normPeak = ((telemetry.peakDb + 60f) / 60f).coerceIn(0.02f, 1f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(LuxuryGold, GlowingAmber, CrimsonClip)
                        ),
                        size = Size(size.width * normPeak, size.height)
                    )
                }
                Text("VOCAL • TREBLE", style = MaterialTheme.typography.labelSmall, color = GoldMuted)
            }
        }
    }
}
