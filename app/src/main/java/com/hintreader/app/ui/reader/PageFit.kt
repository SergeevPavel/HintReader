package com.hintreader.app.ui.reader

import androidx.compose.ui.geometry.Offset

/** Smaller than this the text is unreadable: on very low screens the bars cover a little instead. */
private const val MIN_SCALE = 0.5f

/**
 * How the page is drawn: as it is, or smaller, so that all of it is seen between the reader's
 * bars (B-72). Only the drawing changes: the page keeps its lines. A point of the page is drawn
 * at ([left], [top]) + [scale] × point, in the page area.
 */
internal data class PageFit(val scale: Float, val left: Float, val top: Float) {
    /** The point of the page under a touch at [touch]. */
    fun toPage(touch: Offset) = Offset((touch.x - left) / scale, (touch.y - top) / scale)

    /** Where [y] of the page is drawn. */
    fun toScreenY(y: Float): Float = top + y * scale

    companion object {
        val Full = PageFit(1f, 0f, 0f)
    }
}

/**
 * The fit of a page [width] × [height] px between [top] and [bottom], in its middle; [progress]
 * 0 (full size) to 1 (between the bars) while the bars open or close.
 */
internal fun pageFit(width: Float, height: Float, top: Float, bottom: Float, progress: Float): PageFit {
    if (progress <= 0f || width <= 0f || height <= 0f) return PageFit.Full
    val fitted = ((bottom - top) / height).coerceIn(MIN_SCALE, 1f)
    val scale = 1f + (fitted - 1f) * progress
    return PageFit(scale, left = width * (1f - scale) / 2f, top = top * progress)
}
