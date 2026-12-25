package com.hintreader.app.ui.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.data.BookEntity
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

    private fun show(vararg books: BookEntity) {
        compose.setContent { HintReaderTheme { LibraryTheme { BookGrid(books.toList(), actions, PaddingValues()) } } }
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
        compose.setContent { HintReaderTheme { LibraryTheme { EmptyLibrary(onOpenFile = { log += "file" }) } } }
        compose.onNodeWithText("Open a file").performClick()
        assertEquals(listOf("file"), log)
    }
}
