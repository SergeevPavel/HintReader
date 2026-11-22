package com.hintreader.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class DictionaryLookupTest {

    private val store = FakeStore(
        articles = mapOf(
            "go" to "go\n\n  [ɡəu] _v. идти",
            "went" to "went\n\n  [went] _p. от go 1",
            "left" to "left\n\n  [left] _a. левый",
            "leave" to "leave\n\n  [li:v] _v. оставлять",
            "Bank" to "Bank\n\n  _n. Банк",
            "bank" to "bank\n\n  [bæŋk] _n. берег",
            "pocket-book" to "pocket-book\n\n  [ˈpɔkɪtbuk] _n. бумажник",
            "he'll" to "he'll\n\n  _сокр. от he will",
            "hell" to "hell\n\n  [hel] _n. ад",
        ),
        forms = mapOf(
            "went" to listOf(Lemma("go"), Lemma("wend", uncommon = true)),
            "left" to listOf(Lemma("leave")),
            "children" to listOf(Lemma("child")),
            "spake" to listOf(Lemma("speak", uncommon = true)),
        ),
    )
    private val lookup = DictionaryLookup(EnglishNormalizer(StoreFormIndex(store)), listOf(MuellerDictionary(store)))

    @Test
    fun directMatchHasNoVia() {
        val result = lookup.lookup("go")
        assertEquals(listOf("go"), result.entries.map { it.headword })
        assertNull(result.entries.single().via)
        assertEquals(MuellerDictionary.NAME, result.entries.single().source)
    }

    @Test
    fun wordAndItsLemmaAreBothShownWordFirst() {
        val result = lookup.lookup("went")
        assertEquals(listOf("went", "go"), result.entries.map { it.headword })
        assertEquals(listOf(null, "went → go"), result.entries.map { it.via })
    }

    @Test
    fun uncommonLemmaOnlyWithoutCommonOne() {
        assertEquals(listOf("went", "go"), lookup.lookup("went").tried.map { it.form })
        assertEquals(listOf("spake", "speak"), lookup.lookup("spake").tried.map { it.form })
    }

    @Test
    fun capitalisedWordFindsLowercaseHeadwordAndTypographicApostrophesAreCleaned() {
        assertEquals(listOf("left", "leave"), lookup.lookup("“Left,").entries.map { it.headword })
    }

    @Test
    fun allArticlesOfAKeyAreReturned() {
        assertEquals(listOf("Bank", "bank"), lookup.lookup("bank").entries.map { it.headword })
    }

    @Test
    fun compoundSpelledWithoutHyphenFindsHyphenatedHeadword() {
        assertEquals(listOf("pocket-book"), lookup.lookup("pocketbook").entries.map { it.headword })
    }

    @Test
    fun looseMatchOnlyWithoutExactOne() {
        assertEquals(listOf("hell"), lookup.lookup("hell").entries.map { it.headword })
        assertEquals(listOf("he'll"), lookup.lookup("he’ll").entries.map { it.headword })
    }

    @Test
    fun allCapsHeadwordOnlyWhenNothingElseOrAskedInCapitals() {
        val store = FakeStore(articles = mapOf("is" to "is\n\n  [ɪz] 3-е л. ед. ч. от be", "IS" to "IS\n\n  _сокр."))
        val l = DictionaryLookup(EnglishNormalizer(StoreFormIndex(store)), listOf(MuellerDictionary(store)))
        assertEquals(listOf("is"), l.lookup("is").entries.map { it.headword })
        assertEquals(listOf("IS", "is"), l.lookup("IS").entries.map { it.headword })
        val only = FakeStore(articles = mapOf("NATO" to "NATO\n\n  _сокр."))
        assertEquals(listOf("NATO"), DictionaryLookup(EnglishNormalizer(StoreFormIndex(only)), listOf(MuellerDictionary(only))).lookup("nato").entries.map { it.headword })
    }

    @Test
    fun wordSplitByAHyphenFindsTheJoinedHeadword() {
        val store = FakeStore(articles = mapOf("blessed" to "blessed\n\n  _a. благословенный"))
        val l = DictionaryLookup(EnglishNormalizer(StoreFormIndex(store)), listOf(MuellerDictionary(store)))
        assertEquals(listOf("blessed"), l.lookup("bles-sed").entries.map { it.headword })
    }

    @Test
    fun notFoundKeepsTheTrace() {
        val result = lookup.lookup("Wemmick")
        assertFalse(result.found)
        assertEquals(listOf("Wemmick"), result.tried.map { it.form }) // dictionaries ignore letter case
        assertFalse(result.tried.any { it.matched })
    }

    @Test
    fun lemmaWithoutArticleIsTriedButNotShown() {
        val result = lookup.lookup("children")
        assertFalse(result.found)
        assertEquals(listOf("children", "child"), result.tried.map { it.form })
    }

    @Test
    fun guessesOnlyWhenNothingReliableMatched() {
        val guessing = WordNormalizer { w ->
            listOf(Candidate(w, "exact", Candidate.Kind.Exact), Candidate("go", "guess", Candidate.Kind.Guess))
        }
        val l = DictionaryLookup(guessing, listOf(MuellerDictionary(store)))
        assertEquals(listOf("left"), l.lookup("left").entries.map { it.headword })
        assertEquals(listOf("go"), l.lookup("goes").entries.map { it.headword })
    }

    @Test
    fun emptyWordFindsNothing() {
        assertEquals(LookupResult("…", emptyList(), emptyList()), lookup.lookup("…"))
    }
}
