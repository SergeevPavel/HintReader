package com.hintreader.app.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.hintreader.app.ui.theme.LocalDarkTheme

/**
 * Reading colours, chosen by the PM: the page from candidates on the tablet, dim grey on dark
 * grey (5.9:1) and sepia (8.4:1), softer than plain dark/light themes for long reading; the bars
 * from mockups, in the page's colours with a muted green as the only accent.
 */
internal data class ReaderColors(
    val background: Color,
    val text: Color,
    /** Behind a word being translated: translucent amber, the "hint" of the app icon. */
    val highlight: Color,
    /** The footer and the page number. */
    val muted: Color,
    /** Between a bar and the page. */
    val hairline: Color,
    /** The slider: the read portion. */
    val accent: Color,
    /** The slider: the portion not read yet. */
    val track: Color,
)

private val Light = ReaderColors(
    background = Color(0xFFF2E7D3),
    text = Color(0xFF4A3F33),
    highlight = Color(0x80E8B04A),
    muted = Color(0xFF6B5D4C),
    hairline = Color(0xFFD3C3A6),
    accent = Color(0xFF75794F),
    track = Color(0xFFD5C9AA),
)

/** The accent is dimmer than the text, so the slider does not draw the eye in a dark room. */
private val Dark = ReaderColors(
    background = Color(0xFF232323),
    text = Color(0xFF9E9E9E),
    highlight = Color(0x66C8902E),
    muted = Color(0xFF949494),
    hairline = Color(0xFF3D3D3D),
    accent = Color(0xFF777C5C),
    track = Color(0xFF444444),
)

@Composable
internal fun readerColors(): ReaderColors = if (LocalDarkTheme.current) Dark else Light
