package com.hintreader.app.reader.layout

import com.hintreader.app.reader.style.TocEntry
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
    fun entriesWithLevelsAndPageNumbers() {
        assertEquals(
            listOf(
                TocItem("Part one", 0, 0, level = 0, hasChildren = true),
                TocItem("Chapter 1", 1, 0, level = 1),
                TocItem("Chapter 2", 12, 2, level = 1),
                TocItem("Part two", 21, 4),
                TocItem("Notes", 40, 8),
            ),
            tableOfContents(toc, pagination(10)),
        )
    }

    @Test
    fun levelsHaveNoGaps() {
        val deep = listOf(TocEntry("A", 2, 0), TocEntry("A.1", 5, 6), TocEntry("A.2", 4, 8), TocEntry("B", 2, 10), TocEntry("C", 1, 12))
        assertEquals(listOf(0, 1, 1, 0, 0), tableOfContents(deep, pagination(5)).map { it.level })
    }

    @Test
    fun singleNotesAreLeftOut() {
        val notes = toc + TocEntry("1", 2, 41) + TocEntry("2", 2, 43)
        val items = tableOfContents(notes, pagination(10), notesStart = 40)
        assertEquals("Notes", items.last().title)
        assertEquals(false, items.last().hasChildren)
        // A notes body without a title: its notes do not become children of the last chapter.
        val untitled = listOf(TocEntry("Chapter", 1, 0), TocEntry("1", 2, 41))
        assertEquals(listOf(TocItem("Chapter", 0, 0)), tableOfContents(untitled, pagination(10), notesStart = 40))
    }

    @Test
    fun pathLeadsToTheEntry() {
        val items = tableOfContents(toc, pagination(10))
        assertEquals(listOf(0, 2), tocPath(items, 2))
        assertEquals(listOf(3), tocPath(items, 3))
        assertEquals(emptyList<Int>(), tocPath(items, -1))
    }

    @Test
    fun closedEntriesHideEverythingBelowThem() {
        val three = listOf(
            TocEntry("Volume", 1, 0), TocEntry("Part", 2, 1), TocEntry("I", 3, 2), TocEntry("II", 3, 8),
            TocEntry("Part 2", 2, 12), TocEntry("I", 3, 13), TocEntry("Afterword", 1, 30),
        )
        val items = tableOfContents(three, pagination(10))
        assertEquals(listOf(0, 6), visibleTocRows(items, emptySet()))
        assertEquals(listOf(0, 1, 4, 6), visibleTocRows(items, setOf(0)))
        assertEquals(listOf(0, 1, 2, 3, 4, 6), visibleTocRows(items, tocPath(items, 3).toSet()))
        assertEquals("an open part in a closed volume stays hidden", listOf(0, 6), visibleTocRows(items, setOf(1)))
    }

    @Test
    fun emptyToc() {
        assertEquals(emptyList<TocItem>(), tableOfContents(emptyList(), pagination(3)))
    }

    @Test
    fun currentEntryIsTheChapterOfThePagesFirstLine() {
        val items = tableOfContents(toc, pagination(10))
        assertEquals(0, currentTocIndex(items, pageStartBlock = 0))
        assertEquals(1, currentTocIndex(items, pageStartBlock = 5)) // page starts inside chapter 1
        assertEquals(2, currentTocIndex(items, pageStartBlock = 20))
        assertEquals(3, currentTocIndex(items, pageStartBlock = 25))
        assertEquals(4, currentTocIndex(items, pageStartBlock = 45))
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
