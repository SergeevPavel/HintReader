package com.bookreader.fb2

import com.bookreader.fb2.model.EmptyLine
import com.bookreader.fb2.model.Paragraph
import com.bookreader.fb2.model.Poem
import com.bookreader.fb2.model.Styled
import com.bookreader.fb2.model.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plain-text editions wrapped in one <p> (lib.ru style), modelled on az.lib.ru's "Евгений Онегин". */
class PreformattedTest {

    private fun content(p: String) =
        PullFb2Parser().parse(fb2("<p>$p</p>").byteInputStream()).mainBody!!.sections.single().content

    private val libRuStyle = """Александр Сергеевич Пушкин

                                Евгений Онегин
                                Роман в стихах

     Собрание Сочинений в десяти томах. Том
четвертый, Москва, 1959.
     Версия 1.6 от 20 марта 2001 г.

                        Не мысля гордый свет забавить,
                        Вниманье дружбы возлюбя,
                        Хотел бы я тебе представить
                        Залог достойнее тебя,

                        Достойнее души прекрасной,
                        Святой исполненной <emphasis>мечты,
                        Поэзии</emphasis> живой и ясной,


     И жить торопится, и чувствовать спешит.
Кн. Вяземский."""

    @Test
    fun rebuildsParagraphsAndPoems() {
        val blocks = content(libRuStyle)
        val summary = blocks.map {
            when (it) {
                is Paragraph -> "P:" + it.plain()
                is Poem -> "POEM:" + it.stanzas.joinToString(" / ") { s -> s.verses.joinToString("|") { v -> v.plain() } }
                is EmptyLine -> "EMPTY"
                else -> it.toString()
            }
        }
        assertEquals(
            listOf(
                "P:Александр Сергеевич Пушкин",
                "POEM:Евгений Онегин|Роман в стихах",
                "P:Собрание Сочинений в десяти томах. Том четвертый, Москва, 1959.",
                "P:Версия 1.6 от 20 марта 2001 г.",
                "POEM:Не мысля гордый свет забавить,|Вниманье дружбы возлюбя,|Хотел бы я тебе представить|Залог достойнее тебя," +
                    " / Достойнее души прекрасной,|Святой исполненной мечты,|Поэзии живой и ясной,",
                "EMPTY",
                "P:И жить торопится, и чувствовать спешит. Кн. Вяземский.",
            ),
            summary,
        )
    }

    @Test
    fun keepsInlineStylesAcrossLineBreaks() {
        val poem = content(libRuStyle).filterIsInstance<Poem>()[1]
        val verses = poem.stanzas[1].verses
        assertEquals(listOf(Text("Святой исполненной "), Styled(Styled.Style.Emphasis, listOf(Text("мечты,")))), verses[1].inlines)
        assertEquals(Styled(Styled.Style.Emphasis, listOf(Text("Поэзии"))), verses[2].inlines.first())
    }

    @Test
    fun prettyPrintedParagraphStaysOneParagraph() {
        // An XML pretty-printer wrapped a long paragraph with indented continuation lines.
        val wrapped = (1..10).joinToString("\n          ") { "line $it of a normally wrapped paragraph with enough words to be long" }
        val blocks = content(wrapped)
        assertEquals(1, blocks.size)
        assertTrue((blocks.single() as Paragraph).plain().startsWith("line 1 of"))
    }

    @Test
    fun shortMultiLineParagraphIsNotPreformatted() {
        val blocks = content("one\n  two\n  three")
        assertEquals(listOf("one two three"), blocks.map { (it as Paragraph).plain() })
    }
}
