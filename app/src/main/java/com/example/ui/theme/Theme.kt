package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val RspDarkColorScheme = darkColorScheme(
    primary = CyanPrecision,
    onPrimary = StudioAbyss,
    primaryContainer = StudioSurfaceElevated,
    onPrimaryContainer = CyanSoft,
    secondary = AmberTube,
    onSecondary = StudioAbyss,
    secondaryContainer = StudioSurfaceElevated,
    onSecondaryContainer = AmberTube,
    tertiary = EmeraldHeadroom,
    error = CrimsonClip,
    background = StudioAbyss,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder
)

private val RspShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun RspMusicTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RspDarkColorScheme,
        typography = RspTypography,
        shapes = RspShapes,
        content = content
    )
}
