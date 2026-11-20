package com.bookreader.app.library

import com.bookreader.app.data.BookEntity
import com.bookreader.fb2.BinaryPolicy
import com.bookreader.fb2.Fb2ParseException
import com.bookreader.fb2.Fb2ParseOptions
import com.bookreader.fb2.Fb2Parser
import com.bookreader.fb2.PullFb2Parser
import com.bookreader.fb2.model.Binary
import java.io.File
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest

/** Persistence needed by [BookLibrary]; implemented by Room in the app and by a fake in tests. */
interface BookStore {
    fun findByHash(hash: String): BookEntity?
    fun insert(book: BookEntity): Long
    fun delete(id: Long)
}

sealed interface ImportResult {
    data class Imported(val book: BookEntity) : ImportResult
    data class Duplicate(val existing: BookEntity) : ImportResult
    data class Invalid(val reason: String) : ImportResult
}

/**
 * Library file management, independent of Android (unit-tested on the JVM).
 *
 * Import: copy the source into [booksDir] while hashing it → skip if a book with the same
 * content exists → parse metadata (FB2 or FB2.zip) → save cover into [coversDir] → insert.
 * Blocking; call from a background thread.
 */
class BookLibrary(
    private val booksDir: File,
    private val coversDir: File,
    private val store: BookStore,
    private val parser: Fb2Parser = PullFb2Parser(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** @param fileName user-visible name of the source, used as a fallback title. */
    fun import(source: InputStream, fileName: String): ImportResult {
        booksDir.mkdirs()
        val temp = File.createTempFile("import-", ".tmp", booksDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            DigestInputStream(source, digest).use { input -> temp.outputStream().use { input.copyTo(it) } }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }

            store.findByHash(hash)?.let { return ImportResult.Duplicate(it) }

            val fb2 = try {
                temp.inputStream().use { parser.parse(it, METADATA_ONLY) }
            } catch (e: Fb2ParseException) {
                return ImportResult.Invalid(e.message ?: "Not an FB2 book")
            }

            val file = File(booksDir, "$hash.${if (isZip(temp)) "fb2.zip" else "fb2"}")
            if (!temp.renameTo(file)) temp.copyTo(file, overwrite = true)
            val cover = fb2.coverImage?.let { saveCover(hash, it) }

            val d = fb2.description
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

    /** Removes the book's row and its files. */
    fun delete(book: BookEntity) {
        store.delete(book.id)
        File(book.filePath).delete()
        book.coverPath?.let { File(it).delete() }
    }

    private fun saveCover(hash: String, image: Binary): File? {
        if (image.data.isEmpty()) return null
        coversDir.mkdirs()
        val ext = when (image.contentType.lowercase()) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/gif" -> "gif"
            else -> "img"
        }
        return File(coversDir, "$hash.$ext").apply { writeBytes(image.data) }
    }

    private fun isZip(file: File): Boolean = file.inputStream().use { input ->
        val head = ByteArray(4)
        input.read(head) == 4 && head[0] == 0x50.toByte() && head[1] == 0x4B.toByte() &&
            head[2] == 0x03.toByte() && head[3] == 0x04.toByte()
    }

    private companion object {
        val METADATA_ONLY = Fb2ParseOptions(readBodies = false, binaries = BinaryPolicy.CoverOnly)
    }
}
