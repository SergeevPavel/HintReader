package com.hintreader.app.ui.reader

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.ui.theme.HintReaderTheme
import com.hintreader.dict.DictEntry
import com.hintreader.dict.LookupResult
import com.hintreader.dict.MuellerFormatter
import com.hintreader.dict.TriedForm
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The dictionary sheet (M3 T4): articles, the placeholder and the debug details. */
@RunWith(AndroidJUnit4::class)
class DictionarySheetTest {

    @get:Rule val compose = createComposeRule()

    private fun show(result: LookupResult) {
        compose.setContent { HintReaderTheme { DictionarySheet(result, fontId = null, onClose = {}) } }
        compose.waitForIdle()
    }

    private val went = LookupResult(
        "went",
        listOf(
            DictEntry("went", null, MuellerFormatter.format("went\n\n  [went] _p. от go 1"), "Mueller English–Russian Dictionary"),
            DictEntry("go", "went → go", MuellerFormatter.format("go\n\n  [ɡəu] _v. идти, ходить"), "Mueller English–Russian Dictionary"),
        ),
        listOf(TriedForm("went", "exact", true), TriedForm("go", "form of went", true)),
    )

    @Test
    fun showsEveryArticleWithHowItWasReached() {
        show(went)
        compose.onNodeWithText("went", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("went → go").assertIsDisplayed()
        compose.onNodeWithText("[ɡəu] v. идти, ходить").assertIsDisplayed()
        compose.onNodeWithText("Mueller English–Russian Dictionary").assertIsDisplayed()
    }

    @Test
    fun placeholderWhenNothingFound() {
        show(LookupResult("Wemmick", emptyList(), listOf(TriedForm("Wemmick", "exact", false))))
        compose.onNodeWithText("Wemmick").assertIsDisplayed()
        compose.onNodeWithText("No translation found").assertIsDisplayed()
    }

    @Test
    fun lookupDetailsInTheDevelopmentApp() {
        show(went) // tests run against HintReader Dev, a debuggable build
        compose.onNodeWithText("Lookup details").performClick()
        compose.onNodeWithText("✓ go   (form of went)", substring = true).assertIsDisplayed()
    }
}
