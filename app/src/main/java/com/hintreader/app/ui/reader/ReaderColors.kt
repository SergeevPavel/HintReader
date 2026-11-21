package com.hintreader.app.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.hintreader.app.ui.theme.LocalDarkTheme

/**
 * Reading colours, chosen by the PM from candidates on the tablet (B-11): dim grey on dark grey
 * (5.9:1) and sepia (8.4:1). Softer than plain dark/light themes for long reading.
 */
internal data class ReaderColors(val background: Color, val text: Color)

@Composable
internal fun readerColors(): ReaderColors =
    if (LocalDarkTheme.current) ReaderColors(Color(0xFF232323), Color(0xFF9E9E9E))
    else ReaderColors(Color(0xFFF2E7D3), Color(0xFF4A3F33))
