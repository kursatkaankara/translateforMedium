package com.kursatkaankara.turkceoku.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.kursatkaankara.turkceoku.data.ReaderTheme

private val Light = lightColorScheme(
    primary = Color(0xFF0B6E78),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EDEF),
    onPrimaryContainer = Color(0xFF06373C),
    secondaryContainer = Color(0xFFD5EDEF),
    onSecondaryContainer = Color(0xFF06373C),
    background = Color.White,
    onBackground = Color(0xFF1B2224),
    surface = Color.White,
    onSurface = Color(0xFF1B2224),
    surfaceVariant = Color(0xFFF0F4F4),
    onSurfaceVariant = Color(0xFF5A6769),
    surfaceContainerLow = Color(0xFFF7F9F9),
    surfaceContainer = Color(0xFFF2F5F5),
    surfaceContainerHigh = Color(0xFFEDF1F1),
    surfaceContainerHighest = Color(0xFFE7ECEC),
    outline = Color(0xFF8A9799),
    outlineVariant = Color(0xFFDCE3E4),
)

private val Sepia = Light.copy(
    primary = Color(0xFF7A4B12),
    primaryContainer = Color(0xFFEBD9B8),
    onPrimaryContainer = Color(0xFF3B2405),
    secondaryContainer = Color(0xFFEBD9B8),
    onSecondaryContainer = Color(0xFF3B2405),
    background = Color(0xFFF7EFDF),
    onBackground = Color(0xFF3A2F22),
    surface = Color(0xFFF7EFDF),
    onSurface = Color(0xFF3A2F22),
    surfaceVariant = Color(0xFFEFE4CE),
    onSurfaceVariant = Color(0xFF6E5E48),
    surfaceContainerLow = Color(0xFFF3EAD7),
    surfaceContainer = Color(0xFFEFE4CE),
    surfaceContainerHigh = Color(0xFFEBDFC7),
    surfaceContainerHighest = Color(0xFFE6D9BF),
    outline = Color(0xFF9A8A70),
    outlineVariant = Color(0xFFDDCFB3),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF6CC9D3),
    onPrimary = Color(0xFF06373C),
    primaryContainer = Color(0xFF184A50),
    onPrimaryContainer = Color(0xFFD5EDEF),
    secondaryContainer = Color(0xFF184A50),
    onSecondaryContainer = Color(0xFFD5EDEF),
    background = Color(0xFF14181A),
    onBackground = Color(0xFFD9DEDF),
    surface = Color(0xFF14181A),
    onSurface = Color(0xFFD9DEDF),
    surfaceVariant = Color(0xFF20272A),
    onSurfaceVariant = Color(0xFF9DAAAD),
    surfaceContainerLow = Color(0xFF1A1F22),
    surfaceContainer = Color(0xFF1E2427),
    surfaceContainerHigh = Color(0xFF252C2F),
    surfaceContainerHighest = Color(0xFF2D3538),
    outline = Color(0xFF6F7C7F),
    outlineVariant = Color(0xFF333C3F),
)

@Composable
fun isDark(theme: ReaderTheme): Boolean =
    theme == ReaderTheme.DARK || theme == ReaderTheme.SYSTEM && isSystemInDarkTheme()

@Composable
fun AppTheme(theme: ReaderTheme = ReaderTheme.SYSTEM, content: @Composable () -> Unit) {
    val colors: ColorScheme = when {
        theme == ReaderTheme.SEPIA -> Sepia
        isDark(theme) -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = colors, content = content)
}
