package com.hintreader.dict

import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Phrasal verbs, idioms and multi-word headwords found with the real dictionary file. */
class PhraseFinderTest {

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

    private fun finder(): PhraseFinder {
        val s = store
        assumeTrue("dictionary file not built", s != null)
        val normalizer = EnglishNormalizer(StoreFormIndex(s!!))
        return PhraseFinder(normalizer, DictionaryLookup(normalizer, listOf(MuellerDictionary(s))))
    }

    /** "[gave] … up → give up (give #5)" for the [word]'s occurrence in [sentence]. */
    private fun found(sentence: String, word: String): String? {
        val start = Regex("\\b${Regex.escape(word)}\\b").find(sentence)!!.range.first
        val m = finder().find(sentence, sentence.indices, start until start + word.length) ?: return null
        return "${m.phrase.text} [${m.phrase.kind}] in ${m.entry.headword} @${m.entry.focus}: ${m.words.joinToString(" ") { sentence.substring(it.first, it.last + 1) }}"
    }

    @Test
    fun phrasalVerbsWhicheverWordIsPressed() {
        assertEquals("give up [PhrasalVerb] in give @28: gave up", found("She gave up smoking the year her father died.", "gave"))
        assertEquals("give up [PhrasalVerb] in give @28: gave up", found("She gave up smoking the year her father died.", "up"))
        assertEquals("run into [PhrasalVerb] in run @77: ran into", found("She ran into an old friend at the station.", "ran"))
    }

    @Test
    fun anObjectMayComeBetweenVerbAndParticle() {
        assertEquals("give up [PhrasalVerb] in give @28: gave up", found("He gave it up at last.", "gave"))
        assertEquals("give back [PhrasalVerb] in give @21: gave back", found("He gave the money back to the old man.", "back"))
    }

    @Test
    fun idiomsWithPlaceholdersAndMultiWordHeadwords() {
        assertEquals("to give smb. the slip [Idiom] in slip @19: gave the slip", found("They gave him the slip in the crowd.", "slip"))
        assertEquals("by and large [Idiom] in by @13: By and large", found("By and large the plan worked.", "large"))
        assertEquals("ad hoc [Idiom] in ad hoc @null: ad hoc", found("An ad hoc committee was formed.", "hoc"))
    }

    @Test
    fun noExpressionNoMatch() {
        assertNull(found("She gave me a book yesterday.", "gave"))
        assertNull(found("The lands were falling far and wide into waste.", "wide")) // not an entry in Mueller
    }

    /**
     * On the English corpus: how often a press finds an expression, how long it takes, and
     * random matches to check by hand for false ones. Every 400th word, so it stays quick.
     */
    @Test
    fun corpusMeasurement() {
        val books = File("../testdata/corpus").listFiles { f -> f.name.startsWith("br_en_") && f.name.endsWith(".fb2") }?.sorted().orEmpty()
        assumeTrue("English corpus missing", books.isNotEmpty())
        val finder = finder()
        val random = Random(11)
        var tried = 0
        var matched = 0
        var nanos = 0L
        val kinds = mutableMapOf<PhraseKind, Int>()
        val samples = mutableListOf<String>()
        var n = 0
        for (book in books) {
            val xml = book.readText()
            for (m in Regex("(?s)<p(\\s[^>]*)?>(.*?)</p>").findAll(xml.substring(xml.indexOf("<body").coerceAtLeast(0)))) {
                val p = m.groupValues[2].replace(Regex("<[^>]+>"), "").replace("&amp;", "&").replace(Regex("\\s+"), " ").trim()
                for (w in Words.all(p)) {
                    if (n++ % 400 != 0) continue
                    tried++
                    val started = System.nanoTime()
                    val span = Sentences.span(p, w.first, w.last + 1)
                    val match = finder.find(p, span, w)
                    nanos += System.nanoTime() - started
                    if (match == null) continue
                    matched++
                    kinds.merge(match.phrase.kind, 1, Int::plus)
                    if (random.nextInt(4) == 0 && samples.size < 40) {
                        val words = match.words.joinToString(" ") { p.substring(it.first, it.last + 1) }
                        samples += "[${Words.text(p, w)}] $words → ${match.phrase.text} (${match.entry.headword})  «${p.substring(span.first, span.last + 1).take(140)}»"
                    }
                }
            }
        }
        println("Phrases: $matched of $tried presses (${"%.1f".format(100.0 * matched / tried)} %), $kinds, ${nanos / tried / 1_000_000} ms per press on average")
        samples.forEach(::println)
    }
}
