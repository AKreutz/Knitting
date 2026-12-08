package com.akreutz.knitting

import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectContents
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.RowPattern
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.projectRevision
import com.akreutz.knitting.data.toStepInput
import com.akreutz.knitting.web.ProjectProtocol
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
                method = "Long-tail", needleSize = "4 mm", color = "Navy", position = 0),
            Step(id = 6, projectId = 7, partId = 3, name = "Rib", type = StepType.PlainRows, rowPattern = RowPattern.Ribbing2x2,
                trackInCm = true, targetMm = 25, position = 1),
            Step(id = 7, projectId = 7, partId = 3, name = "Widen", type = StepType.Increases, shapingCount = 8,
                pattern = "every 6th row", shapingInterval = 6, position = 2),
            Step(id = 8, projectId = 7, partId = 4, name = "Motif", type = StepType.Pattern, patternRows = 2,
                patternColumns = 3, patternRepeats = 4, patternStitches = "010000", patternColors = "004000",
                patternCustomColors = "Navy", position = 3),
        )
        return ProjectContents(project, parts, steps)
    }

    @Test
    fun encodesAProjectAndParsesItBack() {
        val contents = sampleContents()
        val revision = projectRevision(contents.project, contents.parts, contents.steps)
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
        assertEquals(listOf(5L, 6L, 7L, 8L), saved.map { it.id })
        assertEquals(contents.steps.map { it.toStepInput() }, saved.map { it.input })
        // The grid of an existing step is read back too, as the browser sends it after painting.
        assertEquals(PaintedGrid(2, 3, "010000", "004000", listOf("Navy")), saved[3].grid)

        val grid = JSONObject(json).getJSONArray("parts").getJSONObject(1).getJSONArray("steps").getJSONObject(0)
            .getJSONObject("grid")
        assertEquals(2, grid.getInt("rows"))
        assertEquals(3, grid.getInt("cols"))
        assertEquals("010000", grid.getString("stitches"))
        assertEquals("Navy", grid.getJSONArray("colorNames").getString(0))
        assertEquals(true, grid.getJSONArray("customColors").isNull(0) || grid.getJSONArray("customColors").getString(0).startsWith("#"))
    }

    @Test
    fun readsTheGridOfAnExistingStep() {
        val body = """{"id":3,"revision":"r","name":"P","description":"","parts":[
            {"id":4,"name":"","count":1,"steps":[
            {"id":5,"name":"Cable","type":"Pattern","patternRows":1,"patternColumns":2,"patternRepeats":1,"trackInCm":false,
             "grid":{"rows":1,"cols":2,"stitches":"2D","colors":"40","colorNames":["Navy"]}}]}]}"""
        val step = ProjectProtocol.parseSave(body)!!.parts.single().steps.single()
        assertEquals(5L, step.id)
        assertEquals(PaintedGrid(1, 2, "2D", "40", listOf("Navy")), step.grid)
    }

    @Test
    fun parsesANewProjectWithACopiedGrid() {
        val body = """{"id":null,"revision":null,"name":"Copy","description":"","parts":[
            {"id":null,"name":"","count":1,"steps":[
            {"id":null,"name":"Motif","type":"Pattern","patternRows":2,"patternColumns":3,"patternRepeats":4,"trackInCm":false,
             "grid":{"rows":2,"cols":3,"stitches":"010000","colors":"004000","colorNames":["Navy"]}}]}]}"""
        val save = ProjectProtocol.parseSave(body)!!
        assertNull(save.id)
        assertNull(save.revision)
        val step = save.parts.single().steps.single()
        assertNull(step.id)
        assertEquals(PaintedGrid(2, 3, "010000", "004000", listOf("Navy")), step.grid)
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
    fun rejectsGridsOutsideTheSizeLimit() {
        fun body(rows: Long, cols: Long, cells: String) =
            """{"name":"P","description":"","parts":[{"name":"","count":1,"steps":[{"name":"s","type":"Pattern",""" +
                """"grid":null},{"id":null,"name":"s","type":"Pattern","grid":{"rows":$rows,"cols":$cols,""" +
                """"stitches":"$cells","colors":"$cells"}}]}]}"""
        assertEquals(1, ProjectProtocol.parseSave(body(1, 1, "0"))!!.parts[0].steps[1].grid!!.rows)
        assertNull(ProjectProtocol.parseSave(body(51, 1, "0".repeat(51))))
        assertNull(ProjectProtocol.parseSave(body(1, 51, "0".repeat(51))))
        assertNull(ProjectProtocol.parseSave(body(0, 1, "")))
        // 65536 * 65536 overflows an Int to 0, which an empty layer would match.
        assertNull(ProjectProtocol.parseSave(body(65536, 65536, "")))
    }
}
