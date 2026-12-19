package com.hintreader.app.reader.layout

import org.junit.Assert.assertEquals
import org.junit.Test

class SliderMarksTest {

    private fun book(parts: Int, chapters: Int, pages: Int) = buildList {
        repeat(parts) { p ->
            add(TocItem("Part $p", 0, (p * (chapters * pages + pages)), 0, hasChildren = true))
            repeat(chapters) { c -> add(TocItem("$c", 0, p * (chapters * pages + pages) + (c + 1) * pages, 1)) }
        }
    }

    @Test
    fun partsAreHeavierThanChapters() {
        val marks = sliderMarks(book(parts = 3, chapters = 5, pages = 10), pageCount = 180, trackDp = 350f)
        assertEquals(18, marks.size)
        assertEquals(listOf(0, 60, 120), marks.filter { it.weight == 1 }.map { it.pageIndex })
    }

    @Test
    fun crowdedChaptersAreLeftOut() {
        val book = book(parts = 6, chapters = 17, pages = 4)
        assertEquals(6, sliderMarks(book, pageCount = 432, trackDp = 350f).size)
        assertEquals("room for all on a wide track", 108, sliderMarks(book, pageCount = 432, trackDp = 900f).size)
    }

    @Test
    fun crowdedFlatBookHasNoMarks() {
        val flat = List(101) { TocItem("$it", it, it * 5) }
        assertEquals(emptyList<SliderMark>(), sliderMarks(flat, pageCount = 505, trackDp = 350f))
        assertEquals(setOf(0), sliderMarks(flat.take(12), pageCount = 60, trackDp = 350f).map { it.weight }.toSet())
    }

    @Test
    fun chapterOnOrNextToThePageOfItsPartIsNotMarkedTwice() {
        val items = listOf(TocItem("Part", 0, 100, 0, true), TocItem("I", 1, 100, 1), TocItem("II", 2, 101, 1), TocItem("III", 3, 150, 1))
        assertEquals(listOf(SliderMark(100, 1), SliderMark(150, 0)), sliderMarks(items, pageCount = 300, trackDp = 350f))
    }

    @Test
    fun noMarksWithoutContentsOrPages() {
        assertEquals(emptyList<SliderMark>(), sliderMarks(emptyList(), 100, 350f))
        assertEquals(emptyList<SliderMark>(), sliderMarks(listOf(TocItem("One", 0, 0)), 1, 350f))
    }
}
