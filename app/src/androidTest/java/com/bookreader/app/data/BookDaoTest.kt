package com.bookreader.app.data

import android.database.sqlite.SQLiteConstraintException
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
class BookDaoTest {

    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        AppDatabase::class.java,
    ).build()
    private val dao = db.books()

    @After
    fun close() = db.close()

    private fun book(hash: String, addedAt: Long) = BookEntity(
        title = hash, authors = "", seriesName = null, seriesNumber = null,
        filePath = "/x/$hash", coverPath = null, fileHash = hash, fileSize = 1, addedAt = addedAt,
    )

    @Test
    fun ordersLastOpenedFirstThenNewest() = runBlocking {
        val old = dao.insert(book("old", addedAt = 1))
        val opened = dao.insert(book("opened", addedAt = 2))
        val newest = dao.insert(book("newest", addedAt = 3))
        dao.markOpened(opened, time = 10)

        assertEquals(listOf(opened, newest, old), dao.observeAll().first().map { it.id })
    }

    @Test(expected = SQLiteConstraintException::class)
    fun hashIsUnique() {
        dao.insert(book("same", 1))
        dao.insert(book("same", 2))
    }

    @Test
    fun findAndDelete() {
        val id = dao.insert(book("h", 1))
        assertEquals(id, dao.findByHash("h")?.id)
        dao.delete(id)
        assertNull(dao.getById(id))
    }

    @Test
    fun savesPosition() {
        val id = dao.insert(book("p", 1))
        assertEquals(0, dao.getById(id)!!.positionBlock)
        dao.savePosition(id, block = 12, offset = 345)
        val saved = dao.getById(id)!!
        assertEquals(12, saved.positionBlock)
        assertEquals(345, saved.positionChar)
    }
}
