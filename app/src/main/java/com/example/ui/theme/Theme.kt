package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val WaveDropDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = WarmCoral,
    onSecondary = OnWarmCoral,
    secondaryContainer = DeepCoralContainer,
    onSecondaryContainer = WarmCoral,
    tertiary = EmeraldPulse,
    onTertiary = OnElectricCyan,
    tertiaryContainer = DeepEmeraldContainer,
    onTertiaryContainer = EmeraldPulse,
    background = MidnightBg,
    onBackground = InkWhite,
    surface = MidnightSurface,
    onSurface = InkWhite,
    surfaceVariant = MidnightSurfaceContainer,
    onSurfaceVariant = InkMuted,
    surfaceContainer = MidnightSurfaceContainer,
    surfaceContainerHigh = MidnightSurfaceHigh,
    outline = MidnightOutline
)

private val WaveDropLightColorScheme = lightColorScheme(
    primary = OceanCyan,
    onPrimary = PorcelainSurface,
    primaryContainer = OceanCyanContainer,
    onPrimaryContainer = OceanCyan,
    secondary = CrimsonCoral,
    onSecondary = PorcelainSurface,
    secondaryContainer = CrimsonCoralContainer,
    onSecondaryContainer = CrimsonCoral,
    tertiary = EmeraldPulse,
    background = PorcelainBg,
    onBackground = LightInk,
    surface = PorcelainSurface,
    onSurface = LightInk,
    surfaceVariant = PorcelainSurfaceHigh,
    onSurfaceVariant = LightInkMuted,
    surfaceContainer = PorcelainSurface,
    surfaceContainerHigh = PorcelainSurfaceHigh,
    outline = PorcelainOutline
)

val WaveDropShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun WaveDropTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) WaveDropDarkColorScheme else WaveDropLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = WaveDropTypography,
        shapes = WaveDropShapes,
        content = content
    )
}
