package com.hintreader.book

import java.io.File

/** Reads the books of one file format into the shared model. Blocking. */
interface BookParser {
    /**
     * Images may be read from [file] later (see [BookImage]), so it must stay in place while the
     * book is used.
     * @throws BookParseException if the file is not a readable book of this format.
     */
    fun parse(file: File, options: ParseOptions = ParseOptions()): Book
}

data class ParseOptions(
    /** false = the description only, without [Book.bodies] (fast path for import and details). */
    val readText: Boolean = true,
    val images: ImagePolicy = ImagePolicy.All,
)

enum class ImagePolicy { All, CoverOnly, None }

open class BookParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** The book is encrypted (DRM): it can be read only by the seller's own app. */
class ProtectedBookException : BookParseException("The book is protected (DRM)")
