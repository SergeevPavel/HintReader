package com.bookreader.fb2.model

/**
 * In-memory document model of a parsed FB2 book.
 *
 * The model is intentionally independent of Android so it can be unit-tested on the JVM
 * and reused by the layout engine.
 */
data class Fb2Book(
    val description: Description,
    /** First body is the main text; additional bodies (e.g. name="notes") hold footnotes/comments. */
    val bodies: List<Body>,
    /** Embedded binaries (images) keyed by their `id` attribute. */
    val binaries: Map<String, Binary>,
)

data class Description(
    val title: String,
    val authors: List<Author> = emptyList(),
    val genres: List<String> = emptyList(),
    val language: String? = null,
    val annotation: List<Block> = emptyList(),
    /** Binary id (without leading '#') of the cover image, if any. */
    val coverImageId: String? = null,
    val sequence: Sequence? = null,
)

data class Author(
    val firstName: String? = null,
    val middleName: String? = null,
    val lastName: String? = null,
    val nickname: String? = null,
) {
    val displayName: String
        get() = listOfNotNull(firstName, middleName, lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { nickname.orEmpty() }
}

data class Sequence(val name: String, val number: Int?)

data class Binary(val id: String, val contentType: String, val data: ByteArray) {
    override fun equals(other: Any?) = other is Binary && other.id == id
    override fun hashCode() = id.hashCode()
}

data class Body(
    val name: String?,
    val title: Title?,
    val epigraphs: List<Epigraph>,
    val sections: List<Section>,
)
