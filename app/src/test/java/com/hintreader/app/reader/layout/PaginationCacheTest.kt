package com.hintreader.app.reader.layout

import com.hintreader.app.reader.style.BlockStyle
import com.hintreader.app.reader.style.ImageBlock
import com.hintreader.app.reader.style.Role
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TextBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.Locale

class PaginationCacheTest {

    @get:Rule val tmp = TemporaryFolder()

    private val book = StyledBook(
        listOf(
            TextBlock("Первый абзац книги.", emptyList(), Role.Paragraph, BlockStyle()),
            ImageBlock("img", null, Role.Image, BlockStyle()),
            TextBlock("Второй абзац.", emptyList(), Role.Paragraph, BlockStyle()),
        ),
        emptyList(), emptyMap(), emptyMap(),
    )
    private val geometry = PageGeometry(1040, 1700, 36f, 2f, Locale.forLanguageTag("ru"))
    private val pagination = Pagination(
        listOf(
            Page(listOf(TextSlice(0, 0, 1, 0, 19, 0, 0, 50), ImageSlice(1, 10, 60, 300, 200))),
            Page(listOf(TextSlice(2, 0, 1, 0, 13, 0, 0, 50))),
        ),
    )

    private fun cache(environment: String = "app1-android1", max: Int = 4) = PaginationCache(tmp.root, environment, max)

    @Test
    fun roundTrip() {
        cache().save("hash", geometry, book, pagination)
        assertEquals(pagination.pages, cache().load("hash", geometry, book)!!.pages)
    }

    @Test
    fun otherGeometryEnvironmentOrBookMiss() {
        cache().save("hash", geometry, book, pagination)
        assertNull("text size", cache().load("hash", geometry.copy(textSizePx = 40f), book))
        assertNull("page size", cache().load("hash", geometry.copy(heightPx = 900), book))
        assertNull("font", cache().load("hash", geometry.copy(fontId = "literata"), book))
        assertNull("new app install", cache("app2-android1").load("hash", geometry, book))
        assertNull("other book", cache().load("other", geometry, book))
        assertNull("restyled book", cache().load("hash", geometry, book.copy(blocks = book.blocks.dropLast(1))))
    }

    @Test
    fun slicesThatDoNotFitTheBookAreRejected() {
        val wrong = Pagination(listOf(Page(listOf(TextSlice(1, 0, 1, 0, 5, 0, 0, 50))))) // block 1 is an image
        cache().save("hash", geometry, book, wrong)
        assertNull(cache().load("hash", geometry, book))
        val tooLong = Pagination(listOf(Page(listOf(TextSlice(2, 0, 1, 0, 99, 0, 0, 50)))))
        cache().save("hash", geometry, book, tooLong)
        assertNull(cache().load("hash", geometry, book))
    }

    @Test
    fun corruptFileIsIgnoredAndRemoved() {
        cache().save("hash", geometry, book, pagination)
        val file = tmp.root.resolve("hash").listFiles()!!.single()
        file.writeBytes(file.readBytes().copyOf(file.length().toInt() / 2))
        assertNull(cache().load("hash", geometry, book))
        assertFalse(file.exists())
    }

    @Test
    fun keepsTheMostRecentPaginationsPerBook() {
        val c = cache(max = 2)
        for ((i, size) in listOf(30f, 32f, 34f).withIndex()) {
            c.save("hash", geometry.copy(textSizePx = size), book, pagination)
            Thread.sleep(20L * (i + 1)) // distinct modification times
        }
        assertEquals(2, tmp.root.resolve("hash").listFiles()!!.size)
        assertNull("oldest dropped", c.load("hash", geometry.copy(textSizePx = 30f), book))
    }

    @Test
    fun deleteRemovesTheBook() {
        cache().save("hash", geometry, book, pagination)
        cache().delete("hash")
        assertFalse(tmp.root.resolve("hash").exists())
    }
}
