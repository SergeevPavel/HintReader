package com.hintreader.app.data

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BookEntity::class, LookupEntity::class],
    version = 7,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 3, to = 4, spec = AppDatabase.DropBlockPositions::class),
        // v5: the lookup history.
        AutoMigration(from = 4, to = 5),
        // v6: genres; null in the books already there, read from their files later.
        AutoMigration(from = 5, to = 6),
        // v7: gutenbergId; null in the books already there.
        AutoMigration(from = 6, to = 7),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun books(): BookDao
    abstract fun lookups(): LookupDao

    /** v4: the v2 reading position (block index and char), unused since v3, is dropped. */
    @DeleteColumn(tableName = "books", columnName = "positionBlock")
    @DeleteColumn(tableName = "books", columnName = "positionChar")
    class DropBlockPositions : AutoMigrationSpec

    companion object {
        /** v2: reading position columns. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN positionBlock INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE books ADD COLUMN positionChar INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3: stable reading positions; the v2 columns are no longer read. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN positionOffset INTEGER")
                db.execSQL("ALTER TABLE books ADD COLUMN positionContext TEXT")
                db.execSQL("ALTER TABLE books ADD COLUMN readingProgress REAL")
            }
        }

        /**
         * The release app (the PM's library) must survive updates: every schema change needs a
         * migration here or in `autoMigrations` (docs/RELEASE.md). The development app (debuggable, "HintReader Dev")
         * may drop its database when a migration is missing: its library holds only test books.
         */
        fun create(context: Context): AppDatabase {
            val builder = Room.databaseBuilder(context, AppDatabase::class.java, "library.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                // Covers downgrades too (an older dev build after a newer one). Do not add
                // fallbackToDestructiveMigrationOnDowngrade: it turns "migration required" back on.
                builder.fallbackToDestructiveMigration(dropAllTables = true)
            }
            return builder.build()
        }
    }
}
