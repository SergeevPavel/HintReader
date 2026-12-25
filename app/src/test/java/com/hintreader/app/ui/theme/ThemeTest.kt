package com.hintreader.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeTest {

    @Test
    fun textIsReadableInTheLightTheme() = assertEquals(emptyList<String>(), hardToRead(LightColors))

    @Test
    fun textIsReadableInTheDarkTheme() = assertEquals(emptyList<String>(), hardToRead(DarkColors))

    /** Pairs of text and background with a contrast below 4.5, the least for small text. */
    private fun hardToRead(colors: ColorScheme) = with(colors) {
        val backgrounds = mapOf(
            "surface" to surface, "surfaceContainerLow" to surfaceContainerLow, "surfaceContainer" to surfaceContainer,
            "surfaceContainerHigh" to surfaceContainerHigh, "surfaceContainerHighest" to surfaceContainerHighest,
        )
        val texts = mapOf("onSurface" to onSurface, "onSurfaceVariant" to onSurfaceVariant)
        val coloured = mapOf("primary" to primary, "error" to error)
        // Text buttons and errors also stand on sheets, menus and dialogs, but not on the fields' colour.
        val pairs = texts.flatMap { (text, color) -> backgrounds.map { (name, background) -> Triple("$text on $name", color, background) } } +
            coloured.flatMap { (text, color) -> (backgrounds - "surfaceContainerHighest").map { (name, background) -> Triple("$text on $name", color, background) } } +
            listOf(
                Triple("onPrimary", onPrimary, primary), Triple("onPrimaryContainer", onPrimaryContainer, primaryContainer),
                Triple("onSecondaryContainer", onSecondaryContainer, secondaryContainer), Triple("onTertiaryContainer", onTertiaryContainer, tertiaryContainer),
                Triple("onError", onError, error), Triple("onErrorContainer", onErrorContainer, errorContainer),
                Triple("inverseOnSurface", inverseOnSurface, inverseSurface),
            )
        pairs.map { (name, text, background) -> name to contrast(text, background) }.filter { it.second < 4.5f }.map { (name, contrast) -> "$name: %.2f".format(contrast) }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
