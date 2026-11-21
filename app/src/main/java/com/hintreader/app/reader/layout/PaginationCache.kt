package com.hintreader.app.reader.layout

import com.hintreader.app.reader.style.ImageBlock
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TextBlock
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Paginations saved between app runs (M2 T3): reopening a book needs no layout at all.
 *
 * Stored per book (`<dir>/<fileHash>/<key digest>.bin`) for a key of everything that moves
 * page breaks: the page geometry and text settings, plus [environment] — the app build and the
 * Android build (fonts, text engine). Any app install therefore starts with an empty cache, so
 * changes to the parser, styler or paginator can never meet a stale pagination. A loaded
 * pagination is also checked against the book (block kinds, text lengths) before use.
 *
 * Plain files, no Android types: unit-tested on the JVM. Blocking; call off the main thread.
 */
class PaginationCache(
    private val dir: File,
    private val environment: String,
    private val maxPerBook: Int = 4,
) {

    fun load(bookHash: String, geometry: PageGeometry, book: StyledBook): Pagination? {
        val key = key(geometry)
        val file = fileFor(bookHash, key)
        if (!file.exists()) return null
        val pages = try {
            DataInputStream(file.inputStream().buffered()).use { read(it, key, book) }
        } catch (e: IOException) {
            null
        } catch (e: RuntimeException) {
            null
        }
        if (pages == null) {
            file.delete()
            return null
        }
        file.setLastModified(System.currentTimeMillis()) // recently used: kept by trim()
        return Pagination(pages)
    }

    fun save(bookHash: String, geometry: PageGeometry, book: StyledBook, pagination: Pagination) {
        val key = key(geometry)
        val bookDir = File(dir, bookHash).apply { mkdirs() }
        val target = fileFor(bookHash, key)
        val temp = File(bookDir, target.name + ".tmp")
        try {
            DataOutputStream(temp.outputStream().buffered()).use { write(it, key, book, pagination) }
            if (!temp.renameTo(target)) temp.delete()
        } catch (e: IOException) {
            temp.delete()
            return
        }
        trim(bookDir)
    }

    /** Removes every pagination of a book (when it is deleted from the library). */
    fun delete(bookHash: String) {
        File(dir, bookHash).deleteRecursively()
    }

    private fun trim(bookDir: File) {
        val files = bookDir.listFiles { f -> f.name.endsWith(".bin") }.orEmpty().sortedByDescending { it.lastModified() }
        files.drop(maxPerBook).forEach { it.delete() }
        bookDir.listFiles { f -> f.name.endsWith(".tmp") }.orEmpty().forEach { it.delete() }
    }

    private fun key(g: PageGeometry): String =
        "$FORMAT|$environment|${g.widthPx}x${g.heightPx}|${g.textSizePx}|${g.density}|${g.locale.toLanguageTag()}|${g.lineSpacingMultiplier}|${g.fontId}"

    private fun fileFor(bookHash: String, key: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        return File(File(dir, bookHash), digest.take(12).joinToString("") { "%02x".format(it) } + ".bin")
    }

    private fun write(out: DataOutputStream, key: String, book: StyledBook, pagination: Pagination) {
        out.writeUTF(key)
        out.writeInt(book.blocks.size)
        out.writeInt(pagination.pageCount)
        for (page in pagination.pages) {
            out.writeInt(page.slices.size)
            for (s in page.slices) when (s) {
                is TextSlice -> {
                    out.writeByte(TEXT)
                    for (v in intArrayOf(s.blockIndex, s.lineStart, s.lineEnd, s.charStart, s.charEnd, s.left, s.top, s.height)) out.writeInt(v)
                }
                is ImageSlice -> {
                    out.writeByte(IMAGE)
                    for (v in intArrayOf(s.blockIndex, s.left, s.top, s.width, s.height)) out.writeInt(v)
                }
            }
        }
    }

    /** The pages, or null if the file is for another key or does not fit [book]. */
    private fun read(input: DataInputStream, key: String, book: StyledBook): List<Page>? {
        if (input.readUTF() != key) return null
        val blocks = book.blocks
        if (input.readInt() != blocks.size) return null
        val pageCount = input.readInt()
        if (pageCount !in 1..MAX_PAGES) return null
        val pages = ArrayList<Page>(pageCount)
        repeat(pageCount) {
            val sliceCount = input.readInt()
            if (sliceCount !in 0..MAX_SLICES) return null
            val slices = ArrayList<Slice>(sliceCount)
            repeat(sliceCount) {
                when (input.readByte().toInt()) {
                    TEXT -> {
                        val s = TextSlice(input.readInt(), input.readInt(), input.readInt(), input.readInt(), input.readInt(), input.readInt(), input.readInt(), input.readInt())
                        val text = (blocks.getOrNull(s.blockIndex) as? TextBlock)?.text ?: return null
                        if (s.lineStart < 0 || s.lineEnd <= s.lineStart || s.charStart < 0 || s.charEnd < s.charStart || s.charEnd > text.length) return null
                        slices += s
                    }
                    IMAGE -> {
                        val s = ImageSlice(input.readInt(), input.readInt(), input.readInt(), input.readInt(), input.readInt())
                        if (blocks.getOrNull(s.blockIndex) !is ImageBlock) return null
                        slices += s
                    }
                    else -> return null
                }
            }
            pages += Page(slices)
        }
        if (input.read() != -1) return null // trailing data: not our file
        return pages
    }

    private companion object {
        /** Bump when the file layout changes. */
        const val FORMAT = 1
        const val TEXT = 1
        const val IMAGE = 2
        const val MAX_PAGES = 1_000_000
        const val MAX_SLICES = 100_000
    }
}
