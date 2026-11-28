package com.hintreader.dict

/**
 * A source of articles keyed by headword. Several can be combined in [DictionaryLookup], in
 * order of preference.
 */
interface Dictionary {
    /** Display name, shown under its articles. */
    val name: String

    /** Whether [headword] (any letter case) has an article. Cheap: used to filter candidates. */
    fun contains(headword: String): Boolean

    /** The articles for [headword] (any letter case), in dictionary order; [DictEntry.via] is null. */
    fun entries(headword: String): List<DictEntry>
}

/** Word forms → their dictionary forms (lemmas), e.g. "went" → "go", "left" → "leave". */
fun interface FormIndex {
    /** Lemmas of [form] (lowercase), common ones first; empty if [form] is not a known form. */
    fun lemmas(form: String): List<Lemma>
}

/**
 * @property word the lemma, lowercase.
 * @property uncommon the form is archaic, obsolete, dialectal or nonstandard for this lemma
 *   (*went* of *wend*, beside the common *went* of *go*).
 * @property partsOfSpeech of the lemma that the form inflects (*minutest* → *minute*: adjective;
 *   *minutes*: noun and verb); empty when unknown.
 */
data class Lemma(val word: String, val uncommon: Boolean = false, val partsOfSpeech: Set<PartOfSpeech> = emptySet())

/** Parts of speech a word form can tell apart; [code] is the dictionary file's spelling. */
enum class PartOfSpeech(val code: String) {
    Noun("noun"), Verb("verb"), Adjective("adj"), Adverb("adv");

    companion object {
        /** Space-separated [code]s → parts of speech; unknown codes are ignored. */
        fun parse(codes: String): Set<PartOfSpeech> =
            codes.split(' ').mapNotNullTo(LinkedHashSet()) { c -> entries.firstOrNull { it.code == c } }

        fun format(parts: Set<PartOfSpeech>): String = parts.sorted().joinToString(" ") { it.code }
    }
}

/**
 * Proposes the dictionary forms a word in a text may stand for. Knows the language, not the
 * dictionaries: [DictionaryLookup] keeps the candidates that have articles.
 */
fun interface WordNormalizer {
    /** Candidates for [word], best first, without duplicates. */
    fun candidates(word: String): List<Candidate>
}

/**
 * @property form a possible headword.
 * @property rule a short description of how it was derived, e.g. "exact", "form of went".
 * @property kind how reliable the derivation is.
 * @property part 0 for the whole word; 1, 2, … for the parts of a hyphenated compound
 *   (*innocent-looking*), looked up only when the whole word has no article.
 * @property partOfSpeech the part of speech of [form] the word is an inflection of, when it
 *   has exactly one (*minutest* → *minute*, adjective): its article opens at that block.
 */
data class Candidate(
    val form: String,
    val rule: String,
    val kind: Kind,
    val part: Int = 0,
    val partOfSpeech: PartOfSpeech? = null,
) {
    enum class Kind {
        /** The word itself, cleaned up (quotes, letter case). */
        Exact,

        /** A known relation: an inflected form from the forms table, a possessive, a contraction. */
        Known,

        /** A guess by a suffix rule; used only when nothing more reliable has an article. */
        Guess,
    }
}
