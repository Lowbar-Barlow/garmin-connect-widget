package com.garminwidget.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GarminPalette {
    val Background = Color(0xFF0D0E10)
    val OuterCard = Color(0xFF16171A)
    val InnerTile = Color(0xFF202226)
    val Track = Color(0xFF34373D)
    val AccentBlue = Color(0xFF4A8CFF)
    val SleepPurple = Color(0xFFC04BFF)
    val Amber = Color(0xFFF5A623)
    val Red = Color(0xFFEF5350)
    val Green = Color(0xFF66BB6A)
    val Teal = Color(0xFF26C6DA)
    val Orange = Color(0xFFFFA726)
    val TextPrimary = Color(0xFFF1F3F4)
    val TextSecondary = Color(0xFF9AA0A6)
    val Divider = Color(0xFF2A2D33)
}

private val DarkColors = darkColorScheme(
    primary = GarminPalette.AccentBlue,
    onPrimary = Color(0xFF0A101B),
    secondary = GarminPalette.SleepPurple,
    onSecondary = Color.White,
    background = GarminPalette.Background,
    onBackground = GarminPalette.TextPrimary,
    surface = GarminPalette.OuterCard,
    onSurface = GarminPalette.TextPrimary,
    surfaceVariant = GarminPalette.InnerTile,
    onSurfaceVariant = GarminPalette.TextSecondary,
    outline = GarminPalette.Divider,
    error = GarminPalette.Red,
    onError = Color.White
)

@Composable
fun GarminWidgetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
