package com.hintreader.app.reader.style

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterAtTest {
    private val book = StyledBook(
        blocks = emptyList(),
        toc = listOf(TocEntry("One", 1, 5), TocEntry("One.A", 2, 9), TocEntry("Two", 1, 20)),
        anchors = emptyMap(),
        images = emptyMap(),
    )

    @Test
    fun findsEnclosingChapter() {
        assertNull(book.chapterAt(0))
        assertEquals("One", book.chapterAt(5))
        assertEquals("One", book.chapterAt(8))
        assertEquals("One.A", book.chapterAt(9))
        assertEquals("One.A", book.chapterAt(19))
        assertEquals("Two", book.chapterAt(1000))
    }

    @Test
    fun emptyToc() {
        assertNull(book.copy(toc = emptyList()).chapterAt(3))
    }
}
