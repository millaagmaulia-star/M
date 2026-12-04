package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RspGoldDarkColorScheme = darkColorScheme(
    primary = LuxuryGold,
    onPrimary = StudioAbyss,
    primaryContainer = StudioCardElevated,
    onPrimaryContainer = GlowingAmber,
    secondary = GlowingAmber,
    onSecondary = StudioAbyss,
    secondaryContainer = StudioCardElevated,
    onSecondaryContainer = LuxuryGold,
    tertiary = EmeraldActive,
    error = CrimsonClip,
    background = StudioAbyss,
    onBackground = TextPrimary,
    surface = StudioCard,
    onSurface = TextPrimary,
    surfaceVariant = StudioCardElevated,
    onSurfaceVariant = TextSecondary,
    outline = GoldBorder
)

private val RspShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun RspMusicTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RspGoldDarkColorScheme,
        typography = RspTypography,
        shapes = RspShapes,
        content = content
    )
}
