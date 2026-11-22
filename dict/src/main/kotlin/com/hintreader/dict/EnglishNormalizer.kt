package com.hintreader.dict

/**
 * English [WordNormalizer]: the word cleaned up (typographic apostrophes, surrounding
 * punctuation), then lowercase, then its lemmas from the forms table ([FormIndex]): the common
 * ones, or the uncommon ones if it has no common one.
 */
class EnglishNormalizer(private val forms: FormIndex) : WordNormalizer {

    override fun candidates(word: String): List<Candidate> {
        val out = LinkedHashMap<String, Candidate>()
        fun add(form: String, rule: String, kind: Candidate.Kind) {
            if (form.isNotEmpty()) out.putIfAbsent(form, Candidate(form, rule, kind))
        }
        val clean = clean(word)
        if (clean.isEmpty()) return emptyList()
        val lower = clean.lowercase()
        add(clean, "exact", Candidate.Kind.Exact)
        add(lower, "lowercase", Candidate.Kind.Exact)
        val lemmas = forms.lemmas(lower)
        // Uncommon readings (went: archaic past of wend) only when there is no common one.
        val use = lemmas.filter { !it.uncommon }.ifEmpty { lemmas }
        for (lemma in use) add(lemma.word, "form of $lower", Candidate.Kind.Known)
        return out.values.toList()
    }

    companion object {
        /** Typographic apostrophes → ', without leading/trailing non-letters. */
        fun clean(word: String): String =
            word.replace('’', '\'').replace('‘', '\'').replace('ʼ', '\'')
                .trim { !it.isLetter() }
    }
}
