package com.hintreader.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One look-up of a word while reading (B-42): every look-up is a row, so every sentence a word
 * was met in is kept. The book's title and author are copied: the row outlives the book.
 */
@Entity(
    tableName = "lookups",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["bookId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("bookId"), Index("lookedUpAt")],
)
data class LookupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Epoch millis. */
    val lookedUpAt: Long,
    /** The word as pressed (*gave*). */
    val word: String,
    /** Headwords shown, best first, one per line (*give*); empty when nothing was found. */
    val headwords: String,
    /** Short translation of the first article, for the list; null when none. */
    val translation: String?,
    /** The sentence the word was read in, and the word's range in it (end exclusive). */
    val sentence: String,
    val wordStart: Int,
    val wordEnd: Int,
    /** Null once the book is deleted from the library. */
    val bookId: Long?,
    val bookTitle: String,
    val bookAuthors: String,
    /** The word's place in the book (see `BookPosition`), for a later jump back. */
    val positionOffset: Int?,
    val positionContext: String?,
    /** An AI explanation of the word in its sentence, and the model that gave it. */
    val aiAnswer: String? = null,
    val aiModel: String? = null,
) {
    val headwordList: List<String> get() = headwords.split('\n').filter { it.isNotEmpty() }
}
