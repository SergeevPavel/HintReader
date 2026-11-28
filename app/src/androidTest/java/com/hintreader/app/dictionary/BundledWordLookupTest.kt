package com.hintreader.app.dictionary

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hintreader.dict.RunStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The bundled dictionary on the device: installed from the assets, looked up, fast. */
@RunWith(AndroidJUnit4::class)
class BundledWordLookupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun looksUpWordsAndForms() {
        val lookup = BundledWordLookup(context)
        val bank = lookup.lookup("bank").entries.first()
        assertTrue("берег" in bank.article.plainText)
        assertTrue(bank.article.paragraphs.any { p -> p.runs.any { it.style == RunStyle.Label && it.text == "n." } })
        assertEquals(listOf("went", "go"), lookup.lookup("went").entries.map { it.headword }.distinct())
        assertTrue("child" in lookup.lookup("children").entries.map { it.headword })
        assertTrue(lookup.lookup("leaves").entries.map { it.headword }.containsAll(listOf("leaf", "leave")))
        assertFalse(lookup.lookup("Wemmick").found)
        // B-40: the form's part of speech (forms table) points at its homonym.
        val minute = lookup.lookup("minutest").entries.single { it.headword == "minute" }
        assertTrue(minute.article.paragraphs[minute.focus!!].runs.joinToString("") { it.text }.startsWith("III"))
    }

    @Test
    fun lookupTimes() {
        val lookup = BundledWordLookup(context)
        var started = System.nanoTime()
        lookup.prepare()
        val prepareMs = (System.nanoTime() - started) / 1e6
        val words = listOf("went", "children", "bank", "mice", "better", "go", "Wemmick", "contemptuously", "set", "get")
        started = System.nanoTime()
        words.forEach(lookup::lookup)
        val firstMs = (System.nanoTime() - started) / 1e6 / words.size
        started = System.nanoTime()
        repeat(10) { words.forEach(lookup::lookup) }
        val ms = (System.nanoTime() - started) / 1e6 / (10 * words.size)
        Log.i("DictionaryPerf", "prepare %.0f ms, first lookups %.2f ms, warm %.2f ms per lookup".format(prepareMs, firstMs, ms))
        assertTrue("$ms ms per lookup", ms < 20)
    }
}
