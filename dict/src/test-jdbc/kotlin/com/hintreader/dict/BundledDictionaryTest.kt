package com.hintreader.dict

import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test

/** The real dictionary file (app asset, built by scripts/build-dictionary.sh). */
class BundledDictionaryTest {

    companion object {
        private var store: JdbcStore? = null

        @BeforeClass @JvmStatic
        fun open() {
            store = JdbcStore.bundledFile()?.let(::JdbcStore)
        }

        @AfterClass @JvmStatic
        fun close() {
            store?.close()
        }
    }

    private fun lookup(): WordLookup {
        val s = store
        assumeTrue("dictionary file not built", s != null)
        return DictionaryLookup(EnglishNormalizer(StoreFormIndex(s!!)), listOf(MuellerDictionary(s)))
    }

    @Test
    fun metadataMatchesTheFileName() {
        lookup()
        assertEquals(DictionaryFile.FORMAT.toString(), store!!.meta("format"))
        assertEquals("en-ru-${store!!.meta("version")}.db", JdbcStore.bundledFile()!!.name)
    }

    @Test
    fun headwordHasItsArticle() {
        val bank = lookup().lookup("bank").entries.first()
        assertEquals("bank", bank.headword)
        assertTrue(bank.article.plainText, "берег" in bank.article.plainText)
        assertTrue(bank.article.paragraphs.any { p -> p.runs.any { it.style == RunStyle.Transcription && it.text == "[bæŋk]" } })
    }

    @Test
    fun irregularFormsReachTheirLemma() {
        val l = lookup()
        assertEquals(listOf("went", "go"), l.lookup("went").entries.map { it.headword }.distinct())
        assertEquals(listOf("child"), l.lookup("children").entries.map { it.headword }.distinct().filter { it != "children" })
        assertTrue("mouse" in l.lookup("mice").entries.map { it.headword })
        assertTrue("stop" in l.lookup("stopped").entries.map { it.headword })
    }

    @Test
    fun formsTableHasNoNoiseForCommonWords() {
        val l = lookup()
        fun heads(w: String) = l.lookup(w).entries.map { it.headword }.distinct()
        assertEquals(listOf("his"), heads("his")) // not "hi" (Wiktionary: plural of hi)
        assertEquals(listOf("has", "have"), heads("has")) // not "ha"
        assertEquals(listOf("was", "be"), heads("was"))
        assertTrue(heads("leaves").containsAll(listOf("leave", "leaf")))
        assertTrue(heads("lives").containsAll(listOf("life", "live")))
        assertTrue("imagine" in heads("imagines"))
        assertTrue("doe" !in heads("does") && "doe" !in heads("doing"))
        assertTrue("singe" !in heads("singing") && "lye" !in heads("lying"))
        assertTrue("wend" !in heads("went"))
    }

    /** B-40: the article opens at the homonym / part of speech of the pressed form. */
    @Test
    fun inflectedFormOpensAtItsPartOfSpeech() {
        val l = lookup()
        fun focus(word: String): String? = l.lookup(word).entries.firstNotNullOfOrNull { e ->
            e.focus?.let { i -> e.article.paragraphs[i].runs.joinToString("") { it.text } }
        }
        assertEquals("III [maɪˈnjuːt] a.", focus("minutest"))
        assertTrue(focus("booked")!!.startsWith("2. v."))
        assertTrue(focus("led")!!, focus("led")!!.startsWith("2. v. (led)")) // lead II, not I (свинец)
        assertTrue(focus("tired")!!, focus("tired")!!.startsWith("III")) // tire III, not the obsolete II
        assertEquals(null, focus("went")) // go: its article starts with the verb
        assertEquals(null, focus("minute")) // the headword itself
        assertEquals(null, focus("minutes")) // noun and verb: no single part of speech
        assertEquals(null, focus("peering")) // peer I or II: both have a verb
    }

    @Test
    fun lookupIsFast() {
        val l = lookup()
        val words = listOf("went", "children", "bank", "mice", "better", "go", "Wemmick", "contemptuously")
        repeat(20) { words.forEach(l::lookup) } // warm up
        val start = System.nanoTime()
        repeat(100) { words.forEach(l::lookup) }
        val ms = (System.nanoTime() - start) / 1e6 / (100 * words.size)
        println("BundledDictionaryTest: %.3f ms per lookup".format(ms))
        assertTrue("$ms ms", ms < 20)
    }

    /**
     * The formatter loses no text of any article (letters and digits, in order) while splitting
     * the phrasal-verb and idiom sections into entries; prints how many entries were found.
     */
    @Test
    fun formattingKeepsEveryLetterOfEveryArticle() {
        lookup()
        fun letters(text: String) = text.filter { it.isLetterOrDigit() }
        var articles = 0
        val phrases = mutableMapOf<PhraseKind, Int>()
        for ((headword, body) in store!!.allArticles()) {
            val raw = body.split(Regex("\n[ \t]*\n")).filter { it.isNotBlank() }.drop(1).joinToString(" ")
            val formatted = MuellerFormatter.format(body)
            assertEquals("text lost in \"$headword\"", letters(raw), letters(formatted.plainText.replace('ː', ':')))
            formatted.paragraphs.mapNotNull { it.phrase }.forEach { phrases.merge(it.kind, 1, Int::plus) }
            articles++
        }
        println("Formatted $articles articles; phrase entries: $phrases")
        assertTrue(articles > 50_000)
    }
}
