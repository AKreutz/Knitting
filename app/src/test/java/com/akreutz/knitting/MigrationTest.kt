package com.akreutz.knitting

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.akreutz.knitting.data.KnittingDatabase
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.StepType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    /** The changes of each version after 19, to build the file a test starts from. */
    private val upgrades = listOf(
        listOf("ALTER TABLE steps ADD COLUMN description TEXT"),
        listOf(
            "ALTER TABLE steps ADD COLUMN trackInCm INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE steps ADD COLUMN targetMm INTEGER",
        ),
        listOf("ALTER TABLE steps ADD COLUMN shapingInterval INTEGER"),
    )

    private fun createDatabase(version: Int) {
        val file = context.getDatabasePath("knitting.db")
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            // The tables as version 19 created them.
            db.execSQL(
                "CREATE TABLE projects (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, " +
                    "description TEXT, status TEXT NOT NULL, startedAt INTEGER, completedAt INTEGER)",
            )
            db.execSQL(
                "CREATE TABLE steps (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, projectId INTEGER NOT NULL, " +
                    "name TEXT NOT NULL, type TEXT NOT NULL, color TEXT, targetRows INTEGER, stitchCount INTEGER, " +
                    "method TEXT, needleSize TEXT, shapingCount INTEGER, pattern TEXT, patternType TEXT, " +
                    "patternRows INTEGER, patternColumns INTEGER, patternRepeats INTEGER, patternCells TEXT, " +
                    "rowPattern TEXT, progress INTEGER NOT NULL, patternRow INTEGER NOT NULL, " +
                    "FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            )
            db.execSQL("CREATE INDEX index_steps_projectId ON steps (projectId)")
            db.execSQL("INSERT INTO projects VALUES (7, 'Scarf', 'Wool', 'InProgress', 1000, NULL)")
            db.execSQL(
                "INSERT INTO steps (id, projectId, name, type, patternType, patternRows, patternColumns, " +
                    "patternRepeats, patternCells, progress, patternRow) " +
                    "VALUES (3, 7, 'Cable', 'Pattern', 'Cables', 2, 2, 5, '0123', 4, 1)",
            )
            db.execSQL(
                "INSERT INTO steps (id, projectId, name, type, targetRows, progress, patternRow) " +
                    "VALUES (5, 7, 'Body', 'PlainRows', 20, 9, 0)",
            )
            upgrades.take(version - 19).flatten().forEach(db::execSQL)
            db.version = version
        }
    }

    /** Opening the database also makes Room check that the migrated tables match the entities. */
    private fun checkUpgradeFrom(version: Int) = runBlocking {
        createDatabase(version)
        val db = KnittingDatabase.build(context)
        try {
            val project = db.projectDao().observeAll().first().single()
            assertEquals("Scarf", project.name)
            assertEquals(ProjectStatus.InProgress, project.status)
            assertEquals(1000L, project.startedAt)
            val (cable, body) = db.projectDao().getSteps(7)
            assertEquals(StepType.Pattern, cable.type)
            assertEquals("0123", cable.patternCells)
            assertEquals(4 to 1, cable.progress to cable.patternRow)
            assertEquals(9, body.progress)
            assertFalse(body.trackInCm)
            assertNull(body.shapingInterval)
            assertEquals(listOf(3, 5), listOf(cable.position, body.position))
        } finally {
            db.close()
        }
    }

    @Test
    fun keepsDataFrom19() = checkUpgradeFrom(19)

    @Test
    fun keepsDataFrom20() = checkUpgradeFrom(20)

    @Test
    fun keepsDataFrom21() = checkUpgradeFrom(21)

    @Test
    fun keepsDataFrom22() = checkUpgradeFrom(22)
}
