package com.hintreader.app.ui.reader

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.reader.style.BlockStyler
import com.hintreader.app.ui.theme.HintReaderTheme
import com.hintreader.fb2.PullFb2Parser
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The footnote sheet (B-7): a long note opens at half height, expands upwards and scrolls;
 * one Back closes it, also when expanded (B-39).
 */
@RunWith(AndroidJUnit4::class)
class NoteSheetTest {

    @get:Rule val compose = createComposeRule()

    private val book = BlockStyler().style(
        PullFb2Parser().parse(
            ("""<FictionBook xmlns:l="http://www.w3.org/1999/xlink"><description><title-info><book-title>T</book-title></title-info></description>""" +
                """<body><section><p>Короткое<a l:href="#n1" type="note">1</a> и длинное<a l:href="#n2" type="note">2</a>.</p></section></body>""" +
                """<body name="notes"><section id="n1"><title><p>1</p></title><p>Короткое примечание.</p></section>""" +
                """<section id="n2"><title><p>2</p></title>""" +
                (1..14).joinToString("") { "<p>Длинное примечание, абзац $it. Это примечание нарочно длинное, чтобы проверить окно примечания: оно открывается наполовину, раскрывается вверх и прокручивается.</p>" } +
                """<p>Последний абзац длинного примечания.</p></section></body></FictionBook>""").byteInputStream(),
        ),
    )

    private var closed = false

    private fun show(href: String) {
        compose.setContent { HintReaderTheme { NoteSheet(book, href, fontId = null, onClose = { closed = true }) } }
        compose.waitForIdle()
    }

    @Test
    fun shortNoteIsShownWhole() {
        show("#n1")
        compose.onNodeWithText("Короткое примечание.").assertIsDisplayed()
    }

    @Test
    fun longNoteOpensHalfwayExpandsAndScrolls() {
        show("#n2")
        val first = compose.onNodeWithText("Длинное примечание, абзац 1.", substring = true)
        first.assertIsDisplayed()
        compose.onNodeWithText("Последний абзац длинного примечания.").assertIsNotDisplayed()
        // The scroll container's own top moves only when the sheet expands (scrolling moves its
        // content, not the container).
        val sheet = compose.onNodeWithTag(NOTE_TAG)
        val halfTop = sheet.fetchSemanticsNode().boundsInRoot.top

        sheet.performTouchInput { swipeUp() }
        compose.waitForIdle()
        val expandedTop = sheet.fetchSemanticsNode().boundsInRoot.top
        assertTrue("the sheet expanded: top $halfTop → $expandedTop", expandedTop < halfTop - 100)

        compose.onNodeWithText("Последний абзац длинного примечания.").performScrollTo().assertIsDisplayed()
        assertTrue("still open", !closed)
    }

    @Test
    fun oneBackClosesAnExpandedNote() {
        show("#n2")
        compose.onNodeWithTag(NOTE_TAG).performTouchInput { swipeUp() }
        compose.waitForIdle()
        Espresso.pressBack()
        compose.waitForIdle()
        assertTrue("closed by one Back", closed)
    }

    @Test
    fun oneBackClosesAShortNote() {
        show("#n1")
        Espresso.pressBack()
        compose.waitForIdle()
        assertTrue("closed by one Back", closed)
    }
}
