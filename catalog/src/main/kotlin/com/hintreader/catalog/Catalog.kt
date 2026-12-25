package com.hintreader.catalog

import java.io.File
import java.io.IOException

/** A book in a list of the catalog. [authors] is empty if the catalog names none. */
data class CatalogBook(val id: Int, val title: String, val authors: String)

/** A part of a list; [next] leads to the following one, null at the end. */
data class CatalogPage(val books: List<CatalogBook>, val next: String?)

/** [id]: for [Catalog.byAuthor]; null if the catalog does not link the author. */
data class CatalogAuthor(val name: String, val id: Int?)

/** [score]: Flesch reading ease, 100 is the easiest. [grade], [text]: "6th grade", "Easy to read", as the catalog words them. */
data class ReadingLevel(val score: Float, val grade: String, val text: String)

data class CatalogFile(val url: String, val size: Long)

/** Everything the catalog says about a book. */
data class CatalogDetails(
    val id: Int,
    val title: String,
    val authors: List<CatalogAuthor>,
    val summary: String?,
    val readingLevel: ReadingLevel?,
    /** Main categories, as "Adventure"; see also [subjects], the library headings of the same book. */
    val categories: List<String>,
    val subjects: List<String>,
    /** The EPUB edition, with pictures if there is one; null for a book without (a recording). */
    val epub: CatalogFile?,
)

/** Why the catalog did not answer, in terms the screens can explain. */
enum class CatalogError {
    /** No connection to the site: no network, unknown host, refused. */
    Network,
    Timeout,

    /** The site refused or failed (an HTTP error). */
    Site,

    /** An answer that cannot be understood, or a file that came incomplete. */
    BadAnswer,

    /** The file cannot be written: no space left. */
    Storage,
}

class CatalogException(val error: CatalogError, message: String, cause: Throwable? = null) : IOException(message, cause)

/** Free books online. All calls block (network) and throw [CatalogException]. English books only. */
interface Catalog {
    /** Most downloaded first. */
    fun popular(): CatalogPage

    /** By words of the title and the author. */
    fun search(query: String): CatalogPage

    fun byAuthor(authorId: Int): CatalogPage

    fun byCategory(categoryId: Int): CatalogPage

    /** The part of a list that [CatalogPage.next] leads to. */
    fun page(next: String): CatalogPage

    fun details(bookId: Int): CatalogDetails

    /** The picture on the front, a small one; false if the book has none. */
    fun cover(bookId: Int, target: File): Boolean

    /**
     * Saves [file] as [target]. [onProgress] gets the bytes so far after every piece; what it
     * throws stops the download (that is how it is cancelled).
     */
    fun download(file: CatalogFile, target: File, onProgress: (Long) -> Unit)
}
