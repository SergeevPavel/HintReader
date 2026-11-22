package com.hintreader.app.library

import com.hintreader.fb2.model.Author
import com.hintreader.fb2.model.Cite
import com.hintreader.fb2.model.Description
import com.hintreader.fb2.model.EmptyLine
import com.hintreader.fb2.model.Paragraph
import com.hintreader.fb2.model.Styled
import com.hintreader.fb2.model.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookDetailsTest {

    private fun p(vararg parts: String) = Paragraph(null, parts.map { Text(it) })

    @Test
    fun annotationBecomesPlainParagraphs() {
        val d = Description(
            title = "T",
            annotation = listOf(
                Paragraph(null, listOf(Text("Роман  "), Styled(Styled.Style.Emphasis, listOf(Text("о войне"))), Text("."))),
                EmptyLine,
                Cite(null, listOf(p("Цитата")), listOf(p("Автор"))),
                p("   "),
            ),
        )
        assertEquals(listOf("Роман о войне.", "Цитата", "Автор"), BookDetails.of(d).annotation)
    }

    @Test
    fun genresLanguageAndPeopleInEnglish() {
        val d = Description(
            title = "T",
            genres = listOf("prose_rus_classic", "prose_classic", "PROSE_CLASSIC", "sf_steampunk_x"),
            language = "ru",
            translators = listOf(Author(firstName = "Нора", lastName = "Галь")),
            publisher = "Наука",
            publishYear = "1984",
        )
        val details = BookDetails.of(d)
        assertEquals(listOf("Russian classics", "Classic prose", "Sf steampunk x"), details.genres)
        assertEquals("Russian", details.language)
        assertEquals(listOf("Нора Галь"), details.translators)
        assertEquals("Наука", details.publisher)
        assertEquals("1984", details.year)
        assertNull(BookDetails.of(Description(title = "T", language = " ")).language)
    }

    @Test
    fun fileSizes() {
        assertEquals("900 B", fileSizeText(900))
        assertEquals("8 KB", fileSizeText(8169))
        assertEquals("2.9 MB", fileSizeText(3_040_000))
    }
}
