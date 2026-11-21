package com.hintreader.app.reader.layout

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.text.StaticLayout
import android.util.LruCache
import androidx.core.graphics.withTranslation
import com.hintreader.app.reader.style.SpanStyle
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.TextBlock

/**
 * Draws [Page]s. Layouts are rebuilt on demand with the same [TextLayoutFactory] settings as
 * the paginator (so lines match exactly) and cached. Main-thread only.
 */
class PageRenderer(
    private val book: StyledBook,
    private val geometry: PageGeometry,
    textColor: Int,
) {
    private val factory = TextLayoutFactory(geometry, textColor)
    private val layouts = LruCache<Int, StaticLayout>(256)
    private val bitmaps = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val bleed = geometry.em(1f) // horizontal clip slack for italic overhangs

    /** Draws [page] with its content area's top-left at the canvas origin. */
    fun draw(canvas: Canvas, page: Page) {
        for (slice in page.slices) when (slice) {
            is TextSlice -> drawText(canvas, slice)
            is ImageSlice -> drawImage(canvas, slice)
        }
    }

    fun layout(blockIndex: Int): StaticLayout =
        layouts.get(blockIndex) ?: factory.layout(book.blocks[blockIndex] as TextBlock).also { layouts.put(blockIndex, it) }

    /**
     * The note link under a tap at ([x], [y]) in content-area coordinates (B-7), or null. Note
     * marks are small superscripts, so each mark's box is enlarged by [slopPx] on every side;
     * the nearest mark wins when several boxes contain the tap.
     */
    fun noteAt(page: Page, x: Float, y: Float, slopPx: Float): String? {
        var best: String? = null
        var bestDistance = Float.MAX_VALUE
        for (slice in page.slices) {
            if (slice !is TextSlice) continue
            if (y < slice.top - slopPx || y > slice.top + slice.height + slopPx) continue
            val block = book.blocks[slice.blockIndex] as TextBlock
            val notes = block.spans.filter { (it.style as? SpanStyle.Link)?.isNote == true && it.end > slice.charStart && it.start < slice.charEnd }
            if (notes.isEmpty()) continue
            val layout = layout(slice.blockIndex)
            val dy = slice.top - layout.getLineTop(slice.lineStart)
            for (span in notes) {
                val line = layout.getLineForOffset(span.start)
                if (line < slice.lineStart || line >= slice.lineEnd) continue
                val left = slice.left + minOf(layout.getPrimaryHorizontal(span.start), layout.getPrimaryHorizontal(span.end))
                val right = slice.left + maxOf(layout.getPrimaryHorizontal(span.start), layout.getPrimaryHorizontal(span.end))
                val top = (layout.getLineTop(line) + dy).toFloat()
                val bottom = (layout.getLineBottom(line) + dy).toFloat()
                if (x < left - slopPx || x > right + slopPx || y < top - slopPx || y > bottom + slopPx) continue
                val distance = maxOf(0f, left - x, x - right) + maxOf(0f, top - y, y - bottom)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = (span.style as SpanStyle.Link).href
                }
            }
        }
        return best
    }

    private fun drawText(canvas: Canvas, slice: TextSlice) {
        val layout = layout(slice.blockIndex)
        val lineTop = layout.getLineTop(slice.lineStart)
        val lineBottom = layout.getLineBottom(slice.lineEnd - 1)
        canvas.withTranslation(slice.left.toFloat(), (slice.top - lineTop).toFloat()) {
            clipRect(-bleed, lineTop, layout.width + bleed, lineBottom)
            layout.draw(this)
        }
    }

    private fun drawImage(canvas: Canvas, slice: ImageSlice) {
        val id = (book.blocks[slice.blockIndex] as? com.hintreader.app.reader.style.ImageBlock)?.binaryId ?: return
        val bitmap = bitmap(id, slice.width, slice.height) ?: return
        canvas.drawBitmap(bitmap, null, Rect(slice.left, slice.top, slice.left + slice.width, slice.top + slice.height), bitmapPaint)
    }

    private fun bitmap(id: String, width: Int, height: Int): Bitmap? {
        val key = "$id@${width}x$height"
        bitmaps.get(key)?.let { return it }
        val data = book.images[id]?.data ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        bitmaps.put(key, bitmap)
        return bitmap
    }
}
