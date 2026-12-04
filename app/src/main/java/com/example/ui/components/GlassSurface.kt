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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanPrecision
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    accentHighlight: Boolean = false,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            StudioSurfaceElevated.copy(alpha = 0.78f),
            StudioSurface.copy(alpha = 0.86f)
        )
    )
    val borderBrush = Brush.verticalGradient(
        colors = if (accentHighlight) {
            listOf(CyanPrecision.copy(alpha = 0.55f), GlassBorder)
        } else {
            listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.05f))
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
