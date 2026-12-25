package com.hintreader.app.catalog

import com.hintreader.app.library.CatalogOrigin
import com.hintreader.app.library.ImportResult
import com.hintreader.catalog.Catalog
import com.hintreader.catalog.CatalogDetails
import com.hintreader.catalog.CatalogError
import com.hintreader.catalog.CatalogException
import com.hintreader.catalog.CatalogFile
import com.hintreader.catalog.CatalogPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.concurrent.CountDownLatch

class DownloadsTest {

    @get:Rule val folder = TemporaryFolder()

    /** What the site does with a download; the other calls are not used here. */
    private var site: (File, (Long) -> Unit) -> Unit = { target, onProgress -> target.writeText("book"); onProgress(4) }
    private val imported = Collections.synchronizedList(mutableListOf<Triple<String, String, CatalogOrigin>>())
    private var result: () -> ImportResult = { ImportResult.Duplicate(BOOK) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val catalog = object : Catalog {
        override fun popular() = CatalogPage(emptyList(), null)
        override fun search(query: String) = popular()
        override fun byAuthor(authorId: Int) = popular()
        override fun byCategory(categoryId: Int) = popular()
        override fun page(next: String) = popular()
        override fun details(bookId: Int) = book(bookId)
        override fun cover(bookId: Int, target: File) = false
        override fun download(file: CatalogFile, target: File, onProgress: (Long) -> Unit) = site(target, onProgress)
    }

    private val downloads by lazy {
        Downloads(catalog, folder.root, scope, import = { stream, name, origin ->
            imported += Triple(stream.readBytes().decodeToString(), name, origin)
            result()
        }, log = {})
    }

    @After
    fun stop() = scope.cancel()

    private fun book(id: Int, epub: CatalogFile? = CatalogFile("u", 8)) =
        CatalogDetails(id, "Treasure Island", emptyList(), null, null, listOf("Adventure"), listOf("Sea stories"), epub)

    private fun waitFor(states: Map<Int, DownloadState>) = runBlocking { withTimeout(10_000) { downloads.states.first { it == states } } }

    @Test
    fun aFinishedDownloadIsInTheLibrary() {
        downloads.start(book(120))
        waitFor(emptyMap())
        assertEquals(listOf(Triple("book", "Treasure Island", CatalogOrigin(120, listOf("Adventure")))), imported)
        assertEquals("no files are left", emptyList<File>(), folder.root.listFiles()!!.toList())
    }

    @Test
    fun whatAnInterruptedDownloadLeftIsRemoved() {
        folder.newFile("book-7-1.epub").writeText("part")
        downloads.start(book(120))
        waitFor(emptyMap())
        assertEquals("book", imported.single().first)
        assertEquals(emptyList<File>(), folder.root.listFiles()!!.toList())
    }

    @Test
    fun aSecondTapDoesNotStartItAgain() {
        val finish = CountDownLatch(1)
        site = { target, onProgress -> onProgress(4); finish.await(); target.writeText("book") }
        downloads.start(book(120))
        waitFor(mapOf(120 to DownloadState.Running(4, 8)))
        downloads.start(book(120))
        finish.countDown()
        waitFor(emptyMap())
        assertEquals(1, imported.size)
    }

    @Test
    fun aCancelledDownloadCanBeStartedAgainAtOnce() {
        val cancelled = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        site = { _, onProgress ->
            onProgress(4)
            cancelled.await()
            try {
                onProgress(8)
            } finally {
                stopped.countDown()
            }
        }
        downloads.start(book(120))
        waitFor(mapOf(120 to DownloadState.Running(4, 8)))
        downloads.cancel(120)
        assertEquals(emptyMap<Int, DownloadState>(), downloads.states.value)

        val finish = CountDownLatch(1)
        site = { target, onProgress -> onProgress(2); finish.await(); target.writeText("again") }
        downloads.start(book(120))
        waitFor(mapOf(120 to DownloadState.Running(2, 8)))
        cancelled.countDown() // the first one only now notices that it is over
        stopped.await()
        assertEquals(mapOf(120 to DownloadState.Running(2, 8)), downloads.states.value)
        finish.countDown()
        waitFor(emptyMap())
        assertEquals(listOf("again"), imported.map { it.first })
    }

    @Test
    fun failuresAreShownAndCanBeTriedAgain() {
        site = { _, _ -> throw CatalogException(CatalogError.Network, "no network") }
        downloads.start(book(1))
        waitFor(mapOf(1 to DownloadState.Failed(CatalogError.Network)))
        site = { target, _ -> target.writeText("html") }
        result = { ImportResult.Invalid("not a book") }
        downloads.start(book(1))
        waitFor(mapOf(1 to DownloadState.Failed(CatalogError.BadAnswer)))
        result = { throw IOException("no space") }
        downloads.start(book(1))
        waitFor(mapOf(1 to DownloadState.Failed(CatalogError.Storage)))
        assertTrue(folder.root.listFiles()!!.isEmpty())
    }

    @Test
    fun aBookWithoutEpubIsNotDownloaded() {
        downloads.start(book(1, epub = null))
        assertEquals(emptyMap<Int, DownloadState>(), downloads.states.value)
    }

    private companion object {
        val BOOK = com.hintreader.app.data.BookEntity(
            id = 1, title = "T", authors = "", seriesName = null, seriesNumber = null, filePath = "", coverPath = null, fileHash = "h", fileSize = 1, addedAt = 0,
        )
    }
}
