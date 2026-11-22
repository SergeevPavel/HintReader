package com.hintreader.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnglishNormalizerTest {

    private val headwords = listOf(
        "go", "went", "child", "do", "I", "'ll", "will", "can", "Holmes", "dog", "man", "going", "hurry",
        "stop", "hope", "excite", "excited", "shy", "frantic", "demoralize", "innocent", "look", "well",
        "'tis", "tis", "be", "wolf", "knife", "bus", "made", "make", "hobble", "musical", "music", "them", "they",
    )
    private val store = FakeStore(
        articles = headwords.associateWith { "$it\n\n  _n. перевод" },
        forms = mapOf(
            "went" to listOf(Lemma("go")),
            "children" to listOf(Lemma("child")),
            "men" to listOf(Lemma("man")),
            "dogs" to listOf(Lemma("dog")),
            "did" to listOf(Lemma("do")),
            "going" to listOf(Lemma("go")),
            "demoralizing" to listOf(Lemma("demoralize")),
            "looking" to listOf(Lemma("look")),
            "made" to listOf(Lemma("make")),
            "them" to listOf(Lemma("they")),
        ),
    )
    private val normalizer = EnglishNormalizer(StoreFormIndex(store))
    private val lookup = DictionaryLookup(normalizer, listOf(MuellerDictionary(store)))

    private fun found(word: String) = lookup.lookup(word).entries.map { it.headword }

    @Test
    fun exactThenLowercaseThenLemma() {
        assertEquals(listOf("Went", "went", "go"), normalizer.candidates("Went").take(3).map { it.form })
        assertEquals(listOf("went", "go"), found("Went"))
    }

    @Test
    fun possessives() {
        assertEquals(listOf("Holmes"), found("Holmes’s"))
        assertEquals(listOf("man"), found("men's"))
        assertEquals(listOf("dog"), found("dogs’"))
    }

    @Test
    fun negations() {
        assertEquals(listOf("do"), found("don’t"))
        assertEquals(listOf("do"), found("didn't"))
        assertEquals(listOf("can"), found("can't"))
        assertEquals(listOf("will"), found("won’t"))
        assertEquals(listOf("be"), found("ain't"))
    }

    @Test
    fun negationIsNotStrippedFromOtherWords() {
        assertTrue(normalizer.candidates("cain't").none { it.form == "cai" })
        assertTrue(normalizer.candidates("on't").none { it.form == "o" })
    }

    @Test
    fun cliticsShowTheBaseAndTheContractedWord() {
        assertEquals(listOf("I", "'ll", "will"), found("I’ll"))
        assertEquals(listOf("them", "'ll", "will"), found("them'll")) // not "they"
    }

    @Test
    fun droppedG() {
        assertEquals(listOf("going", "go"), found("goin'"))
        assertFalse(normalizer.candidates("begin").any { it.rule == "dropped g" })
    }

    @Test
    fun dialectAPrefix() {
        assertEquals(listOf("going", "go"), found("a-going"))
    }

    @Test
    fun leadingApostrophe() {
        assertEquals(listOf("'tis", "tis"), found("’Tis")) // the apostrophe form first
        assertEquals(listOf("tis"), found("tis"))
    }

    @Test
    fun inflectionGuesses() {
        assertEquals(listOf("hurry"), found("hurries"))
        assertEquals(listOf("hurry"), found("hurried"))
        assertEquals(listOf("stop"), found("stopping"))
        assertEquals(listOf("hope"), found("hoped"))
        assertEquals(listOf("wolf"), found("wolves"))
        assertEquals(listOf("knife"), found("knives"))
        assertEquals(listOf("hobble"), found("hobbling"))
    }

    @Test
    fun noSStrippingFromSsUsIs() {
        assertTrue(normalizer.candidates("bus").none { it.form == "bu" })
        assertTrue(normalizer.candidates("glass").none { it.form == "glas" })
    }

    @Test
    fun derivationGuesses() {
        assertEquals(listOf("shy"), found("shyness"))
        assertEquals(listOf("frantic"), found("frantically"))
        assertEquals(listOf("musical"), found("musically"))
        assertEquals(listOf("excited"), found("excitedly"))
        assertEquals(listOf("demoralize"), found("demoralising"))
    }

    @Test
    fun guessOnlyWithoutReliableMatch() {
        // "went" is a headword: no suffix guess is tried after it matched.
        assertTrue(lookup.lookup("went").tried.none { it.rule.startsWith("-") })
    }

    @Test
    fun compoundPartsWhenTheWholeWordHasNoArticle() {
        val result = lookup.lookup("innocent-looking")
        assertEquals(listOf("innocent", "look"), result.entries.map { it.headword })
        assertEquals(listOf("innocent-looking → innocent", "innocent-looking → look"), result.entries.map { it.via })
    }

    @Test
    fun noSuffixGuessesForCompounds() {
        assertTrue(normalizer.candidates("dark-eyed").none { it.part == 0 && it.kind == Candidate.Kind.Guess })
    }

    @Test
    fun compoundWithItsOwnArticleIsNotSplit() {
        val store = FakeStore(articles = mapOf("well-made" to "well-made\n\n  _a. хорошо сложённый", "well" to "well\n\n  _adv. хорошо"))
        val l = DictionaryLookup(EnglishNormalizer(StoreFormIndex(store)), listOf(MuellerDictionary(store)))
        assertEquals(listOf("well-made"), l.lookup("well-made").entries.map { it.headword })
    }

    @Test
    fun punctuationAndSoftHyphensAreCleaned() {
        assertEquals(listOf("child"), found("“chil­dren,”"))
    }

    @Test
    fun nothingForNonWords() {
        assertTrue(normalizer.candidates("—").isEmpty())
        assertTrue(normalizer.candidates("1984").isEmpty())
    }
}
