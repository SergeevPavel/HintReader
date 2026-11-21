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
    /** Reading position: block index in the styled book and char offset in it (see Anchor). */
    @ColumnInfo(defaultValue = "0") val positionBlock: Int = 0,
    @ColumnInfo(defaultValue = "0") val positionChar: Int = 0,
)
