package com.hintreader.app.ui.reader

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.reader.layout.TocItem
import com.hintreader.app.ui.theme.HintReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The contents with levels (B-5): the part being read is open, arrows open and close parts. */
@RunWith(AndroidJUnit4::class)
class TableOfContentsPanelTest {

    @get:Rule val compose = createComposeRule()

    private val items = listOf(
        TocItem("Part one", 0, 4, 0, hasChildren = true),
        TocItem("One I", 1, 5, 1),
        TocItem("Part two", 10, 60, 0, hasChildren = true),
        TocItem("Two I", 11, 61, 1),
        TocItem("Two II", 12, 67, 1),
    )
    private var selectedPage = -1

    private fun show(current: Int) {
        compose.setContent { HintReaderTheme { TableOfContentsList("Book", items, current, onSelect = { selectedPage = it.pageIndex }) } }
    }

    @Test
    fun onlyThePartBeingReadIsOpen() {
        show(current = 4)
        compose.onNodeWithText("Two II").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("One I").assertDoesNotExist()
        compose.onNodeWithText("68").assertIsDisplayed()
    }

    @Test
    fun arrowOpensAPartWithoutJumping() {
        show(current = 4)
        compose.onNodeWithContentDescription("Show the chapters of Part one").performClick()
        compose.onNodeWithText("One I").assertIsDisplayed()
        assertEquals(-1, selectedPage)
        compose.onNodeWithText("One I").performClick()
        assertEquals(5, selectedPage)
    }

    @Test
    fun closingThePartBeingReadSelectsThePart() {
        show(current = 4)
        compose.onNodeWithContentDescription("Hide the chapters of Part two").performClick()
        compose.onNodeWithText("Two II").assertDoesNotExist()
        compose.onNodeWithText("Part two").assertIsSelected()
    }
}
