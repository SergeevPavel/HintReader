package com.hintreader.app.ui.reader

import kotlin.math.roundToInt

/** Screens narrower than this (dp) are phones: they get [PHONE_MARGIN_DP] side margins. */
private const val PHONE_WIDTH_DP = 600f
private const val PHONE_MARGIN_DP = 16f
private const val TABLET_MARGIN_DP = 40f

/** The longest line, in em of the reading text (~70 characters); wider screens centre it. */
private const val MAX_COLUMN_EM = 36f

/**
 * Side margin of the page, px, for a page area [widthPx] wide (B-51, PM 2026-11-28): 16 dp on
 * phones, 40 dp on tablets (the baseline tablet's page is unchanged); on wide screens (tablets
 * in landscape, foldables, phones in landscape) larger, so that the column is at most
 * [MAX_COLUMN_EM] em of [textSizePx] and sits in the middle.
 */
fun sideMargin(widthPx: Int, density: Float, textSizePx: Float): Int {
    val base = (if (widthPx / density < PHONE_WIDTH_DP) PHONE_MARGIN_DP else TABLET_MARGIN_DP) * density
    val centred = (widthPx - MAX_COLUMN_EM * textSizePx) / 2f
    return maxOf(base, centred).roundToInt()
}
