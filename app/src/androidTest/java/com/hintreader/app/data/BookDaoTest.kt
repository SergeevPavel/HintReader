package com.hintreader.app.data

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
        assertNull(dao.getById(id)!!.positionOffset)
        dao.savePosition(id, offset = 345, context = "abc", progress = 0.25f)
        val saved = dao.getById(id)!!
        assertEquals(345, saved.positionOffset)
        assertEquals("abc", saved.positionContext)
        assertEquals(0.25f, saved.readingProgress!!, 0f)
    }

    /** A v2 database (M1) keeps its books and legacy positions; the new columns start empty. */
    @Test
    fun migratesFromVersion2() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test.db"
        context.deleteDatabase(name)
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null).use { v2 ->
            // Schema exactly as Room created it for version 2.
            v2.execSQL(
                "CREATE TABLE IF NOT EXISTS `books` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                    "`authors` TEXT NOT NULL, `seriesName` TEXT, `seriesNumber` INTEGER, `filePath` TEXT NOT NULL, `coverPath` TEXT, " +
                    "`fileHash` TEXT NOT NULL, `fileSize` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `lastOpenedAt` INTEGER, " +
                    "`positionBlock` INTEGER NOT NULL DEFAULT 0, `positionChar` INTEGER NOT NULL DEFAULT 0)",
            )
            v2.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_books_fileHash` ON `books` (`fileHash`)")
            v2.execSQL(
                "INSERT INTO books (title, authors, filePath, fileHash, fileSize, addedAt, positionBlock, positionChar) " +
                    "VALUES ('Old', 'A', '/x/old', 'h', 1, 5, 42, 7)",
            )
            v2.version = 2
        }
        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .build()
        try {
            val book = migrated.books().findByHash("h")!!
            assertEquals("Old", book.title)
            assertEquals(42, book.positionBlock)
            assertEquals(7, book.positionChar)
            assertNull(book.positionOffset)
            assertNull(book.positionContext)
            assertNull(book.readingProgress)
        } finally {
            migrated.close()
            context.deleteDatabase(name)
        }
    }
}
