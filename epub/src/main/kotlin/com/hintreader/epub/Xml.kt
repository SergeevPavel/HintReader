package com.hintreader.epub

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory

private const val RELAXED = "http://xmlpull.org/v1/doc/features.html#relaxed"

private val factory by lazy { XmlPullParserFactory.newInstance().apply { isNamespaceAware = true } }

/** [relaxed]: tolerate unclosed tags and the like; tried after the strict parser has failed. */
internal fun openXml(data: ByteArray, relaxed: Boolean = false): XmlPullParser {
    val xml = factory.newPullParser()
    if (relaxed) runCatching { xml.setFeature(RELAXED, true) }
    xml.setInput(data.inputStream(), null)
    try {
        for ((name, value) in ENTITIES) xml.defineEntityReplacementText(name, value)
    } catch (_: XmlPullParserException) {
        // no custom entities in this parser; well-formed files still work
    }
    return xml
}

internal fun XmlPullParser.attr(name: String): String? {
    for (i in 0 until attributeCount) if (getAttributeName(i).substringAfter(':') == name) return getAttributeValue(i)
    return null
}

/** Calls [onStart] for every element with its text; for small files (package, contents). */
internal class Element(val name: String, val attributes: Map<String, String>) {
    val children = mutableListOf<Element>()
    val text = StringBuilder()

    fun all(name: String): Sequence<Element> = children.asSequence().flatMap { sequenceOf(it) + it.all("*") }
        .filter { name == "*" || it.name == name }
    fun child(name: String) = children.firstOrNull { it.name == name }

    /** All text inside, whitespace collapsed. */
    fun plain(): String = text.toString().replace(Regex("[\\s\u00A0]+"), " ").trim()
}

internal fun readTree(data: ByteArray): Element = try {
    readTree(openXml(data))
} catch (_: XmlPullParserException) {
    readTree(openXml(data, relaxed = true))
}

private fun readTree(xml: XmlPullParser): Element {
    val root = Element("", emptyMap())
    val open = ArrayDeque(listOf(root))
    while (true) when (xml.next()) {
        XmlPullParser.START_TAG -> {
            val e = Element(xml.name, (0 until xml.attributeCount).associate { xml.getAttributeName(it) to xml.getAttributeValue(it) })
            open.last().children += e
            open += e
        }
        XmlPullParser.TEXT -> open.forEach { it.text.append(xml.text) }
        XmlPullParser.END_TAG -> if (open.size > 1) open.removeLast()
        XmlPullParser.END_DOCUMENT -> return root
    }
}

/** HTML entities that XML does not define (XHTML files use them without declaring). */
private val ENTITIES: Map<String, String> = buildMap {
    // Latin-1, in code order from U+00A0
    ("nbsp iexcl cent pound curren yen brvbar sect uml copy ordf laquo not shy reg macr deg plusmn sup2 sup3 acute micro para middot " +
        "cedil sup1 ordm raquo frac14 frac12 frac34 iquest Agrave Aacute Acirc Atilde Auml Aring AElig Ccedil Egrave Eacute Ecirc Euml " +
        "Igrave Iacute Icirc Iuml ETH Ntilde Ograve Oacute Ocirc Otilde Ouml times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig " +
        "agrave aacute acirc atilde auml aring aelig ccedil egrave eacute ecirc euml igrave iacute icirc iuml eth ntilde ograve oacute " +
        "ocirc otilde ouml divide oslash ugrave uacute ucirc uuml yacute thorn yuml").split(' ')
        .forEachIndexed { i, name -> put(name, (0xA0 + i).toChar().toString()) }
    putAll(
        mapOf(
            "OElig" to "Œ", "oelig" to "œ", "Scaron" to "Š", "scaron" to "š", "Yuml" to "Ÿ", "fnof" to "ƒ", "circ" to "ˆ", "tilde" to "˜",
            "ensp" to "\u2002", "emsp" to "\u2003", "thinsp" to "\u2009", "zwnj" to "\u200C", "zwj" to "\u200D", "ndash" to "–", "mdash" to "—",
            "lsquo" to "‘", "rsquo" to "’", "sbquo" to "‚", "ldquo" to "“", "rdquo" to "”", "bdquo" to "„", "dagger" to "†", "Dagger" to "‡",
            "bull" to "•", "hellip" to "…", "permil" to "‰", "prime" to "′", "Prime" to "″", "lsaquo" to "‹", "rsaquo" to "›", "euro" to "€",
            "trade" to "™", "larr" to "←", "uarr" to "↑", "rarr" to "→", "darr" to "↓", "minus" to "−", "infin" to "∞", "ne" to "≠",
            "le" to "≤", "ge" to "≥", "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "pi" to "π", "omega" to "ω",
        ),
    )
}
