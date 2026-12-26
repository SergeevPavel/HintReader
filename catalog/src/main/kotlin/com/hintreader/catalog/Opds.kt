package com.hintreader.catalog

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.SAXException
import java.io.InputStream
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** Reads the OPDS feed of Project Gutenberg (Atom with a few habits of the site). */
internal object Opds {

    fun page(input: InputStream): CatalogPage {
        val feed = parse(input)
        val books = feed.children("entry").mapNotNull { entry ->
            // Other entries: "No records found.", links to Wikipedia.
            val id = BOOK_ID.find(entry.text("id"))?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
            val title = title(entry.child("title")?.textContent.orEmpty())
            if (isForeign(title)) return@mapNotNull null
            CatalogBook(id, title, authors = entry.text("content").takeUnless { DOWNLOADS.matches(it) }.orEmpty())
        }
        val next = feed.children("link").firstOrNull { it.getAttribute("rel") == "next" }?.getAttribute("href")
        return CatalogPage(books.distinctBy { it.id }, next?.ifEmpty { null })
    }

    /** The feed of one book has an entry for each edition: with and without pictures. */
    fun details(input: InputStream, bookId: Int): CatalogDetails {
        val feed = parse(input)
        // "The Count of Monte Cristo by Alexandre Dumas and Auguste Maquet": here the main author is the first.
        val heading = feed.text("title")
        val editions = feed.children("entry").filter { it.child("content") != null }
        val entry = editions.firstOrNull() ?: throw CatalogException(CatalogError.BadAnswer, "No book $bookId")
        val links = entry.links()
        val authorIds = links.mapNotNull { link ->
            val id = AUTHOR_ID.find(link.getAttribute("href"))?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
            link.linkTitle("By ") to id
        }.toMap()
        // "Summary: …", "Reading Level: …": a paragraph each.
        val facts = entry.child("content")?.descendants("p").orEmpty().associate { p ->
            val text = spaces(p.textContent)
            text.substringBefore(':') to text.substringAfter(':', "").trim()
        }
        return CatalogDetails(
            id = bookId,
            title = title(entry.child("title")?.textContent.orEmpty()),
            authors = entry.children("author").map { it.text("name") }
                .sortedBy { name -> heading.lastIndexOf(name.substringBefore(',')).let { if (it < 0) Int.MAX_VALUE else it } }
                .map { CatalogAuthor(displayName(it), authorIds[it]) },
            summary = facts["Summary"]?.ifEmpty { null },
            readingLevel = facts["Reading Level"]?.let(::readingLevel),
            categories = links.filter { it.getAttribute("rel") == "related" && it.getAttribute("title").startsWith(CATEGORY) }.map { it.linkTitle(CATEGORY) },
            subjects = entry.children("category").filter { it.getAttribute("scheme").endsWith("/LCSH") }.map { it.getAttribute("term") },
            epub = editions.flatMap { it.links() }.filter { it.isEpub() }
                .minByOrNull { link -> EDITIONS.indexOfFirst { link.getAttribute("href").endsWith(it) }.let { if (it < 0) EDITIONS.size else it } }
                ?.let { CatalogFile(it.getAttribute("href"), it.getAttribute("length").toLongOrNull() ?: 0) },
        )
    }

    /** "Reading ease score: 86.2 (6th grade). Easy to read." */
    private fun readingLevel(text: String): ReadingLevel? = READING_LEVEL.find(text)?.destructured?.let { (score, grade, words) ->
        ReadingLevel(score.toFloatOrNull() ?: return null, grade.trim(), words.trim().trimEnd('.'))
    }

    /** "Wells, H. G. (Herbert George)" → "H. G. Wells"; titles ("graf", "Sir") are left out. */
    internal fun displayName(name: String): String {
        val parts = name.replace(PARENTHESES, "").split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return if (parts.size < 2) parts.firstOrNull().orEmpty() else "${parts[1]} ${parts[0]}"
    }

    /** Without the subtitle that follows on a line of its own. */
    private fun title(raw: String): String = spaces(raw.trim().lineSequence().first()).replace(" : ", ": ").replace(" ; ", "; ")

    /** The lists mark books in other languages: "Madame Bovary (French)". */
    private fun isForeign(title: String): Boolean = LAST_PARENTHESES.find(title)?.groupValues?.get(1) in LANGUAGES

    private val LANGUAGES: Set<String> by lazy {
        Locale.getISOLanguages().mapTo(hashSetOf()) { Locale.forLanguageTag(it).getDisplayLanguage(Locale.ENGLISH) } - "English"
    }

    private fun parse(input: InputStream): Element = try {
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(input).documentElement
    } catch (e: SAXException) {
        throw CatalogException(CatalogError.BadAnswer, "Not a catalog page: ${e.message}", e)
    }

    private fun Element.children(name: String): List<Element> =
        generateSequence(firstChild) { it.nextSibling }.filterIsInstance<Element>().filter { it.simpleName() == name }.toList()

    private fun Element.child(name: String): Element? = children(name).firstOrNull()

    private fun Element.descendants(name: String): List<Element> =
        generateSequence(firstChild) { it.nextSibling }.filterIsInstance<Element>().flatMap { (if (it.simpleName() == name) listOf(it) else emptyList()) + it.descendants(name) }.toList()

    private fun Element.text(name: String): String = spaces(child(name)?.textContent.orEmpty())

    private fun Element.links() = children("link")

    private fun Element.isEpub() = getAttribute("type") == "application/epub+zip"

    /** Link titles end in "…". */
    private fun Element.linkTitle(prefix: String) = getAttribute("title").removePrefix(prefix).removeSuffix("…").trim()

    private fun Node.simpleName(): String = localName ?: nodeName

    private fun spaces(text: String) = text.trim().replace(SPACES, " ")

    private const val CATEGORY = "In Category: "

    /** Best first. */
    private val EDITIONS = listOf(".epub3.images", ".epub.images", ".epub.noimages")
    private val BOOK_ID = Regex("/ebooks/(\\d+)\\.opds$")
    private val AUTHOR_ID = Regex("/ebooks/author/(\\d+)\\.opds$")

    /** Stands in place of the author of a book that has none. */
    private val DOWNLOADS = Regex("\\d+ downloads?")
    private val READING_LEVEL = Regex("score: ([\\d.]+) \\(([^)]*)\\)\\.?(.*)")
    private val PARENTHESES = Regex("\\([^)]*\\)")
    private val LAST_PARENTHESES = Regex("\\(([^()]+)\\)$")
    private val SPACES = Regex("\\s+")
}
