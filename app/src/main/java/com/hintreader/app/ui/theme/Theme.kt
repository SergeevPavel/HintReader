package com.hintreader.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Whether the app is in its dark theme (the setting, not the device's mode). */
val LocalDarkTheme = staticCompositionLocalOf { false }

/**
 * The whole app in the colours of the reading page (`ReaderColors`), so that nothing changes the
 * light: not opening a book, nor a sheet over the page. Unlike there, `primary` is a darker green:
 * it is the background of buttons with text on it. `secondary` is the reader's accent (progress).
 */
@Composable
fun HintReaderTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
    }
}

internal val LightColors = lightColorScheme(
    primary = Color(0xFF5A5E3A),
    onPrimary = Color(0xFFF8F1E2),
    primaryContainer = Color(0xFFD9D3B0),
    onPrimaryContainer = Color(0xFF4A3F33),
    inversePrimary = Color(0xFFB5BA94),
    secondary = Color(0xFF75794F),
    onSecondary = Color(0xFFF8F1E2),
    secondaryContainer = Color(0xFFD9D3B0),
    onSecondaryContainer = Color(0xFF4A3F33),
    tertiary = Color(0xFF7D5A1C),
    onTertiary = Color(0xFFF8F1E2),
    tertiaryContainer = Color(0xFFEBD3A0),
    onTertiaryContainer = Color(0xFF4A3F33),
    error = Color(0xFF97392C),
    onError = Color(0xFFF8F1E2),
    errorContainer = Color(0xFFE9C6B4),
    onErrorContainer = Color(0xFF5E2116),
    background = Color(0xFFF2E7D3),
    onBackground = Color(0xFF4A3F33),
    surface = Color(0xFFF2E7D3),
    onSurface = Color(0xFF4A3F33),
    surfaceVariant = Color(0xFFE8DBC1),
    onSurfaceVariant = Color(0xFF6B5D4C),
    surfaceTint = Color(0xFF5A5E3A),
    surfaceBright = Color(0xFFF2E7D3),
    surfaceDim = Color(0xFFE3D6BB),
    surfaceContainerLowest = Color(0xFFF5EBD9),
    surfaceContainerLow = Color(0xFFEFE3CD),
    surfaceContainer = Color(0xFFEBDFC8),
    surfaceContainerHigh = Color(0xFFEBDFC8),
    surfaceContainerHighest = Color(0xFFE8DBC1),
    inverseSurface = Color(0xFF4A3F33),
    inverseOnSurface = Color(0xFFF2E7D3),
    outline = Color(0xFF75794F),
    outlineVariant = Color(0xFFD3C3A6),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF959B7B),
    onPrimary = Color(0xFF1E1E1E),
    primaryContainer = Color(0xFF3E4234),
    onPrimaryContainer = Color(0xFFB4B4B4),
    inversePrimary = Color(0xFF5A5E3A),
    secondary = Color(0xFF8A9070),
    onSecondary = Color(0xFF1E1E1E),
    secondaryContainer = Color(0xFF3E4234),
    onSecondaryContainer = Color(0xFFB4B4B4),
    tertiary = Color(0xFFC49A55),
    onTertiary = Color(0xFF1E1E1E),
    tertiaryContainer = Color(0xFF4A3D25),
    onTertiaryContainer = Color(0xFFC8BBA0),
    error = Color(0xFFCF8E80),
    onError = Color(0xFF1E1E1E),
    errorContainer = Color(0xFF55302A),
    onErrorContainer = Color(0xFFDDB9B0),
    background = Color(0xFF232323),
    onBackground = Color(0xFFB4B4B4),
    surface = Color(0xFF232323),
    onSurface = Color(0xFFB4B4B4),
    surfaceVariant = Color(0xFF2F2F2F),
    onSurfaceVariant = Color(0xFFA0A0A0),
    surfaceTint = Color(0xFF959B7B),
    surfaceBright = Color(0xFF363636),
    surfaceDim = Color(0xFF1E1E1E),
    surfaceContainerLowest = Color(0xFF1E1E1E),
    surfaceContainerLow = Color(0xFF272727),
    surfaceContainer = Color(0xFF2A2A2A),
    surfaceContainerHigh = Color(0xFF2F2F2F),
    surfaceContainerHighest = Color(0xFF363636),
    inverseSurface = Color(0xFFB4B4B4),
    inverseOnSurface = Color(0xFF232323),
    outline = Color(0xFF8A9070),
    outlineVariant = Color(0xFF444444),
)
