package com.hintreader.dict

/**
 * Measures a [WordLookup] on texts: share of word tokens and of distinct words (those that
 * occur in lowercase somewhere, i.e. not only names) with an article, how the found ones were
 * reached and the most frequent misses. Shared by the JVM corpus test and device checks.
 */
class CoverageReport(private val lookup: WordLookup) {
    private val results = HashMap<String, LookupResult>()
    private val perText = mutableListOf<Triple<String, Int, Int>>() // name, tokens, found
    private val tokens = HashMap<String, Int>()

    fun add(name: String, text: String) {
        var n = 0
        var found = 0
        for (range in Words.all(text)) {
            val word = EnglishNormalizer.clean(Words.text(text, range))
            if (word.isEmpty()) continue
            n++
            tokens.merge(word, 1, Int::plus)
            if (results.getOrPut(word) { lookup.lookup(word) }.found) found++
        }
        perText += Triple(name, n, found)
    }

    /** Distinct words seen in lowercase (names and sentence-initial-only words excluded). */
    private val distinct: List<String> get() = tokens.keys.filter { it.first().isLowerCase() }

    val distinctCoverage: Double get() = distinct.count { results.getValue(it).found }.toDouble() / distinct.size

    fun summary(samples: Int): String = buildString {
        appendLine("%-28s %8s %8s".format("text", "tokens", "found"))
        for ((name, n, found) in perText) appendLine("%-28s %8d %7.2f%%".format(name, n, 100.0 * found / n))
        val n = perText.sumOf { it.second }
        appendLine("%-28s %8d %7.2f%%".format("TOTAL", n, 100.0 * perText.sumOf { it.third } / n))
        val d = distinct
        appendLine("distinct lowercase words: ${d.size}, with an article %.2f%%".format(100 * distinctCoverage))
        val rare = d.filter { tokens.getValue(it) <= 2 }
        appendLine("rare (≤ 2 occurrences): ${rare.size}, with an article %.2f%%".format(100.0 * rare.count { results.getValue(it).found } / rare.size))
        val byRule = d.mapNotNull { w -> results.getValue(w).tried.firstOrNull { it.matched }?.let { w to it } }
            .groupBy { (w, t) -> ruleClass(w, t) }
        for ((rule, list) in byRule.entries.sortedByDescending { it.value.size }) {
            val shown = list.shuffled(java.util.Random(1).let { r -> kotlin.random.Random(r.nextLong()) }).take(samples)
            appendLine("$rule (${list.size}): " + shown.joinToString(", ") { (w, _) -> "$w→" + results.getValue(w).entries.joinToString("/") { it.headword } })
        }
        val misses = d.filter { !results.getValue(it).found }.sortedByDescending { tokens.getValue(it) }
        appendLine("misses (${misses.size}), most frequent: " + misses.take(60).joinToString(", ") { "$it×${tokens.getValue(it)}" })
    }

    private fun ruleClass(word: String, t: TriedForm): String = when {
        t.rule == "exact" || t.rule == "lowercase" -> "exact"
        t.rule.startsWith("form of") && t.form != word.lowercase() && results.getValue(word).tried.first().matched -> "exact"
        else -> t.rule.substringBefore(' ').let { if (it.startsWith("-")) "suffix $it" else it }
    }
}
