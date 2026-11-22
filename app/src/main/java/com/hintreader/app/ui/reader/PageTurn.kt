package com.hintreader.app.ui.reader

/*
 * Slide page turn (B-10) as a pager: the screen shows one continuous position `scroll`, in
 * pages (12.3 = page 12 moved 0.3 of the width to the left, page 13 beside it). A drag moves
 * it, a release animates it to a whole page. Everything here is plain math for JVM tests.
 */

/** How far past the first/last page the reader can pull, in pages, and how stiffly. */
private const val RUBBER_BAND = 0.15f
private const val RUBBER_BAND_FACTOR = 0.3f

/** A slow release turns the page once it was dragged this far (pages; PM: ⅓ was too long). */
private const val TURN_THRESHOLD = 0.15f

/**
 * The position after the finger moved [dxPx] (> 0: right, towards the previous page) on a page
 * [width] px wide. Past the first page (0) or the last ([lastPage]) it moves with resistance,
 * at most [RUBBER_BAND] of a page.
 */
fun dragScroll(scroll: Float, dxPx: Float, width: Float, lastPage: Int): Float {
    val delta = -dxPx / width
    val next = scroll + delta
    val outward = (next < 0f && delta < 0f) || (next > lastPage && delta > 0f)
    val moved = if (outward) scroll + delta * RUBBER_BAND_FACTOR else next
    return moved.coerceIn(-RUBBER_BAND, lastPage + RUBBER_BAND)
}

/**
 * The page a release settles on. [from] is the page the gesture started on (the target of a
 * turn it interrupted); [dragged] is how far this gesture moved the pages (pages, > 0: towards
 * the next page); [velocityPx] is the finger's velocity (px/s, < 0: towards the next page).
 * A fling faster than [flingVelocityPx], or a slow drag past [TURN_THRESHOLD] of the width,
 * turns one page from [from] in its direction; otherwise the pages settle on [from].
 */
fun settlePage(dragged: Float, from: Int, velocityPx: Float, flingVelocityPx: Float, lastPage: Int): Int {
    // Relative to [from], not to the pages under the finger: each flick is one page, even when
    // it starts before the previous turn has arrived (fast flicking through a book).
    val target = when {
        velocityPx <= -flingVelocityPx -> from + 1
        velocityPx >= flingVelocityPx -> from - 1
        dragged >= TURN_THRESHOLD -> from + 1
        dragged <= -TURN_THRESHOLD -> from - 1
        else -> from
    }
    return target.coerceIn(0, lastPage)
}
