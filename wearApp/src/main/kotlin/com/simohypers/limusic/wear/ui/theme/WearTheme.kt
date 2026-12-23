package com.simohypers.limusic.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

object WearColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF161618)
    val SurfaceHigh = Color(0xFF232327)
    val Accent = Color(0xFFE5486E) // Limusic crimson accent
    val AccentSoft = Color(0xFF3A1620)
    val OfflineGreen = Color(0xFF1DB954)
    val OnBackground = Color(0xFFFFFFFF)
    val OnSurfaceMuted = Color(0xFFB3B3B8)
    val Error = Color(0xFFFF6B6B)
}

private val LimusicWearColorScheme =
    ColorScheme(
        primary = WearColors.Accent,
        onPrimary = Color.White,
        primaryContainer = WearColors.AccentSoft,
        onPrimaryContainer = Color(0xFFFFD9E1),
        secondary = WearColors.OfflineGreen,
        onSecondary = Color.Black,
        secondaryContainer = Color(0xFF12331E),
        onSecondaryContainer = Color(0xFFC8F5D8),
        background = WearColors.Background,
        onBackground = WearColors.OnBackground,
        surfaceContainer = WearColors.Surface,
        surfaceContainerHigh = WearColors.SurfaceHigh,
        onSurface = WearColors.OnBackground,
        onSurfaceVariant = WearColors.OnSurfaceMuted,
        error = WearColors.Error,
        onError = Color.Black,
    )

@Composable
fun LimusicWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LimusicWearColorScheme,
        content = content,
    )
}
