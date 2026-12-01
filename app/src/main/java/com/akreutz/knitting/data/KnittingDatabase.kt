package com.akreutz.knitting.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.RoomDatabase.JournalMode
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Project::class, Step::class], version = 25, exportSchema = true)
abstract class KnittingDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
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

        /**
         * Replaces the pattern type and the cells, which meant stitches or colors depending on it, with one column for
         * the stitches and one for the colors. SQLite on older Android versions can't drop columns, so the table is
         * rebuilt.
         */
        private val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val kept = "id, projectId, name, type, color, targetRows, stitchCount, method, needleSize, " +
                    "shapingCount, pattern, shapingInterval, patternRows, patternColumns, patternRepeats, rowPattern, " +
                    "description, trackInCm, targetMm, progress, patternRow, position"
                db.execSQL(
                    "CREATE TABLE steps_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "projectId INTEGER NOT NULL, name TEXT NOT NULL, type TEXT NOT NULL, color TEXT, " +
                        "targetRows INTEGER, stitchCount INTEGER, method TEXT, needleSize TEXT, " +
                        "shapingCount INTEGER, pattern TEXT, shapingInterval INTEGER, patternRows INTEGER, " +
                        "patternColumns INTEGER, patternRepeats INTEGER, patternStitches TEXT, patternColors TEXT, " +
                        "rowPattern TEXT, description TEXT, trackInCm INTEGER NOT NULL DEFAULT 0, targetMm INTEGER, " +
                        "progress INTEGER NOT NULL, patternRow INTEGER NOT NULL, position INTEGER NOT NULL DEFAULT 0, " +
                        "FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                // Cells without a type were shown as colors.
                db.execSQL(
                    "INSERT INTO steps_new ($kept, patternStitches, patternColors) SELECT $kept, " +
                        "CASE WHEN patternType = 'Cables' THEN patternCells END, " +
                        "CASE WHEN patternType = 'Cables' THEN NULL ELSE patternCells END FROM steps",
                )
                db.execSQL("DROP TABLE steps")
                db.execSQL("ALTER TABLE steps_new RENAME TO steps")
                db.execSQL("CREATE INDEX index_steps_projectId ON steps (projectId)")
            }
        }

        /** Adds the colors the user added to a pattern grid. */
        private val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE steps ADD COLUMN patternCustomColors TEXT")
            }
        }

        /** Opens the database; [DataContainer] holds the one the app uses. */
        internal fun build(context: Context): KnittingDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                KnittingDatabase::class.java,
                "knitting.db",
            )
                // Only versions before 19 are wiped; from 19 on, schema changes need a migration.
                .fallbackToDestructiveMigrationFrom(true, *IntArray(18) { it + 1 })
                .addMigrations(
                    MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25,
                )
                // Auto Backup copies only knitting.db, so keep all data in that one file (no WAL).
                .setJournalMode(JournalMode.TRUNCATE)
                .build()
    }
}
