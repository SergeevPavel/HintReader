package com.hintreader.app.ui.about

import androidx.annotation.StringRes
import com.hintreader.app.R

/** Where the app's source code is published (About screen). */
const val SOURCE_CODE_URL = "https://github.com/SergeevPavel/HintReader"

/**
 * One line of the About screen's open-source licences: the app itself and every bundled
 * component listed in THIRD_PARTY_NOTICES.md. [asset] is the licence text shipped in the app.
 */
enum class Credit(
    val id: String,
    @param:StringRes val title: Int,
    @param:StringRes val licence: Int,
    val asset: String,
    val sourceUrl: String? = null,
) {
    App("hintreader", R.string.credit_app, R.string.licence_gpl3, "licences/gpl-3.0.txt", SOURCE_CODE_URL),
    Mueller("mueller", R.string.credit_mueller, R.string.licence_gpl2, "licences/gpl-2.0.txt", "https://mueller-dict.sourceforge.net/"),
    Wiktionary("wiktionary", R.string.credit_wiktionary, R.string.licence_cc_by_sa, "licences/cc-by-sa-4.0.txt", "https://kaikki.org/dictionary/English/"),
    Literata("literata", R.string.credit_literata, R.string.licence_ofl, "fonts/OFL-Literata.txt", "https://github.com/googlefonts/literata"),
    PtSerif("pt-serif", R.string.credit_pt_serif, R.string.licence_ofl, "fonts/OFL-PT-Serif.txt", "https://www.paratype.com/public"),
    Libraries("libraries", R.string.credit_libraries, R.string.licence_apache, "licences/apache-2.0.txt"),
    ;

    companion object {
        fun byId(id: String?): Credit? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Plain-text licences are hard-wrapped at ~70 columns, which breaks badly on a phone. Lines
 * within a paragraph (blank-line separated) are joined so the text wraps to the screen;
 * runs of spaces from indentation and centring collapse to one.
 */
fun reflowLicence(text: String): List<String> =
    text.replace("\r\n", "\n")
        .split(Regex("\n[ \t\u000c]*\n"))
        .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.replace(Regex("[ \t\u000c]+"), " ").trim() }
        .filter { it.isNotEmpty() && it.any(Char::isLetterOrDigit) }
