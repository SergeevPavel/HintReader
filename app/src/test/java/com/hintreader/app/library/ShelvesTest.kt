package com.hintreader.app.library

import com.hintreader.app.data.BookEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelvesTest {

    private var nextId = 1L

    private fun book(title: String, authors: String = "", series: String? = null, number: Int? = null, genres: String? = null) = BookEntity(
        id = nextId, title = title, authors = authors, seriesName = series, seriesNumber = number, filePath = "", coverPath = null,
        fileHash = "${nextId++}", fileSize = 0, addedAt = 0, genres = genres,
    )

    private fun List<BookEntity>.titles() = map { it.title }

    @Test
    fun titlesAreSortedWithoutArticlesAndPunctuation() {
        val books = listOf(book("The Time Machine"), book("“A Study in Scarlet”"), book("Emma"), book("Anna Karenina"), book("Война и мир"), book("émigré"))
        assertEquals(
            listOf("Anna Karenina", "émigré", "Emma", "“A Study in Scarlet”", "The Time Machine", "Война и мир"),
            sortBooks(books, LibrarySort.Title).titles(),
        )
        assertEquals(books, sortBooks(books, LibrarySort.Recent))
    }

    @Test
    fun authorsAreSortedBySurnameAndBooksWithoutOneComeLast() {
        val books = listOf(book("X"), book("Emma", "Jane Austen"), book("Dracula", "Bram Stoker"), book("Bleak House", "Charles Dickens"), book("A Christmas Carol", "Charles Dickens"))
        assertEquals(listOf("Emma", "Bleak House", "A Christmas Carol", "Dracula", "X"), sortBooks(books, LibrarySort.Author).titles())
        assertEquals(listOf("Jane Austen", "Charles Dickens", "Bram Stoker", null), byAuthor(books).map { it.title })
    }

    @Test
    fun seriesAreSortedByNumber() {
        val books = listOf(book("Alone"), book("Ten", series = "S", number = 10), book("Two", series = "S", number = 2), book("First", series = "A", number = 1))
        assertEquals(listOf("First", "Two", "Ten", "Alone"), sortBooks(books, LibrarySort.Series).titles())
    }

    @Test
    fun bySeriesOnlyWhenTwoBooksShareOne() {
        val alone = listOf(book("Two", series = "S", number = 2), book("First", series = "A", number = 1), book("Alone"))
        assertEquals(listOf(LibrarySort.Recent, LibrarySort.Title, LibrarySort.Author), sortsFor(alone))
        assertEquals(LibrarySort.entries, sortsFor(alone + book("Three", series = "s", number = 3)))
    }

    @Test
    fun aBookJustAddedIsAmongTheRecentOnes() {
        val opened = List(12) { book("Opened $it").copy(addedAt = it.toLong(), lastOpenedAt = 1_000L - it) }
        val added = book("Added").copy(addedAt = 995)
        val recent = recentBooks(opened + added + book("Old"))
        assertEquals("Opened 0", recent.current?.title)
        assertEquals(listOf("Opened 1", "Opened 2", "Opened 3", "Opened 4", "Opened 5", "Added", "Opened 6", "Opened 7"), recent.others.titles().take(8))
        assertEquals(13, recent.others.size)
        assertEquals(RecentBooks(null, emptyList()), recentBooks(emptyList()))
    }

    @Test
    fun booksOfAnAuthorStandTogetherWhateverTheirFormat() {
        val shelves = byAuthor(listOf(book("The Waste Land", "T.S. Eliot"), book("Poems", "T. S. Eliot, Ezra Pound"), book("Both", "Ezra Pound, Ezra Pound")))
        assertEquals(listOf("T.S. Eliot" to 2, "Ezra Pound" to 2), shelves.map { it.title to it.books.size })
    }

    @Test
    fun genresOfAllSourcesShareShelves() {
        val shelves = byGenre(listOf(book("a", genres = "adv_maritime"), book("b", genres = "Sea stories\nPirates -- Fiction"), book("c", genres = "Adventure\nNovels"), book("d"), book("e", genres = "")))
        assertEquals(listOf("Adventure" to 3, "Novels" to 1, "Other" to 2), shelves.map { it.title to it.books.size })
    }

    @Test
    fun searchFindsPartsOfTitlesAuthorsAndSeries() {
        val books = List(60) { book("Book $it", "Author $it") } +
            book("Treasure Island", "Robert Louis Stevenson") + book("Kidnapped", "Robert Louis Stevenson", series = "David Balfour") + book("Alice’s Adventures", "Lewis Carroll")
        assertEquals(listOf("Treasure Island", "Kidnapped"), search(books, "  STEVEN ").books.titles())
        assertEquals(listOf("Robert Louis Stevenson"), search(books, "steven").authors.map { it.title })
        assertEquals(listOf("Treasure Island"), search(books, "island louis").books.titles())
        assertEquals(listOf("Kidnapped"), search(books, "balfour").books.titles())
        assertEquals(listOf("Alice’s Adventures"), search(books, "alice's").books.titles())
        assertTrue(search(books, "zzz").isEmpty)
        assertTrue(search(books, " ").isEmpty)
    }

    @Test
    fun searchIgnoresAccents() {
        val books = listOf(book("Émile", "Jean-Jacques Rousseau"), book("Ёлка", "Зощенко"))
        assertEquals(listOf("Émile"), search(books, "emile").books.titles())
        assertEquals(listOf("Ёлка"), search(books, "елка").books.titles())
    }
}
