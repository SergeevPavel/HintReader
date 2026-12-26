package com.hintreader.epub

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

fun chapter(body: String): String =
    """<?xml version="1.0" encoding="UTF-8"?><html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">""" +
        "<head><title>Not text</title></head><body>$body</body></html>"

/**
 * A small EPUB: [chapters] are `OEBPS/c1.xhtml`, `c2.xhtml`, ... in the reading order.
 * [nav]: the `<ol>` of an EPUB 3 contents; [ncx]: the `navPoint`s of an EPUB 2 one.
 */
fun epubOf(
    vararg chapters: String,
    nav: String? = null,
    ncx: String? = null,
    cover: ByteArray? = null,
    css: String? = null,
    metadata: String = """<dc:title>T</dc:title><dc:creator>Carroll, Lewis</dc:creator><dc:language>en</dc:language>""",
    encryption: String? = null,
    files: Map<String, ByteArray> = emptyMap(),
): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        fun put(name: String, data: ByteArray) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(data)
            zip.closeEntry()
        }
        put("mimetype", "application/epub+zip".toByteArray())
        put(
            "META-INF/container.xml",
            """<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf"/></rootfiles></container>""".toByteArray(),
        )
        encryption?.let {
            put(
                "META-INF/encryption.xml",
                """<encryption xmlns:enc="http://www.w3.org/2001/04/xmlenc#"><enc:EncryptedData><enc:EncryptionMethod Algorithm="$it"/></enc:EncryptedData></encryption>""".toByteArray(),
            )
        }
        val items = buildString {
            chapters.indices.forEach { append("""<item id="c${it + 1}" href="c${it + 1}.xhtml" media-type="application/xhtml+xml"/>""") }
            nav?.let { append("""<item id="nav" href="nav.xhtml" properties="nav" media-type="application/xhtml+xml"/>""") }
            ncx?.let { append("""<item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>""") }
            cover?.let { append("""<item id="cover" href="images/cover.jpg" properties="cover-image" media-type="image/jpeg"/>""") }
            css?.let { append("""<item id="css" href="style.css" media-type="text/css"/>""") }
            files.keys.forEach { append("""<item id="$it" href="$it" media-type="image/png"/>""") }
        }
        val spine = chapters.indices.joinToString("") { """<itemref idref="c${it + 1}"/>""" }
        put(
            "OEBPS/content.opf",
            """<package xmlns="http://www.idpf.org/2007/opf" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:opf="http://www.idpf.org/2007/opf" version="3.0">
               <metadata>$metadata</metadata><manifest>$items</manifest><spine toc="ncx">$spine</spine></package>""".toByteArray(),
        )
        chapters.forEachIndexed { i, text -> put("OEBPS/c${i + 1}.xhtml", text.toByteArray()) }
        nav?.let { put("OEBPS/nav.xhtml", chapter("""<nav epub:type="toc">$it</nav>""").toByteArray()) }
        ncx?.let { put("OEBPS/toc.ncx", "<ncx><navMap>$it</navMap></ncx>".toByteArray()) }
        cover?.let { put("OEBPS/images/cover.jpg", it) }
        css?.let { put("OEBPS/style.css", it.toByteArray()) }
        files.forEach { (name, data) -> put("OEBPS/$name", data) }
    }
    return out.toByteArray()
}
