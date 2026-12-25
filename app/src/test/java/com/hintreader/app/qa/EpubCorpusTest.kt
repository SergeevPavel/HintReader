package com.hintreader.app.qa

import com.hintreader.app.reader.style.BlockStyler
import com.hintreader.app.reader.style.ImageBlock
import com.hintreader.app.reader.style.SpanStyle
import com.hintreader.app.reader.style.TextBlock
import com.hintreader.epub.EpubParser
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

/**
 * EPUB part of the corpus (`scripts/fetch-corpus.sh`; skipped if absent): every book parses and
 * styles, and its text is all there, in order. The text is taken from the files by simple text
 * replacements here, not with the parser under test.
 */
class EpubCorpusTest {

    private val books: List<File> =
        File("../testdata/corpus").listFiles { f -> f.name.endsWith(".epub") }?.sortedBy { it.name }.orEmpty()

    @Test
    fun corpusParsesStylesAndKeepsAllText() {
        assumeTrue("corpus not downloaded (scripts/fetch-corpus.sh)", books.isNotEmpty())
        val problems = mutableListOf<String>()
        for (file in books) {
            val t0 = System.nanoTime()
            val book = EpubParser().parse(file)
            val styled = BlockStyler().style(book)
            val ms = (System.nanoTime() - t0) / 1_000_000
            val texts = styled.blocks.filterIsInstance<TextBlock>()
            val source = sourceText(file)
            val lost = firstLost(source, texts.joinToString("") { it.text }.filter(Char::isLetterOrDigit))
            val notes = texts.sumOf { b -> b.spans.count { (it.style as? SpanStyle.Link)?.isNote == true } }
            println(
                "%-46s %-28s %6d blocks %8d chars %4d toc %4d img %4d notes %5s cover | %d ms".format(
                    file.name, book.description.title.take(28), styled.blocks.size, source.length, styled.toc.size,
                    styled.blocks.count { it is ImageBlock }, notes, if (book.coverImage?.read() != null) "has" else "no", ms,
                ),
            )
            if (lost != null) problems += "${file.name}: lost \"$lost\""
            if (styled.toc.isEmpty()) println("  no contents")
        }
        assertTrue(problems.joinToString("\n", "\n"), problems.isEmpty())
    }

    /** The first letters of [source] that [text] does not have in the same order; null if it has them all. */
    private fun firstLost(source: String, text: String): String? {
        var at = 0
        for ((i, c) in source.withIndex()) {
            at = text.indexOf(c, at) + 1
            // After a missing piece the letters are matched further and further ahead, and run out.
            if (at == 0) return source.substring((i - 40).coerceAtLeast(0), (i + 40).coerceAtMost(source.length))
        }
        return null
    }

    /** Letters and digits of the reading order's files, without what is not text. */
    private fun sourceText(file: File): String = ZipFile(file).use { zip ->
        fun read(path: String) = zip.getInputStream(zip.getEntry(path)).use { it.readBytes().toString(Charsets.UTF_8) }
        val opfPath = Regex("full-path=\"([^\"]+)\"").find(read("META-INF/container.xml"))!!.groupValues[1]
        val opf = read(opfPath)
        fun attribute(tag: String, name: String) = Regex("\\s$name\\s*=\\s*[\"']([^\"']*)").find(tag)?.groupValues?.get(1)
        val hrefs = Regex("<(?:opf:)?item\\s[^>]*>").findAll(opf).associate { attribute(it.value, "id") to attribute(it.value, "href") }
        Regex("<(?:opf:)?itemref\\s[^>]*>").findAll(opf).joinToString("") { ref ->
            val href = java.net.URLDecoder.decode(hrefs.getValue(attribute(ref.value, "idref"))!!, "UTF-8")
            val html = read(File(File(opfPath).parent.orEmpty(), href).path)
            letters(html)
        }
    }

    private fun letters(html: String): String = html
        .substringAfter("<body", "").substringAfter(">")
        .replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("<((?:\\w+:)?(?:script|style|title|template|audio|video|iframe|object|math))\\b(?:[^>]*[^/>])?>.*?</\\1>", RegexOption.DOT_MATCHES_ALL), "")
        .let(::withoutHidden)
        .replace(Regex("<[^>]*>"), "")
        .replace(Regex("&#x([0-9a-fA-F]+);")) { String(Character.toChars(it.groupValues[1].toInt(16))) }
        .replace(Regex("&#([0-9]+);")) { String(Character.toChars(it.groupValues[1].toInt())) }
        .replace(Regex("&\\w+;"), "")
        .filter(Char::isLetterOrDigit)

    /** Without elements that are hidden or hold a page number of the printed edition. */
    private fun withoutHidden(html: String): String {
        val start = HIDDEN.find(html) ?: return html
        var depth = 1
        val end = Regex("<(/?)${start.groupValues[1]}\\b[^>]*?(/?)>").findAll(html, start.range.last + 1).first {
            if (it.groupValues[1].isNotEmpty()) depth-- else if (it.groupValues[2].isEmpty()) depth++
            depth == 0
        }
        return withoutHidden(html.removeRange(start.range.first, end.range.last + 1))
    }

    private companion object {
        val HIDDEN = Regex("<(\\w+)\\s[^>]*(?:\\bhidden=|type=\"pagebreak\"|doc-pagebreak)[^>]*(?<!/)>")
    }
}
