package com.hintreader.dict

/**
 * A multi-word expression found around a pressed word (B-44).
 *
 * @property entry the article explaining it, focused on the expression's entry (none for a
 *   multi-word headword: the whole article is about it).
 * @property phrase the expression as the dictionary writes it.
 * @property words where its words are in the searched text, in order (the pressed one among
 *   them); placeholders (*smb.*) are not included.
 */
data class PhraseMatch(val entry: DictEntry, val phrase: Phrase, val words: List<IntRange>) {
    /** [result] with this expression's article first, opened at its entry. */
    fun applyTo(result: LookupResult): LookupResult =
        result.copy(entries = listOf(entry) + result.entries.filterNot { it.headword == entry.headword && it.source == entry.source })
}

/** Finds the multi-word expression a pressed word is part of; the reader sees only this. */
fun interface PhraseLookup {
    /**
     * The expression in [text] within [span] (its sentence) containing the word at [word];
     * null when there is none. Blocking: call off the main thread.
     */
    fun find(text: String, span: IntRange, word: IntRange): PhraseMatch?
}

/**
 * Finds the phrasal verb, idiom or multi-word headword a pressed word is part of, in its
 * sentence: the entries ([ArticleParagraph.phrase]) of the articles of the words around it,
 * and headwords made of the neighbouring words (*ad hoc*). Blocking: call off the main thread.
 *
 * @param window how many words on each side of the pressed one may hold the expression's
 *   article (*far and wide*: under *far*, two words before *wide*).
 */
class PhraseFinder(
    private val normalizer: WordNormalizer,
    private val lookup: WordLookup,
    private val window: Int = 4,
) : PhraseLookup {
    /**
     * The best expression in [text] within [span] that contains the word at [word]; null when
     * there is none. Longer expressions win, then tighter ones.
     */
    override fun find(text: String, span: IntRange, word: IntRange): PhraseMatch? {
        val ranges = Words.all(text).filter { it.first >= span.first && it.last <= span.last }.toList()
        val pressed = ranges.indexOfFirst { word.first in it }
        if (pressed < 0) return null
        val words = ranges.map { Words.text(text, it) }
        val forms = words.map { formsOf(it) }
        var best: Scored? = null
        fun consider(candidate: Scored) {
            if (best == null || candidate.score > best!!.score) best = candidate
        }

        // Multi-word headwords: 4, 3, then 2 neighbouring words.
        for (n in 4 downTo 2) {
            for (start in (pressed - n + 1)..pressed) {
                if (start < 0 || start + n > words.size) continue
                val key = words.subList(start, start + n).joinToString(" ")
                val entry = lookup.lookup(key).entries.firstOrNull { it.headword.equals(key, ignoreCase = true) } ?: continue
                consider(Scored(PhraseMatch(entry, Phrase(entry.headword, PhraseKind.Idiom), ranges.subList(start, start + n)), n * 10 - n))
            }
        }
        // Entries of the articles of the words around.
        val heads = (maxOf(0, pressed - window)..minOf(words.lastIndex, pressed + window)).distinctBy { words[it].lowercase() }
        for (h in heads) {
            for (entry in lookup.lookup(words[h]).entries) {
                for ((i, paragraph) in entry.article.paragraphs.withIndex()) {
                    val phrase = paragraph.phrase ?: continue
                    val pattern = PhrasePattern.parse(phrase) ?: continue
                    val matched = pattern.match(forms, words, pressed) ?: continue
                    val span = matched.last() - matched.first() + 1
                    val inBook = viaText(words, matched)
                    val via = if (inBook.equals(phrase.text, ignoreCase = true)) phrase.text else "$inBook → ${phrase.text}"
                    // Placeholders match almost anything: each makes the match less certain
                    // (gave it up: give up, not "to give it smb.").
                    val score = pattern.fixedCount * 10 - span - pattern.placeholderCount * 3
                    consider(Scored(PhraseMatch(entry.copy(via = via, focus = i), phrase, matched.map { ranges[it] }), score))
                }
            }
        }
        return best?.match
    }

    /** The word itself (lowercase) and every dictionary form the normaliser offers for it. */
    private fun formsOf(word: String): Set<String> =
        buildSet {
            add(word.lowercase())
            normalizer.candidates(word).filter { it.part == 0 }.forEach { add(it.form.lowercase()) }
        }

    /** "gave … up": the matched words, "…" where words were skipped. */
    private fun viaText(words: List<String>, matched: List<Int>): String = buildString {
        for ((k, i) in matched.withIndex()) {
            if (k > 0) append(if (i == matched[k - 1] + 1) " " else " … ")
            append(words[i])
        }
    }

    private class Scored(val match: PhraseMatch, val score: Int)
}

/** A [Phrase] as a sequence of words to find in a sentence. */
internal class PhrasePattern private constructor(private val tokens: List<Token>, private val maxGap: Int) {

    sealed interface Token {
        /** A word, matched by any of its forms (*gave* for *give*). */
        data class Fixed(val word: String) : Token

        /** *smb.*, *smth.*: one to three words. */
        data object Someone : Token

        /** *one's*: a possessive (*his*, *their*, *Tom's*). */
        data object Possessive : Token

        /** *oneself*: a reflexive pronoun. */
        data object Reflexive : Token
    }

    val fixedCount = tokens.count { it is Token.Fixed }
    val placeholderCount = tokens.size - fixedCount

    /**
     * Indices (into the sentence's words) of the fixed words of a match that includes the word
     * at [pressed]; null when there is none. [forms] are each word's possible dictionary forms.
     */
    fun match(forms: List<Set<String>>, words: List<String>, pressed: Int): List<Int>? {
        val first = tokens.first() as? Token.Fixed ?: return null
        var best: List<Int>? = null
        for (start in maxOf(0, pressed - MAX_SPAN)..pressed) {
            if (first.word !in forms[start]) continue
            val found = matchFrom(1, start + 1, listOf(start), forms, words, pressed) ?: continue
            if (best == null || found.last() - found.first() < best.last() - best.first()) best = found
        }
        return best
    }

    private fun matchFrom(t: Int, next: Int, fixed: List<Int>, forms: List<Set<String>>, words: List<String>, pressed: Int): List<Int>? {
        if (t == tokens.size) return fixed.takeIf { pressed in it }
        return when (val token = tokens[t]) {
            is Token.Fixed -> {
                // Phrasal verbs: an object may come between the words (gave it up).
                val gap = if (tokens[t - 1] is Token.Fixed) maxGap else 0
                (next..minOf(next + gap, forms.lastIndex)).firstNotNullOfOrNull { k ->
                    if (token.word in forms[k]) matchFrom(t + 1, k + 1, fixed + k, forms, words, pressed) else null
                }
            }
            Token.Someone -> (1..3).firstNotNullOfOrNull { n ->
                if (next + n <= words.size) matchFrom(t + 1, next + n, fixed, forms, words, pressed) else null
            }
            Token.Possessive -> words.getOrNull(next)?.lowercase()?.takeIf { it in POSSESSIVES || it.endsWith("'s") || it.endsWith("’s") }
                ?.let { matchFrom(t + 1, next + 1, fixed, forms, words, pressed) }
            Token.Reflexive -> words.getOrNull(next)?.lowercase()?.takeIf { it in REFLEXIVES }
                ?.let { matchFrom(t + 1, next + 1, fixed, forms, words, pressed) }
        }
    }

    companion object {
        /** Words an expression may span, placeholders included. */
        private const val MAX_SPAN = 12

        private val SOMEONE = setOf("smb", "smth", "smb's", "smth's", "smb.'s", "smth.'s", "smb./smth", "smth./smb")
        private val POSSESSIVES = setOf("my", "your", "his", "her", "its", "our", "their", "one's", "one’s")
        private val AUXILIARIES = setOf("be", "have", "do")
        private val REFLEXIVES = setOf("myself", "yourself", "himself", "herself", "itself", "ourselves", "yourselves", "themselves", "oneself")

        /**
         * Words of [phrase], lowercase, without parentheses; a leading *to* (of an infinitive)
         * dropped. Null when fewer than two fixed words remain, it has alternatives (`/`) or
         * an ellipsis, or it is too common to mean the expression (see below).
         */
        fun parse(phrase: Phrase): PhrasePattern? {
            val text = phrase.text.lowercase().replace('’', '\'').replace(Regex("""\([^)]*\)"""), " ")
            // "as... as", "up with..!": a frame around other words, not words to find.
            if (".." in text) return null
            // "I say!": an exclamation, rarely meant when its words occur ("I said").
            if (text.trimEnd().endsWith("!")) return null
            if ('/' in text.replace("smb./smth.", "").replace("smth./smb.", "")) return null
            var tokens = text.split(Regex("""\s+""")).filter { it.isNotBlank() }.mapNotNull { raw ->
                val word = raw.trim(',', ';', ':', '!', '?', '"', '«', '»')
                when {
                    word.trimEnd('.') in SOMEONE || word in SOMEONE -> Token.Someone
                    word == "one's" -> Token.Possessive
                    word == "oneself" -> Token.Reflexive
                    else -> word.trimEnd('.').takeIf { w -> w.isNotEmpty() && w.all { it.isLetter() || it == '\'' || it == '-' } }?.let { Token.Fixed(it) }
                }
            }
            if (tokens.firstOrNull() == Token.Fixed("to") && tokens.drop(1).count { it is Token.Fixed } >= 2) tokens = tokens.drop(1)
            val fixed = tokens.filterIsInstance<Token.Fixed>().map { it.word }
            if (fixed.size < 2 || tokens.first() !is Token.Fixed) return null
            // Too common to mean the expression (measured on the corpus, SentencesCorpusTest's
            // books): "they are wanted for" is not *be for*, "he got it" not *to get it*, "taken to
            // the court" not *take to*, "to be asked" not *to be*.
            if (phrase.kind == PhraseKind.PhrasalVerb && fixed.first() in AUXILIARIES) return null
            if (fixed.size == 2 && (fixed[1] == "it" || fixed[1] == "to" || fixed[0] == "to")) return null
            return PhrasePattern(tokens, maxGap = if (phrase.kind == PhraseKind.PhrasalVerb) 2 else 0)
        }
    }
}
