package com.hintreader.fb2

import com.hintreader.fb2.model.Fb2Book
import java.io.InputStream

/** Parses an FB2 (FictionBook 2.x) document, plain or zipped (`.fb2.zip`), into an [Fb2Book]. */
interface Fb2Parser {
    /** @throws Fb2ParseException if the input is not a readable FictionBook. */
    fun parse(input: InputStream, options: Fb2ParseOptions = Fb2ParseOptions()): Fb2Book
}

data class Fb2ParseOptions(
    /** false = skip all `<body>` elements (fast path for importing metadata only). */
    val readBodies: Boolean = true,
    val binaries: BinaryPolicy = BinaryPolicy.All,
)

enum class BinaryPolicy {
    /** Decode every `<binary>`. */
    All,
    /** Decode only the cover image referenced from `<coverpage>`. */
    CoverOnly,
    /** Decode none. */
    None,
}

class Fb2ParseException(message: String, cause: Throwable? = null) : Exception(message, cause)
