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
    primary = OnionVioletBright,
    onPrimary = Color(0xFF1A072E),
    primaryContainer = OnionVioletDark,
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = CyberEmeraldBright,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = CyberEmeraldDark,
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = DeepCyan,
    onTertiary = Color(0xFF082F49),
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
    primary = OnionViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3E8FF),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = CyberEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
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

val DeepOnionShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
