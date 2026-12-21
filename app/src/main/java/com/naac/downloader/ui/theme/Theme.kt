package com.naac.downloader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF006874),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA1EFF7),
    onPrimaryContainer = Color(0xFF001F24),
    secondary = Color(0xFF4A6267),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF4FAFB),
    onBackground = Color(0xFF191C1D),
    surface = Color(0xFFF4FAFB),
    onSurface = Color(0xFF191C1D),
    onSurfaceVariant = Color(0xFF3F484A),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF4FD8EB),
    onPrimary = Color(0xFF00363D),
    primaryContainer = Color(0xFF004F58),
    onPrimaryContainer = Color(0xFFA1EFF7),
    secondary = Color(0xFFB1CBD0),
    onSecondary = Color(0xFF1C3438),
    background = Color(0xFF0E1415),
    onBackground = Color(0xFFDEE4E5),
    surface = Color(0xFF0E1415),
    onSurface = Color(0xFFDEE4E5),
    onSurfaceVariant = Color(0xFFBEC8CA),
)

@Composable
fun NaacDownloaderTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColorScheme else LightColorScheme,
        content = content,
    )
}
