package com.hintreader.app.ui.library

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.hintreader.app.ui.theme.LocalDarkTheme

/**
 * The library and the pages of its books in the colours of the reading page (`ReaderColors`), so
 * that opening a book does not change the light. Unlike there, `primary` is a darker green: it is
 * the background of buttons with text on it. `secondary` is the reader's accent (progress).
 */
@Composable
internal fun LibraryTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (LocalDarkTheme.current) Dark else Light, content = content)
}

private val Light = lightColorScheme(
    primary = Color(0xFF5A5E3A),
    onPrimary = Color(0xFFF8F1E2),
    secondary = Color(0xFF75794F),
    secondaryContainer = Color(0xFFD9D3B0),
    onSecondaryContainer = Color(0xFF4A3F33),
    background = Color(0xFFF2E7D3),
    onBackground = Color(0xFF4A3F33),
    surface = Color(0xFFF2E7D3),
    onSurface = Color(0xFF4A3F33),
    surfaceVariant = Color(0xFFE8DBC1),
    onSurfaceVariant = Color(0xFF6B5D4C),
    surfaceContainerLow = Color(0xFFEFE3CD),
    surfaceContainer = Color(0xFFEBDFC8),
    surfaceContainerHigh = Color(0xFFEBDFC8),
    surfaceContainerHighest = Color(0xFFE8DBC1),
    inverseSurface = Color(0xFF4A3F33),
    inverseOnSurface = Color(0xFFF2E7D3),
    outline = Color(0xFF75794F),
    outlineVariant = Color(0xFFD3C3A6),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8A9070),
    onPrimary = Color(0xFF1E1E1E),
    secondary = Color(0xFF8A9070),
    secondaryContainer = Color(0xFF3E4234),
    onSecondaryContainer = Color(0xFFB4B4B4),
    background = Color(0xFF232323),
    onBackground = Color(0xFFB4B4B4),
    surface = Color(0xFF232323),
    onSurface = Color(0xFFB4B4B4),
    surfaceVariant = Color(0xFF2F2F2F),
    onSurfaceVariant = Color(0xFF969696),
    surfaceContainerLow = Color(0xFF272727),
    surfaceContainer = Color(0xFF2A2A2A),
    surfaceContainerHigh = Color(0xFF2F2F2F),
    surfaceContainerHighest = Color(0xFF363636),
    inverseSurface = Color(0xFFB4B4B4),
    inverseOnSurface = Color(0xFF232323),
    outline = Color(0xFF8A9070),
    outlineVariant = Color(0xFF444444),
)
