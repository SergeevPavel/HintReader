package com.hintreader.app.library

import com.hintreader.book.Book
import com.hintreader.book.BookParser
import com.hintreader.book.ParseOptions
import com.hintreader.epub.EpubParser
import com.hintreader.fb2.PullFb2Parser
import java.io.File

/** The parser for the library's books: with [extensionOf], the only place that knows the file formats. */
fun bookParser(): BookParser = object : BookParser {
    private val fb2 = PullFb2Parser()
    private val epub = EpubParser()

    // By content: names given by other apps are unreliable.
    override fun parse(file: File, options: ParseOptions): Book =
        (if (EpubParser.accepts(file)) epub else fb2).parse(file, options)
}

/** Extension of the stored copy of [file], a book that has been parsed. */
fun extensionOf(file: File): String = when {
    EpubParser.accepts(file) -> "epub"
    isZip(file) -> "fb2.zip"
    else -> "fb2"
}

private fun isZip(file: File): Boolean = file.inputStream().use { input ->
    val head = ByteArray(4)
    input.read(head) == 4 && head[0] == 0x50.toByte() && head[1] == 0x4B.toByte() &&
        head[2] == 0x03.toByte() && head[3] == 0x04.toByte()
}
