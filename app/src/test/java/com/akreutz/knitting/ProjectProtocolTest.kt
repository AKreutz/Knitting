package com.akreutz.knitting

import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectContents
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.RowPattern
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.toStepInput
import com.akreutz.knitting.web.ProjectProtocol
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProjectProtocolTest {
    @Test
    fun encodesTheListWithCounts() {
        val projects = listOf(
            Project(id = 1, name = "Scarf", description = null, status = ProjectStatus.Finished),
            Project(id = 2, name = "Pullover", description = "Wool", status = ProjectStatus.InProgress),
        )
        val parts = listOf(Part(id = 1, projectId = 1), Part(id = 2, projectId = 2), Part(id = 3, projectId = 2))
        val steps = listOf(
            Step(id = 1, projectId = 1, partId = 1, name = "a", type = StepType.Special),
            Step(id = 2, projectId = 2, partId = 2, name = "b", type = StepType.Special),
            Step(id = 3, projectId = 2, partId = 3, name = "c", type = StepType.Special),
            Step(id = 4, projectId = 2, partId = 3, name = "d", type = StepType.Special),
        )
        val list = JSONObject(ProjectProtocol.encodeList(projects, parts, steps)).getJSONArray("projects")
        assertEquals(2, list.length())
        val first = list.getJSONObject(0)
        assertEquals(1, first.getInt("id"))
        assertEquals("Scarf", first.getString("name"))
        assertEquals("Finished", first.getString("status"))
        assertEquals(1, first.getInt("parts"))
        assertEquals(1, first.getInt("steps"))
        val second = list.getJSONObject(1)
        assertEquals("InProgress", second.getString("status"))
        assertEquals(2, second.getInt("parts"))
        assertEquals(3, second.getInt("steps"))
    }

    private fun sampleContents(): ProjectContents {
        val project = Project(id = 7, name = "Pullover", description = "Wool, \"warm\"")
        val parts = listOf(
            Part(id = 3, projectId = 7, name = "Sleeve", count = 2, position = 0),
            Part(id = 4, projectId = 7, name = "", count = 1, position = 1),
        )
        val steps = listOf(
            Step(id = 5, projectId = 7, partId = 3, name = "Cast on", type = StepType.CastOn, stitchCount = 40,
                method = "Long-tail", needleSize = "4 mm", colorIds = "21,22", position = 0),
            Step(id = 6, projectId = 7, partId = 3, name = "Rib", type = StepType.PlainRows, rowPattern = RowPattern.Ribbing2x2,
                trackInCm = true, targetMm = 25, position = 1),
            Step(id = 7, projectId = 7, partId = 3, name = "Widen", type = StepType.Increases, shapingCount = 8,
                pattern = "every 6th row", shapingInterval = 6, position = 2),
            Step(id = 8, projectId = 7, partId = 4, name = "Motif", type = StepType.Pattern, patternRows = 2,
                patternColumns = 3, patternRepeats = 4, patternStitches = "010000", patternColors = "001000",
                patternColorIds = "21", position = 3),
            Step(id = 9, projectId = 7, partId = 4, name = "Yoke", type = StepType.Decreases, shapingCount = 10,
                shapingGaps = "6, 4x7", stitchesAfter = 58, position = 4),
        )
        val colors = listOf(
            ProjectColor(id = 21, projectId = 7, name = "Navy", role = "Background"),
            ProjectColor(id = 22, projectId = 7, name = "Glitter", position = 1),
        )
        return ProjectContents(project, parts, steps, colors)
    }

    @Test
    fun encodesAProjectAndParsesItBack() {
        val contents = sampleContents()
        val revision = contents.revision
        val json = ProjectProtocol.encode(contents, revision)
        val save = ProjectProtocol.parseSave(json)!!
        assertEquals(7L, save.id)
        assertEquals(revision, save.revision)
        assertEquals("Pullover", save.name)
        assertEquals("Wool, \"warm\"", save.description)
        assertEquals(listOf(3L, 4L), save.parts.map { it.id })
        assertEquals(listOf(2, 1), save.parts.map { it.count })
        assertEquals("Sleeve", save.parts[0].name)
        val saved = save.parts.flatMap { it.steps }
        assertEquals(listOf(5L, 6L, 7L, 8L, 9L), saved.map { it.id })
        assertEquals(contents.steps.map { it.toStepInput() }, saved.map { it.input })
        // The grid of an existing step is read back too, as the browser sends it after painting.
        assertEquals(PaintedGrid(2, 3, "010000", "001000", listOf(21)), saved[3].grid)
        assertEquals(listOf(21L to "Navy", 22L to "Glitter"), save.colors?.map { it.id to it.name })
        assertEquals(listOf("Background", null), save.colors?.map { it.role })

        val colors = JSONObject(json).getJSONArray("colors")
        assertEquals("#2c3e57", colors.getJSONObject(0).getString("shade"))
        assertTrue(colors.getJSONObject(1).isNull("shade"))

        val grid = JSONObject(json).getJSONArray("parts").getJSONObject(1).getJSONArray("steps").getJSONObject(0)
            .getJSONObject("grid")
        assertEquals(2, grid.getInt("rows"))
        assertEquals(3, grid.getInt("cols"))
        assertEquals("010000", grid.getString("stitches"))
        assertEquals(21L, grid.getJSONArray("colorIds").getLong(0))
    }

    @Test
    fun readsTheGridOfAnExistingStep() {
        val body = """{"id":3,"revision":"r","name":"P","description":"","parts":[
            {"id":4,"name":"","count":1,"steps":[
            {"id":5,"name":"Cable","type":"Pattern","patternRows":1,"patternColumns":2,"patternRepeats":1,"trackInCm":false,
             "grid":{"rows":1,"cols":2,"stitches":"2D","colors":"10","colorIds":[21]}}]}]}"""
        val step = ProjectProtocol.parseSave(body)!!.parts.single().steps.single()
        assertEquals(5L, step.id)
        assertEquals(PaintedGrid(1, 2, "2D", "10", listOf(21)), step.grid)
    }

    @Test
    fun parsesANewProjectWithACopiedGrid() {
        val body = """{"id":null,"revision":null,"name":"Copy","description":"","parts":[
            {"id":null,"name":"","count":1,"steps":[
            {"id":null,"name":"Motif","type":"Pattern","patternRows":2,"patternColumns":3,"patternRepeats":4,"trackInCm":false,
             "grid":{"rows":2,"cols":3,"stitches":"010000","colors":"001000","colorIds":[-1]}}]}]}"""
        val save = ProjectProtocol.parseSave(body)!!
        assertNull(save.id)
        assertNull(save.revision)
        val step = save.parts.single().steps.single()
        assertNull(step.id)
        assertEquals(PaintedGrid(2, 3, "010000", "001000", listOf(-1)), step.grid)
        // A body without colors keeps the project's.
        assertNull(save.colors)
        assertEquals(4, step.input.patternRepeats)
    }

    @Test
    fun rejectsMalformedSaves() {
        fun body(type: String = "Special", count: Int = 1, parts: Boolean = true) =
            """{"name":"P","description":"","parts":""" +
                (if (parts) """[{"name":"","count":$count,"steps":[{"name":"s","type":"$type"}]}]""" else "null") + "}"
        assertEquals("Special", ProjectProtocol.parseSave(body())!!.parts[0].steps[0].input.type.name)
        assertNull(ProjectProtocol.parseSave("not json"))
        assertNull(ProjectProtocol.parseSave(body(type = "Knot")))
        assertNull(ProjectProtocol.parseSave(body(count = 0)))
        assertNull(ProjectProtocol.parseSave(body(count = 10)))
        assertNull(ProjectProtocol.parseSave("""{"name":"P","description":""}"""))
    }

    @Test
    fun keepsUnicode() {
        val name = "Ärmel „links“ 🧶"
        val project = Project(id = 1, name = name, description = name)
        val contents = ProjectContents(project, listOf(Part(id = 1, projectId = 1, name = name)), emptyList())
        val save = ProjectProtocol.parseSave(ProjectProtocol.encode(contents, "abc"))!!
        assertEquals(name, save.name)
        assertEquals(name, save.description)
        assertEquals(name, save.parts[0].name)
    }

    @Test
    fun readsGridsOfAnySizeForTheServerToCheck() {
        fun body(rows: Long, cols: Long, cells: String) =
            """{"name":"P","description":"","parts":[{"name":"","count":1,"steps":[{"name":"s","type":"Pattern",""" +
                """"grid":null},{"id":null,"name":"s","type":"Pattern","grid":{"rows":$rows,"cols":$cols,""" +
                """"stitches":"$cells","colors":"$cells"}}]}]}"""
        // The grid is read as sent, so the server can name the step whose grid it refuses (GridRules.hasValidCells).
        fun grid(rows: Long, cols: Long, cells: String) = ProjectProtocol.parseSave(body(rows, cols, cells))!!.parts[0].steps[1].grid!!
        assertEquals(1, grid(1, 1, "0").rows)
        assertEquals(51, grid(51, 1, "0".repeat(51)).rows)
        assertEquals("000", grid(2, 2, "000").stitches)
    }
}
