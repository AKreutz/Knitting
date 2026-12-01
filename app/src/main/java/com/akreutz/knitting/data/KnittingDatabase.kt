package com.akreutz.knitting.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.RoomDatabase.JournalMode
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Project::class, Step::class], version = 23, exportSchema = true)
abstract class KnittingDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var instance: KnittingDatabase? = null

        /** Adds the free-text description used by Special steps. */
        private val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE steps ADD COLUMN description TEXT")
            }
        }

        /** Adds centimeter tracking for plain rows and pattern steps. */
        private val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE steps ADD COLUMN trackInCm INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE steps ADD COLUMN targetMm INTEGER")
            }
        }

        /** Adds the round interval of increases and decreases. */
        private val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE steps ADD COLUMN shapingInterval INTEGER")
            }
        }

        /** Adds the step order; existing steps keep their creation order. */
        private val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE steps ADD COLUMN position INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE steps SET position = id")
            }
        }

        fun get(context: Context): KnittingDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }

        internal fun build(context: Context): KnittingDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                KnittingDatabase::class.java,
                "knitting.db",
            )
                // Only versions before 19 are wiped; from 19 on, schema changes need a migration.
                .fallbackToDestructiveMigrationFrom(true, *IntArray(18) { it + 1 })
                .addMigrations(MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23)
                // Auto Backup copies only knitting.db, so keep all data in that one file (no WAL).
                .setJournalMode(JournalMode.TRUNCATE)
                .build()
    }
}
