package com.hintreader.app.library

import com.hintreader.app.data.BookEntity
import com.hintreader.book.Book
import com.hintreader.book.BookImage
import com.hintreader.book.BookParseException
import com.hintreader.book.BookParser
import com.hintreader.book.ImagePolicy
import com.hintreader.book.ParseOptions
import com.hintreader.book.ProtectedBookException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest

/** Persistence needed by [BookLibrary]; implemented by Room in the app and by a fake in tests. */
interface BookStore {
    fun findByHash(hash: String): BookEntity?
    fun insert(book: BookEntity): Long
    fun delete(id: Long)
    fun setGutenbergId(id: Long, gutenbergId: Int)
}

/** What the catalog says about a downloaded book. [genres]: see [genresOf]. */
data class CatalogOrigin(val gutenbergId: Int, val genres: List<String>)

sealed interface ImportResult {
    data class Imported(val book: BookEntity) : ImportResult
    data class Duplicate(val existing: BookEntity) : ImportResult
    /** [isProtected]: a book, but encrypted (DRM). */
    data class Invalid(val reason: String, val isProtected: Boolean = false) : ImportResult
}

/**
 * Library file management, independent of Android (unit-tested on the JVM).
 *
 * Import: copy the source into [booksDir] while hashing it → skip if a book with the same
 * content exists → parse metadata → save cover into [coversDir] → insert.
 * Blocking; call from a background thread.
 */
class BookLibrary(
    private val booksDir: File,
    private val coversDir: File,
    private val store: BookStore,
    private val parser: BookParser = bookParser(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /**
     * @param fileName user-visible name of the source, used as a fallback title.
     * @param origin of a book from the catalog; its genres are clearer than those in the file.
     */
    fun import(source: InputStream, fileName: String, origin: CatalogOrigin? = null): ImportResult {
        booksDir.mkdirs()
        val temp = File.createTempFile("import-", ".tmp", booksDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            DigestInputStream(source, digest).use { input -> temp.outputStream().use { input.copyTo(it) } }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }

            store.findByHash(hash)?.let { existing ->
                if (origin == null) return ImportResult.Duplicate(existing)
                store.setGutenbergId(existing.id, origin.gutenbergId)
                return ImportResult.Duplicate(existing.copy(gutenbergId = origin.gutenbergId))
            }

            val parsed = try {
                parser.parse(temp, METADATA_ONLY)
            } catch (e: BookParseException) {
                return ImportResult.Invalid(e.message ?: "Not a readable book", isProtected = e is ProtectedBookException)
            }

            val file = File(booksDir, "$hash.${extensionOf(temp)}")
            val cover = parsed.coverImage?.let { saveCover(hash, it) } // before the file it is read from moves
            if (!temp.renameTo(file)) temp.copyTo(file, overwrite = true)

            val d = parsed.description
            val entity = BookEntity(
                title = d.title.ifBlank { fileName.substringBefore('.').ifBlank { fileName } },
                authors = d.authors.map { it.displayName }.filter { it.isNotBlank() }.joinToString(", "),
                seriesName = d.sequence?.name,
                seriesNumber = d.sequence?.number,
                filePath = file.absolutePath,
                coverPath = cover?.absolutePath,
                fileHash = hash,
                fileSize = file.length(),
                addedAt = clock(),
                genres = storedGenres(origin?.genres?.takeIf { genresOf(it) != setOf(Genre.Other) } ?: d.genres),
                gutenbergId = origin?.gutenbergId,
            )
            return try {
                ImportResult.Imported(entity.copy(id = store.insert(entity)))
            } catch (e: Exception) {
                file.delete()
                cover?.delete()
                throw e
            }
        } finally {
            temp.delete()
        }
    }

    /**
     * Details from the stored file's description (details screen); null if the file is gone or
     * no longer readable. Bodies and images are skipped: fast even for large books.
     */
    fun details(book: BookEntity): BookDetails? = try {
        BookDetails.of(parser.parse(File(book.filePath), DESCRIPTION_ONLY).description)
    } catch (e: BookParseException) {
        null
    }

    /** Genres from the stored file, for the database; none if it cannot be read. */
    fun genres(book: BookEntity): String = try {
        storedGenres(parser.parse(File(book.filePath), DESCRIPTION_ONLY).description.genres)
    } catch (e: BookParseException) {
        ""
    }

    /** The whole book, for the reader. @throws BookParseException if it cannot be read. */
    fun read(book: BookEntity): Book = parser.parse(File(book.filePath))

    /** Removes the book's row and its files. */
    fun delete(book: BookEntity) {
        store.delete(book.id)
        File(book.filePath).delete()
        book.coverPath?.let { File(it).delete() }
    }

    private fun saveCover(hash: String, image: BookImage): File? {
        val data = image.read()?.takeIf { it.isNotEmpty() } ?: return null
        coversDir.mkdirs()
        val ext = when (image.contentType.lowercase()) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/gif" -> "gif"
            else -> "img"
        }
        return File(coversDir, "$hash.$ext").apply { writeBytes(data) }
    }

    private companion object {
        val METADATA_ONLY = ParseOptions(readText = false, images = ImagePolicy.CoverOnly)
        val DESCRIPTION_ONLY = ParseOptions(readText = false, images = ImagePolicy.None)
    }
}
