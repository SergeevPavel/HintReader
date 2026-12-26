package com.hintreader.catalog

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLEncoder

/**
 * Project Gutenberg through its OPDS feed, the interface it offers to reading apps.
 *
 * Its terms: an app names itself with a contact address ([userAgent]) and asks for no more than
 * a person with a browser would. So one call here is one request, and nothing is loaded ahead.
 */
class GutenbergCatalog(private val userAgent: String, private val site: String = "https://www.gutenberg.org") : Catalog {

    override fun popular() = page("/ebooks/search.opds/?query=$ENGLISH&sort_order=downloads")

    override fun search(query: String) =
        page("/ebooks/search.opds/?query=" + URLEncoder.encode("${query.trim()} $ENGLISH", "UTF-8"))

    // No language filter here: books in other languages are told by their titles (see [Opds.page]).
    override fun byAuthor(authorId: Int) = page("/ebooks/author/$authorId.opds?sort_order=downloads")

    override fun byCategory(categoryId: Int) = page("/ebooks/bookshelf/$categoryId.opds?sort_order=downloads")

    override fun page(next: String): CatalogPage = read(next, Opds::page)

    override fun details(bookId: Int): CatalogDetails = read("/ebooks/$bookId.opds") { Opds.details(it, bookId) }

    override fun cover(bookId: Int, target: File): Boolean = try {
        request("/cache/epub/$bookId/pg$bookId.cover.medium.jpg") { save(it, target) {} }
        true
    } catch (e: HttpStatusException) {
        if (e.status == HttpURLConnection.HTTP_NOT_FOUND) false else throw e.toCatalogException()
    }

    override fun download(file: CatalogFile, target: File, onProgress: (Long) -> Unit) = try {
        request(file.url) { save(it, target, onProgress) }
    } catch (e: HttpStatusException) {
        throw e.toCatalogException()
    }

    private fun <T> read(address: String, parse: (InputStream) -> T): T = try {
        request(address) { parse(it.inputStream) }
    } catch (e: HttpStatusException) {
        throw e.toCatalogException()
    }

    /** [address]: a full one, or a path on the site. */
    private fun <T> request(address: String, use: (HttpURLConnection) -> T): T {
        val url = try {
            URI(site).resolve(address)
        } catch (e: IllegalArgumentException) {
            throw CatalogException(CatalogError.BadAnswer, "Not an address: $address", e)
        }
        // Addresses come from the answers: they must not lead to another site.
        if (url.host == null || !isSameSite(url.host)) throw CatalogException(CatalogError.BadAnswer, "Unexpected address: $url")
        val connection = url.toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", userAgent)
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw HttpStatusException(status, url)
            return use(connection)
        } catch (e: HttpStatusException) {
            throw e
        } catch (e: CatalogException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw CatalogException(CatalogError.Timeout, "No answer from $url", e)
        } catch (e: IOException) {
            throw CatalogException(CatalogError.Network, "$url: ${e.message}", e)
        } finally {
            connection.disconnect()
        }
    }

    private fun isSameSite(host: String): Boolean {
        val own = URI(site).host.removePrefix("www.")
        return host == own || host.endsWith(".$own")
    }

    private fun save(connection: HttpURLConnection, target: File, onProgress: (Long) -> Unit) {
        val expected = connection.getHeaderField("Content-Length")?.toLongOrNull()
        val input = connection.inputStream
        val output = storing { target.outputStream() }
        var written = 0L
        output.use {
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                storing { output.write(buffer, 0, count) }
                written += count
                onProgress(written)
            }
        }
        if (expected != null && written != expected) throw CatalogException(CatalogError.BadAnswer, "$written of $expected bytes from ${connection.url}")
    }

    private fun <T> storing(write: () -> T): T = try {
        write()
    } catch (e: IOException) {
        throw CatalogException(CatalogError.Storage, "Cannot write the file: ${e.message}", e)
    }

    private class HttpStatusException(val status: Int, val url: URI) : IOException("HTTP $status from $url") {
        fun toCatalogException() = CatalogException(CatalogError.Site, message!!, this)
    }

    private companion object {
        /** The site's own way to ask for books in English. */
        const val ENGLISH = "l.en"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
    }
}
