package com.hintreader.app.ui.catalog

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.catalog.DownloadState
import com.hintreader.app.ui.library.LibraryTheme
import com.hintreader.app.ui.theme.HintReaderTheme
import com.hintreader.catalog.Catalog
import com.hintreader.catalog.CatalogAuthor
import com.hintreader.catalog.CatalogBook
import com.hintreader.catalog.CatalogDetails
import com.hintreader.catalog.CatalogError
import com.hintreader.catalog.CatalogException
import com.hintreader.catalog.CatalogFile
import com.hintreader.catalog.CatalogPage
import com.hintreader.catalog.ReadingLevel
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Collections

/** Without the network: a catalog of made-up books. Numbers that the site does not have, so no covers. */
@RunWith(AndroidJUnit4::class)
class CatalogUiTest {

    @get:Rule val compose = createComposeRule()

    private val requests = Collections.synchronizedList(mutableListOf<String>())
    @Volatile private var failure: CatalogError? = null

    private val catalog = object : Catalog {
        private fun part(number: Int): CatalogPage {
            requests += "part $number"
            failure?.let { throw CatalogException(it, "") }
            return CatalogPage(List(25) { i -> (number * 25 + i).let { CatalogBook(NO_BOOK + it, "Book $it", "Author $it") } }, next = if (number < 2) "${number + 1}" else null)
        }
        override fun popular() = part(0)
        override fun search(query: String) = CatalogPage(emptyList(), null)
        override fun byAuthor(authorId: Int) = part(0)
        override fun byCategory(categoryId: Int) = part(0)
        override fun page(next: String) = part(next.toInt())
        override fun details(bookId: Int) = error("not used")
        override fun cover(bookId: Int, target: File) = false
        override fun download(file: CatalogFile, target: File, onProgress: (Long) -> Unit) = error("not used")
    }

    private fun show(query: CatalogQuery) {
        val model = CatalogListViewModel(catalog, flowOf(emptyList()))
        model.open(query)
        compose.setContent {
            HintReaderTheme {
                LibraryTheme {
                    val state by model.state.collectAsState()
                    CatalogBooks(state, setOf(NO_BOOK + 1), "Nothing", {}, model::loadMore, model::retry, PaddingValues())
                }
            }
        }
    }

    @Test
    fun theNextPartIsLoadedOnlyWhenTheEndIsReached() {
        show(CatalogQuery.Popular)
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Book 0") == 1 }
        compose.onNodeWithText("In library", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(listOf("part 0"), requests)
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(25)
        compose.waitUntil(5_000) { requests.size == 2 }
        compose.waitForIdle()
        assertEquals("nothing is loaded ahead", listOf("part 0", "part 1"), requests)
    }

    @Test
    fun anErrorIsToldAndTriedAgainOnlyOnATap() {
        failure = CatalogError.Network
        show(CatalogQuery.Popular)
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Try again") == 1 }
        compose.onNodeWithText("No connection", substring = true).assertIsDisplayed()
        assertEquals(1, requests.size)
        failure = null
        compose.onNodeWithText("Try again").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Book 0") == 1 }
    }

    @Test
    fun nothingFound() {
        show(CatalogQuery.Search("x"))
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Nothing") == 1 }
    }

    @Test
    fun pageOfABookFromDownloadToReading() {
        val log = mutableListOf<String>()
        val details = CatalogDetails(
            NO_BOOK, "Treasure Island", listOf(CatalogAuthor("Robert Louis Stevenson", 35)), "A map.", ReadingLevel(86.2f, "6th grade", "Easy to read"),
            listOf("Adventure", "British Literature"), emptyList(), CatalogFile("https://x/1.epub3.images", 49_452_703),
        )
        val state = mutableStateOf(CatalogBookState(details))
        compose.setContent {
            HintReaderTheme {
                LibraryTheme { CatalogBookContent(state.value, { log += "read $it" }, { id, name -> log += "$id $name" }, { log += "download" }, { log += "cancel" }) }
            }
        }
        for (text in listOf("Easy", "6th grade level", "47.2 MB", "with pictures", "Adventure", "A map.")) compose.onNodeWithText(text).assertIsDisplayed()
        compose.onNodeWithText("Robert Louis Stevenson").performClick()
        compose.onNodeWithText("Download").performClick()
        state.value = state.value.copy(download = DownloadState.Running(10L shl 20, 49_452_703))
        compose.onNodeWithText("10.0 MB of 47.2 MB").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        state.value = state.value.copy(download = DownloadState.Failed(CatalogError.Timeout))
        compose.onNodeWithText("Try again").performClick()
        state.value = state.value.copy(download = null, libraryId = 7)
        compose.onNodeWithText("Read").performClick()
        assertEquals(listOf("35 Robert Louis Stevenson", "download", "cancel", "download", "read 7"), log)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String) =
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size

    private companion object {
        const val NO_BOOK = 900_000_000
    }
}
