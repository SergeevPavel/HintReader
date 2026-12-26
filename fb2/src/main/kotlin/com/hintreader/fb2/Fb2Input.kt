package com.hintreader.fb2

import com.hintreader.book.BookParseException
import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Detects zipped books (`.fb2.zip`) and exposes the contained FB2 document as a stream. */
object Fb2Input {

    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04) // "PK\u0003\u0004"

    /**
     * Returns a stream of FB2 XML. If [input] is a ZIP archive, the stream is positioned at the
     * first entry whose name ends with `.fb2` (streamed, no temp file); otherwise [input] itself.
     * The returned stream owns [input]: closing it closes [input].
     */
    fun unwrap(input: InputStream): InputStream {
        val stream = if (input.markSupported()) input else BufferedInputStream(input)
        stream.mark(ZIP_MAGIC.size)
        val head = ByteArray(ZIP_MAGIC.size)
        var read = 0
        while (read < head.size) {
            val n = stream.read(head, read, head.size - read)
            if (n < 0) break
            read += n
        }
        stream.reset()
        if (read < ZIP_MAGIC.size || !head.contentEquals(ZIP_MAGIC)) return stream

        val zip = ZipInputStream(stream)
        while (true) {
            val entry = zip.nextEntry ?: break
            if (!entry.isDirectory && entry.name.endsWith(".fb2", ignoreCase = true)) return zip
        }
        zip.close()
        throw BookParseException("The archive contains no .fb2 file")
    }
}
