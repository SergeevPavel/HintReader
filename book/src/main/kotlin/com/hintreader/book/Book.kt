package com.hintreader.book

/**
 * Document model of a parsed book, the same for every file format: a tree of what the text is
 * (section, title, quote, verse), not of how it looks.
 *
 * Independent of Android, so it can be unit-tested on the JVM and reused by the layout engine.
 */
data class Book(
    val description: Description,
    /** First body is the main text; [Body.isNotes] ones hold footnotes and comments. */
    val bodies: List<Body>,
    /** Images by the id that [Image.imageId] and [Description.coverImageId] refer to. */
    val images: Map<String, BookImage>,
) {
    /** The main text: the first body that is not a notes body. */
    val mainBody: Body? get() = bodies.firstOrNull { !it.isNotes } ?: bodies.firstOrNull()

    /** Bodies holding footnotes or comments. */
    val noteBodies: List<Body> get() = bodies.filter { it.isNotes && it !== mainBody }

    val coverImage: BookImage? get() = description.coverImageId?.let(images::get)
}

data class Description(
    val title: String,
    val authors: List<Author> = emptyList(),
    /** As written in the file: FB2 genre codes, EPUB subjects. */
    val genres: List<String> = emptyList(),
    val language: String? = null,
    val annotation: List<Block> = emptyList(),
    /** Key of the cover in [Book.images], if any. */
    val coverImageId: String? = null,
    val sequence: Sequence? = null,
    val translators: List<Author> = emptyList(),
    /** The edition the file was made from. */
    val publisher: String? = null,
    val publishYear: String? = null,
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

/**
 * An image of the book. [read] gives the encoded file (JPEG, PNG, ...), null if it cannot be
 * read; a parser may take it from the book file only then, so callers off the main thread only.
 */
class BookImage(val id: String, val contentType: String, private val load: () -> ByteArray?) {
    fun read(): ByteArray? = load()
}

data class Body(
    val isNotes: Boolean,
    val image: Image?,
    val title: Title?,
    val epigraphs: List<Epigraph>,
    val sections: List<Section>,
)
