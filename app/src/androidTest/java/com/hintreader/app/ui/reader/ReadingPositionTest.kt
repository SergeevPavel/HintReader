package com.hintreader.app.ui.reader

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hintreader.app.data.AppDatabase
import com.hintreader.app.library.ImportResult
import com.hintreader.app.library.LibraryRepository
import com.hintreader.app.reader.layout.Anchor
import com.hintreader.app.reader.layout.PageGeometry
import com.hintreader.app.reader.layout.TestBooks
import com.hintreader.app.reader.position.PositionIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * End to end: open a book, turn pages, then open it with a fresh ViewModel (as after an app
 * restart) — the reader must come back to the same page, also at another page size.
 */
@RunWith(AndroidJUnit4::class)
class ReadingPositionTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val repository = LibraryRepository(context, db.books())
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val portrait = PageGeometry(1040, 1700, 40f, 2f, Locale.ENGLISH)
    private val landscape = PageGeometry(1840, 900, 40f, 2f, Locale.ENGLISH)
    private var bookId = 0L

    @After
    fun tearDown() {
        runBlocking { db.books().getById(bookId)?.let { repository.delete(it) } }
        saveScope.cancel()
        db.close()
    }

    private fun importBook(): Long = runBlocking {
        val xml = TestBooks.generateXml(seed = 3, chapters = 3, paragraphsPerChapter = 30, withImages = false)
        val result = repository.import(xml.byteInputStream(), "position-test.fb2")
        (result as ImportResult.Imported).book.id
    }

    /** Creates a ViewModel on the main thread and waits until the whole book is paginated. */
    private fun open(geometry: PageGeometry, cache: com.hintreader.app.reader.layout.PaginationCache? = null): ReaderViewModel = runBlocking {
        val vm = withContext(Dispatchers.Main) {
            ReaderViewModel(bookId, repository, saveScope, cache).also { it.onGeometry(geometry) }
        }
        withTimeout(30_000) { vm.state.first { it is ReaderState.Ready && it.complete } }
        vm
    }

    private val ReaderViewModel.ready get() = state.value as ReaderState.Ready

    private fun turn(vm: ReaderViewModel, pages: Int) = runBlocking {
        withContext(Dispatchers.Main) { repeat(pages) { vm.nextPage() } }
    }

    /** Waits until the position of [anchor] in [vm]'s book is stored. */
    private fun awaitSaved(vm: ReaderViewModel, anchor: Anchor) = runBlocking {
        val expected = PositionIndex(vm.ready.book).positionOf(anchor)
        withTimeout(5_000) {
            while (db.books().getById(bookId)!!.positionOffset != expected.offset) kotlinx.coroutines.delay(20)
        }
        assertEquals(expected.context, db.books().getById(bookId)!!.positionContext)
    }

    private fun awaitProgress() = runBlocking {
        withTimeout(5_000) { while (db.books().getById(bookId)!!.readingProgress == null) kotlinx.coroutines.delay(20) }
    }

    @Test
    fun reopensAtTheSavedPage() {
        bookId = importBook()
        val first = open(portrait)
        assertEquals("new book starts at the beginning", 0, first.ready.pageIndex)
        turn(first, 7)
        val page = first.ready.pageIndex
        val anchor = first.ready.pagination.pages[page].start
        assertEquals(7, page)
        awaitSaved(first, anchor)

        val reopened = open(portrait)
        assertEquals("same page after reopening", page, reopened.ready.pageIndex)
    }

    @Test
    fun savedPositionSurvivesAnotherPageSize() {
        bookId = importBook()
        val first = open(portrait)
        turn(first, 10)
        val anchor = first.ready.pagination.pages[first.ready.pageIndex].start
        awaitSaved(first, anchor)

        val wide = open(landscape)
        val page = wide.ready.pagination.pages[wide.ready.pageIndex]
        val next = wide.ready.pagination.pages.getOrNull(wide.ready.pageIndex + 1)
        assertTrue("landscape page contains the saved position", page.start <= anchor && (next == null || anchor < next.start))
    }

    @Test
    fun jumpFromTableOfContentsSavesPosition() {
        bookId = importBook()
        val vm = open(portrait)
        val items = com.hintreader.app.reader.layout.tableOfContents(vm.ready.book.toc, vm.ready.pagination)
        assertTrue("generated book has chapters", items.size >= 3)
        val target = items[2]
        runBlocking { withContext(Dispatchers.Main) { vm.goToPage(target.pageIndex) } }
        assertEquals(target.pageIndex, vm.ready.pageIndex)
        awaitSaved(vm, vm.ready.pagination.pages[target.pageIndex].start)

        assertEquals("reopens at the chapter", target.pageIndex, open(portrait).ready.pageIndex)
    }

    @Test
    fun previousPageAtStartStaysAtTheStart() {
        bookId = importBook()
        val vm = open(portrait)
        runBlocking { withContext(Dispatchers.Main) { vm.previousPage() } }
        assertEquals(0, vm.ready.pageIndex)
        awaitSaved(vm, Anchor.START)
    }

    /** Opening a book counts its first page as read, without a page turn (M2 QA F4). */
    @Test
    fun openingStoresTheProgressOfTheShownPage() {
        bookId = runBlocking {
            val xml = TestBooks.generateXml(seed = 5, chapters = 1, paragraphsPerChapter = 2, withImages = false)
            (repository.import(xml.byteInputStream(), "one-page-test.fb2") as ImportResult.Imported).book.id
        }
        val vm = open(portrait)
        awaitProgress()
        val expected = PositionIndex(vm.ready.book).positionOf(Anchor.START, vm.ready.pagination.pages[0].end)
        assertTrue("some of the book is read", expected.progress > 0f)
        assertEquals(expected.progress, db.books().getById(bookId)!!.readingProgress!!, 0f)
        assertEquals("position stays at the start", 0, db.books().getById(bookId)!!.positionOffset)
    }

    /** A position saved by M1 (block index) opens at its page and is converted to v3. */
    @Test
    fun legacyPositionIsConvertedOnOpen() {
        bookId = importBook()
        val probe = open(portrait)
        val anchor = probe.ready.pagination.pages[12].start
        awaitProgress() // the probe's own save on opening must not overwrite the legacy row
        runBlocking {
            withContext(Dispatchers.IO) {
                db.openHelper.writableDatabase.execSQL(
                    "UPDATE books SET positionBlock = ${anchor.blockIndex}, positionChar = ${anchor.charOffset}, " +
                        "positionOffset = NULL, positionContext = NULL, readingProgress = NULL WHERE id = $bookId",
                )
            }
        }
        val vm = open(portrait)
        assertEquals("opens at the legacy position", 12, vm.ready.pageIndex)
        awaitSaved(vm, anchor)
        assertEquals("reopens there from the v3 position", 12, open(portrait).ready.pageIndex)
    }

    /** A saved pagination is used on reopening (a deliberately short one proves it). */
    @Test
    fun reopeningUsesTheSavedPagination() {
        bookId = importBook()
        val dir = java.io.File(context.cacheDir, "pagination-test").apply { deleteRecursively() }
        val cache = com.hintreader.app.reader.layout.PaginationCache(dir, "test")
        val hash = db.books().getById(bookId)!!.fileHash
        val first = open(portrait, cache)
        assertTrue(first.ready.pagination.pageCount > 10)
        runBlocking { withTimeout(5_000) { while (dir.resolve(hash).listFiles().isNullOrEmpty()) kotlinx.coroutines.delay(20) } }
        assertEquals(first.ready.pagination.pages, cache.load(hash, first.ready.geometry, first.ready.book)!!.pages)

        val marker = com.hintreader.app.reader.layout.Pagination(first.ready.pagination.pages.take(3))
        cache.save(hash, first.ready.geometry, first.ready.book, marker)
        assertEquals("pagination from the cache", 3, open(portrait, cache).ready.pagination.pageCount)
        dir.deleteRecursively()
    }

    /** Changing the text size or font while reading re-paginates and keeps the reading position (T6a). */
    @Test
    fun textSettingsChangeKeepsThePosition() {
        bookId = importBook()
        val vm = open(portrait)
        turn(vm, 10)
        val anchor = vm.ready.pagination.pages[vm.ready.pageIndex].start
        for (g in listOf(portrait.copy(textSizePx = 56f), portrait.copy(textSizePx = 28f, fontId = "pt-serif"))) {
            runBlocking {
                withContext(Dispatchers.Main) { vm.onGeometry(g) }
                withTimeout(30_000) { vm.state.first { it is ReaderState.Ready && it.complete && it.geometry.textSizePx == g.textSizePx } }
            }
            val pages = vm.ready.pagination.pages
            val page = pages[vm.ready.pageIndex]
            val next = pages.getOrNull(vm.ready.pageIndex + 1)
            assertTrue("$g: the page holds the reading position", page.start <= anchor && (next == null || anchor < next.start))
        }
    }
}
