package com.bookreader.app.ui.reader

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bookreader.app.data.AppDatabase
import com.bookreader.app.library.ImportResult
import com.bookreader.app.library.LibraryRepository
import com.bookreader.app.reader.layout.PageGeometry
import com.bookreader.app.reader.layout.TestBooks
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

    /** Creates a ViewModel on the main thread and waits until it is Ready. */
    private fun open(geometry: PageGeometry): ReaderViewModel = runBlocking {
        val vm = withContext(Dispatchers.Main) {
            ReaderViewModel(bookId, repository, saveScope).also { it.onGeometry(geometry) }
        }
        withTimeout(30_000) { vm.state.first { it is ReaderState.Ready } }
        vm
    }

    private val ReaderViewModel.ready get() = state.value as ReaderState.Ready

    private fun turn(vm: ReaderViewModel, pages: Int) = runBlocking {
        withContext(Dispatchers.Main) { repeat(pages) { vm.nextPage() } }
    }

    /** Waits for queued position writes. */
    private fun awaitSaved(expectedBlock: Int) = runBlocking {
        withTimeout(5_000) {
            while (db.books().getById(bookId)!!.positionBlock != expectedBlock) kotlinx.coroutines.delay(20)
        }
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
        awaitSaved(anchor.blockIndex)
        assertEquals(anchor.charOffset, db.books().getById(bookId)!!.positionChar)

        val reopened = open(portrait)
        assertEquals("same page after reopening", page, reopened.ready.pageIndex)
    }

    @Test
    fun savedPositionSurvivesAnotherPageSize() {
        bookId = importBook()
        val first = open(portrait)
        turn(first, 10)
        val anchor = first.ready.pagination.pages[first.ready.pageIndex].start
        awaitSaved(anchor.blockIndex)

        val wide = open(landscape)
        val page = wide.ready.pagination.pages[wide.ready.pageIndex]
        val next = wide.ready.pagination.pages.getOrNull(wide.ready.pageIndex + 1)
        assertTrue("landscape page contains the saved position", page.start <= anchor && (next == null || anchor < next.start))
    }

    @Test
    fun jumpFromTableOfContentsSavesPosition() {
        bookId = importBook()
        val vm = open(portrait)
        val items = com.bookreader.app.reader.layout.tableOfContents(vm.ready.book.toc, vm.ready.pagination)
        assertTrue("generated book has chapters", items.size >= 3)
        val target = items[2]
        runBlocking { withContext(Dispatchers.Main) { vm.goToPage(target.pageIndex) } }
        assertEquals(target.pageIndex, vm.ready.pageIndex)
        awaitSaved(vm.ready.pagination.pages[target.pageIndex].start.blockIndex)

        assertEquals("reopens at the chapter", target.pageIndex, open(portrait).ready.pageIndex)
    }

    @Test
    fun previousPageAtStartDoesNotSave() {
        bookId = importBook()
        val vm = open(portrait)
        runBlocking { withContext(Dispatchers.Main) { vm.previousPage() } }
        assertEquals(0, vm.ready.pageIndex)
        assertEquals(0, db.books().getById(bookId)!!.positionBlock)
    }
}
