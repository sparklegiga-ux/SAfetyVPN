package com.safetyaza.vpn.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SafetyColors {
    val BgPrimary = Color(0xFF0B0D12)
    val BgCard = Color(0xFF141821)
    val BgCardElevated = Color(0xFF1A202C)
    val BorderSubtle = Color(0xFF222836)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF8A94A6)
    val AccentBlue = Color(0xFF3B82F6)
    val AccentGreen = Color(0xFF10B981)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentRed = Color(0xFFEF4444)
}

private val DarkColorScheme = darkColorScheme(
    primary = SafetyColors.AccentBlue,
    secondary = SafetyColors.AccentGreen,
    tertiary = SafetyColors.AccentAmber,
    background = SafetyColors.BgPrimary,
    surface = SafetyColors.BgCard,
    surfaceVariant = SafetyColors.BgCardElevated,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = SafetyColors.TextPrimary,
    onSurface = SafetyColors.TextPrimary,
    onSurfaceVariant = SafetyColors.TextSecondary,
    error = SafetyColors.AccentRed,
    outline = SafetyColors.BorderSubtle
)

@Composable
fun SafetyAzaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
