package com.akreutz.knitting

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.akreutz.knitting.data.KnittingDatabase
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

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
                // The step's Red is also the grid's fixed red; the grid's other fixed colors were added.
                val colors = dao.getColors(7)
                assertEquals(listOf("Red", "Yellow", "Green"), colors.map { it.name })
                assertEquals("${colors[0].id}", motif.colorIds)
                assertEquals(colors.joinToString(",") { "${it.id}" }, motif.patternColorIds)
                assertEquals(2 to 1, counters(motif.id))
            }
            assertEquals(9 to 0, counters(body.id))
            assertFalse(body.trackInCm)
            assertNull(body.shapingInterval)
            assertNull(body.shapingGaps)
            assertNull(body.stitchesAfter)
            assertEquals(listOf(3, 5, 8, 9), listOf(cable, body, colorwork, untyped).map { it.position })
        } finally {
            db.close()
        }
    }

    /** The steps of project 7 of a database of version 27 after upgrading it, with the project's colors. */
    private fun upgradedColors(vararg steps: OldStep): Pair<List<ProjectColor>, List<Step>> = runBlocking {
        val file = context.getDatabasePath("knitting.db")
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            // The tables as Room exported them for that version.
            val schema = JSONObject(File("schemas/com.akreutz.knitting.data.KnittingDatabase/27.json").readText())
            val entities = schema.getJSONObject("database").getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val indices = entity.optJSONArray("indices")
                val statements = listOf(entity.getString("createSql")) +
                    List(indices?.length() ?: 0) { indices!!.getJSONObject(it).getString("createSql") }
                statements.forEach { db.execSQL(it.replace("\${TABLE_NAME}", entity.getString("tableName"))) }
            }
            db.execSQL("INSERT INTO projects (id, name, status) VALUES (7, 'Scarf', 'InProgress')")
            db.execSQL("INSERT INTO parts (id, projectId, name, count, position) VALUES (2, 7, '', 1, 0)")
            steps.forEachIndexed { index, step ->
                val values = ContentValues().apply {
                    put("id", 20L + index); put("projectId", 7); put("partId", 2); put("name", "s$index")
                    put("type", "Pattern"); put("color", step.color); put("position", index)
                    put("patternRows", 1); put("patternColumns", step.cells?.length); put("patternRepeats", 1)
                    put("patternColors", step.cells); put("patternCustomColors", step.custom); put("patternGuides", "0,0,1,1")
                }
                db.insertOrThrow("steps", null, values)
                db.execSQL("INSERT INTO step_counters (stepId, copy, progress, patternRow) VALUES (${20 + index}, 0, ${index + 1}, 0)")
            }
            db.version = 27
        }
        val db = KnittingDatabase.build(context)
        try {
            val dao = db.projectDao()
            val migrated = dao.getSteps(7)
            assertEquals(steps.indices.map { it + 1 }, migrated.map { dao.getCounter(it.id, 0)?.progress })
            assertEquals(steps.map { "0,0,1,1" }, migrated.map { it.patternGuides })
            dao.getColors(7) to migrated
        } finally {
            db.close()
        }
    }

    private class OldStep(val color: String?, val cells: String? = null, val custom: String? = null)

    private fun List<ProjectColor>.ids(vararg names: String) = names.joinToString(",") { name -> "${single { it.name == name }.id}" }

    @Test
    fun colorsOfStepsAndGridsBecomeTheProjects() {
        val (colors, steps) = upgradedColors(
            OldStep(" Navy / Cream"),
            // Navy again, in another spelling, and a grid with an unused color, a named one and the fixed yellow and red.
            OldStep("navy,", cells = "05210", custom = "Unused\nTeal"),
            OldStep(null, cells = "4401", custom = "TEAL"),
            OldStep("Rot & Navy"),
        )
        // Names typed for steps, then those of the grids, then fixed colors; Rot has the fixed red's shade.
        assertEquals(listOf("Navy", "Cream", "Rot", "Teal", "Yellow"), colors.map { it.name })
        assertEquals(listOf(0, 1, 2, 3, 4), colors.map { it.position })
        assertEquals(listOf(colors.ids("Navy", "Cream"), colors.ids("Navy"), null, colors.ids("Rot", "Navy")), steps.map { it.colorIds })
        assertEquals("03210" to colors.ids("Rot", "Yellow", "Teal"), steps[1].patternColors to steps[1].patternColorIds)
        assertEquals("2201" to colors.ids("Rot", "Teal"), steps[2].patternColors to steps[2].patternColorIds)
        assertNull(steps[0].patternColorIds)
    }

    @Test
    fun aGridColorNamedLikeAFixedOneIsMergedWithIt() {
        val (colors, steps) = upgradedColors(OldStep("Red", cells = "1441", custom = "rot"), OldStep(null, cells = "22", custom = "gelb"))
        // Each name is kept, and the fixed red is the first of the two reds.
        assertEquals(listOf("Red", "rot", "Yellow"), colors.map { it.name })
        assertEquals("1221" to colors.ids("Red", "rot"), steps[0].patternColors to steps[0].patternColorIds)
        assertEquals("11" to colors.ids("Yellow"), steps[1].patternColors to steps[1].patternColorIds)
    }

    @Test
    @Config(qualifiers = "de")
    fun fixedColorsGetGermanNamesInTheGermanApp() {
        val (colors, _) = upgradedColors(OldStep(null, cells = "123"))
        assertEquals(listOf("Rot", "Gelb", "Grün"), colors.map { it.name })
    }

    @Test
    fun aDatabaseWithoutColorsGetsNone() {
        val (colors, steps) = upgradedColors(OldStep(null), OldStep(" / ", cells = "00"))
        assertEquals(emptyList<ProjectColor>(), colors)
        assertEquals(listOf(null, null), steps.map { it.colorIds })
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
