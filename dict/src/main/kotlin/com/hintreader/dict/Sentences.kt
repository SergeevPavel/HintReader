package com.hintreader.dict

/**
 * A word with the sentence it was read in.
 *
 * @property text the sentence (or two, see [Sentences.around]), possibly shortened with "…".
 * @property wordStart start of the word in [text].
 * @property wordEnd end of the word in [text], exclusive.
 */
data class SentenceContext(val text: String, val wordStart: Int, val wordEnd: Int) {
    val word: String get() = text.substring(wordStart, wordEnd)
}

/**
 * Cuts the sentence around a word out of a paragraph of English text: the context saved with a
 * lookup and sent to an AI model.
 *
 * A sentence ends at `.` `!` `?` `…` (possibly repeated, followed by closing quotes or
 * brackets) when what follows is not a lowercase letter: in *“Yes!” he said.* the attribution
 * stays with the speech. A full stop after a known abbreviation (*Mr.*, *e.g.*) or an initial
 * (*J. R. R.*) ends nothing.
 */
object Sentences {
    /** Fewer words than this make a sentence too short to make sense alone (*“No,” he said.*). */
    const val MIN_WORDS = 6

    /** Longest context kept, in characters; a longer one is cut around the word. */
    const val MAX_LENGTH = 400

    private val ABBREVIATIONS = setOf(
        "mr", "mrs", "ms", "messrs", "dr", "st", "mt", "prof", "rev", "gen", "col", "capt", "lt",
        "sgt", "maj", "gov", "sen", "rep", "hon", "jr", "sr", "esq", "vs", "etc", "e.g", "i.e",
        "cf", "viz", "vol", "ch", "chap", "pp", "fig", "approx", "ft", "lb", "oz",
        "a.m", "p.m", "ave", "co", "inc", "ltd", "bros",
    )
    private const val TERMINATORS = ".!?…"
    private const val SOFT_HYPHEN = '\u00AD'
    private const val CLOSERS = "\"'”’»)]"

    /**
     * The sentence of [text] containing the word at [wordStart] until [wordEnd] (exclusive);
     * when it has fewer than [MIN_WORDS] words, the previous sentence is added (the next one
     * when there is none).
     */
    fun around(text: String, wordStart: Int, wordEnd: Int): SentenceContext {
        val span = span(text, wordStart, wordEnd)
        val start = span.first
        return withoutSoftHyphens(shorten(text.substring(start, span.last + 1), wordStart - start, wordEnd - start))
    }

    /** Where in [text] the context of [around] comes from, before it is shortened. */
    fun span(text: String, wordStart: Int, wordEnd: Int): IntRange {
        require(wordStart in 0..wordEnd && wordEnd <= text.length) { "word $wordStart..$wordEnd outside the text" }
        val spans = split(text)
        val i = spans.indexOfFirst { wordStart < it.last + 1 }.let { if (it < 0) spans.lastIndex else it }
        var first = i
        var last = i
        if (wordCount(text, spans[i]) < MIN_WORDS) {
            if (i > 0) first = i - 1 else if (i < spans.lastIndex) last = i + 1
        }
        return spans[first].first..spans[last].last
    }

    /** Soft hyphens (books mark hyphenation points with them) removed, the word's range kept. */
    private fun withoutSoftHyphens(c: SentenceContext): SentenceContext {
        if (SOFT_HYPHEN !in c.text) return c
        fun shifted(index: Int) = index - (0 until index).count { c.text[it] == SOFT_HYPHEN }
        return SentenceContext(c.text.replace(SOFT_HYPHEN.toString(), ""), shifted(c.wordStart), shifted(c.wordEnd))
    }

    /** Sentences of [text] as ranges, trimmed of surrounding whitespace; together they cover every non-space character. */
    internal fun split(text: String): List<IntRange> {
        val result = mutableListOf<IntRange>()
        var start = 0
        var i = 0
        while (i < text.length) {
            if (text[i] in TERMINATORS) {
                var end = i + 1
                while (end < text.length && text[end] in TERMINATORS) end++
                while (end < text.length && text[end] in CLOSERS) end++
                if (endsSentence(text, i, end)) {
                    addTrimmed(text, start, end, result)
                    start = end
                }
                i = end
            } else {
                i++
            }
        }
        addTrimmed(text, start, text.length, result)
        if (result.isEmpty()) result += 0 until text.length
        return result
    }

    /** Whether the terminator at [at] (its run ending before [end]) ends a sentence. */
    private fun endsSentence(text: String, at: Int, end: Int): Boolean {
        if (end < text.length && !text[end].isWhitespace()) return false // "3.5", "e.g.", "Yes!—"
        val next = (end until text.length).firstOrNull { !text[it].isWhitespace() } ?: return true
        if (text[next].isLowerCase()) return false
        if (text[at] == '.' && end == at + 1) {
            val word = wordBefore(text, at)
            if (word.length == 1 && word[0].isUpperCase()) return false // an initial: J. R. R. Tolkien
            if (word.lowercase() in ABBREVIATIONS) return false
        }
        return true
    }

    /** Letters and inner dots right before [at]: "Mr" in "Mr.", "e.g" in "e.g.". */
    private fun wordBefore(text: String, at: Int): String {
        var s = at
        while (s > 0 && (text[s - 1].isLetter() || (text[s - 1] == '.' && s >= 2 && text[s - 2].isLetter()))) s--
        return text.substring(s, at)
    }

    private fun addTrimmed(text: String, from: Int, to: Int, into: MutableList<IntRange>) {
        var s = from
        var e = to
        while (s < e && text[s].isWhitespace()) s++
        while (e > s && text[e - 1].isWhitespace()) e--
        if (s < e) into += s until e
    }

    private fun wordCount(text: String, range: IntRange): Int = Words.all(text.substring(range.first, range.last + 1)).count()

    /** At most [MAX_LENGTH] characters around the word, cut at spaces, with "…" where cut. */
    private fun shorten(sentence: String, wordStart: Int, wordEnd: Int): SentenceContext {
        if (sentence.length <= MAX_LENGTH) return SentenceContext(sentence, wordStart, wordEnd)
        val room = (MAX_LENGTH - (wordEnd - wordStart)).coerceAtLeast(0)
        var from = (wordStart - room / 2).coerceAtLeast(0)
        var to = (from + MAX_LENGTH).coerceAtMost(sentence.length).coerceAtLeast(wordEnd)
        from = (to - MAX_LENGTH).coerceAtLeast(0).coerceAtMost(wordStart)
        // Move the cuts inwards to spaces, so no word is cut in half.
        if (from > 0) sentence.indexOf(' ', from).takeIf { it in from until wordStart }?.let { from = it + 1 }
        if (to < sentence.length) sentence.lastIndexOf(' ', to).takeIf { it >= wordEnd }?.let { to = it }
        val prefix = if (from > 0) "…" else ""
        val suffix = if (to < sentence.length) "…" else ""
        val text = prefix + sentence.substring(from, to).trim() + suffix
        val shift = prefix.length - from - (sentence.substring(from, to).length - sentence.substring(from, to).trimStart().length)
        return SentenceContext(text, wordStart + shift, wordEnd + shift)
    }
}
