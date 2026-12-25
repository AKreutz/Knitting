package com.akreutz.knitting.web

import com.akreutz.knitting.data.GuideLine
import com.akreutz.knitting.data.MAX_PART_COUNT
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectContents
import com.akreutz.knitting.data.RowPattern
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepInput
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.parseColorIds
import com.akreutz.knitting.ui.projects.yarnColorOrNull
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A project the browser saves; [id] and [revision] are null for a new one. */
data class ProjectSave(
    val id: Long?,
    val revision: String?,
    val name: String,
    val description: String,
    val parts: List<SavePart>,
    /** The project's colors in order, added ones with negative ids; null when the body has none, which keeps them. */
    val colors: List<ProjectColor>? = null,
)

data class SavePart(val id: Long?, val name: String, val count: Int, val steps: List<SaveStep>)

/**
 * [grid] is the step's grid as painted, copied or imported in the browser; null keeps the stored grid of an existing step
 * and leaves a new one without a painted grid.
 */
data class SaveStep(val id: Long?, val input: StepInput, val grid: PaintedGrid?)

/**
 * The JSON of projects for the browser page. Null fields are left out when writing and read as null.
 * See the project form's page for the shapes: a list `{"projects": [...]}`, a project with its
 * `"colors"` (`[{"id", "name", "role", "shade"}]`), parts and steps, which have `"colorIds"`, and a
 * pattern step's `"grid"` with `rows`, `cols`, `stitches`, `colors`, `colorIds` (the project's colors the digits count from 1) and `guides`, the guide lines as `[row, column, row, column]` of their two
 * corners.
 */
object ProjectProtocol {
    fun encodeList(projects: List<Project>, parts: List<Part>, steps: List<Step>): String {
        val partCounts = parts.groupingBy { it.projectId }.eachCount()
        val stepCounts = steps.groupingBy { it.projectId }.eachCount()
        val list = JSONArray()
        for (project in projects) {
            list.put(
                JSONObject()
                    .put("id", project.id)
                    .put("name", project.name)
                    .put("status", project.status.name)
                    .put("parts", partCounts[project.id] ?: 0)
                    .put("steps", stepCounts[project.id] ?: 0),
            )
        }
        return JSONObject().put("projects", list).toString()
    }

    fun encode(contents: ProjectContents, revision: String): String {
        val project = contents.project
        val parts = JSONArray()
        for (part in contents.parts.sortedWith(compareBy({ it.position }, { it.id }))) {
            val steps = JSONArray()
            contents.steps.filter { it.partId == part.id }.sortedWith(compareBy({ it.position }, { it.id }))
                .forEach { steps.put(encodeStep(it)) }
            parts.put(
                JSONObject().put("id", part.id).put("name", part.name).put("count", part.count).put("steps", steps),
            )
        }
        val colors = JSONArray()
        contents.colors.forEach { color ->
            val shade = yarnColorOrNull(color.name)?.let { WebProtocol.hex(it) } ?: JSONObject.NULL
            colors.put(JSONObject().put("id", color.id).put("name", color.name).put("role", color.role ?: JSONObject.NULL).put("shade", shade))
        }
        return JSONObject()
            .put("id", project.id)
            .put("revision", revision)
            .put("name", project.name)
            .put("description", project.description ?: "")
            .put("colors", colors)
            .put("parts", parts)
            .toString()
    }

    private fun encodeStep(step: Step): JSONObject {
        val json = JSONObject().put("id", step.id).put("name", step.name).put("type", step.type.name)
        fun put(key: String, value: Any?) {
            if (value != null) json.put(key, value)
        }
        json.put("colorIds", JSONArray(parseColorIds(step.colorIds)))
        put("targetRows", step.targetRows)
        put("stitchCount", step.stitchCount)
        put("method", step.method)
        put("needleSize", step.needleSize)
        put("description", step.description)
        put("shapingCount", step.shapingCount)
        put("pattern", step.pattern)
        put("shapingInterval", step.shapingInterval)
        put("shapingGaps", step.shapingGaps)
        put("stitchesAfter", step.stitchesAfter)
        put("rowPattern", step.rowPattern?.name)
        put("patternRows", step.patternRows)
        put("patternColumns", step.patternColumns)
        put("patternRepeats", step.patternRepeats)
        json.put("trackInCm", step.trackInCm)
        put("targetMm", step.targetMm)
        val rows = step.patternRows
        val columns = step.patternColumns
        if (step.type == StepType.Pattern && rows != null && columns != null) {
            val grid = PaintedGrid.of(
                rows, columns, step.patternStitches, step.patternColors, step.patternColorIds, step.patternGuides,
            )
            json.put(
                "grid",
                JSONObject()
                    .put("rows", rows)
                    .put("cols", columns)
                    .put("stitches", grid.stitches)
                    .put("colors", grid.colors)
                    .put("colorIds", JSONArray(grid.colorIds))
                    .put("guides", encodeGuides(grid.guides)),
            )
        }
        return json
    }

    /** The guide lines as `[[row, column, row, column], …]`. */
    fun encodeGuides(guides: List<GuideLine>): JSONArray {
        val list = JSONArray()
        guides.forEach { list.put(JSONArray().put(it.fromRow).put(it.fromColumn).put(it.toRow).put(it.toColumn)) }
        return list
    }

    /** The project to save, or null when [body] is not valid JSON of the shape or has a value the form would refuse. */
    fun parseSave(body: String): ProjectSave? = try {
        val json = JSONObject(body)
        val parts = json.getJSONArray("parts")
        ProjectSave(
            id = json.long("id"),
            revision = json.string("revision"),
            name = json.getString("name"),
            description = json.string("description").orEmpty(),
            parts = List(parts.length()) { parsePart(parts.getJSONObject(it)) ?: return null },
            colors = json.optJSONArray("colors")?.let { colors ->
                List(colors.length()) { i ->
                    val color = colors.getJSONObject(i)
                    val role = color.string("role")?.trim()?.ifEmpty { null }
                    ProjectColor(id = color.getLong("id"), name = color.getString("name"), role = role)
                }
            },
        )
    } catch (_: JSONException) {
        null
    }

    private fun parsePart(json: JSONObject): SavePart? {
        val count = json.getInt("count")
        if (count !in 1..MAX_PART_COUNT) return null
        val steps = json.getJSONArray("steps")
        return SavePart(
            id = json.long("id"),
            name = json.string("name").orEmpty(),
            count = count,
            steps = List(steps.length()) { parseStep(steps.getJSONObject(it)) ?: return null },
        )
    }

    private fun parseStep(json: JSONObject): SaveStep? {
        val type = StepType.entries.firstOrNull { it.name == json.getString("type") } ?: return null
        val rowPattern = json.string("rowPattern")?.let { name ->
            RowPattern.entries.firstOrNull { it.name == name } ?: return null
        }
        val input = StepInput(
            name = json.getString("name"),
            type = type,
            colorIds = json.longs("colorIds"),
            targetRows = json.int("targetRows"),
            stitchCount = json.int("stitchCount"),
            method = json.string("method"),
            needleSize = json.string("needleSize"),
            description = json.string("description"),
            shapingCount = json.int("shapingCount"),
            pattern = json.string("pattern"),
            shapingInterval = json.int("shapingInterval"),
            shapingGaps = json.string("shapingGaps"),
            stitchesAfter = json.int("stitchesAfter"),
            rowPattern = rowPattern,
            patternRows = json.int("patternRows"),
            patternColumns = json.int("patternColumns"),
            patternRepeats = json.int("patternRepeats"),
            trackInCm = json.optBoolean("trackInCm", false),
            targetMm = json.int("targetMm"),
        )
        val id = json.long("id")
        val grid = json.optJSONObject("grid")?.let { parseGrid(it) }
        return SaveStep(id, input, grid)
    }

    /** The grid as sent; whether its size and cells are valid is checked with the step it belongs to (`hasValidCells`). */
    private fun parseGrid(json: JSONObject): PaintedGrid {
        val rows = json.getInt("rows")
        val columns = json.getInt("cols")
        val stitches = json.getString("stitches")
        val colors = json.getString("colors")
        val guides = json.optJSONArray("guides")
        return PaintedGrid(
            rows,
            columns,
            stitches,
            colors,
            json.longs("colorIds"),
            List(guides?.length() ?: 0) { i ->
                val line = guides!!.getJSONArray(i)
                if (line.length() != 4) throw JSONException("A guide line has four numbers")
                GuideLine.between(line.getInt(0), line.getInt(1), line.getInt(2), line.getInt(3))
            },
        )
    }

    private fun JSONObject.string(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONObject.int(key: String): Int? = if (isNull(key)) null else getInt(key)

    /** The numbers of the array [key], none when it is missing. */
    private fun JSONObject.longs(key: String): List<Long> =
        optJSONArray(key)?.let { array -> List(array.length()) { array.getLong(it) } }.orEmpty()

    private fun JSONObject.long(key: String): Long? = if (isNull(key)) null else getLong(key)
}
