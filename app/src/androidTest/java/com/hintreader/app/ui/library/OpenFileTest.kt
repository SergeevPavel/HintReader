package com.hintreader.app.ui.library

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hintreader.app.data.AppDatabase
import com.hintreader.app.library.LibraryRepository
import com.hintreader.app.settings.Settings
import com.hintreader.app.reader.layout.TestBooks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** A file from another app (M2 T12): imported or found in the library, then opened. */
@RunWith(AndroidJUnit4::class)
class OpenFileTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val repository = LibraryRepository(context, db.books())
    private val dir = File(context.cacheDir, "open-file-test").apply { mkdirs() }

    @After
    fun tearDown() {
        runBlocking { db.books().observeAll().first().forEach { repository.delete(it) } }
        db.close()
        dir.deleteRecursively()
    }

    private fun file(name: String, content: String): Uri = Uri.fromFile(File(dir, name).apply { writeText(content) })

    private fun openAndWait(viewModel: LibraryViewModel, uri: Uri): LibraryMessage = runBlocking {
        withContext(Dispatchers.Main) { viewModel.open(uri) }
        withTimeout(10_000) { viewModel.messages.first() }
    }

    @Test
    fun aNewFileIsImportedAndOpenedAndTheSameFileOpensTheSameBook() {
        val viewModel = LibraryViewModel(repository, Settings(context))
        val uri = file("open-test.fb2", TestBooks.generateXml(seed = 7, chapters = 1, paragraphsPerChapter = 5, withImages = false))
        val first = openAndWait(viewModel, uri)
        assertTrue("opened: $first", first is LibraryMessage.Open)
        assertEquals(first, openAndWait(viewModel, uri))
        assertEquals("imported once", 1, runBlocking { db.books().observeAll().first() }.size)
    }

    @Test
    fun aFileThatIsNotABookIsReported() {
        val viewModel = LibraryViewModel(repository, Settings(context))
        assertEquals(LibraryMessage.NotABook("broken.fb2"), openAndWait(viewModel, file("broken.fb2", "not xml at all")))
    }
}
