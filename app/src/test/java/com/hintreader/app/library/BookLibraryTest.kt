package com.hintreader.app.library

import com.hintreader.app.data.BookEntity
import com.hintreader.epub.chapter
import com.hintreader.epub.epubOf
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BookLibraryTest {

    private class FakeStore : BookStore {
        val rows = mutableListOf<BookEntity>()
        override fun findByHash(hash: String) = rows.firstOrNull { it.fileHash == hash }
        override fun insert(book: BookEntity): Long {
            val id = rows.size + 1L
            rows += book.copy(id = id)
            return id
        }
        override fun delete(id: Long) { rows.removeAll { it.id == id } }
        override fun setGutenbergId(id: Long, gutenbergId: Int) { rows.replaceAll { if (it.id == id) it.copy(gutenbergId = gutenbergId) else it } }
    }

    private val root: File = Files.createTempDirectory("library-test").toFile()
    private val booksDir = File(root, "books")
    private val coversDir = File(root, "covers")
    private val store = FakeStore()
    private val library = BookLibrary(booksDir, coversDir, store, clock = { 1234L })

    @After
    fun cleanup() {
        root.deleteRecursively()
    }

    private fun fixture(name: String): ByteArray = javaClass.classLoader!!.getResourceAsStream(name)!!.readBytes()

    private fun zipped(name: String, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { it.putNextEntry(ZipEntry(name)); it.write(content); it.closeEntry() }
        return out.toByteArray()
    }

    private fun filesIn(dir: File): List<String> = dir.listFiles()?.map { it.name }?.sorted() ?: emptyList()

    @Test
    fun importsBookWithMetadataAndCover() {
        val result = library.import(fixture("constructs.fb2").inputStream(), "constructs.fb2")

        val book = (result as ImportResult.Imported).book
        assertEquals(1L, book.id)
        assertEquals("All Constructs", book.title)
        assertEquals("Alexander S. Pushkin, Anon", book.authors)
        assertEquals("Test Series", book.seriesName)
        assertEquals(3, book.seriesNumber)
        assertEquals(1234L, book.addedAt)
        assertNull(book.lastOpenedAt)
        assertEquals(64, book.fileHash.length)

        val file = File(book.filePath)
        assertEquals("${book.fileHash}.fb2", file.name)
        assertArrayEquals(fixture("constructs.fb2"), file.readBytes())
        assertEquals(file.length(), book.fileSize)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), File(book.coverPath!!).readBytes())
        assertTrue(book.coverPath.endsWith(".jpg"))
        assertEquals(listOf(file.name), filesIn(booksDir)) // no temp files left
    }

    @Test
    fun detailsAreReadFromTheStoredFileZippedOrNot() {
        for ((name, bytes) in listOf("plain.fb2" to fixture("constructs.fb2"), "zipped.fb2.zip" to zipped("book.fb2", fixture("constructs.fb2")))) {
            val lib = BookLibrary(File(root, "books-$name"), coversDir, FakeStore())
            val book = (lib.import(bytes.inputStream(), name) as ImportResult.Imported).book
            val details = lib.details(book)!!
            assertEquals(name, listOf("Short annotation."), details.annotation)
            assertEquals(listOf("Poetry"), details.genres)
            assertEquals("English", details.language)
        }
    }

    @Test
    fun detailsOfAMissingFileAreNull() {
        val book = (library.import(fixture("minimal.fb2").inputStream(), "a.fb2") as ImportResult.Imported).book
        File(book.filePath).delete()
        assertNull(library.details(book))
    }

    @Test
    fun keepsZipAsZip() {
        val zip = zipped("book.fb2", fixture("constructs.fb2"))
        val book = (library.import(zip.inputStream(), "book.fb2.zip") as ImportResult.Imported).book
        assertTrue(book.filePath.endsWith(".fb2.zip"))
        assertEquals("All Constructs", book.title)
        assertArrayEquals(zip, File(book.filePath).readBytes())
    }

    @Test
    fun importsEpubAsEpub() {
        val book = (library.import(epubOf(chapter("<h1>One</h1><p>Text.</p>"), cover = byteArrayOf(1, 2, 3)).inputStream(), "x.epub") as ImportResult.Imported).book
        assertEquals("T", book.title)
        assertEquals("Lewis Carroll", book.authors)
        assertTrue(book.filePath.endsWith(".epub"))
        assertArrayEquals(byteArrayOf(1, 2, 3), File(book.coverPath!!).readBytes())
        assertEquals(1, library.read(book).mainBody!!.sections.size)
    }

    @Test
    fun catalogBookKeepsItsNumberAndTheGenresOfTheCatalog() {
        val file = epubOf(chapter("<p>Text.</p>"))
        val book = (library.import(file.inputStream(), "x", CatalogOrigin(120, listOf("Adventure", "British Literature"))) as ImportResult.Imported).book
        assertEquals(120, book.gutenbergId)
        assertEquals("Adventure\nBritish Literature", book.genres)
    }

    @Test
    fun aBookAddedByHandIsRecognisedWhenDownloaded() {
        val file = epubOf(chapter("<p>Text.</p>"))
        library.import(file.inputStream(), "x")
        val result = library.import(file.inputStream(), "x", CatalogOrigin(120, emptyList()))
        assertEquals(120, (result as ImportResult.Duplicate).existing.gutenbergId)
        assertEquals(120, store.rows.single().gutenbergId)
    }

    @Test
    fun protectedEpubIsRefusedAsProtected() {
        val result = library.import(epubOf(chapter("<p>x</p>"), encryption = "http://www.w3.org/2001/04/xmlenc#aes128-cbc").inputStream(), "x.epub")
        assertTrue((result as ImportResult.Invalid).isProtected)
        assertEquals(emptyList<String>(), filesIn(booksDir))
    }

    @Test
    fun sameContentIsDuplicate() {
        val first = (library.import(fixture("minimal.fb2").inputStream(), "a.fb2") as ImportResult.Imported).book
        val second = library.import(fixture("minimal.fb2").inputStream(), "copy-with-other-name.fb2")

        assertEquals(ImportResult.Duplicate(first), second)
        assertEquals(1, store.rows.size)
        assertEquals(listOf(File(first.filePath).name), filesIn(booksDir))
    }

    @Test
    fun invalidFileLeavesNothingBehind() {
        val result = library.import("not xml".byteInputStream(), "broken.fb2")

        assertTrue(result is ImportResult.Invalid)
        assertTrue(store.rows.isEmpty())
        assertEquals(emptyList<String>(), filesIn(booksDir))
        assertEquals(emptyList<String>(), filesIn(coversDir))
    }

    @Test
    fun missingTitleFallsBackToFileName() {
        val xml = """<FictionBook><body><section><p>x</p></section></body></FictionBook>"""
        val book = (library.import(xml.byteInputStream(), "Untitled Book.fb2") as ImportResult.Imported).book
        assertEquals("Untitled Book", book.title)
        assertEquals("", book.authors)
        assertNull(book.coverPath)
    }

    @Test
    fun deleteRemovesRowAndFiles() {
        val book = (library.import(fixture("constructs.fb2").inputStream(), "c.fb2") as ImportResult.Imported).book
        library.delete(book)

        assertTrue(store.rows.isEmpty())
        assertFalse(File(book.filePath).exists())
        assertFalse(File(book.coverPath!!).exists())
    }

    @Test
    fun failedInsertRemovesCopiedFiles() {
        val failing = object : BookStore by store {
            override fun insert(book: BookEntity): Long = error("db down")
        }
        val lib = BookLibrary(booksDir, coversDir, failing)
        val error = runCatching { lib.import(fixture("constructs.fb2").inputStream(), "c.fb2") }.exceptionOrNull()

        assertEquals("db down", error?.message)
        assertEquals(emptyList<String>(), filesIn(booksDir))
        assertEquals(emptyList<String>(), filesIn(coversDir))
    }
}
