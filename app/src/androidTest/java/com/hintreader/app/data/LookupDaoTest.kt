package com.hintreader.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LookupDaoTest {

    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        AppDatabase::class.java,
    ).build()
    private val books = db.books()
    private val lookups = db.lookups()

    @After
    fun close() = db.close()

    private val bookId = books.insert(
        BookEntity(
            title = "Alice", authors = "Lewis Carroll", seriesName = null, seriesNumber = null,
            filePath = "/x/a", coverPath = null, fileHash = "a", fileSize = 1, addedAt = 1,
        ),
    )

    private fun lookup(word: String, at: Long, book: Long? = bookId) = LookupEntity(
        lookedUpAt = at, word = word, headwords = "$word\nother", translation = "перевод",
        sentence = "The $word here.", wordStart = 4, wordEnd = 4 + word.length,
        bookId = book, bookTitle = "Alice", bookAuthors = "Lewis Carroll",
        positionOffset = 10, positionContext = "abc",
    )

    @Test
    fun newestFirstAndCount() = runBlocking {
        lookups.insert(lookup("old", 1))
        lookups.insert(lookup("new", 3))
        lookups.insert(lookup("mid", 2))
        assertEquals(listOf("new", "mid", "old"), lookups.observeAll().first().map { it.word })
        assertEquals(3, lookups.observeCount().first())
        assertEquals(listOf("new", "other"), lookups.observeAll().first().first().headwordList)
    }

    @Test
    fun deleteOneAndAll() = runBlocking {
        val a = lookups.insert(lookup("a", 1))
        lookups.insert(lookup("b", 2))
        lookups.delete(a)
        assertEquals(listOf("b"), lookups.observeAll().first().map { it.word })
        lookups.deleteAll()
        assertEquals(0, lookups.observeCount().first())
    }

    @Test
    fun deletingTheBookKeepsItsLookups() = runBlocking {
        val id = lookups.insert(lookup("w", 1))
        books.delete(bookId)
        val kept = lookups.getById(id)!!
        assertNull(kept.bookId)
        assertEquals("Alice", kept.bookTitle)
    }

    @Test
    fun aiAnswerIsSaved() {
        val id = lookups.insert(lookup("w", 1))
        lookups.saveAiAnswer(id, "ответ", "model-x")
        assertEquals("ответ", lookups.getById(id)!!.aiAnswer)
        assertEquals("model-x", lookups.getById(id)!!.aiModel)
    }
}
