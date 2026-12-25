package com.hintreader.app.reader.layout

import com.hintreader.app.reader.style.Align
import com.hintreader.app.reader.style.ImageBlock
import com.hintreader.app.reader.style.LayoutBlock
import com.hintreader.app.reader.style.Role
import com.hintreader.app.reader.style.SpacerBlock
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TextBlock
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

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
 *
 * [pagesFrom] builds a few pages forward from a page start without laying out the rest of the
 * book (fast opening, B-1). Page breaking only looks forward and every page starts from the
 * same state, so these pages equal the full pagination's pages when started at one of its
 * page starts.
 *
 * [onProgress] follows [paginateSegmentOf] and [paginate] (not [pagesFrom]): the share of the
 * whole book done, 0..1, weighted by text length; called from worker threads, only when the
 * whole percentage grows.
 */
class Paginator(
    private val book: StyledBook,
    private val geometry: PageGeometry,
    private val images: ImageMetrics = ImageMetrics(book.images),
    private val onProgress: ((Float) -> Unit)? = null,
) {

    private val metrics = arrayOfNulls<LineMetrics>(book.blocks.size)
    private val geometryOnly = TextLayoutFactory(geometry) // left()/contentWidth() only: thread-safe

    /** Lays out blocks on demand for [pagesFrom]; [paginate] fills [metrics] up front instead. */
    private val onDemandFactory by lazy { TextLayoutFactory(geometry) }

    /** Line metrics of text block [index], laid out now if needed. Not thread-safe when lazy. */
    private fun lines(index: Int): LineMetrics =
        metrics[index] ?: LineMetrics.of(onDemandFactory.layout(book.blocks[index] as TextBlock)).also { metrics[index] = it }

    /**
     * Up to [count] pages starting with the page that begins at the line holding [start],
     * laying out only the blocks they need. One thread at a time per instance.
     */
    fun pagesFrom(start: Anchor, count: Int): List<Page> {
        if (book.blocks.isEmpty() || count <= 0) return emptyList()
        val startBlock = start.blockIndex.coerceIn(0, book.blocks.lastIndex)
        val block = book.blocks[startBlock]
        val startLine = if (block is TextBlock) {
            val l = lines(startBlock)
            var line = 0
            while (line + 1 < l.lineCount && l.getLineStart(line + 1) <= start.charOffset) line++
            line
        } else {
            0
        }
        val result = mutableListOf<Page>()
        val all = segments()
        var segment = all.indexOfFirst { startBlock in it }
        var first = true
        while (segment in all.indices && result.size < count) {
            val range = if (first) startBlock..all[segment].last else all[segment]
            result += SegmentPaginator(range, if (first) startLine else 0, count - result.size).run()
            first = false
            segment++
        }
        return result
    }

    /**
     * The whole book. Blocks already laid out by [paginateSegmentOf] are not laid out again.
     * Not concurrently with other calls on this instance.
     */
    suspend fun paginate(): Pagination = coroutineScope {
        layOut(book.blocks.indices) // phase 1
        // Phase 2: page breaking per segment.
        val pages = segments().map { range ->
            async(Dispatchers.Default) { SegmentPaginator(range).run().also { broken(range) } }
        }.awaitAll().flatten()
        Pagination(pages)
    }

    /**
     * Exact pages of the segment holding block [blockIndex] (from its forced page break to the
     * next one): the pages around a reading position, before and after it, without the rest
     * of the book. Not concurrently with other calls on this instance.
     */
    suspend fun paginateSegmentOf(blockIndex: Int): List<Page> {
        val range = segments().firstOrNull { blockIndex in it } ?: return emptyList()
        layOut(range)
        return withContext(Dispatchers.Default) { SegmentPaginator(range).run() }
    }

    /** Phase 1: lays out the text blocks of [range] not laid out yet, in parallel chunks. */
    private suspend fun layOut(range: IntRange) = coroutineScope {
        val todo = range.filter { book.blocks[it] is TextBlock && metrics[it] == null }
        todo.chunked(64).map { chunk ->
            async(layoutDispatcher) {
                val factory = TextLayoutFactory(geometry)
                for (i in chunk) metrics[i] = LineMetrics.of(factory.layout(book.blocks[i] as TextBlock))
                laidOut(chunk)
            }
        }.awaitAll()
    }

    // Progress: laying out is most of the work, page breaking the rest ([LAYOUT_SHARE]).
    private val textWeight by lazy { book.blocks.indices.filter { book.blocks[it] is TextBlock }.sumOf(::weight).coerceAtLeast(1) }
    private val totalWeight by lazy { book.blocks.indices.sumOf(::weight).coerceAtLeast(1) }
    private val laidOutWeight = AtomicLong()
    private val brokenWeight = AtomicLong()
    private var reportedPercent = -1
    private val reportLock = Any()

    private fun weight(index: Int): Long = ((book.blocks[index] as? TextBlock)?.text?.length ?: 0) + 1L

    private fun laidOut(blocks: List<Int>) {
        if (onProgress == null) return
        laidOutWeight.addAndGet(blocks.sumOf(::weight))
        report()
    }

    private fun broken(range: IntRange) {
        if (onProgress == null) return
        brokenWeight.addAndGet(range.sumOf(::weight))
        report()
    }

    private fun report() {
        val done = LAYOUT_SHARE * laidOutWeight.get() / textWeight + (1 - LAYOUT_SHARE) * brokenWeight.get() / totalWeight
        val percent = (done * 100 + 0.01f).toInt().coerceIn(0, 100) // 0.9999… is all done
        // Told under the lock too: otherwise two threads could tell their numbers in the wrong order.
        synchronized(reportLock) {
            if (percent <= reportedPercent) return
            reportedPercent = percent
            onProgress?.invoke(percent / 100f)
        }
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

    /**
     * Breaks blocks [range] into pages, starting at line [firstLine] of the first block, and
     * stops once [maxPages] pages are complete (a page is complete when the next one starts).
     */
    private inner class SegmentPaginator(
        private val range: IntRange,
        private val firstLine: Int = 0,
        private val maxPages: Int = Int.MAX_VALUE,
    ) {
        private val factory = geometryOnly
        private val pages = mutableListOf<Page>()
        private var slices = mutableListOf<Slice>()
        private var y = 0
        private var pendingGap = 0
        private val pageHeight = geometry.heightPx

        fun run(): List<Page> {
            try {
                for (i in range) {
                    when (val block = book.blocks[i]) {
                        is SpacerBlock -> placeSpacer(block)
                        is TextBlock -> {
                            keepWithNextCheck(i)
                            placeText(i, block, if (i == range.first) firstLine else 0)
                        }
                        is ImageBlock -> {
                            keepWithNextCheck(i)
                            placeImage(i, block)
                        }
                    }
                }
                finishPage() // the segment ends at a forced page break: its last page is complete
            } catch (_: Enough) {
                // maxPages complete pages; the page in progress is dropped.
            }
            return pages
        }

        // ---- placement ------------------------------------------------------------------

        private fun placeSpacer(block: SpacerBlock) {
            if (slices.isEmpty()) return // dropped at the top of a page
            pendingGap = maxOf(pendingGap, geometry.em(block.style.spaceBeforeEm)) +
                geometry.em(block.heightEm) + geometry.em(block.style.spaceAfterEm)
        }

        private fun placeText(index: Int, block: TextBlock, firstLine: Int) {
            val layout = lines(index)
            val left = factory.left(block.style)
            val lineCount = layout.lineCount
            var line = firstLine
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
                images.fit(block.imageId, geometry.widthPx, pageHeight, geometry.density, fill = true)
            } else {
                images.fit(block.imageId, factory.contentWidth(block.style), pageHeight, geometry.density, fill = false)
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
                        val layout = lines(i)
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
            if (pages.size >= maxPages) throw Enough
        }
    }

    /** Stops a [SegmentPaginator] that has produced enough pages. */
    private object Enough : RuntimeException() {
        private fun readResolve(): Any = Enough
        override fun fillInStackTrace() = this
    }

    internal companion object {
        private const val LAYOUT_THREADS = 2

        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        private val layoutDispatcher = Dispatchers.Default.limitedParallelism(LAYOUT_THREADS)

        /** Smallest scale an image may be shrunk to in order to fit the rest of a page. */
        private const val MIN_IMAGE_SCALE = 0.5f

        /**
         * Share of [paginate]'s time spent laying out text, for the progress: 98–99 % on the
         * tablet (`PaginatorPerfTest`), page breaking is the rest.
         */
        const val LAYOUT_SHARE = 0.98f
    }
}
