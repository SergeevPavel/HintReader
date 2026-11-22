package com.hintreader.dict

/**
 * [WordLookup] over a [WordNormalizer] and dictionaries in order of preference.
 *
 * Every [Candidate.Kind.Exact] and [Candidate.Kind.Known] candidate with an article is shown
 * (*left* → "left" and "leave"); [Candidate.Kind.Guess] candidates only when those found
 * nothing, and then only the first that has an article.
 */
class DictionaryLookup(
    private val normalizer: WordNormalizer,
    private val dictionaries: List<Dictionary>,
    private val maxHeadwords: Int = 3,
) : WordLookup {

    override fun lookup(word: String): LookupResult {
        val entries = mutableListOf<DictEntry>()
        val tried = mutableListOf<TriedForm>()
        val seen = HashSet<String>()
        var headwords = 0
        for (candidate in normalizer.candidates(word)) {
            if (!seen.add(candidate.form.lowercase())) continue
            if (candidate.kind == Candidate.Kind.Guess && headwords > 0) break
            val found = dictionaries.flatMap { if (it.contains(candidate.form)) it.entries(candidate.form) else emptyList() }
            tried += TriedForm(candidate.form, candidate.rule, found.isNotEmpty())
            if (found.isEmpty()) continue
            val via = if (candidate.kind == Candidate.Kind.Exact) null else "$word → ${candidate.form}"
            entries += found.map { it.copy(via = via) }
            headwords++
            if (headwords >= maxHeadwords || candidate.kind == Candidate.Kind.Guess) break
        }
        return LookupResult(word, entries, tried)
    }
}
