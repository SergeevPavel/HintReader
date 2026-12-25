package com.hintreader.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Release migrations on the exported schemas (app/schemas): the PM's library must survive them. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    private val name = "migration-helper-test.db"

    /** v3 → v4: the unused block-index position columns go; books, positions and progress stay. */
    @Test
    fun dropsBlockPositionsAndKeepsBooks() {
        helper.createDatabase(name, 3).use { db ->
            db.execSQL(
                "INSERT INTO books (id, title, authors, seriesName, seriesNumber, filePath, coverPath, fileHash, fileSize, addedAt, " +
                    "lastOpenedAt, positionBlock, positionChar, positionOffset, positionContext, readingProgress) " +
                    "VALUES (7, 'War and Peace', 'Tolstoy', 'S', 2, '/books/h.fb2', '/covers/h.jpg', 'h', 123, 5, 9, 42, 3, 1000, 'abcdef', 0.25)",
            )
        }
        helper.runMigrationsAndValidate(name, 4, true).use { db ->
            db.query("SELECT * FROM books").use { c ->
                assertEquals(1, c.count)
                c.moveToFirst()
                assertFalse(c.columnNames.contains("positionBlock"))
                assertFalse(c.columnNames.contains("positionChar"))
                assertEquals(7L, c.getLong(c.getColumnIndexOrThrow("id")))
                assertEquals("War and Peace", c.getString(c.getColumnIndexOrThrow("title")))
                assertEquals("/covers/h.jpg", c.getString(c.getColumnIndexOrThrow("coverPath")))
                assertEquals(9L, c.getLong(c.getColumnIndexOrThrow("lastOpenedAt")))
                assertEquals(1000, c.getInt(c.getColumnIndexOrThrow("positionOffset")))
                assertEquals("abcdef", c.getString(c.getColumnIndexOrThrow("positionContext")))
                assertEquals(0.25f, c.getFloat(c.getColumnIndexOrThrow("readingProgress")), 0f)
            }
        }
    }

    /** v4 → v5: the empty lookup history appears; the library stays. */
    @Test
    fun addsLookupHistory() {
        helper.createDatabase(name, 4).use { db ->
            db.execSQL(
                "INSERT INTO books (id, title, authors, filePath, fileHash, fileSize, addedAt) " +
                    "VALUES (3, 'Alice', 'Carroll', '/books/a.fb2', 'a', 1, 2)",
            )
        }
        helper.runMigrationsAndValidate(name, 5, true).use { db ->
            db.query("SELECT title FROM books WHERE id = 3").use { c -> c.moveToFirst(); assertEquals("Alice", c.getString(0)) }
            db.query("SELECT COUNT(*) FROM lookups").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }

    /** v5 → v6: genres, unknown for the books already there, so that they are read from the files. */
    @Test
    fun addsGenresNotReadYet() {
        helper.createDatabase(name, 5).use { db ->
            db.execSQL(
                "INSERT INTO books (id, title, authors, filePath, fileHash, fileSize, addedAt, positionOffset) " +
                    "VALUES (3, 'Alice', 'Carroll', '/books/a.fb2', 'a', 1, 2, 500)",
            )
        }
        helper.runMigrationsAndValidate(name, 6, true).use { db ->
            db.query("SELECT title, genres, positionOffset FROM books WHERE id = 3").use { c ->
                c.moveToFirst()
                assertEquals("Alice", c.getString(0))
                assertTrue(c.isNull(1))
                assertEquals(500, c.getInt(2))
            }
        }
    }

    /** v6 → v7: the number in the catalog, none for the books already there. */
    @Test
    fun addsCatalogNumber() {
        helper.createDatabase(name, 6).use { db ->
            db.execSQL(
                "INSERT INTO books (id, title, authors, filePath, fileHash, fileSize, addedAt, genres) " +
                    "VALUES (3, 'Alice', 'Carroll', '/books/a.fb2', 'a', 1, 2, 'children')",
            )
        }
        helper.runMigrationsAndValidate(name, 7, true).use { db ->
            db.query("SELECT genres, gutenbergId FROM books WHERE id = 3").use { c ->
                c.moveToFirst()
                assertEquals("children", c.getString(0))
                assertTrue(c.isNull(1))
            }
        }
    }
}
