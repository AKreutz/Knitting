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
        listOf(
            "ALTER TABLE steps ADD COLUMN position INTEGER NOT NULL DEFAULT 0",
            "UPDATE steps SET position = id",
        ),
        listOf(
            "CREATE TABLE steps_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, projectId INTEGER NOT NULL, " +
                "name TEXT NOT NULL, type TEXT NOT NULL, color TEXT, targetRows INTEGER, stitchCount INTEGER, " +
                "method TEXT, needleSize TEXT, shapingCount INTEGER, pattern TEXT, shapingInterval INTEGER, " +
                "patternRows INTEGER, patternColumns INTEGER, patternRepeats INTEGER, patternStitches TEXT, " +
                "patternColors TEXT, rowPattern TEXT, description TEXT, trackInCm INTEGER NOT NULL DEFAULT 0, " +
                "targetMm INTEGER, progress INTEGER NOT NULL, patternRow INTEGER NOT NULL, " +
                "position INTEGER NOT NULL DEFAULT 0, " +
                "FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "INSERT INTO steps_new SELECT id, projectId, name, type, color, targetRows, stitchCount, method, " +
                "needleSize, shapingCount, pattern, shapingInterval, patternRows, patternColumns, patternRepeats, " +
                "CASE WHEN patternType = 'Cables' THEN patternCells END, " +
                "CASE WHEN patternType = 'Cables' THEN NULL ELSE patternCells END, " +
                "rowPattern, description, trackInCm, targetMm, progress, patternRow, position FROM steps",
            "DROP TABLE steps",
            "ALTER TABLE steps_new RENAME TO steps",
            "CREATE INDEX index_steps_projectId ON steps (projectId)",
        ),
        listOf("ALTER TABLE steps ADD COLUMN patternCustomColors TEXT"),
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
            // Colorwork, and a pattern without a type, which was shown as colorwork.
            for ((id, type) in listOf(8 to "'Colorwork'", 9 to "NULL")) {
                db.execSQL(
                    "INSERT INTO steps (id, projectId, name, type, color, patternType, patternRows, patternColumns, " +
                        "patternRepeats, patternCells, progress, patternRow) " +
                        "VALUES ($id, 7, 'Motif', 'Pattern', 'Red', $type, 2, 2, 6, '3210', 2, 1)",
                )
            }
            upgrades.take(version - 19).flatten().forEach(db::execSQL)
            db.version = version
        }
    }

    /** Opening the database also makes Room check that the migrated tables match the entities. */
    private fun checkUpgradeFrom(version: Int) = runBlocking {
        createDatabase(version)
        val db = KnittingDatabase.build(context)
        try {
            val dao = db.projectDao()
            val project = dao.observeAll().first().single()
            assertEquals("Scarf", project.name)
            assertEquals(ProjectStatus.InProgress, project.status)
            assertEquals(1000L, project.startedAt)
            assertNull(project.activePartId)
            // The whole project became one part without a name, knitted once, and the counters those of its only copy.
            val part = dao.getParts(7).single()
            assertEquals(Triple("", 1, 0), Triple(part.name, part.count, part.position))
            suspend fun counters(id: Long) = dao.getCounter(id, 0)?.let { it.progress to it.patternRow } ?: (0 to 0)
            val steps = dao.getSteps(7)
            assertEquals(listOf(part.id), steps.map { it.partId }.distinct())
            val (cable, body, colorwork, untyped) = steps
            assertEquals(StepType.Pattern, cable.type)
            assertEquals("0123" to null, cable.patternStitches to cable.patternColors)
            assertEquals(4 to 1, counters(cable.id))
            assertEquals(Triple(2, 2, 5), Triple(cable.patternRows, cable.patternColumns, cable.patternRepeats))
            for (motif in listOf(colorwork, untyped)) {
                assertEquals(null to "3210", motif.patternStitches to motif.patternColors)
                assertEquals("Red", motif.color)
                assertEquals(2 to 1, counters(motif.id))
            }
            assertEquals(9 to 0, counters(body.id))
            assertFalse(body.trackInCm)
            assertNull(body.shapingInterval)
            assertEquals(listOf(3, 5, 8, 9), listOf(cable, body, colorwork, untyped).map { it.position })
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

    @Test
    fun keepsDataFrom23() = checkUpgradeFrom(23)

    @Test
    fun keepsDataFrom24() = checkUpgradeFrom(24)

    @Test
    fun keepsDataFrom25() = checkUpgradeFrom(25)
}
