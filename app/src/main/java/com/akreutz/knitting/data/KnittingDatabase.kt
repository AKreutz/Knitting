package com.akreutz.knitting.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.RoomDatabase.JournalMode
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Project::class, Part::class, Step::class, StepProgress::class, ProjectColor::class], version = 30, exportSchema = true)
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

        /**
         * Splits projects into parts: every project gets one part without a name that holds all its steps. The counters
         * move from the steps to a table of their own, as a part knitted several times has them once per copy; the
         * existing ones become those of the first copy. The steps table is rebuilt like in [MIGRATION_23_24].
         */
        private val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN activePartId INTEGER")
                db.execSQL("ALTER TABLE projects ADD COLUMN activeCopy INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE parts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, projectId INTEGER NOT NULL, " +
                        "name TEXT NOT NULL, count INTEGER NOT NULL DEFAULT 1, position INTEGER NOT NULL DEFAULT 0, " +
                        "FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL("CREATE INDEX index_parts_projectId ON parts (projectId)")
                db.execSQL("INSERT INTO parts (projectId, name, count, position) SELECT id, '', 1, 0 FROM projects")

                // Kept aside while the steps table is rebuilt; a step never counted needs no row.
                db.execSQL(
                    "CREATE TEMP TABLE old_counters AS SELECT id AS stepId, progress, patternRow FROM steps " +
                        "WHERE progress != 0 OR patternRow != 0",
                )
                val kept = "id, projectId, name, type, color, targetRows, stitchCount, method, needleSize, " +
                    "shapingCount, pattern, shapingInterval, patternRows, patternColumns, patternRepeats, " +
                    "patternStitches, patternColors, patternCustomColors, rowPattern, description, trackInCm, targetMm, " +
                    "position"
                db.execSQL(
                    "CREATE TABLE steps_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "projectId INTEGER NOT NULL, partId INTEGER NOT NULL, name TEXT NOT NULL, type TEXT NOT NULL, " +
                        "color TEXT, targetRows INTEGER, stitchCount INTEGER, method TEXT, needleSize TEXT, " +
                        "shapingCount INTEGER, pattern TEXT, shapingInterval INTEGER, patternRows INTEGER, " +
                        "patternColumns INTEGER, patternRepeats INTEGER, patternStitches TEXT, patternColors TEXT, " +
                        "patternCustomColors TEXT, rowPattern TEXT, description TEXT, " +
                        "trackInCm INTEGER NOT NULL DEFAULT 0, targetMm INTEGER, position INTEGER NOT NULL DEFAULT 0, " +
                        "FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(partId) REFERENCES parts(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "INSERT INTO steps_new ($kept, partId) SELECT $kept, " +
                        "(SELECT parts.id FROM parts WHERE parts.projectId = steps.projectId) FROM steps",
                )
                db.execSQL("DROP TABLE steps")
                db.execSQL("ALTER TABLE steps_new RENAME TO steps")
                db.execSQL("CREATE INDEX index_steps_projectId ON steps (projectId)")
                db.execSQL("CREATE INDEX index_steps_partId ON steps (partId)")

                db.execSQL(
                    "CREATE TABLE step_counters (stepId INTEGER NOT NULL, copy INTEGER NOT NULL, " +
                        "progress INTEGER NOT NULL, patternRow INTEGER NOT NULL, PRIMARY KEY(stepId, copy), " +
                        "FOREIGN KEY(stepId) REFERENCES steps(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "INSERT INTO step_counters (stepId, copy, progress, patternRow) " +
                        "SELECT stepId, 0, progress, patternRow FROM old_counters",
                )
                db.execSQL("DROP TABLE old_counters")
            }
        }

        /** Adds the guide lines drawn over a pattern grid. */
        private val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE steps ADD COLUMN patternGuides TEXT")
            }
        }

        /** Adds the stitches between increases and decreases. */
        private val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE steps ADD COLUMN shapingGaps TEXT")
            }
        }

        /** Adds the stitches a step ends with, where the user enters them. */
        private val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE steps ADD COLUMN stitchesAfter INTEGER")
            }
        }

        /** The language the app is shown in: the one picked in the app, or else the phone's. */
        private fun appLanguage(context: Context): String? =
            (AppCompatDelegate.getApplicationLocales()[0] ?: context.resources.configuration.locales[0])?.language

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
                    MIGRATION_25_26, MIGRATION_26_27, ColorMigration(german = appLanguage(context) == "de"),
                    MIGRATION_28_29, MIGRATION_29_30,
                )
                // Auto Backup copies only knitting.db, so keep all data in that one file (no WAL).
                .setJournalMode(JournalMode.TRUNCATE)
                .build()
    }
}
