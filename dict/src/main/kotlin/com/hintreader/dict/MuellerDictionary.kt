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
 * ("_n.", "_разг."); transcriptions in brackets. A homonym ("III [maɪˈnju:t] _a.") or numbered
 * part of speech ("2. _v.") whose first label is a part of speech is tagged with it
 * ([ArticleParagraph.partOfSpeech]), with the forms it lists in parentheses ("2. _v. (led)",
 * "_v. (went; gone)") and whether its homonym is labelled obsolete, archaic, poetic or
 * dialect ("II [ˈtaɪə] _уст.").
 *
 * Deliberately light (PM: the full article for now, prettified later).
 */
object MuellerFormatter {
    private val MARKER = Regex("""^(?:[IVX]+|\d+\.|\d+\)|[а-я]\)|\*\)|#\))(?=\s|$)""")

    /** Markers of blocks that may name a part of speech: homonyms and numbered parts of speech. */
    private val BLOCK_MARKER = Regex("""^(?:[IVX]+|\d+\.)$""")
    private val PARTS_OF_SPEECH = mapOf(
        "n." to PartOfSpeech.Noun, "v." to PartOfSpeech.Verb, "a." to PartOfSpeech.Adjective, "adv." to PartOfSpeech.Adverb,
    )
    private val UNCOMMON_LABELS = setOf("уст.", "арх.", "поэт.", "диал.")

    /** The first parenthesis of a block's opening line and the Latin words in it: its forms. */
    private val FORMS = Regex("""\(([^)]*)\)""")
    private val LATIN_WORD = Regex("""[A-Za-z][A-Za-z'\-]*""")
    /** Phonetic sign for a long vowel; the source writes a colon. */
    private const val LENGTH_MARK = 'ː'
    private val TOKEN = Regex("""\[[^\]\n]*]|(?<![\p{L}\d])_[\p{L}][\p{L}\-]*\.?""")

    fun format(body: String): ArticleText {
        val blocks = body.split(Regex("""\n[ \t]*\n""")).filter { it.isNotBlank() }
        // The first block is the headword line: the UI shows DictEntry.headword instead.
        val headword = blocks.firstOrNull()?.trim()?.lowercase().orEmpty()
        var homonymUncommon = false
        val paragraphs = blocks.drop(1).flatMap { block ->
            val lines = block.lines().filter { it.isNotBlank() }
            val indent = lines.first().takeWhile { it == ' ' }.length / 2 - 1
            val text = lines.joinToString(" ") { it.trim() }
            val kind = when {
                text.startsWith("#)") -> PhraseKind.PhrasalVerb
                text.startsWith("*)") -> PhraseKind.Idiom
                else -> null
            }
            if (kind != null) return@flatMap phraseEntries(indent.coerceAtLeast(0), text, kind, headword)
            val p = paragraph(indent.coerceAtLeast(0), text)
            val marker = p.runs.firstOrNull()?.takeIf { it.style == RunStyle.Marker }?.text
            if (marker != null && marker.all { it in "IVX" }) {
                homonymUncommon = p.runs.any { it.style == RunStyle.Label && it.text in UNCOMMON_LABELS }
            }
            listOf(if (p.partOfSpeech != null) p.copy(uncommon = homonymUncommon, forms = formsOf(p)) else p)
        }
        return ArticleText(paragraphs)
    }

    /**
     * The phrasal-verb (`#)`) or idiom (`*)`) section, one paragraph per entry, all at the
     * section's indent (the marker stays on the first), so an entry can be the focused block.
     * Entries are separated by `;` outside parentheses; a part starts a new entry when it starts
     * with the headword and an English word (*give up*) in the phrasal-verb section, with an
     * English word in the idiom section, unless it repeats the current entry's phrase. Other
     * parts (more senses, examples) stay with their entry.
     */
    private fun phraseEntries(indent: Int, text: String, kind: PhraseKind, headword: String): List<ArticleParagraph> {
        val marker = text.substring(0, 2)
        val parts = splitOutsideParentheses(text.substring(2).trim())
        val entries = mutableListOf<StringBuilder>()
        for (part in parts) {
            // An example that repeats the entry's own phrase ("come down with your money!" in
            // *come down*) belongs to it.
            val current = entries.lastOrNull()?.let { phraseOf(it.toString()) }?.lowercase()
            val starts = entries.isEmpty() || (current == null || !part.lowercase().startsWith("$current ")) && when (kind) {
                PhraseKind.PhrasalVerb -> part.lowercase().startsWith("$headword ") && part.length > headword.length + 1 && part[headword.length + 1] in 'a'..'z'
                PhraseKind.Idiom -> part.first().let { it in 'a'..'z' || it in 'A'..'Z' }
            }
            if (starts) entries += StringBuilder(part) else entries.last().append("; ").append(part)
        }
        return entries.mapIndexed { i, entry ->
            val p = paragraph(indent, if (i == 0) "$marker $entry" else entry.toString())
            p.copy(phrase = phraseOf(entry.toString())?.let { Phrase(it, kind) })
        }
    }

    /** `;`-separated parts of [text], not splitting inside parentheses. */
    private fun splitOutsideParentheses(text: String): List<String> {
        val parts = mutableListOf<String>()
        var depth = 0
        var start = 0
        for ((i, c) in text.withIndex()) {
            when (c) {
                '(' -> depth++
                ')' -> depth = (depth - 1).coerceAtLeast(0)
                ';' -> if (depth == 0) {
                    parts += text.substring(start, i)
                    start = i + 1
                }
            }
        }
        parts += text.substring(start)
        return parts.map { it.trim() }.filter { it.isNotEmpty() }
    }

    /**
     * The English lead of an entry, up to its translation, a sense marker (`а)`), a label, a
     * parenthesis or a colon: "give up", "to give smb. the slip". Null unless it has two words or more.
     */
    private fun phraseOf(entry: String): String? {
        val end = PHRASE_END.find(entry)?.range?.first ?: entry.length
        val lead = entry.substring(0, end).trim().trimEnd(',', '.', ':', ';', ' ').trim()
        return lead.takeIf { it.contains(' ') && it.first().isLetter() }
    }

    /** A translation, a parenthesis, a colon, a sense marker (` а)`) or a label (` _разг.`). */
    private val PHRASE_END = Regex("""[\u0400-\u04FF(:]|\s[а-я]\)|\s_""")

    /** Forms listed right after the part-of-speech label: "(went; gone)", "(led)". */
    private fun formsOf(p: ArticleParagraph): Set<String> {
        val label = p.runs.indexOfFirst { it.style == RunStyle.Label }
        // Plain text only: a transcription inside the parenthesis ("(dipped [dɪpt], dipt)") is skipped.
        val after = p.runs.drop(label + 1).filter { it.style == RunStyle.Plain }.joinToString("") { it.text }.trimStart()
        if (!after.startsWith("(")) return emptySet()
        val inside = FORMS.find(after)?.groupValues?.get(1) ?: return emptySet()
        return LATIN_WORD.findAll(inside).map { it.value.lowercase() }.toSet()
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
            runs += if (m.value.startsWith("[")) ArticleRun(m.value.replace(':', LENGTH_MARK), RunStyle.Transcription)
            else ArticleRun(m.value.substring(1), RunStyle.Label)
            at = m.range.last + 1
        }
        if (at < rest.length) runs += ArticleRun(rest.substring(at), RunStyle.Plain)
        val opensBlock = runs.firstOrNull()?.let { it.style == RunStyle.Marker && BLOCK_MARKER.matches(it.text) } == true
        val part = if (opensBlock) runs.firstOrNull { it.style == RunStyle.Label }?.let { PARTS_OF_SPEECH[it.text] } else null
        return ArticleParagraph(indent, runs, part)
    }
}
