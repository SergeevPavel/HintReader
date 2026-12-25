package com.hintreader.app.library

import com.hintreader.app.data.BookEntity
import java.text.CollationKey
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** The order of the books in the library. */
enum class LibrarySort {
    Recent, Title, Author, Series;

    companion object {
        val DEFAULT = Title

        /** Stored name → sort; unknown or missing values fall back to [DEFAULT]. */
        fun parse(stored: String?): LibrarySort = entries.firstOrNull { it.name == stored } ?: DEFAULT
    }
}

/** Books of one author or genre. [title] is null for books without an author. */
data class Shelf(val key: String, val title: String?, val books: List<BookEntity>)

/** The first page of the library: the book to continue, and the few others opened or added last. */
data class RecentBooks(val current: BookEntity?, val others: List<BookEntity>) {
    val size get() = others.size + if (current == null) 0 else 1
}

fun recentBooks(books: List<BookEntity>): RecentBooks {
    val current = books.filter { it.lastOpenedAt != null }.maxByOrNull { it.lastOpenedAt!! }
    val others = books.filter { it != current }.sortedByDescending { maxOf(it.lastOpenedAt ?: 0, it.addedAt) }
    return RecentBooks(current, others.take(RECENT_BOOKS - if (current == null) 0 else 1))
}

/** What a search finds: books, and authors to open all their books. */
data class LibraryMatches(val books: List<BookEntity>, val authors: List<Shelf>) {
    val isEmpty get() = books.isEmpty() && authors.isEmpty()
}

/** By series only when two books share one: otherwise it would be the order of titles with a few odd books on top. */
fun sortsFor(books: List<BookEntity>): List<LibrarySort> {
    val series = books.mapNotNull { book -> book.seriesName?.let(::plain) }
    return LibrarySort.entries.filter { it != LibrarySort.Series || series.size > series.distinct().size }
}

/** [books] come last opened first, which is the order inside every shelf too. */
fun sortBooks(books: List<BookEntity>, sort: LibrarySort): List<BookEntity> = when (sort) {
    LibrarySort.Recent -> books
    LibrarySort.Title -> books.sortedByKeys({ titleKey(it.title) })
    // Books without an author, and those outside a series, come after the others.
    LibrarySort.Author -> books.sortedByKeys({ surnameKey(it.authorNames().firstOrNull()) }, { titleKey(it.title) })
    LibrarySort.Series -> books.sortedByKeys(
        { it.seriesName?.let(::titleKey) },
        { b -> b.seriesName?.let { "%09d".format(b.seriesNumber ?: 0) } },
        { titleKey(it.title) },
    )
}

/** In the order of surnames; a book of several authors is on the shelf of each. */
fun byAuthor(books: List<BookEntity>): List<Shelf> {
    val shelves = LinkedHashMap<String, Pair<String?, MutableList<BookEntity>>>()
    for (book in books) {
        val names = book.authorNames().ifEmpty { listOf(null) }
        for (name in names.distinctBy { authorKey(it) }) shelves.getOrPut(authorKey(name)) { name to mutableListOf() }.second += book
    }
    return shelves.map { (key, shelf) -> Shelf(key, shelf.first, shelf.second) }.sortedByKeys({ surnameKey(it.title) })
}

/** In the order of [Genre]; a book of several genres is on the shelf of each. */
fun byGenre(books: List<BookEntity>): List<Shelf> {
    val shelves = sortedMapOf<Genre, MutableList<BookEntity>>()
    for (book in books) for (genre in book.genreSet()) shelves.getOrPut(genre) { mutableListOf() } += book
    return shelves.map { (genre, list) -> Shelf(genre.name, genre.title, list) }
}

/** Books whose title, authors or series have every word of [query], or a part of it; case and accents do not matter. */
fun search(books: List<BookEntity>, query: String): LibraryMatches {
    val words = plain(query).split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return LibraryMatches(emptyList(), emptyList())
    fun matches(text: String) = plain(text).let { t -> words.all { it in t } }
    return LibraryMatches(
        books = books.filter { matches("${it.title} ${it.authors} ${it.seriesName.orEmpty()}") },
        authors = byAuthor(books).filter { it.title != null && matches(it.title) },
    )
}

fun BookEntity.authorNames(): List<String> = authors.split(", ").map { it.trim() }.filter { it.isNotEmpty() }

/** The genres as the file gives them, for the database; see [genresOf]. */
fun storedGenres(genres: List<String>): String = genres.joinToString("\n") { it.replace('\n', ' ').trim() }

private fun BookEntity.genreSet(): Set<Genre> = genresOf(genres.orEmpty().split('\n').filter { it.isNotBlank() })

/** "T.S. Eliot" and "T. S. Eliot" are one author. */
private fun authorKey(name: String?): String = plain(name.orEmpty()).filter { it.isLetterOrDigit() }

/** "Robert Louis Stevenson" → "Stevenson Robert Louis"; null (last) without a name. */
private fun surnameKey(name: String?): String? {
    val words = name?.split(' ')?.filter { it.isNotEmpty() } ?: return null
    val surname = words.indexOfLast { it.trimEnd('.').lowercase() !in SUFFIXES }.coerceAtLeast(0)
    return (words.drop(surname) + words.take(surname)).joinToString(" ")
}

/** Without a leading article and punctuation: "“The Raven”" stands under R. */
private fun titleKey(title: String): String {
    val start = title.dropWhile { !it.isLetterOrDigit() }
    return start.replaceFirst(ARTICLE, "").ifEmpty { start }
}

private fun plain(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "").lowercase().replace(APOSTROPHES, "'").replace(SPACES, " ")

/** With the current one. */
private const val RECENT_BOOKS = 9

private val SUFFIXES = setOf("jr", "sr", "ii", "iii", "iv")
private val ARTICLE = Regex("^(?:the|an|a)\\s+", RegexOption.IGNORE_CASE)
private val MARKS = Regex("\\p{Mn}+")
private val APOSTROPHES = Regex("[’‘ʼ]")
private val SPACES = Regex("\\s+")

/** Stable; compared as people sort names (case and accents do not matter), null after all others. */
private fun <T> List<T>.sortedByKeys(vararg keys: (T) -> String?): List<T> {
    val collator = Collator.getInstance(Locale.ENGLISH).apply { strength = Collator.PRIMARY }
    return map { item -> item to keys.map { key -> key(item)?.let(collator::getCollationKey) } }
        .sortedWith { a, b -> a.second.indices.firstNotNullOfOrNull { i -> compareKeys(a.second[i], b.second[i]).takeIf { it != 0 } } ?: 0 }
        .map { it.first }
}

private fun compareKeys(a: CollationKey?, b: CollationKey?): Int = when {
    a == null -> if (b == null) 0 else 1
    b == null -> -1
    else -> a.compareTo(b)
}
