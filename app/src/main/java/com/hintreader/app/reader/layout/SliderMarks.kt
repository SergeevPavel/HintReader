package com.hintreader.app.reader.layout

/**
 * A divider on the progress slider: where a chapter, part or volume starts. [weight] is the
 * number of levels below it: 0 for a chapter, 1 for a part, 2 for a volume with parts.
 */
data class SliderMark(val pageIndex: Int, val weight: Int)

/** Closer on average than this, the marks of a level would look like a solid band. */
private const val MIN_SPACING_DP = 5f
/** A lighter mark closer than this to a heavier one is left out: they would merge. */
private const val MIN_GAP_DP = 3f

/**
 * The dividers for a slider track [trackDp] wide: all levels of [items] when there is room for
 * them, otherwise only the upper ones, possibly none. One mark per page, the heaviest.
 */
fun sliderMarks(items: List<TocItem>, pageCount: Int, trackDp: Float): List<SliderMark> {
    if (pageCount <= 1 || items.isEmpty()) return emptyList()
    val weights = IntArray(items.size)
    for (i in items.indices.reversed()) {
        var child = i + 1
        while (child < items.size && items[child].level > items[i].level) {
            weights[i] = maxOf(weights[i], weights[child] + 1)
            child++
        }
    }
    val deepest = items.maxOf { it.level }
    val shown = (deepest downTo 0).firstOrNull { level -> items.count { it.level <= level } * MIN_SPACING_DP <= trackDp } ?: return emptyList()
    val marks = items.indices.filter { items[it].level <= shown }
        .groupBy { items[it].pageIndex }
        .map { (page, entries) -> SliderMark(page, entries.maxOf { weights[it] }) }
    val gapPages = MIN_GAP_DP / trackDp * (pageCount - 1)
    return marks.filter { mark ->
        marks.none { it.weight > mark.weight && kotlin.math.abs(it.pageIndex - mark.pageIndex) < gapPages }
    }
}
