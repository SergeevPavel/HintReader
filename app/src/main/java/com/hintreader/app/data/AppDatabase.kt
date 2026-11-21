package com.hintreader.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [BookEntity::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun books(): BookDao

    companion object {
        /** v2: reading position columns. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN positionBlock INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE books ADD COLUMN positionChar INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3: stable reading positions (B-2); the v2 columns stay for books not yet reopened. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN positionOffset INTEGER")
                db.execSQL("ALTER TABLE books ADD COLUMN positionContext TEXT")
                db.execSQL("ALTER TABLE books ADD COLUMN readingProgress REAL")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "library.db")
                // Since M1 users' libraries must survive updates: every schema change needs a
                // migration here (no destructive fallback).
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
