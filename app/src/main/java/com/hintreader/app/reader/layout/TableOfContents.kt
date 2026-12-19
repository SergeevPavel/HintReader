package com.hintreader.app.reader.layout

import com.hintreader.app.reader.style.TocEntry

/**
 * A row of the table of contents: chapter title, its title block and first page (0-based).
 * [level] is 0 for the top level; a row's children follow it, one level deeper.
 */
data class TocItem(
    val title: String,
    val blockIndex: Int,
    val pageIndex: Int,
    val level: Int = 0,
    val hasChildren: Boolean = false,
)

/**
 * Table of contents for the current pagination: every entry with its level and the page its
 * title starts on. Levels have no gaps (an entry is at most one level below the one it belongs
 * to, whatever the depths in the file). Single notes (below the top level from [notesStart] on)
 * are left out: only the title of the notes is listed.
 */
fun tableOfContents(toc: List<TocEntry>, pagination: Pagination, notesStart: Int = Int.MAX_VALUE): List<TocItem> {
    val entries = toc.filter { it.blockIndex < notesStart || it.depth == 1 }
    val open = ArrayDeque<Int>() // depths of the entries the current one is inside
    val levels = entries.map { entry ->
        while (open.isNotEmpty() && open.last() >= entry.depth) open.removeLast()
        open.size.also { open.addLast(entry.depth) }
    }
    return entries.mapIndexed { i, entry ->
        TocItem(
            title = entry.title,
            blockIndex = entry.blockIndex,
            pageIndex = pagination.pageOfBlock(entry.blockIndex),
            level = levels[i],
            hasChildren = i + 1 < levels.size && levels[i + 1] > levels[i],
        )
    }
}

/**
 * Index of the entry [block] belongs to: the last one whose title block is at or before it;
 * -1 if none.
 */
fun currentTocIndex(items: List<TocItem>, block: Int): Int =
    items.indexOfLast { it.blockIndex <= block }

/** The entries [index] is inside, outermost first, and [index] itself; empty for -1. */
fun tocPath(items: List<TocItem>, index: Int): List<Int> {
    if (index !in items.indices) return emptyList()
    val path = ArrayDeque(listOf(index))
    for (i in index - 1 downTo 0) {
        if (items[i].level < items[path.first()].level) path.addFirst(i)
    }
    return path
}

/** Indices of the rows shown when only the entries in [expanded] are open. */
fun visibleTocRows(items: List<TocItem>, expanded: Set<Int>): List<Int> {
    val rows = mutableListOf<Int>()
    var hiddenBelow = Int.MAX_VALUE // level of the closed entry we are inside
    items.forEachIndexed { i, item ->
        if (item.level > hiddenBelow) return@forEachIndexed
        rows += i
        hiddenBelow = if (item.hasChildren && i !in expanded) item.level else Int.MAX_VALUE
    }
    return rows
}

/**
 * Name of the chapter [block] is in, for the footer and the bottom bar: the chapter after the
 * short name of its part ("PART TWO · VII I Go to Bristol"); null before the first entry.
 */
fun chapterLabel(items: List<TocItem>, block: Int): String? {
    val path = tocPath(items, currentTocIndex(items, block)).map { items[it].title }
    val chapter = path.lastOrNull() ?: return null
    val part = path.getOrNull(path.size - 2)?.let(::shortPartName) ?: return chapter
    return "$part · $chapter"
}

/** "PART ONE—The Old Buccaneer" → "PART ONE"; null when no short name is left: the chapter matters more. */
private fun shortPartName(title: String): String? =
    title.split('—', '–', ':', '.', '\n').first().trim().takeIf { it.isNotEmpty() && it.length <= MAX_PART_NAME }

private const val MAX_PART_NAME = 20
