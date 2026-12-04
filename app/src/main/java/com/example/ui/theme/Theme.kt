package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DeepOnionDarkScheme = darkColorScheme(
    primary = TerminalEmerald,
    onPrimary = Color(0xFF031A10),
    primaryContainer = TerminalEmeraldDark,
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = DeepCyan,
    onSecondary = Color(0xFF05202E),
    secondaryContainer = OnionVioletDark,
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = AmberAlert,
    onTertiary = Color(0xFF271702),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    error = BurnCrimson,
    onError = Color.White,
)

private val DeepOnionLightScheme = lightColorScheme(
    primary = TerminalEmeraldDim,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = DeepCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    outline = Color(0xFFCBD5E1),
    error = BurnCrimson,
    onError = Color.White,
)

// Crisp technical geometry — sharp mature edges instead of rounded bubbles
val DeepOnionShapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(5.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(10.dp),
)

@Composable
fun DeepOnionTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DeepOnionDarkScheme else DeepOnionLightScheme,
        typography = DeepOnionTypography,
        shapes = DeepOnionShapes,
        content = content,
    )
}
