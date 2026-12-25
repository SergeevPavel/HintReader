package com.hintreader.app.ui.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.data.BookEntity
import com.hintreader.app.library.byAuthor
import com.hintreader.app.library.search
import com.hintreader.app.ui.theme.HintReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The library: the first tab, all books, authors, search. */
@RunWith(AndroidJUnit4::class)
class LibraryContentTest {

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
        compose.setContent { HintReaderTheme { RecentView(state.value, actions, { log += "all" }, PaddingValues()) } }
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
    fun withoutAnOpenedBookThereIsNoneToContinue() {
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
        compose.setContent { HintReaderTheme { EmptyLibrary(onFindBooks = { log += "find" }, onOpenFile = { log += "file" }) } }
        compose.onNodeWithText("Open a file").performClick()
        assertEquals(listOf("file"), log)
    }

    @Test
    fun onlyAFewBooksAreOnTheFirstTab() {
        show(*Array(9) { book(it + 1L, "Book ${it + 1}") })
        compose.onNodeWithText("All books").assertDoesNotExist()
        state.value = LibraryState(List(12) { book(it + 1L, "Book ${it + 1}", if (it == 0) 0.5f else null) })
        compose.onNodeWithText("12", useUnmergedTree = true).assertIsDisplayed()
        // Added last: 12 to 5, after the current one.
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Book 5"))
        compose.onNodeWithText("Book 4").assertDoesNotExist()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.onNodeWithText("All books").performClick()
        assertEquals(listOf("all"), log)
    }

    @Test
    fun allBooksInTheChosenOrder() {
        state = mutableStateOf(LibraryState(listOf(book(1, "Emma", 0.5f), book(2, "Dracula").copy(authors = "Zed"))))
        compose.setContent { HintReaderTheme { AllBooks(state.value, actions, { state.value = state.value.copy(chosenSort = it) }, PaddingValues()) } }
        assertBefore("Dracula", "Emma")
        compose.onNodeWithText("By title").performClick()
        compose.onNodeWithText("By series").assertDoesNotExist()
        compose.onNodeWithText("By author").performClick()
        assertBefore("Emma", "Dracula")
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertDoesNotExist()
    }

    /** Below or, on a wide screen, beside. */
    private fun assertBefore(first: String, second: String) {
        val (a, b) = listOf(first, second).map { compose.onNodeWithText(it).getUnclippedBoundsInRoot() }
        assertTrue("$first before $second", a.top < b.top || a.left < b.left)
    }

    @Test
    fun authorsOpenTheirBooks() {
        val books = listOf(book(1, "Emma").copy(authors = "Jane Austen"), book(2, "Persuasion").copy(authors = "Jane Austen"), book(3, "Dracula").copy(authors = ""))
        compose.setContent { HintReaderTheme { ShelvesView(byAuthor(books), { log += "shelf ${it.key}" }, PaddingValues()) } }
        compose.onNodeWithText("Unknown author").assertIsDisplayed()
        compose.onNodeWithContentDescription("2 books").assertIsDisplayed()
        compose.onNodeWithText("Jane Austen").performClick()
        assertEquals(listOf("shelf janeausten"), log)
    }

    @Test
    fun searchShowsBooksAndAuthors() {
        val books = listOf(book(1, "Emma").copy(authors = "Jane Austen"), book(2, "Dracula"))
        val query = mutableStateOf("aust")
        compose.setContent {
            HintReaderTheme { SearchResults(query.value, search(books, query.value), actions, { log += it }, { log += "online $it" }, PaddingValues()) }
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
        val books = List(20) { book(it + 1L, "Book $it") }
        show(*books.toTypedArray())
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertDoesNotExist()
        // The first book is opened.
        state.value = LibraryState(listOf(book(7, "Book 6", 0.1f)) + books.filter { it.id != 7L })
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertIsDisplayed()
        // Another one, from the end of the list.
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(9)
        state.value = LibraryState(listOf(book(3, "Book 2", 0.1f)) + books.filter { it.id != 3L })
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Book 2").assertIsDisplayed()
    }
}
