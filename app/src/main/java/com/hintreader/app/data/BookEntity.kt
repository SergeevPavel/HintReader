package com.hintreader.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A book in the library. Files live in app-private storage; paths are absolute. */
@Entity(tableName = "books", indices = [Index(value = ["fileHash"], unique = true)])
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** Display names joined with ", " (empty if unknown). */
    val authors: String,
    val seriesName: String?,
    val seriesNumber: Int?,
    /** The imported copy: `<filesDir>/books/<hash>.fb2`, `.fb2.zip` or `.epub`. */
    val filePath: String,
    /** Saved cover image, if the book has one. */
    val coverPath: String?,
    /** SHA-256 of the file content; identifies duplicates. */
    val fileHash: String,
    val fileSize: Long,
    val addedAt: Long,
    val lastOpenedAt: Long? = null,
    /** Reading position (see `BookPosition`): letters/digits before it; null = never saved. */
    val positionOffset: Int? = null,
    /** Letters/digits following the position, to re-anchor it (see `BookPosition`). */
    val positionContext: String? = null,
    /** How far the book has been read, 0..1; null = never opened. */
    val readingProgress: Float? = null,
    /** Genres as the file writes them, one per line (see `genresOf`); null = not read from the file yet. */
    val genres: String? = null,
    /** Number in Project Gutenberg of a book downloaded from there: the files change, the number does not. */
    val gutenbergId: Int? = null,
)
