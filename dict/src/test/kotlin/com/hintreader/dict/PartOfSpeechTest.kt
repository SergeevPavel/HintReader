package com.hintreader.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** B-40: an inflected form opens its lemma's article at the block of its part of speech. */
class PartOfSpeechTest {

    // Mueller's minute (shortened): noun/verb homonyms, then the adjective III.
    private val minute = """
        |minute
        |
        |  I [ˈmɪnɪt]
        |
        |    1. _n.
        |
        |      1) минута
        |
        |    2. _v. рассчитывать время по минутам
        |
        |  II [ˈmɪnɪt]
        |
        |    1. _n.
        |
        |      1) набросок; памятная записка
        |
        |    2. _v.
        |
        |      1) набрасывать
        |
        |  III [maɪˈnju:t] _a.
        |
        |    1) мелкий, мельчайший
        |
        |    2) незначительный
        |""".trimMargin()

    private val book = """
        |book
        |
        |  [buk]
        |
        |    1. _n.
        |
        |      1) книга
        |
        |    2. _v.
        |
        |      1) заносить в книгу
        |""".trimMargin()

    private val fast = "fast\n\n  [fɑ:st] _a. быстрый"

    // Mueller's lead and tire (shortened): the homonym of the form is not the first one.
    private val lead = """
        |lead
        |
        |  I [led]
        |
        |    1. _n. свинец
        |
        |    2. _v. освинцовывать
        |
        |  II [li:d]
        |
        |    1. _n. руководство
        |
        |    2. _v. (led)
        |
        |      1) вести
        |""".trimMargin()

    private val tire = """
        |tire
        |
        |  I [ˈtaɪə] = tyre I
        |
        |  II [ˈtaɪə] _уст.
        |
        |    1. _n. головной убор
        |
        |    2. _v. одевать (кого-л.)
        |
        |  III [ˈtaɪə] _v.
        |
        |    1) утомлять(ся)
        |""".trimMargin()

    private val dip = "dip\n\n  [dɪp]\n\n    1. _v. (dipped [dɪpt], dipt)\n\n      1) окунать"

    private val store = FakeStore(
        articles = mapOf("minute" to minute, "book" to book, "fast" to fast, "lead" to lead, "tire" to tire),
        forms = mapOf(
            "minutest" to listOf(Lemma("minute", partsOfSpeech = setOf(PartOfSpeech.Adjective))),
            "minutes" to listOf(Lemma("minute", partsOfSpeech = setOf(PartOfSpeech.Noun, PartOfSpeech.Verb))),
            "booked" to listOf(Lemma("book", partsOfSpeech = setOf(PartOfSpeech.Verb))),
            "fastest" to listOf(Lemma("fast", partsOfSpeech = setOf(PartOfSpeech.Adjective))),
            "led" to listOf(Lemma("lead", partsOfSpeech = setOf(PartOfSpeech.Verb))),
            "tired" to listOf(Lemma("tire", partsOfSpeech = setOf(PartOfSpeech.Verb))),
            "leading" to listOf(Lemma("lead", partsOfSpeech = setOf(PartOfSpeech.Verb))),
        ),
    )
    private val lookup = DictionaryLookup(EnglishNormalizer(StoreFormIndex(store)), listOf(MuellerDictionary(store)))

    private fun text(article: ArticleText, index: Int) = article.paragraphs[index].runs.joinToString("") { it.text }

    @Test
    fun formatterTagsHomonymsAndNumberedPartsOfSpeech() {
        val article = MuellerFormatter.format(minute)
        val tagged = article.paragraphs.mapIndexedNotNull { i, p -> p.partOfSpeech?.let { text(article, i) to it } }
        assertEquals(
            listOf(
                "1. n." to PartOfSpeech.Noun,
                "2. v. рассчитывать время по минутам" to PartOfSpeech.Verb,
                "1. n." to PartOfSpeech.Noun,
                "2. v." to PartOfSpeech.Verb,
                "III [maɪˈnju:t] a." to PartOfSpeech.Adjective,
            ),
            tagged,
        )
    }

    @Test
    fun blockRunsToTheNextParagraphNotNestedInIt() {
        val article = MuellerFormatter.format(minute)
        val adjective = article.blockOf(PartOfSpeech.Adjective)!!
        assertEquals("III [maɪˈnju:t] a.", text(article, adjective))
        assertEquals(article.paragraphs.size, article.blockEnd(adjective))
        val verb = article.paragraphs.indices.first { text(article, it).startsWith("2. v. рассчитывать") }
        assertEquals("II [ˈmɪnɪt]", text(article, article.blockEnd(verb)))
        assertNull("two verb homonyms: not told apart", article.blockOf(PartOfSpeech.Verb))
    }

    @Test
    fun articleOfOnePartOfSpeechHasNoBlockToPointAt() {
        assertNull(MuellerFormatter.format(fast).blockOf(PartOfSpeech.Adjective))
    }

    @Test
    fun firstBlockIsNotPointedAt() {
        assertNull(MuellerFormatter.format(book).blockOf(PartOfSpeech.Noun))
    }

    @Test
    fun superlativeOpensAtTheAdjective() {
        val entry = lookup.lookup("minutest").entries.single()
        assertEquals("minute", entry.headword)
        assertEquals("III [maɪˈnju:t] a.", text(entry.article, entry.focus!!))
    }

    @Test
    fun pastTenseOpensAtTheVerb() {
        val entry = lookup.lookup("booked").entries.single()
        assertEquals("2. v.", text(entry.article, entry.focus!!))
    }

    @Test
    fun formOfSeveralPartsOfSpeechOpensAtTheTop() {
        assertNull(lookup.lookup("minutes").entries.single().focus)
    }

    @Test
    fun headwordItselfOpensAtTheTop() {
        assertNull(lookup.lookup("minute").entries.single().focus)
    }

    @Test
    fun articleOfOnePartOfSpeechOpensAtTheTop() {
        assertNull(lookup.lookup("fastest").entries.single().focus)
    }

    @Test
    fun codesRoundTrip() {
        val parts = setOf(PartOfSpeech.Verb, PartOfSpeech.Noun)
        assertEquals("noun verb", PartOfSpeech.format(parts))
        assertEquals(parts, PartOfSpeech.parse("noun verb"))
        assertEquals(emptySet<PartOfSpeech>(), PartOfSpeech.parse(""))
    }

    @Test
    fun blockListingTheFormWins() {
        val entry = lookup.lookup("led").entries.single()
        assertEquals("2. v. (led)", text(entry.article, entry.focus!!))
    }

    @Test
    fun obsoleteHomonymIsPassedOver() {
        val entry = lookup.lookup("tired").entries.single()
        assertEquals("III [ˈtaɪə] v.", text(entry.article, entry.focus!!))
    }

    @Test
    fun listedFormsSkipTranscriptions() {
        assertEquals(setOf("dipped", "dipt"), MuellerFormatter.format(dip).paragraphs.single { it.partOfSpeech != null }.forms)
    }

    @Test
    fun severalHomonymsOfThePartOpenAtTheTop() {
        // lead I "освинцовывать" or lead II "вести": not told apart by a regular form.
        assertNull(lookup.lookup("leading").entries.single().focus)
    }
}
