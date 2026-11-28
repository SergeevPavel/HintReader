package com.hintreader.dict

import com.hintreader.dict.Candidate.Kind.Exact
import com.hintreader.dict.Candidate.Kind.Guess
import com.hintreader.dict.Candidate.Kind.Known

/**
 * English [WordNormalizer]. Candidates, in order:
 * 1. **Exact:** the word cleaned up (typographic apostrophes, surrounding punctuation, soft
 *    hyphens), then lowercase; *'tis*-style words also with their leading apostrophe.
 * 2. **Known:** lemmas from the forms table ([FormIndex]; the common ones, or the uncommon ones
 *    if there is no common one); possessives (*Holmes's*, *dogs'*); contractions (*don't* →
 *    *do*, *I'll* → *I*, *will*); a dropped g (*goin'* → *going*); dialect *a-heaving* →
 *    *heaving* — each again with its lemmas.
 * 3. **Guess:** suffix rules for inflections the table lacks (*-ies*, *-ed*, *-ing*, doubled
 *    consonants) and derivations (*-ly*, *-ness*, British *-ise* → *-ize*), with the lemmas of
 *    the result; not for hyphenated words.
 * 4. **Parts** of a hyphenated compound, each normalised the same way.
 */
class EnglishNormalizer(private val forms: FormIndex) : WordNormalizer {

    override fun candidates(word: String): List<Candidate> {
        val out = LinkedHashMap<String, Candidate>()
        val raw = word.replace('’', '\'').replace('‘', '\'').replace('ʼ', '\'').filter { it != SOFT_HYPHEN }
        val clean = clean(raw)
        if (clean.isEmpty()) return emptyList()
        addWhole(raw, clean, out, part = 0)
        val parts = clean.split('-', '‐').filter { it.isNotEmpty() }
        if (parts.size > 1) {
            parts.forEachIndexed { i, p -> addWhole(p, clean(p), out, part = i + 1) }
        }
        return out.values.toList()
    }

    private fun addWhole(raw: String, clean: String, out: LinkedHashMap<String, Candidate>, part: Int) {
        fun add(form: String, rule: String, kind: Candidate.Kind, pos: PartOfSpeech? = null) {
            if (form.isNotEmpty() && form !in out) out[form] = Candidate(form, rule, kind, part, pos)
        }
        fun addLemmas(form: String, kind: Candidate.Kind) {
            for (lemma in lemmas(form)) add(lemma.word, "form of $form", kind, lemma.partsOfSpeech.singleOrNull())
        }
        fun addWithLemmas(form: String, rule: String, kind: Candidate.Kind) {
            add(form, rule, kind)
            addLemmas(form, if (kind == Exact) Known else kind)
        }
        val lower = clean.lowercase()

        // 1. Exact
        if (raw.trimStart { !it.isLetter() && it != '\'' }.startsWith("'")) add("'$lower", "with apostrophe", Exact)
        add(clean, "exact", Exact)
        add(lower, "lowercase", Exact)

        // 2. Known
        addLemmas(lower, Known)
        possessive(lower)?.let { addWithLemmas(it, "possessive", Known) }
        // Lemmas of a negation's base (didn't → did → do), not of a clitic's (them'll → them).
        contraction(lower)?.forEach { (form, rule) ->
            if (lower.endsWith("n't")) addWithLemmas(form, rule, Known) else add(form, rule, Known)
        }
        if (raw.trimEnd { !it.isLetter() && it != '\'' }.endsWith("in'") && lower.endsWith("in")) {
            addWithLemmas(lower + "g", "dropped g", Known)
        }
        // Dialect a-prefixing: a-heaving → heaving.
        if (lower.startsWith("a-") && lower.endsWith("ing") && lower.length > 6) {
            addWithLemmas(lower.drop(2), "a- prefix", Known)
        }

        // 3. Guess — not for compounds: the dictionary would match the guess with its parts
        // glued together (dark-eyed → "darkey"); their parts are looked up instead.
        if ('-' !in lower && '‐' !in lower) {
            for ((form, rule) in suffixGuesses(lower)) addWithLemmas(form, rule, Guess)
        }
    }

    /** Common lemmas, or the uncommon ones if there is no common one. */
    private fun lemmas(form: String): List<Lemma> {
        val all = forms.lemmas(form)
        return all.filter { !it.uncommon }.ifEmpty { all }
    }

    companion object {
        private const val SOFT_HYPHEN = '­'

        /** Typographic apostrophes → ', without soft hyphens and leading/trailing non-letters. */
        fun clean(word: String): String =
            word.replace('’', '\'').replace('‘', '\'').replace('ʼ', '\'')
                .filter { it != SOFT_HYPHEN }
                .trim { !it.isLetter() }

        /** *Holmes's* → *Holmes*, *dogs'* is cleaned to *dogs* already. */
        private fun possessive(lower: String): String? =
            if (lower.endsWith("'s") && lower.length > 3) lower.dropLast(2) else null

        /** Words before *n't* that form a negation (*don't*, *wasn't*); others are not stripped (*on't*). */
        private val NEGATABLE = setOf(
            "do", "does", "did", "is", "are", "was", "were", "has", "have", "had", "could", "should",
            "would", "must", "need", "might", "dare", "ought", "may",
        )
        private val IRREGULAR_NEGATIONS = mapOf(
            "can't" to "can", "cannot" to "can", "won't" to "will", "shan't" to "shall",
            "ain't" to "be", "han't" to "have", "hain't" to "have", "an't" to "am",
        )
        /** Clitic → its dictionary headword and the full word it stands for. */
        private val CLITICS = mapOf(
            "'ll" to listOf("'ll", "will"), "'re" to listOf("are"), "'ve" to listOf("'ve", "have"),
            "'d" to listOf("'d", "would", "had"), "'m" to listOf("am"),
        )

        /** Base word and the contracted word(s): *don't* → do; *I'll* → I, 'll, will. */
        private fun contraction(lower: String): List<Pair<String, String>>? {
            IRREGULAR_NEGATIONS[lower]?.let { return listOf(it to "contraction") }
            if (lower.endsWith("n't")) {
                val base = lower.dropLast(3)
                return if (base in NEGATABLE) listOf(base to "contraction") else null
            }
            for ((clitic, expansions) in CLITICS) {
                if (!lower.endsWith(clitic)) continue
                val base = lower.dropLast(clitic.length)
                if (base.length < 2 && base != "i") return null
                return listOf(base to "contraction") + expansions.map { it to "contraction" }
            }
            return null
        }

        /** Suffix rules in order of preference; each stem must keep ≥ 2 letters (3 for derivations). */
        fun suffixGuesses(w: String): List<Pair<String, String>> {
            val out = mutableListOf<Pair<String, String>>()
            fun rule(suffix: String, vararg replacements: String, minStem: Int = 2) {
                if (!w.endsWith(suffix) || w.length - suffix.length < minStem) return
                val stem = w.dropLast(suffix.length)
                for (r in replacements) out += (stem + r) to "-$suffix"
            }
            fun doubled(suffix: String) { // stopped → stop, running → run
                if (!w.endsWith(suffix)) return
                val stem = w.dropLast(suffix.length)
                if (stem.length >= 3 && stem.last() == stem[stem.length - 2] && stem.last() !in "aeiou") {
                    out += stem.dropLast(1) to "-$suffix"
                }
            }
            // British -ise spellings → -ize (the forms table then finds the lemma).
            for ((ise, ize) in listOf("isation" to "ization", "ising" to "izing", "ised" to "ized", "ises" to "izes",
                "iser" to "izer", "ise" to "ize")) {
                if (w.endsWith(ise) && w.length - ise.length >= 3) out += (w.dropLast(ise.length) + ize) to "-$ise → -$ize"
            }
            // Inflections
            rule("ies", "y"); rule("ied", "y")
            rule("ves", "f", "fe")
            rule("es", "e", "")
            if (!w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is")) rule("s", "")
            rule("ed", "e", ""); doubled("ed")
            rule("ing", "e", ""); doubled("ing")
            // Derivations
            rule("ically", "ical", "ic", minStem = 3)
            rule("ily", "y", minStem = 3)
            rule("ly", "", "le", minStem = 3)
            rule("iness", "y", minStem = 3)
            rule("ness", "", minStem = 3)
            rule("edly", "ed", "", "e", minStem = 3)
            rule("ingly", "ing", "", "e", minStem = 3)
            return out.distinct()
        }
    }
}
