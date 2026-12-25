package com.waveanime.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val WaveAnimeDarkColorScheme = darkColorScheme(
    primary = WaveCyan,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF164E63),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = WaveBlue,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF082F49),
    background = WaveDarkBackground,
    onBackground = WaveDarkOnSurface,
    surface = WaveDarkSurface,
    onSurface = WaveDarkOnSurface,
    surfaceVariant = WaveDarkSurfaceContainerHigh,
    onSurfaceVariant = WaveDarkOnSurfaceVariant,
    surfaceContainerLowest = WaveDarkSurfaceContainerLowest,
    surfaceContainerLow = WaveDarkSurfaceContainerLow,
    surfaceContainer = WaveDarkSurfaceContainer,
    surfaceContainerHigh = WaveDarkSurfaceContainerHigh,
    surfaceContainerHighest = WaveDarkSurfaceContainerHighest,
    outline = WaveDarkOutline,
    outlineVariant = WaveDarkOutlineVariant,
    error = WaveError,
    onError = WaveOnError
)

@Composable
fun WaveAnimeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = WaveAnimeDarkColorScheme,
        typography = Typography,
        content = content
    )
}
