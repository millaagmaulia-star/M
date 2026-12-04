package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.LuxuryGold
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    accentHighlight: Boolean = false,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            StudioCardElevated.copy(alpha = 0.86f),
            StudioCard.copy(alpha = 0.92f)
        )
    )
    val borderBrush = Brush.verticalGradient(
        colors = if (accentHighlight) {
            listOf(LuxuryGold.copy(alpha = 0.78f), GoldBorder)
        } else {
            listOf(GoldBorder.copy(alpha = 0.95f), GoldBorder.copy(alpha = 0.45f))
        }
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(width = borderWidth, brush = borderBrush, shape = shape),
        content = content
    )
}
