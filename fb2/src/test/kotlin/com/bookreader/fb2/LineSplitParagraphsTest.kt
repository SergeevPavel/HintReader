package com.bookreader.fb2

import com.bookreader.fb2.model.Block
import com.bookreader.fb2.model.EmptyLine
import com.bookreader.fb2.model.Paragraph
import org.junit.Assert.assertEquals
import org.junit.Test

/** Books converted line by line, modelled on az.lib.ru's Chekhov («Сапоги»). */
class LineSplitParagraphsTest {

    private fun parse(section: String) =
        PullFb2Parser().parse("<FictionBook><body><section>$section</section></body></FictionBook>".byteInputStream())
            .mainBody!!.sections.single().content

    private fun summary(blocks: List<Block>) = blocks.map { if (it is EmptyLine) "EMPTY" else (it as Paragraph).plain() }

    /** A story fragment; repeated to pass the detection threshold. */
    private val story = """
        <p>Фортепианный настройщик Муркин, бритый человек с желтым лицом,</p>
        <p>табачным носом и с ватой в ушах, вышел из своего номера в коридор и дребезжащим</p>
        <p>голосом прокричал:</p>
        <empty-line/>
        <p>-- Семен! Коридорный!</p>
        <empty-line/>
        <p>-- Где ж им быть проклятым? -- проговорил Семен. --</p>
        <p>Вечером, кажись, чистил и тут поставил...</p>
        <empty-line/>"""

    @Test
    fun linesAreJoinedIntoParagraphs() {
        val blocks = parse("<p><strong>САПОГИ</strong></p><empty-line/><empty-line/><empty-line/>" + story.repeat(10))
        assertEquals(
            listOf(
                "САПОГИ",
                "EMPTY",
                "Фортепианный настройщик Муркин, бритый человек с желтым лицом, табачным носом и с ватой в ушах, " +
                    "вышел из своего номера в коридор и дребезжащим голосом прокричал:",
                "-- Семен! Коридорный!",
                "-- Где ж им быть проклятым? -- проговорил Семен. -- Вечером, кажись, чистил и тут поставил...",
            ),
            summary(blocks).take(5),
        )
        assertEquals(1 + 1 + 3 * 10, blocks.size) // title, one empty line, 3 paragraphs per fragment
    }

    @Test
    fun normalBookIsUnchanged() {
        // A few split-looking pairs (abbreviations, titles) are normal and must not trigger joining.
        val normal = (1..30).joinToString("") { "<p>Обычный абзац номер $it.</p>" } +
            "<p>Полное собрание сочинений в тридцати</p><p>томах</p><empty-line/><p>Конец.</p>"
        val blocks = parse(normal)
        assertEquals(34, blocks.size)
        assertEquals(EmptyLine, blocks[32])
    }
}
