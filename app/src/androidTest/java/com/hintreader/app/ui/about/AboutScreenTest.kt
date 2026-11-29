package com.hintreader.app.ui.about

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hintreader.app.ui.theme.HintReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The About screen (B-57): every credit opens its bundled licence text. */
@RunWith(AndroidJUnit4::class)
class AboutScreenTest {

    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyCreditHasItsLicenceText() {
        for (credit in Credit.entries) {
            val paragraphs = context.assets.open(credit.asset).bufferedReader().use { reflowLicence(it.readText()) }
            assertTrue("${credit.asset} is too short", paragraphs.size > 10)
        }
    }

    @Test
    fun tappingACreditOpensIt() {
        val opened = mutableListOf<Credit>()
        compose.setContent { HintReaderTheme { AboutScreen(onBack = {}, onCredit = { opened += it }) } }
        for (credit in Credit.entries) compose.onNodeWithTag("credit-${credit.id}").performScrollTo().performClick()
        assertEquals(Credit.entries, opened)
    }

    @Test
    fun licenceScreenShowsTheText() {
        compose.setContent { HintReaderTheme { LicenceScreen(Credit.Mueller, onBack = {}) } }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("GNU GENERAL PUBLIC LICENSE", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("GNU GENERAL PUBLIC LICENSE Version 2, June 1991").assertIsDisplayed()
        compose.onNodeWithTag("licence-text").assertIsDisplayed()
    }

}
