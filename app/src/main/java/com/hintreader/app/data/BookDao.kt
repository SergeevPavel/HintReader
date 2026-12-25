package com.hintreader.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    /** Last opened first, then most recently added. */
    @Query("SELECT * FROM books ORDER BY lastOpenedAt IS NULL, lastOpenedAt DESC, addedAt DESC, id DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    fun getById(id: Long): BookEntity?

    @Query("SELECT * FROM books WHERE fileHash = :hash")
    fun findByHash(hash: String): BookEntity?

    @Insert
    fun insert(book: BookEntity): Long

    @Query("DELETE FROM books WHERE id = :id")
    fun delete(id: Long)

    @Query("UPDATE books SET lastOpenedAt = :time WHERE id = :id")
    fun markOpened(id: Long, time: Long)

    @Query("SELECT * FROM books WHERE genres IS NULL")
    fun withoutGenres(): List<BookEntity>

    @Query("UPDATE books SET genres = :genres WHERE id = :id")
    fun setGenres(id: Long, genres: String)

    @Query("UPDATE books SET gutenbergId = :gutenbergId WHERE id = :id")
    fun setGutenbergId(id: Long, gutenbergId: Int)

    // Note: parameter names end up in generated Java, so no Java keywords (e.g. "char").
    @Query("UPDATE books SET positionOffset = :offset, positionContext = :context, readingProgress = :progress WHERE id = :id")
    fun savePosition(id: Long, offset: Int, context: String, progress: Float)
}
