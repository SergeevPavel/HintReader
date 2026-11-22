package com.hintreader.dict

/**
 * V. K. Mueller's English–Russian dictionary (mueller-dict, GPL-2.0) from a [DictionaryStore].
 *
 * A word without an exact headword also matches without its punctuation (*bles-sed*, split
 * in the book, → *blessed*), then a headword spelled with hyphens, spaces or dots
 * (*pocketbook* → *pocket-book*, *phd* → *Ph.D.*): compound spellings vary between books and
 * the dictionary.
 *
 * Letter case: an all-capital headword (*IS*, an abbreviation) is shown for a word that is not
 * all capitals only when the key has nothing else, and first for a word in capitals.
 */
class MuellerDictionary(private val store: DictionaryStore) : Dictionary {
    override val name = NAME

    override fun contains(headword: String): Boolean {
        val key = headword.lowercase()
        val loose = DictionaryFile.looseKey(key)
        return store.hasHeadword(SOURCE, key) ||
            (loose != key && store.hasHeadword(SOURCE, loose)) ||
            store.hasHeadword(SOURCE, loose, loose = true)
    }

    override fun entries(headword: String): List<DictEntry> {
        val key = headword.lowercase()
        val loose = DictionaryFile.looseKey(key)
        val articles = store.articles(SOURCE, key)
            .ifEmpty { if (loose != key) store.articles(SOURCE, loose) else emptyList() }
            .ifEmpty { store.articles(SOURCE, loose, loose = true) }
        val asked = headword.isAllCaps()
        val shown = if (asked) articles.sortedBy { !it.headword.isAllCaps() } else articles.filter { !it.headword.isAllCaps() }.ifEmpty { articles }
        return shown.map { DictEntry(it.headword, via = null, MuellerFormatter.format(it.body), NAME) }
    }

    /** Two or more letters, all capitals (*IS*, *Ph.D.* is not: it has a lowercase letter). */
    private fun String.isAllCaps() = count { it.isLetter() } >= 2 && none { it.isLowerCase() }

    companion object {
        const val SOURCE = "mueller"
        const val NAME = "Mueller English–Russian Dictionary"
    }
}

/**
 * Mueller's plain-text markup → [ArticleText]. The markup: the headword on the first line, then
 * paragraphs separated by blank lines, nested by indentation (2 spaces per level: homonym
 * "I", part of speech "1.", sense "1)"), wrapped at ~70 columns; labels start with "_"
 * ("_n.", "_разг."); transcriptions in brackets.
 *
 * Deliberately light (PM: the full article for now, prettified later).
 */
object MuellerFormatter {
    private val MARKER = Regex("""^(?:[IVX]+|\d+\.|\d+\)|[а-я]\)|\*\)|#\))(?=\s|$)""")
    private val TOKEN = Regex("""\[[^\]\n]*]|(?<![\p{L}\d])_[\p{L}][\p{L}\-]*\.?""")

    fun format(body: String): ArticleText {
        val blocks = body.split(Regex("""\n[ \t]*\n""")).filter { it.isNotBlank() }
        // The first block is the headword line: the UI shows DictEntry.headword instead.
        val paragraphs = blocks.drop(1).map { block ->
            val lines = block.lines().filter { it.isNotBlank() }
            val indent = lines.first().takeWhile { it == ' ' }.length / 2 - 1
            paragraph(indent.coerceAtLeast(0), lines.joinToString(" ") { it.trim() })
        }
        return ArticleText(paragraphs)
    }

    private fun paragraph(indent: Int, text: String): ArticleParagraph {
        val runs = mutableListOf<ArticleRun>()
        var rest = text
        MARKER.find(rest)?.let {
            runs += ArticleRun(it.value, RunStyle.Marker)
            rest = rest.substring(it.range.last + 1)
        }
        var at = 0
        for (m in TOKEN.findAll(rest)) {
            if (m.range.first > at) runs += ArticleRun(rest.substring(at, m.range.first), RunStyle.Plain)
            runs += if (m.value.startsWith("[")) ArticleRun(m.value, RunStyle.Transcription)
            else ArticleRun(m.value.substring(1), RunStyle.Label)
            at = m.range.last + 1
        }
        if (at < rest.length) runs += ArticleRun(rest.substring(at), RunStyle.Plain)
        return ArticleParagraph(indent, runs)
    }
}
