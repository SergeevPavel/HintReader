package com.hintreader.app.reader.layout

import com.hintreader.app.reader.style.TocEntry

/** A row of the table of contents: chapter title, its title block and first page (0-based). */
data class TocItem(val title: String, val blockIndex: Int, val pageIndex: Int)

/**
 * Table of contents for the current pagination: top-level entries only (M1) — the shallowest
 * depth present in [toc] — each with the page its title starts on.
 */
fun tableOfContents(toc: List<TocEntry>, pagination: Pagination): List<TocItem> {
    val topDepth = toc.minOfOrNull { it.depth } ?: return emptyList()
    return toc.filter { it.depth == topDepth }
        .map { TocItem(it.title, it.blockIndex, pagination.pageOfBlock(it.blockIndex)) }
}

/**
 * Index of the entry the page belongs to — the chapter of the page's first line, as in the
 * footer: the last entry whose title block is at or before [pageStartBlock]; -1 if none.
 */
fun currentTocIndex(items: List<TocItem>, pageStartBlock: Int): Int =
    items.indexOfLast { it.blockIndex <= pageStartBlock }
