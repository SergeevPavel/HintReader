package com.hintreader.app.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.ai.AiError
import com.hintreader.app.ai.ExplainState
import com.hintreader.app.ai.Explanation
import com.hintreader.app.ui.theme.HintReaderTheme
import com.hintreader.dict.DictEntry
import com.hintreader.dict.LookupResult
import com.hintreader.dict.MuellerFormatter
import com.hintreader.dict.TriedForm
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The dictionary sheet (M3 T4): articles, the placeholder and the debug details. */
@RunWith(AndroidJUnit4::class)
class DictionarySheetTest {

    @get:Rule val compose = createComposeRule()

    private fun show(result: LookupResult, explain: ExplainState? = null, onExplain: () -> Unit = {}) {
        compose.setContent { HintReaderTheme { DictionarySheet(result, fontId = null, onClose = {}, explain = explain, onExplain = onExplain) } }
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

    @Test
    fun noExplainWithoutAnAiServer() {
        show(went, explain = null)
        compose.onNodeWithText("Translate").assertDoesNotExist()
    }

    @Test
    fun explainButtonAsksForAnExplanation() {
        var asked = 0
        show(LookupResult("Wemmick", emptyList(), emptyList()), ExplainState.Ready) { asked++ }
        compose.onNodeWithText("No translation found").assertIsDisplayed()
        compose.onNodeWithText("Translate").performClick()
        assertEquals(1, asked)
    }

    @Test
    fun answerWithItsModelAndTranslationFirst() {
        show(went, ExplainState.Answered(Explanation("пошёл\nПрошедшее время от go.", "test-model")))
        compose.onNodeWithText("✨ AI · test-model").assertIsDisplayed()
        compose.onNodeWithText("пошёл").assertIsDisplayed()
        compose.onNodeWithText("Прошедшее время от go.").assertIsDisplayed()
    }

    @Test
    fun translatedSentenceHasTheWordHighlighted() {
        show(went, ExplainState.Answered(Explanation("пошёл\nОн **пошёл** домой.\nПрошедшее время от go.", "test-model")))
        compose.onNodeWithText("пошёл").assertIsDisplayed()
        compose.onNodeWithText("Прошедшее время от go.").assertIsDisplayed()
        val text = compose.onNodeWithTag(TRANSLATED_SENTENCE_TAG).assertIsDisplayed()
            .fetchSemanticsNode().config[SemanticsProperties.Text].single()
        assertEquals("Он пошёл домой.", text.text)
        assertEquals(listOf("пошёл"), text.spanStyles.map { text.text.substring(it.start, it.end) })
    }

    @Test
    fun failureExplainsAndOffersARetry() {
        var asked = 0
        show(went, ExplainState.Failed(AiError.RateLimited(30, "Rate limit reached"))) { asked++ }
        compose.onNodeWithText("The service's request limit is reached. Try again in 30 s.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, asked)
    }

    /** An answer to "Translate" stays in view: the sheet does not jump back to the focused entry. */
    @Test
    fun answerIsShownWhenTheArticleWasOpenedAtAnEntry() {
        val body = "go\n\n" + (1..40).joinToString("\n\n") { "  $it) значение номер $it" } + "\n\n  #) go out а) выйти; б) погаснуть\n"
        val article = MuellerFormatter.format(body)
        val focus = article.paragraphs.indexOfFirst { it.phrase != null }
        val result = LookupResult("go", listOf(DictEntry("go", "go out", article, "Mueller", focus = focus)), emptyList())
        var explain by mutableStateOf<ExplainState>(ExplainState.Ready)
        compose.setContent { HintReaderTheme { DictionarySheet(result, fontId = null, onClose = {}, explain = explain) } }
        compose.waitForIdle()
        compose.onNodeWithText("go out а) выйти; б) погаснуть", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Translate").assertIsNotDisplayed()
        explain = ExplainState.Answered(Explanation("погасли\nТрубки погасли.", "m"))
        compose.waitForIdle()
        compose.onNodeWithText("погасли").assertIsDisplayed()
    }
}
