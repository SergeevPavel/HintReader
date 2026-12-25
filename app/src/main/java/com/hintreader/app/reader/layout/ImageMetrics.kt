package com.hintreader.app.reader.layout

import android.graphics.BitmapFactory
import com.hintreader.book.BookImage
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.math.roundToInt

/** Intrinsic image sizes (decoded bounds only) and their on-page size. Thread-safe. */
class ImageMetrics(private val images: Map<String, BookImage>) {

    data class Size(val width: Int, val height: Int)

    private val bounds = ConcurrentHashMap<String, Size>()

    /** Intrinsic pixel size, or null if missing / not decodable. */
    fun intrinsic(id: String): Size? {
        bounds[id]?.let { return it.takeIf { s -> s.width > 0 } }
        val data = images[id]?.read()
        val size = if (data == null) {
            Size(0, 0)
        } else {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, options)
            Size(options.outWidth.coerceAtLeast(0), options.outHeight.coerceAtLeast(0))
        }
        bounds[id] = size
        return size.takeIf { it.width > 0 && it.height > 0 }
    }

    /**
     * On-page size: image pixels are treated as dp (scaled by [density]), then shrunk to fit
     * [maxWidth] × [maxHeight]. With [fill] (cover) the image is scaled to fit the box exactly.
     */
    fun fit(id: String, maxWidth: Int, maxHeight: Int, density: Float, fill: Boolean): Size? {
        val s = intrinsic(id) ?: return null
        val natural = if (fill) Float.MAX_VALUE else density
        val scale = min(natural, min(maxWidth.toFloat() / s.width, maxHeight.toFloat() / s.height))
        return Size((s.width * scale).roundToInt().coerceAtLeast(1), (s.height * scale).roundToInt().coerceAtLeast(1))
    }
}
