package com.hintreader.app.reader.layout

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hintreader.app.reader.style.ImageBlock
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TextBlock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class PaginatorTest {

    /** Roughly the baseline tablet's content area at a comfortable text size. */
    private val geometry = PageGeometry(widthPx = 1040, heightPx = 1700, textSizePx = 40f, density = 2f, locale = Locale.ENGLISH)

    private val generated = TestBooks.generate(seed = 1, chapters = 25, paragraphsPerChapter = 40)
    private val constructs = TestBooks.fixture("constructs.fb2")

    private fun paginate(book: StyledBook, g: PageGeometry = geometry) = runBlocking { Paginator(book, g).paginate() }

    private fun lineCounts(book: StyledBook, g: PageGeometry = geometry): Map<Int, Int> {
        val factory = TextLayoutFactory(g)
        return book.blocks.withIndex().filter { it.value is TextBlock }
            .associate { it.index to factory.layout(it.value as TextBlock).lineCount }
    }

    /** Every line of every text block appears exactly once, in order, across pages. */
    private fun assertEveryLineOnce(book: StyledBook, pagination: Pagination, g: PageGeometry = geometry) {
        val next = HashMap<Int, Int>()
        for ((p, page) in pagination.pages.withIndex()) for (s in page.slices) if (s is TextSlice) {
            assertEquals("page $p block ${s.blockIndex}: lines continue", next[s.blockIndex] ?: 0, s.lineStart)
            assertTrue("page $p: non-empty slice", s.lineEnd > s.lineStart)
            next[s.blockIndex] = s.lineEnd
        }
        assertEquals("all lines placed", lineCounts(book, g), next)
    }

    @Test
    fun everyLineExactlyOnceGenerated() = assertEveryLineOnce(generated, paginate(generated))

    @Test
    fun everyLineExactlyOnceConstructs() = assertEveryLineOnce(constructs, paginate(constructs))

    @Test
    fun slicesFitThePage() {
        for ((p, page) in paginate(generated).pages.withIndex()) {
            for (s in page.slices) {
                assertTrue("page $p slice starts inside", s.top >= 0)
                assertTrue("page $p slice ends inside: ${s.top + s.height} > ${geometry.heightPx}", s.top + s.height <= geometry.heightPx)
            }
            val ordered = page.slices.zipWithNext().all { (a, b) -> b.top >= a.top + a.height }
            assertTrue("page $p slices do not overlap", ordered)
        }
    }

    @Test
    fun forcedBreaksStartAPage() {
        val pagination = paginate(generated)
        val firstOnPage = pagination.pages.map { it.slices.first().blockIndex }.toSet()
        for ((i, block) in generated.blocks.withIndex()) {
            if (block.style.pageBreakBefore && block !is com.hintreader.app.reader.style.SpacerBlock) {
                assertTrue("block $i starts a page", i in firstOnPage)
            }
        }
    }

    @Test
    fun titlesAreNotLastOnAPage() {
        val pagination = paginate(generated)
        for ((p, page) in pagination.pages.withIndex().toList().dropLast(1)) {
            val last = page.slices.last().blockIndex
            val nextFirst = pagination.pages[p + 1].slices.first().blockIndex
            val forcedBreakNext = generated.blocks[nextFirst].style.pageBreakBefore
            if (!forcedBreakNext) {
                assertTrue(
                    "page $p ends with keep-with-next block $last (${generated.blocks[last].role}), next page starts with ${generated.blocks[nextFirst].role}",
                    !generated.blocks[last].style.keepWithNext,
                )
            }
        }
    }

    @Test
    fun noOrphansOrWidows() {
        val pagination = paginate(generated)
        val counts = lineCounts(generated)
        val slicesByBlock = pagination.pages.flatMap { page -> page.slices.filterIsInstance<TextSlice>().map { it to page } }
            .groupBy { it.first.blockIndex }
        for ((block, parts) in slicesByBlock) {
            if (parts.size < 2 || counts.getValue(block) < 3) continue
            val (first, firstPage) = parts.first()
            val startsAtTop = firstPage.slices.first() === first
            if (!startsAtTop) assertTrue("orphan in block $block", first.lineEnd - first.lineStart >= 2)
            val last = parts.last().first
            val beforeLast = parts[parts.size - 2].first
            if (beforeLast.lineEnd - beforeLast.lineStart >= 3) {
                assertTrue("widow in block $block", last.lineEnd - last.lineStart >= 2)
            }
        }
    }

    @Test
    fun everyImageOnce() {
        val pagination = paginate(generated)
        val placed = pagination.pages.flatMap { it.slices }.filterIsInstance<ImageSlice>().map { it.blockIndex }
        val expected = generated.blocks.withIndex().filter { it.value is ImageBlock }.map { it.index }
        assertEquals(expected, placed)
        val cover = pagination.pages.first().slices.single() as ImageSlice
        assertEquals("cover alone on the first page", 0, cover.blockIndex)
    }

    @Test
    fun deterministic() {
        val a = paginate(generated)
        val b = paginate(generated)
        assertEquals(a.pages, b.pages)
    }

    @Test
    fun pageForFindsEveryPage() {
        val pagination = paginate(generated)
        pagination.pages.forEachIndexed { i, page -> assertEquals(i, pagination.pageFor(page.start)) }
        val starts = pagination.pages.map { it.start }
        assertEquals("page starts increase", starts.sorted(), starts)
        assertEquals(0, pagination.pageFor(Anchor.START))
    }

    @Test
    fun linesTallerThanThePageStillProgress() {
        val tiny = geometry.copy(heightPx = 30)
        val book = TestBooks.generate(seed = 2, chapters = 2, paragraphsPerChapter = 5, withImages = false)
        val pagination = paginate(book, tiny)
        assertEveryLineOnce(book, pagination, tiny)
    }

    @Test
    fun emptyBookHasOnePage() {
        val empty = StyledBook(emptyList(), emptyList(), emptyMap(), emptyMap())
        assertEquals(1, paginate(empty).pageCount)
    }

    /** Pages built forward from any page start equal the full pagination's pages (B-1). */
    @Test
    fun pagesFromAPageStartMatchTheFullPagination() {
        for (book in listOf(generated, constructs)) {
            val full = paginate(book).pages
            for (k in full.indices) {
                val partial = Paginator(book, geometry).pagesFrom(full[k].start, 3)
                assertEquals("pages from page $k", full.subList(k, minOf(full.size, k + 3)), partial)
            }
        }
    }

    /** From a point inside a page, the first page starts at the line holding it. */
    @Test
    fun pagesFromMidPageStartAtItsLine() {
        val full = paginate(generated).pages
        val slice = full.flatMap { it.slices }.filterIsInstance<TextSlice>().first { it.lineEnd - it.lineStart >= 2 }
        val factory = TextLayoutFactory(geometry)
        val layout = factory.layout(generated.blocks[slice.blockIndex] as TextBlock)
        val secondLine = slice.lineStart + 1
        val mid = Anchor(slice.blockIndex, layout.getLineStart(secondLine) + 1)
        val first = Paginator(generated, geometry).pagesFrom(mid, 1).single().slices.first() as TextSlice
        assertEquals(slice.blockIndex, first.blockIndex)
        assertEquals(secondLine, first.lineStart)
    }

    /** The pages of one segment equal the full pagination's pages of that segment. */
    @Test
    fun segmentPagesMatchTheFullPagination() {
        for (book in listOf(generated, constructs)) {
            val full = paginate(book).pages
            val middle = book.blocks.size / 2
            val segment = runBlocking { Paginator(book, geometry).paginateSegmentOf(middle) }
            val first = full.indexOf(segment.first())
            assertTrue("segment's first page is a page of the book", first >= 0)
            assertEquals(full.subList(first, first + segment.size), segment)
            assertTrue("holds the block", segment.any { p -> p.slices.any { it.blockIndex >= middle } })
            // Pagination after the segment reuses its layout and still equals a fresh one.
            val p = Paginator(book, geometry)
            runBlocking { p.paginateSegmentOf(middle) }
            assertEquals(full, runBlocking { p.paginate() }.pages)
        }
    }

    /** Progress (B-25) only grows, in whole percents, and ends at 100 %; the segment reports too. */
    @Test
    fun progressGrowsToTheEnd() {
        val reports = java.util.Collections.synchronizedList(mutableListOf<Float>())
        val p = Paginator(generated, geometry, onProgress = { reports += it })
        runBlocking { p.paginateSegmentOf(generated.blocks.size / 2) }
        val afterSegment = reports.toList()
        assertTrue("the segment reports progress: $afterSegment", afterSegment.isNotEmpty() && afterSegment.last() < 0.5f)
        runBlocking { p.paginate() }
        val all = reports.toList()
        assertTrue("grows: $all", all.zipWithNext().all { (a, b) -> b > a })
        assertTrue("whole percents: $all", all.all { Math.abs(it * 100 - Math.round(it * 100)) < 1e-3 })
        assertEquals(1f, all.last(), 0f)
        assertTrue("fine-grained: ${all.size} reports", all.size >= 20)
    }
}
