package com.akreutz.knitting.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** A color every grid had before version 28: the names that have its shade, and the English and German one to add. */
private class FixedColor(val names: Set<String>, val english: String, val german: String)

private val FixedColors = listOf(
    FixedColor(setOf("red", "rot"), "Red", "Rot"),
    FixedColor(setOf("yellow", "gelb"), "Yellow", "Gelb"),
    FixedColor(setOf("green", "grün"), "Green", "Grün"),
)

/**
 * Gives every project its own list of colors, which its steps and grids refer to by id. The list is made from the color
 * texts of its steps, which could name several, then from the colors its grids use: the ones added to a grid by name, and
 * the three fixed ones every grid had, for which a color of the same shade serves or else one is added, named in German if
 * [german]. The steps table is then rebuilt without the old columns, as older versions of SQLite can't drop them.
 */
internal class ColorMigration(private val german: Boolean) : Migration(27, 28) {
    private class OldStep(val id: Long, val color: String?, val cells: String?, val customColors: List<String>) {
        /** The values of the grid's cells that stand for a color it has. */
        val used: List<Int> = cells.orEmpty().toSet().map { valueOf(it) }
            .filter { it in 1..FixedColors.size + customColors.size }.sorted()
    }

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE project_colors (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, projectId INTEGER NOT NULL, " +
                "name TEXT NOT NULL, role TEXT, position INTEGER NOT NULL DEFAULT 0, " +
                "FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        db.execSQL("CREATE INDEX index_project_colors_projectId ON project_colors (projectId)")
        db.execSQL("ALTER TABLE steps ADD COLUMN colorIds TEXT")
        db.execSQL("ALTER TABLE steps ADD COLUMN patternColorIds TEXT")
        val projects = db.query("SELECT id FROM projects").use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getLong(0)) }
        }
        projects.forEach { migrateProject(db, it) }
        rebuildSteps(db)
    }

    private fun migrateProject(db: SupportSQLiteDatabase, projectId: Long) {
        val steps = db.query(
            "SELECT steps.id, steps.color, steps.patternColors, steps.patternCustomColors FROM steps " +
                "LEFT JOIN parts ON parts.id = steps.partId WHERE steps.projectId = $projectId " +
                "ORDER BY parts.position, parts.id, steps.position, steps.id",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val custom = cursor.getString(3)?.split("\n").orEmpty()
                    add(OldStep(cursor.getLong(0), cursor.getString(1), cursor.getString(2), custom))
                }
            }
        }
        // The ids of the project's colors by their names' keys, in order.
        val colors = LinkedHashMap<String, Long>()
        fun colorId(name: String): Long = colors.getOrPut(colorNameKey(name)) {
            val values = ContentValues().apply {
                put("projectId", projectId)
                put("name", name.trim())
                put("position", colors.size)
            }
            db.insert("project_colors", SQLiteDatabase.CONFLICT_ABORT, values)
        }
        val picked = steps.associate { step ->
            step.id to step.color.orEmpty().split(Separators).filter { it.isNotBlank() }.map { colorId(it) }.distinct()
        }
        // All the names the user entered come before the fixed colors, so that one of them can serve for a fixed color.
        for (step in steps) {
            step.used.filter { it > FixedColors.size }.map { step.customColors[it - FixedColors.size - 1] }
                .filter { it.isNotBlank() }.forEach { colorId(it) }
        }
        for (step in steps) {
            val ids = HashMap<Int, Long>()
            for (value in step.used) {
                if (value <= FixedColors.size) {
                    val fixed = FixedColors[value - 1]
                    ids[value] = colors.entries.firstOrNull { it.key in fixed.names }?.value
                        ?: colorId(if (german) fixed.german else fixed.english)
                } else {
                    val name = step.customColors[value - FixedColors.size - 1]
                    if (name.isNotBlank()) ids[value] = colorId(name)
                }
            }
            val palette = ids.toSortedMap().values.distinct()
            val cells = step.cells?.map { cell ->
                val id = ids[valueOf(cell)]
                (if (id == null) 0 else palette.indexOf(id) + 1).digitToChar(PaintedGrid.CELL_RADIX)
            }?.joinToString("")
            db.execSQL(
                "UPDATE steps SET colorIds = ?, patternColors = ?, patternColorIds = ? WHERE id = ?",
                arrayOf<Any?>(storeColorIds(picked.getValue(step.id)), cells, storeColorIds(palette), step.id),
            )
        }
    }

    private fun rebuildSteps(db: SupportSQLiteDatabase) {
        val kept = "id, projectId, partId, name, type, colorIds, targetRows, stitchCount, method, needleSize, shapingCount, " +
            "pattern, shapingInterval, patternRows, patternColumns, patternRepeats, patternStitches, patternColors, " +
            "patternColorIds, patternGuides, rowPattern, description, trackInCm, targetMm, position"
        db.execSQL(
            "CREATE TABLE steps_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "projectId INTEGER NOT NULL, partId INTEGER NOT NULL, name TEXT NOT NULL, type TEXT NOT NULL, " +
                "colorIds TEXT, targetRows INTEGER, stitchCount INTEGER, method TEXT, needleSize TEXT, " +
                "shapingCount INTEGER, pattern TEXT, shapingInterval INTEGER, patternRows INTEGER, " +
                "patternColumns INTEGER, patternRepeats INTEGER, patternStitches TEXT, patternColors TEXT, " +
                "patternColorIds TEXT, patternGuides TEXT, rowPattern TEXT, description TEXT, " +
                "trackInCm INTEGER NOT NULL DEFAULT 0, targetMm INTEGER, position INTEGER NOT NULL DEFAULT 0, " +
                "FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(partId) REFERENCES parts(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        db.execSQL("INSERT INTO steps_new ($kept) SELECT $kept FROM steps")
        // Room turns foreign keys on only after migrating, so the counters, which refer to the steps, stay.
        db.execSQL("DROP TABLE steps")
        db.execSQL("ALTER TABLE steps_new RENAME TO steps")
        db.execSQL("CREATE INDEX index_steps_projectId ON steps (projectId)")
        db.execSQL("CREATE INDEX index_steps_partId ON steps (partId)")
    }

    private companion object {
        /** What could separate several colors in a step's text. */
        val Separators = Regex("[/,+&]")

        fun valueOf(cell: Char): Int = cell.digitToIntOrNull(PaintedGrid.CELL_RADIX) ?: 0
    }
}
