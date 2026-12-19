package com.hintreader.app.reader.layout

import com.hintreader.app.settings.FontIds
import java.util.Locale
import kotlin.math.roundToInt

/** Reading position: block index in the styled book and character offset in that block. */
data class Anchor(val blockIndex: Int, val charOffset: Int) : Comparable<Anchor> {
    override fun compareTo(other: Anchor): Int =
        compareValuesBy(this, other, Anchor::blockIndex, Anchor::charOffset)

    companion object {
        val START = Anchor(0, 0)
    }
}

/**
 * Page content area and text settings. All sizes in pixels.
 * [widthPx]/[heightPx] exclude page margins (the renderer adds them).
 */
data class PageGeometry(
    val widthPx: Int,
    val heightPx: Int,
    val textSizePx: Float,
    val density: Float,
    val locale: Locale = Locale.getDefault(),
    val lineSpacingMultiplier: Float = 1.35f,
    /** Reading font (`FontIds` / `ReaderFonts`). */
    val fontId: String = FontIds.DEFAULT,
) {
    /** `em` → px (1 em = base text size). */
    fun em(value: Float): Int = (value * textSizePx).roundToInt()
}

/** A piece of one block placed on a page. [top]/[left] are relative to the content area. */
sealed interface Slice {
    val blockIndex: Int
    val top: Int
    val height: Int
}

/** Lines `[lineStart, lineEnd)` of a text block's layout; chars `[charStart, charEnd)`. */
data class TextSlice(
    override val blockIndex: Int,
    val lineStart: Int,
    val lineEnd: Int,
    val charStart: Int,
    val charEnd: Int,
    val left: Int,
    override val top: Int,
    override val height: Int,
) : Slice

data class ImageSlice(
    override val blockIndex: Int,
    val left: Int,
    override val top: Int,
    val width: Int,
    override val height: Int,
) : Slice

data class Page(val slices: List<Slice>) {
    val start: Anchor
        get() = when (val first = slices.firstOrNull()) {
            is TextSlice -> Anchor(first.blockIndex, first.charStart)
            is ImageSlice -> Anchor(first.blockIndex, 0)
            null -> Anchor.START
        }

    /** The last block on the page (also when only a part of it is here). */
    val lastBlock: Int get() = slices.lastOrNull()?.blockIndex ?: 0

    /** Just after the last thing on the page (the next page's start, for a text page). */
    val end: Anchor
        get() = when (val last = slices.lastOrNull()) {
            is TextSlice -> Anchor(last.blockIndex, last.charEnd)
            is ImageSlice -> Anchor(last.blockIndex + 1, 0)
            null -> Anchor.START
        }
}

/** Result of paginating a whole book. Always has at least one page. */
class Pagination(pages: List<Page>) {
    val pages: List<Page> = pages.ifEmpty { listOf(Page(emptyList())) }
    val pageCount: Int get() = pages.size

    /**
     * Index of the first page showing block [blockIndex] or a later one. Unlike [pageFor], also
     * right for blocks that have no slice (e.g. a spacer dropped at the top of a page).
     */
    fun pageOfBlock(blockIndex: Int): Int {
        var lo = 0
        var hi = pages.lastIndex
        while (lo < hi) {
            val mid = (lo + hi) / 2
            val last = pages[mid].slices.lastOrNull()?.blockIndex ?: -1
            if (last >= blockIndex) hi = mid else lo = mid + 1
        }
        return lo
    }

    /** Index of the page containing [anchor] (the last page starting at or before it). */
    fun pageFor(anchor: Anchor): Int {
        var lo = 0
        var hi = pages.lastIndex
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (pages[mid].start <= anchor) lo = mid else hi = mid - 1
        }
        return lo
    }
}
