package com.hintreader.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onParent
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.data.BookEntity
import com.hintreader.app.library.byAuthor
import com.hintreader.app.library.search
import com.hintreader.app.ui.theme.HintReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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

    private fun show(vararg books: BookEntity, height: Dp = 640.dp) {
        state = mutableStateOf(LibraryState(books.toList()))
        compose.setContent {
            HintReaderTheme { Box(Modifier.width(360.dp).requiredHeight(height).testTag("page")) { RecentView(state.value, actions, { log += "all" }, PaddingValues()) } }
        }
    }

    private fun scrollRange() = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue()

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
    fun theFirstTabHoldsTheBooksThatFit() {
        show(book(1, "Book 1", 0.5f), book(2, "Book 2"), book(3, "Book 3"))
        compose.onNodeWithText("Book 2").assertIsDisplayed()
        compose.onNodeWithText("All books").assertDoesNotExist()

        state.value = LibraryState(List(12) { book(it + 1L, "Book ${it + 1}", if (it == 0) 0.5f else null) })
        compose.onNodeWithText("12", useUnmergedTree = true).assertIsDisplayed()
        val end = compose.onNodeWithTag("page").getUnclippedBoundsInRoot().bottom
        val last = compose.onNodeWithText("Book 10").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("$last in $end", last.bottom <= end)
        compose.onNodeWithText("Book 2").assertIsNotDisplayed()
        assertEquals(0f, scrollRange())
        compose.onNodeWithText("All books").performClick()
        assertEquals(listOf("all"), log)
    }

    @Test
    fun aLowScreenScrolls() {
        show(*Array(12) { book(it + 1L, "Book ${it + 1}", if (it == 0) 0.5f else null) }, height = 200.dp)
        assertTrue(scrollRange() > 0)
        compose.onNodeWithText("Book 9").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertIsNotDisplayed()
        // Another book is opened: it is in sight.
        state.value = LibraryState(state.value.all.map { if (it.id == 3L) it.copy(lastOpenedAt = 1_000, readingProgress = 0.1f) else it })
        compose.onNodeWithText("Continue reading", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Book 3").assertIsDisplayed()
    }

    /** Lists scroll under the header: nothing of them may be seen through it. */
    @Test
    fun theHeaderIsOpaque() {
        compose.setContent {
            HintReaderTheme { Box(Modifier.background(Color.Red)) { PageHeader("Library", actions = {}) { SearchButton("Title", onClick = {}) } } }
        }
        val image = compose.onNodeWithText("Library").onParent().captureToImage().toPixelMap()
        for (y in 0 until image.height step 4) for (x in 0 until image.width step 4) assertNotEquals("$x, $y", Color.Red, image[x, y])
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
}
