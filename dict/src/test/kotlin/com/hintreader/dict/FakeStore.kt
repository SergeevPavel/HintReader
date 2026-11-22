package com.hintreader.dict

/** In-memory [DictionaryStore] for unit tests. */
class FakeStore(
    articles: Map<String, String> = emptyMap(),
    private val forms: Map<String, List<Lemma>> = emptyMap(),
    private val source: String = MuellerDictionary.SOURCE,
) : DictionaryStore {
    private val byKey = articles.entries.groupBy({ it.key.lowercase() }, { StoredArticle(it.key, it.value) })

    override fun articles(source: String, key: String) =
        if (source == this.source) byKey[key].orEmpty() else emptyList()

    override fun hasHeadword(source: String, key: String) = articles(source, key).isNotEmpty()

    override fun lemmas(form: String) = forms[form].orEmpty()
}
