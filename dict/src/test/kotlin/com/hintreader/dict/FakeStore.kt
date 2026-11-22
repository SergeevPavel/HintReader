package com.hintreader.dict

/** In-memory [DictionaryStore] for unit tests. */
class FakeStore(
    articles: Map<String, String> = emptyMap(),
    private val forms: Map<String, List<Lemma>> = emptyMap(),
    private val source: String = MuellerDictionary.SOURCE,
) : DictionaryStore {
    private val byKey = articles.entries.groupBy({ it.key.lowercase() }, { StoredArticle(it.key, it.value) })
    private val byLooseKey = articles.entries
        .filter { DictionaryFile.looseKey(it.key) != it.key.lowercase() }
        .groupBy({ DictionaryFile.looseKey(it.key) }, { StoredArticle(it.key, it.value) })

    override fun articles(source: String, key: String, loose: Boolean) =
        if (source != this.source) emptyList() else (if (loose) byLooseKey else byKey)[key].orEmpty()

    override fun hasHeadword(source: String, key: String, loose: Boolean) = articles(source, key, loose).isNotEmpty()

    override fun lemmas(form: String) = forms[form].orEmpty()
}
