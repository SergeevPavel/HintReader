package com.hintreader.app.reader.layout

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hintreader.app.reader.style.StyledBook
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

/**
 * Renders sample pages to PNG for visual inspection (no assertions):
 * /sdcard/Android/data/com.hintreader.app/files/render-dump/
 */
@RunWith(AndroidJUnit4::class)
class RenderDumpTest {

    private val screenW = 1200
    private val screenH = 2000
    private val margin = 80
    private val geometry = PageGeometry(screenW - 2 * margin, screenH - 2 * margin, 40f, 2f, Locale.ENGLISH)

    private val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "render-dump")
        .apply { deleteRecursively(); mkdirs() }

    private fun dump(name: String, book: StyledBook, pageIndexes: (Int) -> List<Int>) {
        val pagination = runBlocking { Paginator(book, geometry).paginate() }
        val renderer = PageRenderer(book, geometry, Color.BLACK)
        val frame = Paint().apply { color = Color.rgb(255, 200, 200); style = Paint.Style.STROKE; strokeWidth = 2f }
        for (i in pageIndexes(pagination.pageCount).filter { it < pagination.pageCount }) {
            val bitmap = Bitmap.createBitmap(screenW, screenH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            // content area outline (debug)
            canvas.drawRect(margin.toFloat(), margin.toFloat(), (screenW - margin).toFloat(), (screenH - margin).toFloat(), frame)
            canvas.translate(margin.toFloat(), margin.toFloat())
            renderer.draw(canvas, pagination.pages[i])
            File(dir, "$name-p${i + 1}of${pagination.pageCount}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun dumpPages() {
        dump("constructs", TestBooks.fixture("constructs.fb2")) { (0 until it).toList() }
        dump("generated", TestBooks.generate(seed = 1, chapters = 25, paragraphsPerChapter = 40)) { listOf(0, 1, 2, 3, 4, 10, 25) }
    }
}
