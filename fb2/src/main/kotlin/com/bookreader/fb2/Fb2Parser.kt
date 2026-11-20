package com.bookreader.fb2

import com.bookreader.fb2.model.Fb2Book
import java.io.InputStream

/** Parses an FB2 (FictionBook 2.x) XML stream into an [Fb2Book]. */
interface Fb2Parser {
    /** @throws Fb2ParseException if the document is not a valid FictionBook. */
    fun parse(input: InputStream): Fb2Book
}

class Fb2ParseException(message: String, cause: Throwable? = null) : Exception(message, cause)
