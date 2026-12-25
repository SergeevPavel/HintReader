package com.hintreader.app.ui.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.data.BookEntity
import com.hintreader.app.library.LibrarySort
import com.hintreader.app.library.byAuthor
import com.hintreader.app.library.search
import com.hintreader.app.ui.theme.HintReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The library: the book being read on top, the others as covers. */
@RunWith(AndroidJUnit4::class)
class BookGridTest {

    @get:Rule val compose = createComposeRule()

    private val log = mutableListOf<String>()
    private val actions = BookActions({ log += "open ${it.title}" }, { log += "details ${it.title}" }, { log += "delete ${it.title}" })

    private fun book(id: Long, title: String, progress: Float? = null) = BookEntity(
        id = id, title = title, authors = "Author $id", seriesName = null, seriesNumber = null, filePath = "/none", coverPath = null,
        fileHash = "$id", fileSize = 1, addedAt = id, lastOpenedAt = progress?.let { 100 - id }, readingProgress = progress,
    )

    private lateinit var state: MutableState<LibraryState>

    private fun show(vararg books: BookEntity) {
        state = mutableStateOf(LibraryState(books.toList()))
        compose.setContent { HintReaderTheme { LibraryTheme { BooksView(state.value, actions, { state.value = state.value.copy(sort = it) }, { state.value = state.value.copy(asList = it) }, PaddingValues()) } } }
    }

    @Test
    fun lastOpenedBookIsOnTopAndTheOthersBelow() {
        show(book(1, "Emma", 0.664f), book(2, "Dracula", 1f), book(3, "Moby Dick"))
        compose.onNodeWithText("Continue reading", substring = true, useUnmergedTree = true).assertIsDisplayed()
        val top = compose.onNodeWithText("66 %", useUnmergedTree = true).getUnclippedBoundsInRoot()
        for (text in listOf("Finished", "New")) {
            assertTrue(text, compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().top > top.bottom)
        }
        compose.onNodeWithText("Dracula").performClick()
        compose.onNodeWithText("Emma").performClick()
        assertEquals(listOf("open Dracula", "open Emma"), log)
    }

    @Test
    fun withoutAnOpenedBookThereAreOnlyCovers() {
        show(book(1, "Emma"), book(2, "Dracula"))
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Emma").assertIsDisplayed()
    }

    @Test
    fun finishedBookIsNotToBeContinued() {
        show(book(1, "Emma", 1f))
        compose.onNodeWithText("Last read", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun longPressOffersDetailsAndDelete() {
        show(book(1, "Emma", 0.5f), book(2, "Dracula"))
        compose.onNodeWithText("Dracula").performTouchInput { longClick() }
        compose.onNodeWithText("Details").performClick()
        compose.onNodeWithText("Emma").performTouchInput { longClick() }
        compose.onNodeWithText("Delete").performClick()
        assertEquals(listOf("details Dracula", "delete Emma"), log)
    }

    @Test
    fun emptyLibraryOffersToOpenAFile() {
        compose.setContent { HintReaderTheme { LibraryTheme { EmptyLibrary(onFindBooks = { log += "find" }, onOpenFile = { log += "file" }) } } }
        compose.onNodeWithText("Open a file").performClick()
        assertEquals(listOf("file"), log)
    }

    @Test
    fun sortedByTitleTheLastOpenedBookIsOneOfTheOthers() {
        show(book(1, "Emma", 0.5f), book(2, "Dracula"))
        compose.onNodeWithText("Recently opened").performClick()
        compose.onNodeWithText("By title").performClick()
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertDoesNotExist()
        val dracula = compose.onNodeWithText("Dracula").getUnclippedBoundsInRoot()
        val emma = compose.onNodeWithText("Emma").getUnclippedBoundsInRoot()
        assertEquals(dracula.top, emma.top)
        assertTrue(dracula.left < emma.left)
        compose.onNodeWithContentDescription("Show as a list").performClick()
        assertTrue(compose.onNodeWithText("Dracula").getUnclippedBoundsInRoot().bottom <= compose.onNodeWithText("Emma").getUnclippedBoundsInRoot().top)
        compose.onNodeWithText("Author 1").assertIsDisplayed()
    }

    @Test
    fun shelfOpensAllBooksOfTheAuthor() {
        val books = listOf(book(1, "Emma").copy(authors = "Jane Austen"), book(2, "Persuasion").copy(authors = "Jane Austen"), book(3, "Dracula").copy(authors = ""))
        compose.setContent { HintReaderTheme { LibraryTheme { ShelvesView(byAuthor(books), actions, { log += "shelf ${it.key}" }, PaddingValues()) } } }
        compose.onNodeWithText("Unknown author").assertIsDisplayed()
        compose.onNodeWithText("Persuasion").performClick()
        compose.onNodeWithText("Jane Austen").performClick()
        assertEquals(listOf("open Persuasion", "shelf janeausten"), log)
    }

    @Test
    fun searchShowsBooksAndAuthors() {
        val books = listOf(book(1, "Emma").copy(authors = "Jane Austen"), book(2, "Dracula"))
        val query = mutableStateOf("aust")
        compose.setContent {
            HintReaderTheme { LibraryTheme { SearchResults(query.value, search(books, query.value), actions, { log += it }, { log += "online $it" }, PaddingValues()) } }
        }
        compose.onNodeWithText("Emma").assertIsDisplayed()
        compose.onNodeWithContentDescription("1 book").performClick()
        assertEquals(listOf("janeausten"), log)
        query.value = "xyz"
        compose.onNodeWithText("Nothing in your library", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Search Project Gutenberg").performClick()
        assertEquals("online xyz", log.last())
    }

    @Test
    fun currentBookIsInSightWhenItAppears() {
        val books = List(60) { book(it + 1L, "Book $it") }
        show(*books.toTypedArray())
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertDoesNotExist()
        // The first book is opened.
        state.value = LibraryState(listOf(book(7, "Book 6", 0.1f)) + books.filter { it.id != 7L })
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertIsDisplayed()
        // Back from another order.
        state.value = state.value.copy(sort = LibrarySort.Title)
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertDoesNotExist()
        state.value = state.value.copy(sort = LibrarySort.Recent)
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertIsDisplayed()
    }
}
