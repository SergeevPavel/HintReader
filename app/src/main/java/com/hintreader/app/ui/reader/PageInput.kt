package com.hintreader.app.ui.reader

/** "Go to page" input (1-based, as shown) → page index, or null if it is not a page of the book. */
fun parsePageInput(input: String, pageCount: Int): Int? {
    val number = input.trim().toIntOrNull() ?: return null
    return (number - 1).takeIf { it in 0 until pageCount }
}

/** Slider position (0..1) → page index; the ends are the first and last page. */
fun pageAtFraction(fraction: Float, pageCount: Int): Int =
    if (pageCount <= 1) 0 else Math.round(fraction.coerceIn(0f, 1f) * (pageCount - 1))

fun fractionOfPage(pageIndex: Int, pageCount: Int): Float =
    if (pageCount <= 1) 0f else pageIndex.toFloat() / (pageCount - 1)
