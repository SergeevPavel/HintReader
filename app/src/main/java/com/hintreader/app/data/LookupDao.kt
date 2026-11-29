package com.hintreader.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LookupDao {
    /** Newest first. */
    @Query("SELECT * FROM lookups ORDER BY lookedUpAt DESC, id DESC")
    fun observeAll(): Flow<List<LookupEntity>>

    @Query("SELECT COUNT(*) FROM lookups")
    fun observeCount(): Flow<Int>

    @Insert
    fun insert(lookup: LookupEntity): Long

    @Query("SELECT * FROM lookups WHERE id = :id")
    fun getById(id: Long): LookupEntity?

    @Query("UPDATE lookups SET aiAnswer = :answer, aiModel = :model WHERE id = :id")
    fun saveAiAnswer(id: Long, answer: String, model: String)

    @Query("DELETE FROM lookups WHERE id = :id")
    fun delete(id: Long)

    @Query("DELETE FROM lookups")
    fun deleteAll()
}
