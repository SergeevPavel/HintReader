package com.hintreader.app.data

import androidx.room.ColumnInfo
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
    /** The imported copy: `<filesDir>/books/<hash>.fb2` or `.fb2.zip`. */
    val filePath: String,
    /** Saved cover image, if the book has one. */
    val coverPath: String?,
    /** SHA-256 of the file content; identifies duplicates. */
    val fileHash: String,
    val fileSize: Long,
    val addedAt: Long,
    val lastOpenedAt: Long? = null,
    /**
     * Legacy (v2) reading position: block index in the styled book and char offset in it. Shifts
     * when styling changes; read only while [positionOffset] is null, i.e. until the book is
     * opened once after the update to v3.
     */
    @ColumnInfo(defaultValue = "0") val positionBlock: Int = 0,
    @ColumnInfo(defaultValue = "0") val positionChar: Int = 0,
    /** Reading position (see `BookPosition`): letters/digits before it; null = never saved in v3. */
    val positionOffset: Int? = null,
    /** Letters/digits following the position, to re-anchor it (see `BookPosition`). */
    val positionContext: String? = null,
    /** How far the book has been read, 0..1; null = never opened since v3. */
    val readingProgress: Float? = null,
)
