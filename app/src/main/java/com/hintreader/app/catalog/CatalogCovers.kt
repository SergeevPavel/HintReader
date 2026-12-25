package com.hintreader.app.catalog

import com.hintreader.catalog.Catalog
import com.hintreader.catalog.CatalogException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

/** Covers of the books shown in the catalog, kept in the cache folder so that each is loaded once. */
class CatalogCovers(private val catalog: Catalog, private val dir: File) {

    /** A few at a time, as a browser does. */
    private val connections = Semaphore(4)

    /** The path of the picture; null if the book has none or it cannot be loaded now. */
    suspend fun path(bookId: Int): String? = withContext(Dispatchers.IO) {
        val file = File(dir, "$bookId.jpg")
        // An empty file stands for "has none".
        if (!file.exists()) connections.withPermit { if (!file.exists()) load(bookId, file) }
        file.path.takeIf { file.length() > 0 }
    }

    private fun load(bookId: Int, file: File) {
        dir.mkdirs()
        val part = File.createTempFile("cover", ".part", dir)
        try {
            if (!catalog.cover(bookId, part)) part.writeBytes(ByteArray(0))
            part.renameTo(file)
        } catch (e: CatalogException) {
            // Not now: the next time the book is shown.
        } finally {
            part.delete()
        }
    }

    /** Forgets the oldest pictures; the system clears the folder too when it needs space. */
    suspend fun trim() = withContext(Dispatchers.IO) {
        dir.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(MAX_FILES).forEach { it.delete() }
    }

    private companion object {
        const val MAX_FILES = 500 // about 25 KB each
    }
}
