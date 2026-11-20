package com.bookreader.app.reader.layout

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Base64
import com.bookreader.app.reader.style.BlockStyler
import com.bookreader.app.reader.style.StyledBook
import com.bookreader.fb2.PullFb2Parser
import java.io.ByteArrayOutputStream
import kotlin.random.Random

/** Deterministic generated FB2 books for pagination tests. */
object TestBooks {

    private val words = (
        "the of and to in a is that for it as was with be by on not he I this are or his from at which but have an they " +
            "you were her all she there would their we him been has when who will more no if out so said what up its about " +
            "extraordinary nevertheless internationalization incomprehensibility characteristically " +
            "responsibility misunderstanding representative approximately environmental"
        ).split(" ")

    fun sentence(r: Random, minWords: Int, maxWords: Int): String {
        val n = r.nextInt(minWords, maxWords + 1)
        val s = (1..n).joinToString(" ") { words[r.nextInt(words.size)] }
        return s.replaceFirstChar { it.uppercase() } + "."
    }

    private fun paragraph(r: Random): String {
        val text = (1..r.nextInt(1, 8)).joinToString(" ") { sentence(r, 4, 25) }
        val markup = when (r.nextInt(6)) {
            0 -> text.replaceFirst(" ", " <emphasis>").replaceFirst(".", "</emphasis>.")
            1 -> text.replaceFirst(" ", " <strong>").replaceFirst(".", "</strong>.")
            else -> text
        }
        return "<p>$markup</p>"
    }

    fun png(width: Int, height: Int, color: Int): String {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(color)
        val paint = Paint().apply { this.color = Color.WHITE; strokeWidth = 6f }
        canvas.drawLine(0f, 0f, width.toFloat(), height.toFloat(), paint)
        canvas.drawLine(width.toFloat(), 0f, 0f, height.toFloat(), paint)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        return Base64.encodeToString(out.toByteArray(), Base64.DEFAULT)
    }

    /**
     * A book with [chapters] top-level sections exercising every block type.
     * [paragraphsPerChapter] controls the size (≈ 450 chars per paragraph on average).
     */
    fun generateXml(seed: Int, chapters: Int, paragraphsPerChapter: Int, withImages: Boolean = true): String {
        val r = Random(seed)
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?><FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0" xmlns:l="http://www.w3.org/1999/xlink">""")
        sb.append("<description><title-info><author><first-name>Test</first-name><last-name>Generator</last-name></author>")
        sb.append("<book-title>Generated $seed</book-title><lang>en</lang>")
        if (withImages) sb.append("""<coverpage><image l:href="#cover.png"/></coverpage>""")
        sb.append("</title-info></description><body><title><p>Generated Book</p><p>Seed $seed</p></title>")
        for (c in 1..chapters) {
            sb.append("<section id=\"ch$c\"><title><p>Chapter $c</p>")
            if (r.nextInt(3) == 0) sb.append("<p>${sentence(r, 2, 6)}</p>")
            sb.append("</title>")
            if (r.nextInt(3) == 0) sb.append("<epigraph><p>${sentence(r, 5, 20)}</p><text-author>${sentence(r, 1, 3)}</text-author></epigraph>")
            for (p in 1..paragraphsPerChapter) {
                when (r.nextInt(30)) {
                    0 -> sb.append("<empty-line/>")
                    1 -> sb.append("<subtitle>${sentence(r, 1, 5)}</subtitle>")
                    2 -> {
                        sb.append("<poem><title><p>${sentence(r, 1, 4)}</p></title>")
                        repeat(r.nextInt(1, 4)) {
                            sb.append("<stanza>")
                            repeat(4) { sb.append("<v>${sentence(r, 3, 9)}</v>") }
                            sb.append("</stanza>")
                        }
                        sb.append("<text-author>${sentence(r, 1, 2)}</text-author></poem>")
                    }
                    3 -> sb.append("<cite>${paragraph(r)}<text-author>${sentence(r, 1, 3)}</text-author></cite>")
                    4 -> if (withImages) sb.append("""<image l:href="#pic${r.nextInt(3)}.png"/>""") else sb.append(paragraph(r))
                    5 -> sb.append("<section><title><p>${sentence(r, 1, 4)}</p></title>${paragraph(r)}</section>")
                    else -> sb.append(paragraph(r))
                }
            }
            sb.append("</section>")
        }
        sb.append("</body>")
        if (withImages) {
            sb.append("""<binary id="cover.png" content-type="image/png">${png(600, 900, Color.rgb(40, 60, 140))}</binary>""")
            sb.append("""<binary id="pic0.png" content-type="image/png">${png(400, 300, Color.rgb(160, 60, 40))}</binary>""")
            sb.append("""<binary id="pic1.png" content-type="image/png">${png(1600, 600, Color.rgb(40, 140, 60))}</binary>""")
            sb.append("""<binary id="pic2.png" content-type="image/png">${png(300, 2400, Color.rgb(120, 40, 140))}</binary>""")
        }
        sb.append("</FictionBook>")
        return sb.toString()
    }

    fun generate(seed: Int, chapters: Int, paragraphsPerChapter: Int, withImages: Boolean = true): StyledBook =
        style(generateXml(seed, chapters, paragraphsPerChapter, withImages))

    fun style(xml: String): StyledBook = BlockStyler().style(PullFb2Parser().parse(xml.byteInputStream()))

    fun fixture(name: String): StyledBook =
        BlockStyler().style(PullFb2Parser().parse(TestBooks::class.java.classLoader!!.getResourceAsStream(name)))
}
