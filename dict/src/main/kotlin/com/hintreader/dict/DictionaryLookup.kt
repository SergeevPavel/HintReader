package com.hintreader.dict

/**
 * [WordLookup] over a [WordNormalizer] and dictionaries in order of preference.
 *
 * For the whole word, every [Candidate.Kind.Exact] and [Candidate.Kind.Known] candidate with an
 * article is shown (*left* → "left" and "leave"); [Candidate.Kind.Guess] candidates only when
 * those found nothing, and then only the first that has an article. When the whole word has
 * no article, each part of a compound ([Candidate.part]) shows its first candidate that has one.
 * A candidate with a [Candidate.partOfSpeech] points its articles at that block ([DictEntry.focus]).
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
        val candidates = normalizer.candidates(word)
        val shownWord = candidates.firstOrNull()?.form ?: word

        fun find(candidate: Candidate): List<DictEntry> {
            if (!seen.add(candidate.form.lowercase())) return emptyList()
            val found = dictionaries.flatMap { if (it.contains(candidate.form)) it.entries(candidate.form) else emptyList() }
            tried += TriedForm(candidate.form, candidate.rule, found.isNotEmpty())
            return found
        }

        var headwords = 0
        for (candidate in candidates.filter { it.part == 0 }) {
            if (candidate.kind == Candidate.Kind.Guess && headwords > 0) break
            val found = find(candidate)
            if (found.isEmpty()) continue
            val via = if (candidate.kind == Candidate.Kind.Exact) null else "$shownWord → ${candidate.form}"
            entries += found.map { e -> e.copy(via = via, focus = candidate.partOfSpeech?.let { e.article.blockOf(it, shownWord.lowercase()) }) }
            headwords++
            if (headwords >= maxHeadwords || candidate.kind == Candidate.Kind.Guess) break
        }
        if (entries.isEmpty()) {
            for ((_, part) in candidates.filter { it.part > 0 }.groupBy { it.part }.toSortedMap()) {
                for (candidate in part) {
                    val found = find(candidate)
                    if (found.isEmpty()) continue
                    entries += found.map { it.copy(via = "$shownWord → ${candidate.form}") }
                    break
                }
            }
        }
        return LookupResult(word, entries, tried)
    }
}
