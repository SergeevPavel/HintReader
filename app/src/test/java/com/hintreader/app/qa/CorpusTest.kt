package com.hintreader.app.qa

import com.hintreader.app.reader.style.BlockStyler
import com.hintreader.app.reader.style.ImageBlock
import com.hintreader.app.reader.style.Role
import com.hintreader.app.reader.style.TextBlock
import com.hintreader.fb2.Fb2Input
import com.hintreader.fb2.PullFb2Parser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File

/**
 * Real-world corpus check (run `scripts/fetch-corpus.sh` first; skipped if absent):
 * every book parses and styles, and no body text is lost on the way.
 */
class CorpusTest {

    private val dir = File("../testdata/corpus")
    private val books: List<File> =
        dir.listFiles { f -> f.name.endsWith(".fb2") || f.name.endsWith(".fb2.zip") }?.sortedBy { it.name }.orEmpty()

    /** Counted characters: not whitespace, not dashes (typography turns `--` into `—`). */
    private fun counted(c: Char) = !c.isWhitespace() && c != '-' && c != '—' && c != '–'

    /** Counted characters of all text inside <body> elements, as written in the file. */
    private fun sourceBodyChars(file: File): Int {
        val xml = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
        file.inputStream().buffered().use { input ->
            xml.setInput(Fb2Input.unwrap(input), null)
            for ((name, value) in listOf("nbsp" to " ", "mdash" to "—", "ndash" to "–", "hellip" to "…", "laquo" to "«", "raquo" to "»")) {
                runCatching { xml.defineEntityReplacementText(name, value) }
            }
            var inBody = 0
            var count = 0
            while (true) {
                when (xml.next()) {
                    XmlPullParser.START_TAG -> if (xml.name == "body") inBody++
                    XmlPullParser.END_TAG -> if (xml.name == "body") inBody--
                    XmlPullParser.TEXT -> if (inBody > 0) count += xml.text.count(::counted)
                    XmlPullParser.END_DOCUMENT -> return count
                }
            }
        }
    }

    @Test
    fun corpusParsesStylesAndKeepsAllText() {
        assumeTrue("corpus not downloaded (scripts/fetch-corpus.sh)", books.isNotEmpty())
        val report = StringBuilder("\nCorpus report:\n")
        for (file in books) {
            val t0 = System.nanoTime()
            val fb2 = file.inputStream().buffered().use { PullFb2Parser().parse(it) }
            val styled = BlockStyler().style(fb2)
            val ms = (System.nanoTime() - t0) / 1_000_000
            val text = styled.blocks.filterIsInstance<TextBlock>()
            val styledChars = text.sumOf { b -> b.text.count(::counted) }
            val sourceChars = sourceBodyChars(file)
            val roles = styled.blocks.groupingBy { it.role }.eachCount()
            val noteRefs = text.sumOf { b -> b.spans.count { (it.style as? com.hintreader.app.reader.style.SpanStyle.Link)?.isNote == true } }
            report.append(
                "%-34s %-28s %6d blocks %8d chars %4d toc %3d img %4d note refs | %s | %d ms%n".format(
                    file.name, fb2.description.title.take(28), styled.blocks.size, styledChars, styled.toc.size,
                    styled.blocks.count { it is ImageBlock }, noteRefs,
                    Role.entries.filter { (roles[it] ?: 0) > 0 }.joinToString(" ") { "${it.name}=${roles[it]}" }, ms,
                ),
            )
            assertTrue("${file.name}: has text", text.isNotEmpty())
            assertEquals("${file.name}: body text chars (source vs styled)", sourceChars, styledChars)
        }
        println(report)
    }

    /** B-3: Chekhov's stories (all titled "Примечания" in the file) are named after their bold titles. */
    @Test
    fun chekhovChaptersAreNamedAfterTheStories() {
        val file = books.firstOrNull { it.name.startsWith("br_ru_chekhov") }
        assumeTrue("corpus not downloaded (scripts/fetch-corpus.sh)", file != null)
        val styled = file!!.inputStream().buffered().use { BlockStyler().style(PullFb2Parser().parse(it)) }
        val titles = styled.toc.map { it.title }
        assertTrue(titles.toString(), titles.containsAll(listOf("НЕРВЫ", "ДАЧНИКИ", "ВЕДЬМА")))
        // Left: the real notes section and "Брак через 10-15 лет", whose title paragraph has broken
        // markup (stray `color=darkred>` text between the bold parts), so it is not all bold.
        assertEquals(2, titles.count { it.equals("Примечания", ignoreCase = true) })
    }
}
