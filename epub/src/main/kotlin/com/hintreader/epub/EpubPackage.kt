package com.hintreader.epub

import com.hintreader.book.Author
import com.hintreader.book.BookParseException
import com.hintreader.book.Description
import com.hintreader.book.Paragraph
import com.hintreader.book.Sequence
import com.hintreader.book.Text

/** An entry of the file's table of contents; [target] is `path` or `path#id`. */
internal data class ContentsEntry(val title: String, val depth: Int, val target: String)

/** The package document (`.opf`): description, reading order, files. Paths are from the archive's root. */
internal class EpubPackage(
    val description: Description,
    val spine: List<String>,
    /** Pictures the app can draw: path → media type. */
    val images: Map<String, String>,
    val stylesheets: List<String>,
    val coverPath: String?,
    private val navPath: String?,
    private val ncxPath: String?,
) {
    /** From the EPUB 3 `nav`, else the EPUB 2 `ncx`; empty if there is none. */
    fun contents(archive: Archive): List<ContentsEntry> =
        navPath?.let { path -> archive.bytes(path)?.let { fromNav(path, readTree(it)) } }?.takeIf { it.isNotEmpty() }
            ?: ncxPath?.let { path -> archive.bytes(path)?.let { fromNcx(path, readTree(it)) } }.orEmpty()

    private fun fromNav(path: String, root: Element): List<ContentsEntry> {
        val navs = root.all("nav").toList()
        val nav = navs.firstOrNull { "toc" in it.attributes["type"].orEmpty().split(' ') } ?: navs.firstOrNull() ?: return emptyList()
        val result = mutableListOf<ContentsEntry>()
        fun walk(list: Element, depth: Int) {
            for (li in list.children.filter { it.name == "li" }) {
                val sub = li.child("ol")
                val link = li.children.firstOrNull { it.name == "a" } ?: li.children.filter { it.name != "ol" }.firstNotNullOfOrNull { it.all("a").firstOrNull() }
                // A part without a page of its own starts where its first chapter does.
                val target = (link ?: sub?.all("a")?.firstOrNull())?.attributes?.get("href")?.let { resolve(path, it) }
                val title = (link ?: li.child("span"))?.plain().orEmpty()
                if (target != null && title.isNotEmpty()) result += ContentsEntry(title, depth, target)
                sub?.let { walk(it, depth + 1) }
            }
        }
        nav.all("ol").firstOrNull()?.let { walk(it, 1) }
        return result
    }

    private fun fromNcx(path: String, root: Element): List<ContentsEntry> {
        val result = mutableListOf<ContentsEntry>()
        fun walk(parent: Element, depth: Int) {
            for (point in parent.children.filter { it.name == "navPoint" }) {
                val target = point.child("content")?.attributes?.get("src")?.let { resolve(path, it) }
                val title = point.child("navLabel")?.plain().orEmpty()
                if (target != null && title.isNotEmpty()) result += ContentsEntry(title, depth, target)
                walk(point, depth + 1)
            }
        }
        root.all("navMap").firstOrNull()?.let { walk(it, 1) }
        return result
    }

    companion object {
        private val DRAWABLE = setOf("image/jpeg", "image/jpg", "image/png", "image/gif", "image/webp", "image/bmp")

        fun read(archive: Archive): EpubPackage {
            val container = archive.bytes(CONTAINER) ?: throw BookParseException("Not an EPUB: no $CONTAINER")
            val path = readTree(container).all("rootfile").firstNotNullOfOrNull { it.attributes["full-path"] }
                ?: throw BookParseException("The EPUB names no package file")
            val root = readTree(archive.bytes(path) ?: throw BookParseException("The EPUB has no $path"))
            val items = root.all("item").filter { it.attributes["id"] != null && it.attributes["href"] != null }.toList()
            val paths = items.associate { it.attributes.getValue("id") to resolve(path, it.attributes.getValue("href")) }
            fun type(e: Element) = e.attributes["media-type"].orEmpty().lowercase()
            fun pathOf(e: Element) = paths[e.attributes["id"]]
            fun property(e: Element, name: String) = name in e.attributes["properties"].orEmpty().split(' ')

            val images = items.filter { type(it) in DRAWABLE }.mapNotNull { e -> pathOf(e)?.let { it to type(e) } }.toMap()
            val coverRef = root.all("meta").firstOrNull { it.attributes["name"] == "cover" }?.attributes?.get("content")
            val cover = items.firstOrNull { property(it, "cover-image") }?.let(::pathOf)
                ?: coverRef?.let { paths[it] ?: resolve(path, it) }
            val spine = root.all("spine").firstOrNull()
            return EpubPackage(
                description = describe(root),
                spine = spine?.children.orEmpty().filter { it.name == "itemref" }.mapNotNull { paths[it.attributes["idref"]] },
                images = images,
                stylesheets = items.filter { type(it) == "text/css" }.mapNotNull(::pathOf),
                coverPath = cover?.takeIf { it in images },
                navPath = items.firstOrNull { property(it, "nav") }?.let(::pathOf),
                ncxPath = (spine?.attributes?.get("toc")?.let { paths[it] })
                    ?: items.firstOrNull { type(it) == "application/x-dtbncx+xml" }?.let(::pathOf),
            )
        }

        private fun describe(root: Element): Description {
            val meta = root.all("metadata").firstOrNull() ?: return Description(title = "")
            val refining = meta.all("meta").filter { it.attributes["refines"] != null }.groupBy { it.attributes.getValue("refines").removePrefix("#") }
            fun refined(e: Element, property: String) =
                refining[e.attributes["id"]]?.firstOrNull { it.attributes["property"] == property }?.plain()
            fun values(name: String) = meta.all(name).map { it.plain() }.filter { it.isNotEmpty() }.toList()
            fun people(roles: Set<String?>) = (meta.all("creator") + meta.all("contributor"))
                .filter { e -> (e.attributes["role"] ?: refined(e, "role") ?: "aut".takeIf { e.name == "creator" }) in roles }
                .map { it.plain() }.filter { it.isNotEmpty() }.distinct().map(::author).toList()

            val authors = people(setOf("aut")).ifEmpty { meta.all("creator").map { it.plain() }.filter { it.isNotEmpty() }.map(::author).toList() }
            val titles = meta.all("title").filter { it.plain().isNotEmpty() }.toList()
            val calibreSeries = meta.all("meta").firstOrNull { it.attributes["name"] == "calibre:series" }?.attributes?.get("content")
            val collection = meta.all("meta").firstOrNull { it.attributes["property"] == "belongs-to-collection" }
            val series = when {
                !calibreSeries.isNullOrBlank() -> Sequence(
                    calibreSeries.trim(),
                    meta.all("meta").firstOrNull { it.attributes["name"] == "calibre:series_index" }?.attributes?.get("content")?.toDoubleOrNull()?.toInt(),
                )
                collection != null && collection.plain().isNotEmpty() && refined(collection, "collection-type").let { it == null || it == "series" } ->
                    Sequence(collection.plain(), refined(collection, "group-position")?.toDoubleOrNull()?.toInt())
                else -> null
            }
            return Description(
                title = (titles.firstOrNull { refined(it, "title-type") == "main" } ?: titles.firstOrNull())?.plain().orEmpty(),
                authors = authors,
                genres = values("subject"),
                language = values("language").firstOrNull(),
                annotation = values("description").firstOrNull()?.let(::annotation).orEmpty(),
                sequence = series,
                translators = people(setOf("trl")),
                publisher = values("publisher").firstOrNull(),
                publishYear = values("date").firstNotNullOfOrNull { YEAR.find(it)?.value },
            )
        }

        private val YEAR = Regex("\\d{4}")

        /** One string in the file; "Stevenson, Robert Louis" is turned to the order it is read in. */
        private fun author(name: String): Author {
            val parts = name.split(',').map { it.trim() }
            return if (parts.size == 2 && parts.all { it.isNotEmpty() }) Author(firstName = parts[1], lastName = parts[0]) else Author(lastName = name)
        }

        /** The description is often escaped HTML. */
        private fun annotation(text: String): List<Paragraph> =
            text.replace(Regex("(?i)</p>|<br\\s*/?>|</div>"), "\n").replace(Regex("<[^>]*>"), "")
                .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
                .lines().map { it.trim() }.filter { it.isNotEmpty() }.map { Paragraph(null, listOf(Text(it))) }
    }
}
