package com.hintreader.app.reader.layout

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.reader.style.BlockStyler
import com.hintreader.app.reader.style.TextBlock
import com.hintreader.fb2.PullFb2Parser
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** Timing on the device; results are logged with tag `PaginatorPerf` (not asserted). */
@RunWith(AndroidJUnit4::class)
class PaginatorPerfTest {

    private val geometry = PageGeometry(widthPx = 1040, heightPx = 1700, textSizePx = 40f, density = 2f, locale = Locale.ENGLISH)

    private fun measure(label: String, paragraphsPerChapter: Int) {
        val xml = TestBooks.generateXml(seed = 7, chapters = 60, paragraphsPerChapter = paragraphsPerChapter, withImages = false)
        var t = System.nanoTime()
        val fb2 = PullFb2Parser().parse(xml.byteInputStream())
        val parseMs = (System.nanoTime() - t) / 1_000_000
        t = System.nanoTime()
        val styled = BlockStyler().style(fb2)
        val styleMs = (System.nanoTime() - t) / 1_000_000
        t = System.nanoTime()
        // Progress reaches the layout share when laying out ends: the rest is page breaking.
        var layoutMs = -1L
        val start = t
        val paginator = Paginator(styled, geometry, onProgress = { if (it >= Paginator.LAYOUT_SHARE && layoutMs < 0) layoutMs = (System.nanoTime() - start) / 1_000_000 })
        val pagination = runBlocking { paginator.paginate() }
        val paginateMs = (System.nanoTime() - t) / 1_000_000
        val chars = styled.blocks.filterIsInstance<TextBlock>().sumOf { it.text.length }
        Log.i(
            "PaginatorPerf",
            "$label: ${chars / 1000}K chars, ${styled.blocks.size} blocks, ${pagination.pageCount} pages, " +
                "cores=${Runtime.getRuntime().availableProcessors()} | parse $parseMs ms, style $styleMs ms, paginate $paginateMs ms (layout $layoutMs ms)",
        )
    }

    @Test
    fun timings() {
        measure("warm-up", 5)
        measure("~1M chars", 37)
        measure("~3M chars", 111)
    }
}
