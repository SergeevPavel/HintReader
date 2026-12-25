package com.hintreader.epub

import java.net.URLDecoder
import java.util.zip.ZipFile

internal const val CONTAINER = "META-INF/container.xml"

/** Files inside the book, by their path from the archive's root. */
internal class Archive(private val zip: ZipFile) {
    /** Real files name entries in another case than the links to them. */
    private val lowercase by lazy { zip.entries().asSequence().associateBy { it.name.lowercase() } }

    fun has(path: String) = entry(path) != null
    fun bytes(path: String): ByteArray? = entry(path)?.let { e -> zip.getInputStream(e).use { it.readBytes() } }
    fun text(path: String): String? = bytes(path)?.toString(Charsets.UTF_8)
    private fun entry(path: String) = zip.getEntry(path) ?: lowercase[path.lowercase()]
}

/** [href] as written in the file [base], as `path` or `path#fragment`; null for external addresses. */
internal fun resolve(base: String, href: String): String? {
    if (isExternal(href)) return null
    val fragment = href.substringAfter('#', "")
    val path = decode(href.substringBefore('#').substringBefore('?'))
    val full = if (path.isEmpty()) {
        base
    } else {
        val parts = ArrayDeque<String>()
        if (!path.startsWith("/")) parts += base.split('/').dropLast(1)
        for (part in path.split('/')) when (part) {
            "", "." -> Unit
            ".." -> parts.removeLastOrNull()
            else -> parts += part
        }
        parts.joinToString("/")
    }
    return if (fragment.isEmpty()) full else "$full#${decode(fragment)}"
}

internal fun isExternal(href: String) = SCHEME.containsMatchIn(href)

private val SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

private fun decode(s: String): String =
    if ('%' !in s) s else runCatching { URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }.getOrDefault(s)
