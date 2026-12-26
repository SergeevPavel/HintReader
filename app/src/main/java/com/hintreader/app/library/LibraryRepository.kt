package com.hintreader.app.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.hintreader.app.data.BookDao
import com.hintreader.app.data.BookEntity
import com.hintreader.app.reader.layout.PaginationCache
import com.hintreader.app.reader.position.BookPosition
import com.hintreader.book.Book
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Android-facing entry point to the library: Room + app-private files. */
class LibraryRepository(
    private val context: Context,
    private val dao: BookDao,
    /** Deleted together with a book; null in tests. */
    private val paginationCache: PaginationCache? = null,
) {

    private val library = BookLibrary(
        booksDir = File(context.filesDir, "books"),
        coversDir = File(context.filesDir, "covers"),
        store = object : BookStore {
            override fun findByHash(hash: String) = dao.findByHash(hash)
            override fun insert(book: BookEntity) = dao.insert(book)
            override fun delete(id: Long) = dao.delete(id)
            override fun setGutenbergId(id: Long, gutenbergId: Int) = dao.setGutenbergId(id, gutenbergId)
        },
    )

    val books: Flow<List<BookEntity>> = dao.observeAll()

    suspend fun getBook(id: Long): BookEntity? = withContext(Dispatchers.IO) { dao.getById(id) }

    /** Imports a document picked with the system file picker. */
    suspend fun import(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val name = displayName(uri)
        val stream = try {
            context.contentResolver.openInputStream(uri)
        } catch (e: Exception) {
            null
        } ?: return@withContext ImportResult.Invalid("Cannot open $name")
        import(stream, name)
    }

    suspend fun import(source: InputStream, fileName: String, origin: CatalogOrigin? = null): ImportResult = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        val result = try {
            library.import(source, fileName, origin)
        } catch (e: IOException) {
            ImportResult.Invalid("Cannot read $fileName: ${e.message}")
        }
        Log.i(TAG, "Import '$fileName': ${result.describe()} in ${(System.nanoTime() - start) / 1_000_000} ms")
        result
    }

    /** Books added before the library kept genres get them from their files. */
    suspend fun readMissingGenres() = withContext(Dispatchers.IO) {
        val books = dao.withoutGenres()
        for (book in books) dao.setGenres(book.id, library.genres(book))
        if (books.isNotEmpty()) Log.i(TAG, "Genres read for ${books.size} books")
    }

    /** Description details of a stored book (details screen); null if unreadable. */
    suspend fun details(book: BookEntity): BookDetails? = withContext(Dispatchers.IO) { library.details(book) }

    /** The parsed book, for the reader. @throws com.hintreader.book.BookParseException if it cannot be read. */
    suspend fun read(book: BookEntity): Book = withContext(Dispatchers.IO) { library.read(book) }

    suspend fun savePosition(id: Long, position: BookPosition) =
        withContext(Dispatchers.IO) { dao.savePosition(id, position.offset, position.context, position.progress) }

    suspend fun markOpened(id: Long) = withContext(Dispatchers.IO) { dao.markOpened(id, System.currentTimeMillis()) }

    suspend fun delete(book: BookEntity) = withContext(Dispatchers.IO) {
        library.delete(book)
        paginationCache?.delete(book.fileHash)
    }

    /** User-visible file name of a picker document. */
    fun displayName(uri: Uri): String =
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (e: Exception) {
            null
        } ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')

    private fun ImportResult.describe() = when (this) {
        is ImportResult.Imported -> "imported #${book.id} \"${book.title}\""
        is ImportResult.Duplicate -> "duplicate of #${existing.id}"
        is ImportResult.Invalid -> "invalid ($reason)"
    }

    private companion object {
        const val TAG = "Library"
    }
}
