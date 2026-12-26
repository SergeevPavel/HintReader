package com.hintreader.catalog

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.InetSocketAddress

/** Against a local server that gives shortened copies of real answers. */
class GutenbergCatalogTest {

    @get:Rule val folder = TemporaryFolder()

    private lateinit var server: HttpServer
    private val requests = mutableListOf<String>()
    private val agents = mutableSetOf<String>()
    private var answer: (HttpExchange) -> Unit = {}

    private val site get() = "http://localhost:${server.address.port}"
    private val catalog by lazy { GutenbergCatalog("Test/1.0", site) }

    @Before
    fun start() {
        server = HttpServer.create(InetSocketAddress("localhost", 0), 0)
        server.createContext("/") { exchange ->
            requests += exchange.requestURI.toString()
            agents += exchange.requestHeaders.getFirst("User-Agent")
            exchange.use { answer(it) }
        }
        server.start()
    }

    @After
    fun stop() = server.stop(0)

    private fun HttpExchange.send(body: ByteArray, status: Int = 200) {
        sendResponseHeaders(status, body.size.toLong())
        responseBody.write(body)
    }

    private fun answerWith(name: String) {
        val body = javaClass.getResourceAsStream("/opds/$name.xml")!!.readBytes()
        answer = { it.send(body) }
    }

    private fun errorOf(call: () -> Unit): CatalogError = assertThrows(CatalogException::class.java) { call() }.error

    @Test
    fun popularBooks() {
        answerWith("popular")
        val page = catalog.popular()
        assertEquals(CatalogBook(1342, "Pride and Prejudice", "Jane Austen"), page.books[0])
        assertEquals(listOf(1342, 84, 18637, 1184), page.books.map { it.id })
        assertEquals("a number of downloads is not an author", "", page.books[2].authors)
        assertEquals(listOf("/ebooks/search.opds/?query=l.en&sort_order=downloads"), requests)
        assertEquals(setOf("Test/1.0"), agents)

        catalog.page(page.next!!)
        assertEquals("/ebooks/search.opds/?sort_order=downloads&query=l.en&start_index=26", requests.last())
    }

    @Test
    fun searchAsksForEnglishBooks() {
        answerWith("search")
        val page = catalog.search(" treasure & island ")
        assertEquals("/ebooks/search.opds/?query=treasure+%26+island+l.en", requests.single())
        assertEquals("subtitles are left out", listOf("Treasure Island", "The Book of Buried Treasure"), page.books.map { it.title })
    }

    @Test
    fun nothingFound() {
        answerWith("nothing")
        assertEquals(CatalogPage(emptyList(), null), catalog.search("qqzzxxy"))
    }

    @Test
    fun booksInOtherLanguagesAreLeftOutOfAuthorsAndCategories() {
        answerWith("author")
        assertEquals(listOf(164, 3526), catalog.byAuthor(60).books.map { it.id })
        answerWith("category")
        assertEquals(listOf("The Wonderful Wizard of Oz", "Peter Pan: [Peter and Wendy]"), catalog.byCategory(644).books.map { it.title })
        assertEquals(listOf("/ebooks/author/60.opds?sort_order=downloads", "/ebooks/bookshelf/644.opds?sort_order=downloads"), requests)
    }

    @Test
    fun detailsOfABook() {
        answerWith("book")
        val book = catalog.details(120)
        assertEquals("Treasure Island", book.title)
        assertEquals("the illustrator is not an author", listOf(CatalogAuthor("Robert Louis Stevenson", 35)), book.authors)
        assertTrue(book.summary!!, book.summary!!.startsWith("\"Treasure Island\" by Robert Louis Stevenson is an adventure novel"))
        assertEquals(ReadingLevel(86.2f, "6th grade", "Easy to read"), book.readingLevel)
        assertEquals(listOf("Adventure", "Novels", "Classics of Literature", "British Literature"), book.categories)
        assertEquals("Sea stories", book.subjects.first())
        assertEquals("with pictures", CatalogFile("https://www.gutenberg.org/ebooks/120.epub3.images", 49452703), book.epub)
    }

    @Test
    fun theMainAuthorIsTheFirst() {
        val feed = """<feed xmlns="http://www.w3.org/2005/Atom"><title>The Count of Monte Cristo by Alexandre Dumas and Auguste Maquet</title>
            <entry><title>The Count of Monte Cristo</title><content type="xhtml"/>
            <author><name>Maquet, Auguste</name></author><author><name>Dumas, Alexandre</name></author></entry></feed>"""
        answer = { it.send(feed.toByteArray()) }
        assertEquals(listOf("Alexandre Dumas", "Auguste Maquet"), catalog.details(1184).authors.map { it.name })
    }

    @Test
    fun namesOfAuthors() {
        assertEquals("H. G. Wells", Opds.displayName("Wells, H. G. (Herbert George)"))
        assertEquals("Leo Tolstoy", Opds.displayName("Tolstoy, Leo, graf"))
        assertEquals("Plato", Opds.displayName("Plato"))
    }

    @Test
    fun downloadsAFileWithProgress() {
        val body = ByteArray(300_000) { it.toByte() }
        answer = { it.send(body) }
        val target = folder.newFile()
        val progress = mutableListOf<Long>()
        catalog.download(CatalogFile("$site/ebooks/1.epub3.images", 0), target) { progress += it }
        assertArrayEquals(body, target.readBytes())
        assertEquals(300_000L, progress.last())
        assertEquals(progress.sorted(), progress)
    }

    @Test
    fun downloadFollowsTheRedirectToTheFile() {
        answer = { exchange ->
            if (exchange.requestURI.path == "/ebooks/1.epub3.images") {
                exchange.responseHeaders.add("Location", "$site/cache/epub/1/pg1-images-3.epub")
                exchange.sendResponseHeaders(302, -1)
            } else {
                exchange.send(byteArrayOf(1, 2, 3))
            }
        }
        val target = folder.newFile()
        catalog.download(CatalogFile("$site/ebooks/1.epub3.images", 0), target) {}
        assertEquals(3, target.length())
    }

    @Test
    fun downloadIsStoppedByTheListener() {
        answer = { it.send(ByteArray(300_000)) }
        class Stop : RuntimeException()
        assertThrows(Stop::class.java) { catalog.download(CatalogFile("$site/a", 0), folder.newFile()) { throw Stop() } }
    }

    @Test
    fun anIncompleteFileIsAnError() {
        answer = { exchange ->
            exchange.sendResponseHeaders(200, 1000)
            exchange.responseBody.write(ByteArray(10))
            exchange.responseBody.flush()
            runCatching { exchange.close() }
        }
        errorOf { catalog.download(CatalogFile("$site/a", 0), folder.newFile()) {} }
    }

    @Test
    fun coverOrNone() {
        answer = { it.send(byteArrayOf(1)) }
        assertTrue(catalog.cover(120, folder.newFile()))
        assertEquals("/cache/epub/120/pg120.cover.medium.jpg", requests.single())
        answer = { it.send(ByteArray(0), 404) }
        assertFalse(catalog.cover(5, folder.newFile()))
    }

    @Test
    fun errorsAreTold() {
        answer = { it.send(ByteArray(0), 503) }
        assertEquals(CatalogError.Site, errorOf { catalog.popular() })
        answer = { it.send("<html><p>Hello</html>".toByteArray()) }
        assertEquals(CatalogError.BadAnswer, errorOf { catalog.popular() })
        assertEquals(CatalogError.BadAnswer, errorOf { catalog.download(CatalogFile("https://example.org/a.epub", 0), folder.newFile()) {} })
        server.stop(0)
        assertEquals(CatalogError.Network, errorOf { catalog.popular() })
    }

    @Test
    fun aBookWithoutEpub() {
        val feed = """<feed xmlns="http://www.w3.org/2005/Atom"><entry><title>Sound</title><content type="xhtml"><div xmlns="http://www.w3.org/1999/xhtml"><p>Category: Sound</p></div></content>
            <link type="audio/mpeg" rel="http://opds-spec.org/acquisition" href="/a.mp3"/></entry></feed>"""
        answer = { it.send(feed.toByteArray()) }
        val book = catalog.details(1)
        assertNull(book.epub)
        assertNull(book.summary)
        assertNull(book.readingLevel)
    }
}
