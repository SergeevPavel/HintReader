package com.hintreader.app.reader.layout

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Typeface
import com.hintreader.app.settings.FontIds
import java.util.concurrent.ConcurrentHashMap

/** The four faces of a reading font. */
class FontFaces(private val regular: Typeface, private val bold: Typeface, private val italic: Typeface, private val boldItalic: Typeface) {
    fun get(bold: Boolean, italic: Boolean): Typeface = when {
        bold && italic -> boldItalic
        bold -> this.bold
        italic -> this.italic
        else -> regular
    }
}

/**
 * Reading fonts by id (B-14): the system serif and sans, and two bundled open-licence book
 * fonts with full Cyrillic (`assets/fonts`, SIL OFL 1.1): PT Serif (static files) and Literata
 * (variable: weight set per face). Thread-safe; faces are loaded once.
 */
object ReaderFonts {
    @Volatile private var assets: AssetManager? = null
    private val cache = ConcurrentHashMap<String, FontFaces>()

    /** Needed before a bundled font is used (the Application does it). */
    fun init(context: Context) {
        assets = context.applicationContext.assets
    }

    fun faces(id: String): FontFaces = cache.getOrPut(id) { load(id) }

    private fun load(id: String): FontFaces {
        val assets = assets
        return when {
            id == FontIds.SANS -> system(Typeface.SANS_SERIF)
            id == FontIds.PT_SERIF && assets != null -> FontFaces(
                Typeface.createFromAsset(assets, "fonts/pt_serif_regular.ttf"),
                Typeface.createFromAsset(assets, "fonts/pt_serif_bold.ttf"),
                Typeface.createFromAsset(assets, "fonts/pt_serif_italic.ttf"),
                Typeface.createFromAsset(assets, "fonts/pt_serif_bold_italic.ttf"),
            )
            id == FontIds.LITERATA && assets != null -> FontFaces(
                variable(assets, "fonts/literata.ttf", weight = 400),
                variable(assets, "fonts/literata.ttf", weight = 700),
                variable(assets, "fonts/literata_italic.ttf", weight = 400),
                variable(assets, "fonts/literata_italic.ttf", weight = 700),
            )
            else -> system(Typeface.SERIF)
        }
    }

    private fun system(family: Typeface) = FontFaces(
        Typeface.create(family, Typeface.NORMAL),
        Typeface.create(family, Typeface.BOLD),
        Typeface.create(family, Typeface.ITALIC),
        Typeface.create(family, Typeface.BOLD_ITALIC),
    )

    /** A face of a variable font; optical size set for body text. */
    private fun variable(assets: AssetManager, path: String, weight: Int): Typeface =
        Typeface.Builder(assets, path)
            .setFontVariationSettings("'wght' $weight, 'opsz' $BODY_OPTICAL_SIZE")
            .setFallback("serif")
            .build()

    private const val BODY_OPTICAL_SIZE = 12
}
