package com.bookreader.app.reader.layout

import com.bookreader.app.reader.style.TocEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class TableOfContentsTest {

    /** Page i holds blocks 5i .. 5i+4 (one slice per block). */
    private fun pagination(pages: Int) = Pagination(
        (0 until pages).map { p -> Page((p * 5 until p * 5 + 5).map { TextSlice(it, 0, 1, 0, 1, 0, 0, 10) }) },
    )

    private val toc = listOf(
        TocEntry("Part one", 1, 0),
        TocEntry("Chapter 1", 2, 1),
        TocEntry("Chapter 2", 2, 12),
        TocEntry("Part two", 1, 21),
        TocEntry("Notes", 1, 40),
    )

    @Test
    fun topLevelEntriesWithPageNumbers() {
        assertEquals(
            listOf(TocItem("Part one", 0, 0), TocItem("Part two", 21, 4), TocItem("Notes", 40, 8)),
            tableOfContents(toc, pagination(10)),
        )
    }

    @Test
    fun shallowestLevelIsTopLevel() {
        val deep = listOf(TocEntry("A", 2, 0), TocEntry("A.1", 3, 6), TocEntry("B", 2, 10))
        assertEquals(listOf("A", "B"), tableOfContents(deep, pagination(5)).map { it.title })
    }

    @Test
    fun emptyToc() {
        assertEquals(emptyList<TocItem>(), tableOfContents(emptyList(), pagination(3)))
    }

    @Test
    fun currentEntryIsTheChapterOfThePagesFirstLine() {
        val items = tableOfContents(toc, pagination(10))
        assertEquals(0, currentTocIndex(items, pageStartBlock = 0))
        assertEquals(0, currentTocIndex(items, pageStartBlock = 20)) // page starts inside part one
        assertEquals(1, currentTocIndex(items, pageStartBlock = 25))
        assertEquals(2, currentTocIndex(items, pageStartBlock = 45))
        assertEquals(-1, currentTocIndex(listOf(TocItem("late", 5, 1)), pageStartBlock = 0)) // before the first chapter
    }

    @Test
    fun chapterWhoseFirstBlockHasNoSliceMapsToTheNextPage() {
        // Block 10 (e.g. a spacer dropped at the top of a page) is on no page; page 1 starts at block 11.
        val p = Pagination(
            listOf(
                Page(listOf(TextSlice(9, 0, 1, 0, 1, 0, 0, 10))),
                Page(listOf(TextSlice(11, 0, 1, 0, 1, 0, 0, 10))),
            ),
        )
        assertEquals(1, p.pageOfBlock(10))
        assertEquals(0, p.pageFor(Anchor(10, 0))) // why pageFor is not used for the TOC
        assertEquals(1, tableOfContents(listOf(TocEntry("Ch", 1, 10)), p).single().pageIndex)
    }
}
