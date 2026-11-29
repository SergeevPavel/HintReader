package com.hintreader.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * [Sentences] on the English QA corpus (testdata/corpus/br_en_*): every word of every paragraph
 * gets a context that contains it and is not too long; prints statistics and random samples
 * for review. Skipped when the corpus is absent.
 */
class SentencesCorpusTest {

    @Test
    fun everyWordGetsItsContext() {
        val books = File("../testdata/corpus").listFiles { f -> f.name.startsWith("br_en_") && f.name.endsWith(".fb2") }
            ?.sorted().orEmpty()
        assumeTrue("English corpus missing", books.isNotEmpty())
        val random = Random(7)
        val samples = mutableListOf<String>()
        var words = 0
        var withPrevious = 0
        var cut = 0
        var lengths = 0L
        for (book in books) {
            for (paragraph in paragraphs(book.readText())) {
                for (range in Words.all(paragraph)) {
                    val c = Sentences.around(paragraph, range.first, range.last + 1)
                    assertEquals(paragraph.substring(range.first, range.last + 1), c.word)
                    assertTrue("too long: ${c.text}", c.text.length <= Sentences.MAX_LENGTH + 2)
                    words++
                    lengths += c.text.length
                    if (c.text.startsWith("…") || c.text.endsWith("…") && !paragraph.trimEnd().endsWith("…")) cut++
                    if (Sentences.split(c.text.removePrefix("…").removeSuffix("…")).size > 1) withPrevious++
                    if (random.nextInt(40_000) == 0) samples += "${book.name.removePrefix("br_en_").removeSuffix(".fb2")}: " +
                        c.text.substring(0, c.wordStart) + "[" + c.word + "]" + c.text.substring(c.wordEnd)
                }
            }
        }
        println("Sentences: $words words, average context ${lengths / words} chars, " +
            "two sentences ${"%.1f".format(100.0 * withPrevious / words)} %, cut ${"%.1f".format(100.0 * cut / words)} %")
        samples.forEach(::println)
    }

    /** Text of every `<p>`/`<v>` of the FB2 bodies, tags removed. */
    private fun paragraphs(xml: String): List<String> =
        Regex("(?s)<(p|v)(\\s[^>]*)?>(.*?)</\\1>").findAll(xml.substring(xml.indexOf("<body").coerceAtLeast(0)))
            .map { m ->
                m.groupValues[3].replace(Regex("<[^>]+>"), "")
                    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
                    .replace(Regex("\\s+"), " ").trim()
            }
            .filter { it.isNotEmpty() }
            .toList()
}
