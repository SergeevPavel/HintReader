package com.bookreader.app.reader.layout

import com.bookreader.app.reader.style.Align
import com.bookreader.app.reader.style.ImageBlock
import com.bookreader.app.reader.style.LayoutBlock
import com.bookreader.app.reader.style.Role
import com.bookreader.app.reader.style.SpacerBlock
import com.bookreader.app.reader.style.StyledBook
import com.bookreader.app.reader.style.TextBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.concurrent.atomic.AtomicInteger

/**
 * Splits a [StyledBook] into pages of [PageGeometry] size.
 *
 * Two phases, both parallel:
 * 1. every text block is laid out ([TextLayoutFactory]) in chunks on [LAYOUT_THREADS] threads;
 *    only compact [LineMetrics] are kept (laying out is the expensive part). Android's text
 *    engine serialises much of the work internally: on the baseline tablet 2 threads are
 *    fastest, more threads are slower (contention);
 * 2. the book is cut into segments at forced page breaks (cover, top-level sections, notes);
 *    segments are independent, so their page breaking runs in parallel; results are concatenated.
 *
 * Rules within a segment:
 * - pages are filled line by line; paragraphs split across pages;
 * - vertical space between blocks collapses (max of space after / space before) and is dropped
 *   at the top of a page, as are spacers (`<empty-line/>`);
 * - a run of keep-with-next blocks (titles) moves to the next page together with the first
 *   lines of the following block if they would not fit;
 * - no orphans (a lone first line at a page bottom) and no widows (a lone last line at a
 *   page top) for paragraphs of 3+ lines;
 * - images are scaled to fit and never split; an image may shrink down to [MIN_IMAGE_SCALE]
 *   to fit the rest of a page instead of moving to the next one; the cover fills the page;
 * - a line taller than a page is placed on its own page (always progress).
 */
class Paginator(
    private val book: StyledBook,
    private val geometry: PageGeometry,
    private val images: ImageMetrics = ImageMetrics(book.images),
) {

    private val metrics = arrayOfNulls<LineMetrics>(book.blocks.size)
    private val geometryOnly = TextLayoutFactory(geometry) // left()/contentWidth() only: thread-safe

    suspend fun paginate(onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): Pagination = coroutineScope {
        // Phase 1: lay out all text blocks in parallel chunks (progress is reported for this phase).
        val textIndices = book.blocks.indices.filter { book.blocks[it] is TextBlock }
        val chunks = textIndices.chunked(64)
        val done = AtomicInteger()
        chunks.map { chunk ->
            async(layoutDispatcher) {
                val factory = TextLayoutFactory(geometry)
                for (i in chunk) metrics[i] = LineMetrics.of(factory.layout(book.blocks[i] as TextBlock))
                onProgress(done.incrementAndGet(), chunks.size)
            }
        }.awaitAll()
        // Phase 2: page breaking per segment.
        val pages = segments().map { range -> async(Dispatchers.Default) { SegmentPaginator(range).run() } }
            .awaitAll().flatten()
        if (chunks.isEmpty()) onProgress(1, 1)
        Pagination(pages)
    }

    /** Index ranges split before every block with a forced page break. */
    internal fun segments(): List<IntRange> {
        val result = mutableListOf<IntRange>()
        var start = 0
        for (i in book.blocks.indices) {
            if (i > start && book.blocks[i].style.pageBreakBefore) {
                result += start until i
                start = i
            }
        }
        if (start < book.blocks.size) result += start until book.blocks.size
        return result
    }

    private inner class SegmentPaginator(private val range: IntRange) {
        private val factory = geometryOnly
        private val pages = mutableListOf<Page>()
        private var slices = mutableListOf<Slice>()
        private var y = 0
        private var pendingGap = 0
        private val pageHeight = geometry.heightPx

        fun run(): List<Page> {
            for (i in range) {
                when (val block = book.blocks[i]) {
                    is SpacerBlock -> placeSpacer(block)
                    is TextBlock -> {
                        keepWithNextCheck(i)
                        placeText(i, block)
                    }
                    is ImageBlock -> {
                        keepWithNextCheck(i)
                        placeImage(i, block)
                    }
                }
            }
            finishPage()
            return pages
        }

        // ---- placement ------------------------------------------------------------------

        private fun placeSpacer(block: SpacerBlock) {
            if (slices.isEmpty()) return // dropped at the top of a page
            pendingGap = maxOf(pendingGap, geometry.em(block.style.spaceBeforeEm)) +
                geometry.em(block.heightEm) + geometry.em(block.style.spaceAfterEm)
        }

        private fun placeText(index: Int, block: TextBlock) {
            val layout = metrics[index]!!
            val left = factory.left(block.style)
            val lineCount = layout.lineCount
            var line = 0
            var gap = gapBefore(block)
            while (line < lineCount) {
                if (slices.isNotEmpty()) y += gap
                gap = 0
                val available = pageHeight - y
                var end = line
                while (end < lineCount && layout.getLineBottom(end) - layout.getLineTop(line) <= available) end++

                if (end == line) { // nothing fits
                    if (slices.isEmpty()) end = line + 1 else { newPage(); continue }
                }
                // Orphan: only the first line of a 3+ line paragraph fits at the bottom.
                if (line == 0 && end == 1 && lineCount >= 3 && slices.isNotEmpty()) { newPage(); continue }
                // Widow: only the last line would go to the next page.
                if (end == lineCount - 1 && end - line >= 3) end--

                val height = layout.getLineBottom(end - 1) - layout.getLineTop(line)
                slices += TextSlice(index, line, end, layout.getLineStart(line), layout.getLineEnd(end - 1), left, y, height)
                y += height
                line = end
                if (line < lineCount) newPage()
            }
            pendingGap = geometry.em(block.style.spaceAfterEm)
        }

        private fun placeImage(index: Int, block: ImageBlock) {
            var size = imageSize(block)
            if (size == null) { // undecodable: skip, keep spacing
                pendingGap = maxOf(pendingGap, geometry.em(block.style.spaceAfterEm))
                return
            }
            val gap = if (slices.isEmpty()) 0 else gapBefore(block)
            val remaining = pageHeight - y - gap
            if (slices.isNotEmpty() && size.height > remaining) {
                if (block.role != Role.Cover && remaining >= size.height * MIN_IMAGE_SCALE) {
                    size = ImageMetrics.Size((size.width.toLong() * remaining / size.height).toInt().coerceAtLeast(1), remaining)
                    y += gap
                } else {
                    newPage()
                }
            } else if (slices.isNotEmpty()) {
                y += gap
            }
            val boxLeft = factory.left(block.style)
            val boxWidth = factory.contentWidth(block.style)
            val left = when (block.style.align) {
                Align.Start, Align.Justify -> boxLeft
                Align.Center -> boxLeft + (boxWidth - size.width) / 2
                Align.End -> boxLeft + boxWidth - size.width
            }
            val top = if (block.role == Role.Cover) (pageHeight - size.height) / 2 else y
            slices += ImageSlice(index, left, top, size.width, size.height)
            y = maxOf(y, top + size.height)
            pendingGap = geometry.em(block.style.spaceAfterEm)
        }

        private fun imageSize(block: ImageBlock): ImageMetrics.Size? =
            if (block.role == Role.Cover) {
                images.fit(block.binaryId, geometry.widthPx, pageHeight, geometry.density, fill = true)
            } else {
                images.fit(block.binaryId, factory.contentWidth(block.style), pageHeight, geometry.density, fill = false)
            }

        // ---- keep-with-next -------------------------------------------------------------

        /**
         * At the start of a keep-with-next run: if the run plus the first two lines of the next
         * content block do not fit on the rest of this page (but would on an empty one), break.
         */
        private fun keepWithNextCheck(index: Int) {
            val block = book.blocks[index]
            if (!block.style.keepWithNext || slices.isEmpty()) return
            if (index > range.first && book.blocks[index - 1].style.keepWithNext) return // not the run start

            var needed = 0
            var gap = gapBefore(block)
            var i = index
            while (i <= range.last) {
                val b = book.blocks[i]
                if (b is SpacerBlock) { gap += geometry.em(b.heightEm); i++; continue }
                val follower = !b.style.keepWithNext
                val height = when (b) {
                    is TextBlock -> {
                        val layout = metrics[i]!!
                        if (follower) layout.getLineBottom(minOf(1, layout.lineCount - 1)) else layout.height
                    }
                    // An image after a title may shrink to MIN_IMAGE_SCALE to stay on the page.
                    is ImageBlock -> imageSize(b)?.height?.let { if (follower) (it * MIN_IMAGE_SCALE).toInt() else it } ?: 0
                    is SpacerBlock -> 0
                }
                needed += gap + height
                if (follower) break
                gap = maxOf(geometry.em(b.style.spaceAfterEm), book.blocks.getOrNull(i + 1)?.style?.spaceBeforeEm?.let(geometry::em) ?: 0)
                i++
            }
            val firstGap = gapBefore(block)
            if (y + needed > pageHeight && needed - firstGap <= pageHeight) newPage()
        }

        // ---- page helpers ---------------------------------------------------------------

        private fun gapBefore(block: LayoutBlock): Int = maxOf(pendingGap, geometry.em(block.style.spaceBeforeEm))

        private fun newPage() {
            finishPage()
            slices = mutableListOf()
            y = 0
            pendingGap = 0
        }

        private fun finishPage() {
            if (slices.isNotEmpty()) pages += Page(slices)
        }
    }

    private companion object {
        const val LAYOUT_THREADS = 2

        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        val layoutDispatcher = Dispatchers.Default.limitedParallelism(LAYOUT_THREADS)

        /** Smallest scale an image may be shrunk to in order to fit the rest of a page. */
        const val MIN_IMAGE_SCALE = 0.5f
    }
}
