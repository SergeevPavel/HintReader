package com.hintreader.app.ui.reader

/**
 * How far to move the page up so that the pressed word's line ([lineBottom], px from the top of
 * the page area) stays [gap] above the dictionary sheet (B-41). The sheet's top ([sheetTop]) is
 * followed while it slides in and out, so the page moves with it; an expanded sheet counts as
 * half height ([height] / 2), so the page does not run off when the reader expands it. A word
 * above the sheet does not move the page.
 */
internal fun wordShift(lineBottom: Float, gap: Float, sheetTop: Float, height: Float): Float =
    (lineBottom + gap - maxOf(sheetTop, height / 2)).coerceAtLeast(0f)
