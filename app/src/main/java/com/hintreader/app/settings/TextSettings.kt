package com.hintreader.app.settings

/** Reading text settings (B-14): font size in sp and font id (see `ReaderFonts`). */
data class TextSettings(val fontSizeSp: Int = FontSizes.DEFAULT, val fontId: String = FontIds.DEFAULT)

/** Font size steps agreed with the PM (M2, 2026-11-21). */
object FontSizes {
    val STEPS = listOf(14, 16, 18, 20, 22, 24, 28)
    const val DEFAULT = 18

    /** A stored size → the nearest step (sizes from older versions or bad data). */
    fun coerce(sp: Int?): Int = if (sp == null) DEFAULT else STEPS.minBy { kotlin.math.abs(it - sp) }

    fun larger(sp: Int): Int = STEPS.firstOrNull { it > sp } ?: STEPS.last()
    fun smaller(sp: Int): Int = STEPS.lastOrNull { it < sp } ?: STEPS.first()
}

/** Ids of the built-in reading fonts, in the order they are offered. */
object FontIds {
    const val SERIF = "serif"
    const val SANS = "sans"
    const val LITERATA = "literata"
    const val PT_SERIF = "pt-serif"
    val BUILT_IN = listOf(SERIF, SANS, LITERATA, PT_SERIF)
    const val DEFAULT = SERIF

    fun coerce(id: String?): String = if (id in BUILT_IN) id!! else DEFAULT
}
