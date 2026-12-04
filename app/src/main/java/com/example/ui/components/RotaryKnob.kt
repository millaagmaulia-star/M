package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlowingAmber
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.LuxuryGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Large metallic studio rotary knob in brushed obsidian & luxury gold/amber.
 */
@Composable
fun RotaryKnob(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    unitSuffix: String,
    accentColor: Color = LuxuryGold,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    defaultValue: Float = 0f,
    knobSize: Dp = 96.dp,
    testTag: String = "rotary_knob"
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    var dragAccumulator by remember(value) { mutableFloatStateOf(normalized) }

    Column(
        modifier = modifier.semantics { contentDescription = "$label ${String.format("%.1f", value)} $unitSuffix" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(knobSize)
                .testTag(testTag)
                .pointerInput(valueRange) {
                    detectTapGestures(onDoubleTap = { onValueChange(defaultValue) })
                }
                .pointerInput(valueRange) {
                    detectDragGestures(
                        onDragStart = {
                            dragAccumulator = ((value - valueRange.start) / span).coerceIn(0f, 1f)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val delta = (-dragAmount.y + dragAmount.x * 0.5f) / 210f
                            dragAccumulator = (dragAccumulator + delta).coerceIn(0f, 1f)
                            onValueChange(valueRange.start + dragAccumulator * span)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 6.dp.toPx()
                val pad = strokeW * 0.85f
                val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                val topLeft = Offset(pad, pad)

                // Outer tick ring
                for (tick in 0..10) {
                    val tickAngle = (135.0 + 27.0 * tick) * (PI / 180.0)
                    val rIn = size.minDimension * 0.44f
                    val rOut = size.minDimension * 0.49f
                    drawLine(
                        color = if (tick / 10f <= normalized) GlowingAmber else GoldBorder,
                        start = Offset(
                            center.x + (cos(tickAngle) * rIn).toFloat(),
                            center.y + (sin(tickAngle) * rIn).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(tickAngle) * rOut).toFloat(),
                            center.y + (sin(tickAngle) * rOut).toFloat()
                        ),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Background arc
                drawArc(
                    color = GoldBorder.copy(alpha = 0.55f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Active Gold/Amber glow arc
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(LuxuryGold.copy(alpha = 0.6f), GlowingAmber, Color(0xFFFFE082))
                    ),
                    startAngle = 135f,
                    sweepAngle = 270f * normalized,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Brushed dark metal dial body
                val innerRadius = size.minDimension * 0.34f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2E2A22),
                            Color(0xFF1A191B),
                            Color(0xFF0A0A0C)
                        ),
                        center = Offset(center.x - innerRadius * 0.25f, center.y - innerRadius * 0.25f),
                        radius = innerRadius * 1.45f
                    ),
                    radius = innerRadius,
                    center = center
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        listOf(LuxuryGold.copy(alpha = 0.7f), GoldBorder)
                    ),
                    radius = innerRadius,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // Gold pointer tick
                val angleRad = (135.0 + 270.0 * normalized) * (PI / 180.0)
                val startR = innerRadius * 0.35f
                val endR = innerRadius * 0.85f
                drawLine(
                    color = accentColor,
                    start = Offset(
                        center.x + (cos(angleRad) * startR).toFloat(),
                        center.y + (sin(angleRad) * startR).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(angleRad) * endR).toFloat(),
                        center.y + (sin(angleRad) * endR).toFloat()
                    ),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            val sign = if (value > 0.05f && valueRange.start < 0f) "+" else ""
            Text(
                text = "$sign${String.format("%.1f", value)}$unitSuffix",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "2x tap reset",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }
}
