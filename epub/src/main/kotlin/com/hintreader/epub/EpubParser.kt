package com.hintreader.epub

import com.hintreader.book.Body
import com.hintreader.book.Book
import com.hintreader.book.BookImage
import com.hintreader.book.BookParseException
import com.hintreader.book.BookParser
import com.hintreader.book.Image
import com.hintreader.book.ImagePolicy
import com.hintreader.book.ParseOptions
import com.hintreader.book.ProtectedBookException
import org.xmlpull.v1.XmlPullParserException
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

/**
 * EPUB 2 and 3 into the shared model. The publisher's look is ignored except for bold, italic and
 * superscript set through simple CSS classes ([CssHints]).
 *
 * The chapters come from the file's own table of contents, else from its headings ([Sections]);
 * links are resolved and footnote marks recognised by [Links]. Images stay in the file until
 * they are drawn.
 */
class EpubParser : BookParser {

    override fun parse(file: File, options: ParseOptions): Book =
        try {
            ZipFile(file).use { read(Archive(it), file, options) }
        } catch (e: IOException) {
            throw BookParseException("Cannot read EPUB: ${e.message}", e)
        } catch (e: XmlPullParserException) {
            throw BookParseException("Malformed EPUB: ${e.message}", e)
        }

    private fun read(archive: Archive, file: File, options: ParseOptions): Book {
        if (isProtected(archive)) throw ProtectedBookException()
        val pkg = EpubPackage.read(archive)
        if (pkg.spine.isEmpty()) throw BookParseException("The EPUB has no text")
        val css = CssHints.of(pkg.stylesheets.mapNotNull(archive::text))

        // The cover may be named only by being the picture on the first page.
        val first = if (options.readText) null else pkg.spine.first().takeIf { pkg.coverPath == null }
        val documents = when {
            options.readText -> pkg.spine
            first != null -> listOf(first)
            else -> emptyList()
        }.mapNotNull { path -> archive.bytes(path)?.let { XhtmlReader(path, css).read(it) } }
        val cover = pkg.coverPath ?: documents.firstOrNull()?.onlyImage()

        val description = pkg.description.copy(coverImageId = cover)
        val images = when (options.images) {
            ImagePolicy.All -> pkg.images
            ImagePolicy.CoverOnly -> pkg.images.filterKeys { it == cover }
            ImagePolicy.None -> emptyMap()
        }.mapValues { (path, type) -> BookImage(path, type) { readImage(file, path) } }
        if (!options.readText) return Book(description, emptyList(), images)

        // Pages that only repeat the cover, and pages with an enlarged copy of a picture that can
        // be reached only by tapping the picture, are not part of the text.
        val enlarged = documents.flatMapTo(mutableSetOf()) { it.imageLinks }
        val text = documents.filterIndexed { i, doc ->
            !(i < COVER_PAGES && cover != null && doc.onlyImage() == cover) && !(doc.path in enlarged && doc.isImagesOnly())
        }.ifEmpty { documents }
        val sections = Links.resolve(Sections.build(text, pkg.contents(archive)), text)
        if (sections.isEmpty()) throw BookParseException("The EPUB has no text")
        return Book(description, listOf(Body(isNotes = false, null, null, emptyList(), sections)), images)
    }

    private fun Document.isImagesOnly() = items.isNotEmpty() && items.all { it.block is Image }

    private fun Document.onlyImage(): String? = (items.singleOrNull()?.block as? Image)?.imageId

    private fun readImage(file: File, path: String): ByteArray? =
        try {
            ZipFile(file).use { Archive(it).bytes(path) }
        } catch (_: IOException) {
            null
        }

    /** Encrypted content other than fonts, whose light obfuscation is part of the standard. */
    private fun isProtected(archive: Archive): Boolean {
        val xml = archive.text("META-INF/encryption.xml") ?: return archive.has("META-INF/rights.xml")
        val algorithms = Regex("EncryptedData\\b.*?EncryptionMethod[^>]*Algorithm\\s*=\\s*[\"']([^\"']+)", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml).map { it.groupValues[1] }
        return algorithms.any { it !in FONT_OBFUSCATION }
    }

    companion object {
        private const val COVER_PAGES = 2
        private val FONT_OBFUSCATION = setOf("http://www.idpf.org/2008/embedding", "http://ns.adobe.com/pdf/enc#RC")

        /** Whether [file] is an EPUB container (and not, say, a zipped FB2). */
        fun accepts(file: File): Boolean =
            try {
                ZipFile(file).use { it.getEntry(CONTAINER) != null }
            } catch (_: IOException) {
                false
            }
    }
}
