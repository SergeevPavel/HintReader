package com.hintreader.app.ui.reader

/** Outcome of releasing a page drag (B-10). */
enum class Turn { Next, Previous, Stay }

/**
 * A release completes the turn when the page was dragged past a third of the width, or flung
 * (faster than [flingVelocity] px/s) in the direction it was dragged; otherwise the page
 * springs back. [offset] < 0: dragged left (towards the next page).
 */
fun pageTurn(offset: Float, velocity: Float, width: Float, flingVelocity: Float): Turn = when {
    offset < 0f && (offset <= -width / 3f || velocity <= -flingVelocity) -> Turn.Next
    offset > 0f && (offset >= width / 3f || velocity >= flingVelocity) -> Turn.Previous
    else -> Turn.Stay
}

/**
 * The page offset after a drag step of [delta] px from [offset]: the page follows the finger
 * up to a whole page; towards a missing neighbour (first/last page) it moves only a little,
 * with resistance, and springs back on release.
 */
fun dragOffset(offset: Float, delta: Float, width: Float, hasNext: Boolean, hasPrevious: Boolean): Float {
    val target = offset + delta
    val blocked = (target < 0f && !hasNext) || (target > 0f && !hasPrevious)
    if (!blocked) return target.coerceIn(if (hasNext) -width else 0f, if (hasPrevious) width else 0f)
    val limit = width * RUBBER_BAND
    return (offset + delta * RUBBER_BAND_FACTOR).coerceIn(-limit, limit)
}

private const val RUBBER_BAND = 0.15f
private const val RUBBER_BAND_FACTOR = 0.3f
