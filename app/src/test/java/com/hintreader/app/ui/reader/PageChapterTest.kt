package com.hintreader.app.ui.reader

import com.hintreader.app.reader.layout.Page
import com.hintreader.app.reader.layout.PageGeometry
import com.hintreader.app.reader.layout.Pagination
import com.hintreader.app.reader.layout.TextSlice
import com.hintreader.app.reader.layout.chapterLabel
import com.hintreader.app.reader.layout.tableOfContents
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TocEntry
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which chapter a page belongs to (B-71). */
class PageChapterTest {

    private val toc = listOf(TocEntry("One", 1, 0), TocEntry("Two", 1, 12), TocEntry("Three", 1, 21), TocEntry("Four", 1, 23))

    /** Page i holds blocks 5i .. 5i+4. */
    private fun state(page: Int, opened: Int? = null) = ReaderState.Ready(
        title = "Book",
        book = StyledBook(emptyList(), toc, emptyMap(), emptyMap()),
        pagination = Pagination((0 until 6).map { p -> Page((p * 5 until p * 5 + 5).map { TextSlice(it, 0, 1, 0, 1, 0, 0, 10) }) }),
        geometry = PageGeometry(100, 100, 10f, 1f),
        pageIndex = page,
        openedChapter = opened,
    )

    private fun ReaderState.Ready.chapter() = chapterLabel(tableOfContents(book.toc, pagination), chapterBlock())

    @Test
    fun pageWithoutATitleContinuesItsChapter() {
        assertEquals("One", state(1).chapter())
        assertEquals("Two", state(3).chapter())
    }

    @Test
    fun titlePartwayDownThePageNamesThePage() {
        assertEquals("Two", state(2).chapter())
    }

    @Test
    fun lastOfSeveralTitlesNamesThePage() {
        assertEquals("Four", state(4).chapter())
    }

    @Test
    fun chapterOpenedFromTheContentsNamesItsPageOnly() {
        assertEquals("Three", state(4, opened = 21).chapter())
        assertEquals("another page, while dragging the slider", "Two", state(4, opened = 21).at(2).chapter())
        assertEquals("dragged back to where it was", "Three", state(4, opened = 21).at(4).chapter())
        assertEquals("not on the page any more", "Four", state(4, opened = 12).chapter())
    }
}
